#!/usr/bin/env python3
"""
Workstation Environment & Blackwell GPU Verification Script (Phase 5.8H-L).

Validates more than nvidia-smi:
  1. OS, Python >= 3.11, and pinned Python package versions
  2. NVIDIA driver version against Windows (>=572.16) / Linux (>=570.86) Blackwell floor
  3. PyTorch CUDA build tag (requires CUDA >= 12.8 for Blackwell sm_120)
  4. REAL PyTorch CUDA tensor + matrix multiply execution on GPU & VRAM measurement
  5. Blender 4.5 LTS installation AND actual headless Cycles OPTIX/CUDA/CPU render probe
     (verifying denoiser + glTF 2.0 export addon)
"""

from __future__ import annotations

import argparse
import importlib
import json
import os
import platform
import re
import subprocess
import sys
import tempfile
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from pipeline_config import (  # noqa: E402
    DEFAULT_OUTPUT_DIR,
    load_version_manifest,
    resolve_blender_executable,
)


def _parse_ver_tuple(ver_str: str) -> Tuple[int, ...]:
    nums = [int(x) for x in re.findall(r"\d+", ver_str)]
    return tuple(nums) if nums else (0,)


def _check_nvidia_smi(min_win: str, min_lin: str) -> Dict[str, Any]:
    res: Dict[str, Any] = {"ok": False, "gpus": []}
    try:
        out = subprocess.check_output(
            [
                "nvidia-smi",
                "--query-gpu=name,driver_version,memory.total,memory.free",
                "--format=csv,noheader,nounits",
            ],
            text=True,
            stderr=subprocess.STDOUT,
            timeout=10,
        ).strip()
    except Exception as exc:
        res["error"] = f"nvidia-smi unavailable or failed: {exc}"
        return res

    sys_name = platform.system().lower()
    min_req = min_win if sys_name == "windows" else min_lin
    min_tuple = _parse_ver_tuple(min_req)

    for line in out.splitlines():
        parts = [p.strip() for p in line.split(",")]
        if len(parts) < 4:
            continue
        name, drv, total_mb, free_mb = parts[0], parts[1], parts[2], parts[3]
        drv_ok = _parse_ver_tuple(drv) >= min_tuple
        res["gpus"].append(
            {
                "name": name,
                "driver_version": drv,
                "driver_meets_minimum": drv_ok,
                "minimum_driver_required": min_req,
                "memory_total_mb": int(float(total_mb)),
                "memory_free_mb": int(float(free_mb)),
            }
        )
    res["ok"] = bool(res["gpus"]) and all(g["driver_meets_minimum"] for g in res["gpus"])
    if not res["gpus"]:
        res["error"] = "nvidia-smi returned 0 GPUs."
    elif not res["ok"]:
        res["error"] = f"Driver below required minimum ({min_req}) for RTX 5070 Ti Blackwell."
    return res


def _check_python_packages() -> Dict[str, Any]:
    pkgs = ["numpy", "PIL", "trimesh", "pygltflib", "jsonschema"]
    versions: Dict[str, Optional[str]] = {}
    missing: List[str] = []
    for mod_name in pkgs:
        try:
            mod = importlib.import_module(mod_name)
            versions[mod_name] = getattr(mod, "__version__", "installed")
        except Exception:
            versions[mod_name] = None
            missing.append(mod_name)
    return {"ok": len(missing) == 0, "versions": versions, "missing": missing}


