#!/usr/bin/env python3
"""
Stage C3.1B — Helmet Fitting to Actual Warrior Head, Pose/Clearance Audit,
Actual Wireframe Render, Actual Full PBR Hero Render, and Helmet ON/OFF Verification.
"""

import json
import math
import os
import sys

import bpy
from mathutils import Euler, Matrix, Vector
from mathutils.bvhtree import BVHTree

OUT_ROOT = os.environ.get("HELMET_C3_1B_OUT_DIR", os.path.abspath("assets_src/characters/stage_c3_1b_helmet"))
RENDER_DIR = os.path.join(OUT_ROOT, "renders")
HELMET_BLEND = os.path.join(OUT_ROOT, "warrior_rank3_helmet_c3_1b.blend")
WARRIOR_SOURCE_BLEND = os.environ.get(
    "WARRIOR_SOURCE_BLEND",
    os.path.abspath("assets_src/characters/warrior_rank3_source.blend"),
)
FITTED_BLEND = os.path.join(OUT_ROOT, "warrior_rank3_with_helmet_c3_1b.blend")
FIT_AUDIT_JSON = os.path.join(OUT_ROOT, "warrior_head_fit_audit.json")

CANONICAL_HEAD_PIVOT = Vector((0.0, -0.0498, 1.7121))


def _setup_cycles_scene(scene, bg_strength=0.32):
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
    scene.cycles.samples = 24
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 6
    scene.cycles.diffuse_bounces = 3
    scene.cycles.glossy_bounces = 3
    scene.cycles.transparent_max_bounces = 12

    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.28

    world = bpy.data.worlds.new("AcceptanceWorld")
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
    ramp.color_ramp.elements[0].color = (0.020, 0.023, 0.030, 1.0)
    ramp.color_ramp.elements[1].position = 1.0
    ramp.color_ramp.elements[1].color = (0.145, 0.165, 0.220, 1.0)
    nt.links.new(tc.outputs["Generated"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])


def _add_area_light(col, name, loc, target, energy, color, size_x, size_y):
    ld = bpy.data.lights.new(name, type="AREA")
    ld.energy = energy
    ld.color = color
    ld.shape = "RECTANGLE"
    ld.size = size_x
    ld.size_y = size_y
    lo = bpy.data.objects.new(name, ld)
    lo.location = Vector(loc)
    lo.rotation_euler = (Vector(target) - lo.location).to_track_quat("-Z", "Y").to_euler()
    col.objects.link(lo)
    return lo


def _add_camera(col, name="RenderCam", lens=72.0):
    cd = bpy.data.cameras.new(name)
    cd.lens = lens
    cd.clip_start = 0.01
    co = bpy.data.objects.new(name, cd)
    col.objects.link(co)
    return co


def _render_cam(scene, cam, loc, target, out_path, res=(900, 900), lens=72.0, samples=24):
    cam.location = Vector(loc)
    cam.rotation_euler = (Vector(target) - cam.location).to_track_quat("-Z", "Y").to_euler()
    cam.data.lens = lens
    scene.camera = cam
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


