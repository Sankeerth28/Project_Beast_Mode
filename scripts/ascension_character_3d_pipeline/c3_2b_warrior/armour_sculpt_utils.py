#!/usr/bin/env python3
"""
Stage C3.2B — Mastercraft Armour Geometry, Smooth Anatomical Sampling,
Stepped Plate Beveling, Fastener Trim Sweep & Rig Binding Utilities.
"""

import math
import bpy
import bmesh
from mathutils import Vector
from mathutils.bvhtree import BVHTree


def build_body_bvh(body_obj) -> BVHTree:
    deps = bpy.context.evaluated_depsgraph_get()
    return BVHTree.FromObject(body_obj.evaluated_get(deps), deps)


def build_filtered_bvh(obj, include_prefixes: tuple = None, exclude_prefixes: tuple = None) -> BVHTree:
    """
    Build a BVHTree containing ONLY polygons whose dominant vertex weights match `include_prefixes`
    and do NOT match `exclude_prefixes`. Prevents torso rays from hitting arms, or arm rays from hitting chest.
    """
    bm = bmesh.new()
    bm.from_mesh(obj.data)
    bm.verts.ensure_lookup_table()
    vg_names = {vg.index: vg.name for vg in obj.vertex_groups}

    keep_vert = []
    for v_orig in obj.data.vertices:
        best_g = None
        best_w = -1.0
        for g in v_orig.groups:
            if g.weight > best_w:
                best_w = g.weight
                best_g = vg_names.get(g.group, "")
        ok = True
        if include_prefixes is not None:
            ok = (best_g is not None) and any(best_g.startswith(p) for p in include_prefixes)
        if ok and exclude_prefixes is not None and best_g is not None:
            if any(best_g.startswith(p) for p in exclude_prefixes):
                ok = False
        keep_vert.append(ok)

    del_faces = [f for f in bm.faces if not all(keep_vert[v.index] for v in f.verts)]
    if del_faces:
        bmesh.ops.delete(bm, geom=del_faces, context="FACES")
    orphan_verts = [v for v in bm.verts if not v.link_faces]
    if orphan_verts:
        bmesh.ops.delete(bm, geom=orphan_verts, context="VERTS")

    bvh = BVHTree.FromBMesh(bm)
    bm.free()
    return bvh


def build_torso_bvh(obj, x_cutoff: float = 0.222) -> BVHTree:
    """
    Build a seamless torso BVHTree including all spine/rib/pelvis/chest triangles (even under armpits)
    while strictly excluding separated lateral upperarm/forearm/hand vertices outside torso ribs.
    """
    bm = bmesh.new()
    bm.from_mesh(obj.data)
    bm.verts.ensure_lookup_table()
    vg_names = {vg.index: vg.name for vg in obj.vertex_groups}

    keep_vert = []
    for v_orig in obj.data.vertices:
        w_torso = 0.0
        w_arm = 0.0
        for g in v_orig.groups:
            name = vg_names.get(g.group, "")
            if name.startswith(("pelvis", "spine", "neck")):
                w_torso += g.weight
            elif name.startswith(("upperarm", "lowerarm", "hand", "thumb", "f_")):
                w_arm += g.weight
        co = v_orig.co
        ok = (w_torso >= 0.08 or (w_arm < 0.50 and abs(co.x) <= x_cutoff)) and abs(co.x) <= (x_cutoff + 0.014)
        keep_vert.append(ok)

    del_faces = [f for f in bm.faces if not any(keep_vert[v.index] for v in f.verts)]
    if del_faces:
        bmesh.ops.delete(bm, geom=del_faces, context="FACES")
    orphan_verts = [v for v in bm.verts if not v.link_faces]
    if orphan_verts:
        bmesh.ops.delete(bm, geom=orphan_verts, context="VERTS")

    bvh = BVHTree.FromBMesh(bm)
    bm.free()
    return bvh


def raycast_surface_radius(
    bvh_body: BVHTree,
    axis_origin: Vector,
    radial_dir: Vector,
    max_dist: float = 0.45,
    fallback_r: float = 0.08,
) -> float:
    d = radial_dir.normalized()
    ray_start = axis_origin + d * max_dist
    loc, _, _, _ = bvh_body.ray_cast(ray_start, -d, max_dist * 1.15)
    if loc is not None:
        r = (loc - axis_origin).dot(d)
        if r > 0.01:
            return r
    loc_n, _, _, _ = bvh_body.find_nearest(axis_origin + d * fallback_r)
    if loc_n is not None:
        return max(0.015, (loc_n - axis_origin).dot(d))
    return fallback_r


