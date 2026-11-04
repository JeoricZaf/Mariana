#!/usr/bin/env python3
"""Fifth Tide serial benchmark runner. No build, retry or GPU initialization is implicit."""
import argparse
import csv
import datetime as dt
import hashlib
import json
import math
import os
from pathlib import Path
import statistics
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
SCENES = ("calm", "storm", "coast", "flood", "fishing", "composite")
HAZARDS = ("vk_error_device_lost", "device lost", "driver reset", "display driver stopped responding", "fatal error has been detected by the java runtime", "exception_access_violation")


def save(path, value):
    path.write_text(json.dumps(value, indent=2, allow_nan=False), encoding="utf-8")


def command_output(command, **kwargs):
    try:
        p = subprocess.run(command, capture_output=True, text=True, timeout=45, **kwargs)
        return {"code": p.returncode, "stdout": p.stdout, "stderr": p.stderr}
    except (OSError, subprocess.TimeoutExpired) as error:
        return {"error": str(error)}


def inventory():
    result = {"utc": dt.datetime.now(dt.timezone.utc).isoformat(), "platform": sys.platform,
              "java": command_output([java_executable(), "-version"])}
    if sys.platform == "win32":
        script = r'''$ErrorActionPreference='Continue'; $e=[ordered]@{};
$e.cpu=Get-CimInstance Win32_Processor | Select-Object Name,NumberOfCores,NumberOfLogicalProcessors;
$e.gpu=Get-CimInstance Win32_VideoController | Select-Object Name,DriverVersion,AdapterRAM,CurrentHorizontalResolution,CurrentVerticalResolution,CurrentRefreshRate;
$e.os=Get-CimInstance Win32_OperatingSystem | Select-Object Caption,Version,TotalVisibleMemorySize,FreePhysicalMemory;
$e.battery=Get-CimInstance Win32_Battery | Select-Object BatteryStatus,EstimatedChargeRemaining;
$e.power_plan=powercfg /getactivescheme;
$e.thermal=$null;try{$e.thermal=Get-CimInstance -Namespace root/wmi MSAcpi_ThermalZoneTemperature -ErrorAction Stop | Select-Object InstanceName,CurrentTemperature}catch{};
$e | ConvertTo-Json -Depth 6'''
        raw = command_output(["powershell", "-NoProfile", "-NonInteractive", "-Command", script])
        result["windows_query"] = raw
        try:
            result["hardware"] = json.loads(raw["stdout"])
        except (KeyError, ValueError):
            result["hardware"] = None
    return result


def java_executable():
    if os.environ.get("FIFTH_TIDE_BENCHMARK_JAVA"):
        return os.environ["FIFTH_TIDE_BENCHMARK_JAVA"]
    # Avoid Oracle's javapath launcher indirection when a JDK is installed.
    candidates = sorted(Path("C:/Program Files/Java").glob("jdk-*/bin/java.exe")) if sys.platform == "win32" else []
    return str(candidates[-1]) if candidates else "java"


def hazard(text):
    lowered = text.lower()
    return next((item for item in HAZARDS if item in lowered), None)


def native_command(args):
    jar = (args.jar or args.root / "build/benchmark/fifth-tide.jar").resolve()
    cp = os.pathsep.join([str(jar), str(args.root.resolve() / "lib/*")])
    command = [java_executable(), "-Xmx1024m", "--enable-native-access=ALL-UNNAMED",
               "-XX:ErrorFile=" + str(args.output.resolve() / "hs_err_pid%p.log"),
               "-cp", cp, "com.fifthtide.benchmark.BenchmarkMain"]
    if getattr(args,"jfr",False):command.insert(1,"-XX:StartFlightRecording=filename="+str(args.output.resolve()/"cpu-profile.jfr")+",settings=profile,dumponexit=true")
    for key in ("output", "scenario", "width", "height", "warmup", "seconds", "frames", "quality", "vsync", "instrument", "capture", "stage"):
        command += ["--" + key, str(getattr(args, key))]
    return command, jar


