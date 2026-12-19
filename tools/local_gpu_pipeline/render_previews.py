#!/usr/bin/env python3
"""
Local GPU Pipeline — Step 3: Cycles OptiX Multi-Angle & 4-Mode Preview Renderer (Phase 5.8H-L).

Renders actual GPU-raytraced Cycles previews (preferring NVIDIA OPTIX + OPENIMAGEDENOISE on RTX 5070 Ti,
with logged CUDA/CPU fallback) for:
  - 4 anatomical modes: `natural`, `muscle_highlight`, `ecorche`, `skeleton`
  - Multi-angle cameras: `front`, `three_quarter`, `side`, `rear`
  - Exact `240x150` Android card thumbnails (`thumb_ex_<exerciseId>.png`)
  - Composite Pillow review sheet per exercise (avoiding Windows convert.exe conflicts)
"""

from __future__ import annotations

import argparse
import json
import math
import subprocess
import sys
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from pipeline_config import TelemetryRecorder, build_pipeline_paths  # noqa: E402

IN_BLENDER = False
try:
    import bpy  # type: ignore
    from mathutils import Vector  # type: ignore

    IN_BLENDER = True
except ImportError:
    pass


MODES = ("natural", "muscle_highlight", "ecorche", "skeleton")
CAMERA_ANGLES = {
    "front": (0.0, -2.55, 1.05),
    "three_quarter": (1.65, -2.05, 1.15),
    "side": (2.65, 0.0, 1.02),
    "rear": (0.0, 2.65, 1.10),
}


def _cli_argv() -> List[str]:
    if "--" in sys.argv:
        return sys.argv[sys.argv.index("--") + 1 :]
    return sys.argv[1:]


def _parse_args() -> argparse.Namespace:
    ap = argparse.ArgumentParser(description="Render GPU Cycles OptiX previews and 240x150 thumbnails")
    ap.add_argument("--input-dir", default=None)
    ap.add_argument("--output-dir", default=None)
    ap.add_argument("--work-dir", default=None)
    ap.add_argument("--exercises", nargs="+", default=["barbell_back_squat", "forearm_plank"])
    ap.add_argument("--samples", type=int, default=32)
    ap.add_argument("--resolution", type=int, default=768, help="Square preview frame size in pixels")
    ap.add_argument("--device", default=None, choices=["OPTIX", "CUDA", "CPU", "AUTO"])
    ap.add_argument("--blender-exe", default=None)
    return ap.parse_args(_cli_argv())


def _configure_cycles_optix(scene: Any, requested: str, samples: int) -> Tuple[str, List[str]]:
    scene.render.engine = "CYCLES"
    scene.cycles.samples = samples
    scene.cycles.use_adaptive_sampling = True
    scene.cycles.use_denoising = True
    if hasattr(scene.cycles, "denoiser"):
        scene.cycles.denoiser = "OPENIMAGEDENOISE"
    scene.cycles.max_bounces = 6
    scene.cycles.diffuse_bounces = 3
    scene.cycles.glossy_bounces = 3
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.25

    req = requested.upper()
    order = ("OPTIX", "CUDA") if req in ("AUTO", "OPTIX") else (("CUDA",) if req == "CUDA" else ())
    scene.cycles.device = "CPU"
    chosen = "CPU"
    devs: List[str] = []
    if order:
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            for backend in order:
                try:
                    prefs.compute_device_type = backend
                    prefs.get_devices()
                    matched = [d for d in prefs.devices if d.type == backend]
                    if matched:
                        for d in prefs.devices:
                            d.use = (d.type == backend)
                        scene.cycles.device = "GPU"
                        chosen = backend
                        devs = [d.name for d in matched]
                        break
                except Exception:
                    continue
        except Exception:
            chosen = "CPU"
    if req == "OPTIX" and chosen != req:
        raise RuntimeError("OptiX requested but unavailable")
    return chosen, devs


def _setup_studio_lighting_and_cam(scene: Any) -> Any:
    world = bpy.data.worlds.get("StudioPreviewWorld") or bpy.data.worlds.new("StudioPreviewWorld")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Color"].default_value = (0.045, 0.052, 0.068, 1.0)
    bg.inputs["Strength"].default_value = 0.85
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    lcol = bpy.data.collections.get("PreviewStudioRig") or bpy.data.collections.new("PreviewStudioRig")
    if lcol.name not in scene.collection.children:
        scene.collection.children.link(lcol)

    def _area(name: str, loc: Tuple[float, float, float], energy: float, color: Tuple[float, float, float], sx: float):
        if name in bpy.data.objects:
            return
        ld = bpy.data.lights.new(name, type="AREA")
        ld.energy = energy
        ld.color = color
        ld.size = sx
        lo = bpy.data.objects.new(name, ld)
        lo.location = Vector(loc)
        lo.rotation_euler = (Vector((0.0, 0.0, 0.90)) - lo.location).to_track_quat("-Z", "Y").to_euler()
        lcol.objects.link(lo)

    _area("StudioKey", (2.4, -2.6, 2.8), 180.0, (1.0, 0.96, 0.90), 1.6)
    _area("StudioFill", (-2.6, -1.8, 1.9), 85.0, (0.78, 0.88, 1.0), 2.2)
    _area("StudioRim", (0.0, 2.8, 2.5), 140.0, (0.95, 0.97, 1.0), 1.8)

    cam_obj = bpy.data.objects.get("PreviewStudioCam")
    if cam_obj is None:
        cd = bpy.data.cameras.new("PreviewStudioCam")
        cd.lens = 52.0
        cd.clip_start = 0.02
        cam_obj = bpy.data.objects.new("PreviewStudioCam", cd)
        lcol.objects.link(cam_obj)
    scene.camera = cam_obj
    return cam_obj