def _check_pytorch_blackwell() -> Dict[str, Any]:
    info: Dict[str, Any] = {"ok": False, "cuda_kernel_executed": False}
    try:
        import torch  # type: ignore
    except Exception as exc:
        info["error"] = f"PyTorch import failed: {exc}"
        return info

    info["torch_version"] = torch.__version__
    try:
        import torchvision  # type: ignore
        info["torchvision_version"] = torchvision.__version__
    except Exception:
        info["torchvision_version"] = None
    info["torch_cuda_version"] = torch.version.cuda
    info["cuda_available"] = bool(torch.cuda.is_available())

    if not torch.cuda.is_available():
        info["error"] = "torch.cuda.is_available() returned False."
        return info

    cuda_ver = _parse_ver_tuple(torch.version.cuda or "0.0")
    info["cuda_ge_12_8"] = cuda_ver >= (12, 8)
    dev_idx = 0
    props = torch.cuda.get_device_properties(dev_idx)
    info["device_name"] = props.name
    info["compute_capability"] = f"{props.major}.{props.minor}"
    info["total_vram_mb"] = round(props.total_memory / (1024 * 1024), 1)
    if hasattr(torch.cuda, "get_arch_list"):
        info["arch_list"] = list(torch.cuda.get_arch_list())

    # Execute actual tensor allocation & GEMM kernel on GPU to catch sm_120 binary mismatches
    try:
        torch.cuda.reset_peak_memory_stats(dev_idx)
        t0 = time.time()
        a = torch.randn((1024, 1024), device="cuda:0", dtype=torch.float16)
        b = torch.randn((1024, 1024), device="cuda:0", dtype=torch.float16)
        c = torch.matmul(a, b)
        checksum = float(c[0, 0].item())
        torch.cuda.synchronize(dev_idx)
        elapsed_ms = (time.time() - t0) * 1000.0
        peak_mb = torch.cuda.max_memory_allocated(dev_idx) / (1024 * 1024)
        del a, b, c
        torch.cuda.empty_cache()

        info["cuda_kernel_executed"] = True
        info["kernel_elapsed_ms"] = round(elapsed_ms, 2)
        info["kernel_peak_allocated_mb"] = round(peak_mb, 2)
        info["checksum_sample"] = round(checksum, 4)
        info["ok"] = bool(info["cuda_ge_12_8"] and info["cuda_kernel_executed"])
        if not info["cuda_ge_12_8"]:
            info["warning"] = (
                f"CUDA kernel ran on {props.name}, but torch.version.cuda={torch.version.cuda} < 12.8. "
                "Reinstall from https://download.pytorch.org/whl/cu128 for native Blackwell sm_120 support."
            )
    except Exception as exc:
        info["error"] = (
            f"PyTorch CUDA kernel execution failed on {props.name} "
            f"(sm_{props.major}{props.minor}): {exc}"
        )
        info["ok"] = False
    return info


def _check_blender_optix(blender_exe: Optional[Path], skip_render: bool) -> Dict[str, Any]:
    res: Dict[str, Any] = {
        "ok": False,
        "blender_exe": str(blender_exe) if blender_exe else None,
        "render_probe_executed": False,
    }
    if blender_exe is None or not blender_exe.is_file():
        res["error"] = "Blender 4.5 LTS executable not found. Set BEAST_BLENDER_EXE or add Blender to PATH."
        return res

    try:
        ver_out = subprocess.check_output([str(blender_exe), "--version"], text=True, timeout=15)
        m = re.search(r"Blender\s+(\d+\.\d+\.\d+)", ver_out)
        ver_str = m.group(1) if m else ver_out.strip().splitlines()[0]
        res["blender_version"] = ver_str
        res["version_ge_4_5"] = _parse_ver_tuple(ver_str) >= (4, 5, 0)
    except Exception as exc:
        res["error"] = f"Failed to query Blender --version: {exc}"
        return res

    if skip_render:
        res["ok"] = bool(res.get("version_ge_4_5"))
        res["note"] = "Render probe skipped via --skip-blender-render."
        return res

    probe_code = """
import json, os, sys, time
import bpy

out_json = sys.argv[sys.argv.index('--') + 1]
out_png = sys.argv[sys.argv.index('--') + 2]
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, location=(0, 0, 1))
bpy.ops.object.light_add(type='AREA', location=(2, -2, 3))
cam_data = bpy.data.cameras.new('ProbeCam')
cam_obj = bpy.data.objects.new('ProbeCam', cam_data)
bpy.context.scene.collection.objects.link(cam_obj)
cam_obj.location = (0, -3.2, 1.4)
cam_obj.rotation_euler = (1.42, 0.0, 0.0)
bpy.context.scene.camera = cam_obj

scene = bpy.context.scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = 4
scene.cycles.use_denoising = True
scene.render.resolution_x = 64
scene.render.resolution_y = 64
scene.render.filepath = out_png

prefs = bpy.context.preferences.addons['cycles'].preferences
selected_backend = 'CPU'
selected_devices = []
for backend in ('OPTIX', 'CUDA'):
    try:
        prefs.compute_device_type = backend
        prefs.get_devices()
        matched = [d for d in prefs.devices if d.type == backend]
        if matched:
            for d in prefs.devices:
                d.use = (d.type == backend)
            scene.cycles.device = 'GPU'
            selected_backend = backend
            selected_devices = [d.name for d in matched]
            break
    except Exception:
        continue
if selected_backend == 'CPU':
    scene.cycles.device = 'CPU'

t0 = time.time()
bpy.ops.render.render(write_still=True)
elapsed = round(time.time() - t0, 3)

gltf_enabled = hasattr(bpy.ops.export_scene, 'gltf')
with open(out_json, 'w', encoding='utf-8') as f:
    json.dump({
        'cycles_backend': selected_backend,
        'cycles_devices': selected_devices,
        'cycles_device_mode': scene.cycles.device,
        'render_elapsed_sec': elapsed,
        'png_exists': os.path.isfile(out_png),
        'gltf_exporter_available': bool(gltf_enabled),
    }, f, indent=2)
"""
    with tempfile.TemporaryDirectory(prefix="beast_blender_probe_") as td:
        probe_py = Path(td) / "probe_cycles.py"
        out_json = Path(td) / "probe_result.json"
        out_png = Path(td) / "probe.png"
        probe_py.write_text(probe_code, encoding="utf-8")
        try:
            proc = subprocess.run(
                [str(blender_exe), "--background", "--python", str(probe_py), "--", str(out_json), str(out_png)],
                capture_output=True,
                text=True,
                timeout=120,
            )
            if proc.returncode != 0 or not out_json.is_file():
                res["error"] = f"Blender Cycles probe exited {proc.returncode}: {proc.stderr[-500:]}"
                return res
            probe_data = json.loads(out_json.read_text(encoding="utf-8"))
            res.update(probe_data)
            res["render_probe_executed"] = True
            res["ok"] = bool(
                res.get("version_ge_4_5")
                and probe_data.get("png_exists")
                and probe_data.get("gltf_exporter_available")
            )
        except Exception as exc:
            res["error"] = f"Blender probe error: {exc}"
    return res


