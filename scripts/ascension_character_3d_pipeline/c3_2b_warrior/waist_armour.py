#!/usr/bin/env python3
"""
Stage C3.2B — Waist Armour & Pteruges Reconstruction:
Fixes the center inner-thigh pinching defect from C3.2 by sampling a smooth convex
waist-skirt outer envelope across the pelvis/upper-thighs:
  - Heavy sculpted oiled-leather belt with layered antique-bronze buckle, keeper & perimeter studs
  - 6 Front + 6 Rear individual crisply separated, beveled oiled-leather pteruges battle strips
    with antique-bronze edge borders, forged rivets & smooth outward convex drape
  - 3-Tier articulated lateral hip tassets with shield peak, bronze trim & leather hangers
"""

import math
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import (
    add_bronze_rivet,
    bind_armour_to_rig,
    build_body_bvh,
    build_quad_patch_3d,
    finalize_mesh_object,
    raycast_surface_radius,
    smooth_grid_2d,
    sweep_beveled_bar_3d,
)


def _waist_center(z: float) -> Vector:
    t = max(0.0, min(1.0, (z - 0.74) / 0.35))
    y_c = -0.022 * (1.0 - t) - 0.034 * t
    return Vector((0.0, y_c, z))


def _apply_pelvis_thigh_weights(obj, rig_obj, side_bias: float = 0.0):
    obj.parent = rig_obj
    obj.matrix_parent_inverse = rig_obj.matrix_world.inverted()

    vg_pelvis = obj.vertex_groups.new(name="pelvis")
    vg_l = obj.vertex_groups.new(name="thigh_l")
    vg_r = obj.vertex_groups.new(name="thigh_r")

    for v in obj.data.vertices:
        z = v.co.z
        x = v.co.x
        t_low = max(0.0, min(1.0, (1.03 - z) / 0.29))
        w_thigh = (0.38 + 0.38 * (t_low ** 1.05)) if abs(side_bias) > 0.5 else 0.44 * (t_low ** 1.25)

        if side_bias > 0.5:
            wl, wr = w_thigh, 0.0
        elif side_bias < -0.5:
            wl, wr = 0.0, w_thigh
        else:
            if x >= 0.04:
                wl, wr = w_thigh, 0.0
            elif x <= -0.04:
                wl, wr = 0.0, w_thigh
            else:
                alpha = (x + 0.04) / 0.08
                wl = w_thigh * alpha
                wr = w_thigh * (1.0 - alpha)

        wp = max(0.0, 1.0 - wl - wr)
        if wp > 0.001:
            vg_pelvis.add([v.index], wp, "REPLACE")
        if wl > 0.001:
            vg_l.add([v.index], wl, "REPLACE")
        if wr > 0.001:
            vg_r.add([v.index], wr, "REPLACE")

    arm = obj.modifiers.new("Armature", "ARMATURE")
    arm.object = rig_obj
    return obj


def _convex_skirt_envelope_r(bvh_body, az_rad: float, z: float, min_front_r: float = 0.145) -> float:
    """
    Compute smooth convex outer skirt radius so center front/rear pteruges NEVER dip inward
    into the inner-thigh crease (completely eliminating the pinched cloth bunching seen in C3.2!).
    """
    c = _waist_center(z)
    dir_xy = Vector((math.sin(az_rad), -math.cos(az_rad), 0.0))
    r_raw = raycast_surface_radius(bvh_body, c, dir_xy, max_dist=0.35, fallback_r=0.142)

    # Sample flanking thigh points (+/- 26 deg) so center strips bridge smoothly across the groin/glute valley!
    sa_c = abs(math.sin(az_rad))
    if sa_c < 0.55:
        d_l = Vector((math.sin(az_rad + 0.42), -math.cos(az_rad + 0.42), 0.0))
        d_r = Vector((math.sin(az_rad - 0.42), -math.cos(az_rad - 0.42), 0.0))
        r_l = raycast_surface_radius(bvh_body, c, d_l, max_dist=0.35, fallback_r=0.142)
        r_r = raycast_surface_radius(bvh_body, c, d_r, max_dist=0.35, fallback_r=0.142)
        bridge_r = max(min_front_r, 0.52 * (r_l + r_r) * 0.96)
        r_raw = max(r_raw, bridge_r)
    return r_raw


