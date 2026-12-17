#!/usr/bin/env python3
"""
Stage C3.1B — Precision Blender 4.2 Hard-Surface & Organic Geometry Builders (v2 — Clean Edge-Loop Topology).
"""

import math
import bpy
import bmesh
from mathutils import Vector

from helmet_surface import (
    Z_CROWN,
    Z_DOME_BASE,
    eval_shell_point,
    eval_shell_normal,
    eval_shell_frame,
    lower_rim_z,
    eye_contour_points,
    forehead_diadem_z,
    upper_crown_rib_curve,
)


def _link_object(obj, collection):
    collection.objects.link(obj)
    return obj


def _cap_ring_as_tris(bm, uv_layer, ring, mat_index: int = 0, reverse: bool = False):
    center = sum((v.co for v in ring), Vector((0.0, 0.0, 0.0))) / len(ring)
    cv = bm.verts.new(center)
    n = len(ring)
    for k in range(n):
        v0 = ring[k]
        v1 = ring[(k + 1) % n]
        tri = (v1, v0, cv) if reverse else (v0, v1, cv)
        try:
            f = bm.faces.new(tri)
            f.material_index = mat_index
            f.smooth = False
            f.loops[0][uv_layer].uv = (0.25, 0.25)
            f.loops[1][uv_layer].uv = (0.75, 0.25)
            f.loops[2][uv_layer].uv = (0.50, 0.75)
        except ValueError:
            pass


def _sweep_beveled_bar(
    bm: bmesh.types.BMesh,
    curve_az_z: list,
    half_width: float = 0.0028,
    height: float = 0.0034,
    embed: float = 0.0014,
    bevel_frac: float = 0.30,
    closed: bool = False,
    mat_index: int = 0,
    uv_v_span: float = 1.0,
    uv_u_scale: float = 8.0,
    width_fn=None,
    height_fn=None,
):
    n_pts = len(curve_az_z)
    if n_pts < 2:
        return

    pts3d = []
    norms = []
    for az, z in curve_az_z:
        pts3d.append(eval_shell_point(az, z, 0.0))
        norms.append(eval_shell_normal(az, z))

    arc_u = [0.0]
    for i in range(1, n_pts):
        arc_u.append(arc_u[-1] + (pts3d[i] - pts3d[i - 1]).length)
    total_len = max(1e-5, arc_u[-1])

    uv_layer = bm.loops.layers.uv.verify()
    rings = []
    v_coords = [0.0, 0.14, 0.22, 0.78, 0.86, 1.0]

    for i in range(n_pts):
        t = i / max(1, n_pts - 1)
        if closed:
            p_prev = pts3d[(i - 1) % n_pts]
            p_next = pts3d[(i + 1) % n_pts]
        else:
            p_prev = pts3d[max(0, i - 1)]
            p_next = pts3d[min(n_pts - 1, i + 1)]

        tang = p_next - p_prev
        if tang.length < 1e-8:
            tang = Vector((1.0, 0.0, 0.0))
        else:
            tang.normalize()

        n = norms[i]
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
        ring = [bm.verts.new(pts3d[i] + lat * lp + out * op) for (lp, op) in profile]
        rings.append(ring)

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
        _cap_ring_as_tris(bm, uv_layer, rings[0], mat_index=mat_index, reverse=True)
        _cap_ring_as_tris(bm, uv_layer, rings[-1], mat_index=mat_index, reverse=False)


# ---------------------------------------------------------------------------
# 1. Precision Boundary-Aligned All-Quad Corinthian Obsidian Shell
# ---------------------------------------------------------------------------

def _upper_eye_z(deg: float) -> float:
    t = max(0.0, min(1.0, (deg - 7.8) / (48.0 - 7.8)))
    mt = 1.0 - t
    return (mt**3) * 0.016 + 3 * (mt**2) * t * 0.033 + 3 * mt * (t**2) * 0.030 + (t**3) * 0.004


def _lower_eye_z(deg: float) -> float:
    t = max(0.0, min(1.0, (48.0 - deg) / (48.0 - 21.5)))
    mt = 1.0 - t
    return (mt**3) * 0.004 + 3 * (mt**2) * t * (-0.015) + 3 * mt * (t**2) * (-0.024) + (t**3) * (-0.025)


def _nose_bottom_z(deg: float) -> float:
    t = max(0.0, min(1.0, deg / 8.2))
    return -0.056 + 0.014 * (t ** 1.45)


def _shell_uv(co: Vector):
    ang = math.atan2(co.x, -co.y)
    u = (ang / (2.0 * math.pi) + 0.5) * 2.4
    v = (co.z + 0.15) * 4.2
    return (u, v)


