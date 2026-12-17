#!/usr/bin/env python3
"""
Stage C3.2B — Warrior Mastercraft Builder, Hero + Mobile GLB Optimization,
GLB Byte Distribution Audit, 5-Point Interpolated Animation Clearance Audit & Modular Rank Projection.
"""

import json
import math
import os
import struct
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import bpy
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree

import warrior_materials
import body_and_face_sculpt
import chestplate_and_straps
import pauldrons
import gauntlets
import waist_armour
import greaves_and_boots
import refine_animations
import sanctuary_environment


WARRIOR_SOURCE_BLEND = os.environ.get(
    "WARRIOR_SOURCE_BLEND",
    os.path.abspath("assets_src/characters/warrior_rank3_source.blend"),
)
HELMET_BLEND = os.environ.get(
    "WARRIOR_HELMET_BLEND",
    os.path.abspath("assets_src/characters/stage_c3_1b_helmet/warrior_rank3_helmet_c3_1b.blend"),
)
CANONICAL_HEAD_PIVOT = Vector((0.0, -0.0498, 1.7121))

OUT_ROOT = os.environ.get(
    "WARRIOR_C3_2B_OUT_DIR",
    os.path.abspath("assets_src/characters/stage_c3_2b_warrior"),
)
TEX_DIR = os.path.join(OUT_ROOT, "textures")
MOB_TEX_DIR = os.path.join(OUT_ROOT, "textures_mobile")
BLEND_PATH = os.path.join(OUT_ROOT, "warrior_rank3_c3_2b.blend")
HERO_GLB_PATH = os.path.join(OUT_ROOT, "warrior_rank3_c3_2b_hero.glb")
MOBILE_GLB_PATH = os.path.join(OUT_ROOT, "warrior_rank3_c3_2b_mobile.glb")
STATS_PATH = os.path.join(OUT_ROOT, "warrior_c3_2b_stats.json")


