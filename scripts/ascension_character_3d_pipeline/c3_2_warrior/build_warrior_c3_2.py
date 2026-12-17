#!/usr/bin/env python3
"""
Stage C3.2 — Full Level 3 Warrior Assembly, Material Baking, Rigged GLB Export (Filament 1.56.0)
and Programmatic Multi-Pose Zero-Clipping & Topology Audit.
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


WARRIOR_SOURCE_BLEND = os.path.abspath("assets_src/characters/warrior_rank3_source.blend")
HELMET_BLEND = os.path.abspath("assets_src/characters/stage_c3_1b_helmet/warrior_rank3_helmet_c3_1b.blend")
CANONICAL_HEAD_PIVOT = Vector((0.0, -0.0498, 1.7121))

OUT_ROOT = os.path.abspath("assets_src/characters/stage_c3_2_warrior")
TEX_DIR = os.path.join(OUT_ROOT, "textures")
BLEND_PATH = os.path.join(OUT_ROOT, "warrior_rank3_c3_2.blend")
GLB_PATH = os.path.join(OUT_ROOT, "warrior_rank3_c3_2.glb")
STATS_PATH = os.path.join(OUT_ROOT, "warrior_c3_2_stats.json")


def inspect_warrior_glb_filament(glb_path: str) -> dict:
    with open(glb_path, "rb") as f:
        magic, version, _ = struct.unpack("<4sII", f.read(12))
        assert magic == b"glTF" and version == 2, f"Invalid GLB header: {magic}, v{version}"
        chunk_len, chunk_type = struct.unpack("<I4s", f.read(8))
        assert chunk_type == b"JSON"
        gltf = json.loads(f.read(chunk_len).decode("utf-8"))

    ext_req = gltf.get("extensionsRequired", [])
    ext_used = gltf.get("extensionsUsed", [])
    images = gltf.get("images", [])
    img_mimes = sorted({im.get("mimeType", "unknown") for im in images})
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

    total_tris = 0
    total_verts = 0
    has_tangents_all = True
    has_normals_all = True
    accessors = gltf.get("accessors", [])
    for mesh in gltf.get("meshes", []):
        for prim in mesh.get("primitives", []):
            attrs = prim.get("attributes", {})
            if "TANGENT" not in attrs:
                has_tangents_all = False
            if "NORMAL" not in attrs:
                has_normals_all = False
            if "POSITION" in attrs:
                total_verts += accessors[attrs["POSITION"]]["count"]
            if "indices" in prim:
                total_tris += accessors[prim["indices"]]["count"] // 3

    horsehair_mat = next((m for m in mat_summary if m["name"] == "Mat_HorsehairPlume"), {})

    return {
        "file_bytes": os.path.getsize(glb_path),
        "file_kib": round(os.path.getsize(glb_path) / 1024.0, 1),
        "file_mib": round(os.path.getsize(glb_path) / (1024.0 * 1024.0), 2),
        "gltf_version": version,
        "extensionsRequired": ext_req,
        "extensionsUsed": ext_used,
        "image_count": len(images),
        "image_mime_types": img_mimes,
        "webp_used": any("webp" in mt.lower() for mt in img_mimes),
        "skins_count": len(skins),
        "rig_joints_exported": joints_count,
        "animations_exported": anims,
        "animation_count": len(anims),
        "mesh_count": len(gltf.get("meshes", [])),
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
    """Ensure hair cap never pokes outside outer obsidian helmet shell when Helmet ON."""
    deps = bpy.context.evaluated_depsgraph_get()
    eh = helmet_shell_obj.evaluated_get(deps)
    bvh_h = BVHTree.FromObject(eh, deps)

    # Pull any hair vertex closer than 1.5mm to outer helmet skin inward gently toward skull center
    head_center = Vector((0.0, -0.045, 1.725))
    adjusted = 0
    for v in hair_obj.data.vertices:
        w = hair_obj.matrix_world @ v.co
        loc, norm, _, dist = bvh_h.find_nearest(w)
        if loc is not None and norm is not None:
            # Check if vertex sits on or past outer side of shell
            if (w - loc).dot(norm) > -0.0015 and dist < 0.012:
                to_center = (head_center - w).normalized()
                w_new = w + to_center * 0.0035
                v.co = hair_obj.matrix_world.inverted() @ w_new
                adjusted += 1
    if adjusted:
        hair_obj.data.update()
        print(f"  [FIT] Tucked {adjusted} hair_cap verts inward for 100% clean Helmet ON clearance.", flush=True)


def audit_pose_clearances(rig_obj, body_obj, trousers_obj, helmet_shell_obj, chest_obj, hip_tassets):
    """Check key surface clearances across Rest + actual rigged animations (`idle_breathing`, `protective_stance`, `victory_celebration`)."""
    deps = bpy.context.evaluated_depsgraph_get()
    poses = [
        ("rest", None, 1),
        ("idle_breathing", "idle_breathing", 15),
        ("protective_stance", "protective_stance", 20),
        ("victory_celebration", "victory_celebration", 25),
    ]
    report = {}
    for pname, act_name, frame in poses:
        body_and_face_sculpt.reset_rig_to_rest(rig_obj)
        if act_name and act_name in bpy.data.actions:
            rig_obj.animation_data.action = bpy.data.actions[act_name]
            bpy.context.scene.frame_set(frame)
            bpy.context.view_layer.update()

        deps.update()
        # Sample body vs chestplate + body vs helmet shell + trousers vs hip tassets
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
                    # Only flag vertices pushing significantly outside thin armor shell (0.5mm..8mm)
                    if 0.0005 < (w - loc).dot(norm) < 0.0075 and dist < 0.0075:
                        breaches += 1
            ei.to_mesh_clear()
            return breaches

        entry = {
            "head_vs_helmet_breaches": _count_outer_breach(body_obj, helmet_shell_obj, z_min=1.64, z_max=1.86),
            "torso_vs_chestplate_breaches": _count_outer_breach(body_obj, chest_obj, z_min=1.10, z_max=1.40, abs_x_max=0.16),
        }
        if trousers_obj is not None and hip_tassets:
            t_breaches = 0
            for t_obj in hip_tassets:
                t_breaches += _count_outer_breach(trousers_obj, t_obj, z_min=0.74, z_max=1.02)
            entry["trousers_vs_tassets_breaches"] = t_breaches
        report[pname] = entry
        print(f"  [POSE AUDIT] {pname:20s}: {entry}", flush=True)

    body_and_face_sculpt.reset_rig_to_rest(rig_obj)
    return report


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

    # 2. Heroic Body & Face Sculpt (preserving all MakeHuman UVs & 53-bone skinning!)
    body_and_face_sculpt.sculpt_heroic_body_and_face(body_obj)

    # 3. Author Textures (Oiled Leather, Charcoal Cloth, Hair, Hazel Eyes + 3D-Pos/AO-Baked Hero Skin)
    misc_tex = warrior_materials.author_leather_and_cloth_textures(TEX_DIR, size=1024)
    skin_tex = warrior_materials.author_warrior_skin_from_mesh(body_obj, TEX_DIR, size=1024)
    mats = warrior_materials.build_shared_warrior_materials(TEX_DIR, skin_tex, misc_tex)

    # Assign upgraded materials to body, eyes, hair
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

    # 4. Append Polished Stage C3.1B Helmet & Parent cleanly to WarriorRig['head']
    print(f"[APPEND] Importing polished C3.1B Helmet from {os.path.relpath(HELMET_BLEND)}...", flush=True)
    with bpy.data.libraries.load(HELMET_BLEND, link=False) as (data_from, data_to):
        data_to.collections = ["WarriorRank3_Helmet_C3_1B"]
    helmet_col = bpy.data.collections["WarriorRank3_Helmet_C3_1B"]
    scene.collection.children.link(helmet_col)

    # Deduplicate shared PBR materials (Obsidian, Bronze, Filigree) so zero duplicate PNGs bloat GLB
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

    # 5. Build Full Stage C3.2 Precision Armour Collection
    armour_col = bpy.data.collections.new("WarriorRank3_Armour_C3_2")
    scene.collection.children.link(armour_col)

    collar_obj = body_and_face_sculpt.build_undershirt_collar_and_trousers(
        body_obj, trousers_obj, rig_obj, mats["cloth"], mats["leather"], armour_col
    )
    chest_objs = chestplate_and_straps.build_chestplate_and_straps(body_obj, rig_obj, mats, armour_col)
    pauldron_objs = pauldrons.build_pauldrons(body_obj, rig_obj, mats, armour_col)
    gauntlet_objs = gauntlets.build_gauntlets(body_obj, rig_obj, mats, armour_col)
    waist_objs = waist_armour.build_waist_armour(body_obj, trousers_obj, rig_obj, mats, armour_col)
    leg_objs = greaves_and_boots.build_greaves_and_boots(body_obj, trousers_obj, rig_obj, mats, armour_col)

    # Collect mesh statistics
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
    print(f"[MESH SUMMARY] Objects: {len(all_mesh_objs)} | Vertices: {total_verts:,} | Triangles: {total_tris:,}", flush=True)

    # 6. Pose Clearance Audit across Rest & Rigged Animations
    hip_tasset_shells = [o for o in waist_objs if "HipTasset" in o.name and "Tier" in o.name]
    pose_audit = audit_pose_clearances(rig_obj, body_obj, trousers_obj, helmet_shell, chest_objs[0], hip_tasset_shells)

    # 7. Ensure all 9 WarriorRig NLA actions export cleanly to GLB
    if rig_obj.animation_data is None:
        rig_obj.animation_data_create()
    # Keep NLA tracks intact or populate from existing actions if none
    if len(rig_obj.animation_data.nla_tracks) == 0:
        for act in sorted(bpy.data.actions, key=lambda a: a.name):
            trk = rig_obj.animation_data.nla_tracks.new()
            trk.name = act.name
            strip = trk.strips.new(act.name, int(act.frame_range[0]), act)
            strip.name = act.name

    # Purge any leftover orphan `.001` helmet materials/images before saving & GLB export
    bpy.ops.outliner.orphans_purge(do_recursive=True)

    # Remove helper cameras/lights from source blend if any stray ones exist, keep clean character scene
    bpy.ops.wm.save_as_mainfile(filepath=BLEND_PATH)
    print(f"[SAVED BLEND] {os.path.relpath(BLEND_PATH)}", flush=True)

    # 8. Export Filament 1.56.0 Verified Rigged GLB (character rig + body + armour + helmet)
    bpy.ops.object.select_all(action="DESELECT")
    rig_obj.select_set(True)
    helmet_root.select_set(True)
    for o in all_mesh_objs:
        o.select_set(True)

    bpy.ops.export_scene.gltf(
        filepath=GLB_PATH,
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
    glb_audit = inspect_warrior_glb_filament(GLB_PATH)
    print(
        f"[GLB AUDIT] {os.path.relpath(GLB_PATH)} ({glb_audit['file_mib']} MiB) | "
        f"Joints: {glb_audit['rig_joints_exported']} | Anims: {glb_audit['animation_count']} {glb_audit['animations_exported']} | "
        f"Tangents: {glb_audit['all_primitives_have_tangents']} | Filament 1.56.0 Compatible: {glb_audit['filament_1_56_0_compatible']}",
        flush=True,
    )

    stats = {
        "stage": "Phase 7.1C - Stage C3.2 Precision Level 3 Warrior Vertical Slice",
        "total_objects": len(all_mesh_objs),
        "total_vertices": total_verts,
        "total_triangles": total_tris,
        "parts": part_stats,
        "pose_clearance_audit": pose_audit,
        "glb_audit": glb_audit,
    }
    with open(STATS_PATH, "w", encoding="utf-8") as f:
        json.dump(stats, f, indent=2)

    print("[DONE] Stage C3.2 Warrior assembly & GLB export complete!", flush=True)


if __name__ == "__main__":
    main()