def _apply_visualization_mode(mode: str) -> None:
    """Switch material parameters and collection visibility cleanly between all 4 modes."""
    body = bpy.data.objects.get("AscensionHumanBody")
    ecorche = bpy.data.objects.get("Human_Ecorche_Overlay")
    skel_col = bpy.data.collections.get("AscensionSkeletonLayer")

    is_ecorche = mode == "ecorche"
    is_skel = mode == "skeleton"
    is_highlight = mode == "muscle_highlight"

    if body is not None:
        body.hide_render = is_ecorche
        body.hide_viewport = is_ecorche
        for mat in body.data.materials:
            if not mat or not mat.use_nodes:
                continue
            bsdf = mat.node_tree.nodes.get("Principled BSDF")
            if not bsdf:
                continue
            if is_skel:
                # Translucent neutral silhouette during Skeleton inspection
                if "Alpha" in bsdf.inputs:
                    bsdf.inputs["Alpha"].default_value = 0.20
                mat.blend_method = "BLEND" if hasattr(mat, "blend_method") else mat.blend_method
                bsdf.inputs["Base Color"].default_value = (0.32, 0.36, 0.42, 1.0)
                if "Emission Strength" in bsdf.inputs:
                    bsdf.inputs["Emission Strength"].default_value = 0.0
            else:
                if "Alpha" in bsdf.inputs:
                    bsdf.inputs["Alpha"].default_value = 1.0
                if hasattr(mat, "blend_method"):
                    mat.blend_method = "OPAQUE"
                if mat.name.startswith("mat_muscle_primary_"):
                    if is_highlight:
                        bsdf.inputs["Base Color"].default_value = (0.96, 0.62, 0.04, 1.0)
                        if "Emission Color" in bsdf.inputs:
                            bsdf.inputs["Emission Color"].default_value = (0.34, 0.18, 0.01, 1.0)
                            bsdf.inputs["Emission Strength"].default_value = 1.0
                    else:
                        bsdf.inputs["Base Color"].default_value = (0.56, 0.38, 0.28, 1.0)
                        if "Emission Strength" in bsdf.inputs:
                            bsdf.inputs["Emission Strength"].default_value = 0.0
                elif mat.name.startswith("mat_muscle_secondary_"):
                    if is_highlight:
                        bsdf.inputs["Base Color"].default_value = (0.22, 0.74, 0.97, 1.0)
                        if "Emission Color" in bsdf.inputs:
                            bsdf.inputs["Emission Color"].default_value = (0.06, 0.24, 0.38, 1.0)
                            bsdf.inputs["Emission Strength"].default_value = 1.0
                    else:
                        bsdf.inputs["Base Color"].default_value = (0.56, 0.38, 0.28, 1.0)
                        if "Emission Strength" in bsdf.inputs:
                            bsdf.inputs["Emission Strength"].default_value = 0.0

    if ecorche is not None:
        ecorche.hide_render = not is_ecorche
        ecorche.hide_viewport = not is_ecorche

    if skel_col is not None:
        for obj in skel_col.objects:
            obj.hide_render = not is_skel
            obj.hide_viewport = not is_skel


def _build_contact_sheet_pillow(tile_paths: List[Tuple[str, Path]], out_sheet: Path, title: str) -> None:
    from PIL import Image, ImageDraw

    cols = 4
    rows = max(1, math.ceil(len(tile_paths) / cols))
    tw, th = 384, 384
    header_h = 64
    pad = 16
    sheet = Image.new("RGB", (cols * tw + (cols + 1) * pad, rows * (th + 28) + header_h + pad), (15, 19, 26))
    draw = ImageDraw.Draw(sheet)
    draw.text((pad, 18), title, fill=(244, 201, 107))

    for idx, (label, path) in enumerate(tile_paths):
        r, c = divmod(idx, cols)
        x = pad + c * (tw + pad)
        y = header_h + r * (th + 28)
        if path.is_file():
            img = Image.open(path).convert("RGB").resize((tw, th), Image.Resampling.LANCZOS)
            sheet.paste(img, (x, y))
        draw.text((x + 4, y + th + 4), label, fill=(224, 229, 238))
    out_sheet.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_sheet)