TELEMETRY = r'''param([int]$TargetId,[string]$Evidence)
$ErrorActionPreference='Stop';$start=Get-Date;$thermalAvailable=$true;$gpuAvailable=$true;
while($true){
try{$p=[Diagnostics.Process]::GetProcessById($TargetId)}catch{break}
$row=[ordered]@{utc=(Get-Date).ToUniversalTime().ToString('o');cpu_seconds=$null;working_set_bytes=$null;private_bytes=$null;memory=$null;gpu_memory=$null;gpu_process_memory=$null;gpu_engines=$null;cpu_clock=$null;thermal=$null;driver_reset=$null;errors=@()};
try{$row.cpu_seconds=$p.TotalProcessorTime.TotalSeconds;$row.working_set_bytes=$p.WorkingSet64;$row.private_bytes=$p.PrivateMemorySize64}catch{$row.errors+= $_.Exception.Message}
if($gpuAvailable){try{$row.gpu_memory=@(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUAdapterMemory | Select-Object Name,DedicatedUsage,SharedUsage,TotalCommitted);$row.gpu_engines=@(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine | Where-Object {$_.Name -like "pid_${TargetId}_*"} | Select-Object Name,UtilizationPercentage)}catch{$row.errors+=$_.Exception.Message;$gpuAvailable=$false}}
try{$row.gpu_process_memory=@(Get-CimInstance Win32_PerfFormattedData_GPUPerformanceCounters_GPUProcessMemory | Where-Object {$_.Name -like "pid_${TargetId}_*"} | Select-Object Name,DedicatedUsage,LocalUsage,NonLocalUsage,SharedUsage,TotalCommitted)}catch{$row.errors+=$_.Exception.Message}
try{$row.cpu_clock=Get-CimInstance Win32_PerfFormattedData_Counters_ProcessorInformation | Where-Object {$_.Name -eq '_Total'} | Select-Object ProcessorFrequency,PercentProcessorUtility}catch{$row.errors+=$_.Exception.Message}
try{$row.memory=Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory | Select-Object AvailableMBytes,PagesPersec,PageReadsPersec,PagesInputPersec}catch{$row.errors+=$_.Exception.Message}
if($thermalAvailable){try{$row.thermal=Get-CimInstance -Namespace root/wmi MSAcpi_ThermalZoneTemperature | Select-Object InstanceName,CurrentTemperature}catch{$row.errors+=$_.Exception.Message;$thermalAvailable=$false}}
try{$events=@(Get-WinEvent -FilterHashtable @{LogName='System';Id=4101;StartTime=$start} -ErrorAction SilentlyContinue);if($events.Count -gt 0){$row.driver_reset=@($events | Select-Object TimeCreated,Id,ProviderName,Message)}}catch{}
$line=$row | ConvertTo-Json -Depth 6 -Compress;[IO.File]::AppendAllText($Evidence,$line+[Environment]::NewLine);if($row.driver_reset){break};Start-Sleep -Seconds 2
}'''


