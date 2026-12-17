#!/usr/bin/env python3
"""
Stage C3.2B — Heroic Athletic Anatomy Sculpt, High-Craft Spartan Face Sculpt,
Focused Eyelids, Tailored Trousers Fold Geometry & Forward Eye UV Projection.
"""

import math
import bpy
from mathutils import Vector


def _smoothstep(e0: float, e1: float, x: float) -> float:
    if e1 == e0:
        return 0.0 if x < e0 else 1.0
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3.0 - 2.0 * t)


def strip_legacy_phase71b_equipment():
    legacy = [
        "equip_chestplate", "equip_pauldron_l", "equip_pauldron_r",
        "equip_gauntlet_l", "equip_gauntlet_r", "equip_greave_l", "equip_greave_r",
        "equip_crown", "equip_cape", "equip_aura_ring", "equip_pedestal",
    ]
    for name in legacy:
        obj = bpy.data.objects.get(name)
        if obj is not None:
            mesh = obj.data if obj.type == "MESH" else None
            bpy.data.objects.remove(obj, do_unlink=True)
            if mesh and mesh.users == 0:
                bpy.data.meshes.remove(mesh)


def reset_rig_to_rest(rig_obj):
    if rig_obj.animation_data:
        rig_obj.animation_data.action = None
        for trk in rig_obj.animation_data.nla_tracks:
            trk.mute = True
    for pb in rig_obj.pose.bones:
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_quaternion = (1.0, 0.0, 0.0, 0.0)
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)
    bpy.context.view_layer.update()


