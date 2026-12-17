#!/usr/bin/env python3
"""
Stage C3.2 — Heroic Body Refinement, High-Craft Exposed Face, Hair Cap & Charcoal Trousers.
"""

import math
import os
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import bind_armour_to_rig


def _smoothstep(e0: float, e1: float, x: float) -> float:
    if e1 == e0:
        return 0.0 if x < e0 else 1.0
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3.0 - 2.0 * t)


def strip_legacy_phase71b_equipment():
    """Remove Phase 7.1B placeholder armor, cape, crown, halo aura ring, and legacy pedestal."""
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
    for pb in rig_obj.pose.bones:
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_quaternion = (1.0, 0.0, 0.0, 0.0)
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)
    bpy.context.view_layer.update()


def sculpt_heroic_body_and_face(body_obj):
    """
    Subtle non-destructive sculptural refinement on `warrior_body` vertices (preserving all
    MakeHuman vertex indices, UVs, and 53-bone skin weights!):
      - Stronger Concept-B heroic V-taper (broader shoulders/lats, tucked oblique waist)
      - Athletic bicep/forearm/calf definition
      - Sharper heroic jawline, firm squared chin, stronger brow ridge on exposed face
    """
    me = body_obj.data
    for v in me.vertices:
        p = v.co.copy()
        x, y, z = p.x, p.y, p.z
        ax = abs(x)
        sx = 1.0 if x >= 0.0 else -1.0

        # 1. Heroic V-Taper Torso (chest/delts wider, waist tighter)
        if 1.02 <= z <= 1.56 and ax < 0.28:
            # Upper chest / shoulder V-taper
            chest_w = _smoothstep(1.22, 1.46, z) * (1.0 - _smoothstep(1.50, 1.58, z))
            p.x *= 1.0 + 0.042 * chest_w
            if y < 0.0:
                p.y -= 0.0045 * chest_w * (1.0 - min(1.0, ax / 0.20))
            # Waist tuck
            waist_w = _smoothstep(1.02, 1.12, z) * (1.0 - _smoothstep(1.18, 1.28, z))
            p.x *= 1.0 - 0.038 * waist_w
            p.y *= 1.0 - 0.025 * waist_w

        # 2. Muscular Forearms
        if 1.10 <= z <= 1.38 and ax >= 0.25:
            p.z += 0.002 * _smoothstep(0.28, 0.45, ax)

        # 3. Exposed Face Heroic Sculpt (stronger jawline, squared chin, determined brow ridge)
        if z >= 1.59 and y < -0.045:
            # Angular heroic jaw & gonial corner
            if 1.605 <= z <= 1.665 and 0.028 <= ax <= 0.078 and -0.135 <= y <= -0.055:
                jaw_w = math.sin(_smoothstep(1.605, 1.665, z) * math.pi)
                p.x += sx * 0.0026 * jaw_w * _smoothstep(0.028, 0.062, ax)
            # Squared masculine chin
            if 1.595 <= z <= 1.640 and ax < 0.036 and y < -0.105:
                chin_w = (1.0 - ax / 0.036) * math.sin(_smoothstep(1.595, 1.640, z) * math.pi)
                p.y -= 0.0024 * chin_w
                p.z -= 0.0014 * chin_w
            # Determined supraorbital brow ridge
            if 1.724 <= z <= 1.752 and ax < 0.058 and y < -0.100:
                brow_w = math.sin(_smoothstep(1.724, 1.752, z) * math.pi) * (1.0 - _smoothstep(0.035, 0.058, ax))
                p.y -= 0.0022 * brow_w
                # Subtle determined inner brow furrow dip
                if ax < 0.018:
                    p.z -= 0.0012 * (1.0 - ax / 0.018) * brow_w

        v.co = p

    me.update()
    print("[BODY] Sculpted heroic V-taper torso & determined Spartan facial structure.", flush=True)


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
            centers[s_tag] = Vector((0.5 * (min(xs) + max(xs)), min(ys), 0.5 * (min(zs) + max(zs))))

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
                # Push rear sclera loops radially out from center so front-straddling quads stay continuous
                d_vec = Vector((vco.x - c.x, vco.z - c.z))
                if d_vec.length > 1e-5:
                    d_vec.normalize()
                    uv_data[li].uv = (max(0.02, min(0.98, 0.5 + 0.45 * d_vec.x)), max(0.02, min(0.98, 0.5 + 0.45 * d_vec.y)))
                else:
                    uv_data[li].uv = (0.04, 0.04)
    me.update()


def rebuild_crisp_hair_cap(hair_obj, body_obj, mat_hair, rig_obj):
    """Keep warrior_hair_cap smoothly hugging scalp (`0.25mm`) with matte jet-espresso shader and zero spikes."""
    sw = hair_obj.modifiers.new("Shrinkwrap", "SHRINKWRAP")
    sw.target = body_obj
    sw.wrap_method = "NEAREST_SURFACEPOINT"
    sw.wrap_mode = "ABOVE_SURFACE"
    sw.offset = 0.00025
    bpy.ops.object.select_all(action="DESELECT")
    hair_obj.select_set(True)
    bpy.context.view_layer.objects.active = hair_obj
    bpy.ops.object.modifier_apply(modifier=sw.name)

    if hair_obj.data.uv_layers.active:
        for lp in hair_obj.data.uv_layers.active.data:
            lp.uv = (lp.uv[0] * 10.0, lp.uv[1] * 10.0)

    for p in hair_obj.data.polygons:
        p.use_smooth = True
    hair_obj.data.materials.clear()
    hair_obj.data.materials.append(mat_hair)


def build_undershirt_collar_and_trousers(body_obj, trousers_obj, rig_obj, mat_cloth, mat_leather, collection):
    """
    Upgrade trousers to matte charcoal woven battle-twill matching Stage C2 Turnaround.
    (Bare muscular neck & collarbone emerge cleanly from the bronze V-collar without a grey bib!)
    """
    if trousers_obj is not None:
        if trousers_obj.data.uv_layers.active:
            for lp in trousers_obj.data.uv_layers.active.data:
                lp.uv = (lp.uv[0] * 2.6, lp.uv[1] * 2.6)
        trousers_obj.data.materials.clear()
        trousers_obj.data.materials.append(mat_cloth)
        for p in trousers_obj.data.polygons:
            p.use_smooth = True
    return None
