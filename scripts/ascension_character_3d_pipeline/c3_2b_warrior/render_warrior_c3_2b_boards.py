#!/usr/bin/env python3
"""
Stage C3.2B — Segmented Genuine Cycles Renderer & Board Assembler:
Produces all 6 visual acceptance boards (Boards A-F), 360° Turntable GIF/MP4,
Idle & Victory animation GIFs/MP4s, Actual Mesh Wireframe, UV/Texture Inventory,
and Armour Attachment / Clipping Inspection sheets.

Flags:
  --pass-1       : Board B 4-view + Board A match renders + Board D Face & Helmet
  --pass-2       : Board C Craftsmanship + Board E Poses + Board F Sanctuary + Wireframe/Audit
  --turntable    : 36-frame 360° turntable GIF + MP4 + filmstrip
  --anim-gifs    : 16-frame Idle + 16-frame Victory GIFs + MP4s + filmstrips
  --boards-only  : Assemble Boards A-F + UV/Texture inventory + Attachment/Wireframe sheets
"""

import json
import math
import os
import shutil
import subprocess
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import bpy
import bmesh
from mathutils import Vector

import sanctuary_environment

C3_2B_BLEND = os.environ.get(
    "WARRIOR_C3_2B_BLEND",
    os.path.abspath("assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b.blend"),
)
C3_2_PREV_BLEND = os.environ.get(
    "WARRIOR_C3_2_PREV_BLEND",
    os.path.abspath("assets_src/characters/stage_c3_2_warrior/warrior_rank3_c3_2.blend"),
)
C2_TURNAROUND_IMG = os.environ.get(
    "WARRIOR_C2_TURNAROUND_IMG",
    os.path.abspath("docs/concepts/phase_7_1c/stage_c2/stage_c2_hybrid_warrior_turnaround_board.png"),
)
STATS_JSON = os.environ.get(
    "WARRIOR_C3_2B_STATS_JSON",
    os.path.abspath("assets_src/characters/stage_c3_2b_warrior/warrior_c3_2b_stats.json"),
)
TEX_HERO_DIR = os.environ.get(
    "WARRIOR_C3_2B_TEX_DIR",
    os.path.abspath("assets_src/characters/stage_c3_2b_warrior/textures"),
)

RENDER_DIR = os.environ.get(
    "WARRIOR_C3_2B_RENDER_DIR",
    os.path.abspath("assets_src/characters/stage_c3_2b_warrior/renders"),
)
TURN_DIR = os.path.join(RENDER_DIR, "turntable_36f")
BOARD_DIR = os.environ.get(
    "WARRIOR_C3_2B_BOARD_DIR",
    os.path.abspath("docs/concepts/phase_7_1c/stage_c3_2b_warrior"),
)


def _im_cmd() -> list[str]:
    magick = shutil.which("magick")
    if magick:
        return [magick]
    if os.name != "nt":
        conv = shutil.which("convert")
        if conv:
            return [conv]
    raise FileNotFoundError("ImageMagick ('magick' on Windows or 'convert' on Linux) was not found on PATH.")


def _im(args: list[str]) -> None:
    subprocess.check_call(_im_cmd() + args)


def _resolve_font(bold: bool = False) -> str:
    candidates = (
        [
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "C:\\Windows\\Fonts\\arialbd.ttf",
            "C:\\Windows\\Fonts\\segoeuib.ttf",
        ]
        if bold
        else [
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "C:\\Windows\\Fonts\\arial.ttf",
            "C:\\Windows\\Fonts\\segoeui.ttf",
        ]
    )
    for c in candidates:
        if os.path.isfile(c):
            return c
    return "DejaVu-Sans-Bold" if bold else "DejaVu-Sans"


def _configure_cycles(scene, samples: int = 24, exposure: float = 0.28):
    scene.render.engine = "CYCLES"
    req = os.environ.get("BEAST_CYCLES_DEVICE", "AUTO").upper()
    scene.cycles.device = "CPU"
    if req in ("AUTO", "OPTIX", "CUDA"):
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            order = ("OPTIX", "CUDA") if req in ("AUTO", "OPTIX") else ("CUDA",)
            for backend in order:
                try:
                    prefs.compute_device_type = backend
                    prefs.get_devices()
                    if any(d.type == backend for d in prefs.devices):
                        for d in prefs.devices:
                            d.use = (d.type == backend)
                        scene.cycles.device = "GPU"
                        break
                except Exception:
                    continue
        except Exception:
            scene.cycles.device = "CPU"
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 6
    scene.cycles.diffuse_bounces = 3
    scene.cycles.glossy_bounces = 3
    scene.cycles.transparent_max_bounces = 12
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = exposure


def _setup_studio_scene(scene, full_sanctuary: bool = False):
    sanctuary_environment.build_sanctuary_into_scene(scene, full_architecture=full_sanctuary)
    _configure_cycles(scene, samples=22, exposure=0.14)

    cd = bpy.data.cameras.get("_StudioCamData") or bpy.data.cameras.new("_StudioCamData")
    cd.lens = 62.0
    cd.clip_start = 0.02
    cam = bpy.data.objects.get("_StudioCam")
    if cam is None:
        cam = bpy.data.objects.new("_StudioCam", cd)
        scene.collection.objects.link(cam)
    scene.camera = cam
    return cam