def render_standalone_wireframe_and_hero():
    print("\n=== [STEP 1] Rendering Actual Wireframe & Full PBR Material Hero ===", flush=True)
    bpy.ops.wm.open_mainfile(filepath=HELMET_BLEND)
    scene = bpy.context.scene
    _setup_cycles_scene(scene, bg_strength=0.34)

    light_col = bpy.data.collections.new("HeroLights")
    scene.collection.children.link(light_col)
    _add_area_light(light_col, "HeroKey", (-0.82, -0.88, 0.72), (0.0, 0.0, 0.055), 68.0, (1.0, 0.94, 0.85), 0.65, 0.65)
    _add_area_light(light_col, "HeroFill", (0.90, -0.68, 0.30), (0.0, 0.0, 0.04), 28.0, (0.76, 0.86, 1.0), 0.90, 0.75)
    _add_area_light(light_col, "HeroRimL", (0.58, 0.98, 0.68), (0.0, 0.0, 0.08), 58.0, (0.95, 0.98, 1.0), 0.55, 0.85)
    _add_area_light(light_col, "HeroRimR", (-0.68, 0.82, 0.36), (0.0, 0.0, 0.05), 38.0, (1.0, 0.86, 0.68), 0.60, 0.60)
    _add_area_light(light_col, "HeroTop", (0.0, -0.20, 0.96), (0.0, 0.02, 0.14), 24.0, (0.98, 0.96, 0.94), 0.35, 0.85)

    cam = _add_camera(light_col, "HeroCam", lens=74.0)

    # 1) Full PBR Material Hero Render (actual C3.1B mesh & textures)
    hero_out = os.path.join(RENDER_DIR, "10_pbr_material_hero.png")
    _render_cam(
        scene, cam,
        loc=(-0.64, -0.72, 0.165),
        target=(0.0, 0.002, 0.068),
        out_path=hero_out,
        res=(960, 960),
        lens=72.0,
        samples=30,
    )

    # 2) Actual Optimized Topology Wireframe Render via Freestyle Edge Marks on every mesh edge
    clay_mat = bpy.data.materials.new("Mat_ClayTopology")
    clay_mat.use_nodes = True
    bsdf = clay_mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (0.24, 0.26, 0.29, 1.0)
    bsdf.inputs["Metallic"].default_value = 0.05
    bsdf.inputs["Roughness"].default_value = 0.62

    crest_clay_mat = bpy.data.materials.new("Mat_CrestClayWire")
    crest_clay_mat.use_nodes = True
    bsdf_c = crest_clay_mat.node_tree.nodes.get("Principled BSDF")
    bsdf_c.inputs["Base Color"].default_value = (0.34, 0.36, 0.40, 1.0)
    bsdf_c.inputs["Roughness"].default_value = 0.72

    for obj in bpy.data.objects:
        if obj.type != "MESH":
            continue
        me = obj.data
        for e in me.edges:
            e.use_freestyle_mark = True
        me.materials.clear()
        if obj.name == "Helmet_HorsehairCrest":
            me.materials.append(crest_clay_mat)
        else:
            me.materials.append(clay_mat)

    vl = scene.view_layers[0]
    scene.render.use_freestyle = True
    scene.render.line_thickness_mode = "ABSOLUTE"
    scene.render.line_thickness = 0.75
    vl.use_freestyle = True
    fs = vl.freestyle_settings
    fs.crease_angle = math.radians(179.0)
    ls = fs.linesets.new("ActualTopologyEdges") if not fs.linesets else fs.linesets[0]
    if ls.linestyle is None:
        ls.linestyle = bpy.data.linestyles.new("ActualTopologyStyle")
    ls.select_silhouette = False
    ls.select_border = True
    ls.select_contour = False
    ls.select_crease = False
    ls.select_edge_mark = True
    ls.select_external_contour = False
    ls.select_material_boundary = False
    ls.select_suggestive_contour = False
    ls.select_ridge_valley = False
    ls.edge_type_combination = "OR"
    ls.linestyle.color = (0.04, 0.08, 0.14)
    ls.linestyle.alpha = 0.85
    ls.linestyle.thickness = 0.75

    scene.view_settings.exposure = 0.45
    _render_cam(
        scene, cam,
        loc=(-0.62, -0.68, 0.155),
        target=(0.0, 0.002, 0.062),
        out_path=os.path.join(RENDER_DIR, "09_wireframe_actual.png"),
        res=(920, 920),
        lens=74.0,
        samples=16,
    )


