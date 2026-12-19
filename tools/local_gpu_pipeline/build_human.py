#!/usr/bin/env python3
"""
Local GPU Pipeline — Step 1: Organic Anatomical Human Base Builder (Phase 5.8H-L).

Generates `human_base.blend` + `human_base_stats.json` from either:
  1. The in-repo CC0 MakeHuman hm08 anatomical human body & eyeballs inside
     `assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b.blend` (stripping
     all Spartan armor/helmet/clothing so the organic neutral athletic human remains), OR
  2. External MakeHuman / MPFB2 CC0 data packs (`--mpfb-data-dir` containing `3dobjs/base.obj`).

Can be invoked either directly with system Python (auto-relaunches Blender --background)
or directly inside Blender (`blender --background --python tools/local_gpu_pipeline/build_human.py -- ...`).
"""

from __future__ import annotations

import argparse
import gzip
import json
import math
import os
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
    import bmesh  # type: ignore
    from mathutils import Vector  # type: ignore

    IN_BLENDER = True
except ImportError:
    pass


def _cli_argv() -> List[str]:
    if "--" in sys.argv:
        return sys.argv[sys.argv.index("--") + 1 :]
    return sys.argv[1:]


def _parse_args() -> argparse.Namespace:
    ap = argparse.ArgumentParser(description="Build realistic CC0 organic human_base.blend")
    ap.add_argument("--input-dir", default=None)
    ap.add_argument("--output-dir", default=None)
    ap.add_argument("--work-dir", default=None)
    ap.add_argument("--source-blend", default=None, help="Path to CC0 hm08 source blend (defaults to warrior_rank3_c3_2b.blend)")
    ap.add_argument("--mpfb-data-dir", default=None, help="Optional MPFB2 CC0 data directory containing 3dobjs/base.obj")
    ap.add_argument("--prefer-mpfb", action="store_true", help="Build fresh from MPFB2 hm08 base.obj instead of stripped blend")
    ap.add_argument("--blender-exe", default=None)
    ap.add_argument("--device", default=None, choices=["OPTIX", "CUDA", "CPU", "AUTO"])
    return ap.parse_args(_cli_argv())


def _select_cycles_device(scene: Any, requested: str) -> str:
    scene.render.engine = "CYCLES"
    req = requested.upper()
    scene.cycles.device = "CPU"
    chosen = "CPU"
    if req in ("AUTO", "OPTIX", "CUDA"):
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            order = ("OPTIX", "CUDA") if req in ("AUTO", "OPTIX") else ("CUDA",)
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
                        break
                except Exception:
                    continue
        except Exception:
            chosen = "CPU"
    return chosen


def _generate_procedural_skin_textures(tex_dir: Path) -> Dict[str, Path]:
    """Generate clean 1024x1024 CC0 athletic skin albedo, roughness, and subtle pore normal PNGs."""
    import numpy as np
    from PIL import Image

    tex_dir.mkdir(parents=True, exist_ok=True)
    size = 1024
    rng = np.random.default_rng(42)

    # Smooth warm athletic tone + subtle micro-grain
    noise = rng.normal(0.0, 1.0, (size, size)).astype(np.float32)
    base_r = np.clip(188.0 + noise * 3.5, 0, 255)
    base_g = np.clip(142.0 + noise * 2.8, 0, 255)
    base_b = np.clip(116.0 + noise * 2.2, 0, 255)
    albedo = np.stack([base_r, base_g, base_b], axis=-1).astype(np.uint8)
    albedo_path = tex_dir / "human_skin_albedo.png"
    Image.fromarray(albedo, mode="RGB").save(albedo_path)

    # Roughness (~0.62 matte athletic skin)
    rough = np.clip(158.0 + noise * 8.0, 95, 220).astype(np.uint8)
    orm = np.stack([np.full_like(rough, 235), rough, np.zeros_like(rough)], axis=-1)
    orm_path = tex_dir / "human_skin_orm.png"
    Image.fromarray(orm, mode="RGB").save(orm_path)

    # Subtle tangent-space normal map (neutral Z=255 with micro skin variation)
    dx = np.roll(noise, -1, axis=1) - np.roll(noise, 1, axis=1)
    dy = np.roll(noise, -1, axis=0) - np.roll(noise, 1, axis=0)
    nx = np.clip(128.0 - dx * 6.0, 108, 148).astype(np.uint8)
    ny = np.clip(128.0 - dy * 6.0, 108, 148).astype(np.uint8)
    nz = np.full_like(nx, 252)
    normal_path = tex_dir / "human_skin_normal.png"
    Image.fromarray(np.stack([nx, ny, nz], axis=-1), mode="RGB").save(normal_path)

    return {"albedo": albedo_path, "orm": orm_path, "normal": normal_path}