def _run_in_blender(args: argparse.Namespace) -> None:
    paths = build_pipeline_paths(
        input_dir=args.input_dir,
        output_dir=args.output_dir,
        work_dir=args.work_dir,
        blender_exe=args.blender_exe,
        cycles_device=args.device,
    )
    telemetry = TelemetryRecorder(
        stage="render_previews",
        output_path=paths.telemetry_dir / "render_previews_telemetry.json",
    )

    ex_results: Dict[str, Any] = {}
    for ex_id in args.exercises:
        blend_path = paths.intermediate_dir / f"{ex_id}_anatomy.blend"
        if not blend_path.is_file():
            raise FileNotFoundError(f"Missing {blend_path}. Run build_anatomy.py first.")

        bpy.ops.wm.open_mainfile(filepath=str(blend_path))
        scene = bpy.context.scene
        backend, devices = _configure_cycles_optix(scene, paths.cycles_device, args.samples)
        cam = _setup_studio_lighting_and_cam(scene)

        mid_frame = (scene.frame_start + scene.frame_end) // 2
        scene.frame_set(mid_frame)
        bpy.context.view_layer.update()

        target_pt = Vector((0.0, 0.0, 0.42 if ex_id == "forearm_plank" else 0.85))
        ex_preview_dir = paths.previews_dir / ex_id
        ex_preview_dir.mkdir(parents=True, exist_ok=True)

        shots_logged: List[Dict[str, Any]] = []

        for mode in MODES:
            _apply_visualization_mode(mode)
            for ang_name, cam_pos in CAMERA_ANGLES.items():
                cam_vec = Vector(cam_pos)
                if ex_id == "forearm_plank":
                    cam_vec.z = max(0.45, cam_vec.z * 0.65)
                cam.location = cam_vec
                cam.rotation_euler = (target_pt - cam.location).to_track_quat("-Z", "Y").to_euler()

                out_png = ex_preview_dir / f"{ex_id}_{mode}_{ang_name}.png"
                scene.render.resolution_x = args.resolution
                scene.render.resolution_y = args.resolution
                scene.render.filepath = str(out_png)
                t_shot = time.time()
                bpy.ops.render.render(write_still=True)
                shots_logged.append(
                    {
                        "mode": mode,
                        "angle": ang_name,
                        "path": str(out_png),
                        "durationSec": round(time.time() - t_shot, 3),
                        "cyclesBackend": backend,
                    }
                )

        # Render official 240x150 Android thumbnail in Muscle Highlight 3/4 view
        _apply_visualization_mode("muscle_highlight")
        cam_vec = Vector(CAMERA_ANGLES["three_quarter"])
        if ex_id == "forearm_plank":
            cam_vec = Vector((1.75, -1.65, 0.68))
        cam.location = cam_vec
        cam.rotation_euler = (target_pt - cam.location).to_track_quat("-Z", "Y").to_euler()
        thumb_path = paths.thumbnails_dir / f"thumb_ex_{ex_id}.png"
        scene.render.resolution_x = 240
        scene.render.resolution_y = 150
        scene.render.filepath = str(thumb_path)
        t_th = time.time()
        bpy.ops.render.render(write_still=True)

        contact_sheet_path = ex_preview_dir / f"{ex_id}_4mode_contact_sheet.png"
        ex_results[ex_id] = {
            "cyclesBackend": backend,
            "cyclesDevices": devices,
            "samples": args.samples,
            "shotsRendered": len(shots_logged),
            "totalRenderSec": round(sum(s["durationSec"] for s in shots_logged), 3),
            "contactSheetPath": str(contact_sheet_path),
            "thumbnailPath": str(thumb_path),
            "thumbnailDurationSec": round(time.time() - t_th, 3),
            "shots": shots_logged,
        }

    telemetry.metrics = {"renders": ex_results}
    telemetry.save("OK")
    print(json.dumps(ex_results, indent=2), flush=True)


def _relaunch_inside_blender(args: argparse.Namespace) -> None:
    paths = build_pipeline_paths(
        input_dir=args.input_dir,
        output_dir=args.output_dir,
        work_dir=args.work_dir,
        blender_exe=args.blender_exe,
        cycles_device=args.device,
    )
    if paths.blender_exe is None:
        raise FileNotFoundError(
            "Blender 4.5 LTS was not found. Pass --blender-exe or set BEAST_BLENDER_EXE."
        )
    cmd = [
        str(paths.blender_exe),
        "--background", "--factory-startup", "--python-exit-code", "1",
        "--python",
        str(Path(__file__).resolve()),
        "--",
        *_cli_argv(),
    ]
    print(f"[LAUNCH BLENDER] {' '.join(cmd)}", flush=True)
    subprocess.run(cmd, check=True)
    for ex_id in args.exercises:
        folder = paths.previews_dir / ex_id
        tiles = [(f"{mode} | {angle}", folder / f"{ex_id}_{mode}_{angle}.png")
                 for mode in MODES for angle in CAMERA_ANGLES]
        _build_contact_sheet_pillow(tiles, folder / f"{ex_id}_4mode_contact_sheet.png",
                                    f"PROJECT BEAST MODE — {ex_id.upper()} • G1 DIAGNOSTIC")


def main() -> None:
    args = _parse_args()
    if IN_BLENDER:
        _run_in_blender(args)
    else:
        _relaunch_inside_blender(args)


if __name__ == "__main__":
    main()
