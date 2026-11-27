#!/usr/bin/env python3
"""Native X11 keyboard/mouse smoke test; normal game, no domain automation.

Run on a 1600x900 local display with Python3 and libX11/libXtst installed.
FIFTH_TIDE_XTEST_LIBRARY may point to a locally extracted libXtst.so.6.
All generated files and saves stay in build/input-smoke.
"""
from pathlib import Path
import ctypes as C
import ctypes.util
import os
import math
import shutil
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / "mariana.jar"
if not JAR.is_file():
    raise SystemExit("Build the distribution JAR with python3 tools/build.py --root")
OUT = ROOT / "build/input-smoke"
OUT.mkdir(parents=True, exist_ok=True)
results = []
seen = set(OUT.glob("capture-*.txt"))
X = C.CDLL(ctypes.util.find_library("X11"))
T = C.CDLL(os.environ.get("FIFTH_TIDE_XTEST_LIBRARY") or ctypes.util.find_library("Xtst") or "libXtst.so.6")
X.XOpenDisplay.argtypes = [C.c_char_p]; X.XOpenDisplay.restype = C.c_void_p
X.XFlush.argtypes = [C.c_void_p]
X.XStringToKeysym.argtypes = [C.c_char_p]; X.XStringToKeysym.restype = C.c_ulong
X.XKeysymToKeycode.argtypes = [C.c_void_p, C.c_ulong]; X.XKeysymToKeycode.restype = C.c_ubyte
T.XTestFakeKeyEvent.argtypes = [C.c_void_p,C.c_uint,C.c_int,C.c_ulong]
T.XTestFakeButtonEvent.argtypes = [C.c_void_p,C.c_uint,C.c_int,C.c_ulong]
T.XTestFakeMotionEvent.argtypes = [C.c_void_p,C.c_int,C.c_int,C.c_int,C.c_ulong]
T.XTestFakeRelativeMotionEvent.argtypes = [C.c_void_p,C.c_int,C.c_int,C.c_ulong]
display = X.XOpenDisplay(None)
if not display:
    raise SystemExit("Could not open DISPLAY")

def flush(): X.XFlush(display)
def press(symbol, down):
    code = X.XKeysymToKeycode(display, X.XStringToKeysym(symbol.encode()))
    if not code: raise RuntimeError("No keycode for " + symbol)
    T.XTestFakeKeyEvent(display, code, down, 0); flush()
def key(symbol):
    press(symbol, 1); time.sleep(.11); press(symbol, 0); time.sleep(.10)
def check(condition, label):
    if not condition: raise AssertionError(label)
    results.append("PASS " + label); print(results[-1], flush=True)
def capture(name):
    key("F12")
    end = time.monotonic() + 10
    while time.monotonic() < end:
        files = sorted(set(OUT.glob("capture-*.txt")) - seen)
        if files:
            f = files[-1]; seen.add(f); time.sleep(.04)
            state = dict(line.split("=",1) for line in f.read_text().splitlines() if "=" in line)
            shutil.copy2(f, OUT/(name+".txt")); shutil.copy2(f.with_suffix(".png"), OUT/(name+".png"))
            return state
        time.sleep(.1)
    raise RuntimeError("F12 did not produce " + name)
def num(state,key): return float(state[key])

def aim_at_spot(state, name):
    positions=[]
    for k,v in state.items():
        if k.startswith("spot_"):
            x,z=map(float,v.split(","))
            distance=math.hypot(x-num(state,"playerX"),z-num(state,"playerZ"))
            if distance<=10.0: positions.append((distance,k,x,z))
    if not positions: raise AssertionError("No reachable shoal in capture telemetry")
    _,key_name,x,z=min(positions)
    for attempt in range(4):
        dx=x-num(state,"playerX");dz=z-num(state,"playerZ")
        desired_yaw=math.degrees(math.atan2(dx,-dz))
        desired_pitch=math.degrees(math.atan2(-2.53,math.hypot(dx,dz)))
        yaw_delta=(desired_yaw-num(state,"yaw")+180)%360-180
        mx=round(yaw_delta/.13);my=round((num(state,"pitch")-desired_pitch)/.13)
        T.XTestFakeRelativeMotionEvent(display,mx,my,0);flush();time.sleep(.2)
        state=capture(name+"-"+str(attempt))
        if int(state["targetSpot"])>=0: return state
    raise AssertionError("Native aim did not acquire a fishing target: "+repr(state))

save = OUT / "save"; save.mkdir(exist_ok=True)
(save/"save.properties").unlink(missing_ok=True)
log = open(OUT/"game.log","w")
game = subprocess.Popen(["java","-Xmx3G","-jar",str(JAR),"--mute","--size","1280x720",
                         "--save-dir",str(save),"--screenshots",str(OUT)],cwd=ROOT,stdout=log,stderr=subprocess.STDOUT)