def _build_from_stripped_warrior_blend(source_blend: Path) -> Tuple[Any, Any, Optional[Any]]:
    """
    Load the clean MakeHuman hm08 anatomical human (`warrior_body`, `warrior_eyes`, `WarriorRig`)
    from `warrior_rank3_c3_2b.blend` and strip all armor, helmet, clothing, and sanctuary props.
    Zero primitive capsule geometry is created or used.
    """
    bpy.ops.wm.open_mainfile(filepath=str(source_blend))

    rig = bpy.data.objects.get("WarriorRig")
    body = bpy.data.objects.get("warrior_body")
    eyes = bpy.data.objects.get("warrior_eyes")
    if rig is None or body is None:
        raise RuntimeError(
            f"Expected 'WarriorRig' and 'warrior_body' inside {source_blend}. "
            "Supply a valid source blend or use --prefer-mpfb with --mpfb-data-dir."
        )

    keep_names = {rig.name, body.name}
    if eyes is not None:
        keep_names.add(eyes.name)

    # Clear actions/NLA on the clean neutral base so exercises author fresh kinematics
    if rig.animation_data:
        rig.animation_data.action = None
        for trk in list(rig.animation_data.nla_tracks):
            rig.animation_data.nla_tracks.remove(trk)
    for pb in rig.pose.bones:
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_quaternion = (1.0, 0.0, 0.0, 0.0)
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)

    # Remove all armor, helmet, trousers, sanctuary, cameras, lights
    for obj in list(bpy.data.objects):
        if obj.name not in keep_names:
            bpy.data.objects.remove(obj, do_unlink=True)

    # Move kept objects into clean HumanAnatomy collection
    main_col = bpy.context.scene.collection
    for col in list(bpy.data.collections):
        bpy.data.collections.remove(col)
    human_col = bpy.data.collections.new("AscensionHumanBase")
    main_col.children.link(human_col)
    for name in keep_names:
        o = bpy.data.objects[name]
        if o.name not in human_col.objects:
            human_col.objects.link(o)
        if o.name in main_col.objects:
            main_col.objects.unlink(o)

    rig.name = "AscensionHumanRig"
    body.name = "AscensionHumanBody"
    if eyes is not None:
        eyes.name = "AscensionHumanEyes"

    # Enable volume preservation on Armature modifier for natural shoulder/hip/knee bends
    for mod in body.modifiers:
        if mod.type == "ARMATURE":
            mod.use_deform_preserve_volume = True

    # Ensure grounded feet (min world Z == 0.000)
    depsgraph = bpy.context.evaluated_depsgraph_get()
    eval_body = body.evaluated_get(depsgraph)
    min_z = min((body.matrix_world @ v.co).z for v in eval_body.data.vertices)
    if abs(min_z) > 1e-4:
        rig.location.z -= min_z
        bpy.context.view_layer.update()

    bpy.ops.outliner.orphans_purge(do_recursive=True)
    return rig, body, eyes


def _load_mpfb_obj(obj_path: Path) -> Tuple[List[List[float]], List[Tuple[float, float]], List[List[int]]]:
    verts: List[List[float]] = []
    uvs: List[Tuple[float, float]] = []
    faces: List[List[int]] = []
    with open(obj_path, "r", encoding="utf-8") as f:
        for line in f:
            if line.startswith("v "):
                p = line.split()
                verts.append([float(p[1]), float(p[2]), float(p[3])])
            elif line.startswith("vt "):
                p = line.split()
                uvs.append((float(p[1]), float(p[2])))
            elif line.startswith("f "):
                toks = line.split()[1:]
                fv = [int(t.split("/")[0]) - 1 for t in toks]
                faces.append(fv)
    return verts, uvs, faces