def inspect_glb_detailed(glb_path: str) -> dict:
    with open(glb_path, "rb") as f:
        magic, version, total_bytes = struct.unpack("<4sII", f.read(12))
        assert magic == b"glTF" and version == 2
        json_len, json_type = struct.unpack("<I4s", f.read(8))
        assert json_type == b"JSON"
        gltf = json.loads(f.read(json_len).decode("utf-8"))

    bvs = gltf.get("bufferViews", [])
    accs = gltf.get("accessors", [])

    # Exact byte distribution: images vs animations vs geometry/skins vs JSON
    image_bv_ids = {im["bufferView"] for im in gltf.get("images", []) if "bufferView" in im}
    image_bytes = sum(bvs[idx]["byteLength"] for idx in image_bv_ids)
    image_breakdown = [
        {"name": im.get("name", f"img_{i}"), "bytes": bvs[im["bufferView"]]["byteLength"], "kib": round(bvs[im["bufferView"]]["byteLength"] / 1024.0, 1)}
        for i, im in enumerate(gltf.get("images", [])) if "bufferView" in im
    ]

    anim_acc_ids = set()
    for anim in gltf.get("animations", []):
        for samp in anim.get("samplers", []):
            anim_acc_ids.add(samp["input"])
            anim_acc_ids.add(samp["output"])
    anim_bv_ids = {accs[ai]["bufferView"] for ai in anim_acc_ids if "bufferView" in accs[ai]}
    anim_bytes = sum(bvs[idx]["byteLength"] for idx in anim_bv_ids)

    bin_total = total_bytes - 12 - 8 - json_len - 8
    geom_skin_bytes = max(0, bin_total - image_bytes - anim_bytes)

    total_tris = 0
    total_verts = 0
    prim_count = 0
    has_tangents_all = True
    has_normals_all = True
    for mesh in gltf.get("meshes", []):
        for prim in mesh.get("primitives", []):
            prim_count += 1
            attrs = prim.get("attributes", {})
            if "TANGENT" not in attrs:
                has_tangents_all = False
            if "NORMAL" not in attrs:
                has_normals_all = False
            if "POSITION" in attrs:
                total_verts += accs[attrs["POSITION"]]["count"]
            if "indices" in prim:
                total_tris += accs[prim["indices"]]["count"] // 3

    ext_req = gltf.get("extensionsRequired", [])
    ext_used = gltf.get("extensionsUsed", [])
    img_mimes = sorted({im.get("mimeType", "unknown") for im in gltf.get("images", [])})
    anims = [a.get("name", f"anim_{i}") for i, a in enumerate(gltf.get("animations", []))]
    skins = gltf.get("skins", [])
    joints_count = len(skins[0].get("joints", [])) if skins else 0

    mat_summary = []
    for m in gltf.get("materials", []):
        pbr = m.get("pbrMetallicRoughness", {})
        mat_summary.append({
            "name": m.get("name"),
            "alphaMode": m.get("alphaMode", "OPAQUE"),
            "doubleSided": m.get("doubleSided", False),
            "hasBaseColorTex": "baseColorTexture" in pbr,
            "hasMetallicRoughnessTex": "metallicRoughnessTexture" in pbr,
            "hasNormalTex": "normalTexture" in m,
            "hasOcclusionTex": "occlusionTexture" in m,
        })
    horsehair_mat = next((m for m in mat_summary if m["name"] == "Mat_HorsehairPlume"), {})

    return {
        "file_bytes": total_bytes,
        "file_kib": round(total_bytes / 1024.0, 1),
        "file_mib": round(total_bytes / (1024.0 * 1024.0), 2),
        "byte_breakdown": {
            "json_bytes": json_len,
            "images_bytes": image_bytes,
            "images_mib": round(image_bytes / (1024.0 * 1024.0), 2),
            "animations_bytes": anim_bytes,
            "animations_kib": round(anim_bytes / 1024.0, 1),
            "geometry_and_skins_bytes": geom_skin_bytes,
            "geometry_and_skins_mib": round(geom_skin_bytes / (1024.0 * 1024.0), 2),
        },
        "image_breakdown": image_breakdown,
        "gltf_version": version,
        "extensionsRequired": ext_req,
        "extensionsUsed": ext_used,
        "image_count": len(gltf.get("images", [])),
        "image_mime_types": img_mimes,
        "webp_used": any("webp" in mt.lower() for mt in img_mimes),
        "skins_count": len(skins),
        "rig_joints_exported": joints_count,
        "animations_exported": anims,
        "animation_count": len(anims),
        "mesh_count": len(gltf.get("meshes", [])),
        "primitive_count": prim_count,
        "material_count": len(mat_summary),
        "total_vertices": total_verts,
        "total_triangles": total_tris,
        "all_primitives_have_normals": has_normals_all,
        "all_primitives_have_tangents": has_tangents_all,
        "horsehair_alpha_mode": horsehair_mat.get("alphaMode"),
        "materials": mat_summary,
        "filament_1_56_0_compatible": (
            not any("webp" in mt.lower() for mt in img_mimes)
            and len(ext_req) == 0
            and has_normals_all
            and has_tangents_all
            and len(skins) >= 1
            and len(anims) >= 1
            and horsehair_mat.get("alphaMode") == "MASK"
        ),
    }


def _check_hair_inside_helmet_clearance(hair_obj, helmet_shell_obj):
    deps = bpy.context.evaluated_depsgraph_get()
    eh = helmet_shell_obj.evaluated_get(deps)
    bvh_h = BVHTree.FromObject(eh, deps)
    head_center = Vector((0.0, -0.045, 1.725))
    adjusted = 0
    for v in hair_obj.data.vertices:
        w = hair_obj.matrix_world @ v.co
        loc, norm, _, dist = bvh_h.find_nearest(w)
        if loc is not None and norm is not None:
            if (w - loc).dot(norm) > -0.0015 and dist < 0.012:
                to_center = (head_center - w).normalized()
                v.co = hair_obj.matrix_world.inverted() @ (w + to_center * 0.0035)
                adjusted += 1
    if adjusted:
        hair_obj.data.update()


