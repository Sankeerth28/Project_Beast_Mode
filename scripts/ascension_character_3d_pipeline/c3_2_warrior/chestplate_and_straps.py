#!/usr/bin/env python3
"""
Stage C3.2 — Precision Sculpted Muscle Cuirass, Olympian Collar Filigree, Bronze Abdominal Ribs
and Rear Oiled-Leather X-Straps (matching Stage C2 Turnaround & Details Panel 3).
"""

import math
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import (
    add_bronze_rivet,
    bind_armour_to_rig,
    build_quad_patch_3d,
    build_torso_bvh,
    enforce_bvh_clearance_point,
    finalize_mesh_object,
    raycast_surface_radius,
    smooth_grid_2d,
    sweep_beveled_bar_3d,
)


def _torso_center(z: float) -> Vector:
    # Actual warrior_body torso midpoint is y ~ -0.034 at pelvis (z=1.08) -> -0.020 at upper chest (z=1.45)
    t = max(0.0, min(1.0, (z - 1.06) / 0.44))
    y_c = -0.034 * (1.0 - t) - 0.020 * t
    return Vector((0.0, y_c, z))


def _armhole_cutoff_z(abs_az_deg: float) -> float:
    # Armhole dips smoothly around |az| ~ 62..118 deg so shoulders/deltoids move freely without clipping
    if 60.0 <= abs_az_deg <= 120.0:
        t = (abs_az_deg - 60.0) / 60.0
        arch = math.sin(t * math.pi)
        return 1.495 - 0.185 * (arch ** 0.72)
    return 1.495


def _cuirass_top_z(abs_az_deg: float) -> float:
    # Front V-neck dips to z=1.425 at az=0, rises over collarbones to 1.495 at az=38, drops at armhole, high back collar z=1.485
    if abs_az_deg < 38.0:
        t = abs_az_deg / 38.0
        s = t * t * (3.0 - 2.0 * t)
        return 1.425 + 0.070 * s
    elif abs_az_deg <= 120.0:
        return _armhole_cutoff_z(abs_az_deg)
    else:
        t = (abs_az_deg - 120.0) / 60.0
        s = t * t * (3.0 - 2.0 * t)
        return 1.485 - 0.012 * math.sin(s * math.pi * 0.5)


def _muscle_relief_mm(az: float, z: float) -> float:
    """Sculpted anatomical muscle cuirass relief (pectorals, sternum groove, 6-pack abs) in meters."""
    ca = math.cos(az)
    sa = abs(math.sin(az))
    if ca < 0.25:
        lat_w = max(0.0, min(1.0, (z - 1.24) / 0.18)) * (1.0 - max(0.0, min(1.0, (z - 1.44) / 0.08)))
        spine_dip = math.exp(-((sa / 0.14) ** 2))
        return 0.0045 * lat_w * (1.0 - 0.85 * spine_dip)

    relief = 0.0
    if 1.275 <= z <= 1.435:
        uz = (z - 1.275) / 0.160
        pec_z = math.sin(uz * math.pi) ** 0.75
        pec_x = math.exp(-(((sa - 0.34) / 0.22) ** 2))
        sternum_cleft = 1.0 - 0.88 * math.exp(-((sa / 0.075) ** 2))
        relief += 0.0085 * pec_z * pec_x * sternum_cleft

    if 1.10 <= z <= 1.28 and sa < 0.48:
        ab_lat = math.exp(-(((sa - 0.19) / 0.13) ** 2)) * (1.0 - 0.82 * math.exp(-((sa / 0.055) ** 2)))
        tier = ((z - 1.10) / 0.18) * 3.0
        frac = tier - math.floor(tier)
        ab_dome = math.sin(frac * math.pi) ** 0.72
        relief += 0.0052 * ab_lat * ab_dome

    return relief


