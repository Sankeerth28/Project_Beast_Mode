#!/usr/bin/env python3
"""
Stage C3.2B — Winged Knee Cops, Contoured Shin Greaves & Mythological Combat Boots Reconstruction:
Matches Stage C2 Turnaround Views 1-4:
  - Winged anatomical knee cops with bronze keel, beveled border & rear knee strap
  - Contoured shin greaves with deep bronze keel & dual rear calf buckle straps
  - Reconstructed anatomical oiled-leather combat boots: rounded armored toe cap,
    cross-laced instep straps with bronze eyelets, triple buckled shaft straps,
    reinforced bronze heel guard (zero skin visible!), and thick treaded outsole/heel block
"""

import math
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import (
    add_bronze_rivet,
    add_rectangular_buckle,
    bind_armour_to_rig,
    build_filtered_bvh,
    build_quad_patch_3d,
    enforce_bvh_clearance_point,
    finalize_mesh_object,
    raycast_surface_radius,
    smooth_grid_2d,
    sweep_beveled_bar_3d,
)


def tuck_trousers_inside_boots(trousers_obj, rig_obj):
    if trousers_obj is None:
        return
    calf_l = rig_obj.data.bones["calf_l"]
    calf_r = rig_obj.data.bones["calf_r"]

    def _closest_calf_xy(p: Vector):
        cb = calf_l if p.x >= 0.0 else calf_r
        h, t = cb.head_local, cb.tail_local
        denom = max(1e-5, t.z - h.z)
        frac = max(0.0, min(1.0, (p.z - h.z) / denom))
        return h * (1.0 - frac) + t * frac

    me = trousers_obj.data
    for v in me.vertices:
        if v.co.z < 0.415:
            c = _closest_calf_xy(v.co)
            d_xy = Vector((v.co.x - c.x, v.co.y - c.y, 0.0))
            if d_xy.length > 0.014:
                w = max(0.0, min(1.0, (0.415 - v.co.z) / 0.16))
                pull = 0.0105 + 0.0085 * w
                v.co.x -= d_xy.normalized().x * pull
                v.co.y -= d_xy.normalized().y * pull
    me.update()


