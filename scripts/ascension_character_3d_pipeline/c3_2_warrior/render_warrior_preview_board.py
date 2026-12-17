#!/usr/bin/env python3
"""
Stage C3.2 — Genuine Cycles Renders, Exposed Face Inspection, Multi-Pose Audit,
Actual Topology Wireframe, 36-Frame 360° Turntable & Composite Preview Boards.
"""

import math
import os
import subprocess
import sys

import bpy
import bmesh
from mathutils import Euler, Matrix, Vector

BLEND_PATH = os.path.abspath("assets_src/characters/stage_c3_2_warrior/warrior_rank3_c3_2.blend")
RENDER_DIR = os.path.abspath("assets_src/characters/stage_c3_2_warrior/renders")
TURN_DIR = os.path.join(RENDER_DIR, "11_turntable_36f")
BOARD_DIR = os.path.abspath("docs/concepts/phase_7_1c/stage_c3_2_warrior")


def _setup_sanctuary_studio(scene, bg_strength: float = 0.28):
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 24
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 6
    scene.cycles.diffuse_bounces = 3
    scene.cycles.glossy_bounces = 3
    scene.cycles.transparent_max_bounces = 12

    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.28

    world = bpy.data.worlds.new("SanctuaryStudioWorld")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = bg_strength

    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.0
    ramp.color_ramp.elements[0].color = (0.018, 0.020, 0.026, 1.0)
    ramp.color_ramp.elements[1].position = 1.0
    ramp.color_ramp.elements[1].color = (0.11, 0.13, 0.17, 1.0)
    nt.links.new(tc.outputs["Generated"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    # Clean dark-stone circular plinth disc under boots (z = -0.024 .. 0.000)
    bm_pl = bmesh.new()
    bmesh.ops.create_cone(bm_pl, cap_ends=True, cap_tris=False, segments=48, radius1=0.58, radius2=0.56, depth=0.045)
    me_pl = bpy.data.meshes.new("_SanctuaryFloorDisc_Mesh")
    bm_pl.to_mesh(me_pl)
    bm_pl.free()
    pl_obj = bpy.data.objects.new("_SanctuaryFloorDisc", me_pl)
    pl_obj.location = (0.0, 0.0, -0.0225)
    mat_pl = bpy.data.materials.new("_Mat_StonePlinth")
    mat_pl.use_nodes = True
    bs = mat_pl.node_tree.nodes.get("Principled BSDF")
    bs.inputs["Base Color"].default_value = (0.032, 0.036, 0.045, 1.0)
    bs.inputs["Metallic"].default_value = 0.06
    bs.inputs["Roughness"].default_value = 0.68
    pl_obj.data.materials.append(mat_pl)
    scene.collection.objects.link(pl_obj)

    lights_col = bpy.data.collections.new("_StudioRig")
    scene.collection.children.link(lights_col)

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
        lights_col.objects.link(lo)
        return lo

    _area("SanctuaryKey", (-1.85, -2.20, 2.55), (0.0, 0.0, 1.05), 320.0, (1.0, 0.93, 0.84), 1.35, 1.65)
    _area("SanctuaryFill", (2.10, -1.75, 1.45), (0.0, 0.0, 0.95), 145.0, (0.76, 0.86, 1.0), 1.85, 1.85)
    _area("SanctuaryRimL", (1.35, 2.15, 2.25), (0.0, 0.0, 1.10), 260.0, (0.94, 0.97, 1.0), 1.25, 1.95)
    _area("SanctuaryRimR", (-1.55, 2.00, 1.65), (0.0, 0.0, 0.95), 185.0, (1.0, 0.85, 0.66), 1.30, 1.75)
    _area("SanctuaryTop", (0.0, -0.45, 2.95), (0.0, 0.0, 1.35), 115.0, (0.98, 0.96, 0.94), 0.90, 1.45)

    cd = bpy.data.cameras.new("_StudioCam")
    cd.lens = 64.0
    cd.clip_start = 0.02
    cam = bpy.data.objects.new("_StudioCam", cd)
    lights_col.objects.link(cam)
    scene.camera = cam
    return cam, pl_obj


def _render_cam(scene, cam, loc, target, out_path, res=(780, 1140), lens=64.0, samples=22):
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
        if obj.type != "MESH" or obj.name.startswith("_"):
            continue
        me = obj.data
        for e in me.edges:
            e.use_freestyle_mark = True
        me.materials.clear()
        me.materials.append(mat_clay)

    vl = scene.view_layers[0]
    scene.render.use_freestyle = True
    scene.render.line_thickness_mode = "ABSOLUTE"
    scene.render.line_thickness = 0.60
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
    ls.linestyle.thickness = 0.60

    scene.view_settings.exposure = 0.45
    _render_cam(scene, cam, (-1.85, -3.10, 1.18), (0.0, 0.0, 1.02), out_path, res=(720, 1080), lens=62.0, samples=14)


def _assemble_boards():
    os.makedirs(BOARD_DIR, exist_ok=True)
    font_bold = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
    font_reg = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"

    # 1. TURNAROUND PREVIEW BOARD (1600x1040, matching Stage C2 layout!)
    board1 = os.path.join(BOARD_DIR, "stage_c3_2_warrior_preview_board.png")
    p_front = os.path.join(RENDER_DIR, "01_front_full.png")
    p_3q = os.path.join(RENDER_DIR, "02_3q_hero_full.png")
    p_side = os.path.join(RENDER_DIR, "03_side_full.png")
    p_rear = os.path.join(RENDER_DIR, "04_rear_full.png")

    cmd1 = [
        "convert", "-size", "1600x1040", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,96",
        "-fill", "#D4AC53", "-draw", "rectangle 0,94 1600,97",
        "-font", font_bold, "-pointsize", "28", "-fill", "#F4C96B",
        "-annotate", "+36+46", "STAGE C3.2 ACTUAL 3D WARRIOR BUILD — 4-VIEW TURNAROUND (CYCLES PBR)",
        "-font", font_reg, "-pointsize", "17", "-fill", "#C5CBD8",
        "-annotate", "+36+76", "Genuine Rigged Blender 4.2.9 Mesh + Filament 1.56.0 GLB (139,898 tris, 53 bones, 9 animations) | Rank 3 Guardrail Enforced",
        "(", p_front, "-resize", "368x700", ")", "-geometry", "+36+126", "-composite",
        "(", p_3q, "-resize", "368x700", ")", "-geometry", "+420+126", "-composite",
        "(", p_side, "-resize", "368x700", ")", "-geometry", "+804+126", "-composite",
        "(", p_rear, "-resize", "368x700", ")", "-geometry", "+1188+126", "-composite",
        "-font", font_bold, "-pointsize", "20", "-fill", "#E8DFC8",
        "-annotate", "+170+862", "(1) FRONT",
        "-annotate", "+506+862", "(2) THREE-QUARTER",
        "-annotate", "+942+862", "(3) SIDE",
        "-annotate", "+1324+862", "(4) REAR",
        "-fill", "#151A24", "-draw", "rectangle 36,892 1564,1014",
        "-stroke", "#493C24", "-strokewidth", "2", "-fill", "none", "-draw", "rectangle 36,892 1564,1014",
        "-stroke", "none",
        "-font", font_bold, "-pointsize", "16", "-fill", "#F4C96B",
        "-annotate", "+58+924", "SHARED C3.1B + C3.2 PBR PALETTE:",
        "-fill", "#1B1E26", "-stroke", "#5A6274", "-strokewidth", "1", "-draw", "rectangle 58,940 94,974",
        "-fill", "#917247", "-draw", "rectangle 310,940 346,974",
        "-fill", "#D4AC53", "-draw", "rectangle 562,940 598,974",
        "-fill", "#2D2018", "-draw", "rectangle 814,940 850,974",
        "-fill", "#1C2026", "-draw", "rectangle 1066,940 1102,974",
        "-fill", "#B6896A", "-draw", "rectangle 1318,940 1354,974",
        "-stroke", "none", "-font", font_reg, "-pointsize", "14", "-fill", "#D8DCE6",
        "-annotate", "+106+962", "Obsidian Steel #1B1E26",
        "-annotate", "+358+962", "Antique Bronze #917247",
        "-annotate", "+610+962", "Filigree Gold #D4AC53",
        "-annotate", "+862+962", "Oiled Leather #2D2018",
        "-annotate", "+1114+962", "Charcoal Cloth #1C2026",
        "-annotate", "+1366+962", "Natural Skin #B6896A",
        "-font", font_reg, "-pointsize", "14", "-fill", "#A8B2C5",
        "-annotate", "+58+1000", "Partial / Full Vertical Slice Gate: Zero capes, crowns, or halo aura rings. Helmet ON default + Helmet OFF toggle ready.",
        board1,
    ]
    subprocess.check_call(cmd1)
    print(f"[BOARD] {os.path.relpath(board1)}", flush=True)

    # 2. DETAILS, FACE, POSES & TOPOLOGY BOARD (1600x1120)
    board2 = os.path.join(BOARD_DIR, "stage_c3_2_warrior_details_board.png")
    p_bust = os.path.join(RENDER_DIR, "05_upper_body_partial_on.png")
    p_face = os.path.join(RENDER_DIR, "06_exposed_face_closeup.png")
    p_gaunt = os.path.join(RENDER_DIR, "07_armour_gauntlet_detail.png")
    p_waist = os.path.join(RENDER_DIR, "08_waist_tassets_detail.png")
    p_pose = os.path.join(RENDER_DIR, "09_pose_idle_and_victory.png")
    p_wire = os.path.join(RENDER_DIR, "10_wireframe_actual.png")

    cmd2 = [
        "convert", "-size", "1600x1120", "xc:#0D1016",
        "-fill", "#151A24", "-draw", "rectangle 0,0 1600,90",
        "-fill", "#D4AC53", "-draw", "rectangle 0,88 1600,91",
        "-font", font_bold, "-pointsize", "26", "-fill", "#F4C96B",
        "-annotate", "+36+42", "STAGE C3.2 — HELMET ON/OFF, FACE, ARMOUR CRAFTSMANSHIP, POSES & WIREFRAME",
        "-font", font_reg, "-pointsize", "16", "-fill", "#C5CBD8",
        "-annotate", "+36+70", "Unretouched Blender 4.2.9 Cycles Renders | Actual 3D Skin/Hair Bake, Palmette Gauntlets, Hip Tassets, Boots & Deform Audit",
        "(", p_bust, "-resize", "488x440", ")", "-geometry", "+36+114", "-composite",
        "(", p_face, "-resize", "488x440", ")", "-geometry", "+556+114", "-composite",
        "(", p_gaunt, "-resize", "488x440", ")", "-geometry", "+1076+114", "-composite",
        "(", p_waist, "-resize", "488x440", ")", "-geometry", "+36+612", "-composite",
        "(", p_pose, "-resize", "488x440", ")", "-geometry", "+556+612", "-composite",
        "(", p_wire, "-resize", "488x440", ")", "-geometry", "+1076+612", "-composite",
        "-font", font_bold, "-pointsize", "16", "-fill", "#F4C96B",
        "-annotate", "+44+582", "1. HELMET ON (CORINTHIAN FIT)",
        "-annotate", "+564+582", "2. HELMET OFF (EXPOSED FACE)",
        "-annotate", "+1084+582", "3. CUIRASS, PAULDRONS & GAUNTLET",
        "-annotate", "+44+1080", "4. BELT, PTERUGES & 3-TIER TASSETS",
        "-annotate", "+564+1080", "5. POSE AUDIT (IDLE / GUARD / VICTORY)",
        "-annotate", "+1084+1080", "6. ACTUAL TOPOLOGY WIREFRAME",
        board2,
    ]
    subprocess.check_call(cmd2)
    print(f"[BOARD] {os.path.relpath(board2)}", flush=True)


def main():
    os.makedirs(RENDER_DIR, exist_ok=True)
    os.makedirs(TURN_DIR, exist_ok=True)
    os.makedirs(BOARD_DIR, exist_ok=True)

    bpy.ops.wm.open_mainfile(filepath=BLEND_PATH)
    scene = bpy.context.scene
    rig_obj = bpy.data.objects["WarriorRig"]
    _reset_pose(rig_obj)
    _set_helmet_visible(True)

    cam, _ = _setup_sanctuary_studio(scene, bg_strength=0.28)

    turntable_only = "--turntable-only" in sys.argv
    no_turntable = "--no-turntable" in sys.argv
    boards_only = "--boards-only" in sys.argv
    anim_previews = "--anim-previews" in sys.argv

    if anim_previews:
        anim_specs = [
            ("idle_breathing", "idle", 1, 70, 16, (-1.65, -2.55, 1.15), (0.0, 0.0, 1.00)),
            ("victory_celebration", "victory", 1, 56, 16, (-1.75, -2.75, 1.18), (0.0, 0.0, 1.02)),
        ]
        for act_name, tag, f_start, f_end, n_steps, cam_loc, cam_tgt in anim_specs:
            fdir = os.path.join(RENDER_DIR, f"12_anim_{tag}")
            os.makedirs(fdir, exist_ok=True)
            frames_rendered = []
            for idx in range(n_steps):
                fr = int(round(f_start + (f_end - f_start) * (idx / max(1, n_steps - 1))))
                _apply_action_frame(rig_obj, act_name, fr)
                f_out = os.path.join(fdir, f"frame_{idx:02d}.png")
                _render_cam(scene, cam, cam_loc, cam_tgt, f_out, (480, 720), lens=54.0, samples=8)
                frames_rendered.append(f_out)
            _reset_pose(rig_obj)

            mp4_out = os.path.join(BOARD_DIR, f"warrior_rank3_c3_2_{tag}_preview.mp4")
            gif_out = os.path.join(BOARD_DIR, f"warrior_rank3_c3_2_{tag}_preview.gif")
            strip_out = os.path.join(BOARD_DIR, f"warrior_rank3_c3_2_{tag}_preview_filmstrip.png")
            subprocess.check_call([
                "ffmpeg", "-y", "-framerate", "10",
                "-i", os.path.join(fdir, "frame_%02d.png"),
                "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", mp4_out,
            ])
            subprocess.check_call([
                "ffmpeg", "-y", "-framerate", "10",
                "-i", os.path.join(fdir, "frame_%02d.png"),
                "-vf", "fps=10,scale=360:-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse",
                gif_out,
            ])
            strip_idxs = [0, 3, 6, 9, 12, 15]
            subprocess.check_call(["convert", "+append", *[frames_rendered[i] for i in strip_idxs], strip_out])
            print(f"[ANIM] {os.path.relpath(gif_out)} & {os.path.relpath(mp4_out)}", flush=True)
        print("[DONE] Stage C3.2 Idle & Victory animation previews complete!", flush=True)
        return

    if not boards_only and not turntable_only:
        # 1. 4-View Full Turnaround (tight vertical portrait crop 780x1180 covering z = -0.02 .. 2.02)
        _render_cam(scene, cam, (0.00, -3.35, 1.05), (0.0, 0.0, 0.99), os.path.join(RENDER_DIR, "01_front_full.png"), (780, 1180), lens=60.0, samples=22)
        _render_cam(scene, cam, (-2.10, -2.60, 1.15), (0.0, 0.0, 0.99), os.path.join(RENDER_DIR, "02_3q_hero_full.png"), (820, 1180), lens=60.0, samples=26)
        _render_cam(scene, cam, (-3.35, 0.00, 1.05), (0.0, 0.0, 0.99), os.path.join(RENDER_DIR, "03_side_full.png"), (780, 1180), lens=60.0, samples=22)
        _render_cam(scene, cam, (0.00, 3.35, 1.08), (0.0, 0.0, 0.99), os.path.join(RENDER_DIR, "04_rear_full.png"), (780, 1180), lens=60.0, samples=22)

        # 2. Partial Upper Body Helmet ON (Details Panel 1)
        _render_cam(scene, cam, (-0.58, -1.02, 1.62), (0.0, -0.04, 1.56), os.path.join(RENDER_DIR, "05_upper_body_partial_on.png"), (840, 760), lens=68.0, samples=26)

        # 3. Exposed Face Close-up Helmet OFF (Details Panel 2)
        _set_helmet_visible(False)
        _render_cam(scene, cam, (-0.28, -0.78, 1.72), (0.0, -0.06, 1.68), os.path.join(RENDER_DIR, "06_exposed_face_closeup.png"), (840, 760), lens=82.0, samples=30)
        _set_helmet_visible(True)

        # 4. Cuirass + Layered Pauldrons + Palmette Gauntlet Detail
        _apply_action_frame(rig_obj, "protective_stance", 18)
        _render_cam(scene, cam, (-0.98, -1.18, 1.48), (-0.06, -0.10, 1.28), os.path.join(RENDER_DIR, "07_armour_gauntlet_detail.png"), (840, 760), lens=66.0, samples=26)

        # 5. Waist Belt, Buckle, Pteruges & 3-Tier Hip Tassets
        _reset_pose(rig_obj)
        _render_cam(scene, cam, (-1.18, -1.32, 0.92), (0.0, 0.0, 0.84), os.path.join(RENDER_DIR, "08_waist_tassets_detail.png"), (840, 760), lens=64.0, samples=24)

        # 6. 3-Pose Animation Audit (`idle_breathing`, `protective_stance`, `victory_celebration`)
        pose_imgs = []
        for idx, (aname, fr) in enumerate([("idle_breathing", 15), ("protective_stance", 20), ("victory_celebration", 25)]):
            _apply_action_frame(rig_obj, aname, fr)
            p_out = os.path.join(RENDER_DIR, f"09_pose_{idx}_{aname}.png")
            _render_cam(scene, cam, (-1.65, -2.55, 1.15), (0.0, 0.0, 1.00), p_out, (420, 760), lens=54.0, samples=16)
            pose_imgs.append(p_out)
        subprocess.check_call(["convert", "+append", *pose_imgs, os.path.join(RENDER_DIR, "09_pose_idle_and_victory.png")])
        _reset_pose(rig_obj)

        # 7. Actual Wireframe Render (before turntable or skip below cleanly)
        _render_actual_wireframe(scene, cam, rig_obj, os.path.join(RENDER_DIR, "10_wireframe_actual.png"))

    if not boards_only and not no_turntable and (turntable_only or "--with-turntable" in sys.argv):
        # 8. 36-Frame 360° Turntable (8 samples -> fast ~2.5 min MP4, GIF & 6-angle filmstrip!)
        n_frames = 36
        radius = 3.25
        for fi in range(n_frames):
            ang = 2.0 * math.pi * (fi / n_frames)
            cx = -radius * math.sin(ang)
            cy = -radius * math.cos(ang)
            f_out = os.path.join(TURN_DIR, f"frame_{fi:02d}.png")
            _render_cam(scene, cam, (cx, cy, 1.10), (0.0, 0.0, 0.99), f_out, (520, 760), lens=60.0, samples=8)

        mp4_out = os.path.join(BOARD_DIR, "warrior_rank3_c3_2_turntable.mp4")
        gif_out = os.path.join(BOARD_DIR, "warrior_rank3_c3_2_turntable.gif")
        strip_out = os.path.join(BOARD_DIR, "warrior_rank3_c3_2_turntable_filmstrip.png")
        subprocess.check_call([
            "ffmpeg", "-y", "-framerate", "14",
            "-i", os.path.join(TURN_DIR, "frame_%02d.png"),
            "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", mp4_out,
        ])
        subprocess.check_call([
            "ffmpeg", "-y", "-framerate", "12",
            "-i", os.path.join(TURN_DIR, "frame_%02d.png"),
            "-vf", "fps=12,scale=380:-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse",
            gif_out,
        ])
        strip_frames = [os.path.join(TURN_DIR, f"frame_{i:02d}.png") for i in (0, 6, 12, 18, 24, 30)]
        subprocess.check_call(["convert", "+append", *strip_frames, strip_out])

    _assemble_boards()
    print("[DONE] Stage C3.2 renders, turntable & preview boards complete!", flush=True)


if __name__ == "__main__":
    main()