def _add_parametric_quad_patch(bm, uv_layer, grid_az_z):
    nu = len(grid_az_z)
    nv = len(grid_az_z[0])
    vgrid = [[bm.verts.new(eval_shell_point(az, z, 0.0)) for (az, z) in row] for row in grid_az_z]

    for iu in range(nu - 1):
        for iv in range(nv - 1):
            v00 = vgrid[iu][iv]
            v10 = vgrid[iu + 1][iv]
            v11 = vgrid[iu + 1][iv + 1]
            v01 = vgrid[iu][iv + 1]
            try:
                f = bm.faces.new((v00, v10, v11, v01))
                az_c, z_c = grid_az_z[iu][iv]
                n_ref = eval_shell_normal(az_c, z_c)
                if f.normal.dot(n_ref) < 0.0:
                    f.normal_flip()
                f.smooth = True
                f.material_index = 0
                for loop in f.loops:
                    loop[uv_layer].uv = _shell_uv(loop.vert.co)
            except ValueError:
                pass
    return vgrid


def build_obsidian_shell(collection, mat_obsidian, mat_leather):
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.verify()

    # Exact shared azimuth stations (deg) used BOTH by Dome (Patch 1) AND Lower Front/Brow/Temple/Nape (Patches 2,3,5)
    # -> 100% matching vertices along forehead_diadem_z(az) => ZERO T-junctions or seam cracks!
    degs_nose = [7.8 * (i / 5) for i in range(6)]                                    # 0.0 .. 7.8
    degs_brow = [7.8 + (48.0 - 7.8) * (i / 18) for i in range(1, 19)]               # .. 48.0
    degs_side = [48.0 + (76.0 - 48.0) * (i / 12) for i in range(1, 13)]             # .. 76.0
    degs_ear = [76.0 + (112.0 - 76.0) * (i / 20) for i in range(1, 21)]             # .. 112.0
    degs_nape = [112.0 + (180.0 - 112.0) * (i / 22) for i in range(1, 23)]          # .. 180.0

    all_degs = degs_nose + degs_brow + degs_side + degs_ear + degs_nape
    n_nv = 14  # Shared vertical division count at the deg=48 seam between Cheek (Patch 4) and Temple (Patch 5)!

    for side in (-1, 1):
        # Patch 1: Upper Cranium Dome sharing EXACT `all_degs` stations along forehead_diadem_z!
        n_dome_z = 12
        dome_grid = []
        for deg in all_degs:
            az = side * math.radians(deg)
            z0 = forehead_diadem_z(math.radians(deg))
            z1 = Z_CROWN - 0.0025
            row = [(az, z0 + (z1 - z0) * math.sin((iz / n_dome_z) * math.pi * 0.5)) for iz in range(n_dome_z + 1)]
            dome_grid.append(row)
        dome_v = _add_parametric_quad_patch(bm, uv_layer, dome_grid)

        crown_v = bm.verts.new(Vector((0.0, 0.0, Z_CROWN)))
        for ia in range(len(all_degs) - 1):
            v0 = dome_v[ia][-1]
            v1 = dome_v[ia + 1][-1]
            try:
                f = bm.faces.new((v0, v1, crown_v))
                if f.normal.z < 0.0:
                    f.normal_flip()
                f.smooth = True
                f.material_index = 0
                for loop in f.loops:
                    co = loop.vert.co
                    loop[uv_layer].uv = (co.x * 4.5 + 0.5, co.y * 4.5 + 0.5)
            except ValueError:
                pass

        # Patch 2: Central Forehead & Tapered Nose Guard (deg 0 .. 7.8)
        nose_grid = []
        for deg in degs_nose:
            z_bot = _nose_bottom_z(deg)
            z_top = forehead_diadem_z(math.radians(deg))
            nose_grid.append([(side * math.radians(deg), z_bot + (z_top - z_bot) * (iv / 16)) for iv in range(17)])
        _add_parametric_quad_patch(bm, uv_layer, nose_grid)

        # Patch 3: Upper Brow & Forehead Diamond (deg 7.8 .. 48.0)
        brow_degs = [degs_nose[-1]] + degs_brow
        brow_grid = []
        for deg in brow_degs:
            z_bot = _upper_eye_z(deg)
            z_top = forehead_diadem_z(math.radians(deg))
            brow_grid.append([(side * math.radians(deg), z_bot + (z_top - z_bot) * (iv / 10)) for iv in range(11)])
        _add_parametric_quad_patch(bm, uv_layer, brow_grid)

        # Patch 4: Cheek Guard (21.8..26.6 -> 48.0), sharing `n_nv` stations at deg=48.0!
        # Note: at deg=48.0, lower_eye_z(48) == upper_eye_z(48) == 0.004, and forehead_diadem_z(48) = 0.0486.
        # Patch 4 meets Patch 5 along deg=48.0 from lower_rim_z(48) up to 0.004, while Patch 3 meets Patch 5 from 0.004 to diadem!
        n_cu = 16
        cheek_grid = []
        for iu in range(n_cu + 1):
            u = iu / n_cu
            row = []
            for iv in range(n_nv + 1):
                v = iv / n_nv
                deg_front = 26.6 * (1.0 - v) + 21.8 * v
                deg = deg_front * (1.0 - u) + 48.0 * u
                z_bot = lower_rim_z(math.radians(deg))
                z_top = _lower_eye_z(max(21.8, deg))
                row.append((side * math.radians(deg), z_bot + (z_top - z_bot) * v))
            cheek_grid.append(row)
        _add_parametric_quad_patch(bm, uv_layer, cheek_grid)

        # Patch 5: Outer Temple, Ear Cutout Arch & Flared Rear Nape (deg 48 .. 180)
        # Split vertically at deg=48 into lower (matching Patch 4: n_nv) + upper (matching Patch 3: 10) for ZERO T-junctions!
        rear_degs = [48.0] + degs_side + degs_ear + degs_nape
        rear_low_grid = []
        rear_high_grid = []
        for deg in rear_degs:
            az = side * math.radians(deg)
            z_bot = lower_rim_z(math.radians(deg))
            z_top = forehead_diadem_z(math.radians(deg))
            # Split height smoothly at outer eye corner z=0.004 -> rising slightly toward ear/nape
            t_mid = max(0.0, min(1.0, (deg - 48.0) / 132.0))
            z_mid = 0.004 * (1.0 - t_mid) + (0.55 * z_bot + 0.45 * z_top) * t_mid
            rear_low_grid.append([(az, z_bot + (z_mid - z_bot) * (iv / n_nv)) for iv in range(n_nv + 1)])
            rear_high_grid.append([(az, z_mid + (z_top - z_mid) * (iv / 10)) for iv in range(11)])
        _add_parametric_quad_patch(bm, uv_layer, rear_low_grid)
        _add_parametric_quad_patch(bm, uv_layer, rear_high_grid)

    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)

    # Ensure every single face normal points OUTWARD before Solidify offset=-1.0!
    for f in bm.faces:
        c = f.calc_center_median()
        az_c = math.atan2(c.x, -c.y)
        n_ref = eval_shell_normal(az_c, min(Z_CROWN - 0.002, c.z))
        if f.normal.dot(n_ref) < 0.0:
            f.normal_flip()

    mesh = bpy.data.meshes.new("Helmet_ObsidianShell_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new("Helmet_ObsidianShell", mesh)
    obj.data.materials.append(mat_obsidian)  # slot 0: outer forged hammered obsidian steel
    obj.data.materials.append(mat_leather)   # slot 1: inner dark matte leather lining
    _link_object(obj, collection)

    sol = obj.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.0045
    sol.offset = -1.0
    sol.use_rim = True
    sol.material_offset = 1
    sol.material_offset_rim = 0

    return obj


# ---------------------------------------------------------------------------
# 2. Precision 3D Antique-Bronze Trim, Engraved Brow Filigree & Spiral Volutes
# ---------------------------------------------------------------------------

def _build_spiral_volute_curl(bm: bmesh.types.BMesh, side: int, mat_index: int = 0):
    # Starts directly out of the tapered outer tip of the brow filigree plate (az=48.0, z=0.0088)
    # and winds smoothly into a crisp 1.4-turn antique-bronze curl on the temple!
    az_c = side * math.radians(53.2)
    z_c = 0.0165
    n_pts = 32
    pts = [(side * math.radians(47.2), 0.0088)]
    for i in range(n_pts):
        t = i / (n_pts - 1)
        ang = math.radians(-135.0) + t * math.radians(470.0)
        rad = 0.0094 * (1.0 - 0.78 * (t ** 0.85))
        d_az = side * (rad * math.cos(ang)) / 0.112
        d_z = rad * math.sin(ang)
        pts.append((az_c + d_az, z_c + d_z))

    _sweep_beveled_bar(
        bm,
        pts,
        half_width=0.0020,
        height=0.0037,
        embed=0.0015,
        bevel_frac=0.35,
        closed=False,
        mat_index=mat_index,
        uv_u_scale=12.0,
        width_fn=lambda t: 0.0023 * (1.0 - 0.44 * t),
        height_fn=lambda t: 0.0038 * (1.0 - 0.25 * t),
    )


def build_bronze_trim_assembly(collection, mat_bronze, mat_filigree):
    bm = bmesh.new()

    # Forehead Pointed Diadem (`^`) + Horizontal Temple/Rear Girdle Band
    diadem_pts = [(math.radians(i * (180.0 / 64.0)), forehead_diadem_z(abs(math.radians(i * (180.0 / 64.0))))) for i in range(-64, 64)]
    _sweep_beveled_bar(
        bm,
        diadem_pts,
        half_width=0.0034,
        height=0.0040,
        embed=0.0018,
        bevel_frac=0.22,
        closed=True,
        mat_index=0,
        uv_u_scale=6.0,
    )

    # Upper Crown Framing Ribs (anchored smoothly into forehead diadem & rear girdle!)
    for side in (-1, 1):
        rib_pts = upper_crown_rib_curve(side=side, n_pts=40)
        _sweep_beveled_bar(
            bm,
            rib_pts,
            half_width=0.0028,
            height=0.0038,
            embed=0.0016,
            bevel_frac=0.22,
            closed=False,
            mat_index=0,
            uv_u_scale=7.0,
        )

    # Wide Engraved Olympian Filigree Brow Plates + Lower Eye Rim + 3D Volutes
    for side in (-1, 1):
        upper_eye, lower_eye = eye_contour_points(side=side, n_upper=24, n_lower=20)
        brow_plate_pts = [(az, z + 0.0048) for (az, z) in upper_eye]
        _sweep_beveled_bar(
            bm,
            brow_plate_pts,
            half_width=0.0056,
            height=0.0041,
            embed=0.0018,
            bevel_frac=0.18,
            closed=False,
            mat_index=1,
            uv_v_span=1.0,
            uv_u_scale=-1.0,
            # Tapers smoothly at outer end (t->1) to flow cleanly into the spiral volute stem!
            width_fn=lambda t: 0.0056 * (0.90 + 0.18 * math.sin(t * math.pi) - 0.36 * (t ** 3)),
        )

        _sweep_beveled_bar(
            bm,
            lower_eye,
            half_width=0.0030,
            height=0.0037,
            embed=0.0018,
            bevel_frac=0.22,
            closed=False,
            mat_index=0,
            uv_u_scale=8.0,
        )

        _build_spiral_volute_curl(bm, side=side, mat_index=0)

    # Nose Guard Continuous Perimeter Trim
    nose_pts = []
    for i in range(10):
        t = i / 9.0
        nose_pts.append((-math.radians(7.8), 0.017 * (1.0 - t) + (-0.043) * t))
    nose_pts.append((-math.radians(3.6), -0.0515))
    nose_pts.append((0.0, -0.0565))
    nose_pts.append((math.radians(3.6), -0.0515))
    for i in range(10):
        t = i / 9.0
        nose_pts.append((math.radians(7.8), -0.043 * (1.0 - t) + 0.017 * t))
    _sweep_beveled_bar(
        bm,
        nose_pts,
        half_width=0.0029,
        height=0.0040,
        embed=0.0020,
        bevel_frac=0.22,
        closed=False,
        mat_index=0,
        uv_u_scale=8.0,
    )

    # Cheek Guards + Ear Arches + Flared Rear Neck Skirt Perimeter Rim + Inner Cheek Contour & Spur
    for side in (-1, 1):
        side_pts = []
        for i in range(14):
            t = i / 13.0
            z = -0.025 + (-0.141 - (-0.025)) * t
            az_d = 21.8 + 4.8 * t
            side_pts.append((side * math.radians(az_d), z))
        for i in range(1, 64):
            t = i / 63.0
            deg = 26.6 + (180.0 - 26.6) * t
            side_pts.append((side * math.radians(deg), lower_rim_z(math.radians(deg))))
        _sweep_beveled_bar(
            bm,
            side_pts,
            half_width=0.0033,
            height=0.0041,
            embed=0.0022,
            bevel_frac=0.22,
            closed=False,
            mat_index=0,
            uv_u_scale=6.5,
        )

        # Secondary inner cheek guard contour (cleanly offset inside outer rim, never crossing!)
        inner_cheek = []
        for i in range(12):
            t = i / 11.0
            z = -0.122 + 0.088 * t
            az_d = 32.8 - 3.6 * t
            inner_cheek.append((side * math.radians(az_d), z))
        for i in range(1, 18):
            t = i / 17.0
            az_d = 29.2 + 46.5 * t
            z = -0.034 + 0.038 * math.sin(t * math.pi * 0.60) - 0.014 * (t ** 2)
            inner_cheek.append((side * math.radians(az_d), z))
        _sweep_beveled_bar(
            bm,
            inner_cheek,
            half_width=0.0023,
            height=0.0034,
            embed=0.0015,
            bevel_frac=0.20,
            closed=False,
            mat_index=0,
            uv_u_scale=8.0,
        )

        # Crisp sharp downward triangular cheekbone spur dart emerging cleanly from inner cheek corner!
        spur_pts = [
            (side * math.radians(29.2), -0.034),
            (side * math.radians(33.0), -0.050),
        ]
        _sweep_beveled_bar(
            bm,
            spur_pts,
            half_width=0.0021,
            height=0.0032,
            embed=0.0015,
            bevel_frac=0.30,
            closed=False,
            mat_index=0,
            width_fn=lambda t: 0.0024 * (1.0 - 0.92 * t),
            height_fn=lambda t: 0.0032 * (1.0 - 0.55 * t),
        )

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new("Helmet_BronzeTrim_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new("Helmet_BronzeTrim", mesh)
    obj.data.materials.append(mat_bronze)
    obj.data.materials.append(mat_filigree)
    _link_object(obj, collection)
    return obj


# ---------------------------------------------------------------------------
# 3. Precision 3D Forehead Double V-Chevron Rank 3 Insignia
# ---------------------------------------------------------------------------

def build_double_chevron(collection, mat_bronze):
    bm = bmesh.new()

    chevrons = [
        (0.055, 12.6, 0.025, 0.0031, 0.0052),
        (0.036, 12.2, 0.024, 0.0031, 0.0052),
    ]

    for z_tip, span_deg, rise_z, hw, h in chevrons:
        pts = []
        n_arm = 7
        for i in range(n_arm):
            t = 1.0 - i / n_arm
            pts.append((-math.radians(span_deg * t), z_tip + rise_z * t))
        pts.append((0.0, z_tip))
        for i in range(1, n_arm + 1):
            t = i / n_arm
            pts.append((math.radians(span_deg * t), z_tip + rise_z * t))

        _sweep_beveled_bar(
            bm,
            pts,
            half_width=hw,
            height=h,
            embed=0.0018,
            bevel_frac=0.16,
            closed=False,
            mat_index=0,
            uv_u_scale=10.0,
        )

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new("Helmet_DoubleChevron_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new("Helmet_DoubleChevron", mesh)
    obj.data.materials.append(mat_bronze)
    _link_object(obj, collection)
    return obj


# ---------------------------------------------------------------------------
# 4. Sculpted 3D Temple Olive Laurel Branches (26 Individual Cupped Leaves + Midribs)
# ---------------------------------------------------------------------------

def _add_sculpted_olive_leaf(
    bm: bmesh.types.BMesh,
    base_pos: Vector,
    leaf_dir: Vector,
    out_normal: Vector,
    length: float = 0.022,
    max_width: float = 0.0050,
    thickness: float = 0.0024,
):
    d_fwd = leaf_dir.normalized()
    n_out = out_normal.normalized()
    d_lat = n_out.cross(d_fwd).normalized()
    n_out = d_fwd.cross(d_lat).normalized()

    uv_layer = bm.loops.layers.uv.verify()

    # 8 smooth lengthwise stations for organic curved olive leaves (zero low-poly faceting!)
    stations = [
        (0.00, 0.14, -0.0002, 0.45),
        (0.14, 0.48,  0.0005, 0.80),
        (0.30, 0.82,  0.0012, 0.96),
        (0.48, 1.00,  0.0017, 1.00),
        (0.65, 0.94,  0.0019, 0.92),
        (0.80, 0.68,  0.0016, 0.72),
        (0.92, 0.34,  0.0010, 0.42),
    ]

    rings = []
    for t, wf, lift, rf in stations:
        w = max_width * wf
        h_mid = thickness * rf
        h_edge = thickness * 0.25 * rf
        c = base_pos + d_fwd * (length * t) + n_out * lift
        # 8-vertex smooth curved blade cross-section with gentle central midrib swell
        ring = [
            bm.verts.new(c + n_out * (h_mid * 1.10)),                      # 0: top midrib crest
            bm.verts.new(c + d_lat * (w * 0.52) + n_out * (h_mid * 0.68)), # 1: upper-right blade
            bm.verts.new(c + d_lat * w + n_out * (h_edge * 0.65)),         # 2: right edge
            bm.verts.new(c + d_lat * (w * 0.72) - n_out * (h_edge * 0.45)),# 3: lower-right underside
            bm.verts.new(c - n_out * (h_mid * 0.42)),                      # 4: bottom keel
            bm.verts.new(c - d_lat * (w * 0.72) - n_out * (h_edge * 0.45)),# 5: lower-left underside
            bm.verts.new(c - d_lat * w + n_out * (h_edge * 0.65)),         # 6: left edge
            bm.verts.new(c - d_lat * (w * 0.52) + n_out * (h_mid * 0.68)), # 7: upper-left blade
        ]
        rings.append((t, ring))

    tip_v = bm.verts.new(base_pos + d_fwd * length + n_out * 0.0005)
    base_v = bm.verts.new(base_pos - d_fwd * 0.0022 - n_out * 0.0008)

    n_k = 8
    for idx in range(len(rings) - 1):
        t0, r0 = rings[idx]
        t1, r1 = rings[idx + 1]
        for k in range(n_k):
            k2 = (k + 1) % n_k
            try:
                f = bm.faces.new((r0[k], r1[k], r1[k2], r0[k2]))
                f.material_index = 0
                f.smooth = True
                f.loops[0][uv_layer].uv = (t0, k / n_k)
                f.loops[1][uv_layer].uv = (t1, k / n_k)
                f.loops[2][uv_layer].uv = (t1, (k + 1) / n_k)
                f.loops[3][uv_layer].uv = (t0, (k + 1) / n_k)
            except ValueError:
                pass

    _, r_last = rings[-1]
    _, r_first = rings[0]
    for k in range(n_k):
        k2 = (k + 1) % n_k
        try:
            ft = bm.faces.new((r_last[k], tip_v, r_last[k2]))
            ft.smooth = True
            ft.loops[0][uv_layer].uv = (0.92, k / n_k)
            ft.loops[1][uv_layer].uv = (1.00, 0.5)
            ft.loops[2][uv_layer].uv = (0.92, (k + 1) / n_k)

            fb = bm.faces.new((r_first[k2], base_v, r_first[k]))
            fb.smooth = True
            fb.loops[0][uv_layer].uv = (0.05, (k + 1) / n_k)
            fb.loops[1][uv_layer].uv = (0.00, 0.5)
            fb.loops[2][uv_layer].uv = (0.05, k / n_k)
        except ValueError:
            pass


def build_laurel_branches(collection, mat_bronze):
    bm = bmesh.new()

    for side in (-1, 1):
        n_stem = 28
        stem_az_z = []
        for i in range(n_stem):
            t = i / (n_stem - 1)
            az_d = 122.0 - 72.0 * t
            # Centered cleanly inside the framed obsidian temple panel (never overlaps lower diadem!)
            z = 0.049 + 0.050 * (t ** 0.92) + 0.004 * math.sin(t * math.pi * 1.1)
            stem_az_z.append((side * math.radians(az_d), z))

        _sweep_beveled_bar(
            bm,
            stem_az_z,
            half_width=0.0017,
            height=0.0029,
            embed=0.0014,
            bevel_frac=0.35,
            closed=False,
            mat_index=0,
            uv_u_scale=10.0,
            width_fn=lambda t: 0.0020 * (1.0 - 0.52 * t),
            height_fn=lambda t: 0.0030 * (1.0 - 0.35 * t),
        )

        n_pairs = 6
        for p_idx in range(n_pairs):
            t_pair = 0.12 + 0.76 * (p_idx / (n_pairs - 1))
            size_env = 0.82 + 0.22 * math.sin((t_pair - 0.05) * math.pi)
            leaf_len = 0.0225 * size_env
            leaf_w = 0.0049 * size_env

            for branch_sgn in (+1.0, -1.0):
                t_loc = max(0.08, min(0.95, t_pair + (0.024 if branch_sgn > 0 else -0.020)))
                idx_f = t_loc * (n_stem - 1)
                i0 = min(n_stem - 2, int(idx_f))
                frac = idx_f - i0
                az0, z0 = stem_az_z[i0]
                az1, z1 = stem_az_z[i0 + 1]
                az_l = az0 * (1.0 - frac) + az1 * frac
                z_l = z0 * (1.0 - frac) + z1 * frac

                p_base, n_out, _, _ = eval_shell_frame(az_l, z_l)
                p_prev = eval_shell_point(*stem_az_z[max(0, i0)], 0.0)
                p_next = eval_shell_point(*stem_az_z[min(n_stem - 1, i0 + 1)], 0.0)
                stem_fwd = (p_next - p_prev).normalized()
                stem_fwd = (stem_fwd - n_out * stem_fwd.dot(n_out)).normalized()
                stem_lat = n_out.cross(stem_fwd).normalized()

                splay = math.radians(36.0 * branch_sgn)
                l_dir = (stem_fwd * math.cos(splay) + stem_lat * math.sin(splay)).normalized()
                p_mid_approx = p_base + l_dir * (leaf_len * 0.55)
                az_m = math.atan2(p_mid_approx.x, -p_mid_approx.y)
                p_mid_surf = eval_shell_point(az_m, p_mid_approx.z, 0.0022)
                l_dir = (p_mid_surf - (p_base + n_out * 0.0014)).normalized()

                _add_sculpted_olive_leaf(
                    bm,
                    base_pos=p_base + n_out * 0.0015,
                    leaf_dir=l_dir,
                    out_normal=n_out,
                    length=leaf_len,
                    max_width=leaf_w,
                    thickness=0.0023,
                )

        az_tip, z_tip = stem_az_z[-1]
        p_tip, n_tip, _, _ = eval_shell_frame(az_tip, z_tip)
        p_prev = eval_shell_point(*stem_az_z[-2], 0.0)
        tip_dir = (p_tip - p_prev).normalized()
        tip_dir = (tip_dir - n_tip * tip_dir.dot(n_tip)).normalized()
        _add_sculpted_olive_leaf(
            bm,
            base_pos=p_tip + n_tip * 0.0015,
            leaf_dir=tip_dir,
            out_normal=n_tip,
            length=0.0205,
            max_width=0.0044,
            thickness=0.0022,
        )

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new("Helmet_LaurelBranches_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new("Helmet_LaurelBranches", mesh)
    obj.data.materials.append(mat_bronze)
    _link_object(obj, collection)
    return obj


# ---------------------------------------------------------------------------
# 5. Architectural Bronze Crest Holder
# ---------------------------------------------------------------------------

def _crest_spine_sample(t: float):
    ang_start = math.radians(-38.0)
    ang_end = math.radians(84.0)
    ang = ang_start + (ang_end - ang_start) * t

    az = 0.0 if ang <= 0.0 else math.pi
    z_raw = Z_DOME_BASE + (Z_CROWN - Z_DOME_BASE) * math.cos(ang * 0.94)
    z_clamped = max(0.022, min(Z_CROWN - 0.0005, z_raw))
    p = eval_shell_point(az, z_clamped, 0.0)
    p.x = 0.0
    if abs(ang) < 0.06:
        p_f = eval_shell_point(0.0, Z_DOME_BASE + (Z_CROWN - Z_DOME_BASE) * math.cos(0.06 * 0.94), 0.0)
        p_b = eval_shell_point(math.pi, Z_DOME_BASE + (Z_CROWN - Z_DOME_BASE) * math.cos(0.06 * 0.94), 0.0)
        u_a = (ang + 0.06) / 0.12
        y_mid = p_f.y * (1.0 - u_a) + p_b.y * u_a
        z_mid = Z_CROWN - 0.0018 * ((ang / 0.06) ** 2)
        p = Vector((0.0, y_mid, z_mid))

    up = Vector((0.0, math.sin(ang * 0.92), math.cos(ang * 0.92))).normalized()
    tang = Vector((0.0, math.cos(ang * 0.92), -math.sin(ang * 0.92))).normalized()
    return p, up, tang


def build_crest_holder(collection, mat_bronze):
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.verify()

    n_seg = 44
    rings = []
    t_vals = []

    for i in range(n_seg):
        t = i / (n_seg - 1)
        t_vals.append(t)
        p, up, tang = _crest_spine_sample(t)

        if t < 0.095:
            prow_blend = 1.0 - max(0.0, (t - 0.075) / 0.020)
            hw_base = 0.0155 + 0.0038 * prow_blend
            hw_top = 0.0175 + 0.0042 * prow_blend
            h_box = 0.0320 + 0.0030 * prow_blend
        else:
            u = (t - 0.095) / 0.905
            hw_base = 0.0145 * (1.0 - 0.42 * (u ** 1.3))
            hw_top = 0.0155 * (1.0 - 0.44 * (u ** 1.3))
            h_box = 0.0315 * (1.0 - 0.56 * (u ** 1.25))

        lip_x = 0.0024
        recess_x = 0.0022
        rail_h = 0.0052
        embed = -0.0045

        prof = [
            (-hw_base - lip_x, embed),
            (-hw_base - lip_x, rail_h * 0.75),
            (-hw_base + recess_x, rail_h * 1.15),
            (-hw_top + recess_x, h_box - rail_h * 1.15),
            (-hw_top - lip_x, h_box - rail_h * 0.70),
            (-hw_top - lip_x, h_box - 0.0010),
            (-hw_top + 0.0012, h_box + 0.0012),
            (+hw_top - 0.0012, h_box + 0.0012),
            (+hw_top + lip_x, h_box - 0.0010),
            (+hw_top + lip_x, h_box - rail_h * 0.70),
            (+hw_top - recess_x, h_box - rail_h * 1.15),
            (+hw_base - recess_x, rail_h * 1.15),
            (+hw_base + lip_x, rail_h * 0.75),
            (+hw_base + lip_x, embed),
        ]
        rings.append([bm.verts.new(p + Vector((px, 0.0, 0.0)) + up * pz) for (px, pz) in prof])

    n_p = len(rings[0])
    for i in range(n_seg - 1):
        r0 = rings[i]
        r1 = rings[i + 1]
        u0 = t_vals[i] * 3.5
        u1 = t_vals[i + 1] * 3.5
        for k in range(n_p):
            k2 = (k + 1) % n_p
            try:
                f = bm.faces.new((r0[k], r0[k2], r1[k2], r1[k]))
                f.material_index = 0
                f.smooth = (k in (2, 10))
                f.loops[0][uv_layer].uv = (u0, k / n_p)
                f.loops[1][uv_layer].uv = (u0, (k + 1) / n_p)
                f.loops[2][uv_layer].uv = (u1, (k + 1) / n_p)
                f.loops[3][uv_layer].uv = (u1, k / n_p)
            except ValueError:
                pass

    _cap_ring_as_tris(bm, uv_layer, rings[0], mat_index=0, reverse=True)
    _cap_ring_as_tris(bm, uv_layer, rings[-1], mat_index=0, reverse=False)

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new("Helmet_CrestHolder_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new("Helmet_CrestHolder", mesh)
    obj.data.materials.append(mat_bronze)
    _link_object(obj, collection)
    return obj


# ---------------------------------------------------------------------------
# 6. Mobile-Optimized Layered Alpha-Masked Hair-Card Horsehair Plume
# ---------------------------------------------------------------------------

def _plume_height(t: float) -> float:
    return 0.084 + 0.011 * math.sin(t * math.pi * 0.88) - 0.035 * (t ** 1.45)


def _plume_holder_top_z(t: float) -> float:
    if t < 0.095:
        return 0.029
    u = (t - 0.095) / 0.905
    return 0.028 * (1.0 - 0.56 * (u ** 1.25))


def build_horsehair_crest(collection, mat_horsehair):
    bm = bmesh.new()
    uv_layer = bm.loops.layers.uv.verify()

    def _add_longitudinal_card(
        x_root: float,
        splay_deg: float,
        len_scale: float,
        u_offset: float,
        u_repeat: float = 2.6,
        n_u: int = 38,
        n_v: int = 6,
    ):
        splay_rad = math.radians(splay_deg)
        verts = []
        for iu in range(n_u):
            t = iu / (n_u - 1)
            p_base, up, tang = _crest_spine_sample(t)
            h_root = _plume_holder_top_z(t)
            h_plume = _plume_height(t) * len_scale

            fan_tilt = math.radians(-14.0 * ((1.0 - t) ** 1.8) + 12.0 * (t ** 1.7))
            up_tilted = (up * math.cos(fan_tilt) + tang * math.sin(fan_tilt)).normalized()

            tail_taper = 1.0 - 0.28 * (t ** 1.5)
            col = []
            for iv in range(n_v):
                v = iv / (n_v - 1)
                curve_x = (x_root * tail_taper) * (1.0 - 0.15 * v) + math.sin(splay_rad * tail_taper) * (h_plume * (v ** 1.22))
                pos = (
                    p_base
                    + up * h_root
                    + up_tilted * (h_plume * v * math.cos(splay_rad * tail_taper))
                    + Vector((curve_x, 0.0, 0.0))
                )
                col.append(bm.verts.new(pos))
            verts.append((t, col))

        for iu in range(n_u - 1):
            t0, c0 = verts[iu]
            t1, c1 = verts[iu + 1]
            u0 = t0 * u_repeat + u_offset
            u1 = t1 * u_repeat + u_offset
            for iv in range(n_v - 1):
                v0 = iv / (n_v - 1)
                v1 = (iv + 1) / (n_v - 1)
                try:
                    f = bm.faces.new((c0[iv], c1[iv], c1[iv + 1], c0[iv + 1]))
                    f.smooth = True
                    f.material_index = 0
                    f.loops[0][uv_layer].uv = (u0, v0)
                    f.loops[1][uv_layer].uv = (u1, v0)
                    f.loops[2][uv_layer].uv = (u1, v1)
                    f.loops[3][uv_layer].uv = (u0, v1)
                except ValueError:
                    pass

    # 1) Central core + 5 tighter fan-splayed flank pairs (matches seamless dark feathered horsehair!)
    _add_longitudinal_card(x_root=-0.0012, splay_deg=-1.0, len_scale=1.01, u_offset=0.00, u_repeat=2.8)
    _add_longitudinal_card(x_root=+0.0012, splay_deg=+1.0, len_scale=1.01, u_offset=0.37, u_repeat=2.8)

    flank_layers = [
        (0.0032,  3.8, 0.995, 0.14, 0.62),
        (0.0054,  7.5, 0.978, 0.29, 0.78),
        (0.0076, 11.4, 0.955, 0.48, 0.91),
        (0.0098, 15.2, 0.920, 0.67, 0.21),
        (0.0115, 19.0, 0.875, 0.83, 0.42),
    ]
    for xr, sp, ls, u_l, u_r in flank_layers:
        _add_longitudinal_card(x_root=-xr, splay_deg=-sp, len_scale=ls, u_offset=u_l, u_repeat=2.6)
        _add_longitudinal_card(x_root=+xr, splay_deg=+sp, len_scale=ls, u_offset=u_r, u_repeat=2.6)

    n_cross = 46
    for ic in range(n_cross):
        t = 0.003 + 0.992 * (ic / (n_cross - 1))
        p_base, up, tang = _crest_spine_sample(t)
        h_root = _plume_holder_top_z(t)
        h_plume = _plume_height(t) * (0.96 + 0.04 * math.sin(ic * 1.9))
        fan_tilt = math.radians(-14.0 * ((1.0 - t) ** 1.8) + 12.0 * (t ** 1.7))
        up_tilted = (up * math.cos(fan_tilt) + tang * math.sin(fan_tilt)).normalized()

        tail_taper = 1.0 - 0.26 * (t ** 1.5)
        w_root = 0.0128 * (1.0 - 0.35 * t)
        w_tip = w_root + h_plume * math.sin(math.radians(18.5 * tail_taper))

        # Frontmost prow cross-cards stay aligned straight across so no dark front-corner shadow forms!
        twist_amp = 10.0 * min(1.0, t / 0.12)
        twist = math.radians(twist_amp if ic % 2 == 0 else -twist_amp)
        lat_dir = (Vector((1.0, 0.0, 0.0)) * math.cos(twist) + tang * math.sin(twist)).normalized()

        n_cv = 4
        n_cu = 5
        grid = []
        for iv in range(n_cv):
            v = iv / (n_cv - 1)
            w_now = w_root * (1.0 - v) + w_tip * (v ** 1.1)
            row = []
            for iu in range(n_cu):
                u_f = (iu / (n_cu - 1)) * 2.0 - 1.0
                h_drop = 1.0 - 0.07 * (u_f ** 2) * v
                pos = p_base + up * h_root + up_tilted * (h_plume * v * h_drop) + lat_dir * (u_f * w_now)
                row.append(bm.verts.new(pos))
            grid.append(row)

        u_off_c = (ic * 0.23) % 1.0
        for iv in range(n_cv - 1):
            v0 = iv / (n_cv - 1)
            v1 = (iv + 1) / (n_cv - 1)
            for iu in range(n_cu - 1):
                u0 = u_off_c + (iu / (n_cu - 1)) * 0.36
                u1 = u_off_c + ((iu + 1) / (n_cu - 1)) * 0.36
                try:
                    f = bm.faces.new((grid[iv][iu], grid[iv][iu + 1], grid[iv + 1][iu + 1], grid[iv + 1][iu]))
                    f.smooth = True
                    f.material_index = 0
                    f.loops[0][uv_layer].uv = (u0, v0)
                    f.loops[1][uv_layer].uv = (u1, v0)
                    f.loops[2][uv_layer].uv = (u1, v1)
                    f.loops[3][uv_layer].uv = (u0, v1)
                except ValueError:
                    pass

    mesh = bpy.data.meshes.new("Helmet_HorsehairCrest_Mesh")
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new("Helmet_HorsehairCrest", mesh)
    obj.data.materials.append(mat_horsehair)
    _link_object(obj, collection)
    return obj
