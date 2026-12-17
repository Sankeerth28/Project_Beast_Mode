#!/usr/bin/env python3
"""
Stage C3.1 (v2 Polish) — Blender 4.2 High-to-Low Refinement, Bilateral Symmetry, Seam-Guided UV Unwrap,
3D Object-Space Forged Normal Baking & Locked Stage C2 PBR Material Pipeline
for the Approved Rank 3 Warrior Corinthian Helmet (from real MIT stabilityai/TripoSR mesh).
"""

import json
import math
import os

import bmesh
import bpy
import numpy as np
from mathutils import Matrix, Vector


# Locked Stage C2 PBR Material Palette (Disciplined Rank 3 Obsidian Spartan + Divine Guardian + Bronze Titan)
OBSIDIAN_DARK = np.array([21, 24, 31], dtype=np.float32) / 255.0       # #15181F deep forged obsidian
OBSIDIAN_MID = np.array([38, 43, 53], dtype=np.float32) / 255.0        # #262B35 hammered steel highlight
ANTIQUE_BRONZE = np.array([128, 99, 60], dtype=np.float32) / 255.0     # #80633C aged antique bronze base
BRONZE_EDGE = np.array([174, 141, 86], dtype=np.float32) / 255.0       # #AE8D56 brushed bevel highlight
OLYMPIAN_GOLD = np.array([204, 165, 84], dtype=np.float32) / 255.0     # #CCA554 restrained Rank 3 micro-glint
HORSEHAIR_DARK = np.array([18, 19, 24], dtype=np.float32) / 255.0      # #121318 matte charcoal horsehair
HORSEHAIR_TIP = np.array([38, 40, 48], dtype=np.float32) / 255.0       # #262830 subtle bristle sheen
INTERIOR_LINING = np.array([14, 15, 19], dtype=np.float32) / 255.0     # #0E0F13 dark matte interior


def select_only(obj):
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj


def get_mesh_bounds(obj):
    vs = [v.co for v in obj.data.vertices]
    bmin = Vector((min(v.x for v in vs), min(v.y for v in vs), min(v.z for v in vs)))
    bmax = Vector((max(v.x for v in vs), max(v.y for v in vs), max(v.z for v in vs)))
    return bmin, bmax


def fine_align_symmetry(obj):
    """Align brow/nose + full crest centerline strictly onto X = 0 and scale to real human head size."""
    vs = [v.co for v in obj.data.vertices]
    zmax = max(v.z for v in vs)

    # Fit yaw strictly from brow/nose front center -> rear crest center
    front_pts = [v for v in vs if 0.28 * zmax <= v.z <= 0.44 * zmax and v.y < -0.30 and abs(v.x) < 0.09]
    rear_pts = [v for v in vs if v.z >= 0.68 * zmax and v.y > 0.10]
    fx = sum(v.x for v in front_pts) / len(front_pts)
    fy = sum(v.y for v in front_pts) / len(front_pts)
    rx = sum(v.x for v in rear_pts) / len(rear_pts)
    ry = sum(v.y for v in rear_pts) / len(rear_pts)

    yaw_err = math.atan2(rx - fx, ry - fy)
    obj.data.transform(Matrix.Rotation(yaw_err, 4, "Z"))

    # Measure vertical roll between cheek-brow centerline and top crest ridge so crest stands 100% plumb
    vs2 = [v.co for v in obj.data.vertices]
    zmax2 = max(v.z for v in vs2)
    crest_ridge = [v for v in vs2 if v.z >= 0.80 * zmax2]
    # Use the actual ridge peak (midpoint of minX & maxX) rather than biased vertex density!
    cx_min = min(v.x for v in crest_ridge)
    cx_max = max(v.x for v in crest_ridge)
    crest_mid_x = 0.5 * (cx_min + cx_max)
    crest_mid_z = sum(v.z for v in crest_ridge) / len(crest_ridge)

    brow_pts = [v for v in vs2 if 0.30 * zmax2 <= v.z <= 0.50 * zmax2 and v.y < -0.28 and abs(v.x) < 0.12]
    brow_mid_x = 0.5 * (min(v.x for v in brow_pts) + max(v.x for v in brow_pts))
    brow_mid_z = sum(v.z for v in brow_pts) / len(brow_pts)

    # Negative Y rotation shifts +Z toward -X, so rotate around Y by -(crest_mid_x - brow_mid_x) / dz
    roll_corr = -math.atan2(crest_mid_x - brow_mid_x, max(0.05, crest_mid_z - brow_mid_z))
    roll_corr = max(min(roll_corr, math.radians(5.0)), math.radians(-5.0))
    obj.data.transform(Matrix.Rotation(roll_corr, 4, "Y"))

    # Shift X so the exact geometric midpoint of the crest peak sits dead-center on X = 0
    vs3 = [v.co for v in obj.data.vertices]
    zmax3 = max(v.z for v in vs3)
    crest3 = [v for v in vs3 if v.z >= 0.80 * zmax3]
    crest3_mid = 0.5 * (min(v.x for v in crest3) + max(v.x for v in crest3))
    front_crest3 = [v for v in vs3 if v.z >= 0.76 * zmax3 and v.y < -0.05]
    fc_mid = 0.5 * (min(v.x for v in front_crest3) + max(v.x for v in front_crest3))
    # Bias slightly inward (+0.004) toward the crisp +X half so bisecting +X keeps the full crest ridge peak (ZERO cleft!)
    sym_x = 0.5 * (crest3_mid + fc_mid) - 0.004

    bmin, bmax = get_mesh_bounds(obj)
    target_height = 0.390  # 39 cm anthropomorphic Corinthian helmet with horsehair plume
    scale_factor = target_height / (bmax.z - bmin.z)
    y_mid = 0.5 * (bmin.y + bmax.y)

    obj.data.transform(Matrix.Translation(Vector((-sym_x, -y_mid, -bmin.z))))
    obj.data.transform(Matrix.Scale(scale_factor, 4))
    obj.data.update()

    bmin_f, bmax_f = get_mesh_bounds(obj)
    size_f = bmax_f - bmin_f
    print(f"FINE_ALIGN_V2: yaw={math.degrees(yaw_err):+.2f} deg roll={math.degrees(roll_corr):+.2f} deg size={tuple(round(x,4) for x in size_f)}")