def _measure_overlap_against_target(depsgraph, helmet_shell_obj, target_obj, check_inner_only=True):
    """
    Uses evaluated BVHTree on target_obj to check if any vertex of helmet_shell_obj
    lies inside target_obj or within tight proximity, and also measures closest
    surface clearance distance on forward eye/cheek/crown zones.
    """
    eval_target = target_obj.evaluated_get(depsgraph)
    bvh_target = BVHTree.FromObject(eval_target, depsgraph)

    eval_helmet = helmet_shell_obj.evaluated_get(depsgraph)
    mesh_h = eval_helmet.to_mesh()
    mat_h = eval_helmet.matrix_world

    # Check target vertices inside helmet interior OR helmet vertices inside target
    bvh_helmet = BVHTree.FromObject(eval_helmet, depsgraph)
    mesh_t = eval_target.to_mesh()
    mat_t = eval_target.matrix_world

    penetrations = 0
    min_clearance = 999.0
    max_penetration = 0.0

    # Sample target head vertices above z=1.54 (neck & head region)
    for v in mesh_t.vertices:
        w = mat_t @ v.co
        if w.z < 1.54:
            continue
        loc, norm, idx, dist = bvh_helmet.find_nearest(w)
        if loc is not None and norm is not None:
            # Determine if w is behind a solid shell face or outside
            # Check face normal of target vs helmet nearest point
            to_target = (w - loc)
            if dist < min_clearance:
                min_clearance = dist
            # Check ray cast from inside-out vs helmet closed shell?
            # Since helmet shell has Solidify (inner + outer surface), check if target vertex is inside shell wall:
            # ray along target vertex normal: if dot(w - loc, norm) < 0 on an outer-facing/inner-facing triangle:
            dot = to_target.dot(norm)
            if dot < -0.0005 and dist < 0.008:
                penetrations += 1
                max_penetration = max(max_penetration, dist)

    eval_helmet.to_mesh_clear()
    eval_target.to_mesh_clear()

    # Also compute helmet vertices intersecting target mesh (inside closed target body/eyes)
    helmet_inside_target = 0
    mesh_h2 = eval_helmet.to_mesh()
    for v in mesh_h2.vertices:
        w = mat_h @ v.co
        loc, norm, idx, dist = bvh_target.find_nearest(w)
        if loc is not None and norm is not None:
            if (w - loc).dot(norm) < -0.0008 and dist < 0.015:
                helmet_inside_target += 1
                max_penetration = max(max_penetration, dist)
    eval_helmet.to_mesh_clear()

    return {
        "target_object": target_obj.name,
        "target_verts_inside_helmet_wall": penetrations,
        "helmet_verts_inside_target": helmet_inside_target,
        "min_surface_distance_mm": round(min_clearance * 1000.0, 2),
        "max_penetration_mm": round(max_penetration * 1000.0, 2),
    }


def _set_head_world_pose(rig_obj, yaw_deg=0.0, pitch_deg=0.0):
    head_pb = rig_obj.pose.bones["head"]
    head_pb.rotation_mode = "QUATERNION"
    r_local = head_pb.bone.matrix_local.to_3x3()
    w_rot = (Matrix.Rotation(math.radians(yaw_deg), 3, "Z") @ Matrix.Rotation(math.radians(pitch_deg), 3, "X"))
    b_rot = r_local.inverted() @ w_rot @ r_local
    head_pb.location = Vector((0.0, 0.0, 0.0))
    head_pb.rotation_quaternion = b_rot.to_quaternion()
    bpy.context.view_layer.update()


