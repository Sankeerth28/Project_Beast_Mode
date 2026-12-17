#!/usr/bin/env python3
"""
Stage C3.2B — Major Chestplate Reconstruction:
True 3D Sculpted Mythological Muscle Cuirass matching Stage C2 Turnaround & Details Panel 3:
  - Deep stepped pectoral plates & sternum divide
  - Three-tier sculpted abdominal segments framed by bronze structural ribs
  - Wide Olympian filigree V-collar & bronze shoulder yoke straps
  - Visible structural breastplate/backplate side seams with oiled-leather & bronze buckle fasteners
  - Deep flared armhole arch (100% zero armpit clipping during Victory arm raises!)
  - Sculpted dorsal scapular relief + oiled-leather X-straps & bronze buckles/medallion
"""

import math
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import (
    add_bronze_rivet,
    add_rectangular_buckle,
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
    t = max(0.0, min(1.0, (z - 1.06) / 0.44))
    y_c = -0.034 * (1.0 - t) - 0.020 * t
    return Vector((0.0, y_c, z))


def _armhole_cutoff_z(abs_az_deg: float) -> float:
    # Carved deep armhole opening across |az| 50..126 deg so arms elevate 105+ deg with ZERO skin poke-through!
    if 50.0 <= abs_az_deg <= 126.0:
        t = (abs_az_deg - 50.0) / 76.0
        arch = math.sin(t * math.pi)
        return 1.498 - 0.215 * (arch ** 0.65)
    return 1.498


def _cuirass_top_z(abs_az_deg: float) -> float:
    if abs_az_deg < 38.0:
        t = abs_az_deg / 38.0
        s = t * t * (3.0 - 2.0 * t)
        return 1.422 + 0.076 * s
    elif abs_az_deg <= 126.0:
        return _armhole_cutoff_z(abs_az_deg)
    else:
        t = (abs_az_deg - 126.0) / 54.0
        s = t * t * (3.0 - 2.0 * t)
        return 1.490 - 0.012 * math.sin(s * math.pi * 0.5)


def _muscle_relief_mm(az: float, z: float) -> float:
    """
    Deep, unmistakably forged 3D anatomical muscle cuirass relief (reads clearly at mobile viewing distance):
      - Bold stepped pectoral plates with crisp lower-pec bevel shelf & central sternum divide
      - Three sculpted 6-pack abdominal plates with recessed structural grooves
      - Rear dorsal scapular shoulder-blade armour plates & central spinal groove
    """
    ca = math.cos(az)
    sa = abs(math.sin(az))
    deg = abs(math.degrees(az))

    # Rear scapular plates & lat taper
    if ca < 0.20:
        scap_z = max(0.0, min(1.0, (z - 1.24) / 0.16)) * (1.0 - max(0.0, min(1.0, (z - 1.47) / 0.06)))
        scap_x = math.exp(-(((sa - 0.42) / 0.24) ** 2))
        spine_dip = math.exp(-((sa / 0.13) ** 2))
        lumbar = 0.0040 * max(0.0, min(1.0, (1.24 - z) / 0.14)) * (1.0 - 0.7 * spine_dip)
        return (0.0085 * scap_z * scap_x * (1.0 - 0.85 * spine_dip)) + lumbar

    relief = 0.0
    # Stepped Sculpted Pectoral Armour Plates (z = 1.270 .. 1.445)
    if 1.270 <= z <= 1.445:
        uz = (z - 1.270) / 0.175
        # Sharp lower shelf rise, broad upper chest plane
        pec_shelf = (uz ** 0.42) * math.sin(uz * math.pi) ** 0.52
        pec_x = math.exp(-(((sa - 0.35) / 0.24) ** 2))
        sternum_cleft = 1.0 - 0.90 * math.exp(-((sa / 0.068) ** 2))
        relief += 0.0145 * pec_shelf * pec_x * sternum_cleft

    # 3 Crisp Anatomical Abdominal Plates (z = 1.100 .. 1.275)
    if 1.100 <= z <= 1.275 and sa < 0.50:
        ab_lat = math.exp(-(((sa - 0.19) / 0.135) ** 2)) * (1.0 - 0.85 * math.exp(-((sa / 0.052) ** 2)))
        tier = ((z - 1.100) / 0.175) * 3.0
        frac = tier - math.floor(tier)
        ab_dome = (math.sin(frac * math.pi) ** 0.58)
        relief += 0.0088 * ab_lat * ab_dome

    # Subtle Structural Side-Seam Step at |deg| ~ 88 deg (front-to-back cuirass overlap)
    if 82.0 <= deg <= 96.0:
        if deg < 88.0:
            relief += 0.0032 * (1.0 - (88.0 - deg) / 6.0)
        else:
            relief -= 0.0012

    return relief


def build_chestplate_and_straps(body_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 1/5] Reconstructing Sculpted 3D Muscle Cuirass, Side Buckles & Back X-Straps...", flush=True)
    bvh_body = build_torso_bvh(body_obj, x_cutoff=0.222)

    n_az = 72
    n_z = 30
    z_bot_front = 1.064
    z_bot_back = 1.060

    az_list = [(-math.pi + 2.0 * math.pi * (i / n_az)) for i in range(n_az)]
    r_grid = []
    z_grid = []

    for az in az_list:
        abs_deg = abs(math.degrees(az))
        z_t = _cuirass_top_z(abs_deg)
        ca = math.cos(az)
        z_b = z_bot_front * max(0.0, ca) + z_bot_back * max(0.0, -ca) + 1.076 * (1.0 - abs(ca))
        z_b += 0.014 * (math.sin(az) ** 2)

        r_row = []
        z_row = []
        dir_xy = Vector((math.sin(az), -math.cos(az), 0.0))
        for iv in range(n_z):
            v = iv / (n_z - 1)
            z = z_b + (z_t - z_b) * v
            c = _torso_center(z)
            r_skin = raycast_surface_radius(bvh_body, c, dir_xy, max_dist=0.35, fallback_r=0.148)
            pec_vic_clear = 0.0095 * math.exp(-(((abs_deg - 45.0) / 16.0) ** 2)) * math.exp(-(((z - 1.405) / 0.065) ** 2))
            r_arm = r_skin + 0.0135 + _muscle_relief_mm(az, z) + pec_vic_clear
            r_row.append(r_arm)
            z_row.append(z)
        r_grid.append(r_row)
        z_grid.append(z_row)

    r_sm = smooth_grid_2d(r_grid, iters=2, closed_u=True, pin_edges_v=False)
    for iu in range(n_az):
        for iv in range(n_z):
            r_grid[iu][iv] = max(r_grid[iu][iv] - 0.0006, r_sm[iu][iv])

    pts_grid = []
    norms_grid = []
    for iu, az in enumerate(az_list):
        sa, ca = math.sin(az), math.cos(az)
        abs_deg = abs(math.degrees(az))
        dir_xy = Vector((sa, -ca, 0.0))
        p_col = []
        for iv in range(n_z):
            z = z_grid[iu][iv]
            c = _torso_center(z)
            p = c + dir_xy * r_grid[iu][iv]
            pec_vic_clear = 0.0095 * math.exp(-(((abs_deg - 45.0) / 16.0) ** 2)) * math.exp(-(((z - 1.405) / 0.065) ** 2))
            p = enforce_bvh_clearance_point(bvh_body, p, c, dir_xy, 0.0130 + max(0.0, _muscle_relief_mm(az, z)) + pec_vic_clear)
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

    # 1. Forged Obsidian Muscle Cuirass Shell (5.5mm structural plate thickness + inner leather lining)
    bm_shell = bmesh.new()
    uv_s = bm_shell.loops.layers.uv.verify()
    build_quad_patch_3d(bm_shell, uv_s, pts_grid + [pts_grid[0]], norms_grid + [norms_grid[0]], uv_scale=(4.0, 2.2), mat_index=0)
    bmesh.ops.remove_doubles(bm_shell, verts=bm_shell.verts, dist=1e-4)
    obj_shell = finalize_mesh_object(
        "Armour_Chestplate_Shell",
        bm_shell,
        [mats["obsidian"], mats["leather"]],
        collection,
        solidify_thickness=0.0055,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_shell, rig_obj, body_obj=body_obj, allowed_weight_prefixes=("pelvis", "spine", "neck"))

    # 2. Heavy Sculpted Bronze Trim, Filigree V-Collar, Lower-Pec Frames, Abdominal Ribs & Structural Side Seams
    bm_trim = bmesh.new()

    # A) Rolled Perimeter Collar & Carved Armhole Bronze Flange (thick forged border!)
    top_pts = [pts_grid[i][-1] for i in range(n_az)]
    top_nrm = [norms_grid[i][-1] for i in range(n_az)]
    sweep_beveled_bar_3d(bm_trim, top_pts, top_nrm, half_width=0.0048, height=0.0055, embed=0.0022, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=6.0)

    # B) Lower Waist Structural Bronze Flange
    bot_pts = [pts_grid[i][0] for i in range(n_az)]
    bot_nrm = [norms_grid[i][0] for i in range(n_az)]
    sweep_beveled_bar_3d(bm_trim, bot_pts, bot_nrm, half_width=0.0046, height=0.0052, embed=0.0022, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=6.0)

    # C) Olympian Engraved Filigree V-Collar Gorget Plate + Inner Bronze Trim Border (matching Details Panel 3!)
    collar_pts, collar_nrm = [], []
    collar_low_pts, collar_low_nrm = [], []
    for i in range(41):
        t = -1.0 + 2.0 * (i / 40.0)
        az = math.radians(t * 42.0)
        z_t = _cuirass_top_z(abs(math.degrees(az))) - 0.012
        p, n = eval_cuirass_z(az, z_t)
        collar_pts.append(p)
        collar_nrm.append(n)
        p2, n2 = eval_cuirass_z(az, z_t - 0.011)
        collar_low_pts.append(p2)
        collar_low_nrm.append(n2)
    sweep_beveled_bar_3d(bm_trim, collar_pts, collar_nrm, half_width=0.0095, height=0.0048, embed=0.0020, bevel_frac=0.20, closed=False, mat_index=1, uv_v_span=1.0, uv_u_scale=5.5)
    sweep_beveled_bar_3d(bm_trim, collar_low_pts, collar_low_nrm, half_width=0.0030, height=0.0040, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)

    # D) Central Sternum Structural Bronze Keel + V-Apex Chest Medallion Boss
    sternum_pts, sternum_nrm = [], []
    for i in range(18):
        z = 1.095 + (1.410 - 1.095) * (i / 17.0)
        p, n = eval_cuirass_z(0.0, z)
        sternum_pts.append(p)
        sternum_nrm.append(n)
    sweep_beveled_bar_3d(bm_trim, sternum_pts, sternum_nrm, half_width=0.0044, height=0.0056, embed=0.0020, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=6.0)
    p_apex, n_apex = eval_cuirass_z(0.0, 1.402)
    add_bronze_rivet(bm_trim, p_apex + n_apex * 0.0035, n_apex, radius=0.0105, height=0.0050, mat_index=0)

    # E) Framed Lower Pectoral Armour Border Ribs (connect sternum cleanly to underarm flank seam!)
    for side in (-1, 1):
        pec_pts, pec_nrm = [], []
        for i in range(20):
            t = i / 19.0
            az = side * math.radians(3.0 + 78.0 * t)
            z = 1.272 + 0.018 * math.sin(t * math.pi * 0.65) + 0.024 * (t ** 1.4)
            p, n = eval_cuirass_z(az, z)
            pec_pts.append(p)
            pec_nrm.append(n)
        sweep_beveled_bar_3d(bm_trim, pec_pts, pec_nrm, half_width=0.0042, height=0.0050, embed=0.0020, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)

    # F) Three Pairs of Sculpted Abdominal Framing Bronze Ribs + Lateral Vertical Framing Bars
    for rib_z0 in (1.224, 1.168, 1.112):
        for side in (-1, 1):
            r_pts, r_nrm = [], []
            for i in range(18):
                t = i / 17.0
                az = side * math.radians(3.5 + 78.0 * t)
                z = rib_z0 + 0.016 * (t ** 1.15)
                p, n = eval_cuirass_z(az, z)
                r_pts.append(p)
                r_nrm.append(n)
            sweep_beveled_bar_3d(
                bm_trim, r_pts, r_nrm,
                half_width=0.0034, height=0.0044, embed=0.0018,
                bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
                width_fn=lambda t: 0.0036 * (1.0 - 0.30 * t),
            )

    # G) Lateral Front/Back Plate Structural Seam Bars + Dual Leather/Bronze Buckle Straps on Ribs!
    for side in (-1, 1):
        seam_pts, seam_nrm = [], []
        az_s = side * math.radians(88.0)
        for i in range(14):
            v = i / 13.0
            p, n = eval_cuirass(az_s, v)
            seam_pts.append(p)
            seam_nrm.append(n)
        sweep_beveled_bar_3d(bm_trim, seam_pts, seam_nrm, half_width=0.0038, height=0.0046, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)

    # H) Sculpted Shoulder Yoke Straps (smooth C1 trapezius arch seated flush into front & back collar!)
    for side in (-1, 1):
        p_f, n_f = eval_cuirass_z(side * math.radians(32.0), _cuirass_top_z(32.0) - 0.008)
        p_b, n_b = eval_cuirass_z(side * math.radians(144.0), _cuirass_top_z(144.0) - 0.008)
        yoke_pts, yoke_nrm = [], []
        for i in range(18):
            t = i / 17.0
            base = p_f * (1.0 - t) + p_b * t
            base.x += side * 0.015 * math.sin(t * math.pi)
            base.z += 0.038 * math.sin(t * math.pi)
            n_dir = (n_f * (1.0 - t) + n_b * t + Vector((side * 0.12, 0.0, 0.85 * math.sin(t * math.pi)))).normalized()
            # Maintain positive smooth clearance above trapezius without inward kink
            base = enforce_bvh_clearance_point(bvh_body, base, Vector((0.0, -0.024, 1.44)), n_dir, 0.0065)
            yoke_pts.append(base)
            yoke_nrm.append(n_dir)
        # Smooth yoke centerline 2 iterations while pinning endpoints inside collar rim
        for _ in range(2):
            sm_y = [yoke_pts[0]] + [0.25 * yoke_pts[k - 1] + 0.50 * yoke_pts[k] + 0.25 * yoke_pts[k + 1] for k in range(1, len(yoke_pts) - 1)] + [yoke_pts[-1]]
            yoke_pts = [enforce_bvh_clearance_point(bvh_body, pt, Vector((0.0, -0.024, 1.44)), yoke_nrm[k], 0.0060) if 0 < k < len(sm_y) - 1 else pt for k, pt in enumerate(sm_y)]
        sweep_beveled_bar_3d(
            bm_trim, yoke_pts, yoke_nrm,
            half_width=0.0155, height=0.0052, embed=0.0022,
            bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=5.0,
        )
        # Central filigree band on top of yoke strap
        sweep_beveled_bar_3d(
            bm_trim, yoke_pts[1:-1], yoke_nrm[1:-1],
            half_width=0.0080, height=0.0060, embed=0.0012,
            bevel_frac=0.20, closed=False, mat_index=1, uv_v_span=1.0, uv_u_scale=4.5,
        )
        add_bronze_rivet(bm_trim, yoke_pts[2] + yoke_nrm[2] * 0.003, yoke_nrm[2], radius=0.0042, height=0.0034, mat_index=0)
        add_bronze_rivet(bm_trim, yoke_pts[-3] + yoke_nrm[-3] * 0.003, yoke_nrm[-3], radius=0.0042, height=0.0034, mat_index=0)

    # I) Rear Spine Keel & Scapular Accent Frame
    back_spine_pts, back_spine_nrm = [], []
    for i in range(16):
        z = 1.110 + (1.468 - 1.110) * (i / 15.0)
        p, n = eval_cuirass_z(math.pi, z)
        back_spine_pts.append(p)
        back_spine_nrm.append(n)
    sweep_beveled_bar_3d(bm_trim, back_spine_pts, back_spine_nrm, half_width=0.0040, height=0.0046, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=6.0)

    obj_trim = finalize_mesh_object(
        "Armour_Chestplate_Trim",
        bm_trim,
        [mats["bronze"], mats["filigree"]],
        collection,
    )
    bind_armour_to_rig(obj_trim, rig_obj, body_obj=body_obj, allowed_weight_prefixes=("pelvis", "spine", "neck"))

    # 3. Rear Criss-Cross Oiled-Leather X-Straps + Lateral Rib Buckle Fasteners + Dorsal Bronze Medallion
    bm_straps = bmesh.new()
    for sgn in (-1, 1):
        strap_pts, strap_nrm = [], []
        for i in range(20):
            t = i / 19.0
            ang_s = math.radians(180.0 - 44.0 * sgn)
            ang_e = math.radians(180.0 + 58.0 * sgn)
            az = ang_s * (1.0 - t) + ang_e * t
            z = 1.460 * (1.0 - t) + 1.132 * t
            p, n = eval_cuirass_z(az, z)
            offset_l = 0.0040 + (0.0028 if sgn > 0 else 0.0) * math.exp(-(((t - 0.48) / 0.14) ** 2))
            strap_pts.append(p + n * offset_l)
            strap_nrm.append(n)
        sweep_beveled_bar_3d(
            bm_straps, strap_pts, strap_nrm,
            half_width=0.0175, height=0.0052, embed=0.0020,
            bevel_frac=0.24, closed=False, mat_index=0, uv_u_scale=5.0,
        )
        add_bronze_rivet(bm_straps, strap_pts[1] + strap_nrm[1] * 0.003, strap_nrm[1], radius=0.0048, height=0.0038, mat_index=1)
        add_bronze_rivet(bm_straps, strap_pts[-2] + strap_nrm[-2] * 0.003, strap_nrm[-2], radius=0.0048, height=0.0038, mat_index=1)

    p_mid, n_mid = eval_cuirass_z(math.pi, 1.305)
    add_bronze_rivet(bm_straps, p_mid + n_mid * 0.009, n_mid, radius=0.016, height=0.0062, mat_index=1)

    # Dual Oiled-Leather & Bronze Buckle Side Fasteners across structural rib seam (|deg| = 78..102)
    for side in (-1, 1):
        for z_buck in (1.165, 1.235):
            sb_pts, sb_nrm = [], []
            for k in range(8):
                t = k / 7.0
                az = side * math.radians(74.0 + 30.0 * t)
                p, n = eval_cuirass_z(az, z_buck)
                sb_pts.append(p + n * 0.0042)
                sb_nrm.append(n)
            sweep_beveled_bar_3d(
                bm_straps, sb_pts, sb_nrm,
                half_width=0.0095, height=0.0040, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
            )
            p_b, n_b = eval_cuirass_z(side * math.radians(89.0), z_buck)
            add_rectangular_buckle(
                bm_straps, p_b + n_b * 0.0055, n_b, Vector((0.0, 1.0, 0.0)),
                half_len=0.0085, half_width=0.0110, bar_radius=0.0020, mat_index=1,
            )

    obj_straps = finalize_mesh_object(
        "Armour_BackStraps",
        bm_straps,
        [mats["leather"], mats["bronze"]],
        collection,
    )
    bind_armour_to_rig(obj_straps, rig_obj, body_obj=body_obj, allowed_weight_prefixes=("pelvis", "spine", "neck"))

    return [obj_shell, obj_trim, obj_straps]