def run(args):
    args.root = args.root.resolve(); args.output = args.output.resolve()
    command, jar = native_command(args)
    if args.dry_run:
        print(json.dumps({"command": command, "cwd": str(args.root)}, indent=2)); return 0
    if not args.output.is_relative_to(args.root / "build") and "build" not in args.output.parts:
        raise SystemExit("Output must be below a build directory")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    stop = args.output.parent / ("STOP-" + args.backend + ".json")
    active = args.output.parent / ("ACTIVE-" + args.backend + ".json")
    lock = args.output.parent / "GPU.lock"
    if stop.exists() or active.exists():
        raise SystemExit("Backend safety stop or interrupted attempt exists; no automatic retry: " + str(stop))
    if args.output.exists():
        raise SystemExit("Refusing existing output directory")
    if not jar.is_file():
        raise SystemExit("Build first: missing " + str(jar))
    try:
        lease = lock.open("x", encoding="utf-8")
    except FileExistsError:
        raise SystemExit("Another backend owns GPU.lock; run serially")
    args.output.mkdir()
    with lease:
        lease.write(json.dumps({"backend": args.backend, "output": str(args.output), "pid": os.getpid()})); lease.flush()
    save(active, {"output": str(args.output), "command": command})
    meta = {"schema": 1, "backend": args.backend, "comparison": args.comparison, "command": command,
            "commit": command_output(["git", "rev-parse", "HEAD"], cwd=args.root),
            "status": "running", "jar_sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
            "spec_sha256": hashlib.sha256((args.root / "src/main/java/com/fifthtide/benchmark/BenchmarkSpec.java").read_text(encoding="utf-8").encode("utf-8")).hexdigest(),
            "settings": {k: str(v) if isinstance(v, Path) else v for k, v in vars(args).items() if k != "handler"},
            "environment": inventory()}
    save(args.output / "run.json", meta)
    script = args.output / "telemetry.ps1"; script.write_text(TELEMETRY, encoding="utf-8")
    reason = None; monitor = None; child = None
    try:
        with (args.output / "process.log").open("w", encoding="utf-8") as log:
            meta["process_spawn_utc"]=dt.datetime.now(dt.timezone.utc).isoformat();save(args.output/"run.json",meta)
            child = subprocess.Popen(command, cwd=args.root, stdout=log, stderr=subprocess.STDOUT)
            if sys.platform == "win32":
                monitor = subprocess.Popen(["powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", str(script), "-TargetId", str(child.pid), "-Evidence", str(args.output / "telemetry.jsonl")], stdout=log, stderr=log, creationflags=subprocess.CREATE_NO_WINDOW)
            started = time.monotonic()
            while child.poll() is None:
                time.sleep(.25)
                reason = hazard((args.output / "process.log").read_text(encoding="utf-8", errors="replace"))
                telemetry = args.output / "telemetry.jsonl"
                if telemetry.exists():
                    for line in telemetry.read_text(encoding="utf-8", errors="replace").splitlines():
                        try:
                            if json.loads(line).get("driver_reset"): reason = "Windows display driver reset"
                        except ValueError: pass
                if time.monotonic() - started > args.timeout: reason = "process timeout; GPU/OS hang recovery is not guaranteed"
                if reason:
                    save(stop, {"reason": reason, "run": str(args.output)})
                    child.terminate(); break
            try: code = child.wait(timeout=10)
            except subprocess.TimeoutExpired:
                reason = reason or "process did not terminate"; code = None
            if monitor:
                try: monitor.wait(timeout=5)
                except subprocess.TimeoutExpired: monitor.terminate()
        log_text = (args.output / "process.log").read_text(encoding="utf-8", errors="replace")
        reason = reason or hazard(log_text)
        if code != 0: reason = reason or ("abnormal process exit " + str(code))
        identity_path = args.output / "identity.json"
        try: identity = json.loads(identity_path.read_text(encoding="utf-8")) if identity_path.exists() else {}
        except ValueError: identity={}
        if identity.get("backend") != args.backend: reason = reason or "native backend identity mismatch/missing"
        if identity.get("status") != "complete": reason = reason or "native run incomplete"
        if identity.get("first_frame_utc"):
            meta["process_launch_to_first_present_ms"]=(dt.datetime.fromisoformat(identity["first_frame_utc"].replace("Z","+00:00"))-dt.datetime.fromisoformat(meta["process_spawn_utc"])).total_seconds()*1000
        meta.update(status="stopped" if reason else "complete", reason=reason, returncode=code, wall_seconds=time.monotonic()-started)
        if reason: save(stop, {"reason": reason, "run": str(args.output)})
        save(args.output / "run.json", meta)
        analyze_run(args.output)
        active.unlink(missing_ok=True)
        return 1 if reason else 0
    finally:
        # Interrupted runs retain ACTIVE so a subsequent launch cannot silently retry.
        lock.unlink(missing_ok=True)