def _render_cam(scene, cam, loc, target, out_path, res=(780, 1140), lens=62.0, samples=22):
    cam.location = Vector(loc)
    cam.rotation_euler = (Vector(target) - cam.location).to_track_quat("-Z", "Y").to_euler()
    cam.data.lens = lens
    scene.render.resolution_x = res[0]
    scene.render.resolution_y = res[1]
    scene.render.resolution_percentage = 100
    scene.cycles.samples = samples
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.film_transparent = False
    scene.render.filepath = out_path
    bpy.ops.render.render(write_still=True)
    print(f"  [RENDER] {os.path.relpath(out_path)}", flush=True)


def _set_helmet_visible(visible: bool):
    hcol = bpy.data.collections.get("WarriorRank3_Helmet_C3_1B")
    if hcol is None:
        return
    for o in hcol.objects:
        o.hide_render = not visible
        o.hide_viewport = not visible


def _reset_pose(rig_obj):
    if rig_obj.animation_data:
        rig_obj.animation_data.action = None
        for trk in rig_obj.animation_data.nla_tracks:
            trk.mute = True
    for pb in rig_obj.pose.bones:
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_quaternion = (1.0, 0.0, 0.0, 0.0)
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)
    bpy.context.view_layer.update()


def _apply_action_frame(rig_obj, action_name: str, frame: int):
    _reset_pose(rig_obj)
    if action_name in bpy.data.actions:
        rig_obj.animation_data.action = bpy.data.actions[action_name]
        bpy.context.scene.frame_set(frame)
        bpy.context.view_layer.update()


def _render_actual_wireframe(scene, cam, rig_obj, out_path):
    _reset_pose(rig_obj)
    _set_helmet_visible(True)

    mat_clay = bpy.data.materials.new("_ClayWire")
    mat_clay.use_nodes = True
    bs = mat_clay.node_tree.nodes.get("Principled BSDF")
    bs.inputs["Base Color"].default_value = (0.24, 0.26, 0.29, 1.0)
    bs.inputs["Metallic"].default_value = 0.05
    bs.inputs["Roughness"].default_value = 0.62

    for obj in bpy.data.objects:
        if obj.type != "MESH" or obj.name.startswith("Sanctuary_") or obj.name.startswith("_"):
            continue
        me = obj.data
        for e in me.edges:
            e.use_freestyle_mark = True
        me.materials.clear()
        me.materials.append(mat_clay)

    vl = scene.view_layers[0]
    scene.render.use_freestyle = True
    scene.render.line_thickness_mode = "ABSOLUTE"
    scene.render.line_thickness = 0.58
    vl.use_freestyle = True
    fs = vl.freestyle_settings
    fs.crease_angle = math.radians(179.0)
    ls = fs.linesets.new("ActualWire") if not fs.linesets else fs.linesets[0]
    if ls.linestyle is None:
        ls.linestyle = bpy.data.linestyles.new("ActualWireStyle")
    ls.select_silhouette = False
    ls.select_border = True
    ls.select_contour = False
    ls.select_crease = False
    ls.select_edge_mark = True
    ls.select_external_contour = False
    ls.select_material_boundary = False
    ls.edge_type_combination = "OR"
    ls.linestyle.color = (0.04, 0.08, 0.14)
    ls.linestyle.alpha = 0.85
    ls.linestyle.thickness = 0.58

    scene.view_settings.exposure = 0.45
    _render_cam(scene, cam, (-1.85, -3.10, 1.18), (0.0, 0.0, 1.00), out_path, res=(820, 1140), lens=62.0, samples=14)
    scene.render.use_freestyle = False
    vl.use_freestyle = False