def symmetrize_and_heal_crest(obj):
    """Mirror crisp camera-facing +X half across X = 0 and heal any crest center-seam cleft cleanly."""
    select_only(obj)
    mod = obj.modifiers.new(name="SymmetrizeMirror", type="MIRROR")
    mod.use_axis = (True, False, False)
    mod.use_bisect_axis = (True, False, False)
    mod.use_bisect_flip_axis = (True, False, False)  # Keep crisp +X side, mirror onto -X
    mod.use_clip = True
    mod.use_mirror_merge = True
    mod.merge_threshold = 0.0012
    bpy.ops.object.modifier_apply(modifier=mod.name)

    # Heal any residual micro-groove along the X=0 mirror seam on the top horsehair crest
    bm = bmesh.new()
    bm.from_mesh(obj.data)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=0.0005)
    bm.verts.ensure_lookup_table()
    zmax = max(v.co.z for v in bm.verts)

    # Smooth ONLY vertices right along the X=0 crest ridge (|x| < 0.011m, z > 0.66*zmax) so the crest arch is a single crisp blade
    crest_seam_verts = [v for v in bm.verts if abs(v.co.x) < 0.011 and v.co.z > 0.66 * zmax]
    for _ in range(4):
        bmesh.ops.smooth_vert(bm, verts=crest_seam_verts, factor=0.55, use_axis_x=False, use_axis_y=True, use_axis_z=True)

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(obj.data)
    bm.free()
    obj.data.update()
    print(f"SYMMETRIZED_V2: verts={len(obj.data.vertices)} polys={len(obj.data.polygons)} healed_crest_verts={len(crest_seam_verts)}")


def polish_highpoly_surface(obj):
    """Remove marching-cubes voxel scanlines while keeping crisp reliefs & bronze bevels."""
    select_only(obj)
    cs = obj.modifiers.new(name="VoxelDeStaircase", type="CORRECTIVE_SMOOTH")
    cs.factor = 0.42
    cs.iterations = 3
    cs.smooth_type = "LENGTH_WEIGHTED"
    cs.use_only_smooth = True
    bpy.ops.object.modifier_apply(modifier=cs.name)
    for p in obj.data.polygons:
        p.use_smooth = True
    obj.data.update()
    print(f"HIGHPOLY_POLISHED_V2: verts={len(obj.data.vertices)} polys={len(obj.data.polygons)}")


def carve_wearable_head_cavity(obj):
    """Carve clean ergonomic cranial interior cavity for 1-tap Helmet ON/OFF wearability."""
    bmin, bmax = get_mesh_bounds(obj)
    size = bmax - bmin

    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=32, radius=1.0, location=(0.0, 0.0, 0.0))
    cutter = bpy.context.active_object
    rx = size.x * 0.345
    ry = size.y * 0.255
    rz = size.z * 0.285
    cy = (bmin.y + bmax.y) * 0.5 + size.y * 0.03
    cz = bmin.z + size.z * 0.235
    cutter.scale = (rx, ry, rz)
    cutter.location = (0.0, cy, cz)
    select_only(cutter)
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)

    bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=rx * 0.90, depth=rz * 1.4, location=(0.0, cy + 0.008, cz - rz * 0.65))
    neck_cut = bpy.context.active_object
    neck_cut.scale = (1.0, (ry / rx) * 0.92, 1.0)
    select_only(neck_cut)
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)

    select_only(cutter)
    neck_cut.select_set(True)
    bpy.ops.object.join()

    if obj.data.color_attributes:
        attr_name = obj.data.color_attributes[0].name
        attr_type = obj.data.color_attributes[0].data_type
        attr_domain = obj.data.color_attributes[0].domain
        c_attr = cutter.data.color_attributes.new(name=attr_name, type=attr_type, domain=attr_domain)
        for item in c_attr.data:
            item.color = (0.04, 0.042, 0.05, 1.0)

    select_only(obj)
    bool_mod = obj.modifiers.new(name="WearableCavityCut", type="BOOLEAN")
    bool_mod.operation = "DIFFERENCE"
    bool_mod.solver = "EXACT"
    bool_mod.object = cutter
    bpy.ops.object.modifier_apply(modifier=bool_mod.name)
    bpy.data.objects.remove(cutter, do_unlink=True)

    bm = bmesh.new()
    bm.from_mesh(obj.data)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(obj.data)
    bm.free()
    for p in obj.data.polygons:
        p.use_smooth = True
    obj.data.update()
    print(f"WEARABLE_CAVITY_V2: verts={len(obj.data.vertices)} polys={len(obj.data.polygons)}")


def compute_dome_ridge_profile(obj):
    """
    Measure the exact 3D dome crown Z(y) just outside the horsehair crest (|x| in [0.026, 0.055]m)
    so the horsehair plume mask follows the EXACT sculpted bronze crest holder from front tip to rear tail!
    """
    bmin, bmax = get_mesh_bounds(obj)
    size = bmax - bmin
    vs = [v.co for v in obj.data.vertices]
    n_bins = 24
    y_bins = np.linspace(bmin.y, bmax.y, n_bins + 1)
    dome_z = np.zeros(n_bins, dtype=np.float32)

    for i in range(n_bins):
        y0, y1 = y_bins[i], y_bins[i + 1]
        pts = [v.z for v in vs if y0 <= v.y <= y1 and 0.028 <= abs(v.x) <= 0.068]
        if pts:
            # 95th percentile gives the exact outer dome surface right beside the crest rail
            dome_z[i] = float(np.percentile(pts, 95))
        else:
            dome_z[i] = bmin.z + size.z * 0.55

    # Smooth profile gently and normalize to [0, 1] Z fraction
    kernel = np.array([0.2, 0.6, 0.2], dtype=np.float32)
    dome_z_sm = np.convolve(np.pad(dome_z, 1, mode="edge"), kernel, mode="valid")
    dome_z_norm = (dome_z_sm - bmin.z) / max(1e-5, size.z)
    print("DOME_PROFILE_Z_NORM:", [round(float(x), 3) for x in dome_z_norm[::3]])
    return dome_z_norm