def quantile(values, fraction):
    return sorted(values)[max(0, math.ceil(len(values)*fraction)-1)]


def metrics(values):
    values = [float(v) for v in values if math.isfinite(float(v)) and float(v)>0]
    if not values: return {"frames": 0}
    ordered=sorted(values); median=statistics.median(values)
    return {"frames":len(values), "average_fps":1000*len(values)/sum(values), "median_ms":median,
            "p95_ms":quantile(values,.95), "p99_ms":quantile(values,.99),
            "one_percent_low_fps":1000/statistics.mean(ordered[-max(1,math.ceil(len(values)*.01)):]),
            "point_one_percent_low_fps":1000/statistics.mean(ordered[-max(1,math.ceil(len(values)*.001)):]),
            "variance_ms2":statistics.pvariance(values), "over_50ms":sum(v>50 for v in values),
            "over_twice_median":sum(v>2*median for v in values)}


def summarize_frames(directory, measured):
    result={"timing":metrics([r["frame_ms"] for r in measured]),"cpu":{}}
    for field in ("main_cpu_ms","update_ms","render_ms","wait_ms","prepare_ms","submission_ms"):
        values=[float(r[field]) for r in measured if r.get(field)]
        result["cpu"][field]={"mean":statistics.mean(values),"median":statistics.median(values)} if values else None
    gpu_source=directory/"gpu.csv";gpu_rows=read_csv(gpu_source)
    measured_ids={r["frame"] for r in measured}
    result["gpu"]=metrics([r["gpu_ms"] for r in gpu_rows if r.get("frame") in measured_ids and r.get("gpu_ms")])
    result["gpu_passes"]={}
    for field in ("prepare_ms","opaque_ms","water_foreground_ms","temporal_ms","composite_ms"):
        values=[float(r[field]) for r in gpu_rows if r.get("frame") in measured_ids and r.get(field) not in (None,"")]
        values=[v for v in values if math.isfinite(v) and v>=0]
        if values:result["gpu_passes"][field]={"frames":len(values),"zero_frames":sum(v==0 for v in values),"mean_ms":statistics.mean(values),"p95_ms":quantile(values,.95)}
    result["simulation_range_s"]=[float(measured[0]["simulation_s"]),float(measured[-1]["simulation_s"])] if measured else None
    return result


def analyze_run(directory):
    rows=read_csv(directory/"frames.csv")
    measured=[r for r in rows if r.get("phase")=="measure" and r.get("frame_ms") and r.get("simulation_s") and None not in r]
    result={"run":str(directory),**summarize_frames(directory,measured),"rows":len(rows),"phase_counts":{phase:sum(r.get("phase")==phase for r in rows) for phase in ("warmup","measure","capture")}}
    save(directory/"summary.json", result)
    if measured:
        values=sorted(float(r["frame_ms"]) for r in measured);w,h=800,300;maximum=max(values)
        points=" ".join(f"{40+i/max(1,len(values)-1)*720:.2f},{260-v/maximum*220:.2f}" for i,v in enumerate(values))
        svg=f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}"><rect width="100%" height="100%" fill="white"/><text x="40" y="20">Frame-time distribution (sorted): max {maximum:.3f} ms</text><path d="M40 40V260H760" fill="none" stroke="black"/><polyline points="{points}" fill="none" stroke="#1259a7"/><text x="40" y="285">0th percentile</text><text x="650" y="285">100th percentile</text></svg>'
        (directory/"distribution.svg").write_text(svg,encoding="utf-8")
    return result


def read_csv(path):
    if not path.exists():return []
    with path.open(encoding="utf-8",newline="") as stream:return list(csv.DictReader(stream))