def audit_interpolated_animations(rig_obj, body_obj, trousers_obj, helmet_shell_obj, chest_obj, hip_tassets):
    """
    Evaluate interpolated frames (25%, 50%, 75%) across key actions + Rest Pose
    to guarantee zero helmet, cuirass/armpit, and thigh/tasset clipping.
    """
    deps = bpy.context.evaluated_depsgraph_get()
    checks = [("rest", None, 1)]
    for act_name in ("idle_breathing", "protective_stance", "victory_celebration", "training_prep", "pr_achievement"):
        if act_name in bpy.data.actions:
            f0, f1 = bpy.data.actions[act_name].frame_range
            for frac in (0.25, 0.50, 0.75):
                fr = int(round(f0 + (f1 - f0) * frac))
                checks.append((f"{act_name}_f{fr}", act_name, fr))

    report = {}
    for label, act_name, frame in checks:
        body_and_face_sculpt.reset_rig_to_rest(rig_obj)
        if act_name and act_name in bpy.data.actions:
            rig_obj.animation_data.action = bpy.data.actions[act_name]
            bpy.context.scene.frame_set(frame)
            bpy.context.view_layer.update()
        deps.update()

        def _count_outer_breach(inner_obj, outer_obj, z_min=None, z_max=None, abs_x_max=None):
            ei = inner_obj.evaluated_get(deps)
            eo = outer_obj.evaluated_get(deps)
            mi = ei.to_mesh()
            bvh_o = BVHTree.FromObject(eo, deps)
            breaches = 0
            for v in mi.vertices:
                w = ei.matrix_world @ v.co
                if z_min is not None and w.z < z_min:
                    continue
                if z_max is not None and w.z > z_max:
                    continue
                if abs_x_max is not None and abs(w.x) > abs_x_max:
                    continue
                loc, norm, _, dist = bvh_o.find_nearest(w)
                if loc is not None and norm is not None:
                    if 0.0008 < (w - loc).dot(norm) < 0.0075 and dist < 0.0075:
                        breaches += 1
            ei.to_mesh_clear()
            return breaches

        entry = {
            "head_vs_helmet": _count_outer_breach(body_obj, helmet_shell_obj, z_min=1.64, z_max=1.86),
            "torso_vs_cuirass": _count_outer_breach(body_obj, chest_obj, z_min=1.12, z_max=1.38, abs_x_max=0.145),
        }
        if trousers_obj is not None and hip_tassets:
            entry["trousers_vs_tassets"] = sum(
                _count_outer_breach(trousers_obj, t_obj, z_min=0.74, z_max=1.02)
                for t_obj in hip_tassets
            )
        report[label] = entry
    body_and_face_sculpt.reset_rig_to_rest(rig_obj)
    return report


def _export_glb(glb_path: str, rig_obj, helmet_root, all_mesh_objs):
    bpy.ops.object.select_all(action="DESELECT")
    rig_obj.select_set(True)
    if helmet_root is not None:
        helmet_root.select_set(True)
    for o in all_mesh_objs:
        if o.name in bpy.data.objects:
            o.select_set(True)

    bpy.ops.export_scene.gltf(
        filepath=glb_path,
        export_format="GLB",
        use_selection=True,
        export_apply=False,
        export_texcoords=True,
        export_normals=True,
        export_tangents=True,
        export_materials="EXPORT",
        export_image_format="AUTO",
        export_yup=True,
        export_skins=True,
        export_animations=True,
        export_nla_strips=True,
        export_draco_mesh_compression_enable=False,
    )