def create_mobile_lowpoly_with_clean_uvs(high_obj, target_tris: int = 5800):
    """Create clean symmetrized mobile low-poly mesh with low-fragmentation seam-guided UV unwrap."""
    select_only(high_obj)
    bpy.ops.object.duplicate()
    low_obj = bpy.context.active_object
    low_obj.name = "WarriorRank3_Helmet_LowPoly"

    cur_tris = sum(len(p.vertices) - 2 for p in low_obj.data.polygons)
    ratio = max(0.02, min(0.5, target_tris / max(1, cur_tris)))

    dec = low_obj.modifiers.new(name="MobileRetopo", type="DECIMATE")
    dec.decimate_type = "COLLAPSE"
    dec.ratio = ratio
    dec.use_symmetry = True
    dec.symmetry_axis = "X"
    dec.use_collapse_triangulate = True
    bpy.ops.object.modifier_apply(modifier=dec.name)

    bm = bmesh.new()
    bm.from_mesh(low_obj.data)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=0.0003)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)

    # Mark clean strategic UV seams along X=0 centerline + sharp crease edges (> 50 deg)
    # so LSCM ANGLE_BASED unwrap creates ~8-16 large continuous UV shells instead of 600 tiny dots!
    for e in bm.edges:
        v0, v1 = e.verts[0].co, e.verts[1].co
        on_center = (abs(v0.x) < 0.0035 and abs(v1.x) < 0.0035)
        sharp_angle = (len(e.link_faces) == 2 and e.calc_face_angle(0.0) > math.radians(52.0))
        if on_center or sharp_angle:
            e.seam = True

    bm.to_mesh(low_obj.data)
    bm.free()

    for p in low_obj.data.polygons:
        p.use_smooth = True
    low_obj.data.update()

    # Deterministic, fast low-fragmentation Smart UV Project (angle_limit=66 deg keeps large smooth islands!)
    select_only(low_obj)
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=math.radians(66.0), island_margin=0.012, area_weight=0.25, scale_to_bounds=True)
    bpy.ops.object.mode_set(mode="OBJECT")

    final_tris = sum(len(p.vertices) - 2 for p in low_obj.data.polygons)
    print(f"LOWPOLY_V2: verts={len(low_obj.data.vertices)} tris={final_tris} uv_angle_limit=66deg")
    return low_obj


def create_bake_image(name: str, res: int, colorspace: str = "sRGB"):
    img = bpy.data.images.new(name=name, width=res, height=res, alpha=False)
    img.colorspace_settings.name = colorspace
    return img


def setup_bake_target_node(mat, img):
    nt = mat.node_tree
    for n in nt.nodes:
        n.select = False
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = img
    tex.select = True
    nt.nodes.active = tex
    return tex