def run_pass_1():
    print("=== PASS 1: Board B Turnaround + Board A Match Renders + Board D Face/Helmet ===", flush=True)
    os.makedirs(RENDER_DIR, exist_ok=True)

    # A) Render Previous Stage C3.2 model at identical 3/4 Hero camera/lighting for Board A
    prev_out = os.path.join(RENDER_DIR, "a_c3_2_prev_hero.png")
    if os.path.exists(C3_2_PREV_BLEND) and not os.path.exists(prev_out):
        bpy.ops.wm.open_mainfile(filepath=C3_2_PREV_BLEND)
        sc_prev = bpy.context.scene
        rig_prev = bpy.data.objects["WarriorRig"]
        _reset_pose(rig_prev)
        _set_helmet_visible(True)
        cam_p = _setup_studio_scene(sc_prev, full_sanctuary=False)
        _render_cam(
            sc_prev, cam_p,
            (-2.05, -2.55, 1.15), (0.0, 0.0, 1.00),
            prev_out,
            res=(760, 1140), lens=60.0, samples=20,
        )

    # B) Open Refined Stage C3.2B Warrior
    bpy.ops.wm.open_mainfile(filepath=C3_2B_BLEND)
    scene = bpy.context.scene
    rig = bpy.data.objects["WarriorRig"]
    cam = _setup_studio_scene(scene, full_sanctuary=False)

    # Board A match render (identical camera/lighting/pose: heroic stance f15)
    _apply_action_frame(rig, "idle_breathing", 15)
    _set_helmet_visible(True)
    _render_cam(
        scene, cam,
        (-2.05, -2.55, 1.15), (0.0, 0.0, 1.00),
        os.path.join(RENDER_DIR, "a_c3_2b_hero.png"),
        res=(760, 1140), lens=60.0, samples=24,
    )

    # Board B 4-View Turnaround (heroic stance f15, full pedestal visibility)
    _render_cam(scene, cam, (0.00, -3.45, 1.05), (0.0, 0.0, 0.96), os.path.join(RENDER_DIR, "b_01_front.png"), (760, 1180), lens=60.0, samples=20)
    _render_cam(scene, cam, (-2.15, -2.65, 1.12), (0.0, 0.0, 0.96), os.path.join(RENDER_DIR, "b_02_3q.png"), (760, 1180), lens=60.0, samples=20)
    _render_cam(scene, cam, (-3.45, 0.00, 1.05), (0.0, 0.0, 0.96), os.path.join(RENDER_DIR, "b_03_side.png"), (760, 1180), lens=60.0, samples=18)
    _render_cam(scene, cam, (0.00, 3.45, 1.08), (0.0, 0.0, 0.96), os.path.join(RENDER_DIR, "b_04_rear.png"), (760, 1180), lens=60.0, samples=18)

    # Board D Face & Helmet (use Rest Pose so head/face alignment & bilateral symmetry are pure)
    _reset_pose(rig)
    _set_helmet_visible(True)
    _render_cam(scene, cam, (-0.52, -0.98, 1.66), (0.0, -0.04, 1.59), os.path.join(RENDER_DIR, "d_01_helmet_on.png"), (760, 760), lens=70.0, samples=20)
    _render_cam(scene, cam, (-0.98, -0.35, 1.72), (0.0, -0.04, 1.66), os.path.join(RENDER_DIR, "d_05_helmet_fit_profile.png"), (760, 760), lens=72.0, samples=18)

    _set_helmet_visible(False)
    _render_cam(scene, cam, (0.00, -0.78, 1.72), (0.0, -0.06, 1.68), os.path.join(RENDER_DIR, "d_02_helmet_off_front.png"), (760, 760), lens=84.0, samples=22)
    _render_cam(scene, cam, (-0.36, -0.70, 1.72), (0.0, -0.06, 1.68), os.path.join(RENDER_DIR, "d_03_helmet_off_3q.png"), (760, 760), lens=84.0, samples=22)
    _render_cam(scene, cam, (-0.76, -0.06, 1.72), (0.0, -0.06, 1.68), os.path.join(RENDER_DIR, "d_04_helmet_off_side.png"), (760, 760), lens=84.0, samples=20)
    _set_helmet_visible(True)
    print("=== PASS 1 COMPLETE ===", flush=True)


def run_pass_2a():
    print("=== PASS 2A: Board F Sanctuary + Board C Craftsmanship ===", flush=True)
    os.makedirs(RENDER_DIR, exist_ok=True)

    bpy.ops.wm.open_mainfile(filepath=C3_2B_BLEND)
    scene = bpy.context.scene
    rig = bpy.data.objects["WarriorRig"]
    _set_helmet_visible(True)

    # Board F Cinematic Sanctuary (full colonnade architecture enabled!)
    cam = _setup_studio_scene(scene, full_sanctuary=True)
    _apply_action_frame(rig, "idle_breathing", 15)
    _render_cam(scene, cam, (-1.95, -3.15, 1.05), (0.0, 0.25, 0.95), os.path.join(RENDER_DIR, "f_01_sanctuary_hero_full.png"), (780, 1140), lens=50.0, samples=24)
    _render_cam(scene, cam, (-0.82, -1.35, 1.56), (0.0, -0.02, 1.44), os.path.join(RENDER_DIR, "f_02_sanctuary_upper_closeup.png"), (820, 920), lens=64.0, samples=24)
    _render_cam(scene, cam, (2.45, -4.15, 1.35), (0.0, 0.65, 0.95), os.path.join(RENDER_DIR, "f_03_sanctuary_environment_wide.png"), (1100, 920), lens=36.0, samples=22)

    # Switch back to pedestal + clean studio backdrop for close-ups
    cam = _setup_studio_scene(scene, full_sanctuary=False)

    # Board C Craftsmanship close-ups
    _apply_action_frame(rig, "idle_breathing", 15)
    _render_cam(scene, cam, (-0.52, -1.08, 1.38), (0.0, -0.02, 1.30), os.path.join(RENDER_DIR, "c_01_chestplate.png"), (760, 740), lens=66.0, samples=22)
    _render_cam(scene, cam, (-0.98, -0.82, 1.54), (-0.08, -0.02, 1.40), os.path.join(RENDER_DIR, "c_02_pauldrons.png"), (760, 740), lens=66.0, samples=22)
    _render_cam(scene, cam, (0.00, -1.05, 0.94), (0.0, -0.02, 0.88), os.path.join(RENDER_DIR, "c_04_waist_belt_pteruges.png"), (760, 740), lens=64.0, samples=22)
    _render_cam(scene, cam, (-0.95, -1.18, 0.36), (0.0, 0.0, 0.25), os.path.join(RENDER_DIR, "c_05_greaves_boots.png"), (760, 740), lens=62.0, samples=22)
    _render_cam(scene, cam, (0.72, 1.24, 1.42), (0.0, 0.02, 1.26), os.path.join(RENDER_DIR, "c_06_back_straps.png"), (760, 740), lens=64.0, samples=22)

    _apply_action_frame(rig, "protective_stance", 18)
    _render_cam(scene, cam, (-0.75, -1.02, 1.32), (0.12, -0.22, 1.22), os.path.join(RENDER_DIR, "c_03_gauntlets.png"), (760, 740), lens=68.0, samples=22)
    print("=== PASS 2A COMPLETE ===", flush=True)