def sculpt_heroic_body_and_face(body_obj):
    """
    Non-destructive anatomical refinement on `warrior_body` (preserving 100% of
    MakeHuman vertex indices, UVs, and 53-bone skin weights):
      - Natural athletic V-taper (stronger trapezius neck-to-shoulder transition,
        balanced pectoral/upper-back width, tapered waist)
      - Developed deltoids, sculpted biceps/triceps, athletic forearm contour
      - Athletic quadriceps & gastrocnemius calves (cleanly proportioned, non-bodybuilder)
      - High-craft Spartan exposed face: sharper zygomatic cheekbones, stronger
        angular jaw & squared chin, determined brow ridge, focused upper eyelids,
        fuller sculpted nasal bridge & masculine lips
    """
    me = body_obj.data
    vg_names = {vg.index: vg.name for vg in body_obj.vertex_groups}

    for v in me.vertices:
        p = v.co.copy()
        x, y, z = p.x, p.y, p.z
        ax = abs(x)
        sx = 1.0 if x >= 0.0 else -1.0

        # Identify dominant bone group region cleanly
        w_arm = 0.0
        w_forearm = 0.0
        w_leg = 0.0
        for g in v.groups:
            gn = vg_names.get(g.group, "")
            if gn.startswith("upperarm_"):
                w_arm += g.weight
            elif gn.startswith("lowerarm_"):
                w_forearm += g.weight
            elif gn.startswith(("thigh_", "calf_")):
                w_leg += g.weight

        # 1. Trapezius & Neck-to-Shoulder Heroic Transition (z = 1.46 .. 1.62)
        if 1.46 <= z <= 1.62 and 0.042 <= ax <= 0.215:
            trap_x = _smoothstep(0.042, 0.085, ax) * (1.0 - _smoothstep(0.165, 0.215, ax))
            trap_z = math.sin(_smoothstep(1.46, 1.62, z) * math.pi)
            p.z += 0.0095 * trap_x * trap_z
            if y > -0.02:
                p.y += 0.0055 * trap_x * trap_z

        # 2. Balanced Chest, Upper-Back V-Taper & Waist Discipline
        if 1.02 <= z <= 1.56 and ax < 0.27 and w_arm < 0.55:
            chest_w = _smoothstep(1.22, 1.46, z) * (1.0 - _smoothstep(1.50, 1.58, z))
            p.x *= 1.0 + 0.056 * chest_w
            if y < 0.0:
                p.y -= 0.0065 * chest_w * (1.0 - min(1.0, ax / 0.20))
            else:
                p.y += 0.0050 * chest_w * (1.0 - min(1.0, ax / 0.20))
            waist_w = _smoothstep(1.02, 1.12, z) * (1.0 - _smoothstep(1.18, 1.29, z))
            p.x *= 1.0 - 0.044 * waist_w
            p.y *= 1.0 - 0.026 * waist_w

        # 3. Naturally Developed Deltoids, Biceps/Triceps & Athletic Forearms
        if w_arm > 0.35 and 1.18 <= z <= 1.54 and 0.16 <= ax <= 0.44:
            delt_w = _smoothstep(0.17, 0.24, ax) * (1.0 - _smoothstep(0.32, 0.41, ax))
            # Rounded lateral & posterior deltoid cap
            p.x += sx * 0.0075 * delt_w
            p.z += 0.0050 * delt_w
            # Bicep / Tricep fullness (mid upperarm 0.26..0.38)
            arm_mid = _smoothstep(0.24, 0.30, ax) * (1.0 - _smoothstep(0.36, 0.42, ax))
            if y < -0.01:
                p.y -= 0.0042 * arm_mid
            else:
                p.y += 0.0046 * arm_mid
            p.z += 0.0030 * arm_mid

        if w_forearm > 0.45 and 1.08 <= z <= 1.35 and ax >= 0.36:
            fa_w = _smoothstep(0.36, 0.42, ax) * (1.0 - _smoothstep(0.50, 0.57, ax))
            p.z += 0.0038 * fa_w
            p.y -= 0.0022 * fa_w

        # 4. Athletic Quads & Gastrocnemius Calf Contour (hidden safely inside trousers/boots, shapes silhouette!)
        if w_leg > 0.45 and 0.56 <= z <= 0.96:
            quad_w = math.sin(_smoothstep(0.56, 0.96, z) * math.pi)
            if y < -0.02:
                p.y -= 0.0045 * quad_w
            p.x += sx * 0.0030 * quad_w

        # 5. High-Craft Spartan Exposed Face (Stage C2 Details Panel 2 fidelity)
        if z >= 1.59 and y < -0.045:
            # Angular gonial jaw & clean mandibular line
            if 1.602 <= z <= 1.668 and 0.026 <= ax <= 0.078 and -0.135 <= y <= -0.052:
                jaw_w = math.sin(_smoothstep(1.602, 1.668, z) * math.pi)
                p.x += sx * 0.0036 * jaw_w * _smoothstep(0.026, 0.062, ax)
                p.y -= 0.0014 * jaw_w * (1.0 - _smoothstep(0.032, 0.072, ax))

            # Strong squared chin with slight vertical firmness
            if 1.592 <= z <= 1.640 and ax < 0.038 and y < -0.104:
                chin_w = (1.0 - ax / 0.038) * math.sin(_smoothstep(1.592, 1.640, z) * math.pi)
                p.y -= 0.0038 * chin_w
                p.z -= 0.0018 * chin_w

            # Sculpted zygomatic cheekbones & slight hollow underneath
            if 1.668 <= z <= 1.702 and 0.028 <= ax <= 0.068 and -0.145 <= y <= -0.075:
                cheek_z = math.sin(_smoothstep(1.676, 1.702, z) * math.pi)
                cheek_x = math.sin(_smoothstep(0.028, 0.066, ax) * math.pi)
                p.y -= 0.0028 * cheek_z * cheek_x
                p.x += sx * 0.0018 * cheek_z * cheek_x
            if 1.642 <= z <= 1.674 and 0.030 <= ax <= 0.062 and -0.132 <= y <= -0.075:
                hollow_w = math.sin(_smoothstep(1.642, 1.674, z) * math.pi) * math.sin(_smoothstep(0.030, 0.062, ax) * math.pi)
                p.y += 0.0018 * hollow_w

            # Determined supraorbital brow ridge + inner brow intensity
            if 1.720 <= z <= 1.754 and ax < 0.060 and y < -0.100:
                brow_w = math.sin(_smoothstep(1.720, 1.754, z) * math.pi) * (1.0 - _smoothstep(0.036, 0.060, ax))
                p.y -= 0.0034 * brow_w
                p.z -= 0.0014 * brow_w * (1.0 - _smoothstep(0.010, 0.038, ax))

            # Focused Spartan upper eyelid (lowers upper lid ~1.3mm over upper iris so gaze looks calm/intense!)
            if 1.712 <= z <= 1.725 and 0.018 <= ax <= 0.046 and y < -0.122:
                lid_w = math.sin(_smoothstep(0.018, 0.046, ax) * math.pi) * _smoothstep(1.712, 1.718, z)
                p.z -= 0.0014 * lid_w
                p.y -= 0.0010 * lid_w

            # Strong straight Roman/Spartan nasal bridge
            if 1.672 <= z <= 1.726 and ax < 0.013 and y < -0.130:
                nose_w = (1.0 - ax / 0.013) * math.sin(_smoothstep(1.672, 1.726, z) * math.pi)
                p.y -= 0.0018 * nose_w

        v.co = p

    me.update()
    print("[BODY] Sculpted Stage C3.2B athletic heroic anatomy, focused eyelids & Spartan face.", flush=True)