def compare_runs(first, second, output):
    """Compare an identical leading frame sequence; matching settings do not certify pixels."""
    directories=(first.resolve(),second.resolve())
    metadata=[json.loads((p/"run.json").read_text(encoding="utf-8")) for p in directories]
    identities=[json.loads((p/"identity.json").read_text(encoding="utf-8")) for p in directories]
    keys=("scenario","width","height","quality","vsync","instrument","warmup","capture","stage")
    for run,identity in zip(metadata,identities):
        if run.get("status")!="complete" or identity.get("status")!="complete":raise ValueError("Only complete native runs can be compared")
        if any(k not in run.get("settings",{}) for k in keys):raise ValueError("Missing benchmark input settings")
        if run["settings"]["capture"]!="false" or run["settings"]["stage"]!="render" or run["settings"].get("jfr",False):raise ValueError("Capture, init or diagnostic variants are not performance baselines")
    for run,identity in zip(metadata,identities):
        settings=run["settings"]
        if identity.get("backend")!=run.get("backend") or any(identity.get(k)!=settings[k] for k in ("scenario","quality")) or identity.get("vsync")!=(settings["vsync"]=="true"):
            raise ValueError("Native identity does not match run settings")
        if identity.get("camera_far")!=650 or identity.get("camera_fov")!=75 or not math.isclose(identity.get("camera_near",0),.08,abs_tol=1e-6) or not math.isclose(identity.get("fixed_step_s",0),1/60,abs_tol=1e-8):
            raise ValueError("Native camera or fixed simulation step is not Spec V2")
    runtimes=[m.get("environment",{}).get("java",{}).get("stderr") for m in metadata]
    if not all(runtimes) or runtimes[0]!=runtimes[1]:raise ValueError("JVM runtime differs or is missing")
    settings=metadata[0]["settings"]
    if any(settings[k]!=metadata[1]["settings"][k] for k in keys):raise ValueError("Benchmark input settings differ")
    if any(not m.get("spec_sha256") for m in metadata) or metadata[0]["spec_sha256"]!=metadata[1]["spec_sha256"]:
        raise ValueError("BenchmarkSpec source hash differs or is missing")
    if any(i.get("spec_version")!=2 for i in identities):raise ValueError("BenchmarkSpec version 2 is required")
    for key in ("device","seed","spec_version","fixture_version","camera_far","camera_fov","texture_quality","anisotropy","scale_percent","graphics_settings","visible","vsync","quality","scenario","warmup_frames","output_width","output_height","internal_width","internal_height"):
        if identities[0].get(key) is None or identities[1].get(key) is None or identities[0][key]!=identities[1][key]:raise ValueError("Actual benchmark identity differs or is missing: "+key)
    for key in ("fixed_step_s","camera_near"):
        if any(i.get(key) is None for i in identities) or not math.isclose(identities[0][key],identities[1][key],rel_tol=0,abs_tol=1e-8):
            raise ValueError("Actual benchmark identity differs or is missing: "+key)
    msaa=[i.get("actual_msaa",i.get("samples")) for i in identities]
    if None in msaa or max(1,msaa[0])!=max(1,msaa[1]):raise ValueError("Actual MSAA differs or is missing")
    rows=[[r for r in read_csv(p/"frames.csv") if r.get("phase")=="measure" and r.get("frame_ms") and r.get("simulation_s") and None not in r] for p in directories]
    count=min(map(len,rows))
    if not count:raise ValueError("No measurable common frames")
    paired=[r[:count] for r in rows]
    ids=[[int(r["frame"]) for r in group] for group in paired]
    if ids[0]!=ids[1] or ids[0]!=list(range(ids[0][0],ids[0][0]+count)):raise ValueError("Runs do not share an identical contiguous leading measured frame sequence")
    for a,b in zip(*paired):
        times=[float(a["simulation_s"]),float(b["simulation_s"])]
        if not all(math.isfinite(t) for t in times) or abs(times[0]-times[1])>1e-5:raise ValueError("Simulation time differs at frame "+a["frame"])
        if any(not math.isfinite(float(r["frame_ms"])) or float(r["frame_ms"])<=0 for r in (a,b)):raise ValueError("Invalid measured frame duration")
    summaries=[summarize_frames(p,r) for p,r in zip(directories,paired)]
    result={"kind":"matched_input_prefix_not_certified_visual_parity","common_frames":count,"frame_id_range":[ids[0][0],ids[0][-1]],
            "simulation_range_s":summaries[0]["simulation_range_s"],"settings":{k:settings[k] for k in keys},
            "first_over_second_fps":summaries[0]["timing"]["average_fps"]/summaries[1]["timing"]["average_fps"],
            "runs":[{"path":str(p),"backend":i["backend"],"commit":m.get("commit"),"jar_sha256":m.get("jar_sha256"),"gpu_scope":i.get("gpu_timing_scope",i.get("gpu_timing")),"all_measured_frames":len(all_rows),**summary} for p,i,m,all_rows,summary in zip(directories,identities,metadata,rows,summaries)],
            "limits":"Equal scene inputs, actual resolutions and MSAA do not establish visual equivalence. GPU timestamp scopes differ by backend; FPS ratio uses full CPU frame periods only. A single prefix is descriptive, not a repeated-trial confidence estimate."}
    output.mkdir(parents=True,exist_ok=True);save(output/"run-comparison.json",result)
    maximum=max(float(r["frame_ms"]) for group in paired for r in group);lines=[]
    for group,color in zip(paired,("#1259a7","#b53c22")):
        values=sorted(float(r["frame_ms"]) for r in group)
        points=" ".join(f"{40+n/max(1,count-1)*720:.2f},{260-v/maximum*220:.2f}" for n,v in enumerate(values))
        lines.append(f'<polyline points="{points}" fill="none" stroke="{color}"/>')
    svg=f'<svg xmlns="http://www.w3.org/2000/svg" width="800" height="310"><rect width="100%" height="100%" fill="white"/><text x="40" y="20">Matched-input frame-time distribution: {count} frames; max {maximum:.3f} ms</text><path d="M40 40V260H760" fill="none" stroke="black"/>{"".join(lines)}<text x="40" y="280">0th percentile</text><text x="650" y="280">100th percentile</text><text x="40" y="302" fill="#1259a7">First run</text><text x="180" y="302" fill="#b53c22">Second run</text></svg>'
    (output/"distribution.svg").write_text(svg,encoding="utf-8")
    return result