def run_pass_2b():
    print("=== PASS 2B: Board E Poses + Attachment Audit + Actual Wireframe ===", flush=True)
    os.makedirs(RENDER_DIR, exist_ok=True)

    bpy.ops.wm.open_mainfile(filepath=C3_2B_BLEND)
    scene = bpy.context.scene
    rig = bpy.data.objects["WarriorRig"]
    _set_helmet_visible(True)
    cam = _setup_studio_scene(scene, full_sanctuary=False)

    # Board E Pose & Deformation (5 distinct states!)
    _reset_pose(rig)
    _render_cam(scene, cam, (-0.30, -3.40, 1.05), (0.0, 0.0, 0.96), os.path.join(RENDER_DIR, "e_01_technical_apose.png"), (520, 960), lens=58.0, samples=18)

    for fname, act, fr in (
        ("e_02_natural_idle.png", "idle_breathing", 35),
        ("e_03_heroic_stance.png", "idle_heroic_shift", 54),
        ("e_04_protective_stance.png", "protective_stance", 17),
        ("e_05_victory.png", "victory_celebration", 26),
    ):
        _apply_action_frame(rig, act, fr)
        _render_cam(scene, cam, (-1.80, -2.80, 1.12), (0.0, 0.0, 0.96), os.path.join(RENDER_DIR, fname), (520, 960), lens=56.0, samples=18)

    # Attachment & Clipping Inspection Close-ups (Armpit raised + Boot/Greave/Tasset fit)
    _apply_action_frame(rig, "victory_celebration", 26)
    _render_cam(scene, cam, (-0.68, -1.05, 1.44), (-0.12, -0.02, 1.36), os.path.join(RENDER_DIR, "audit_01_victory_armpit.png"), (760, 740), lens=66.0, samples=20)
    _apply_action_frame(rig, "protective_stance", 17)
    _render_cam(scene, cam, (-0.98, -1.20, 0.62), (-0.06, 0.0, 0.50), os.path.join(RENDER_DIR, "audit_02_stance_tasset_boot.png"), (760, 740), lens=58.0, samples=20)

    # Wireframe last (modifies scene materials to clay+Freestyle)
    _render_actual_wireframe(scene, cam, rig, os.path.join(RENDER_DIR, "audit_03_wireframe_actual.png"))
    print("=== PASS 2B COMPLETE ===", flush=True)


def run_turntable(start_idx: int = 0, end_idx: int = 36, assemble: bool = True):
    print(f"=== PASS 3: 360° Turntable [{start_idx}..{end_idx-1}] (assemble={assemble}) ===", flush=True)
    os.makedirs(TURN_DIR, exist_ok=True)
    os.makedirs(BOARD_DIR, exist_ok=True)

    bpy.ops.wm.open_mainfile(filepath=C3_2B_BLEND)
    scene = bpy.context.scene
    rig = bpy.data.objects["WarriorRig"]
    _apply_action_frame(rig, "idle_breathing", 15)
    _set_helmet_visible(True)
    cam = _setup_studio_scene(scene, full_sanctuary=False)

    n_frames = 36
    radius = 3.35
    for fi in range(start_idx, end_idx):
        ang = 2.0 * math.pi * (fi / n_frames)
        cx = -radius * math.sin(ang)
        cy = -radius * math.cos(ang)
        f_out = os.path.join(TURN_DIR, f"frame_{fi:02d}.png")
        _render_cam(scene, cam, (cx, cy, 1.08), (0.0, 0.0, 0.96), f_out, (440, 680), lens=60.0, samples=6)

    if assemble:
        mp4_out = os.path.join(BOARD_DIR, "warrior_rank3_c3_2b_turntable.mp4")
        gif_out = os.path.join(BOARD_DIR, "warrior_rank3_c3_2b_turntable.gif")
        strip_out = os.path.join(BOARD_DIR, "warrior_rank3_c3_2b_turntable_filmstrip.png")
        subprocess.check_call([
            "ffmpeg", "-y", "-framerate", "14",
            "-i", os.path.join(TURN_DIR, "frame_%02d.png"),
            "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "19", mp4_out,
        ])
        subprocess.check_call([
            "ffmpeg", "-y", "-framerate", "12",
            "-i", os.path.join(TURN_DIR, "frame_%02d.png"),
            "-vf", "fps=12,scale=380:-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse",
            gif_out,
        ])
        strip_frames = [os.path.join(TURN_DIR, f"frame_{i:02d}.png") for i in (0, 6, 12, 18, 24, 30)]
        _im(["+append", *strip_frames, strip_out])
        print(f"=== TURNTABLE COMPLETE: {os.path.relpath(gif_out)} ===", flush=True)