def align_eyes_forward_uvs(eyes_obj):
    """Project MakeHuman L & R eyeballs onto crisp forward-looking `(0.5, 0.5)` iris UVs facing -Y."""
    if eyes_obj is None:
        return
    me = eyes_obj.data
    uv_layer = me.uv_layers.active or me.uv_layers.new(name="UVMap")
    uv_data = uv_layer.data

    centers = {}
    for s_tag, cond in (("L", lambda p: p.x > 0.0), ("R", lambda p: p.x < 0.0)):
        pts = [v.co for v in me.vertices if cond(v.co)]
        if pts:
            xs = [p.x for p in pts]
            ys = [p.y for p in pts]
            zs = [p.z for p in pts]
            # Slight downward/steady heroic gaze offset (-0.0006 z) matching focused eyelid
            centers[s_tag] = Vector((0.5 * (min(xs) + max(xs)), min(ys), 0.5 * (min(zs) + max(zs)) - 0.0005))

    for poly in me.polygons:
        for li in poly.loop_indices:
            vco = me.vertices[me.loops[li].vertex_index].co
            c = centers.get("L" if vco.x >= 0.0 else "R")
            if c is None:
                continue
            if vco.y <= c.y + 0.015:
                dx = (vco.x - c.x) / 0.0185
                dz = (vco.z - c.z) / 0.0185
                uv_data[li].uv = (max(0.02, min(0.98, 0.5 + dx)), max(0.02, min(0.98, 0.5 + dz)))
            else:
                d_vec = Vector((vco.x - c.x, vco.z - c.z))
                if d_vec.length > 1e-5:
                    d_vec.normalize()
                    uv_data[li].uv = (max(0.02, min(0.98, 0.5 + 0.45 * d_vec.x)), max(0.02, min(0.98, 0.5 + 0.45 * d_vec.y)))
                else:
                    uv_data[li].uv = (0.04, 0.04)
    me.update()


def build_undershirt_collar_and_trousers(body_obj, trousers_obj, rig_obj, mat_cloth, mat_leather, collection):
    """
    Refine `warrior_trousers` with subtle athletic thigh drapery folds and tailored upper-knee pleats
    while preserving 53-bone skin weights and clean boot tuck.
    """
    if trousers_obj is not None:
        me = trousers_obj.data
        for v in me.vertices:
            p = v.co.copy()
            x, y, z = p.x, p.y, p.z
            ax = abs(x)
            # Tailor athletic thigh & upper-knee drape folds (z = 0.52 .. 0.86)
            if 0.52 <= z <= 0.86 and ax > 0.04:
                thigh_w = math.sin(_smoothstep(0.52, 0.86, z) * math.pi)
                # Subtle natural diagonal cloth creases above knee and inner thigh
                fold_diag = math.sin(z * 48.0 - ax * 28.0) * math.sin(_smoothstep(0.52, 0.72, z) * math.pi)
                p.x += (1.0 if x >= 0 else -1.0) * (0.0028 * thigh_w + 0.0014 * fold_diag)
                p.y += 0.0018 * fold_diag - 0.0020 * thigh_w * (1.0 if y < 0 else -0.6)
            v.co = p
        me.update()

        if me.uv_layers.active:
            for lp in me.uv_layers.active.data:
                lp.uv = (lp.uv[0] * 2.8, lp.uv[1] * 2.8)
        me.materials.clear()
        me.materials.append(mat_cloth)
        for p in me.polygons:
            p.use_smooth = True
    return None