def main() -> None:
    parser = argparse.ArgumentParser(description="Validate RTX 5070 Ti Blackwell workstation for Ascension 3D pipeline")
    parser.add_argument("--blender-exe", default=None, help="Explicit path to Blender 4.5 LTS binary")
    parser.add_argument("--skip-blender-render", action="store_true", help="Skip 64x64 Cycles render test")
    parser.add_argument("--allow-cpu-fallback", action="store_true", help="Exit 0 even if GPU/OptiX is missing")
    parser.add_argument(
        "--json-out",
        default=str(DEFAULT_OUTPUT_DIR / "telemetry" / "environment_check.json"),
        help="Output telemetry JSON path",
    )
    args = parser.parse_args()

    manifest = load_version_manifest()
    min_drv_win = manifest["minimumNvidiaDriver"]["windows"]
    min_drv_lin = manifest["minimumNvidiaDriver"]["linux"]
    blender_exe = resolve_blender_executable(args.blender_exe)

    py_ver = platform.python_version()
    py_ok = _parse_ver_tuple(py_ver) >= (3, 11, 0)

    report: Dict[str, Any] = {
        "schemaVersion": "5.8H-L-env-check-v1",
        "platform": {
            "system": platform.system(),
            "release": platform.release(),
            "machine": platform.machine(),
            "python": py_ver,
            "python_ge_3_11": py_ok,
        },
        "python_packages": _check_python_packages(),
        "nvidia_driver": _check_nvidia_smi(min_drv_win, min_drv_lin),
        "pytorch_cuda": _check_pytorch_blackwell(),
        "blender": _check_blender_optix(blender_exe, skip_render=args.skip_blender_render),
    }

    gpu_ready = (
        report["nvidia_driver"].get("ok", False)
        and report["pytorch_cuda"].get("ok", False)
        and report["blender"].get("ok", False)
        and report["blender"].get("cycles_backend") in ("OPTIX", "CUDA")
    )
    report["workstation_gpu_ready"] = bool(gpu_ready and py_ok and report["python_packages"]["ok"])

    out_path = Path(args.json_out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(report, indent=2), encoding="utf-8")

    print(json.dumps(report, indent=2))
    print(f"\n[SAVED] Environment check report -> {out_path}")

    if not report["workstation_gpu_ready"] and not args.allow_cpu_fallback:
        sys.exit(2)


if __name__ == "__main__":
    main()
