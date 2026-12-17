#!/usr/bin/env python3
"""
Stage C3.2 — Knee Cops (Poleyns), Contoured Shin Greaves with Bronze Keel Ridge,
and Laced/Buckled Oiled-Leather Mythological Combat Boots
(matching Stage C2 Turnaround Views 1-4).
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


def tuck_trousers_inside_boots(trousers_obj, rig_obj):
    """Tuck lower trouser calves (`z < 0.372`) strictly inside the boot collar so skin never pokes out above boots."""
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
        if v.co.z < 0.372:
            c = _closest_calf_xy(v.co)
            d_xy = Vector((v.co.x - c.x, v.co.y - c.y, 0.0))
            if d_xy.length > 0.015:
                w = max(0.0, min(1.0, (0.372 - v.co.z) / 0.14))
                pull = 0.008 + 0.007 * w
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

    # =========================================================================
    # 1. SCULPTED KNEE COP (POLEYN) — Diamond/Shield Obsidian + Bronze Keel
    # =========================================================================
    nu_k, nv_k = 16, 10
    rk_grid, sk_grid = [], []
    for iu in range(nu_k):
        u_n = -1.0 + 2.0 * (iu / (nu_k - 1))
        ang = math.radians(u_n * 64.0)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        s_top = -0.044 + 0.020 * (u_n * u_n)
        s_bot = 0.056 - 0.022 * (u_n * u_n)
        r_row, s_row = [], []
        for iv in range(nv_k):
            v = iv / (nv_k - 1)
            s = s_top * (1.0 - v) + s_bot * v
            ax_pt = c_head + shin_axis * s
            r_skin = max(
                raycast_surface_radius(bvh_body, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.055),
                raycast_surface_radius(bvh_ref, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.055),
            )
            dome = 0.011 * (1.0 - 0.55 * abs(u_n)) * math.sin(v * math.pi)
            r_row.append(r_skin + 0.0115 + dome)
            s_row.append(s)
        rk_grid.append(r_row)
        sk_grid.append(s_row)
    rk_grid = smooth_grid_2d(rk_grid, iters=2, closed_u=False, pin_edges_v=False)

    k_pts, k_nrms = [], []
    for iu in range(nu_k):
        u_n = -1.0 + 2.0 * (iu / (nu_k - 1))
        ang = math.radians(u_n * 64.0)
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
        solidify_thickness=0.0040,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_knee, rig_obj, weight_override_bones={calf_b.name: 0.68, thigh_b.name: 0.32})

    bm_ktrim = bmesh.new()
    sweep_beveled_bar_3d(bm_ktrim, [k_pts[i][0] for i in range(nu_k)], [k_nrms[i][0] for i in range(nu_k)], half_width=0.0028, height=0.0034, embed=0.0014, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_ktrim, [k_pts[i][-1] for i in range(nu_k)], [k_nrms[i][-1] for i in range(nu_k)], half_width=0.0028, height=0.0034, embed=0.0014, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_ktrim, [k_pts[nu_k // 2][j] for j in range(nv_k)], [k_nrms[nu_k // 2][j] for j in range(nv_k)], half_width=0.0028, height=0.0038, embed=0.0014, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)
    add_bronze_rivet(bm_ktrim, k_pts[2][nv_k // 2], k_nrms[2][nv_k // 2], radius=0.0034, height=0.0028, mat_index=0)
    add_bronze_rivet(bm_ktrim, k_pts[nu_k - 3][nv_k // 2], k_nrms[nu_k - 3][nv_k // 2], radius=0.0034, height=0.0028, mat_index=0)
    obj_ktrim = finalize_mesh_object(f"Armour_KneeCop_{side_tag}_Trim", bm_ktrim, [mats["bronze"]], collection)
    bind_armour_to_rig(obj_ktrim, rig_obj, weight_override_bones={calf_b.name: 0.68, thigh_b.name: 0.32})
    created.extend([obj_knee, obj_ktrim])

    # =========================================================================
    # 2. CONTOURED SHIN GREAVES + BRONZE KEEL RIDGE & REAR CALF STRAPS
    # =========================================================================
    nu_g, nv_g = 22, 16
    span_g_deg = 92.0
    sg0 = 0.042
    sg1 = shin_len - 0.048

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
            keel = 0.0055 * math.exp(-((u_n / 0.28) ** 2))
            row.append(r_skin + 0.0112 + keel)
        rg_grid.append(row)
    rg_sm = smooth_grid_2d(rg_grid, iters=3, closed_u=False, pin_edges_v=False)
    for iu in range(nu_g):
        for iv in range(nv_g):
            rg_grid[iu][iv] = max(rg_grid[iu][iv] - 0.001, rg_sm[iu][iv])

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
            p = ax_pt + rad_dir * rg_grid[iu][iv]
            p = enforce_bvh_clearance_point(bvh_ref, p, ax_pt, rad_dir, 0.0105)
            p_col.append(p)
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
        solidify_thickness=0.0038,
        solidify_offset=-1.0,
        mat_offset=1,
    )
    bind_armour_to_rig(obj_greave, rig_obj, rigid_bone=calf_b.name)

    bm_gtrim = bmesh.new()
    sweep_beveled_bar_3d(bm_gtrim, [g_pts[i][0] for i in range(nu_g)], [g_nrms[i][0] for i in range(nu_g)], half_width=0.0030, height=0.0036, embed=0.0015, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_gtrim, [g_pts[i][-1] for i in range(nu_g)], [g_nrms[i][-1] for i in range(nu_g)], half_width=0.0030, height=0.0036, embed=0.0015, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    for edge_iu in (0, nu_g - 1):
        sweep_beveled_bar_3d(bm_gtrim, [g_pts[edge_iu][j] for j in range(nv_g)], [g_nrms[edge_iu][j] for j in range(nv_g)], half_width=0.0028, height=0.0034, embed=0.0014, bevel_frac=0.22, closed=False, mat_index=0, uv_u_scale=7.0)
    sweep_beveled_bar_3d(bm_gtrim, [g_pts[nu_g // 2][j] for j in range(nv_g)], [g_nrms[nu_g // 2][j] for j in range(nv_g)], half_width=0.0030, height=0.0040, embed=0.0015, bevel_frac=0.20, closed=False, mat_index=0, uv_u_scale=7.0)

    obj_gtrim = finalize_mesh_object(f"Armour_Greave_{side_tag}_Trim", bm_gtrim, [mats["bronze"]], collection)
    bind_armour_to_rig(obj_gtrim, rig_obj, rigid_bone=calf_b.name)
    created.extend([obj_greave, obj_gtrim])

    # =========================================================================
    # 3. MYTHOLOGICAL OILED-LEATHER COMBAT BOOTS + DOUBLE ANKLE STRAPS & SOLE
    # =========================================================================
    # A) Boot Calf/Ankle Shaft (tucked cleanly inside front shin greave; top overlaps trouser hem cleanly!)
    nu_b, nv_b = 24, 14
    sb0 = 0.115            # Top collar z ~ 0.425 (overlaps trouser hem cleanly, zero bare calf skin!)
    sb1 = shin_len - 0.005 # Ankle base z ~ 0.095
    rb_grid = []
    for iu in range(nu_b):
        ang = 2.0 * math.pi * (iu / nu_b)
        rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
        row = []
        for iv in range(nv_b):
            v = iv / (nv_b - 1)
            s = sb0 * (1.0 - v) + sb1 * v
            ax_pt = c_head + shin_axis * s
            r_skin = raycast_surface_radius(bvh_body, ax_pt, rad_dir, max_dist=0.16, fallback_r=0.044)
            # Subtle rolled leather cuff collar at top edge (v < 0.14)
            cuff = 0.0035 * max(0.0, 1.0 - v / 0.14)
            row.append(r_skin + 0.0052 + cuff)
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
        solidify_thickness=0.0032,
        solidify_offset=-1.0,
        mat_offset=0,
    )
    bind_armour_to_rig(obj_shaft, rig_obj, rigid_bone=calf_b.name)
    created.append(obj_shaft)

    # Boot Shaft Double Horizontal Bronze Buckle Straps (View 4 rear & side detail!)
    bm_bstraps = bmesh.new()
    for iv_s in (3, 7):
        v = iv_s / (nv_b - 1)
        s = sb0 * (1.0 - v) + sb1 * v
        # Wrap complete shaft with bronze/leather strap ring (slightly proud outside greave on back & sides!)
        st_pts, st_nrm = [], []
        for iu in range(nu_b):
            ang = 2.0 * math.pi * (iu / nu_b)
            rad_dir = (e_fwd * math.cos(ang) + e_out * math.sin(ang)).normalized()
            # Slightly proud over greave on front/side edge, snug around boot at rear
            extra = 0.0072 if math.cos(ang) > -0.15 else 0.0038
            st_pts.append(b_pts[iu][iv_s] + rad_dir * extra)
            st_nrm.append(rad_dir)
        sweep_beveled_bar_3d(bm_bstraps, st_pts, st_nrm, half_width=0.0068, height=0.0035, embed=0.0016, bevel_frac=0.22, closed=True, mat_index=0, uv_u_scale=6.0)
        # Small bronze buckle plate on outer ankle/calf side (ang ~ +90 deg)
        idx_out = nu_b // 4
        add_bronze_rivet(bm_bstraps, st_pts[idx_out] + st_nrm[idx_out] * 0.0025, st_nrm[idx_out], radius=0.0046, height=0.0034, mat_index=1)
    obj_bstraps = finalize_mesh_object(f"Armour_Boot_{side_tag}_Straps", bm_bstraps, [mats["leather"], mats["bronze"]], collection)
    bind_armour_to_rig(obj_bstraps, rig_obj, rigid_bone=calf_b.name)
    created.append(obj_bstraps)

    # B) Fitted Combat Boot Foot Shell + Sculpted Treaded Sole (covering foot_l/r & ball_l/r cleanly!)
    foot_pts_body = [
        v.co.copy() for v in body_obj.data.vertices
        if v.co.z <= 0.125 and ((v.co.x >= 0.0) if side > 0 else (v.co.x < 0.0))
    ]
    y_toe = min(p.y for p in foot_pts_body) - 0.014
    y_heel = max(p.y for p in foot_pts_body) + 0.010
    z_sole = max(0.0, min(p.z for p in foot_pts_body))

    nu_f = 22
    nv_f = 16
    bm_foot = bmesh.new()
    uv_f = bm_foot.loops.layers.uv.verify()

    f_pts, f_nrms = [], []
    for iv in range(nv_f):
        v = iv / (nv_f - 1)  # 0 = heel back, 1 = toe tip
        y_pos = y_heel * (1.0 - v) + y_toe * v
        cx = foot_b.head_local.x * (1.0 - v) + ball_b.tail_local.x * v

        # Smooth boot profile: rounded heel -> high instep/ankles -> generous armoured toe box
        profile_w = 0.054 * (math.sin(max(0.08, min(0.95, 0.18 + 0.80 * v)) * math.pi) ** 0.42)
        if v > 0.78:
            t_toe = (v - 0.78) / 0.22
            profile_w *= (1.0 - 0.42 * (t_toe ** 1.7))
        if v < 0.16:
            t_heel = (0.16 - v) / 0.16
            profile_w *= (1.0 - 0.45 * (t_heel ** 1.6))

        z_top = 0.105 * (1.0 - 0.56 * (v ** 1.25)) + 0.018 * math.sin(v * math.pi)
        if v > 0.84:
            z_top *= (1.0 - 0.38 * ((v - 0.84) / 0.16) ** 1.5)
        if v < 0.12:
            z_top *= (1.0 - 0.35 * ((0.12 - v) / 0.12) ** 1.5)

        col_p, col_n = [], []
        for iu in range(nu_f):
            u_n = -1.0 + 2.0 * (iu / (nu_f - 1))  # -1 = left sole edge, 0 = top ridge, +1 = right sole edge
            ang = u_n * (math.pi * 0.50)
            rad_dir = Vector((math.sin(ang), 0.0, math.cos(ang))).normalized()
            p_base = Vector((
                cx + profile_w * math.sin(ang),
                y_pos,
                z_sole + 0.014 + max(0.0, z_top - 0.014) * math.cos(ang),
            ))
            # Enforce >= 10.5mm outward clearance over actual anatomical foot BVH so toes NEVER clip!
            loc, norm, _, dist = bvh_body.find_nearest(p_base)
            if loc is not None and loc.z <= 0.120:
                to_p = p_base - loc
                if to_p.dot(norm) < 0.0105:
                    p_base = loc + norm.normalized() * 0.0110
                    p_base.z = max(z_sole + 0.011, p_base.z)
            col_p.append(p_base)
            col_n.append(rad_dir)
        f_pts.append(col_p)
        f_nrms.append(col_n)

    f_pts_uv = [[f_pts[iv][iu] for iv in range(nv_f)] for iu in range(nu_f)]
    f_nrm_uv = [[f_nrms[iv][iu] for iv in range(nv_f)] for iu in range(nu_f)]
    vgrid_f = build_quad_patch_3d(bm_foot, uv_f, f_pts_uv, f_nrm_uv, uv_scale=(1.8, 1.8), mat_index=0)

    # Cap heel back (iv=0) & toe tip (iv=nv_f-1) cleanly with fan triangles to center
    for iv_cap, reverse_f, y_push in ((0, True, +0.010), (nv_f - 1, False, -0.010)):
        ring = [vgrid_f[iu][iv_cap] for iu in range(nu_f)]
        center_co = sum((v.co for v in ring), Vector((0.0, 0.0, 0.0))) / len(ring)
        center_co.y += y_push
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

    # Sculpted heavy treaded combat boot outsole + raised heel lug (dark charcoal/rubberized welt)
    for (v0, v1, z_drop, expand_x) in ((0.0, 1.0, 0.015, 0.004), (0.0, 0.28, 0.020, 0.0045)):
        n_s = 14
        top_r, bot_r = [], []
        for k in range(n_s):
            t = k / (n_s - 1)
            iv_idx = min(nv_f - 1, int(round((v0 * (1.0 - t) + v1 * t) * (nv_f - 1))))
            p_l = f_pts[iv_idx][0]
            top_r.append(bm_foot.verts.new(Vector((p_l.x - expand_x, p_l.y, z_sole + z_drop))))
            bot_r.append(bm_foot.verts.new(Vector((p_l.x - expand_x, p_l.y, z_sole))))
        for k in range(n_s - 1, -1, -1):
            t = k / (n_s - 1)
            iv_idx = min(nv_f - 1, int(round((v0 * (1.0 - t) + v1 * t) * (nv_f - 1))))
            p_r = f_pts[iv_idx][-1]
            top_r.append(bm_foot.verts.new(Vector((p_r.x + expand_x, p_r.y, z_sole + z_drop))))
            bot_r.append(bm_foot.verts.new(Vector((p_r.x + expand_x, p_r.y, z_sole))))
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
        [mats["leather"], mats["cloth"]],
        collection,
    )
    bind_armour_to_rig(obj_foot, rig_obj, body_obj=body_obj)
    created.append(obj_foot)

    return created


def build_greaves_and_boots(body_obj, trousers_obj, rig_obj, mats: dict, collection):
    print("[ARMOUR 5/5] Sculpting Knee Cops, Shin Greaves & Mythological Combat Boots (L & R)...", flush=True)
    tuck_trousers_inside_boots(trousers_obj, rig_obj)
    objs = []
    objs.extend(_build_leg_armour_and_boot(+1, body_obj, trousers_obj, rig_obj, mats, collection))
    objs.extend(_build_leg_armour_and_boot(-1, body_obj, trousers_obj, rig_obj, mats, collection))
    return objs