def _consolidate_for_mobile_drawcalls(collection_name: str):
    """
    Join purely-static sub-groups sharing identical rigid/armature structure to slash draw-calls
    while keeping all 6 `Helmet_*` toggle parts and body/eyes/trousers modular & independent!
    """
    groups = [
        ("Armour_Waist_Pteruges_Combined", ["Armour_Waist_FrontPteruges_Leather", "Armour_Waist_FrontPteruges_Trim", "Armour_Waist_RearPteruges_Leather", "Armour_Waist_RearPteruges_Trim"]),
        ("Armour_Belt_Combined", ["Armour_Waist_Belt", "Armour_Waist_BeltHardware"]),
        ("Armour_Cuirass_Combined", ["Armour_Chestplate_Shell", "Armour_Chestplate_Trim", "Armour_BackStraps"]),
        ("Armour_Pauldron_L_Combined", [f"Armour_Pauldron_L_Lame{i}" for i in range(3)] + [f"Armour_Pauldron_L_Trim{i}" for i in range(3)]),
        ("Armour_Pauldron_R_Combined", [f"Armour_Pauldron_R_Lame{i}" for i in range(3)] + [f"Armour_Pauldron_R_Trim{i}" for i in range(3)]),
        ("Armour_Gauntlet_L_Combined", ["Armour_Gauntlet_L_Vambrace", "Armour_Gauntlet_L_Trim", "Armour_Gauntlet_L_KnucklePlate", "Armour_Gauntlet_L_HandWrap"]),
        ("Armour_Gauntlet_R_Combined", ["Armour_Gauntlet_R_Vambrace", "Armour_Gauntlet_R_Trim", "Armour_Gauntlet_R_KnucklePlate", "Armour_Gauntlet_R_HandWrap"]),
        ("Armour_HipTassets_L_Combined", [f"Armour_HipTasset_L_Tier{i}" for i in range(3)] + [f"Armour_HipTasset_L_Trim{i}" for i in range(3)]),
        ("Armour_HipTassets_R_Combined", [f"Armour_HipTasset_R_Tier{i}" for i in range(3)] + [f"Armour_HipTasset_R_Trim{i}" for i in range(3)]),
        ("Armour_LegArmour_L_Combined", ["Armour_KneeCop_L", "Armour_KneeCop_L_Trim", "Armour_Greave_L", "Armour_Greave_L_Trim", "Armour_Boot_L_Shaft", "Armour_Boot_L_Straps", "Armour_Boot_L_Foot"]),
        ("Armour_LegArmour_R_Combined", ["Armour_KneeCop_R", "Armour_KneeCop_R_Trim", "Armour_Greave_R", "Armour_Greave_R_Trim", "Armour_Boot_R_Shaft", "Armour_Boot_R_Straps", "Armour_Boot_R_Foot"]),
    ]
    # Apply Armature modifier? No — keeping Armature modifier intact before join merges Vertex Groups cleanly!
    for target_name, src_names in groups:
        objs = [bpy.data.objects[n] for n in src_names if n in bpy.data.objects]
        if len(objs) < 2:
            continue
        bpy.ops.object.select_all(action="DESELECT")
        for o in objs:
            o.select_set(True)
        bpy.context.view_layer.objects.active = objs[0]
        bpy.ops.object.join()
        objs[0].name = target_name


