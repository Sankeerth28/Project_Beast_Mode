#!/usr/bin/env python3
"""
Stage C3.2B — Three-Tier Layered Shoulder Pauldrons Reconstruction:
Matches Stage C2 Turnaround & Details Panel 3:
  - Broad domed Upper Shoulder Cop (Lame 0) sitting cleanly over acromion & deltoid cap
  - Two bold overlapping shingled lames (Lame 1 & Lame 2) with 5mm plate thickness
  - Prominent beveled bronze trim borders, engraved filigree brow frieze, forged dome rivets
  - Oiled-leather under-strap attachment cleanly bridging toward chestplate shoulder yoke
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


def _build_single_side_pauldrons(side: int, body_obj, rig_obj, mats: dict, collection):
    side_tag = "L" if side > 0 else "R"
    tag = side_tag.lower()
    bvh_arm = build_filtered_bvh(body_obj, include_prefixes=(f"upperarm_{tag}", f"clavicle_{tag}"))
    upperarm_b = rig_obj.data.bones[f"upperarm_{tag}"]
    clav_b = rig_obj.data.bones[f"clavicle_{tag}"]

    u_head = upperarm_b.head_local.copy()
    u_tail = upperarm_b.tail_local.copy()
    arm_axis = (u_tail - u_head).normalized()

    # Stage C2 3-Tier Overlapping Layered Pauldrons (broader acromion cap + bold shingled plates!)
    tiers = [
        # (s_top, s_bot, span_deg, r_offset, use_filigree_top, weight_clav, weight_arm)
        (-0.036, 0.058, 94.0, 0.020, True,  0.50, 0.50),
        ( 0.030, 0.106, 86.0, 0.026, False, 0.15, 0.85),
        ( 0.080, 0.154, 78.0, 0.031, False, 0.00, 1.00),
    ]

    created = []
    out_hint = Vector((side * 0.92, 0.0, 0.38)).normalized()
    e_out = (out_hint - arm_axis * out_hint.dot(arm_axis)).normalized()
    e_fwd = Vector((0.0, -1.0, 0.0))
    e_fwd = (e_fwd - arm_axis * e_fwd.dot(arm_axis) - e_out * e_fwd.dot(e_out)).normalized()
    e_out = e_fwd.cross(arm_axis).normalized()
    if e_out.x * side < 0:
        e_out = -e_out

    lame0_top_anchor = None

    for t_idx, (s_top, s_bot, span_deg, r_off, has_filigree, w_clav, w_arm) in enumerate(tiers):
        nu = 24
        nv = 12
        r_grid = []
        pts_grid = []

        for iu in range(nu):
            u_norm = -1.0 + 2.0 * (iu / (nu - 1))
            ang = math.radians(u_norm * span_deg)
            rad_dir = (e_out * math.cos(ang) + e_fwd * (-math.sin(ang))).normalized()

            r_row = []
            for iv in range(nv):
                v = iv / (nv - 1)
                corner_taper = 0.007 * (u_norm ** 4)
                s = (s_top + corner_taper) * (1.0 - v) + (s_bot - corner_taper * 0.5) * v
                axis_pt = u_head + arm_axis * s
                r_skin = raycast_surface_radius(bvh_arm, axis_pt, rad_dir, max_dist=0.19, fallback_r=0.076)
                # Pronounced anatomical dome & crisp shingle step
                dome = (0.0065 if t_idx == 0 else 0.0035) * (1.0 - 0.5 * u_norm * u_norm) * math.sin(v * math.pi)
                shingle_flare = 0.0062 * (v ** 1.25)
                r_row.append(r_skin + r_off + dome + shingle_flare)
            r_grid.append(r_row)

        r_sm = smooth_grid_2d(r_grid, iters=5, closed_u=False, pin_edges_v=False)
        for iu in range(nu):
            for iv in range(nv):
                r_grid[iu][iv] = max(r_grid[iu][iv] - 0.0008, r_sm[iu][iv])

        r_cleared = []
        for iu in range(nu):
            u_norm = -1.0 + 2.0 * (iu / (nu - 1))
            ang = math.radians(u_norm * span_deg)
            rad_dir = (e_out * math.cos(ang) + e_fwd * (-math.sin(ang))).normalized()
            r_col = []
            for iv in range(nv):
                v = iv / (nv - 1)
                corner_taper = 0.007 * (u_norm ** 4)
                s = (s_top + corner_taper) * (1.0 - v) + (s_bot - corner_taper * 0.5) * v
                axis_pt = u_head + arm_axis * s
                p = axis_pt + rad_dir * r_grid[iu][iv]
                p = enforce_bvh_clearance_point(bvh_arm, p, axis_pt, rad_dir, r_off + 0.003 * v)
                r_col.append(max(r_grid[iu][iv], (p - axis_pt).dot(rad_dir)))
            r_cleared.append(r_col)
        r_cleared_sm = smooth_grid_2d(r_cleared, iters=6, closed_u=False, pin_edges_v=False)

        for iu in range(nu):
            u_norm = -1.0 + 2.0 * (iu / (nu - 1))
            ang = math.radians(u_norm * span_deg)
            rad_dir = (e_out * math.cos(ang) + e_fwd * (-math.sin(ang))).normalized()
            p_col = []
            for iv in range(nv):
                v = iv / (nv - 1)
                corner_taper = 0.007 * (u_norm ** 4)
                s = (s_top + corner_taper) * (1.0 - v) + (s_bot - corner_taper * 0.5) * v
                axis_pt = u_head + arm_axis * s
                r_fin = max(r_cleared[iu][iv], r_cleared_sm[iu][iv])
                p_col.append(axis_pt + rad_dir * r_fin)
            pts_grid.append(p_col)

        norms_grid = []
        for iu in range(nu):
            iu0, iu1 = max(0, iu - 1), min(nu - 1, iu + 1)
            n_col = []
            for iv in range(nv):
                iv0, iv1 = max(0, iv - 1), min(nv - 1, iv + 1)
                tu = pts_grid[iu1][iv] - pts_grid[iu0][iv]
                tv = pts_grid[iu][iv1] - pts_grid[iu][iv0]
                n = tu.cross(tv)
                if n.dot(e_out) < 0.0:
                    n = -n
                n_col.append(n.normalized())
            norms_grid.append(n_col)

        if t_idx == 0:
            lame0_top_anchor = (pts_grid[nu // 2][0], norms_grid[nu // 2][0])

        bm_lame = bmesh.new()
        uv_l = bm_lame.loops.layers.uv.verify()
        build_quad_patch_3d(bm_lame, uv_l, pts_grid, norms_grid, uv_scale=(2.4, 1.3), mat_index=0)
        obj_lame = finalize_mesh_object(
            f"Armour_Pauldron_{side_tag}_Lame{t_idx}",
            bm_lame,
            [mats["obsidian"], mats["leather"]],
            collection,
            solidify_thickness=0.0052,
            solidify_offset=-1.0,
            mat_offset=1,
        )

        bm_trim = bmesh.new()
        bot_pts = [pts_grid[i][-1] for i in range(nu)]
        bot_nrm = [norms_grid[i][-1] for i in range(nu)]
        sweep_beveled_bar_3d(bm_trim, bot_pts, bot_nrm, half_width=0.0042, height=0.0048, embed=0.0020, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)

        for edge_iu in (0, nu - 1):
            e_pts = [pts_grid[edge_iu][j] for j in range(nv)]
            e_nrm = [norms_grid[edge_iu][j] for j in range(nv)]
            sweep_beveled_bar_3d(bm_trim, e_pts, e_nrm, half_width=0.0034, height=0.0040, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)

        if has_filigree:
            top_pts = [pts_grid[i][0] for i in range(nu)]
            top_nrm = [norms_grid[i][0] for i in range(nu)]
            sweep_beveled_bar_3d(bm_trim, top_pts, top_nrm, half_width=0.0044, height=0.0050, embed=0.0020, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)
            fil_pts = [pts_grid[i][3] for i in range(nu)]
            fil_nrm = [norms_grid[i][3] for i in range(nu)]
            sweep_beveled_bar_3d(bm_trim, fil_pts, fil_nrm, half_width=0.0085, height=0.0044, embed=0.0016, bevel_frac=0.18, closed=False, mat_index=1, uv_v_span=1.0, uv_u_scale=4.5)
            # Leather attachment strap tucked cleanly inside Lame 0 under-lip toward shoulder yoke
            p_in = pts_grid[nu // 2][1] - e_out * 0.010
            p_med = Vector((side * 0.132, -0.022, 1.466))
            st_pts = [p_in * (1.0 - t) + p_med * t for t in (0.0, 0.35, 0.70, 1.0)]
            st_nrm = [Vector((side * 0.3, -0.1, 0.95)).normalized() for _ in st_pts]
            sweep_beveled_bar_3d(bm_trim, st_pts, st_nrm, half_width=0.012, height=0.0036, embed=0.0018, bevel_frac=0.22, closed=False, mat_index=2, uv_u_scale=6.0)
            add_bronze_rivet(bm_trim, st_pts[1] + st_nrm[1] * 0.0025, st_nrm[1], radius=0.0038, height=0.0030, mat_index=0)

        add_bronze_rivet(bm_trim, pts_grid[2][nv // 2], norms_grid[2][nv // 2], radius=0.0038, height=0.0032, mat_index=0)
        add_bronze_rivet(bm_trim, pts_grid[nu - 3][nv // 2], norms_grid[nu - 3][nv // 2], radius=0.0038, height=0.0032, mat_index=0)

        obj_trim = finalize_mesh_object(
            f"Armour_Pauldron_{side_tag}_Trim{t_idx}",
            bm_trim,
            [mats["bronze"], mats["filigree"], mats["leather"]],
            collection,
        )

        w_dict = {}
        if w_clav > 0.0:
            w_dict[clav_b.name] = w_clav
        if w_arm > 0.0:
            w_dict[upperarm_b.name] = w_arm
        bind_armour_to_rig(obj_lame, rig_obj, weight_override_bones=w_dict)
        bind_armour_to_rig(obj_trim, rig_obj, weight_override_bones=w_dict)
        created.extend([obj_lame, obj_trim])

    return created


def build_pauldrons(body_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 2/5] Sculpting 3-Tier Overlapping Shoulder Pauldrons (L & R)...", flush=True)
    objs = []
    objs.extend(_build_single_side_pauldrons(+1, body_obj, rig_obj, mats, collection))
    objs.extend(_build_single_side_pauldrons(-1, body_obj, rig_obj, mats, collection))
    return objs