def bake_high_to_low_maps(high_obj, low_obj, out_dir: str, bake_res: int = 2048):
    """
    Bake 4 high-to-low Cycles passes (including 3D Object-Space forged hammered steel micro-normals
    baked seamlessly right into the Tangent-Space Normal Map — zero UV seam artifacts!).
    """
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.use_denoising = False
    scene.render.bake.use_selected_to_active = True
    scene.render.bake.cage_extrusion = 0.012
    scene.render.bake.max_ray_distance = 0.035
    scene.render.bake.margin = 16
    scene.render.bake.margin_type = "ADJACENT_FACES"

    low_mat = bpy.data.materials.new("LowPolyBakeTarget")
    low_mat.use_nodes = True
    low_obj.data.materials.clear()
    low_obj.data.materials.append(low_mat)

    bmin, bmax = get_mesh_bounds(high_obj)
    size = bmax - bmin

    def select_pair():
        bpy.ops.object.select_all(action="DESELECT")
        high_obj.select_set(True)
        low_obj.select_set(True)
        bpy.context.view_layer.objects.active = low_obj

    # --- PASS 1: Emit TripoSR 3D Vertex Colors ---
    print(f"[BAKE 1/4] Baking TripoSR 3D Vertex Colors ({bake_res}x{bake_res})...", flush=True)
    vcol_mat = bpy.data.materials.new("HighPolyEmitVCol")
    vcol_mat.use_nodes = True
    nt = vcol_mat.node_tree; nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    emit = nt.nodes.new("ShaderNodeEmission")
    vcol = nt.nodes.new("ShaderNodeVertexColor")
    vcol.layer_name = high_obj.data.color_attributes[0].name
    nt.links.new(vcol.outputs["Color"], emit.inputs["Color"])
    nt.links.new(emit.outputs["Emission"], out.inputs["Surface"])
    high_obj.data.materials.clear(); high_obj.data.materials.append(vcol_mat)

    img_vcol = create_bake_image("raw_vcol_2k", bake_res, "sRGB")
    tn = setup_bake_target_node(low_mat, img_vcol)
    select_pair(); scene.cycles.samples = 8
    bpy.ops.object.bake(type="EMIT")
    vcol_path = os.path.join(out_dir, "raw_vcol_2k.png")
    img_vcol.filepath_raw = vcol_path; img_vcol.file_format = "PNG"; img_vcol.save()
    low_mat.node_tree.nodes.remove(tn)

    # --- PASS 2: Seamless 3D Object-Space Hammered Steel + Sculpt Tangent-Space Normal Map ---
    print(f"[BAKE 2/4] Baking 3D Hammered Steel + Sculpt Normal Map ({bake_res}x{bake_res})...", flush=True)
    sculpt_mat = bpy.data.materials.new("HighPolyForgedNormal")
    sculpt_mat.use_nodes = True
    nt = sculpt_mat.node_tree; nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    tex_coord = nt.nodes.new("ShaderNodeTexCoord")

    # 3D Object-Space Voronoi + Noise hammered forged-obsidian dimples (100% SEAMLESS across UV islands!)
    vor = nt.nodes.new("ShaderNodeTexVoronoi")
    vor.feature = "SMOOTH_F1"
    vor.inputs["Scale"].default_value = 92.0
    vor.inputs["Smoothness"].default_value = 0.35
    nt.links.new(tex_coord.outputs["Object"], vor.inputs["Vector"])

    noise = nt.nodes.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = 180.0
    noise.inputs["Detail"].default_value = 6.0
    noise.inputs["Roughness"].default_value = 0.55
    nt.links.new(tex_coord.outputs["Object"], noise.inputs["Vector"])

    mix_h = nt.nodes.new("ShaderNodeMath")
    mix_h.operation = "MULTIPLY_ADD"
    mix_h.inputs[1].default_value = 0.65
    nt.links.new(vor.outputs["Distance"], mix_h.inputs[0])
    nt.links.new(noise.outputs["Fac"], mix_h.inputs[2])

    # Mask hammered dimples OFF the upper horsehair crest (z > 0.72*size.z & |x| < 0.032)
    sep_xyz = nt.nodes.new("ShaderNodeSeparateXYZ")
    nt.links.new(tex_coord.outputs["Object"], sep_xyz.inputs["Vector"])
    gt_z = nt.nodes.new("ShaderNodeMapRange")
    gt_z.inputs["From Min"].default_value = bmin.z + size.z * 0.68
    gt_z.inputs["From Max"].default_value = bmin.z + size.z * 0.75
    gt_z.inputs["To Min"].default_value = 1.0
    gt_z.inputs["To Max"].default_value = 0.0
    nt.links.new(sep_xyz.outputs["Z"], gt_z.inputs["Value"])

    bump_str = nt.nodes.new("ShaderNodeMath")
    bump_str.operation = "MULTIPLY"
    bump_str.inputs[1].default_value = 0.16  # Subtle authentic forged steel dimpling
    nt.links.new(gt_z.outputs["Result"], bump_str.inputs[0])

    bump = nt.nodes.new("ShaderNodeBump")
    bump.inputs["Distance"].default_value = 0.0018
    nt.links.new(bump_str.outputs["Value"], bump.inputs["Strength"])
    nt.links.new(mix_h.outputs["Value"], bump.inputs["Height"])
    nt.links.new(bump.outputs["Normal"], bsdf.inputs["Normal"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    high_obj.data.materials.clear(); high_obj.data.materials.append(sculpt_mat)

    img_norm = create_bake_image("helmet_normal_2k", bake_res, "Non-Color")
    tn = setup_bake_target_node(low_mat, img_norm)
    select_pair(); scene.cycles.samples = 8
    scene.render.bake.normal_space = "TANGENT"
    bpy.ops.object.bake(type="NORMAL")
    norm_path = os.path.join(out_dir, "helmet_normal_2k.png")
    img_norm.filepath_raw = norm_path; img_norm.file_format = "PNG"; img_norm.save()
    low_mat.node_tree.nodes.remove(tn)

    # --- PASS 3: Ambient Occlusion (20 samples) ---
    print(f"[BAKE 3/4] Baking High-to-Low Ambient Occlusion ({bake_res}x{bake_res})...", flush=True)
    img_ao = create_bake_image("ao_2k", bake_res, "Non-Color")
    tn = setup_bake_target_node(low_mat, img_ao)
    select_pair(); scene.cycles.samples = 20
    bpy.ops.object.bake(type="AO")
    ao_path = os.path.join(out_dir, "ao_2k.png")
    img_ao.filepath_raw = ao_path; img_ao.file_format = "PNG"; img_ao.save()
    low_mat.node_tree.nodes.remove(tn)

    # --- PASS 4: Normalized 3D Spatial Coordinates ---
    print(f"[BAKE 4/4] Baking 3D Spatial Region Map ({bake_res}x{bake_res})...", flush=True)
    pos_mat = bpy.data.materials.new("HighPolyEmitPos")
    pos_mat.use_nodes = True
    nt = pos_mat.node_tree; nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    emit = nt.nodes.new("ShaderNodeEmission")
    geom = nt.nodes.new("ShaderNodeNewGeometry")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    comb = nt.nodes.new("ShaderNodeCombineColor")
    nt.links.new(geom.outputs["Position"], sep.inputs["Vector"])

    abs_x = nt.nodes.new("ShaderNodeMath"); abs_x.operation = "ABSOLUTE"
    norm_x = nt.nodes.new("ShaderNodeMath"); norm_x.operation = "DIVIDE"; norm_x.inputs[1].default_value = max(0.01, size.x * 0.5)
    nt.links.new(sep.outputs["X"], abs_x.inputs[0])
    nt.links.new(abs_x.outputs["Value"], norm_x.inputs[0])

    mr_y = nt.nodes.new("ShaderNodeMapRange"); mr_y.inputs["From Min"].default_value = bmin.y; mr_y.inputs["From Max"].default_value = bmax.y
    nt.links.new(sep.outputs["Y"], mr_y.inputs["Value"])

    mr_z = nt.nodes.new("ShaderNodeMapRange"); mr_z.inputs["From Min"].default_value = bmin.z; mr_z.inputs["From Max"].default_value = bmax.z
    nt.links.new(sep.outputs["Z"], mr_z.inputs["Value"])

    nt.links.new(norm_x.outputs["Value"], comb.inputs["Red"])
    nt.links.new(mr_y.outputs["Result"], comb.inputs["Green"])
    nt.links.new(mr_z.outputs["Result"], comb.inputs["Blue"])
    nt.links.new(comb.outputs["Color"], emit.inputs["Color"])
    nt.links.new(emit.outputs["Emission"], out.inputs["Surface"])
    high_obj.data.materials.clear(); high_obj.data.materials.append(pos_mat)

    img_pos = create_bake_image("pos_mask_2k", bake_res, "Non-Color")
    tn = setup_bake_target_node(low_mat, img_pos)
    select_pair(); scene.cycles.samples = 8
    bpy.ops.object.bake(type="EMIT")
    pos_path = os.path.join(out_dir, "pos_mask_2k.png")
    img_pos.filepath_raw = pos_path; img_pos.file_format = "PNG"; img_pos.save()
    low_mat.node_tree.nodes.remove(tn)

    return vcol_path, norm_path, ao_path, pos_path


def synthesize_locked_stage_c2_pbr(vcol_path, norm_path, ao_path, pos_path, dome_z_profile, out_dir: str, mobile_res: int = 1024):
    """Synthesize disciplined Locked Stage C2 PBR textures driven strictly by baked TripoSR color + 3D dome profile + AO."""
    def load_img_np(path):
        im = bpy.data.images.load(path, check_existing=False)
        w, h = im.size
        arr = np.array(im.pixels[:], dtype=np.float32).reshape((h, w, 4))
        bpy.data.images.remove(im)
        return arr[:, :, :3], w, h

    vcol, w, h = load_img_np(vcol_path)
    norm_raw, _, _ = load_img_np(norm_path)
    ao_rgb, _, _ = load_img_np(ao_path)
    pos, _, _ = load_img_np(pos_path)

    ao = np.clip(ao_rgb[:, :, 0], 0.0, 1.0)
    abs_x = np.clip(pos[:, :, 0], 0.0, 1.0)
    y_norm = np.clip(pos[:, :, 1], 0.0, 1.0)
    z_norm = np.clip(pos[:, :, 2], 0.0, 1.0)

    # Interpolate exact measured 3D dome crown Z(y) across the full length of the helmet
    n_bins = len(dome_z_profile)
    y_grid = np.linspace(0.0, 1.0, n_bins)
    dome_z_at_px = np.interp(y_norm, y_grid, dome_z_profile)

    # --- 1. UNIFORM FULL-LENGTH HORSEHAIR PLUME MASK (front crest tip to rear tail!) ---
    # Above dome_z_at_px + 0.075 (above the antique-bronze crest rail!) AND centered along crest width (abs_x < 0.36)
    crest_z_above_rail = np.clip((z_norm - (dome_z_at_px + 0.068)) / 0.032, 0.0, 1.0)
    # Also include the rearward sweeping horsehair tail behind the dome (y_norm > 0.72 and z_norm > 0.44)
    rear_tail = np.clip((y_norm - 0.72) / 0.07, 0.0, 1.0) * np.clip((z_norm - 0.42) / 0.06, 0.0, 1.0)
    crest_width = np.clip((0.36 - abs_x) / 0.07, 0.0, 1.0)
    # Include the leading front tip of the horsehair plume (starts around y_norm ~0.04 at Z > dome_z + 0.068)
    crest_front_gate = np.clip((y_norm - 0.02) / 0.05, 0.0, 1.0)
    horsehair_mask = np.clip(np.maximum(crest_z_above_rail, rear_tail), 0.0, 1.0) * crest_width * crest_front_gate

    # --- 2. RESTRAINED ANTIQUE BRONZE MASK FROM REAL TRIPOSR 3D VERTEX COLORS + CREST RAIL ---
    r, g, b = vcol[:, :, 0], vcol[:, :, 1], vcol[:, :, 2]
    warmth = (r - b) + 0.35 * (g - b)
    lum = 0.299 * r + 0.587 * g + 0.114 * b

    # Tighter, cleaner warm-bronze threshold so obsidian forehead & cheeks stay deep forged obsidian steel
    # with crisp restrained antique-bronze borders, chevrons, and laurel reliefs!
    bronze_vcol = np.clip((warmth - 0.038) / 0.062, 0.0, 1.0) * np.clip((lum - 0.14) / 0.18, 0.0, 1.0)

    # Exact curved antique-bronze crest holder rail sitting neatly right under the horsehair plume
    rail_center = dome_z_at_px + 0.032
    rail_band = np.exp(-((z_norm - rail_center) / 0.026) ** 2) * np.clip((0.34 - abs_x) / 0.07, 0.0, 1.0) * np.clip((y_norm - 0.15) / 0.05, 0.0, 1.0) * np.clip((0.86 - y_norm) / 0.08, 0.0, 1.0)

    bronze_mask = np.clip(np.maximum(bronze_vcol, 0.90 * rail_band), 0.0, 1.0) * (1.0 - horsehair_mask)
    bronze_mask = np.clip((bronze_mask - 0.22) / 0.58, 0.0, 1.0)

    # Very subtle Olympian Gold micro-edge catchlight ONLY on sharpest AO-exposed bronze bevel peaks
    nx = norm_raw[:, :, 0] * 2.0 - 1.0
    ny = norm_raw[:, :, 1] * 2.0 - 1.0
    relief_mag = np.sqrt(nx * nx + ny * ny)
    gold_glint = np.clip((bronze_mask - 0.72) / 0.28, 0.0, 1.0) * np.clip((ao - 0.72) / 0.22, 0.0, 1.0) * np.clip((relief_mag - 0.24) / 0.35, 0.0, 1.0)

    # Interior cavity lining mask
    interior_mask = np.clip((0.32 - ao) / 0.20, 0.0, 1.0) * (1.0 - horsehair_mask) * np.clip((0.68 - z_norm) / 0.14, 0.0, 1.0)

    # 3D-derived seamless forged variation & bristle striations (computed from 3D pos — ZERO UV seams!)
    forged_var = 0.5 + 0.5 * np.sin(pos[:, :, 0] * 140.0 + np.cos(pos[:, :, 1] * 130.0) * 2.0) * np.cos(pos[:, :, 2] * 135.0)
    bristle = 0.5 + 0.5 * np.sin(y_norm * 320.0 + abs_x * 65.0 + 1.2 * np.sin(z_norm * 40.0))

    # --- 3. PHYSICALLY-BASED ALBEDO ---
    obs_tone = np.clip(0.28 + 0.50 * np.clip(lum / 0.36, 0.0, 1.0) + 0.22 * forged_var, 0.0, 1.0)[..., None]
    albedo_obs = OBSIDIAN_DARK * (1.0 - obs_tone) + OBSIDIAN_MID * obs_tone

    brz_tone = np.clip(0.22 + 0.58 * ao + 0.20 * np.clip(lum / 0.45, 0.0, 1.0), 0.0, 1.0)[..., None]
    albedo_brz = ANTIQUE_BRONZE * (1.0 - brz_tone) + BRONZE_EDGE * brz_tone
    albedo_brz = albedo_brz * (1.0 - 0.38 * gold_glint[..., None]) + OLYMPIAN_GOLD * (0.38 * gold_glint[..., None])

    hair_tone = np.clip(0.32 * bristle + 0.48 * ao + 0.20 * z_norm, 0.0, 1.0)[..., None]
    albedo_hair = HORSEHAIR_DARK * (1.0 - hair_tone) + HORSEHAIR_TIP * hair_tone

    albedo = albedo_obs * (1.0 - bronze_mask[..., None]) + albedo_brz * bronze_mask[..., None]
    albedo = albedo * (1.0 - horsehair_mask[..., None]) + albedo_hair * horsehair_mask[..., None]
    albedo = albedo * (1.0 - interior_mask[..., None]) + INTERIOR_LINING * interior_mask[..., None]

    # Ground crevices gently with AO
    cavity_mult = (0.50 + 0.50 * np.power(ao, 0.85))[..., None]
    albedo = np.clip(albedo * cavity_mult, 0.015, 0.94)

    # --- 4. METALLIC & ROUGHNESS (Locked Stage C2 Satin Forged Metal + Matte Horsehair) ---
    metallic = 0.85 * (1.0 - bronze_mask) + 0.88 * bronze_mask + 0.05 * gold_glint
    metallic = metallic * (1.0 - horsehair_mask) + 0.03 * horsehair_mask
    metallic = metallic * (1.0 - interior_mask) + 0.10 * interior_mask
    metallic = np.clip(metallic, 0.0, 1.0)

    # Satin brushed antique bronze (~0.33-0.42) & forged hammered obsidian (~0.38-0.46) & matte horsehair (~0.80-0.88)
    rough_obs = 0.38 + 0.08 * (1.0 - forged_var) + 0.14 * (1.0 - ao)
    rough_brz = 0.33 + 0.08 * (1.0 - forged_var) + 0.16 * (1.0 - ao) - 0.05 * gold_glint
    rough_hair = 0.80 + 0.09 * (1.0 - bristle)
    roughness = rough_obs * (1.0 - bronze_mask) + rough_brz * bronze_mask
    roughness = roughness * (1.0 - horsehair_mask) + rough_hair * horsehair_mask
    roughness = roughness * (1.0 - interior_mask) + 0.88 * interior_mask
    roughness = np.clip(roughness, 0.22, 0.96)

    def save_np_png(arr_rgb, path, colorspace="sRGB", resize_to=None):
        hh, ww, _ = arr_rgb.shape
        rgba = np.ones((hh, ww, 4), dtype=np.float32)
        rgba[:, :, :3] = np.clip(arr_rgb, 0.0, 1.0)
        im = bpy.data.images.new(name=os.path.basename(path), width=ww, height=hh, alpha=False)
        im.colorspace_settings.name = colorspace
        im.pixels.foreach_set(rgba.ravel())
        if resize_to is not None and (ww != resize_to or hh != resize_to):
            im.scale(resize_to, resize_to)
        im.filepath_raw = path
        im.file_format = "PNG"
        im.save()
        bpy.data.images.remove(im)

    albedo_2k = os.path.join(out_dir, "helmet_albedo_2k.png")
    orm_2k = os.path.join(out_dir, "helmet_orm_2k.png")
    orm = np.stack([ao, roughness, metallic], axis=2)
    save_np_png(albedo, albedo_2k, "sRGB")
    save_np_png(orm, orm_2k, "Non-Color")

    albedo_1k = os.path.join(out_dir, "helmet_albedo_1k.png")
    norm_1k = os.path.join(out_dir, "helmet_normal_1k.png")
    orm_1k = os.path.join(out_dir, "helmet_orm_1k.png")
    save_np_png(albedo, albedo_1k, "sRGB", resize_to=mobile_res)
    save_np_png(norm_raw, norm_1k, "Non-Color", resize_to=mobile_res)
    save_np_png(orm, orm_1k, "Non-Color", resize_to=mobile_res)

    print(f"SYNTHESIZED_PBR_V2: bronze={bronze_mask.mean()*100:.1f}% horsehair={horsehair_mask.mean()*100:.1f}% gold_glint={gold_glint.mean()*100:.2f}%")
    return {
        "albedo_2k": albedo_2k, "normal_2k": norm_path, "orm_2k": orm_2k,
        "albedo_1k": albedo_1k, "normal_1k": norm_1k, "orm_1k": orm_1k,
    }


def build_pbr_material(name: str, albedo_path: str, norm_path: str, orm_path: str):
    """glTF 2.0 / Google Filament-compatible Principled BSDF PBR material."""
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree; nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")

    tex_col = nt.nodes.new("ShaderNodeTexImage")
    im_col = bpy.data.images.load(albedo_path, check_existing=False); im_col.colorspace_settings.name = "sRGB"
    tex_col.image = im_col

    tex_orm = nt.nodes.new("ShaderNodeTexImage")
    im_orm = bpy.data.images.load(orm_path, check_existing=False); im_orm.colorspace_settings.name = "Non-Color"
    tex_orm.image = im_orm

    sep_orm = nt.nodes.new("ShaderNodeSeparateColor")
    nt.links.new(tex_orm.outputs["Color"], sep_orm.inputs["Color"])
    nt.links.new(sep_orm.outputs["Green"], bsdf.inputs["Roughness"])
    nt.links.new(sep_orm.outputs["Blue"], bsdf.inputs["Metallic"])

    ao_group = bpy.data.node_groups.new("glTF Material Output", "ShaderNodeTree")
    ao_group.interface.new_socket(name="Occlusion", in_out="INPUT", socket_type="NodeSocketFloat")
    ao_node = nt.nodes.new("ShaderNodeGroup"); ao_node.node_tree = ao_group
    nt.links.new(sep_orm.outputs["Red"], ao_node.inputs["Occlusion"])

    tex_norm = nt.nodes.new("ShaderNodeTexImage")
    im_norm = bpy.data.images.load(norm_path, check_existing=False); im_norm.colorspace_settings.name = "Non-Color"
    tex_norm.image = im_norm

    norm_map = nt.nodes.new("ShaderNodeNormalMap"); norm_map.inputs["Strength"].default_value = 1.0
    nt.links.new(tex_norm.outputs["Color"], norm_map.inputs["Color"])
    nt.links.new(norm_map.outputs["Normal"], bsdf.inputs["Normal"])

    nt.links.new(tex_col.outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def render_inspection_suite(low_obj, high_obj, out_dir: str):
    render_dir = os.path.join(out_dir, "renders")
    os.makedirs(render_dir, exist_ok=True)
    high_obj.hide_render = True
    low_obj.hide_render = False

    bmin, bmax = get_mesh_bounds(low_obj)
    size = bmax - bmin
    target = Vector((0.0, 0.0, size.z * 0.48))

    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 32
    scene.cycles.use_denoising = False
    scene.render.resolution_x = 768
    scene.render.resolution_y = 768
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Base Contrast"
    scene.view_settings.exposure = 0.25

    world = bpy.data.worlds.new("SanctuaryStudio")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree; nt.nodes.clear()
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Color"].default_value = (0.055, 0.060, 0.078, 1.0)
    bg.inputs["Strength"].default_value = 0.72
    out_w = nt.nodes.new("ShaderNodeOutputWorld")
    nt.links.new(bg.outputs["Background"], out_w.inputs["Surface"])

    for o in list(bpy.context.scene.objects):
        if o.type in ("LIGHT", "CAMERA"):
            bpy.data.objects.remove(o, do_unlink=True)

    def add_area(name, loc, energy, sz, col):
        ld = bpy.data.lights.new(name, "AREA"); ld.energy = energy; ld.size = sz; ld.color = col
        lo = bpy.data.objects.new(name, ld); bpy.context.collection.objects.link(lo)
        lo.location = Vector(loc)
        lo.rotation_euler = (target - lo.location).to_track_quat("-Z", "Y").to_euler()
        return lo

    # Balanced Ascension Sanctuary warm key + cool architectural fill + crisp golden rim
    add_area("SanctuaryKey", (0.65, -0.78, 0.85), 26.0, 0.62, (1.0, 0.94, 0.84))
    add_area("ObsidianFill", (-0.80, -0.58, 0.46), 14.0, 0.90, (0.76, 0.86, 1.0))
    add_area("HeroRim", (-0.20, 0.88, 0.78), 22.0, 0.55, (1.0, 0.86, 0.62))
    add_area("UnderBounce", (0.0, -0.45, -0.25), 5.0, 0.85, (0.85, 0.80, 0.72))

    cam_d = bpy.data.cameras.new("InspectCam"); cam_d.lens = 65.0
    cam = bpy.data.objects.new("InspectCam", cam_d); bpy.context.collection.objects.link(cam)
    scene.camera = cam

    dist = max(size) * 2.55
    views = [
        ("01_front", 0.0, 0.50),
        ("02_3q_hero", 28.0, 0.54),
        ("03_side_left", 90.0, 0.50),
        ("04_rear", 180.0, 0.50),
        ("05_3q_opposite", -32.0, 0.54),
        ("06_underside_cavity", 18.0, -0.48),
    ]
    for tag, deg, z_frac in views:
        r = math.radians(deg)
        cam.location = Vector((math.sin(r) * dist, -math.cos(r) * dist, size.z * z_frac))
        cam.rotation_euler = (target - cam.location).to_track_quat("-Z", "Y").to_euler()
        scene.render.filepath = os.path.join(render_dir, f"pbr_{tag}.png")
        bpy.ops.render.render(write_still=True)

    pbr_mat = low_obj.data.materials[0]

    # ZBrush-style mid-gray clay WITH baked Tangent Normal Map so every sculpted relief reads razor-sharp!
    clay_mat = bpy.data.materials.new("InspectClay")
    clay_mat.use_nodes = True
    nt = clay_mat.node_tree
    bsdf = nt.nodes["Principled BSDF"]
    bsdf.inputs["Base Color"].default_value = (0.21, 0.20, 0.19, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.44
    bsdf.inputs["Metallic"].default_value = 0.06
    tex_n = nt.nodes.new("ShaderNodeTexImage")
    im_n = bpy.data.images.load(os.path.join(out_dir, "helmet_normal_2k.png"), check_existing=False)
    im_n.colorspace_settings.name = "Non-Color"
    tex_n.image = im_n
    nm = nt.nodes.new("ShaderNodeNormalMap"); nm.inputs["Strength"].default_value = 1.0
    nt.links.new(tex_n.outputs["Color"], nm.inputs["Color"])
    nt.links.new(nm.outputs["Normal"], bsdf.inputs["Normal"])

    # Clean golden wireframe over dark slate clay
    wire_mat = bpy.data.materials.new("InspectWireframe")
    wire_mat.use_nodes = True
    nt = wire_mat.node_tree; nt.nodes.clear()
    out_m = nt.nodes.new("ShaderNodeOutputMaterial")
    mix_s = nt.nodes.new("ShaderNodeMixShader")
    clay_b = nt.nodes.new("ShaderNodeBsdfPrincipled")
    clay_b.inputs["Base Color"].default_value = (0.09, 0.10, 0.13, 1.0)
    clay_b.inputs["Roughness"].default_value = 0.55
    wire_e = nt.nodes.new("ShaderNodeEmission")
    wire_e.inputs["Color"].default_value = (0.94, 0.74, 0.34, 1.0)
    wire_e.inputs["Strength"].default_value = 1.35
    wf = nt.nodes.new("ShaderNodeWireframe")
    wf.use_pixel_size = True; wf.inputs["Size"].default_value = 1.15
    nt.links.new(wf.outputs["Fac"], mix_s.inputs["Fac"])
    nt.links.new(clay_b.outputs["BSDF"], mix_s.inputs[1])
    nt.links.new(wire_e.outputs["Emission"], mix_s.inputs[2])
    nt.links.new(mix_s.outputs["Shader"], out_m.inputs["Surface"])

    r = math.radians(28.0)
    cam.location = Vector((math.sin(r) * dist, -math.cos(r) * dist, size.z * 0.54))
    cam.rotation_euler = (target - cam.location).to_track_quat("-Z", "Y").to_euler()
    scene.cycles.samples = 32

    low_obj.data.materials[0] = clay_mat
    scene.render.filepath = os.path.join(render_dir, "clay_3q_hero.png")
    bpy.ops.render.render(write_still=True)

    low_obj.data.materials[0] = wire_mat
    scene.render.filepath = os.path.join(render_dir, "wireframe_3q_hero.png")
    bpy.ops.render.render(write_still=True)

    low_obj.data.materials[0] = pbr_mat
    print("INSPECTION_RENDERS_V2_DONE")


def main():
    in_blend = "assets_src/characters/stage_c3_1_helmet/helmet_aligned_raw.blend"
    out_dir = "assets_src/characters/stage_c3_1_helmet/refined"
    os.makedirs(out_dir, exist_ok=True)

    bpy.ops.wm.open_mainfile(filepath=in_blend)
    high_obj = [o for o in bpy.context.scene.objects if o.type == "MESH"][0]
    high_obj.name = "WarriorRank3_Helmet_HighPoly"

    for o in list(bpy.context.scene.objects):
        if o.type in ("LIGHT", "CAMERA"):
            bpy.data.objects.remove(o, do_unlink=True)

    fine_align_symmetry(high_obj)
    symmetrize_and_heal_crest(high_obj)
    polish_highpoly_surface(high_obj)
    carve_wearable_head_cavity(high_obj)

    dome_profile = compute_dome_ridge_profile(high_obj)
    high_tris = sum(len(p.vertices) - 2 for p in high_obj.data.polygons)

    low_obj = create_mobile_lowpoly_with_clean_uvs(high_obj, target_tris=5800)
    low_tris = sum(len(p.vertices) - 2 for p in low_obj.data.polygons)

    import sys
    reuse_bakes = "--reuse-bakes" in sys.argv
    re_synth = "--re-synth" in sys.argv
    if re_synth and os.path.isfile(os.path.join(out_dir, "raw_vcol_2k.png")):
        print("RE_SYNTHESIZING_PBR_FROM_EXISTING_2K_BAKES", flush=True)
        maps = synthesize_locked_stage_c2_pbr(
            os.path.join(out_dir, "raw_vcol_2k.png"),
            os.path.join(out_dir, "helmet_normal_2k.png"),
            os.path.join(out_dir, "ao_2k.png"),
            os.path.join(out_dir, "pos_mask_2k.png"),
            dome_profile,
            out_dir,
            mobile_res=1024,
        )
    elif reuse_bakes and os.path.isfile(os.path.join(out_dir, "helmet_albedo_2k.png")):
        print("REUSING_EXISTING_2K_BAKES", flush=True)
        maps = {
            "albedo_2k": os.path.join(out_dir, "helmet_albedo_2k.png"),
            "normal_2k": os.path.join(out_dir, "helmet_normal_2k.png"),
            "orm_2k": os.path.join(out_dir, "helmet_orm_2k.png"),
            "albedo_1k": os.path.join(out_dir, "helmet_albedo_1k.png"),
            "normal_1k": os.path.join(out_dir, "helmet_normal_1k.png"),
            "orm_1k": os.path.join(out_dir, "helmet_orm_1k.png"),
        }
    else:
        vcol_p, norm_p, ao_p, pos_p = bake_high_to_low_maps(high_obj, low_obj, out_dir, bake_res=2048)
        maps = synthesize_locked_stage_c2_pbr(vcol_p, norm_p, ao_p, pos_p, dome_profile, out_dir, mobile_res=1024)

    mat_2k = build_pbr_material("WarriorRank3_Helmet_PBR_2K", maps["albedo_2k"], maps["normal_2k"], maps["orm_2k"])
    low_obj.data.materials.clear()
    low_obj.data.materials.append(mat_2k)

    render_inspection_suite(low_obj, high_obj, out_dir)

    # Export Filament-ready mobile GLB with packed 1024x1024 PBR maps
    mat_1k = build_pbr_material("WarriorRank3_Helmet_PBR_Mobile", maps["albedo_1k"], maps["normal_1k"], maps["orm_1k"])
    low_obj.data.materials[0] = mat_1k

    glb_out = os.path.join(out_dir, "warrior_rank3_helmet_c3_1.glb")
    select_only(low_obj)
    bpy.ops.export_scene.gltf(
        filepath=glb_out,
        export_format="GLB",
        use_selection=True,
        export_apply=True,
        export_texcoords=True,
        export_normals=True,
        export_tangents=True,
        export_materials="EXPORT",
        export_image_format="WEBP",
        export_image_quality=88,
        export_yup=True,
    )

    blend_out = os.path.join(out_dir, "warrior_rank3_helmet_c3_1.blend")
    bpy.ops.wm.save_as_mainfile(filepath=blend_out)

    bmin, bmax = get_mesh_bounds(low_obj)
    size = bmax - bmin
    report = {
        "component": "Rank 3 Warrior Corinthian Helmet (Stage C3.1 Proof-of-Sculpt v2)",
        "source_reconstruction": "stabilityai/TripoSR (MIT) + facebook/dino-vitb16 (Apache 2.0) + PyMCubes (BSD-3)",
        "refinement_tool": "Blender 4.2.9 LTS",
        "highpoly_verts": len(high_obj.data.vertices),
        "highpoly_tris": high_tris,
        "lowpoly_verts": len(low_obj.data.vertices),
        "lowpoly_tris": low_tris,
        "uv_layers": len(low_obj.data.uv_layers),
        "uv_method": "Smart UV Project (66 deg angle limit, 0.012 island margin, 3D object-space baked normals)",
        "dimensions_meters": {"width_x": round(size.x, 4), "depth_y": round(size.y, 4), "height_z": round(size.z, 4)},
        "wearable_interior_cavity": True,
        "bilateral_symmetry": True,
        "master_textures_2k": [maps["albedo_2k"], maps["normal_2k"], maps["orm_2k"]],
        "mobile_glb_path": glb_out,
        "mobile_glb_bytes": os.path.getsize(glb_out),
        "mobile_glb_kib": round(os.path.getsize(glb_out) / 1024.0, 1),
    }
    with open(os.path.join(out_dir, "helmet_c3_1_metrics.json"), "w", encoding="utf-8") as f:
        json.dump(report, f, indent=2)

    print("=== STAGE C3.1 V2 HELMET REFINEMENT COMPLETE ===")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