def build_waist_armour(body_obj, trousers_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 4/5] Reconstructing Battle Belt, Crisp Convex Pteruges & 3-Tier Hip Tassets...", flush=True)
    bvh_body = build_body_bvh(trousers_obj if trousers_obj is not None else body_obj)
    created = []

    # 1. HEAVY SCULPTED OILED-LEATHER BATTLE BELT + ANTIQUE-BRONZE BUCKLE & STUDS
    n_az = 64
    n_z = 8
    az_list = [(-math.pi + 2.0 * math.pi * (i / n_az)) for i in range(n_az)]
    r_belt = []
    for az in az_list:
        dir_xy = Vector((math.sin(az), -math.cos(az), 0.0))
        row = []
        for iv in range(n_z):
            v = iv / (n_z - 1)
            z = 1.014 + 0.072 * v
            c = _waist_center(z)
            r_skin = raycast_surface_radius(bvh_body, c, dir_xy, max_dist=0.35, fallback_r=0.142)
            row.append(r_skin + 0.0170 + 0.0020 * math.sin(v * math.pi))
        r_belt.append(row)
    r_belt = smooth_grid_2d(r_belt, iters=3, closed_u=True, pin_edges_v=False)

    belt_pts, belt_nrms = [], []
    for iu, az in enumerate(az_list):
        sa, ca = math.sin(az), math.cos(az)
        p_col, n_col = [], []
        for iv in range(n_z):
            z = 1.014 + 0.072 * (iv / (n_z - 1))
            p = _waist_center(z) + Vector((r_belt[iu][iv] * sa, -r_belt[iu][iv] * ca, 0.0))
            p_col.append(p)
            n_col.append(Vector((sa, -ca, 0.0)))
        belt_pts.append(p_col)
        belt_nrms.append(n_col)

    bm_belt = bmesh.new()
    uv_b = bm_belt.loops.layers.uv.verify()
    build_quad_patch_3d(bm_belt, uv_b, belt_pts + [belt_pts[0]], belt_nrms + [belt_nrms[0]], uv_scale=(4.0, 0.8), mat_index=0)
    bmesh.ops.remove_doubles(bm_belt, verts=bm_belt.verts, dist=1e-4)
    obj_belt = finalize_mesh_object(
        "Armour_Waist_Belt",
        bm_belt,
        [mats["leather"]],
        collection,
        solidify_thickness=0.0068,
        solidify_offset=-1.0,
        mat_offset=0,
    )
    bind_armour_to_rig(obj_belt, rig_obj, rigid_bone="pelvis")
    created.append(obj_belt)

    bm_buckle = bmesh.new()

    def eval_belt(az_rad: float, v: float):
        az_w = (az_rad + math.pi) % (2.0 * math.pi) - math.pi
        uf = ((az_w + math.pi) / (2.0 * math.pi)) * n_az
        iu0 = int(math.floor(uf)) % n_az
        iu1 = (iu0 + 1) % n_az
        fu = uf - math.floor(uf)
        vf = max(0.0, min(1.0, v)) * (n_z - 1)
        iv0 = min(n_z - 2, int(math.floor(vf)))
        fv = vf - iv0
        p = (belt_pts[iu0][iv0] * (1 - fu) + belt_pts[iu1][iv0] * fu) * (1 - fv) + (
            belt_pts[iu0][iv0 + 1] * (1 - fu) + belt_pts[iu1][iv0 + 1] * fu
        ) * fv
        n = ((belt_nrms[iu0][iv0] * (1 - fu) + belt_nrms[iu1][iv0] * fu) * (1 - fv) + (
            belt_nrms[iu0][iv0 + 1] * (1 - fu) + belt_nrms[iu1][iv0 + 1] * fu
        ) * fv).normalized()
        return p, n

    sweep_beveled_bar_3d(
        bm_buckle, [belt_pts[i][-1] for i in range(n_az)], [belt_nrms[i][-1] for i in range(n_az)],
        half_width=0.0028, height=0.0032, embed=0.0014, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=7.0,
    )
    sweep_beveled_bar_3d(
        bm_buckle, [belt_pts[i][0] for i in range(n_az)], [belt_nrms[i][0] for i in range(n_az)],
        half_width=0.0028, height=0.0032, embed=0.0014, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=7.0,
    )

    b_pts, b_nrms = [], []
    rect_corners = [(-0.195, 0.05), (0.195, 0.05), (0.195, 0.95), (-0.195, 0.95)]
    for ci in range(4):
        c0 = rect_corners[ci]
        c1 = rect_corners[(ci + 1) % 4]
        for k in range(6):
            t = k / 6.0
            p, n = eval_belt(c0[0] * (1.0 - t) + c1[0] * t, c0[1] * (1.0 - t) + c1[1] * t)
            b_pts.append(p + n * 0.0044)
            b_nrms.append(n)
    sweep_beveled_bar_3d(
        bm_buckle, b_pts, b_nrms,
        half_width=0.0058, height=0.0062, embed=0.0024, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=7.0,
    )
    pr_pts, pr_nrm = [], []
    for k in range(6):
        p, n = eval_belt(-0.04, 0.06 + 0.88 * (k / 5.0))
        pr_pts.append(p + n * 0.0040)
        pr_nrm.append(n)
    sweep_beveled_bar_3d(bm_buckle, pr_pts, pr_nrm, half_width=0.0032, height=0.0044, embed=0.0015, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    tg_pts, tg_nrm = [], []
    for k in range(6):
        p, n = eval_belt(-0.04 + 0.24 * (k / 5.0), 0.50)
        tg_pts.append(p + n * 0.0074)
        tg_nrm.append(n)
    sweep_beveled_bar_3d(bm_buckle, tg_pts, tg_nrm, half_width=0.0028, height=0.0038, embed=0.0012, bevel_frac=0.24, closed=False, mat_index=0, uv_u_scale=8.0)

    kp_pts, kp_nrm = [], []
    for k in range(8):
        p, n = eval_belt(0.255, -0.02 + 1.04 * (k / 7.0))
        kp_pts.append(p + n * 0.0050)
        kp_nrm.append(n)
    sweep_beveled_bar_3d(bm_buckle, kp_pts, kp_nrm, half_width=0.0082, height=0.0052, embed=0.0020, bevel_frac=0.24, closed=False, mat_index=1, uv_u_scale=6.0)

    for deg in (-160, -130, -98, -66, -34, 34, 66, 98, 130, 160):
        p, n = eval_belt(math.radians(deg), 0.50)
        add_bronze_rivet(bm_buckle, p + n * 0.001, n, radius=0.0046, height=0.0038, mat_index=0)

    obj_buckle = finalize_mesh_object(
        "Armour_Waist_BeltHardware",
        bm_buckle,
        [mats["bronze"], mats["leather"]],
        collection,
    )
    bind_armour_to_rig(obj_buckle, rig_obj, rigid_bone="pelvis")
    created.append(obj_buckle)

    # 2. CLEAN CONVEX INDIVIDUAL FRONT & REAR OILED-LEATHER PTERUGES (ZERO PINCHING!)
    def _build_pteruges_group(name: str, center_degs: list, half_width_deg: float, z_top: float, z_bot_base: float, flare_out: float, min_env_r: float):
        bm_strip = bmesh.new()
        uv_st = bm_strip.loops.layers.uv.verify()
        bm_trim = bmesh.new()

        n_str = len(center_degs)
        for idx, c_deg in enumerate(center_degs):
            dist_c = abs(idx - (n_str - 1) * 0.5) / max(1.0, (n_str - 1) * 0.5)
            z_bot = z_bot_base + 0.024 * dist_c
            nu_p, nv_p = 7, 10
            r_grid_s, z_grid_s = [], []
            for iu in range(nu_p):
                u_n = -1.0 + 2.0 * (iu / (nu_p - 1))
                az = math.radians(c_deg + u_n * half_width_deg)
                tip_drop = 0.015 * (1.0 - abs(u_n))
                r_col, z_col = [], []
                for iv in range(nv_p):
                    v = iv / (nv_p - 1)
                    z = z_top * (1.0 - v) + (z_bot - tip_drop) * v
                    r_env = _convex_skirt_envelope_r(bvh_body, az, z, min_front_r=min_env_r)
                    # Subtle convex cross-section crown per strap so each strip reads cleanly separated in 3D!
                    strap_crown = 0.0028 * (1.0 - u_n * u_n)
                    r_col.append(r_env + 0.013 + flare_out * (v ** 1.15) + strap_crown)
                    z_col.append(z)
                r_grid_s.append(r_col)
                z_grid_s.append(z_col)

            r_grid_s = smooth_grid_2d(r_grid_s, iters=3, closed_u=False, pin_edges_v=False)
            p_grid, n_grid = [], []
            for iu in range(nu_p):
                u_n = -1.0 + 2.0 * (iu / (nu_p - 1))
                az = math.radians(c_deg + u_n * half_width_deg)
                dir_xy = Vector((math.sin(az), -math.cos(az), 0.0))
                p_col, n_col = [], []
                for iv in range(nv_p):
                    c = _waist_center(z_grid_s[iu][iv])
                    p_col.append(c + dir_xy * r_grid_s[iu][iv])
                    n_col.append(dir_xy)
                p_grid.append(p_col)
                n_grid.append(n_col)

            build_quad_patch_3d(bm_strip, uv_st, p_grid, n_grid, uv_scale=(0.8, 1.5), mat_index=0)

            sweep_beveled_bar_3d(
                bm_trim, [p_grid[0][j] for j in range(nv_p)], [n_grid[0][j] for j in range(nv_p)],
                half_width=0.0024, height=0.0030, embed=0.0012, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=8.0,
            )
            sweep_beveled_bar_3d(
                bm_trim, [p_grid[-1][j] for j in range(nv_p)], [n_grid[-1][j] for j in range(nv_p)],
                half_width=0.0024, height=0.0030, embed=0.0012, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=8.0,
            )
            sweep_beveled_bar_3d(
                bm_trim, [p_grid[i][-1] for i in range(nu_p)], [n_grid[i][-1] for i in range(nu_p)],
                half_width=0.0026, height=0.0032, embed=0.0012, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=8.0,
            )
            add_bronze_rivet(bm_trim, p_grid[nu_p // 2][2], n_grid[nu_p // 2][2], radius=0.0036, height=0.0030, mat_index=0)
            add_bronze_rivet(bm_trim, p_grid[nu_p // 2][-3], n_grid[nu_p // 2][-3], radius=0.0036, height=0.0030, mat_index=0)

        o_strip = finalize_mesh_object(
            f"Armour_Waist_{name}_Leather",
            bm_strip,
            [mats["leather"]],
            collection,
            solidify_thickness=0.0046,
            solidify_offset=-1.0,
            mat_offset=0,
        )
        o_trim = finalize_mesh_object(
            f"Armour_Waist_{name}_Trim",
            bm_trim,
            [mats["bronze"]],
            collection,
        )
        _apply_pelvis_thigh_weights(o_strip, rig_obj, side_bias=0.0)
        _apply_pelvis_thigh_weights(o_trim, rig_obj, side_bias=0.0)
        return [o_strip, o_trim]

    created.extend(_build_pteruges_group(
        "FrontPteruges", [-35.0, -21.0, -7.0, 7.0, 21.0, 35.0],
        half_width_deg=5.6, z_top=1.028, z_bot_base=0.778, flare_out=0.030, min_env_r=0.145
    ))
    created.extend(_build_pteruges_group(
        "RearPteruges", [142.0, 157.0, 172.5, 187.5, 203.0, 218.0],
        half_width_deg=6.0, z_top=1.028, z_bot_base=0.752, flare_out=0.026, min_env_r=0.152
    ))

    # 3. 3-TIER ARTICULATED LATERAL HIP TASSETS (L & R, Layered Obsidian + Bold Bronze Rim)
    tasset_tiers = [
        (1.016, 0.922, 0.025, 43.0),
        (0.940, 0.836, 0.030, 41.0),
        (0.858, 0.742, 0.036, 37.0),
    ]
    for side in (-1, 1):
        side_tag = "L" if side > 0 else "R"
        az_center = side * 90.0
        for t_idx, (zt, zb, r_off, span_d) in enumerate(tasset_tiers):
            nu_t, nv_t = 18, 10
            r_t, z_t = [], []
            for iu in range(nu_t):
                u_n = -1.0 + 2.0 * (iu / (nu_t - 1))
                az = math.radians(az_center + u_n * span_d)
                dir_xy = Vector((math.sin(az), -math.cos(az), 0.0))
                peak_drop = 0.024 * (1.0 - abs(u_n))
                top_rise = 0.008 * (1.0 - u_n * u_n)
                r_row, z_row = [], []
                for iv in range(nv_t):
                    v = iv / (nv_t - 1)
                    z = (zt + top_rise) * (1.0 - v) + (zb - peak_drop) * v
                    c = _waist_center(z)
                    r_skin = raycast_surface_radius(bvh_body, c, dir_xy, max_dist=0.35, fallback_r=0.15)
                    shingle = 0.0052 * (v ** 1.3)
                    r_row.append(r_skin + r_off + shingle)
                    z_row.append(z)
                r_t.append(r_row)
                z_t.append(z_row)

            r_t = smooth_grid_2d(r_t, iters=3, closed_u=False, pin_edges_v=False)
            p_t, n_t = [], []
            for iu in range(nu_t):
                u_n = -1.0 + 2.0 * (iu / (nu_t - 1))
                az = math.radians(az_center + u_n * span_d)
                dir_xy = Vector((math.sin(az), -math.cos(az), 0.0))
                p_col, n_col = [], []
                for iv in range(nv_t):
                    p_col.append(_waist_center(z_t[iu][iv]) + dir_xy * r_t[iu][iv])
                    n_col.append(dir_xy)
                p_t.append(p_col)
                n_t.append(n_col)

            bm_tas = bmesh.new()
            uv_tas = bm_tas.loops.layers.uv.verify()
            build_quad_patch_3d(bm_tas, uv_tas, p_t, n_t, uv_scale=(1.8, 1.0), mat_index=0)
            o_tas = finalize_mesh_object(
                f"Armour_HipTasset_{side_tag}_Tier{t_idx}",
                bm_tas,
                [mats["obsidian"], mats["leather"]],
                collection,
                solidify_thickness=0.0046,
                solidify_offset=-1.0,
                mat_offset=1,
            )

            bm_tt = bmesh.new()
            sweep_beveled_bar_3d(
                bm_tt, [p_t[i][-1] for i in range(nu_t)], [n_t[i][-1] for i in range(nu_t)],
                half_width=0.0034, height=0.0042, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
            )
            for edge_iu in (0, nu_t - 1):
                sweep_beveled_bar_3d(
                    bm_tt, [p_t[edge_iu][j] for j in range(nv_t)], [n_t[edge_iu][j] for j in range(nv_t)],
                    half_width=0.0030, height=0.0036, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
                )
            add_bronze_rivet(bm_tt, p_t[2][nv_t // 2], n_t[2][nv_t // 2], radius=0.0036, height=0.0030, mat_index=0)
            add_bronze_rivet(bm_tt, p_t[nu_t - 3][nv_t // 2], n_t[nu_t - 3][nv_t // 2], radius=0.0036, height=0.0030, mat_index=0)
            o_tt = finalize_mesh_object(
                f"Armour_HipTasset_{side_tag}_Trim{t_idx}",
                bm_tt,
                [mats["bronze"]],
                collection,
            )
            _apply_pelvis_thigh_weights(o_tas, rig_obj, side_bias=float(side))
            _apply_pelvis_thigh_weights(o_tt, rig_obj, side_bias=float(side))
            created.extend([o_tas, o_tt])

    return created