def fit_and_verify_warrior_head():
    print("\n=== [STEP 2] Fitting C3.1B Helmet onto Actual Warrior Head & Verifying Poses ===", flush=True)
    bpy.ops.wm.open_mainfile(filepath=WARRIOR_SOURCE_BLEND)
    scene = bpy.context.scene
    _setup_cycles_scene(scene, bg_strength=0.32)

    # Clear active NLA / action animation so Rest / deterministic poses are clean
    rig = bpy.data.objects["WarriorRig"]
    if rig.animation_data:
        rig.animation_data.action = None
    for pb in rig.pose.bones:
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_quaternion = (1.0, 0.0, 0.0, 0.0)
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)
    bpy.context.view_layer.update()

    # Hide legacy Phase 7.1B bronze crown
    if "equip_crown" in bpy.data.objects:
        bpy.data.objects["equip_crown"].hide_viewport = True
        bpy.data.objects["equip_crown"].hide_render = True

    # Append C3.1B Helmet Collection
    with bpy.data.libraries.load(HELMET_BLEND, link=False) as (data_from, data_to):
        data_to.collections = ["WarriorRank3_Helmet_C3_1B"]

    helmet_col = bpy.data.collections["WarriorRank3_Helmet_C3_1B"]
    scene.collection.children.link(helmet_col)

    helmet_root = bpy.data.objects["WarriorRank3_Helmet_C3_1B_Root"]
    helmet_parts = [o for o in helmet_col.objects if o.type == "MESH"]
    helmet_shell = bpy.data.objects["Helmet_ObsidianShell"]

    # Place at canonical MakeHuman eye-center pivot in rest pose, then parent to 'head' bone keeping exact world transform
    helmet_root.matrix_world = Matrix.Translation(CANONICAL_HEAD_PIVOT)
    bpy.context.view_layer.update()

    head_bone = rig.pose.bones["head"]
    bone_world_tail = rig.matrix_world @ Matrix.Translation(head_bone.tail) @ head_bone.matrix.to_3x3().to_4x4()
    # Cleanest Blender native bone parenting with exact rest world transform preservation:
    bpy.ops.object.select_all(action="DESELECT")
    helmet_root.select_set(True)
    rig.select_set(True)
    bpy.context.view_layer.objects.active = rig
    rig.data.bones.active = rig.data.bones["head"]
    bpy.ops.object.parent_set(type="BONE", keep_transform=True)
    bpy.context.view_layer.update()

    # Verify parented world location matches CANONICAL_HEAD_PIVOT
    rest_err = (helmet_root.matrix_world.translation - CANONICAL_HEAD_PIVOT).length
    print(f"  [FIT] Parented to WarriorRig['head']. Rest pivot error: {rest_err*1000:.3f} mm", flush=True)

    # Light rig for portrait / bust inspection
    light_col = bpy.data.collections.new("PortraitLights")
    scene.collection.children.link(light_col)
    _add_area_light(light_col, "PortKey", (-0.90, -1.10, 2.25), (0.0, -0.05, 1.70), 95.0, (1.0, 0.94, 0.86), 0.75, 0.75)
    _add_area_light(light_col, "PortFill", (0.95, -0.80, 1.85), (0.0, -0.05, 1.68), 42.0, (0.78, 0.87, 1.0), 0.95, 0.80)
    _add_area_light(light_col, "PortRimL", (0.70, 1.05, 2.20), (0.0, 0.0, 1.72), 75.0, (0.95, 0.98, 1.0), 0.65, 0.90)
    _add_area_light(light_col, "PortRimR", (-0.75, 0.90, 1.95), (0.0, 0.0, 1.65), 48.0, (1.0, 0.86, 0.68), 0.70, 0.70)

    cam = _add_camera(light_col, "PortraitCam", lens=70.0)

    # Audit clearance across neutral & animated poses
    poses = [
        ("neutral", 0.0, 0.0),
        ("yaw_left_22", 22.0, 0.0),
        ("yaw_right_22", -22.0, 0.0),
        ("pitch_down_14", 0.0, -14.0),
        ("pitch_up_14", 0.0, 14.0),
    ]
    targets = [
        bpy.data.objects["warrior_body"],
        bpy.data.objects["warrior_eyes"],
        bpy.data.objects["warrior_hair_cap"],
    ]
    if "equip_chestplate" in bpy.data.objects:
        targets.append(bpy.data.objects["equip_chestplate"])
    if "equip_pauldron_l" in bpy.data.objects:
        targets.append(bpy.data.objects["equip_pauldron_l"])
    if "equip_pauldron_r" in bpy.data.objects:
        targets.append(bpy.data.objects["equip_pauldron_r"])

    audit_results = {}
    for pose_name, yaw, pitch in poses:
        _set_head_world_pose(rig, yaw_deg=yaw, pitch_deg=pitch)
        deps = bpy.context.evaluated_depsgraph_get()
        pose_report = {}
        for t in targets:
            pose_report[t.name] = _measure_overlap_against_target(deps, helmet_shell, t)
        # Check helmet world forward vector
        fwd_w = (helmet_root.matrix_world.to_3x3() @ Vector((0.0, -1.0, 0.0))).normalized()
        audit_results[pose_name] = {
            "yaw_deg": yaw,
            "pitch_deg": pitch,
            "helmet_world_forward": [round(x, 4) for x in fwd_w],
            "collisions": pose_report,
        }
        print(
            f"  [AUDIT {pose_name:14s}] body_inside={pose_report['warrior_body']['helmet_verts_inside_target']}, "
            f"hair_inside={pose_report['warrior_hair_cap']['helmet_verts_inside_target']}, "
            f"body_min_dist={pose_report['warrior_body']['min_surface_distance_mm']}mm, "
            f"hair_min_dist={pose_report['warrior_hair_cap']['min_surface_distance_mm']}mm",
            flush=True,
        )

    # Save fitted blend in Neutral Pose (Helmet ON default)
    _set_head_world_pose(rig, 0.0, 0.0)
    # Note: keep warrior_hair_cap visible if zero intersections, otherwise note it
    hair_overlap_neutral = audit_results["neutral"]["collisions"]["warrior_hair_cap"]["helmet_verts_inside_target"]
    if hair_overlap_neutral > 0 and "warrior_hair_cap" in bpy.data.objects:
        print(f"  [FIT] Hiding warrior_hair_cap when Helmet=ON due to {hair_overlap_neutral} overlap verts (toggles ON when Helmet=OFF).", flush=True)
        bpy.data.objects["warrior_hair_cap"].hide_render = True
        bpy.data.objects["warrior_hair_cap"].hide_viewport = True

    bpy.ops.wm.save_as_mainfile(filepath=FITTED_BLEND)
    print(f"  [SAVED] {os.path.relpath(FITTED_BLEND)}", flush=True)

    with open(FIT_AUDIT_JSON, "w", encoding="utf-8") as f:
        json.dump(audit_results, f, indent=2)

    # Render 1: Helmet ON - 3/4 Warrior Bust
    _render_cam(
        scene, cam,
        loc=(-0.84, -1.00, 1.85),
        target=(0.0, -0.02, 1.72),
        out_path=os.path.join(RENDER_DIR, "fit_01_helmet_on_3q.png"),
        res=(680, 680),
        lens=70.0,
        samples=20,
    )

    # Render 2: Helmet ON - Front Eye/Nasal Framing
    _render_cam(
        scene, cam,
        loc=(0.0, -1.16, 1.77),
        target=(0.0, -0.03, 1.72),
        out_path=os.path.join(RENDER_DIR, "fit_02_helmet_on_front.png"),
        res=(680, 680),
        lens=72.0,
        samples=20,
    )

    # Render 3: Helmet OFF - Exposed Warrior Face Toggle Check
    for p in helmet_parts:
        p.hide_render = True
        p.hide_viewport = True
    if "warrior_hair_cap" in bpy.data.objects:
        bpy.data.objects["warrior_hair_cap"].hide_render = False
        bpy.data.objects["warrior_hair_cap"].hide_viewport = False
    _render_cam(
        scene, cam,
        loc=(-0.74, -0.90, 1.83),
        target=(0.0, -0.03, 1.70),
        out_path=os.path.join(RENDER_DIR, "fit_03_helmet_off_face.png"),
        res=(680, 680),
        lens=70.0,
        samples=20,
    )

    # Render 4: Helmet ON - Animated Pose (Yaw +22 deg, Pitch -12 deg)
    for p in helmet_parts:
        p.hide_render = False
        p.hide_viewport = False
    if hair_overlap_neutral > 0 and "warrior_hair_cap" in bpy.data.objects:
        bpy.data.objects["warrior_hair_cap"].hide_render = True
        bpy.data.objects["warrior_hair_cap"].hide_viewport = True
    _set_head_world_pose(rig, yaw_deg=22.0, pitch_deg=-12.0)
    _render_cam(
        scene, cam,
        loc=(-0.84, -1.00, 1.85),
        target=(0.0, -0.02, 1.72),
        out_path=os.path.join(RENDER_DIR, "fit_04_helmet_on_animated.png"),
        res=(680, 680),
        lens=70.0,
        samples=20,
    )

    print("[DONE] Wireframe, PBR Hero, and Warrior Head Fit & Pose Verification complete!", flush=True)


def main():
    os.makedirs(RENDER_DIR, exist_ok=True)
    render_standalone_wireframe_and_hero()
    fit_and_verify_warrior_head()


if __name__ == "__main__":
    main()