def plan(args):
    commands=[]
    for width,height in ((1280,720),(1920,1080)):
        for scene in SCENES:
            for repetition in range(1,6):
                order=("opengl","vulkan") if repetition%2 else ("vulkan","opengl")
                for backend in order:
                    root=getattr(args,backend+"_root").resolve()
                    output=args.output.resolve()/f"{backend}-{scene}-{height}-high-r{repetition}"
                    commands.append([sys.executable,str(root/"tools/benchmark.py"),"run","--backend",backend,"--root",str(root),"--output",str(output),"--scenario",scene,"--width",str(width),"--height",str(height),"--quality","high","--warmup","10","--seconds","120","--timeout","600","--comparison",args.comparison])
    print(json.dumps({"status":"proposed_not_executed","requires":"Successful serial progressive checks, visual equivalence review, stable thermal/power state before each run","commands":commands},indent=2))
    return 0


def compare_images(first, second, output, tolerance=8):
    """Pixel diagnostics only; these scores cannot establish perceptual or semantic fidelity."""
    try:
        from PIL import Image, ImageChops, ImageEnhance, ImageStat
    except ImportError:
        raise SystemExit("Pillow is unavailable; retain paired captures for human review (no dependency installed)")
    if not 0 <= tolerance <= 255:raise ValueError("Pixel tolerance must be 0..255")
    output.mkdir(parents=True,exist_ok=True)
    with Image.open(first) as source_a, Image.open(second) as source_b:
        if source_a.size != source_b.size:raise ValueError("Different output resolutions cannot be compared without resampling")
        a=source_a.convert("RGB");b=source_b.convert("RGB");difference=ImageChops.difference(a,b);stats=ImageStat.Stat(difference)
        r,g,blue=difference.split();maximum=ImageChops.lighter(ImageChops.lighter(r,g),blue)
        histogram=maximum.histogram();pixels=a.width*a.height
        result={"kind":"pixel_difference_not_perceptual_quality","first":str(first),"second":str(second),"width":a.width,"height":a.height,
                "first_sha256":hashlib.sha256(first.read_bytes()).hexdigest(),"second_sha256":hashlib.sha256(second.read_bytes()).hexdigest(),
                "mae_normalized":statistics.mean(stats.mean)/255,"rmse_normalized":math.sqrt(statistics.mean(v*v for v in stats.rms))/255,
                "tolerance_rgb_0_255":tolerance,"fraction_pixels_over_tolerance":sum(histogram[tolerance+1:])/pixels}
        ImageEnhance.Brightness(difference).enhance(4).save(output/"difference.png")
    save(output/"image-comparison.json",result)
    return result