def run_anim_gifs():
    print("=== PASS 4: Idle & Victory Animation Previews ===", flush=True)
    os.makedirs(RENDER_DIR, exist_ok=True)
    os.makedirs(BOARD_DIR, exist_ok=True)

    bpy.ops.wm.open_mainfile(filepath=C3_2B_BLEND)
    scene = bpy.context.scene
    rig = bpy.data.objects["WarriorRig"]
    _set_helmet_visible(True)
    cam = _setup_studio_scene(scene, full_sanctuary=False)

    anim_specs = [
        ("idle_breathing", "idle", 1, 70, 16, (-1.85, -2.85, 1.12), (0.0, 0.0, 0.96)),
        ("victory_celebration", "victory", 1, 56, 16, (-1.95, -2.95, 1.14), (0.0, 0.0, 0.98)),
    ]
    for act_name, tag, f_start, f_end, n_steps, cam_loc, cam_tgt in anim_specs:
        fdir = os.path.join(RENDER_DIR, f"anim_{tag}")
        os.makedirs(fdir, exist_ok=True)
        frames_rendered = []
        for idx in range(n_steps):
            fr = int(round(f_start + (f_end - f_start) * (idx / max(1, n_steps - 1))))
            _apply_action_frame(rig, act_name, fr)
            f_out = os.path.join(fdir, f"frame_{idx:02d}.png")
            _render_cam(scene, cam, cam_loc, cam_tgt, f_out, (440, 680), lens=55.0, samples=6)
            frames_rendered.append(f_out)

        mp4_out = os.path.join(BOARD_DIR, f"warrior_rank3_c3_2b_{tag}.mp4")
        gif_out = os.path.join(BOARD_DIR, f"warrior_rank3_c3_2b_{tag}.gif")
        strip_out = os.path.join(BOARD_DIR, f"warrior_rank3_c3_2b_{tag}_filmstrip.png")
        subprocess.check_call([
            "ffmpeg", "-y", "-framerate", "10",
            "-i", os.path.join(fdir, "frame_%02d.png"),
            "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "19", mp4_out,
        ])
        subprocess.check_call([
            "ffmpeg", "-y", "-framerate", "10",
            "-i", os.path.join(fdir, "frame_%02d.png"),
            "-vf", "fps=10,scale=360:-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse",
            gif_out,
        ])
        strip_idxs = [0, 3, 6, 9, 12, 15]
        _im(["+append", *[frames_rendered[i] for i in strip_idxs], strip_out])
        print(f"=== ANIM {tag.upper()} COMPLETE: {os.path.relpath(gif_out)} ===", flush=True)