def build_chestplate_and_straps(body_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 1/5] Sculpting Anatomical Muscle Cuirass, Olympian Collar & Back X-Straps...", flush=True)
    bvh_body = build_torso_bvh(body_obj, x_cutoff=0.212)

    n_az = 64
    n_z = 26
    z_bot_front = 1.080
    z_bot_back = 1.095

    az_list = [(-math.pi + 2.0 * math.pi * (i / n_az)) for i in range(n_az)]
    r_grid = []
    z_grid = []

    for iu, az in enumerate(az_list):
        abs_deg = abs(math.degrees(az))
        z_t = _cuirass_top_z(abs_deg)
        ca = math.cos(az)
        z_b = z_bot_front * max(0.0, ca) + z_bot_back * max(0.0, -ca) + 1.090 * (1.0 - abs(ca))
        z_b += 0.018 * (math.sin(az) ** 2)

        r_row = []
        z_row = []
        dir_xy = Vector((math.sin(az), -math.cos(az), 0.0))
        for iv in range(n_z):
            v = iv / (n_z - 1)
            z = z_b + (z_t - z_b) * v
            c = _torso_center(z)
            r_skin = raycast_surface_radius(bvh_body, c, dir_xy, max_dist=0.35, fallback_r=0.145)
            r_arm = r_skin + 0.0125 + _muscle_relief_mm(az, z)
            r_row.append(r_arm)
            z_row.append(z)
        r_grid.append(r_row)
        z_grid.append(z_row)

    r_sm = smooth_grid_2d(r_grid, iters=3, closed_u=True, pin_edges_v=False)
    # Monotonic outward envelope so smoothing NEVER dips radius below sampled skin + relief
    for iu in range(n_az):
        for iv in range(n_z):
            r_grid[iu][iv] = max(r_grid[iu][iv] - 0.001, r_sm[iu][iv])

    pts_grid = []
    norms_grid = []
    for iu, az in enumerate(az_list):
        sa, ca = math.sin(az), math.cos(az)
        dir_xy = Vector((sa, -ca, 0.0))
        p_col = []
        for iv in range(n_z):
            z = z_grid[iu][iv]
            c = _torso_center(z)
            p = c + dir_xy * r_grid[iu][iv]
            p = enforce_bvh_clearance_point(bvh_body, p, c, dir_xy, 0.0120 + _muscle_relief_mm(az, z))
            p_col.append(p)
        pts_grid.append(p_col)

    for iu in range(n_az):
        iu_p = (iu - 1) % n_az
        iu_n = (iu + 1) % n_az
        n_col = []
        for iv in range(n_z):
            iv_p = max(0, iv - 1)
            iv_n = min(n_z - 1, iv + 1)
            t_az = pts_grid[iu_n][iv] - pts_grid[iu_p][iv]
            t_z = pts_grid[iu][iv_n] - pts_grid[iu][iv_p]
            n = t_az.cross(t_z)
            if n.length < 1e-8:
                az = az_list[iu]
                n = Vector((math.sin(az), -math.cos(az), 0.0))
            n_col.append(n.normalized())
        norms_grid.append(n_col)

    def eval_cuirass(az: float, v: float):
        az_wrapped = (az + math.pi) % (2.0 * math.pi) - math.pi
        u_f = ((az_wrapped + math.pi) / (2.0 * math.pi)) * n_az
        iu0 = int(math.floor(u_f)) % n_az
        iu1 = (iu0 + 1) % n_az
        fu = u_f - math.floor(u_f)

        v_c = max(0.0, min(1.0, v)) * (n_z - 1)
        iv0 = min(n_z - 2, int(math.floor(v_c)))
        iv1 = iv0 + 1
        fv = v_c - iv0

        p00, p10 = pts_grid[iu0][iv0], pts_grid[iu1][iv0]
        p01, p11 = pts_grid[iu0][iv1], pts_grid[iu1][iv1]
        p = (p00 * (1 - fu) + p10 * fu) * (1 - fv) + (p01 * (1 - fu) + p11 * fu) * fv

        n00, n10 = norms_grid[iu0][iv0], norms_grid[iu1][iv0]
        n01, n11 = norms_grid[iu0][iv1], norms_grid[iu1][iv1]
        n = ((n00 * (1 - fu) + n10 * fu) * (1 - fv) + (n01 * (1 - fu) + n11 * fu) * fv).normalized()
        return p, n

    def eval_cuirass_z(az: float, z_target: float):
        az_wrapped = (az + math.pi) % (2.0 * math.pi) - math.pi
        u_f = ((az_wrapped + math.pi) / (2.0 * math.pi)) * n_az
        iu0 = int(math.floor(u_f)) % n_az
        zb = z_grid[iu0][0]
        zt = z_grid[iu0][-1]
        v = (z_target - zb) / max(1e-4, zt - zb)
        return eval_cuirass(az, max(0.0, min(1.0, v)))

    # 1. Build Cuirass Obsidian Shell (closed ring wrap)
    bm_shell = bmesh.new()
    uv_s = bm_shell.loops.layers.uv.verify()
    pts_closed = pts_grid + [pts_grid[0]]
    norms_closed = norms_grid + [norms_grid[0]]
    build_quad_patch_3d(bm_shell, uv_s, pts_closed, norms_closed, uv_scale=(4.0, 2.2), mat_index=0)
    bmesh.ops.remove_doubles(bm_shell, verts=bm_shell.verts, dist=1e-4)
    obj_shell = finalize_mesh_object(
        "Armour_Chestplate_Shell",
        bm_shell,
        [mats["obsidian"], mats["leather"]],
        collection,
        solidify_thickness=0.0045,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_shell, rig_obj, body_obj=body_obj, allowed_weight_prefixes=("pelvis", "spine", "neck"))

    # 2. Build Precision Bronze Trim, Filigree Collar, Pectoral/Abdominal Ribs & Shoulder Yoke
    bm_trim = bmesh.new()

    # A) Top Perimeter Collar & Armhole Bronze Rim (complete loop around cuirass top edge)
    top_pts = [pts_grid[i][-1] for i in range(n_az)]
    top_nrm = [norms_grid[i][-1] for i in range(n_az)]
    sweep_beveled_bar_3d(bm_trim, top_pts, top_nrm, half_width=0.0040, height=0.0045, embed=0.0020, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=6.0)

    # B) Bottom Waist Edge Bronze Rim
    bot_pts = [pts_grid[i][0] for i in range(n_az)]
    bot_nrm = [norms_grid[i][0] for i in range(n_az)]
    sweep_beveled_bar_3d(bm_trim, bot_pts, bot_nrm, half_width=0.0038, height=0.0042, embed=0.0020, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=6.0)

    # C) Engraved Olympian Filigree Front V-Collar Plate (matching Details Panel 3!)
    collar_pts, collar_nrm = [], []
    for i in range(33):
        t = -1.0 + 2.0 * (i / 32.0)
        az = math.radians(t * 42.0)
        z_t = _cuirass_top_z(abs(math.degrees(az))) - 0.011
        p, n = eval_cuirass_z(az, z_t)
        collar_pts.append(p)
        collar_nrm.append(n)
    sweep_beveled_bar_3d(bm_trim, collar_pts, collar_nrm, half_width=0.0085, height=0.0042, embed=0.0018, bevel_frac=0.18, closed=False, mat_index=1, uv_v_span=1.0, uv_u_scale=-1.0)

    # D) Central Sternum Ridge Bar + V-Apex Medallion Accent
    sternum_pts, sternum_nrm = [], []
    for i in range(16):
        z = 1.105 + (1.410 - 1.105) * (i / 15.0)
        p, n = eval_cuirass_z(0.0, z)
        sternum_pts.append(p)
        sternum_nrm.append(n)
    sweep_beveled_bar_3d(bm_trim, sternum_pts, sternum_nrm, half_width=0.0034, height=0.0045, embed=0.0018, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=6.0)

    # E) Lower Pectoral Sculpted Bronze Frame Arcs (L & R)
    for side in (-1, 1):
        pec_pts, pec_nrm = [], []
        for i in range(18):
            t = i / 17.0
            az = side * math.radians(3.0 + 52.0 * t)
            z = 1.275 + 0.022 * math.sin(t * math.pi * 0.72) + 0.032 * (t ** 1.6)
            p, n = eval_cuirass_z(az, z)
            pec_pts.append(p)
            pec_nrm.append(n)
        sweep_beveled_bar_3d(bm_trim, pec_pts, pec_nrm, half_width=0.0032, height=0.0040, embed=0.0018, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)

    # F) 3 Pairs of Angled Bronze Oblique/Abdominal Ribs (wrapping around front & sides)
    for rib_z0 in (1.225, 1.170, 1.115):
        for side in (-1, 1):
            r_pts, r_nrm = [], []
            for i in range(16):
                t = i / 15.0
                az = side * math.radians(3.5 + 68.0 * t)
                z = rib_z0 + 0.016 * (t ** 1.2)
                p, n = eval_cuirass_z(az, z)
                r_pts.append(p)
                r_nrm.append(n)
            sweep_beveled_bar_3d(
                bm_trim, r_pts, r_nrm,
                half_width=0.0026, height=0.0035, embed=0.0016,
                bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
                width_fn=lambda t: 0.0028 * (1.0 - 0.35 * t),
            )

    # G) Shoulder Yoke Straps bridging chest collar to back collar (matching Details Panel 3!)
    for side in (-1, 1):
        p_f, _ = eval_cuirass_z(side * math.radians(28.0), 1.482)
        p_b, _ = eval_cuirass_z(side * math.radians(150.0), 1.476)
        yoke_pts, yoke_nrm = [], []
        for i in range(14):
            t = i / 13.0
            base = p_f * (1.0 - t) + p_b * t
            base.x += side * 0.016 * math.sin(t * math.pi)
            base.z += 0.044 * math.sin(t * math.pi)
            n_dir = Vector((side * 0.25, -math.cos(t * math.pi) * 0.55, max(0.35, math.sin(t * math.pi) * 0.90))).normalized()
            base = enforce_bvh_clearance_point(bvh_body, base, Vector((0.0, -0.025, 1.45)), n_dir, 0.0080)
            yoke_pts.append(base)
            yoke_nrm.append(n_dir)
        sweep_beveled_bar_3d(
            bm_trim, yoke_pts, yoke_nrm,
            half_width=0.0155, height=0.0052, embed=0.0022,
            bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=5.0,
        )
        add_bronze_rivet(bm_trim, yoke_pts[1], yoke_nrm[1], radius=0.0042, height=0.0035, mat_index=0)
        add_bronze_rivet(bm_trim, yoke_pts[-2], yoke_nrm[-2], radius=0.0042, height=0.0035, mat_index=0)

    # H) Rear Spine Trim + Cross-Anchor Bronze Rivets
    back_spine_pts, back_spine_nrm = [], []
    for i in range(14):
        z = 1.115 + (1.460 - 1.115) * (i / 13.0)
        p, n = eval_cuirass_z(math.pi, z)
        back_spine_pts.append(p)
        back_spine_nrm.append(n)
    sweep_beveled_bar_3d(bm_trim, back_spine_pts, back_spine_nrm, half_width=0.0032, height=0.0038, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=6.0)

    obj_trim = finalize_mesh_object(
        "Armour_Chestplate_Trim",
        bm_trim,
        [mats["bronze"], mats["filigree"]],
        collection,
    )
    bind_armour_to_rig(obj_trim, rig_obj, body_obj=body_obj, allowed_weight_prefixes=("pelvis", "spine", "neck"))

    # 3. Rear Criss-Cross Oiled-Leather Back Straps + Dorsal Center Bronze Ring/Plate (Turnaround View 4!)
    bm_straps = bmesh.new()
    for sgn in (-1, 1):
        strap_pts, strap_nrm = [], []
        for i in range(20):
            t = i / 19.0
            ang_s = math.radians(180.0 - 42.0 * sgn)
            ang_e = math.radians(180.0 + 56.0 * sgn)
            az = ang_s * (1.0 - t) + ang_e * t
            z = 1.455 * (1.0 - t) + 1.135 * t
            p, n = eval_cuirass_z(az, z)
            offset_l = 0.0035 + (0.0025 if sgn > 0 else 0.0) * math.exp(-(((t - 0.48) / 0.14) ** 2))
            strap_pts.append(p + n * offset_l)
            strap_nrm.append(n)
        sweep_beveled_bar_3d(
            bm_straps, strap_pts, strap_nrm,
            half_width=0.0155, height=0.0045, embed=0.0020,
            bevel_frac=0.24, closed=False, mat_index=0, uv_u_scale=5.0,
        )
        add_bronze_rivet(bm_straps, strap_pts[1] + strap_nrm[1] * 0.003, strap_nrm[1], radius=0.0045, height=0.0035, mat_index=1)
        add_bronze_rivet(bm_straps, strap_pts[-2] + strap_nrm[-2] * 0.003, strap_nrm[-2], radius=0.0045, height=0.0035, mat_index=1)

    p_mid, n_mid = eval_cuirass_z(math.pi, 1.305)
    add_bronze_rivet(bm_straps, p_mid + n_mid * 0.008, n_mid, radius=0.014, height=0.0055, mat_index=1)

    obj_straps = finalize_mesh_object(
        "Armour_BackStraps",
        bm_straps,
        [mats["leather"], mats["bronze"]],
        collection,
    )
    bind_armour_to_rig(obj_straps, rig_obj, body_obj=body_obj, allowed_weight_prefixes=("pelvis", "spine", "neck"))

    return [obj_shell, obj_trim, obj_straps]