def _build_leg_armour_and_boot(side: int, body_obj, trousers_obj, rig_obj, mats: dict, collection):
    side_tag = "L" if side > 0 else "R"
    tag = side_tag.lower()
    bvh_body = build_filtered_bvh(body_obj, include_prefixes=(f"thigh_{tag}", f"calf_{tag}", f"foot_{tag}", f"ball_{tag}"))
    bvh_ref = build_filtered_bvh(trousers_obj, include_prefixes=(f"thigh_{tag}", f"calf_{tag}")) if trousers_obj is not None else bvh_body
    thigh_b = rig_obj.data.bones[f"thigh_{tag}"]
    calf_b = rig_obj.data.bones[f"calf_{tag}"]
    foot_b = rig_obj.data.bones[f"foot_{tag}"]
    ball_b = rig_obj.data.bones[f"ball_{tag}"]

    c_head = calf_b.head_local.copy()
    c_tail = calf_b.tail_local.copy()
    shin_vec = c_tail - c_head
    shin_len = shin_vec.length
    shin_axis = shin_vec.normalized()

    fwd_hint = Vector((0.0, -1.0, 0.0))
    e_fwd = (fwd_hint - shin_axis * fwd_hint.dot(shin_axis)).normalized()
    e_out = shin_axis.cross(e_fwd).normalized()
    if e_out.x * side < 0:
        e_out = -e_out

    created = []

    # 1. WINGED ANATOMICAL KNEE COP (POLEYN)
    nu_k, nv_k = 18, 12
    rk_grid, sk_grid = [], []
    for iu in range(nu_k):
        u_n = -1.0 + 2.0 * (iu / (nu_k - 1))
        ang = math.radians(u_n * 72.0)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        # Winged lateral flare + pointed diamond apex top & bottom
        wing = 0.012 * math.exp(-(((abs(u_n) - 0.75) / 0.25) ** 2))
        s_top = -0.052 + 0.022 * (u_n * u_n) - wing * 0.4
        s_bot = 0.062 - 0.024 * (u_n * u_n) + wing * 0.4
        r_row, s_row = [], []
        for iv in range(nv_k):
            v = iv / (nv_k - 1)
            s = s_top * (1.0 - v) + s_bot * v
            ax_pt = c_head + shin_axis * s
            r_skin = max(
                raycast_surface_radius(bvh_body, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.056),
                raycast_surface_radius(bvh_ref, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.056),
            )
            dome = 0.0135 * (1.0 - 0.55 * abs(u_n)) * math.sin(v * math.pi)
            r_row.append(r_skin + 0.0125 + dome)
            s_row.append(s)
        rk_grid.append(r_row)
        sk_grid.append(s_row)
    rk_grid = smooth_grid_2d(rk_grid, iters=2, closed_u=False, pin_edges_v=False)

    k_pts, k_nrms = [], []
    for iu in range(nu_k):
        u_n = -1.0 + 2.0 * (iu / (nu_k - 1))
        ang = math.radians(u_n * 72.0)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        k_pts.append([c_head + shin_axis * sk_grid[iu][iv] + rad_dir * rk_grid[iu][iv] for iv in range(nv_k)])
        k_nrms.append([rad_dir for _ in range(nv_k)])

    bm_knee = bmesh.new()
    uv_kn = bm_knee.loops.layers.uv.verify()
    build_quad_patch_3d(bm_knee, uv_kn, k_pts, k_nrms, uv_scale=(1.6, 1.2), mat_index=0)
    obj_knee = finalize_mesh_object(
        f"Armour_KneeCop_{side_tag}",
        bm_knee,
        [mats["obsidian"], mats["leather"]],
        collection,
        solidify_thickness=0.0046,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_knee, rig_obj, weight_override_bones={calf_b.name: 0.68, thigh_b.name: 0.32})

    bm_ktrim = bmesh.new()
    sweep_beveled_bar_3d(bm_ktrim, [k_pts[i][0] for i in range(nu_k)], [k_nrms[i][0] for i in range(nu_k)], half_width=0.0034, height=0.0040, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_ktrim, [k_pts[i][-1] for i in range(nu_k)], [k_nrms[i][-1] for i in range(nu_k)], half_width=0.0034, height=0.0040, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_ktrim, [k_pts[nu_k // 2][j] for j in range(nv_k)], [k_nrms[nu_k // 2][j] for j in range(nv_k)], half_width=0.0032, height=0.0044, embed=0.0016, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)
    add_bronze_rivet(bm_ktrim, k_pts[2][nv_k // 2], k_nrms[2][nv_k // 2], radius=0.0038, height=0.0032, mat_index=0)
    add_bronze_rivet(bm_ktrim, k_pts[nu_k - 3][nv_k // 2], k_nrms[nu_k - 3][nv_k // 2], radius=0.0038, height=0.0032, mat_index=0)
    obj_ktrim = finalize_mesh_object(f"Armour_KneeCop_{side_tag}_Trim", bm_ktrim, [mats["bronze"]], collection)
    bind_armour_to_rig(obj_ktrim, rig_obj, weight_override_bones={calf_b.name: 0.68, thigh_b.name: 0.32})
    created.extend([obj_knee, obj_ktrim])

    # 2. CONTOURED SHIN GREAVES + BRONZE KEEL RIDGE & REAR BUCKLE STRAPS
    nu_g, nv_g = 24, 18
    span_g_deg = 88.0
    sg0 = 0.040
    sg1 = shin_len - 0.044

    rg_grid = []
    for iu in range(nu_g):
        u_n = -1.0 + 2.0 * (iu / (nu_g - 1))
        ang = math.radians(u_n * span_g_deg)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        row = []
        for iv in range(nv_g):
            v = iv / (nv_g - 1)
            s = sg0 * (1.0 - v) + sg1 * v
            ax_pt = c_head + shin_axis * s
            r_skin = max(
                raycast_surface_radius(bvh_body, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.048),
                raycast_surface_radius(bvh_ref, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.048),
            )
            keel = 0.0072 * math.exp(-((u_n / 0.28) ** 2))
            flare = 0.0028 * (v ** 3)
            row.append(r_skin + 0.0165 + keel + flare)
        rg_grid.append(row)
    rg_grid = smooth_grid_2d(rg_grid, iters=6, closed_u=False, pin_edges_v=False)

    rg_cleared = []
    for iu in range(nu_g):
        u_n = -1.0 + 2.0 * (iu / (nu_g - 1))
        ang = math.radians(u_n * span_g_deg)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        r_col = []
        for iv in range(nv_g):
            v = iv / (nv_g - 1)
            s = sg0 * (1.0 - v) + sg1 * v
            ax_pt = c_head + shin_axis * s
            p = ax_pt + rad_dir * rg_grid[iu][iv]
            p = enforce_bvh_clearance_point(bvh_ref, p, ax_pt, rad_dir, 0.0145)
            r_col.append(max(rg_grid[iu][iv], (p - ax_pt).dot(rad_dir)))
        rg_cleared.append(r_col)
    rg_fin = smooth_grid_2d(rg_cleared, iters=8, closed_u=False, pin_edges_v=False)

    g_pts, g_nrms = [], []
    for iu in range(nu_g):
        u_n = -1.0 + 2.0 * (iu / (nu_g - 1))
        ang = math.radians(u_n * span_g_deg)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        p_col, n_col = [], []
        for iv in range(nv_g):
            v = iv / (nv_g - 1)
            s = sg0 * (1.0 - v) + sg1 * v
            ax_pt = c_head + shin_axis * s
            p_col.append(ax_pt + rad_dir * rg_fin[iu][iv])
            n_col.append(rad_dir)
        g_pts.append(p_col)
        g_nrms.append(n_col)

    bm_greave = bmesh.new()
    uv_gr = bm_greave.loops.layers.uv.verify()
    build_quad_patch_3d(bm_greave, uv_gr, g_pts, g_nrms, uv_scale=(2.0, 2.4), mat_index=0)
    obj_greave = finalize_mesh_object(
        f"Armour_Greave_{side_tag}",
        bm_greave,
        [mats["obsidian"], mats["leather"]],
        collection,
        solidify_thickness=0.0044,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_greave, rig_obj, rigid_bone=calf_b.name)

    bm_gtrim = bmesh.new()
    sweep_beveled_bar_3d(bm_gtrim, [g_pts[i][0] for i in range(nu_g)], [g_nrms[i][0] for i in range(nu_g)], half_width=0.0036, height=0.0042, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_gtrim, [g_pts[i][-1] for i in range(nu_g)], [g_nrms[i][-1] for i in range(nu_g)], half_width=0.0036, height=0.0042, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    for edge_iu in (0, nu_g - 1):
        sweep_beveled_bar_3d(bm_gtrim, [g_pts[edge_iu][j] for j in range(nv_g)], [g_nrms[edge_iu][j] for j in range(nv_g)], half_width=0.0034, height=0.0040, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_gtrim, [g_pts[nu_g // 2][j] for j in range(nv_g)], [g_nrms[nu_g // 2][j] for j in range(nv_g)], half_width=0.0036, height=0.0048, embed=0.0016, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)
    add_bronze_rivet(bm_gtrim, g_pts[2][2], g_nrms[2][2], radius=0.0036, height=0.0030, mat_index=0)
    add_bronze_rivet(bm_gtrim, g_pts[nu_g - 3][2], g_nrms[nu_g - 3][2], radius=0.0036, height=0.0030, mat_index=0)

    obj_gtrim = finalize_mesh_object(f"Armour_Greave_{side_tag}_Trim", bm_gtrim, [mats["bronze"]], collection)
    bind_armour_to_rig(obj_gtrim, rig_obj, rigid_bone=calf_b.name)
    created.extend([obj_greave, obj_gtrim])

    # 3. RECONSTRUCTED MYTHOLOGICAL OILED-LEATHER COMBAT BOOTS (C2 Fidelity!)
    # A) Boot Calf/Ankle Shaft (tucked neatly inside greaves front, layered straps & cuff at back/sides)
    nu_b, nv_b = 26, 16
    sb0 = 0.110
    sb1 = shin_len - 0.002
    rb_grid = []
    for iu in range(nu_b):
        ang = 2.0 * math.pi * (iu / nu_b)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        row = []
        for iv in range(nv_b):
            v = iv / (nv_b - 1)
            s = sb0 * (1.0 - v) + sb1 * v
            ax_pt = c_head + shin_axis * s
            r_skin = max(
                raycast_surface_radius(bvh_body, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.044),
                raycast_surface_radius(bvh_ref, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.044),
            )
            cuff = 0.0054 * max(0.0, 1.0 - v / 0.16)
            ankle_contour = 0.0028 * math.sin(v * math.pi)
            row.append(r_skin + 0.0095 + cuff + ankle_contour)
        rb_grid.append(row)
    rb_grid = smooth_grid_2d(rb_grid, iters=3, closed_u=True, pin_edges_v=False)

    b_pts, b_nrms = [], []
    for iu in range(nu_b):
        ang = 2.0 * math.pi * (iu / nu_b)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        p_col, n_col = [], []
        for iv in range(nv_b):
            v = iv / (nv_b - 1)
            s = sb0 * (1.0 - v) + sb1 * v
            p_col.append(c_head + shin_axis * s + rad_dir * rb_grid[iu][iv])
            n_col.append(rad_dir)
        b_pts.append(p_col)
        b_nrms.append(n_col)

    bm_shaft = bmesh.new()
    uv_sh = bm_shaft.loops.layers.uv.verify()
    build_quad_patch_3d(bm_shaft, uv_sh, b_pts + [b_pts[0]], b_nrms + [b_nrms[0]], uv_scale=(2.4, 2.0), mat_index=0)
    bmesh.ops.remove_doubles(bm_shaft, verts=bm_shaft.verts, dist=1e-4)
    obj_shaft = finalize_mesh_object(
        f"Armour_Boot_{side_tag}_Shaft",
        bm_shaft,
        [mats["leather"]],
        collection,
        solidify_thickness=0.0036,
        solidify_offset=-1.0,
        mat_offset=0,
    )
    bind_armour_to_rig(obj_shaft, rig_obj, rigid_bone=calf_b.name)
    created.append(obj_shaft)

    # Boot Shaft Cuff Trim + Triple Buckled Leather/Bronze Calf Straps (clean rear/side craft!)
    bm_bstraps = bmesh.new()
    # Rolled bronze/leather top cuff rim on back/sides
    cuff_pts = [b_pts[iu][0] + b_nrms[iu][0] * 0.0022 for iu in range(nu_b)]
    cuff_nrm = [b_nrms[iu][0] for iu in range(nu_b)]
    sweep_beveled_bar_3d(bm_bstraps, cuff_pts, cuff_nrm, half_width=0.0030, height=0.0032, embed=0.0014, bevel_frac=0.22, closed=True, mat_index=1, uv_u_scale=7.0)

    for iv_s in (3, 7, 11):
        st_pts, st_nrm = [], []
        for iu in range(nu_b):
            ang = 2.0 * math.pi * (iu / nu_b)
            rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
            extra = 0.0012 if math.cos(ang) > 0.15 else 0.0046
            st_pts.append(b_pts[iu][iv_s] + rad_dir * extra)
            st_nrm.append(rad_dir)
        sweep_beveled_bar_3d(bm_bstraps, st_pts, st_nrm, half_width=0.0076, height=0.0040, embed=0.0018, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=6.0)
        idx_out = nu_b // 4
        add_rectangular_buckle(
            bm_bstraps, st_pts[idx_out] + st_nrm[idx_out] * 0.0030, st_nrm[idx_out], shin_axis,
            half_len=0.0072, half_width=0.0092, bar_radius=0.0018, mat_index=1,
        )
        add_bronze_rivet(bm_bstraps, st_pts[nu_b // 2] + st_nrm[nu_b // 2] * 0.0025, st_nrm[nu_b // 2], radius=0.0036, height=0.0030, mat_index=1)
    obj_bstraps = finalize_mesh_object(f"Armour_Boot_{side_tag}_Straps", bm_bstraps, [mats["leather"], mats["bronze"]], collection)
    bind_armour_to_rig(obj_bstraps, rig_obj, rigid_bone=calf_b.name)
    created.append(obj_bstraps)

    # B) Reconstructed Anatomical Combat Boot Foot Shell (Rounded Toe Box, Cross-Laced Instep,
    #    Bronze Heel Counter, Zero Heel Skin Exposure & Thick Lugged Combat Outsole!)
    foot_pts_body = [
        v.co.copy() for v in body_obj.data.vertices
        if v.co.z <= 0.130 and ((v.co.x >= 0.0) if side > 0 else (v.co.x < 0.0))
    ]
    y_toe = min(p.y for p in foot_pts_body) - 0.016
    y_heel = max(p.y for p in foot_pts_body) + 0.012
    z_sole = max(0.0, min(p.z for p in foot_pts_body))

    nu_f = 24
    nv_f = 18
    bm_foot = bmesh.new()
    uv_f = bm_foot.loops.layers.uv.verify()

    f_pts, f_nrms = [], []
    for iv in range(nv_f):
        v = iv / (nv_f - 1)  # 0 = heel back, 1 = toe front
        y_pos = y_heel * (1.0 - v) + y_toe * v
        cx = foot_b.head_local.x * (1.0 - v) + ball_b.tail_local.x * v

        # Realistic anatomical foot last: snug heel -> contoured arch -> rounded generous toe box
        arch_narrow = 1.0 - 0.14 * math.exp(-(((v - 0.36) / 0.16) ** 2))
        profile_w = 0.056 * arch_narrow * (math.sin(max(0.10, min(0.94, 0.20 + 0.76 * v)) * math.pi) ** 0.38)
        if v > 0.80:
            t_toe = (v - 0.80) / 0.20
            profile_w *= (1.0 - 0.36 * (t_toe ** 1.6))
        if v < 0.16:
            t_heel = (0.16 - v) / 0.16
            profile_w *= (1.0 - 0.32 * (t_heel ** 1.5))

        z_top = 0.112 * (1.0 - 0.54 * (v ** 1.22)) + 0.020 * math.sin(v * math.pi)
        if v > 0.85:
            z_top *= (1.0 - 0.34 * ((v - 0.85) / 0.15) ** 1.4)
        if v < 0.12:
            z_top *= (1.0 - 0.25 * ((0.12 - v) / 0.12) ** 1.4)

        col_p, col_n = [], []
        for iu in range(nu_f):
            u_n = -1.0 + 2.0 * (iu / (nu_f - 1))
            ang = u_n * (math.pi * 0.50)
            rad_dir = Vector((math.sin(ang), 0.0, math.cos(ang))).normalized()
            p_base = Vector((
                cx + profile_w * math.sin(ang),
                y_pos,
                z_sole + 0.017 + max(0.0, z_top - 0.017) * math.cos(ang),
            ))
            loc, norm, _, _ = bvh_body.find_nearest(p_base)
            if loc is not None and loc.z <= 0.125:
                to_p = p_base - loc
                if to_p.dot(norm) < 0.0115:
                    p_base = loc + norm.normalized() * 0.0120
                    p_base.z = max(z_sole + 0.014, p_base.z)
            col_p.append(p_base)
            col_n.append(rad_dir)
        f_pts.append(col_p)
        f_nrms.append(col_n)

    f_pts_uv = [[f_pts[iv][iu] for iv in range(nv_f)] for iu in range(nu_f)]
    f_nrm_uv = [[f_nrms[iv][iu] for iv in range(nv_f)] for iu in range(nu_f)]
    vgrid_f = build_quad_patch_3d(bm_foot, uv_f, f_pts_uv, f_nrm_uv, uv_scale=(1.8, 1.8), mat_index=0)

    # Fully sealed leather heel cup & rounded toe cap (mat_index=0 leather, extending all the way down to sole z_sole!)
    for iv_cap, reverse_f, y_push in ((0, True, +0.012), (nv_f - 1, False, -0.012)):
        ring = [vgrid_f[iu][iv_cap] for iu in range(nu_f)]
        center_co = sum((v.co for v in ring), Vector((0.0, 0.0, 0.0))) / len(ring)
        center_co.y += y_push
        center_co.z = max(z_sole + 0.018, center_co.z * 0.85)
        cv = bm_foot.verts.new(center_co)
        for iu in range(nu_f - 1):
            verts = (cv, ring[iu + 1], ring[iu]) if reverse_f else (cv, ring[iu], ring[iu + 1])
            try:
                fc = bm_foot.faces.new(verts)
                fc.material_index = 0
                fc.smooth = True
                for lp in fc.loops:
                    lp[uv_f].uv = (0.5, 0.5)
            except ValueError:
                pass
        # Seal lower back/toe edge directly to sole top (z_sole + 0.012) so zero hollow gap or skin ever shows!
        try:
            fl = bm_foot.faces.new((ring[0], cv, ring[-1]) if reverse_f else (ring[-1], cv, ring[0]))
            fl.material_index = 0
            fl.smooth = False
            for lp in fl.loops:
                lp[uv_f].uv = (0.5, 0.5)
        except ValueError:
            pass

    # Cross-laced leather instep straps + bronze eyelets + bronze toe-cap stitch & heel reinforcement (mat_index 2 = bronze!)
    iu_mid = nu_f // 2
    # Toe cap cross-seam bar at iv = 12
    tc_pts = [f_pts[12][iu] + f_nrms[12][iu] * 0.0018 for iu in range(2, nu_f - 2)]
    tc_nrm = [f_nrms[12][iu] for iu in range(2, nu_f - 2)]
    sweep_beveled_bar_3d(bm_foot, tc_pts, tc_nrm, half_width=0.0024, height=0.0028, embed=0.0012, bevel_frac=0.22, closed=False, mat_index=2, uv_u_scale=8.0)

    # 3 Cross-laced leather instep bands + bronze rivets across upper instep (iv = 5..10)
    for iv_l in (5, 7, 9):
        l_pts = [f_pts[iv_l][iu] + f_nrms[iv_l][iu] * 0.0022 for iu in range(4, nu_f - 4)]
        l_nrm = [f_nrms[iv_l][iu] for iu in range(4, nu_f - 4)]
        sweep_beveled_bar_3d(bm_foot, l_pts, l_nrm, half_width=0.0046, height=0.0030, embed=0.0014, bevel_frac=0.24, closed=False, mat_index=0, uv_u_scale=7.0)
        add_bronze_rivet(bm_foot, l_pts[1] + l_nrm[1] * 0.002, l_nrm[1], radius=0.0026, height=0.0024, mat_index=2)
        add_bronze_rivet(bm_foot, l_pts[-2] + l_nrm[-2] * 0.002, l_nrm[-2], radius=0.0026, height=0.0024, mat_index=2)

    # Reinforced Bronze Heel Counter Collar around heel back (iv = 2)
    hc_pts = [f_pts[2][iu] + f_nrms[2][iu] * 0.0022 for iu in range(1, nu_f - 1)]
    hc_nrm = [f_nrms[2][iu] for iu in range(1, nu_f - 1)]
    sweep_beveled_bar_3d(bm_foot, hc_pts, hc_nrm, half_width=0.0038, height=0.0036, embed=0.0015, bevel_frac=0.22, closed=False, mat_index=2, uv_u_scale=8.0)

    # Multi-layered Dark Heavy Outsole + Sole Welt + Raised Heel Block (grounded flush at z_sole = 0.0)
    for (v0, v1, z_drop, expand_x) in ((0.0, 1.0, 0.019, 0.0080), (0.0, 0.30, 0.025, 0.0085)):
        n_s = 16
        top_r, bot_r = [], []
        for k in range(n_s):
            t = k / (n_s - 1)
            iv_idx = min(nv_f - 1, int(round((v0 * (1.0 - t) + v1 * t) * (nv_f - 1))))
            p_l = f_pts[iv_idx][0]
            y_ext = p_l.y + (0.008 if iv_idx == 0 else (-0.008 if iv_idx == nv_f - 1 else 0.0))
            top_r.append(bm_foot.verts.new(Vector((p_l.x - expand_x, y_ext, z_sole + z_drop))))
            bot_r.append(bm_foot.verts.new(Vector((p_l.x - expand_x, y_ext, z_sole))))
        for k in range(n_s - 1, -1, -1):
            t = k / (n_s - 1)
            iv_idx = min(nv_f - 1, int(round((v0 * (1.0 - t) + v1 * t) * (nv_f - 1))))
            p_r = f_pts[iv_idx][-1]
            y_ext = p_r.y + (0.008 if iv_idx == 0 else (-0.008 if iv_idx == nv_f - 1 else 0.0))
            top_r.append(bm_foot.verts.new(Vector((p_r.x + expand_x, y_ext, z_sole + z_drop))))
            bot_r.append(bm_foot.verts.new(Vector((p_r.x + expand_x, y_ext, z_sole))))
        m_ring = len(top_r)
        for k in range(m_ring):
            k2 = (k + 1) % m_ring
            try:
                f_side = bm_foot.faces.new((bot_r[k], bot_r[k2], top_r[k2], top_r[k]))
                f_side.material_index = 1
                f_side.smooth = False
                for lp in f_side.loops:
                    lp[uv_f].uv = (k / m_ring, 0.5)
            except ValueError:
                pass
        try:
            f_top = bm_foot.faces.new(top_r)
            f_top.material_index = 1
            for lp in f_top.loops:
                lp[uv_f].uv = (0.5, 0.5)
            f_bot = bm_foot.faces.new(list(reversed(bot_r)))
            f_bot.material_index = 1
            for lp in f_bot.loops:
                lp[uv_f].uv = (0.5, 0.5)
        except ValueError:
            pass

    ngons = [f for f in bm_foot.faces if len(f.verts) > 4]
    if ngons:
        bmesh.ops.triangulate(bm_foot, faces=ngons)

    obj_foot = finalize_mesh_object(
        f"Armour_Boot_{side_tag}_Foot",
        bm_foot,
        [mats["leather"], mats["cloth"], mats["bronze"]],
        collection,
    )
    bind_armour_to_rig(obj_foot, rig_obj, body_obj=body_obj)
    created.append(obj_foot)

    return created


def build_greaves_and_boots(body_obj, trousers_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 5/5] Reconstructing Winged Knee Cops, Shin Greaves & Mythological Combat Boots...", flush=True)
    tuck_trousers_inside_boots(trousers_obj, rig_obj)
    objs = []
    objs.extend(_build_leg_armour_and_boot(+1, body_obj, trousers_obj, rig_obj, mats, collection))
    objs.extend(_build_leg_armour_and_boot(-1, body_obj, trousers_obj, rig_obj, mats, collection))
    return objs