def _build_from_mpfb_data(mpfb_data_dir: Path) -> Tuple[Any, Any, Optional[Any]]:
    """Build realistic CC0 MakeHuman hm08 mesh + standard rig directly from MPFB2 CC0 data packs."""
    base_obj = mpfb_data_dir / "3dobjs" / "base.obj"
    if not base_obj.is_file():
        raise FileNotFoundError(f"MPFB2 base.obj not found at {base_obj}")

    bpy.ops.wm.read_factory_settings(use_empty=True)
    verts, _uvs, faces = _load_mpfb_obj(base_obj)

    # Apply athletic male/neutral proportions if target exists
    for rel, w in (
        ("macrodetails/universal-male-young-maxmuscle-averageweight.target.gz", 0.58),
        ("macrodetails/universal-male-young-averagemuscle-averageweight.target.gz", 0.42),
    ):
        tpath = mpfb_data_dir / "targets" / rel
        if tpath.is_file():
            with gzip.open(tpath, "rt", encoding="utf-8") as f:
                for line in f:
                    s = line.strip()
                    if not s or s.startswith("#"):
                        continue
                    p = s.split()
                    idx = int(p[0])
                    verts[idx][0] += float(p[1]) * w
                    verts[idx][1] += float(p[2]) * w
                    verts[idx][2] += float(p[3]) * w

    # Scale MakeHuman decimeters (~16.5 -> ~1.76 m) and Z-up orientation
    scale = 0.106
    min_mh_y = min(v[1] for v in verts)
    bl_verts = [(v[0] * scale, -v[2] * scale, (v[1] - min_mh_y) * scale) for v in verts]

    mesh = bpy.data.meshes.new("AscensionHumanBodyMesh")
    mesh.from_pydata(bl_verts, [], faces)
    mesh.update()
    body = bpy.data.objects.new("AscensionHumanBody", mesh)
    bpy.context.scene.collection.objects.link(body)

    # Construct clean anatomical armature matching warrior/human naming
    arm_data = bpy.data.armatures.new("AscensionHumanRigData")
    rig = bpy.data.objects.new("AscensionHumanRig", arm_data)
    bpy.context.scene.collection.objects.link(rig)
    bpy.context.view_layer.objects.active = rig
    bpy.ops.object.mode_set(mode="EDIT")
    eb = arm_data.edit_bones

    bones_spec = [
        ("pelvis", None, (0.0, 0.0, 0.96), (0.0, 0.0, 1.08)),
        ("spine_01", "pelvis", (0.0, 0.0, 1.08), (0.0, 0.0, 1.22)),
        ("spine_02", "spine_01", (0.0, 0.0, 1.22), (0.0, 0.0, 1.36)),
        ("spine_03", "spine_02", (0.0, 0.0, 1.36), (0.0, 0.0, 1.49)),
        ("neck_01", "spine_03", (0.0, 0.0, 1.49), (0.0, -0.01, 1.59)),
        ("head", "neck_01", (0.0, -0.01, 1.59), (0.0, -0.02, 1.76)),
        ("clavicle_l", "spine_03", (0.03, 0.0, 1.44), (0.14, 0.0, 1.44)),
        ("upperarm_l", "clavicle_l", (0.18, 0.0, 1.43), (0.24, 0.0, 1.15)),
        ("lowerarm_l", "upperarm_l", (0.24, 0.0, 1.15), (0.27, -0.02, 0.89)),
        ("hand_l", "lowerarm_l", (0.27, -0.02, 0.89), (0.28, -0.02, 0.78)),
        ("clavicle_r", "spine_03", (-0.03, 0.0, 1.44), (-0.14, 0.0, 1.44)),
        ("upperarm_r", "clavicle_r", (-0.18, 0.0, 1.43), (-0.24, 0.0, 1.15)),
        ("lowerarm_r", "upperarm_r", (-0.24, 0.0, 1.15), (-0.27, -0.02, 0.89)),
        ("hand_r", "lowerarm_r", (-0.27, -0.02, 0.89), (-0.28, -0.02, 0.78)),
        ("thigh_l", "pelvis", (0.10, 0.0, 0.92), (0.11, 0.0, 0.50)),
        ("calf_l", "thigh_l", (0.11, 0.0, 0.50), (0.11, 0.02, 0.08)),
        ("foot_l", "calf_l", (0.11, 0.02, 0.08), (0.11, -0.10, 0.02)),
        ("ball_l", "foot_l", (0.11, -0.10, 0.02), (0.11, -0.18, 0.01)),
        ("thigh_r", "pelvis", (-0.10, 0.0, 0.92), (-0.11, 0.0, 0.50)),
        ("calf_r", "thigh_r", (-0.11, 0.0, 0.50), (-0.11, 0.02, 0.08)),
        ("foot_r", "calf_r", (-0.11, 0.02, 0.08), (-0.11, -0.10, 0.02)),
        ("ball_r", "foot_r", (-0.11, -0.10, 0.02), (-0.11, -0.18, 0.01)),
    ]
    created: Dict[str, Any] = {}
    for bname, pname, head_pos, tail_pos in bones_spec:
        b = eb.new(bname)
        b.head = Vector(head_pos)
        b.tail = Vector(tail_pos)
        if pname and pname in created:
            b.parent = created[pname]
        created[bname] = b
    bpy.ops.object.mode_set(mode="OBJECT")

    body.parent = rig
    mod = body.modifiers.new("Armature", "ARMATURE")
    mod.object = rig
    mod.use_deform_preserve_volume = True

    return rig, body, None