def main():
    parser=argparse.ArgumentParser(description=__doc__);sub=parser.add_subparsers(dest="action",required=True)
    p=sub.add_parser("inventory");p.add_argument("--output",type=Path,required=True)
    p=sub.add_parser("analyze");p.add_argument("directories",nargs="+",type=Path)
    p=sub.add_parser("plan");p.add_argument("--opengl-root",type=Path,required=True);p.add_argument("--vulkan-root",type=Path,required=True);p.add_argument("--output",type=Path,required=True);p.add_argument("--comparison",choices=("matched","as-implemented"),default="as-implemented")
    p=sub.add_parser("compare-images");p.add_argument("first",type=Path);p.add_argument("second",type=Path);p.add_argument("--output",type=Path,required=True);p.add_argument("--tolerance",type=int,default=8)
    p=sub.add_parser("compare-runs");p.add_argument("first",type=Path);p.add_argument("second",type=Path);p.add_argument("--output",type=Path,required=True);p.add_argument("--matched-prefix",action="store_true",required=True)
    p=sub.add_parser("run");p.add_argument("--backend",choices=("opengl","vulkan"),required=True);p.add_argument("--root",type=Path,default=ROOT);p.add_argument("--output",type=Path,required=True);p.add_argument("--jar",type=Path)
    p.add_argument("--comparison",choices=("matched","as-implemented","safety"),default="as-implemented");p.add_argument("--scenario",choices=SCENES,default="calm");p.add_argument("--width",type=int,default=1280);p.add_argument("--height",type=int,default=720);p.add_argument("--quality",choices=("low","high"),default="high");p.add_argument("--stage",choices=("init","render"),default="render")
    p.add_argument("--warmup",type=float,default=10);p.add_argument("--seconds",type=float,default=30);p.add_argument("--frames",type=int,default=0);p.add_argument("--timeout",type=float,default=300)
    for name,default in (("vsync","false"),("instrument","true"),("capture","false")):p.add_argument("--"+name,choices=("true","false"),default=default)
    p.add_argument("--dry-run",action="store_true")
    p.add_argument("--jfr",action="store_true",help="Separate diagnostic variant: record JDK Flight Recorder CPU profile; do not pool with baseline")
    args=parser.parse_args()
    if args.action=="compare-images":print(json.dumps(compare_images(args.first,args.second,args.output,args.tolerance),indent=2));return 0
    if args.action=="compare-runs":print(json.dumps(compare_runs(args.first,args.second,args.output),indent=2));return 0
    if args.action=="plan":return plan(args)
    if args.action=="inventory":args.output.parent.mkdir(parents=True,exist_ok=True);save(args.output,inventory());return 0
    if args.action=="analyze":
        for directory in args.directories:print(json.dumps(analyze_run(directory.resolve()),indent=2))
        return 0
    return run(args)


if __name__=="__main__":raise SystemExit(main())