def enforce_bvh_clearance_point(
    bvh_body: BVHTree,
    p: Vector,
    axis_origin: Vector,
    radial_dir: Vector,
    min_clearance: float,
) -> Vector:
    d = radial_dir.normalized()
    loc, norm, _, _ = bvh_body.find_nearest(p)
    if loc is not None and norm is not None:
        signed = (p - loc).dot(norm)
        if signed < min_clearance:
            push_dir = d if d.dot(norm) > 0.35 else norm.normalized()
            needed = (min_clearance - signed) / max(0.45, push_dir.dot(norm.normalized()))
            return p + push_dir * needed
    return p


def smooth_grid_2d(grid, iters: int = 3, closed_u: bool = False, pin_edges_v: bool = False):
    nu = len(grid)
    nv = len(grid[0])
    cur = [row[:] for row in grid]
    for _ in range(iters):
        nxt = [row[:] for row in cur]
        for iu in range(nu):
            if not closed_u and (iu == 0 or iu == nu - 1):
                continue
            iu_p = (iu - 1) % nu
            iu_n = (iu + 1) % nu
            for iv in range(nv):
                if pin_edges_v and (iv == 0 or iv == nv - 1):
                    continue
                iv_p = max(0, iv - 1)
                iv_n = min(nv - 1, iv + 1)
                nxt[iu][iv] = (
                    0.44 * cur[iu][iv]
                    + 0.14 * (cur[iu_p][iv] + cur[iu_n][iv] + cur[iu][iv_p] + cur[iu][iv_n])
                )
        cur = nxt
    return cur


def _cap_ring(bm, uv_layer, ring, mat_index: int, reverse: bool = False):
    center = sum((v.co for v in ring), Vector((0.0, 0.0, 0.0))) / len(ring)
    cv = bm.verts.new(center)
    n = len(ring)
    for i in range(n):
        v1 = ring[i]
        v2 = ring[(i + 1) % n]
        verts = (cv, v2, v1) if reverse else (cv, v1, v2)
        try:
            f = bm.faces.new(verts)
            f.material_index = mat_index
            f.smooth = False
            for lp in f.loops:
                lp[uv_layer].uv = (0.5, 0.5)
        except ValueError:
            pass


def sweep_beveled_bar_3d(
    bm: bmesh.types.BMesh,
    pts3d: list,
    norms3d: list,
    half_width: float = 0.0032,
    height: float = 0.0040,
    embed: float = 0.0018,
    bevel_frac: float = 0.22,
    closed: bool = False,
    mat_index: int = 0,
    uv_u_scale: float = 6.0,
    uv_v_span: float = 1.0,
    width_fn=None,
    height_fn=None,
):
    n_pts = len(pts3d)
    if n_pts < 2:
        return

    arc_u = [0.0]
    for i in range(1, n_pts):
        arc_u.append(arc_u[-1] + (pts3d[i] - pts3d[i - 1]).length)
    total_len = max(1e-5, arc_u[-1])

    uv_layer = bm.loops.layers.uv.verify()
    rings = []
    v_coords = [0.0, 0.14, 0.22, 0.78, 0.86, 1.0]

    for i in range(n_pts):
        t = i / max(1, n_pts - 1)
        p_prev = pts3d[(i - 1) % n_pts] if closed else pts3d[max(0, i - 1)]
        p_next = pts3d[(i + 1) % n_pts] if closed else pts3d[min(n_pts - 1, i + 1)]
        tang = p_next - p_prev
        if tang.length < 1e-8:
            tang = Vector((1.0, 0.0, 0.0))
        else:
            tang.normalize()

        n = norms3d[i].normalized()
        lat = n.cross(tang)
        if lat.length < 1e-8:
            lat = Vector((0.0, 0.0, 1.0))
        else:
            lat.normalize()
        out = tang.cross(lat).normalized()
        if out.dot(n) < 0.0:
            out = -out
            lat = -lat

        w = width_fn(t) if width_fn else half_width
        h = height_fn(t) if height_fn else height
        bf = bevel_frac

        profile = [
            (-w, -embed),
            (-w, h * (1.0 - bf)),
            (-w * (1.0 - bf), h),
            (+w * (1.0 - bf), h),
            (+w, h * (1.0 - bf)),
            (+w, -embed),
        ]
        rings.append([bm.verts.new(pts3d[i] + lat * lp + out * op) for (lp, op) in profile])

    n_seg = n_pts if closed else n_pts - 1
    for i in range(n_seg):
        r0 = rings[i]
        r1 = rings[(i + 1) % n_pts]
        u0 = (arc_u[i] * uv_u_scale) if uv_u_scale > 0 else (arc_u[i] / total_len)
        u1 = ((arc_u[i + 1] if i + 1 < n_pts else total_len) * uv_u_scale) if uv_u_scale > 0 else (
            (arc_u[i + 1] if i + 1 < n_pts else total_len) / total_len
        )
        for k in range(6):
            k2 = (k + 1) % 6
            try:
                f = bm.faces.new((r0[k], r1[k], r1[k2], r0[k2]))
                f.material_index = mat_index
                f.smooth = (k == 2)
                va = v_coords[k] * uv_v_span
                vb = v_coords[k2] * uv_v_span
                f.loops[0][uv_layer].uv = (u0, va)
                f.loops[1][uv_layer].uv = (u1, va)
                f.loops[2][uv_layer].uv = (u1, vb)
                f.loops[3][uv_layer].uv = (u0, vb)
            except ValueError:
                pass

    if not closed:
        _cap_ring(bm, uv_layer, rings[0], mat_index=mat_index, reverse=True)
        _cap_ring(bm, uv_layer, rings[-1], mat_index=mat_index, reverse=False)


