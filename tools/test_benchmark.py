"""CPU-only benchmark statistics, safety and asynchronous attribution checks."""
import csv
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec=importlib.util.spec_from_file_location("benchmark",Path(__file__).with_name("benchmark.py"))
benchmark=importlib.util.module_from_spec(spec);spec.loader.exec_module(benchmark)
TEMP_ROOT=Path(__file__).resolve().parents[1]/"build/benchmark-test-tmp"
TEMP_ROOT.mkdir(parents=True,exist_ok=True)


class BenchmarkChecks(unittest.TestCase):
    def test_percentiles_lows_and_stutter(self):
        result=benchmark.metrics([10]*99+[100])
        self.assertAlmostEqual(result["average_fps"],100000/1090)
        self.assertEqual(result["median_ms"],10)
        self.assertEqual(result["p99_ms"],10)
        self.assertEqual(result["one_percent_low_fps"],10)
        self.assertEqual(result["point_one_percent_low_fps"],10)
        self.assertEqual(result["over_50ms"],1)
        self.assertEqual(benchmark.metrics([]),{"frames":0})

    def test_hazard_stops_device_loss_and_native_crash(self):
        self.assertIsNotNone(benchmark.hazard("VK_ERROR_DEVICE_LOST"))
        self.assertIsNotNone(benchmark.hazard("EXCEPTION_ACCESS_VIOLATION"))
        self.assertIsNone(benchmark.hazard("BENCHMARK_RESULT complete"))

    def test_pixel_difference_has_no_resampling(self):
        try:from PIL import Image
        except ImportError:self.skipTest("Pillow unavailable; no image dependency installed")
        with tempfile.TemporaryDirectory(dir=TEMP_ROOT) as temporary:
            directory=Path(temporary);first=directory/"a.png";second=directory/"b.png"
            Image.new("RGB",(2,1),(0,0,0)).save(first)
            changed=Image.new("RGB",(2,1),(0,0,0));changed.putpixel((0,0),(255,255,255));changed.save(second)
            result=benchmark.compare_images(first,second,directory/"difference",8)
            self.assertEqual(result["mae_normalized"],.5)
            self.assertEqual(result["fraction_pixels_over_tolerance"],.5)
            Image.new("RGB",(1,1),(0,0,0)).save(second)
            with self.assertRaises(ValueError):benchmark.compare_images(first,second,directory/"bad")

    def test_gpu_join_excludes_warmup_and_capture(self):
        with tempfile.TemporaryDirectory(dir=TEMP_ROOT) as temporary:
            directory=Path(temporary)
            (directory/"frames.csv").write_text("frame,phase,simulation_s,frame_ms,main_cpu_ms,update_ms,render_ms,wait_ms\n0,warmup,0,500,2,1,2,1\n1,measure,.016,20,2,1,2,1\n2,capture,.032,1000,2,1,2,1\n3,measure,.05,10,2,1,2,1\n4,measure,.06\n",encoding="utf-8")
            (directory/"gpu.csv").write_text("frame,gpu_ms,prepare_ms\n0,100,99\n1,5,0\n2,800,799\n",encoding="utf-8")
            result=benchmark.analyze_run(directory)
            self.assertEqual(result["timing"]["frames"],2)
            self.assertEqual(result["gpu"]["frames"],1)
            self.assertEqual(result["gpu"]["median_ms"],5)
            self.assertEqual(result["gpu_passes"]["prepare_ms"],{"frames":1,"zero_frames":1,"mean_ms":0,"p95_ms":0})
            self.assertTrue((directory/"distribution.svg").is_file())

    def test_compare_requires_matching_spec_camera_and_frame_sequence(self):
        with tempfile.TemporaryDirectory(dir=TEMP_ROOT) as temporary:
            root=Path(temporary);a=root/"a";b=root/"b";a.mkdir();b.mkdir()
            settings=dict(scenario="calm",width=1280,height=720,quality="high",vsync="false",instrument="true",warmup=5,capture="false",stage="render")
            identity=dict(status="complete",backend="opengl",device="GPU",seed=72831,spec_version=2,fixture_version=2,fixed_step_s=.016666668,camera_near=.08,camera_far=650,camera_fov=75,texture_quality=2,anisotropy=4,scale_percent=100,graphics_settings={"WATER":1},visible=True,vsync=False,quality="high",scenario="calm",warmup_frames=300,output_width=1280,output_height=720,internal_width=1280,internal_height=720,actual_msaa=4)
            meta=dict(status="complete",backend="opengl",settings=settings,spec_sha256="same",environment={"java":{"stderr":"same runtime"}})
            for directory in (a,b):
                (directory/"run.json").write_text(json.dumps(meta),encoding="utf-8")
                (directory/"identity.json").write_text(json.dumps(identity),encoding="utf-8")
                (directory/"frames.csv").write_text("frame,phase,simulation_s,frame_ms\n300,measure,5,10\n301,measure,5.01666667,20\n",encoding="utf-8")
            serialized=dict(identity,camera_near=.07999999821186066,fixed_step_s=.01666666753590107)
            (b/"identity.json").write_text(json.dumps(serialized),encoding="utf-8")
            result=benchmark.compare_runs(a,b,root/"out")
            self.assertEqual(result["common_frames"],2)
            self.assertEqual(result["first_over_second_fps"],1)
            for field,value in (("camera_far",600),("camera_near",.09),("fixed_step_s",.02),("spec_version",1),("graphics_settings",{}),("fixture_version",None)):
                changed=dict(identity);changed[field]=value
                (b/"identity.json").write_text(json.dumps(changed),encoding="utf-8")
                with self.assertRaises(ValueError):benchmark.compare_runs(a,b,root/"out")
            (b/"identity.json").write_text(json.dumps(identity),encoding="utf-8")
            (b/"frames.csv").write_text("frame,phase,simulation_s,frame_ms\n300,measure,5,10\n301,measure,5.5,20\n",encoding="utf-8")
            with self.assertRaises(ValueError):benchmark.compare_runs(a,b,root/"out")
            (b/"run.json").write_text(json.dumps({**meta,"spec_sha256":"different"}),encoding="utf-8")
            with self.assertRaises(ValueError):benchmark.compare_runs(a,b,root/"out")

    def test_safety_latch_blocks_before_launch(self):
        from types import SimpleNamespace
        from unittest.mock import patch
        with tempfile.TemporaryDirectory(dir=TEMP_ROOT) as temporary:
            root=Path(temporary);output=root/"build/results/run"
            output.parent.mkdir(parents=True);(output.parent/"STOP-vulkan.json").write_text('{}')
            args=SimpleNamespace(root=root,output=output,jar=None,backend="vulkan",dry_run=False,scenario="calm",width=320,height=180,warmup=0,seconds=1,frames=1,quality="low",vsync="false",instrument="true",capture="false",stage="render")
            with patch.object(benchmark.subprocess,"Popen") as launch:
                with self.assertRaises(SystemExit):benchmark.run(args)
                launch.assert_not_called()

    def test_jfr_is_an_explicit_diagnostic_variant(self):
        from types import SimpleNamespace
        args=SimpleNamespace(root=TEMP_ROOT,output=TEMP_ROOT/"profile",jar=None,scenario="calm",width=1280,height=720,warmup=2,seconds=10,frames=0,quality="high",vsync="false",instrument="true",capture="false",stage="render",jfr=False)
        command,_=benchmark.native_command(args);self.assertFalse(any("StartFlightRecording" in item for item in command))
        args.jfr=True;command,_=benchmark.native_command(args);self.assertEqual(sum("StartFlightRecording" in item for item in command),1)


if __name__=="__main__":unittest.main()