try:
    deadline = time.monotonic()+30
    while time.monotonic()<deadline:
        if game.poll() is not None: raise RuntimeError("Game exited: " +(OUT/"game.log").read_text())
        if "MARIANA ready" in (OUT/"game.log").read_text(): break
        time.sleep(.2)
    time.sleep(.8)
    T.XTestFakeMotionEvent(display,-1,800,400,0)
    T.XTestFakeButtonEvent(display,1,1,0);T.XTestFakeButtonEvent(display,1,0,0);flush();time.sleep(.2)
    title=capture("input-01-title")
    check(title["title"]=="true","Title screen receives native keyboard input")
    key("Return");time.sleep(.4)
    story=capture("input-02-story")
    check(story["phase"]=="STORY","Enter starts a new campaign story")
    key("Return");time.sleep(.5)
    before=capture("input-03-before")
    check(before["phase"]=="PLAYING","Enter starts live first-person gameplay")
    press("w",1);press("d",1);time.sleep(.8);press("d",0);press("w",0);time.sleep(.2)
    moved=capture("input-04-moved")
    check(num(moved,"playerX")>num(before,"playerX")+.25,"D moves right through the native GLFW input path")
    check(num(moved,"playerZ")<num(before,"playerZ")-.25,"W moves forward through the native GLFW input path")
    T.XTestFakeRelativeMotionEvent(display,120,-15,0);flush();time.sleep(.3)
    looked=capture("input-05-look")
    check(abs(num(looked,"yaw")-num(moved,"yaw"))>.5,"Native mouse motion rotates the first-person camera")
    aimed=aim_at_spot(looked,"input-05a-aim")
    check(int(aimed["targetSpot"])>=0,"Native camera aiming acquires a visible fishing spot")
    count_before=int(aimed["catchCount"])
    key("e");time.sleep(.12)
    cast=capture("input-05b-cast")
    check(cast["fishing"] in ("WAITING","STRIKE"),"E casts a fishing line through normal player input")
    deadline=time.monotonic()+20
    attempt=0
    while cast["fishing"]!="STRIKE" and time.monotonic()<deadline:
        time.sleep(.1);attempt+=1;cast=capture("input-fishing-probe-"+str(attempt))
        if cast["fishing"]=="NONE": raise AssertionError("Fishing ended before a bite could be hooked")
    check(cast["fishing"]=="STRIKE","A bite opens the actual quick-time hook window")
    key("space");time.sleep(.15)
    caught=capture("input-05c-caught")
    check(int(caught["catchCount"])==count_before+1,"Space during the bite catches a real fish")
    aimed_again=aim_at_spot(caught,"input-05d-recast-aim")
    key("e");time.sleep(.1)
    recast=capture("input-05e-recast")
    check(recast["fishing"] in ("WAITING","STRIKE"),"A second cast can be started after a catch")
    key("q");time.sleep(.1)
    cancelled=capture("input-05f-cancelled")
    check(cancelled["fishing"]=="NONE" and int(cancelled["catchCount"])==int(caught["catchCount"]),
          "Q releases the line without granting or losing an already caught fish")
    key("Escape");time.sleep(.3)
    paused=capture("input-06-paused")
    check(paused["paused"]=="true","Escape activates the pause state")
    press("w",1);time.sleep(.6);press("w",0)
    held=capture("input-07-paused-held")
    check(abs(num(held,"playerX")-num(paused,"playerX"))<.0001 and abs(num(held,"playerZ")-num(paused,"playerZ"))<.0001,
          "Pause freezes movement even while W is held")
    check(abs(num(held,"timeRemaining")-num(paused,"timeRemaining"))<.0001,"Pause freezes the simulation clock")
    check((save/"save.properties").is_file(),"Pause writes an isolated dawn checkpoint")
    key("Escape");time.sleep(.2);key("F1");time.sleep(.2)
    help_state=capture("input-08-help")
    check(help_state["help"]=="true","F1 opens the controls overlay")
    key("F1");key("v");key("m");time.sleep(.2);capture("input-09-comfort")
    check(game.poll() is None,"Help, camera comfort, and mute shortcuts keep the game running")
except BaseException as e:
    results.append("FAIL "+repr(e));print(results[-1],flush=True);raise
finally:
    (OUT/"input-result.txt").write_text("\n".join(results)+"\n")
    game.terminate()
    try: game.wait(timeout=3)
    except subprocess.TimeoutExpired: game.kill()
    log.close()