def add_bronze_rivet(
    bm: bmesh.types.BMesh,
    pos: Vector,
    out_normal: Vector,
    radius: float = 0.0042,
    height: float = 0.0032,
    mat_index: int = 0,
):
    n = out_normal.normalized()
    ref = Vector((0.0, 0.0, 1.0)) if abs(n.z) < 0.92 else Vector((1.0, 0.0, 0.0))
    tx = ref.cross(n).normalized()
    ty = n.cross(tx).normalized()
    uv_layer = bm.loops.layers.uv.verify()

    n_seg = 10
    r_base = [
        bm.verts.new(pos - n * 0.0012 + (tx * math.cos(2 * math.pi * i / n_seg) + ty * math.sin(2 * math.pi * i / n_seg)) * radius)
        for i in range(n_seg)
    ]
    r_mid = [
        bm.verts.new(pos + n * (height * 0.55) + (tx * math.cos(2 * math.pi * i / n_seg) + ty * math.sin(2 * math.pi * i / n_seg)) * (radius * 0.72))
        for i in range(n_seg)
    ]
    v_top = bm.verts.new(pos + n * height)

    for i in range(n_seg):
        i2 = (i + 1) % n_seg
        try:
            f1 = bm.faces.new((r_base[i], r_base[i2], r_mid[i2], r_mid[i]))
            f1.material_index = mat_index
            f1.smooth = True
            for lp in f1.loops:
                lp[uv_layer].uv = (0.5, 0.5)
            f2 = bm.faces.new((r_mid[i], r_mid[i2], v_top))
            f2.material_index = mat_index
            f2.smooth = True
            for lp in f2.loops:
                lp[uv_layer].uv = (0.5, 0.5)
        except ValueError:
            pass


def add_rectangular_buckle(
    bm: bmesh.types.BMesh,
    center: Vector,
    out_normal: Vector,
    tangent_axis: Vector,
    half_len: float = 0.011,
    half_width: float = 0.014,
    bar_radius: float = 0.0024,
    mat_index: int = 0,
):
    """Build a crisp forged bronze rectangular strap buckle seated at `center`."""
    n = out_normal.normalized()
    t = (tangent_axis - n * tangent_axis.dot(n)).normalized()
    b = n.cross(t).normalized()
    corners = [
        center - t * half_len - b * half_width,
        center + t * half_len - b * half_width,
        center + t * half_len + b * half_width,
        center - t * half_len + b * half_width,
    ]
    frame_pts, frame_nrms = [], []
    for ci in range(4):
        c0 = corners[ci]
        c1 = corners[(ci + 1) % 4]
        for k in range(3):
            u = k / 3.0
            frame_pts.append(c0 * (1.0 - u) + c1 * u + n * 0.0015)
            frame_nrms.append(n)
    sweep_beveled_bar_3d(
        bm, frame_pts, frame_nrms,
        half_width=bar_radius, height=bar_radius * 1.15, embed=bar_radius * 0.5,
        bevel_frac=0.22, closed=True, mat_index=mat_index, uv_u_scale=10.0,
    )
    pin_pts = [center - t * (half_len * 0.7) + n * 0.0032, center + t * (half_len * 0.9) + n * 0.0032]
    sweep_beveled_bar_3d(
        bm, pin_pts, [n, n],
        half_width=bar_radius * 0.65, height=bar_radius * 0.85, embed=bar_radius * 0.3,
        bevel_frac=0.25, closed=False, mat_index=mat_index, uv_u_scale=10.0,
    )


