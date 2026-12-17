#!/usr/bin/env python3
"""
Stage C3.1B — Render 36-Frame 360-Degree Rotating Turntable of the Precision Helmet.
"""

import argparse
import math
import os
import sys
import tempfile
import bpy
from mathutils import Vector

WORK_ROOT = os.environ.get("BEAST_WORK_DIR", os.path.join(tempfile.gettempdir(), "beast_mode_3d_work"))
DEFAULT_HELMET_BLEND = os.path.abspath("assets_src/characters/stage_c3_1b_helmet/warrior_rank3_helmet_c3_1b.blend")
DEFAULT_FRAMES_DIR = os.environ.get("C3_1B_FRAMES_DIR", os.path.join(WORK_ROOT, "c3_1b_turntable"))


def _parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    ap = argparse.ArgumentParser(description="Stage C3.1B Helmet Turntable Renderer")
    ap.add_argument("--helmet-blend", default=DEFAULT_HELMET_BLEND)
    ap.add_argument("--frames-dir", default=DEFAULT_FRAMES_DIR)
    ap.add_argument("--device", default=os.environ.get("BEAST_CYCLES_DEVICE", "AUTO"))
    return ap.parse_args(argv)


def _select_cycles_device(scene, requested: str) -> None:
    req = requested.upper()
    scene.cycles.device = "CPU"
    if req in ("AUTO", "OPTIX", "CUDA"):
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            order = ("OPTIX", "CUDA") if req in ("AUTO", "OPTIX") else ("CUDA",)
            for backend in order:
                try:
                    prefs.compute_device_type = backend
                    prefs.get_devices()
                    gpus = [d for d in prefs.devices if d.type == backend]
                    if gpus:
                        for d in prefs.devices:
                            d.use = (d.type == backend)
                        scene.cycles.device = "GPU"
                        return
                except Exception:
                    continue
        except Exception:
            pass


def main():
    args = _parse_args()
    frames_dir = args.frames_dir
    os.makedirs(frames_dir, exist_ok=True)
    bpy.ops.wm.open_mainfile(filepath=args.helmet_blend)
    scene = bpy.context.scene

    scene.render.engine = "CYCLES"
    _select_cycles_device(scene, args.device)
    scene.cycles.samples = 14
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 5
    scene.cycles.diffuse_bounces = 2
    scene.cycles.glossy_bounces = 3
    scene.cycles.transparent_max_bounces = 10

    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.28

    world = bpy.data.worlds.new("TurntableWorld")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = 0.34
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.0
    ramp.color_ramp.elements[0].color = (0.020, 0.023, 0.030, 1.0)
    ramp.color_ramp.elements[1].position = 1.0
    ramp.color_ramp.elements[1].color = (0.145, 0.165, 0.220, 1.0)
    nt.links.new(tc.outputs["Generated"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    lcol = bpy.data.collections.new("TurntableLights")
    scene.collection.children.link(lcol)

    def _area(name, loc, target, energy, color, sx, sy):
        ld = bpy.data.lights.new(name, type="AREA")
        ld.energy = energy
        ld.color = color
        ld.shape = "RECTANGLE"
        ld.size = sx
        ld.size_y = sy
        lo = bpy.data.objects.new(name, ld)
        lo.location = Vector(loc)
        lo.rotation_euler = (Vector(target) - lo.location).to_track_quat("-Z", "Y").to_euler()
        lcol.objects.link(lo)

    _area("TTKey", (-0.82, -0.88, 0.72), (0.0, 0.0, 0.06), 68.0, (1.0, 0.94, 0.85), 0.65, 0.65)
    _area("TTFill", (0.90, -0.68, 0.30), (0.0, 0.0, 0.05), 30.0, (0.76, 0.86, 1.0), 0.90, 0.75)
    _area("TTRimL", (0.58, 0.98, 0.68), (0.0, 0.0, 0.08), 58.0, (0.95, 0.98, 1.0), 0.55, 0.85)
    _area("TTRimR", (-0.68, 0.82, 0.36), (0.0, 0.0, 0.05), 40.0, (1.0, 0.86, 0.68), 0.60, 0.60)
    _area("TTTop", (0.0, -0.20, 0.96), (0.0, 0.02, 0.14), 24.0, (0.98, 0.96, 0.94), 0.35, 0.85)

    cd = bpy.data.cameras.new("TTCam")
    cd.lens = 72.0
    cd.clip_start = 0.01
    cam = bpy.data.objects.new("TTCam", cd)
    lcol.objects.link(cam)
    cam.location = Vector((-0.56, -0.78, 0.165))
    cam.rotation_euler = (Vector((0.0, 0.0, 0.068)) - cam.location).to_track_quat("-Z", "Y").to_euler()
    scene.camera = cam

    scene.render.resolution_x = 560
    scene.render.resolution_y = 560
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.film_transparent = False

    root = bpy.data.objects["WarriorRank3_Helmet_C3_1B_Root"]
    n_frames = 36
    for i in range(n_frames):
        ang = (2.0 * math.pi * i) / n_frames
        root.rotation_euler = (0.0, 0.0, ang)
        out_path = os.path.join(frames_dir, f"frame_{i+1:04d}.png")
        scene.render.filepath = out_path
        bpy.ops.render.render(write_still=True)
        print(f"  [TURNTABLE] Frame {i+1:02d}/{n_frames} ({math.degrees(ang):.0f} deg)", flush=True)

    print("[DONE] 36-frame turntable rendered!", flush=True)


if __name__ == "__main__":
    main()