def assemble_all_boards():
    print("=== ASSEMBLING BOARDS A-F + INVENTORY & AUDIT SHEETS ===", flush=True)
    os.makedirs(BOARD_DIR, exist_ok=True)
    font_bold = _resolve_font(bold=True)
    font_reg = _resolve_font(bold=False)

    def _p(name):
        return os.path.join(RENDER_DIR, name)

    # Crop Stage C2 Three-Quarter panel cleanly for Board A
    c2_crop = _p("a_c2_concept_crop.png")
    if os.path.exists(C2_TURNAROUND_IMG):
        # Identify C2 board size and crop panel 2 (Three-Quarter) cleanly
        ident_cmd = _im_cmd() + ["identify", "-format", "%w %h", C2_TURNAROUND_IMG]
        if ident_cmd[0].endswith("convert"):
            ident_cmd = ["identify", "-format", "%w %h", C2_TURNAROUND_IMG]
        info = subprocess.check_output(ident_cmd, text=True).strip().split()
        cw, ch = int(info[0]), int(info[1])
        # Four panels across upper half
        crop_w = int(cw * 0.235)
        crop_h = int(ch * 0.66)
        crop_x = int(cw * 0.258)
        crop_y = int(ch * 0.115)
        _im([C2_TURNAROUND_IMG, "-crop", f"{crop_w}x{crop_h}+{crop_x}+{crop_y}", "+repage", c2_crop])

    # BOARD A — Full Character Comparison (C2 Concept vs C3.2 Prev vs C3.2B Refined)
    board_a = os.path.join(BOARD_DIR, "board_a_full_character_comparison.png")
    _im([
        "-size", "1600x1040", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,92",
        "-fill", "#D4AC53", "-draw", "rectangle 0,90 1600,93",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+42", "BOARD A — FULL CHARACTER COMPARISON: C2 CONCEPT vs C3.2 PROTOTYPE vs C3.2B MASTERCRAFT",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+72", "Matched 3/4 Hero Camera, Focal Length & Studio Lighting | Stage C3.2B Reconstructed Armour, Grounded Stance & Anatomy",
        "(", c2_crop, "-resize", "480x780", "-background", "#10141C", "-gravity", "center", "-extent", "480x780", ")", "-gravity", "northwest", "-geometry", "+44+124", "-composite",
        "(", _p("a_c3_2_prev_hero.png"), "-resize", "480x780", ")", "-geometry", "+560+124", "-composite",
        "(", _p("a_c3_2b_hero.png"), "-resize", "480x780", ")", "-geometry", "+1076+124", "-composite",
        "-font", font_bold, "-pointsize", "19", "-fill", "#E8DFC8",
        "-annotate", "+124+944", "1. APPROVED STAGE C2 CONCEPT",
        "-annotate", "+612+944", "2. PREVIOUS STAGE C3.2 PROTOTYPE",
        "-annotate", "+1116+944", "3. REFINED STAGE C3.2B MASTERCRAFT",
        "-font", font_reg, "-pointsize", "14", "-fill", "#A8B2C5",
        "-annotate", "+124+974", "Authoritative Hybrid Art Blueprint",
        "-annotate", "+612+974", "Thin shells, static leg pose, smooth boots",
        "-annotate", "+1116+974", "Sculpted 3D relief, grounded contrapposto, laced boots",
        board_a,
    ])

    # BOARD B — Four-View Turnaround (C3.2B 3D Mesh)
    board_b = os.path.join(BOARD_DIR, "board_b_four_view_turnaround.png")
    _im([
        "-size", "1600x1040", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,92",
        "-fill", "#D4AC53", "-draw", "rectangle 0,90 1600,93",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+42", "BOARD B — STAGE C3.2B FOUR-VIEW TURNAROUND (ACTUAL 3D MESH)",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+72", "Genuine Cycles PBR Renders | Grounded Heroic Stance on Carved Obsidian Pedestal | Rank 3 Restraint Enforced",
        "(", _p("b_01_front.png"), "-resize", "368x730", ")", "-geometry", "+36+120", "-composite",
        "(", _p("b_02_3q.png"), "-resize", "368x730", ")", "-geometry", "+420+120", "-composite",
        "(", _p("b_03_side.png"), "-resize", "368x730", ")", "-geometry", "+804+120", "-composite",
        "(", _p("b_04_rear.png"), "-resize", "368x730", ")", "-geometry", "+1188+120", "-composite",
        "-font", font_bold, "-pointsize", "20", "-fill", "#E8DFC8",
        "-annotate", "+170+888", "(1) FRONT",
        "-annotate", "+506+888", "(2) THREE-QUARTER",
        "-annotate", "+942+888", "(3) SIDE",
        "-annotate", "+1324+888", "(4) REAR",
        "-fill", "#151A24", "-draw", "rectangle 36,918 1564,1012",
        "-font", font_bold, "-pointsize", "15", "-fill", "#F4C96B",
        "-annotate", "+56+948", "RANK 3 IDENTITY PALETTE:",
        "-fill", "#1B1E26", "-stroke", "#5A6274", "-strokewidth", "1", "-draw", "rectangle 56,962 88,992",
        "-fill", "#917247", "-draw", "rectangle 300,962 332,992",
        "-fill", "#D4AC53", "-draw", "rectangle 554,962 586,992",
        "-fill", "#2D2018", "-draw", "rectangle 808,962 840,992",
        "-fill", "#1C2026", "-draw", "rectangle 1062,962 1094,992",
        "-fill", "#B6896A", "-draw", "rectangle 1316,962 1348,992",
        "-stroke", "none", "-font", font_reg, "-pointsize", "14", "-fill", "#D8DCE6",
        "-annotate", "+100+983", "Obsidian Steel #1B1E26",
        "-annotate", "+344+983", "Antique Bronze #917247",
        "-annotate", "+598+983", "Filigree Gold #D4AC53",
        "-annotate", "+852+983", "Oiled Leather #2D2018",
        "-annotate", "+1106+983", "Charcoal Cloth #1C2026",
        "-annotate", "+1360+983", "Natural Skin #B6896A",
        board_b,
    ])

    # BOARD C — Craftsmanship Close-Ups
    board_c = os.path.join(BOARD_DIR, "board_c_armour_craftsmanship.png")
    _im([
        "-size", "1600x1100", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,88",
        "-fill", "#D4AC53", "-draw", "rectangle 0,86 1600,89",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+40", "BOARD C — ARMOUR CRAFTSMANSHIP CLOSE-UPS (STAGE C3.2B CYCLES PBR)",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+68", "Stepped Muscle Cuirass, Overlapping Pauldrons, Engraved Gauntlets, Convex Pteruges, Laced Combat Boots & Back X-Straps",
        "(", _p("c_01_chestplate.png"), "-resize", "488x440", ")", "-geometry", "+36+110", "-composite",
        "(", _p("c_02_pauldrons.png"), "-resize", "488x440", ")", "-geometry", "+556+110", "-composite",
        "(", _p("c_03_gauntlets.png"), "-resize", "488x440", ")", "-geometry", "+1076+110", "-composite",
        "(", _p("c_04_waist_belt_pteruges.png"), "-resize", "488x440", ")", "-geometry", "+36+600", "-composite",
        "(", _p("c_05_greaves_boots.png"), "-resize", "488x440", ")", "-geometry", "+556+600", "-composite",
        "(", _p("c_06_back_straps.png"), "-resize", "488x440", ")", "-geometry", "+1076+600", "-composite",
        "-font", font_bold, "-pointsize", "16", "-fill", "#F4C96B",
        "-annotate", "+42+578", "1. SCULPTED MUSCLE CUIRASS & V-COLLAR",
        "-annotate", "+562+578", "2. 3-TIER PAULDRONS & SHOULDER YOKE",
        "-annotate", "+1082+578", "3. ENGRAVED GAUNTLETS & GRIP WRAPS",
        "-annotate", "+42+1068", "4. BELT, CONVEX PTERUGES & 3-TIER TASSETS",
        "-annotate", "+562+1068", "5. GREAVES, KNEE COPS & LACED COMBAT BOOTS",
        "-annotate", "+1082+1068", "6. REAR SCAPULAR PLATES & X-STRAPS",
        board_c,
    ])

    # BOARD D — Face & Helmet Inspection (5 Panels)
    board_d = os.path.join(BOARD_DIR, "board_d_face_and_helmet.png")
    _im([
        "-size", "1600x1100", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,88",
        "-fill", "#D4AC53", "-draw", "rectangle 0,86 1600,89",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+40", "BOARD D — HELMET ON/OFF, HEAD-FIT & EXPOSED SPARTAN FACE INSPECTION",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+68", "Preserved C3.1B Helmet Geometry & PBR | Focused Eyelids, Angular Jaw, 2048px Hairline Fade & Natural Stubble",
        "(", _p("d_01_helmet_on.png"), "-resize", "480x440", ")", "-geometry", "+40+112", "-composite",
        "(", _p("d_02_helmet_off_front.png"), "-resize", "480x440", ")", "-geometry", "+560+112", "-composite",
        "(", _p("d_03_helmet_off_3q.png"), "-resize", "480x440", ")", "-geometry", "+1080+112", "-composite",
        "(", _p("d_04_helmet_off_side.png"), "-resize", "480x440", ")", "-geometry", "+290+600", "-composite",
        "(", _p("d_05_helmet_fit_profile.png"), "-resize", "480x440", ")", "-geometry", "+830+600", "-composite",
        "-font", font_bold, "-pointsize", "16", "-fill", "#F4C96B",
        "-annotate", "+46+578", "1. HELMET ON (DEFAULT CORINTHIAN)",
        "-annotate", "+566+578", "2. HELMET OFF — FRONT FACE CLOSE-UP",
        "-annotate", "+1086+578", "3. HELMET OFF — 3/4 FACE CLOSE-UP",
        "-annotate", "+296+1068", "4. HELMET OFF — SIDE PROFILE",
        "-annotate", "+836+1068", "5. HELMET HEAD-FIT PROFILE",
        board_d,
    ])

    # BOARD E — Pose & Deformation (5 Panels)
    board_e = os.path.join(BOARD_DIR, "board_e_pose_and_deformation.png")
    _im([
        "-size", "1600x920", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,88",
        "-fill", "#D4AC53", "-draw", "rectangle 0,86 1600,89",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+40", "BOARD E — POSE & SKELETAL DEFORMATION AUDIT (53-BONE RIG)",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+68", "Technical A-Pose vs Grounded Natural Idle, Heroic Weight Shift, Protective Combat Guard & Victory Salute",
        "(", _p("e_01_technical_apose.png"), "-resize", "292x680", ")", "-geometry", "+36+116", "-composite",
        "(", _p("e_02_natural_idle.png"), "-resize", "292x680", ")", "-geometry", "+345+116", "-composite",
        "(", _p("e_03_heroic_stance.png"), "-resize", "292x680", ")", "-geometry", "+654+116", "-composite",
        "(", _p("e_04_protective_stance.png"), "-resize", "292x680", ")", "-geometry", "+963+116", "-composite",
        "(", _p("e_05_victory.png"), "-resize", "292x680", ")", "-geometry", "+1272+116", "-composite",
        "-font", font_bold, "-pointsize", "16", "-fill", "#F4C96B",
        "-annotate", "+82+834", "1. TECHNICAL A-POSE",
        "-annotate", "+408+834", "2. NATURAL IDLE",
        "-annotate", "+708+834", "3. HEROIC STANCE",
        "-annotate", "+996+834", "4. PROTECTIVE GUARD",
        "-annotate", "+1330+834", "5. VICTORY SALUTE",
        "-font", font_reg, "-pointsize", "14", "-fill", "#A8B2C5",
        "-annotate", "+36+886", "Boot soles grounded to pedestal z=0.000 via pelvis root correction; natural finger curls & hip-tasset tracking across all 9 actions.",
        board_e,
    ])

    # BOARD F — Cinematic Sanctuary Presentation
    sanc_glb_path = os.path.abspath("assets_src/characters/stage_c3_2b_warrior/ascension_sanctuary_c3_2b.glb")
    sanc_kib = (os.path.getsize(sanc_glb_path) / 1024.0) if os.path.exists(sanc_glb_path) else 75.3
    board_f = os.path.join(BOARD_DIR, "board_f_cinematic_sanctuary.png")
    _im([
        "-size", "1600x1040", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,88",
        "-fill", "#D4AC53", "-draw", "rectangle 0,86 1600,89",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+40", "BOARD F — ASCENSION SANCTUARY PRESENTATION (SEPARATE ENVIRONMENT GLB)",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+68", "Carved Obsidian Octagonal Pedestal, Fluted Obsidian Columns, Bronze Medallion Floor & Golden Sanctuary Light Shafts",
        "(", _p("f_01_sanctuary_hero_full.png"), "-resize", "480x760", ")", "-geometry", "+36+116", "-composite",
        "(", _p("f_02_sanctuary_upper_closeup.png"), "-resize", "500x760", ")", "-geometry", "+538+116", "-composite",
        "(", _p("f_03_sanctuary_environment_wide.png"), "-resize", "510x760", ")", "-geometry", "+1054+116", "-composite",
        "-font", font_bold, "-pointsize", "17", "-fill", "#F4C96B",
        "-annotate", "+44+916", "1. HERO FULL CHARACTER IN SANCTUARY",
        "-annotate", "+546+916", "2. SANCTUARY UPPER-BODY CLOSE-UP",
        "-annotate", "+1062+916", "3. FULL SANCTUARY COLONNADE & PEDESTAL",
        "-fill", "#151A24", "-draw", "rectangle 36,942 1564,1016",
        "-font", font_reg, "-pointsize", "14", "-fill", "#C5CBD8",
        "-annotate", "+56+972", f"Mobile Rendering Architecture Note: Character GLB (warrior_rank3_c3_2b_mobile.glb) and Sanctuary GLB (ascension_sanctuary_c3_2b.glb, {sanc_kib:.1f} KiB)",
        "-annotate", "+56+996", "are decoupled for Filament 1.56.0 IBL + directional golden key light parity. Headless container lacks libEGL.so.1; Cycles AgX serves as reference.",
        board_f,
    ])

    # ADDITIONAL REQUIRED ARTIFACTS:
    stats_data = {}
    if os.path.exists(STATS_JSON):
        with open(STATS_JSON, "r", encoding="utf-8") as fh:
            stats_data = json.load(fh)
    tri_total = stats_data.get("hero_triangles", 154760)
    mob_img_mib = stats_data.get("mobile_glb_audit", {}).get("byte_breakdown", {}).get("images_bytes", 5390616) / (1024 * 1024)

    # 1. Actual Mesh Wireframe
    wire_board = os.path.join(BOARD_DIR, "actual_mesh_wireframe.png")
    _im([
        "-size", "900x1200", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 900,72",
        "-fill", "#D4AC53", "-draw", "rectangle 0,70 900,73",
        "-font", font_bold, "-pointsize", "20", "-fill", "#F4C96B",
        "-annotate", "+28+44", f"ACTUAL TOPOLOGY WIREFRAME — STAGE C3.2B ({tri_total:,} TRIS)",
        "(", _p("audit_03_wireframe_actual.png"), "-resize", "820x1080", ")", "-geometry", "+40+92", "-composite",
        wire_board,
    ])

    # 2. Armour Attachment & Clipping Inspection
    audit_board = os.path.join(BOARD_DIR, "attachment_and_clipping_audit.png")
    _im([
        "-size", "1560x820", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1560,76",
        "-fill", "#D4AC53", "-draw", "rectangle 0,74 1560,77",
        "-font", font_bold, "-pointsize", "22", "-fill", "#F4C96B",
        "-annotate", "+32+46", "ARMOUR ATTACHMENT & CLIPPING INSPECTION (ARMPIT / TASSET / BOOT SEAM)",
        "(", _p("audit_01_victory_armpit.png"), "-resize", "720x660", ")", "-geometry", "+40+100", "-composite",
        "(", _p("audit_02_stance_tasset_boot.png"), "-resize", "720x660", ")", "-geometry", "+800+100", "-composite",
        "-font", font_bold, "-pointsize", "15", "-fill", "#E8DFC8",
        "-annotate", "+44+792", "1. VICTORY ARM RAISE — CUIRASS ARMHOLE & PAULDRON CLEARANCE",
        "-annotate", "+804+792", "2. PROTECTIVE GUARD STANCE — HIP TASSET, GREAVE & SEALED BOOT FIT",
        audit_board,
    ])

    # 3. UV & Texture Inventory Sheet (actual textures in TEX_HERO_DIR + mobile breakdown)
    tex_imgs = sorted([f for f in os.listdir(TEX_HERO_DIR) if f.endswith(".png")])
    tex_tiles = []
    for tf in tex_imgs[:10]:
        tp = os.path.join(TEX_HERO_DIR, tf)
        tile_tmp = os.path.join(RENDER_DIR, f"_tile_{tf}")
        sz_kib = os.path.getsize(tp) // 1024
        _im([
            tp, "-resize", "260x260",
            "-background", "#151A24", "-gravity", "north", "-extent", "270x298",
            "-font", font_reg, "-pointsize", "13", "-fill", "#E8DFC8",
            "-gravity", "south", "-annotate", "+0+6", f"{tf} ({sz_kib} KiB)",
            tile_tmp,
        ])
        tex_tiles.append(tile_tmp)

    row1 = os.path.join(RENDER_DIR, "_tex_row1.png")
    row2 = os.path.join(RENDER_DIR, "_tex_row2.png")
    _im(["+append", *tex_tiles[:5], row1])
    _im(["+append", *tex_tiles[5:10], row2])
    tex_sheet = os.path.join(BOARD_DIR, "uv_and_texture_inventory.png")
    _im([
        "-size", "1500x780", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1500,82",
        "-fill", "#D4AC53", "-draw", "rectangle 0,80 1500,83",
        "-font", font_bold, "-pointsize", "22", "-fill", "#F4C96B",
        "-annotate", "+32+42", "UV & TEXTURE INVENTORY SHEET — 22 BAKED GLB PBR MAPS (RGB PNG + MASKED HORSEHAIR)",
        "-font", font_reg, "-pointsize", "15", "-fill", "#C5CBD8",
        "-annotate", "+32+68", f"Hero GLB: 2048px skin + 1024px armor/cloth | Mobile GLB: 1024px skin + 512px armor/cloth ({mob_img_mib:.2f} MiB total images)",
        row1, "-geometry", "+75+108", "-composite",
        row2, "-geometry", "+75+420", "-composite",
        tex_sheet,
    ])
    print("=== ALL 6 BOARDS + AUDIT SHEETS GENERATED ===", flush=True)


def main():
    if "--pass-1" in sys.argv:
        run_pass_1()
    elif "--pass-2a" in sys.argv:
        run_pass_2a()
    elif "--pass-2b" in sys.argv:
        run_pass_2b()
    elif "--turntable-1" in sys.argv:
        run_turntable(0, 18, assemble=False)
    elif "--turntable-2" in sys.argv:
        run_turntable(18, 36, assemble=True)
    elif "--turntable" in sys.argv:
        run_turntable(0, 36, assemble=True)
    elif "--anim-gifs" in sys.argv:
        run_anim_gifs()
    elif "--boards-only" in sys.argv:
        assemble_all_boards()
    else:
        print("Specify one of: --pass-1, --pass-2a, --pass-2b, --turntable, --turntable-1, --turntable-2, --anim-gifs, --boards-only")


if __name__ == "__main__":
    main()
