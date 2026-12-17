#!/usr/bin/env python3
"""
Stage C3.2 — Engraved Forearm Vambraces (with Dorsal Feather/Palmette Bronze Relief),
Fingerless Oiled-Leather Combat Wraps & Sculpted Obsidian/Bronze Knuckle Guards
(matching Stage C2 Turnaround & Details Panel 3).
"""

import math
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import (
    add_bronze_rivet,
    bind_armour_to_rig,
    build_filtered_bvh,
    build_quad_patch_3d,
    enforce_bvh_clearance_point,
    finalize_mesh_object,
    raycast_surface_radius,
    smooth_grid_2d,
    sweep_beveled_bar_3d,
)


def _build_arm_frame(arm_axis: Vector, side: int):
    """Build deterministic orthonormal frame (e_dorsal, e_thumb, arm_axis) around forearm/hand."""
    dorsal_hint = Vector((side * 0.88, -0.34, 0.32)).normalized()
    e_dorsal = (dorsal_hint - arm_axis * dorsal_hint.dot(arm_axis)).normalized()
    e_thumb = arm_axis.cross(e_dorsal).normalized()
    # Ensure e_thumb points generally forward/medially toward thumb/wrist (-Y / +Z)
    if e_thumb.dot(Vector((0.0, -0.6, 0.8))) < 0.0:
        e_thumb = -e_thumb
    return e_dorsal, e_thumb