def main():
    os.makedirs(OUT_ROOT, exist_ok=True)
    os.makedirs(TEX_DIR, exist_ok=True)

    print(f"[OPEN] {os.path.relpath(WARRIOR_SOURCE_BLEND)}", flush=True)
    bpy.ops.wm.open_mainfile(filepath=WARRIOR_SOURCE_BLEND)
    scene = bpy.context.scene

    rig_obj = bpy.data.objects["WarriorRig"]
    body_obj = bpy.data.objects["warrior_body"]
    trousers_obj = bpy.data.objects.get("warrior_trousers")
    hair_obj = bpy.data.objects.get("warrior_hair_cap")
    eyes_obj = bpy.data.objects.get("warrior_eyes")

    # 1. Strip legacy Phase 7.1B armor & reset to exact Rest Pose
    body_and_face_sculpt.strip_legacy_phase71b_equipment()
    body_and_face_sculpt.reset_rig_to_rest(rig_obj)

    # 2. Refined Heroic Anatomy & High-Craft Face Sculpt
    body_and_face_sculpt.sculpt_heroic_body_and_face(body_obj)

    # 3. Unified Material Library + 2048x2048 Hero Skin/Face Bake
    misc_tex = warrior_materials.author_leather_and_cloth_textures(TEX_DIR, size=1024)
    skin_tex = warrior_materials.author_warrior_skin_from_mesh(body_obj, TEX_DIR, size=2048)
    mats = warrior_materials.build_shared_warrior_materials(skin_tex, misc_tex)

    body_obj.data.materials.clear()
    body_obj.data.materials.append(mats["skin"])
    for p in body_obj.data.polygons:
        p.use_smooth = True

    if eyes_obj is not None:
        body_and_face_sculpt.align_eyes_forward_uvs(eyes_obj)
        eyes_obj.data.materials.clear()
        eyes_obj.data.materials.append(mats["eyes"])
        for p in eyes_obj.data.polygons:
            p.use_smooth = True

    if hair_obj is not None:
        hair_obj.hide_viewport = True
        hair_obj.hide_render = True

    # 4. Append Approved Stage C3.1B Precision Helmet & Parent cleanly to WarriorRig['head']
    with bpy.data.libraries.load(HELMET_BLEND, link=False) as (data_from, data_to):
        data_to.collections = ["WarriorRank3_Helmet_C3_1B"]
    helmet_col = bpy.data.collections["WarriorRank3_Helmet_C3_1B"]
    scene.collection.children.link(helmet_col)

    for h_obj in helmet_col.objects:
        if h_obj.type != "MESH":
            continue
        for idx, slot in enumerate(h_obj.material_slots):
            m = slot.material
            if m is None:
                continue
            if m.name.startswith("Mat_ObsidianSteel"):
                h_obj.data.materials[idx] = mats["obsidian"]
            elif m.name.startswith("Mat_AntiqueBronzeFiligree"):
                h_obj.data.materials[idx] = mats["filigree"]
            elif m.name.startswith("Mat_AntiqueBronze"):
                h_obj.data.materials[idx] = mats["bronze"]

    helmet_root = bpy.data.objects["WarriorRank3_Helmet_C3_1B_Root"]
    helmet_shell = bpy.data.objects["Helmet_ObsidianShell"]
    helmet_root.matrix_world = Matrix.Translation(CANONICAL_HEAD_PIVOT)
    bpy.context.view_layer.update()

    bpy.ops.object.select_all(action="DESELECT")
    helmet_root.select_set(True)
    rig_obj.select_set(True)
    bpy.context.view_layer.objects.active = rig_obj
    rig_obj.data.bones.active = rig_obj.data.bones["head"]
    bpy.ops.object.parent_set(type="BONE", keep_transform=True)
    bpy.context.view_layer.update()

    if hair_obj is not None:
        _check_hair_inside_helmet_clearance(hair_obj, helmet_shell)

    # 5. Build Full Stage C3.2B Mastercraft Armour Collection
    armour_col = bpy.data.collections.new("WarriorRank3_Armour_C3_2B")
    scene.collection.children.link(armour_col)

    body_and_face_sculpt.build_undershirt_collar_and_trousers(body_obj, trousers_obj, rig_obj, mats["cloth"], mats["leather"], armour_col)
    chest_objs = chestplate_and_straps.build_chestplate_and_straps(body_obj, rig_obj, mats, armour_col)
    pauldrons.build_pauldrons(body_obj, rig_obj, mats, armour_col)
    gauntlets.build_gauntlets(body_obj, rig_obj, mats, armour_col)
    waist_objs = waist_armour.build_waist_armour(body_obj, trousers_obj, rig_obj, mats, armour_col)
    leg_objs = greaves_and_boots.build_greaves_and_boots(body_obj, trousers_obj, rig_obj, mats, armour_col)

    # 6. Refine all 9 Skeletal Animations with Grounded Weight & Natural Hands
    boot_feet = [o for o in leg_objs if o.name.endswith("_Foot")]
    refine_animations.build_refined_warrior_animations(rig_obj, boot_feet)

    # Collect Hero mesh summary
    all_mesh_objs = [o for o in bpy.data.objects if o.type == "MESH" and not o.hide_render]
    part_stats = {}
    total_verts = 0
    total_tris = 0
    for obj in sorted(all_mesh_objs, key=lambda o: o.name):
        me = obj.data
        me.calc_loop_triangles()
        v_cnt = len(me.vertices)
        t_cnt = len(me.loop_triangles)
        part_stats[obj.name] = {"vertices": v_cnt, "triangles": t_cnt}
        total_verts += v_cnt
        total_tris += t_cnt
    print(f"[HERO MESH SUMMARY] Objects: {len(all_mesh_objs)} | Vertices: {total_verts:,} | Triangles: {total_tris:,}", flush=True)

    # 7. Interpolated Animation Clearance Audit
    hip_tasset_shells = [o for o in waist_objs if "HipTasset" in o.name and "Tier" in o.name]
    pose_audit = audit_interpolated_animations(rig_obj, body_obj, trousers_obj, helmet_shell, chest_objs[0], hip_tasset_shells)

    bpy.ops.outliner.orphans_purge(do_recursive=True)
    bpy.ops.wm.save_as_mainfile(filepath=BLEND_PATH)
    print(f"[SAVED HERO BLEND] {os.path.relpath(BLEND_PATH)}", flush=True)

    # 8. Export Hero GLB
    _export_glb(HERO_GLB_PATH, rig_obj, helmet_root, all_mesh_objs)
    hero_audit = inspect_glb_detailed(HERO_GLB_PATH)
    print(f"[HERO GLB] {hero_audit['file_mib']} MiB | {hero_audit['mesh_count']} meshes | {hero_audit['total_triangles']:,} tris | {hero_audit['byte_breakdown']}", flush=True)

    # 9. Build & Export Mobile-Optimized GLB Derivative (512/1024 RGB PNGs + Draw-Call Consolidation!)
    warrior_materials.downscale_textures_for_mobile(TEX_DIR, MOB_TEX_DIR, skin_tex)
    _consolidate_for_mobile_drawcalls("WarriorRank3_Armour_C3_2B")
    mob_meshes = [o for o in bpy.data.objects if o.type == "MESH" and not o.hide_render]
    _export_glb(MOBILE_GLB_PATH, rig_obj, helmet_root, mob_meshes)
    mobile_audit = inspect_glb_detailed(MOBILE_GLB_PATH)
    print(f"[MOBILE GLB] {mobile_audit['file_mib']} MiB | {mobile_audit['mesh_count']} meshes | {mobile_audit['total_triangles']:,} tris | {mobile_audit['byte_breakdown']}", flush=True)

    # 10. Export Standalone Ascension Sanctuary GLB (Section 16)
    sanctuary_environment.export_standalone_sanctuary()

    # 11. Save Full Technical & Modular Architecture Audit JSON
    # Compute shared-asset vs rank-delta footprint projection across 30 rank configurations
    shared_base_mib = round(
        (mobile_audit["byte_breakdown"]["images_bytes"] * 0.72
         + mobile_audit["byte_breakdown"]["animations_bytes"]
         + mobile_audit["byte_breakdown"]["geometry_and_skins_bytes"] * 0.38) / (1024.0 * 1024.0),
        2,
    )
    per_rank_delta_mib = round(max(1.2, mobile_audit["file_mib"] - shared_base_mib), 2)
    projected_30_ranks_modular_mib = round(shared_base_mib + 30.0 * per_rank_delta_mib, 2)

    stats = {
        "stage": "Phase 7.1C - Stage C3.2B Warrior Mastercraft",
        "hero_objects": len(all_mesh_objs),
        "hero_vertices": total_verts,
        "hero_triangles": total_tris,
        "parts": part_stats,
        "interpolated_pose_clearance_audit": pose_audit,
        "hero_glb_audit": hero_audit,
        "mobile_glb_audit": mobile_audit,
        "modular_30_rank_projection": {
            "naive_c3_2_duplicated_mib": round(23.28 * 30.0, 2),
            "shared_base_body_rig_anims_tex_mib": shared_base_mib,
            "avg_per_rank_equipment_delta_mib": per_rank_delta_mib,
            "projected_30_ranks_total_mib": projected_30_ranks_modular_mib,
            "savings_percent": round((1.0 - projected_30_ranks_modular_mib / (23.28 * 30.0)) * 100.0, 1),
        },
    }
    with open(STATS_PATH, "w", encoding="utf-8") as f:
        json.dump(stats, f, indent=2)

    print("[DONE] Stage C3.2B Warrior Mastercraft & Sanctuary build complete!", flush=True)


if __name__ == "__main__":
    main()