def _run_in_blender(args: argparse.Namespace) -> None:
    paths = build_pipeline_paths(
        input_dir=args.input_dir,
        output_dir=args.output_dir,
        work_dir=args.work_dir,
        mpfb_data_dir=args.mpfb_data_dir,
        source_blend=args.source_blend,
        blender_exe=args.blender_exe,
        cycles_device=args.device,
    )
    telemetry = TelemetryRecorder(
        stage="build_human",
        output_path=paths.telemetry_dir / "build_human_telemetry.json",
    )

    t0 = time.time()
    if args.prefer_mpfb and paths.mpfb_data_dir is not None:
        rig, body, eyes = _build_from_mpfb_data(paths.mpfb_data_dir)
        source_mode = "mpfb2_hm08_cc0"
    elif paths.source_blend.is_file():
        rig, body, eyes = _build_from_stripped_warrior_blend(paths.source_blend)
        source_mode = f"stripped_cc0_hm08:{paths.source_blend.name}"
    elif paths.mpfb_data_dir is not None:
        rig, body, eyes = _build_from_mpfb_data(paths.mpfb_data_dir)
        source_mode = "mpfb2_hm08_cc0_fallback"
    else:
        raise FileNotFoundError(
            f"Neither source blend ({paths.source_blend}) nor --mpfb-data-dir exists."
        )

    tex_maps = {key: paths.intermediate_dir / "textures" / f"human_skin_{key}.png"
                for key in ("albedo", "orm", "normal")}
    cycles_backend = _select_cycles_device(bpy.context.scene, paths.cycles_device)

    # Refresh / ensure clean neutral skin material on body if needed
    if not body.data.materials:
        mat = bpy.data.materials.new("Mat_HumanSkin_Base")
        mat.use_nodes = True
        bsdf = mat.node_tree.nodes.get("Principled BSDF")
        bsdf.inputs["Base Color"].default_value = (0.58, 0.39, 0.29, 1.0)
        bsdf.inputs["Roughness"].default_value = 0.62
        body.data.materials.append(mat)

    out_blend = paths.intermediate_dir / "human_base.blend"
    bpy.ops.wm.save_as_mainfile(filepath=str(out_blend))

    tri_count = sum(max(1, len(p.vertices) - 2) for p in body.data.polygons)
    bone_names = [b.name for b in rig.data.bones]
    xs = [v.co.x for v in body.data.vertices]
    ys = [v.co.y for v in body.data.vertices]
    zs = [v.co.z for v in body.data.vertices]

    stats = {
        "schemaVersion": "5.8H-L-human-base-v1",
        "sourceMode": source_mode,
        "license": "CC0-1.0 / MIT",
        "cyclesBackendDetected": cycles_backend,
        "outputBlend": str(out_blend),
        "bodyMeshName": body.name,
        "eyeMeshPresent": eyes is not None,
        "vertexCount": len(body.data.vertices),
        "triangleCount": tri_count,
        "boneCount": len(bone_names),
        "bones": bone_names,
        "boundsMeters": {
            "x": [round(min(xs), 4), round(max(xs), 4)],
            "y": [round(min(ys), 4), round(max(ys), 4)],
            "zHeight": [round(min(zs), 4), round(max(zs), 4)],
        },
        "generatedTextures": {k: str(v) for k, v in tex_maps.items()},
        "elapsedSec": round(time.time() - t0, 3),
    }

    stats_path = paths.intermediate_dir / "human_base_stats.json"
    stats_path.write_text(json.dumps(stats, indent=2), encoding="utf-8")

    telemetry.metrics = stats
    telemetry.save("OK")
    print(json.dumps(stats, indent=2), flush=True)


def _relaunch_inside_blender(args: argparse.Namespace) -> None:
    paths = build_pipeline_paths(
        input_dir=args.input_dir,
        output_dir=args.output_dir,
        work_dir=args.work_dir,
        mpfb_data_dir=args.mpfb_data_dir,
        source_blend=args.source_blend,
        blender_exe=args.blender_exe,
        cycles_device=args.device,
    )
    if paths.blender_exe is None:
        raise FileNotFoundError(
            "Blender 4.5 LTS was not found. Pass --blender-exe or set BEAST_BLENDER_EXE."
        )
    _generate_procedural_skin_textures(paths.intermediate_dir / "textures")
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


def main() -> None:
    args = _parse_args()
    if IN_BLENDER:
        _run_in_blender(args)
    else:
        _relaunch_inside_blender(args)


if __name__ == "__main__":
    main()