def build_quad_patch_3d(
    bm: bmesh.types.BMesh,
    uv_layer,
    pts_grid,
    norms_grid,
    uv_scale: tuple = (3.5, 3.5),
    mat_index: int = 0,
):
    nu = len(pts_grid)
    nv = len(pts_grid[0])
    vgrid = [[bm.verts.new(pts_grid[iu][iv]) for iv in range(nv)] for iu in range(nu)]
    for iu in range(nu - 1):
        for iv in range(nv - 1):
            try:
                f = bm.faces.new((vgrid[iu][iv], vgrid[iu + 1][iv], vgrid[iu + 1][iv + 1], vgrid[iu][iv + 1]))
                if f.normal.dot(norms_grid[iu][iv]) < 0.0:
                    f.normal_flip()
                f.smooth = True
                f.material_index = mat_index
                u0, u1 = (iu / (nu - 1)) * uv_scale[0], ((iu + 1) / (nu - 1)) * uv_scale[0]
                v0, v1 = (iv / (nv - 1)) * uv_scale[1], ((iv + 1) / (nv - 1)) * uv_scale[1]
                f.loops[0][uv_layer].uv = (u0, v0)
                f.loops[1][uv_layer].uv = (u1, v0)
                f.loops[2][uv_layer].uv = (u1, v1)
                f.loops[3][uv_layer].uv = (u0, v1)
            except ValueError:
                pass
    return vgrid


def finalize_mesh_object(
    name: str,
    bm: bmesh.types.BMesh,
    materials: list,
    collection,
    solidify_thickness: float = 0.0,
    solidify_offset: float = -1.0,
    mat_offset: int = 0,
):
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new(f"{name}_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new(name, mesh)
    for m in materials:
        obj.data.materials.append(m)
    collection.objects.link(obj)

    if solidify_thickness > 0.0:
        sol = obj.modifiers.new("Solidify", "SOLIDIFY")
        sol.thickness = solidify_thickness
        sol.offset = solidify_offset
        sol.use_rim = True
        sol.material_offset = mat_offset
        sol.material_offset_rim = 0
        bpy.ops.object.select_all(action="DESELECT")
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj
        bpy.ops.object.modifier_apply(modifier=sol.name)

    return obj


def bind_armour_to_rig(
    obj,
    rig_obj,
    body_obj=None,
    rigid_bone: str = None,
    weight_override_bones: dict = None,
    allowed_weight_prefixes: tuple = None,
):
    obj.parent = rig_obj
    obj.matrix_parent_inverse = rig_obj.matrix_world.inverted()

    if rigid_bone is not None:
        vg = obj.vertex_groups.new(name=rigid_bone)
        vg.add(list(range(len(obj.data.vertices))), 1.0, "REPLACE")
    elif weight_override_bones is not None:
        for bname, w in weight_override_bones.items():
            vg = obj.vertex_groups.new(name=bname)
            vg.add(list(range(len(obj.data.vertices))), w, "REPLACE")
    elif body_obj is not None:
        for src_vg in body_obj.vertex_groups:
            if src_vg.name not in obj.vertex_groups:
                obj.vertex_groups.new(name=src_vg.name)
        dt = obj.modifiers.new("TransferWeights", "DATA_TRANSFER")
        dt.object = body_obj
        dt.use_vert_data = True
        dt.data_types_verts = {"VGROUP_WEIGHTS"}
        dt.vert_mapping = "POLYINTERP_NEAREST"
        bpy.ops.object.select_all(action="DESELECT")
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj
        bpy.ops.object.datalayout_transfer(modifier=dt.name)
        bpy.ops.object.modifier_apply(modifier=dt.name)
        if allowed_weight_prefixes is not None:
            for vg in list(obj.vertex_groups):
                if not any(vg.name.startswith(p) for p in allowed_weight_prefixes):
                    obj.vertex_groups.remove(vg)
            for v in obj.data.vertices:
                tot = sum(g.weight for g in v.groups)
                if tot > 1e-6:
                    for g in v.groups:
                        g.weight /= tot
                else:
                    vg_fb = obj.vertex_groups.get("spine_03") or (obj.vertex_groups[0] if len(obj.vertex_groups) else None)
                    if vg_fb is not None:
                        vg_fb.add([v.index], 1.0, "REPLACE")

    arm = obj.modifiers.new("Armature", "ARMATURE")
    arm.object = rig_obj
    return obj