def _build_single_gauntlet(side: int, body_obj, rig_obj, mats: dict, collection):
    side_tag = "L" if side > 0 else "R"
    tag = side_tag.lower()
    bvh_body = build_filtered_bvh(body_obj, include_prefixes=(f"lowerarm_{tag}", f"hand_{tag}", f"thumb_{tag}", f"f_{tag}"))
    lower_b = rig_obj.data.bones[f"lowerarm_{tag}"]
    hand_b = rig_obj.data.bones[f"hand_{tag}"]

    l_head = lower_b.head_local.copy()
    l_tail = lower_b.tail_local.copy()
    arm_vec = l_tail - l_head
    arm_len = arm_vec.length
    arm_axis = arm_vec.normalized()
    e_dorsal, e_thumb = _build_arm_frame(arm_axis, side)

    # 1. Forearm Vambrace Obsidian Shell (s = 0.025 elbow shield .. arm_len - 0.010 wrist cuff)
    nu = 22
    nv = 14
    span_deg = 118.0  # Covers 236 deg of forearm (outer, front, rear), clean strap opening on inner arm
    s0 = 0.036
    s1 = arm_len - 0.010

    r_grid = []
    s_grid = []
    for iu in range(nu):
        u_norm = -1.0 + 2.0 * (iu / (nu - 1))
        ang = math.radians(u_norm * span_deg)
        rad_dir = (e_dorsal * math.cos(ang) + e_thumb * math.sin(ang)).normalized()

        # Pointed mythological elbow peak along dorsal crest (u_norm == 0)
        elbow_peak = 0.022 * math.exp(-((u_norm / 0.42) ** 2))
        s_start = s0 - elbow_peak
        s_end = s1 + 0.005 * (1.0 - u_norm * u_norm)

        r_row = []
        s_row = []
        for iv in range(nv):
            v = iv / (nv - 1)
            s = s_start * (1.0 - v) + s_end * v
            axis_pt = l_head + arm_axis * s
            r_skin = raycast_surface_radius(bvh_body, axis_pt, rad_dir, max_dist=0.16, fallback_r=0.042)
            # Crisp anatomical taper & wrist cuff flare
            cuff_flare = 0.0035 * ((1.0 - v) ** 2) + 0.0025 * (v ** 3)
            r_row.append(r_skin + 0.0055 + cuff_flare)
            s_row.append(s)
        r_grid.append(r_row)
        s_grid.append(s_row)

    r_grid = smooth_grid_2d(r_grid, iters=3, closed_u=False, pin_edges_v=False)

    pts_grid = []
    for iu in range(nu):
        u_norm = -1.0 + 2.0 * (iu / (nu - 1))
        ang = math.radians(u_norm * span_deg)
        rad_dir = (e_dorsal * math.cos(ang) + e_thumb * math.sin(ang)).normalized()
        pts_grid.append([l_head + arm_axis * s_grid[iu][iv] + rad_dir * r_grid[iu][iv] for iv in range(nv)])

    norms_grid = []
    for iu in range(nu):
        iu0, iu1 = max(0, iu - 1), min(nu - 1, iu + 1)
        n_col = []
        for iv in range(nv):
            iv0, iv1 = max(0, iv - 1), min(nv - 1, iv + 1)
            tu = pts_grid[iu1][iv] - pts_grid[iu0][iv]
            tv = pts_grid[iu][iv1] - pts_grid[iu][iv0]
            n = tu.cross(tv)
            if n.dot(e_dorsal) < 0.0:
                n = -n
            n_col.append(n.normalized())
        norms_grid.append(n_col)

    def eval_vambrace(u_norm: float, v: float):
        uf = max(0.0, min(1.0, (u_norm + 1.0) * 0.5)) * (nu - 1)
        vf = max(0.0, min(1.0, v)) * (nv - 1)
        iu0, iv0 = min(nu - 2, int(uf)), min(nv - 2, int(vf))
        fu, fv = uf - iu0, vf - iv0
        p = (pts_grid[iu0][iv0] * (1 - fu) + pts_grid[iu0 + 1][iv0] * fu) * (1 - fv) + (
            pts_grid[iu0][iv0 + 1] * (1 - fu) + pts_grid[iu0 + 1][iv0 + 1] * fu
        ) * fv
        n = ((norms_grid[iu0][iv0] * (1 - fu) + norms_grid[iu0 + 1][iv0] * fu) * (1 - fv) + (
            norms_grid[iu0][iv0 + 1] * (1 - fu) + norms_grid[iu0 + 1][iv0 + 1] * fu
        ) * fv).normalized()
        return p, n

    bm_vam = bmesh.new()
    uv_v = bm_vam.loops.layers.uv.verify()
    build_quad_patch_3d(bm_vam, uv_v, pts_grid, norms_grid, uv_scale=(2.2, 2.0), mat_index=0)
    obj_vam = finalize_mesh_object(
        f"Armour_Gauntlet_{side_tag}_Vambrace",
        bm_vam,
        [mats["obsidian"], mats["leather"]],
        collection,
        solidify_thickness=0.0036,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_vam, rig_obj, rigid_bone=lower_b.name)

    # 2. Vambrace Beveled Bronze Borders, Dorsal Palmette/Feather Filigree & Inner Leather Straps
    bm_trim = bmesh.new()
    # Elbow edge, wrist edge, front & rear vertical rails
    sweep_beveled_bar_3d(
        bm_trim,
        [pts_grid[i][0] for i in range(nu)],
        [norms_grid[i][0] for i in range(nu)],
        half_width=0.0030, height=0.0036, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
    )
    sweep_beveled_bar_3d(
        bm_trim,
        [pts_grid[i][-1] for i in range(nu)],
        [norms_grid[i][-1] for i in range(nu)],
        half_width=0.0032, height=0.0038, embed=0.0016, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
    )
    for edge_iu in (0, nu - 1):
        sweep_beveled_bar_3d(
            bm_trim,
            [pts_grid[edge_iu][j] for j in range(nv)],
            [norms_grid[edge_iu][j] for j in range(nv)],
            half_width=0.0026, height=0.0032, embed=0.0015, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0,
        )

    # Sculpted 3D Dorsal Feather / Palmette Relief (matching Details Panel 3!)
    spine_pts, spine_nrm = [], []
    for k in range(14):
        t = k / 13.0
        p, n = eval_vambrace(0.0, 0.14 + 0.72 * t)
        spine_pts.append(p)
        spine_nrm.append(n)
    sweep_beveled_bar_3d(
        bm_trim, spine_pts, spine_nrm,
        half_width=0.0028, height=0.0044, embed=0.0014, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=8.0,
        width_fn=lambda t: 0.0030 * (1.0 - 0.35 * t),
    )

    # 4 pairs of arched palmette/feather fronds sweeping smoothly from dorsal centerline outward
    for pair_idx in range(4):
        v_base = 0.22 + 0.145 * pair_idx
        len_u = 0.48 - 0.055 * pair_idx
        for sgn in (-1, 1):
            f_pts, f_nrm = [], []
            for k in range(10):
                t = k / 9.0
                u_val = sgn * (0.04 + len_u * t)
                v_val = v_base - 0.085 * math.sin(t * math.pi * 0.78) - 0.03 * t
                p, n = eval_vambrace(u_val, v_val)
                f_pts.append(p)
                f_nrm.append(n)
            sweep_beveled_bar_3d(
                bm_trim, f_pts, f_nrm,
                half_width=0.0024, height=0.0038, embed=0.0012, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=9.0,
                width_fn=lambda t: 0.0026 * (1.0 - 0.55 * (t ** 1.3)),
            )

    # Subtle filigree border ribbon framing dorsal crest
    for sgn in (-1, 1):
        c_pts, c_nrm = [], []
        for k in range(12):
            t = k / 11.0
            u_val = sgn * (0.56 * math.sin(t * math.pi * 0.85))
            v_val = 0.10 + 0.76 * t
            p, n = eval_vambrace(u_val, v_val)
            c_pts.append(p)
            c_nrm.append(n)
        sweep_beveled_bar_3d(
            bm_trim, c_pts, c_nrm,
            half_width=0.0025, height=0.0032, embed=0.0012, bevel_frac=0.20, closed=False, mat_index=1, uv_u_scale=8.0,
        )

    # Inner forearm oiled-leather fastener straps (2 snug horizontal straps across inner opening)
    for v_strap in (0.32, 0.68):
        st_pts, st_nrm = [], []
        s_ax = s0 * (1.0 - v_strap) + s1 * v_strap
        axis_pt = l_head + arm_axis * s_ax
        for k in range(12):
            t = k / 11.0
            ang = math.radians(span_deg + (360.0 - 2.0 * span_deg) * t)
            rad_dir = (e_dorsal * math.cos(ang) + e_thumb * math.sin(ang)).normalized()
            r_skin = min(0.052, raycast_surface_radius(bvh_body, axis_pt, rad_dir, max_dist=0.085, fallback_r=0.034))
            st_pts.append(axis_pt + rad_dir * (r_skin + 0.0032))
            st_nrm.append(rad_dir)
        sweep_beveled_bar_3d(
            bm_trim, st_pts, st_nrm,
            half_width=0.0080, height=0.0032, embed=0.0015, bevel_frac=0.22, closed=False, mat_index=2, uv_u_scale=6.0,
        )
        add_bronze_rivet(bm_trim, st_pts[0] + st_nrm[0] * 0.0025, st_nrm[0], radius=0.0028, height=0.0024, mat_index=0)
        add_bronze_rivet(bm_trim, st_pts[-1] + st_nrm[-1] * 0.0025, st_nrm[-1], radius=0.0028, height=0.0024, mat_index=0)

    obj_vtrim = finalize_mesh_object(
        f"Armour_Gauntlet_{side_tag}_Trim",
        bm_trim,
        [mats["bronze"], mats["filigree"], mats["leather"]],
        collection,
    )
    bind_armour_to_rig(obj_vtrim, rig_obj, rigid_bone=lower_b.name)

    # 3. Fingerless Oiled-Leather Combat Hand Wrap + Sculpted Obsidian/Bronze Knuckle Plate (`hand_{tag}`)
    h_head = hand_b.head_local.copy()
    h_tail = hand_b.tail_local.copy()
    h_axis = (h_tail - h_head).normalized()
    he_dorsal, he_thumb = _build_arm_frame(h_axis, side)

    # A) Fitted Oiled-Leather Metacarpal Glove Wrap (leaves fingers & thumb cleanly exposed!)
    bvh_hand = build_filtered_bvh(body_obj, include_prefixes=(f"hand_{tag}",))
    nu_h = 20
    nv_h = 8
    hr_grid = []
    for iu in range(nu_h):
        ang = 2.0 * math.pi * (iu / nu_h)
        rad_dir = (he_dorsal * math.cos(ang) + he_thumb * math.sin(ang)).normalized()
        row = []
        for iv in range(nv_h):
            v = iv / (nv_h - 1)
            s_h = -0.012 + 0.074 * v
            axis_pt = h_head + h_axis * s_h
            r_skin = raycast_surface_radius(bvh_hand, axis_pt, rad_dir, max_dist=0.10, fallback_r=0.032)
            row.append(r_skin + 0.0042)
        hr_grid.append(row)
    hr_grid = smooth_grid_2d(hr_grid, iters=3, closed_u=True, pin_edges_v=False)

    hpts, hnorms = [], []
    for iu in range(nu_h):
        ang = 2.0 * math.pi * (iu / nu_h)
        rad_dir = (he_dorsal * math.cos(ang) + he_thumb * math.sin(ang)).normalized()
        col_p, col_n = [], []
        for iv in range(nv_h):
            s_h = -0.012 + 0.074 * (iv / (nv_h - 1))
            axis_pt = h_head + h_axis * s_h
            p = axis_pt + rad_dir * hr_grid[iu][iv]
            p = enforce_bvh_clearance_point(bvh_hand, p, axis_pt, rad_dir, 0.0040)
            col_p.append(p)
            col_n.append(rad_dir)
        hpts.append(col_p)
        hnorms.append(col_n)

    bm_glove = bmesh.new()
    uv_g = bm_glove.loops.layers.uv.verify()
    build_quad_patch_3d(bm_glove, uv_g, hpts + [hpts[0]], hnorms + [hnorms[0]], uv_scale=(2.0, 1.2), mat_index=0)
    bmesh.ops.remove_doubles(bm_glove, verts=bm_glove.verts, dist=1e-4)
    obj_glove = finalize_mesh_object(
        f"Armour_Gauntlet_{side_tag}_HandWrap",
        bm_glove,
        [mats["leather"]],
        collection,
        solidify_thickness=0.0024,
        solidify_offset=-1.0,
        mat_offset=0,
    )
    bind_armour_to_rig(obj_glove, rig_obj, body_obj=body_obj)

    # B) Dorsal Armored Obsidian + Bronze Knuckle Plate (rigid hand bone!)
    kn_u = 10
    kn_v = 7
    kpts, knorms = [], []
    for iu in range(kn_u):
        u_n = -1.0 + 2.0 * (iu / (kn_u - 1))
        ang = math.radians(u_n * 62.0)
        rad_dir = (he_dorsal * math.cos(ang) + he_thumb * math.sin(ang)).normalized()
        p_col, n_col = [], []
        for iv in range(kn_v):
            v = iv / (kn_v - 1)
            s_h = 0.006 + 0.056 * v
            axis_pt = h_head + h_axis * s_h
            r_skin = min(raycast_surface_radius(bvh_body, axis_pt, rad_dir, max_dist=0.10, fallback_r=0.026), 0.042)
            ridge = 0.0026 * (1.0 - abs(u_n)) * math.sin(v * math.pi)
            p_col.append(axis_pt + rad_dir * (r_skin + 0.0068 + ridge))
            n_col.append(rad_dir)
        kpts.append(p_col)
        knorms.append(n_col)

    bm_knuck = bmesh.new()
    uv_k = bm_knuck.loops.layers.uv.verify()
    build_quad_patch_3d(bm_knuck, uv_k, kpts, knorms, uv_scale=(1.4, 1.0), mat_index=0)
    # Bronze knuckle rim bars
    sweep_beveled_bar_3d(
        bm_knuck, [kpts[i][-1] for i in range(kn_u)], [knorms[i][-1] for i in range(kn_u)],
        half_width=0.0024, height=0.0030, embed=0.0014, bevel_frac=0.22, closed=False, mat_index=1, uv_u_scale=8.0,
    )
    sweep_beveled_bar_3d(
        bm_knuck, [kpts[i][0] for i in range(kn_u)], [knorms[i][0] for i in range(kn_u)],
        half_width=0.0022, height=0.0028, embed=0.0014, bevel_frac=0.22, closed=False, mat_index=1, uv_u_scale=8.0,
    )
    obj_knuck = finalize_mesh_object(
        f"Armour_Gauntlet_{side_tag}_KnucklePlate",
        bm_knuck,
        [mats["obsidian"], mats["bronze"]],
        collection,
        solidify_thickness=0.0028,
        solidify_offset=-1.0,
        mat_offset=0,
    )
    bind_armour_to_rig(obj_knuck, rig_obj, rigid_bone=hand_b.name)

    return [obj_vam, obj_vtrim, obj_glove, obj_knuck]


def build_gauntlets(body_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 3/5] Sculpting Engraved Palmette Vambraces & Fingerless Gauntlets (L & R)...", flush=True)
    objs = []
    objs.extend(_build_single_gauntlet(+1, body_obj, rig_obj, mats, collection))
    objs.extend(_build_single_gauntlet(-1, body_obj, rig_obj, mats, collection))
    return objs
