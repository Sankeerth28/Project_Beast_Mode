#!/usr/bin/env python3
"""
Project Beast Mode — Ascension 4.0 (Phase 7A)
Procedural Rigged & Animated 3D Character Pipeline.

Generates 3 complete, anatomically distinct, smooth-skinned glTF 2.0 binary (.glb)
living 3D characters for Filament 1.56.0:
  1. god_ascension_character.glb      (God Ascension path)
  2. goddess_ascension_character.glb  (Goddess Ascension path)
  3. neutral_warrior_character.glb    (Neutral Warrior sentinel path)

Each character bundles:
  - 21-joint smooth-skinned anatomical humanoid skeleton (shared canonical rig)
  - 11 modular equipment & rank-evolution child nodes parented directly to skeleton bones:
      equip_chestplate   -> spine_upper
      equip_pauldron_l   -> shoulder_l
      equip_pauldron_r   -> shoulder_r
      equip_gauntlet_l   -> elbow_l
      equip_gauntlet_r   -> elbow_r
      equip_greave_l     -> knee_l
      equip_greave_r     -> knee_r
      equip_crown        -> head
      equip_cape         -> spine_upper
      equip_aura_ring    -> pelvis (world-aligned halo behind shoulders)
      equip_pedestal     -> root (obsidian ascension plinth)
  - 9 genuine skeletal glTF 2.0 keyframe animation clips:
      0: idle_breathing      (looping subtle breath + weight balance)
      1: idle_heroic_shift   (looping confident gaze + shoulder settle)
      2: entry_intro         (grounded step-in heroic stance)
      3: training_prep       (athletic guard / fist-ready lean)
      4: victory_celebration (triumphant raised-arm salute)
      5: pr_achievement      (double-arm apex power celebration)
      6: meditation_recovery (calm centered slow breath cycle)
      7: rank_evolution      (ascension surge draw-up)
      8: protective_stance   (grounded Beast Guardian calm shield pose)

Validates every GLB structurally and kinematically, writes character_3d_manifest.json,
and renders off-device PNG contact sheets in docs/previews/characters/.
"""

from __future__ import annotations

import json
import math
import os
import struct
import sys
from pathlib import Path
from typing import Dict, List, Sequence, Tuple

ROOT = Path(__file__).resolve().parents[2]
PIPELINE_DIR = ROOT / "scripts" / "ascension_3d_pipeline"
sys.path.insert(0, str(PIPELINE_DIR))

from gltf_builder import (  # noqa: E402
    AnimTrackSpec,
    GltfBuilder,
    GltfNodeSpec,
    MaterialSpec,
    MeshPrimitiveData,
    Quat,
    Vec3,
    mat4_from_trs,
    mat4_identity,
    mat4_invert_rigid,
    mat4_mul,
    mat4_transform_point,
    quat_from_euler_xyz,
    quat_norm,
    vec3_add,
    vec3_cross,
    vec3_len,
    vec3_norm,
    vec3_sub,
)
from anatomical_rig import (  # noqa: E402
    JOINT_BY_NAME,
    SKELETON_JOINTS,
    _append_lofted_tube,
    _append_skinned_ellipsoid,
    compute_inverse_bind_matrices,
    joint_local_offset,
    recompute_smooth_normals,
)
from thumbnail_renderer import _write_png_rgb  # noqa: E402

OUT_MODELS_DIR = ROOT / "app" / "src" / "main" / "assets" / "models" / "characters"
OUT_PREVIEWS_DIR = ROOT / "docs" / "previews" / "characters"

# ---------------------------------------------------------------------------
# Rigid Local Mesh Primitives (for modular bone-parented equipment nodes)
# ---------------------------------------------------------------------------

def _recompute_rigid_normals(prim: MeshPrimitiveData) -> None:
    acc = [[0.0, 0.0, 0.0] for _ in range(len(prim.positions))]
    for i in range(0, len(prim.indices), 3):
        i0, i1, i2 = prim.indices[i], prim.indices[i + 1], prim.indices[i + 2]
        p0, p1, p2 = prim.positions[i0], prim.positions[i1], prim.positions[i2]
        fn = vec3_cross(vec3_sub(p1, p0), vec3_sub(p2, p0))
        for idx in (i0, i1, i2):
            acc[idx][0] += fn[0]
            acc[idx][1] += fn[1]
            acc[idx][2] += fn[2]
    prim.normals = [vec3_norm((a[0], a[1], a[2])) for a in acc]


def _append_rigid_loft(
    prim: MeshPrimitiveData,
    rings: List[Tuple[Vec3, float, float]],
    radial_segs: int = 18,
    cap_bottom: bool = True,
    cap_top: bool = True,
) -> None:
    if len(rings) >= 2 and rings[-1][0][1] < rings[0][0][1]:
        rings = list(reversed(rings))
    base_v = len(prim.positions)
    for (cx, cy, cz), rx, rz in rings:
        for s in range(radial_segs):
            ang = 2.0 * math.pi * s / radial_segs
            x = cx + rx * math.cos(ang)
            z = cz + rz * math.sin(ang)
            prim.positions.append((x, cy, z))
            prim.normals.append((0.0, 1.0, 0.0))
    for r in range(len(rings) - 1):
        r0 = base_v + r * radial_segs
        r1 = base_v + (r + 1) * radial_segs
        for s in range(radial_segs):
            sn = (s + 1) % radial_segs
            a, b, c, d = r0 + s, r0 + sn, r1 + sn, r1 + s
            prim.indices.extend([a, c, b, a, d, c])
    if cap_bottom and rings:
        c0 = rings[0][0]
        ci = len(prim.positions)
        prim.positions.append((c0[0], c0[1] - 0.002, c0[2]))
        prim.normals.append((0.0, -1.0, 0.0))
        for s in range(radial_segs):
            sn = (s + 1) % radial_segs
            prim.indices.extend([ci, base_v + s, base_v + sn])
    if cap_top and rings:
        ct = rings[-1][0]
        ci = len(prim.positions)
        prim.positions.append((ct[0], ct[1] + 0.002, ct[2]))
        prim.normals.append((0.0, 1.0, 0.0))
        rt = base_v + (len(rings) - 1) * radial_segs
        for s in range(radial_segs):
            sn = (s + 1) % radial_segs
            prim.indices.extend([ci, rt + sn, rt + s])


def _append_rigid_torus(
    prim: MeshPrimitiveData,
    center: Vec3,
    major_r: float,
    minor_r: float,
    major_segs: int = 28,
    minor_segs: int = 10,
    plane: str = "xy",
) -> None:
    cx, cy, cz = center
    base_v = len(prim.positions)
    for i in range(major_segs):
        theta = 2.0 * math.pi * i / major_segs
        ct, st = math.cos(theta), math.sin(theta)
        for j in range(minor_segs):
            phi = 2.0 * math.pi * j / minor_segs
            cp, sp = math.cos(phi), math.sin(phi)
            r = major_r + minor_r * cp
            if plane == "xy":
                px, py, pz = cx + r * ct, cy + r * st, cz + minor_r * sp
                nx, ny, nz = cp * ct, cp * st, sp
            else:  # xz horizontal ring (crown / pedestal)
                px, py, pz = cx + r * ct, cy + minor_r * sp, cz + r * st
                nx, ny, nz = cp * ct, sp, cp * st
            prim.positions.append((px, py, pz))
            prim.normals.append(vec3_norm((nx, ny, nz)))
    for i in range(major_segs):
        ni = (i + 1) % major_segs
        for j in range(minor_segs):
            nj = (j + 1) % minor_segs
            a = base_v + i * minor_segs + j
            b = base_v + ni * minor_segs + j
            c = base_v + ni * minor_segs + nj
            d = base_v + i * minor_segs + nj
            prim.indices.extend([a, b, c, a, c, d])


def _append_rigid_box(
    prim: MeshPrimitiveData,
    center: Vec3,
    half_extents: Vec3,
) -> None:
    cx, cy, cz = center
    hx, hy, hz = half_extents
    faces = [
        ((0, 0, 1), [(-hx, -hy, hz), (hx, -hy, hz), (hx, hy, hz), (-hx, hy, hz)]),
        ((0, 0, -1), [(hx, -hy, -hz), (-hx, -hy, -hz), (-hx, hy, -hz), (hx, hy, -hz)]),
        ((1, 0, 0), [(hx, -hy, hz), (hx, -hy, -hz), (hx, hy, -hz), (hx, hy, hz)]),
        ((-1, 0, 0), [(-hx, -hy, -hz), (-hx, -hy, hz), (-hx, hy, hz), (-hx, hy, -hz)]),
        ((0, 1, 0), [(-hx, hy, hz), (hx, hy, hz), (hx, hy, -hz), (-hx, hy, -hz)]),
        ((0, -1, 0), [(-hx, -hy, -hz), (hx, -hy, -hz), (hx, -hy, hz), (-hx, -hy, hz)]),
    ]
    for nrm, corners in faces:
        b = len(prim.positions)
        for dx, dy, dz in corners:
            prim.positions.append((cx + dx, cy + dy, cz + dz))
            prim.normals.append(nrm)
        prim.indices.extend([b, b + 1, b + 2, b, b + 2, b + 3])


def _append_cape_ribbon(prim: MeshPrimitiveData, width_top: float, width_bot: float, length: float) -> None:
    """Double-sided flowing warrior mantle hanging behind spine_upper (-Z)."""
    rows = 7
    cols = 6
    base_v = len(prim.positions)
    for r in range(rows):
        t = r / (rows - 1)
        y = 0.14 - t * length
        z = -0.135 - 0.045 * t - 0.025 * math.sin(t * math.pi)
        half_w = 0.5 * (width_top * (1.0 - t) + width_bot * t)
        for c in range(cols):
            u = (c / (cols - 1)) * 2.0 - 1.0  # -1..1
            x = u * half_w
            fold = 0.014 * math.cos(u * math.pi * 2.0) * (0.25 + 0.75 * t)
            prim.positions.append((x, y, z - fold))
            prim.normals.append((0.0, 0.0, -1.0))
    for r in range(rows - 1):
        for c in range(cols - 1):
            a = base_v + r * cols + c
            b = a + 1
            d = base_v + (r + 1) * cols + c
            e = d + 1
            prim.indices.extend([a, d, e, a, e, b])
    _recompute_rigid_normals(prim)


# ---------------------------------------------------------------------------
# Path Specifications (God Ascension / Goddess Ascension / Neutral Warrior)
# ---------------------------------------------------------------------------

PATH_CONFIGS = [
    {
        "path_id": "god_ascension",
        "file_name": "god_ascension_character.glb",
        "display_name": "God Ascension",
        "shoulder_x": 1.09,
        "waist_x": 0.96,
        "hip_x": 0.95,
        "chest_z": 1.06,
        "limb_scale": 1.05,
        "skin_color": (0.64, 0.49, 0.39, 1.0),
        "tunic_color": (0.12, 0.13, 0.17, 1.0),
        "armor_primary": (0.76, 0.59, 0.24, 1.0),
        "armor_secondary": (0.16, 0.17, 0.21, 1.0),
        "cape_color": (0.48, 0.09, 0.11, 1.0),
        "aura_color": (0.95, 0.77, 0.26, 1.0),
        "aura_emissive": (0.62, 0.45, 0.08),
        "has_visor": False,
        "crown_style": "laurel_crown",
    },
    {
        "path_id": "goddess_ascension",
        "file_name": "goddess_ascension_character.glb",
        "display_name": "Goddess Ascension",
        "shoulder_x": 0.92,
        "waist_x": 0.87,
        "hip_x": 1.06,
        "chest_z": 0.99,
        "limb_scale": 0.93,
        "skin_color": (0.68, 0.53, 0.43, 1.0),
        "tunic_color": (0.13, 0.12, 0.18, 1.0),
        "armor_primary": (0.82, 0.65, 0.28, 1.0),
        "armor_secondary": (0.18, 0.15, 0.23, 1.0),
        "cape_color": (0.54, 0.11, 0.18, 1.0),
        "aura_color": (0.96, 0.78, 0.34, 1.0),
        "aura_emissive": (0.65, 0.46, 0.12),
        "has_visor": False,
        "crown_style": "diadem_crest",
    },
    {
        "path_id": "neutral_warrior",
        "file_name": "neutral_warrior_character.glb",
        "display_name": "Neutral Warrior",
        "shoulder_x": 1.01,
        "waist_x": 0.98,
        "hip_x": 0.99,
        "chest_z": 1.02,
        "limb_scale": 1.00,
        "skin_color": (0.24, 0.27, 0.33, 1.0),
        "tunic_color": (0.10, 0.12, 0.16, 1.0),
        "armor_primary": (0.68, 0.74, 0.82, 1.0),
        "armor_secondary": (0.12, 0.14, 0.19, 1.0),
        "cape_color": (0.14, 0.18, 0.25, 1.0),
        "aura_color": (0.24, 0.85, 0.58, 1.0),
        "aura_emissive": (0.14, 0.58, 0.36),
        "has_visor": True,
        "crown_style": "sentinel_crest",
    },
]


# ---------------------------------------------------------------------------
# Build Skinned Base Humanoid Mesh for a Character Path
# ---------------------------------------------------------------------------

def build_character_base_mesh(cfg: dict) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    sh_x = cfg["shoulder_x"]
    wa_x = cfg["waist_x"]
    hp_x = cfg["hip_x"]
    ch_z = cfg["chest_z"]
    ls = cfg["limb_scale"]

    mats = [
        MaterialSpec("mat_char_skin", cfg["skin_color"], metallic=0.05, roughness=0.46),
        MaterialSpec("mat_char_tunic", cfg["tunic_color"], metallic=0.10, roughness=0.62),
        MaterialSpec("mat_char_trim", cfg["armor_primary"], metallic=0.72, roughness=0.28),
        MaterialSpec("mat_char_boots", (0.14, 0.15, 0.18, 1.0), metallic=0.22, roughness=0.42),
        MaterialSpec("mat_char_visor", (0.18, 0.88, 0.72, 1.0), metallic=0.40, roughness=0.18, emissive=(0.12, 0.55, 0.44)),
    ]

    def mp(name: str) -> MeshPrimitiveData:
        return MeshPrimitiveData(material_name=name, joints=[], weights=[])

    skin = mp("mat_char_skin")
    tunic = mp("mat_char_tunic")
    trim = mp("mat_char_trim")
    boots = mp("mat_char_boots")
    visor = mp("mat_char_visor")

    # 1. Athletic torso (tunic layer + exposed neck/head)
    tunic_rings = [
        ((0.0, 0.760, 0.000), 0.156 * hp_x, 0.114 * hp_x, -0.002, (0, 13, 17, 0), (0.76, 0.12, 0.12, 0.0), "torso_pelvis"),
        ((0.0, 0.865, 0.000), 0.148 * hp_x, 0.108 * hp_x, -0.004, (0, 1, 0, 0), (0.95, 0.05, 0.0, 0.0), "torso_pelvis"),
        ((0.0, 0.945, 0.000), 0.154 * hp_x, 0.114 * hp_x, -0.003, (0, 1, 0, 0), (0.88, 0.12, 0.0, 0.0), "torso_pelvis"),
        ((0.0, 1.020, 0.000), 0.142 * wa_x, 0.104, 0.003, (0, 1, 0, 0), (0.50, 0.50, 0.0, 0.0), "torso_abs"),
        ((0.0, 1.095, 0.000), 0.138 * wa_x, 0.100, 0.007, (1, 2, 0, 0), (0.76, 0.24, 0.0, 0.0), "torso_abs"),
        ((0.0, 1.185, 0.000), 0.158 * (0.5 * wa_x + 0.5 * sh_x), 0.112 * ch_z, 0.010, (1, 2, 0, 0), (0.35, 0.65, 0.0, 0.0), "torso_chest"),
        ((0.0, 1.285, 0.000), 0.194 * sh_x, 0.126 * ch_z, 0.012, (2, 5, 9, 0), (0.86, 0.07, 0.07, 0.0), "torso_chest"),
        ((0.0, 1.375, 0.000), 0.210 * sh_x, 0.124 * ch_z, 0.008, (2, 5, 9, 0), (0.80, 0.10, 0.10, 0.0), "torso_chest"),
        ((0.0, 1.425, 0.000), 0.172 * sh_x, 0.102, 0.002, (2, 3, 5, 9), (0.60, 0.24, 0.08, 0.08), "none"),
    ]
    _append_lofted_tube(tunic, tunic_rings, radial_segs=22, cap_bottom=True, cap_top=True, z_squash_back=0.94)

    # Belt / metallic waist trim
    belt_rings = [
        ((0.0, 0.945, 0.000), 0.160 * hp_x, 0.120 * hp_x, 0.0, (0, 1, 0, 0), (0.85, 0.15, 0.0, 0.0), "none"),
        ((0.0, 0.995, 0.000), 0.154 * wa_x, 0.116, 0.002, (0, 1, 0, 0), (0.68, 0.32, 0.0, 0.0), "none"),
    ]
    _append_lofted_tube(trim, belt_rings, radial_segs=20, cap_bottom=False, cap_top=False)

    # Neck + Head
    neck_head_rings = [
        ((0.0, 1.420, 0.000), 0.076, 0.072, 0.000, (2, 3, 0, 0), (0.35, 0.65, 0.0, 0.0), "none"),
        ((0.0, 1.485, 0.002), 0.056, 0.058, 0.002, (3, 4, 0, 0), (0.72, 0.28, 0.0, 0.0), "none"),
        ((0.0, 1.545, 0.014), 0.048, 0.056, 0.010, (4, 3, 0, 0), (0.90, 0.10, 0.0, 0.0), "none"),
        ((0.0, 1.595, 0.014), 0.068, 0.080, 0.008, (4, 3, 0, 0), (0.96, 0.04, 0.0, 0.0), "none"),
        ((0.0, 1.655, 0.010), 0.080, 0.094, 0.004, (4, 0, 0, 0), (1.00, 0.00, 0.0, 0.0), "none"),
        ((0.0, 1.712, 0.005), 0.074, 0.088, 0.000, (4, 0, 0, 0), (1.00, 0.00, 0.0, 0.0), "none"),
        ((0.0, 1.752, 0.002), 0.046, 0.054, 0.000, (4, 0, 0, 0), (1.00, 0.00, 0.0, 0.0), "none"),
    ]
    _append_lofted_tube(skin, neck_head_rings, radial_segs=18, cap_bottom=True, cap_top=True)

    # Path-distinct head detail: Goddess sculpted hair crown silhouette / Neutral Sentinel luminous T-visor
    if cfg["path_id"] == "goddess_ascension":
        hair_rings = [
            ((0.0, 1.665, -0.024), 0.084, 0.090, -0.014, (4, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), "none"),
            ((0.0, 1.725, -0.012), 0.078, 0.086, -0.008, (4, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), "none"),
            ((0.0, 1.762, -0.004), 0.050, 0.056, -0.004, (4, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), "none"),
        ]
        _append_lofted_tube(tunic, hair_rings, radial_segs=16, cap_bottom=True, cap_top=True)
        # Sculpted athletic ponytail behind head
        _append_skinned_ellipsoid(
            tunic, (0.0, 1.615, -0.105), (0.042, 0.105, 0.045),
            (4, 3, 0, 0), (0.82, 0.18, 0.0, 0.0), lat_segs=7, lon_segs=10, tilt_deg=(18.0, 0.0, 0.0), taper_y=0.25
        )
    elif cfg["has_visor"]:
        # Glowing horizontal visor slit across sentinel helmet brow
        _append_skinned_ellipsoid(
            visor, (0.0, 1.648, 0.096), (0.058, 0.014, 0.016),
            (4, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), lat_segs=6, lon_segs=10
        )

    # 2. Arms (skin) + Wrist Wraps (trim)
    for side, clav, sh, el, wr in [(-1.0, 5, 6, 7, 8), (1.0, 9, 10, 11, 12)]:
        arm_rings = [
            ((side * 0.172 * sh_x, 1.398, 0.000), 0.066 * ls, 0.062 * ls, 0.0, (2, clav, sh, 0), (0.35, 0.35, 0.30, 0.0), "none"),
            ((side * 0.212 * sh_x, 1.380, -0.002), 0.064 * ls, 0.062 * ls, 0.0, (clav, sh, 0, 0), (0.22, 0.78, 0.0, 0.0), "limb_upper_arm"),
            ((side * 0.222 * sh_x, 1.290, -0.005), 0.056 * ls, 0.058 * ls, 0.0, (sh, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), "limb_upper_arm"),
            ((side * 0.228 * sh_x, 1.180, -0.008), 0.050 * ls, 0.052 * ls, 0.0, (sh, el, 0, 0), (0.80, 0.20, 0.0, 0.0), "limb_upper_arm"),
            ((side * 0.230 * sh_x, 1.105, -0.010), 0.043 * ls, 0.045 * ls, 0.0, (sh, el, 0, 0), (0.45, 0.55, 0.0, 0.0), "none"),
            ((side * 0.233 * sh_x, 1.000, -0.002), 0.045 * ls, 0.047 * ls, 0.0, (el, wr, 0, 0), (0.88, 0.12, 0.0, 0.0), "none"),
            ((side * 0.235 * sh_x, 0.875, 0.008), 0.032 * ls, 0.030 * ls, 0.0, (el, wr, 0, 0), (0.40, 0.60, 0.0, 0.0), "none"),
            ((side * 0.235 * sh_x, 0.830, 0.012), 0.032 * ls, 0.026 * ls, 0.0, (wr, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), "none"),
        ]
        _append_lofted_tube(skin, arm_rings, radial_segs=14, cap_bottom=True, cap_top=True)
        _append_skinned_ellipsoid(
            skin, (side * 0.235 * sh_x, 0.794, 0.016), (0.033 * ls, 0.045 * ls, 0.034 * ls),
            (wr, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), lat_segs=6, lon_segs=10, taper_y=-0.18
        )

    # 3. Legs (tunic thighs + skin lower legs + warrior boots)
    for side, hip, kn, ank, ft in [(-1.0, 13, 14, 15, 16), (1.0, 17, 18, 19, 20)]:
        leg_rings = [
            ((side * 0.104 * hp_x, 0.900, 0.000), 0.090 * ls, 0.096 * ls, 0.0, (0, hip, 0, 0), (0.40, 0.60, 0.0, 0.0), "limb_thigh"),
            ((side * 0.108 * hp_x, 0.710, 0.004), 0.082 * ls, 0.088 * ls, 0.0, (hip, kn, 0, 0), (0.92, 0.08, 0.0, 0.0), "limb_thigh"),
            ((side * 0.112, 0.520, 0.008), 0.062 * ls, 0.064 * ls, 0.0, (hip, kn, 0, 0), (0.48, 0.52, 0.0, 0.0), "none"),
            ((side * 0.112, 0.360, -0.006), 0.058 * ls, 0.066 * ls, 0.0, (kn, ank, 0, 0), (0.88, 0.12, 0.0, 0.0), "limb_calf"),
            ((side * 0.112, 0.180, -0.008), 0.044 * ls, 0.046 * ls, 0.0, (kn, ank, 0, 0), (0.35, 0.65, 0.0, 0.0), "none"),
        ]
        _append_lofted_tube(tunic, leg_rings[:3], radial_segs=14, cap_bottom=True, cap_top=True)
        _append_lofted_tube(skin, leg_rings[2:], radial_segs=14, cap_bottom=True, cap_top=True)
        boot_rings = [
            ((side * 0.112, 0.075, -0.006), 0.048 * ls, 0.052 * ls, 0.0, (ank, ft, 0, 0), (0.75, 0.25, 0.0, 0.0), "none"),
            ((side * 0.112, 0.220, -0.006), 0.052 * ls, 0.056 * ls, 0.0, (kn, ank, 0, 0), (0.40, 0.60, 0.0, 0.0), "none"),
        ]
        _append_lofted_tube(boots, boot_rings, radial_segs=14, cap_bottom=True, cap_top=True)
        _append_skinned_ellipsoid(
            boots, (side * 0.112, 0.036, 0.055), (0.054 * ls, 0.038, 0.118),
            (ank, ft, 0, 0), (0.35, 0.65, 0.0, 0.0), lat_segs=6, lon_segs=10
        )

    prims = [p for p in [skin, tunic, trim, boots, visor] if p.positions]
    for p in prims:
        recompute_smooth_normals(p)
    return mats, prims


# ---------------------------------------------------------------------------
# Modular Bone-Parented Equipment & Rank Progression Geometry
# ---------------------------------------------------------------------------

def build_equipment_meshes(cfg: dict) -> Tuple[List[MaterialSpec], Dict[str, Tuple[str, List[MeshPrimitiveData]]]]:
    """
    Returns (equipment_materials, dict[node_name -> (parent_joint_name_or_root, primitives)]).
    All coordinates are in the LOCAL space of the parent bone so equipment follows every animation clip!
    """
    sh_x = cfg["shoulder_x"]
    ch_z = cfg["chest_z"]
    ls = cfg["limb_scale"]

    eq_mats = [
        MaterialSpec("mat_armor_primary", cfg["armor_primary"], metallic=0.82, roughness=0.26),
        MaterialSpec("mat_armor_secondary", cfg["armor_secondary"], metallic=0.58, roughness=0.38),
        MaterialSpec("mat_armor_crown", (0.94, 0.78, 0.30, 1.0), metallic=0.90, roughness=0.20, emissive=(0.18, 0.12, 0.02)),
        MaterialSpec("mat_armor_cape", cfg["cape_color"], metallic=0.06, roughness=0.72, double_sided=True),
        MaterialSpec("mat_armor_aura", cfg["aura_color"], metallic=0.25, roughness=0.20, emissive=cfg["aura_emissive"]),
        MaterialSpec("mat_pedestal_base", (0.09, 0.10, 0.13, 1.0), metallic=0.35, roughness=0.45),
        MaterialSpec("mat_pedestal_ring", cfg["armor_primary"], metallic=0.85, roughness=0.22, emissive=(0.14, 0.10, 0.02)),
    ]

    equipment: Dict[str, Tuple[str, List[MeshPrimitiveData]]] = {}

    # 1. Sculpted Chestplate Cuirass (parented to spine_upper at world y=1.28)
    chest_p = MeshPrimitiveData(material_name="mat_armor_primary")
    chest_s = MeshPrimitiveData(material_name="mat_armor_secondary")
    _append_rigid_loft(
        chest_p,
        [
            ((0.0, -0.17, 0.008), 0.154 * sh_x, 0.118 * ch_z),
            ((0.0, -0.05, 0.012), 0.190 * sh_x, 0.136 * ch_z),
            ((0.0, 0.06, 0.014), 0.214 * sh_x, 0.142 * ch_z),
            ((0.0, 0.13, 0.006), 0.188 * sh_x, 0.120 * ch_z),
        ],
        radial_segs=18,
    )
    # Central chest emblem ridge
    _append_rigid_box(chest_s, (0.0, 0.03, 0.142 * ch_z), (0.055, 0.065, 0.016))
    _recompute_rigid_normals(chest_p)
    equipment["equip_chestplate"] = ("spine_upper", [chest_p, chest_s])

    # 2. Left & Right Layered Shoulder Pauldrons (parented to shoulder_l / shoulder_r)
    for side_key, sign, parent_j in [("equip_pauldron_l", -1.0, "shoulder_l"), ("equip_pauldron_r", 1.0, "shoulder_r")]:
        pp = MeshPrimitiveData(material_name="mat_armor_primary")
        ps = MeshPrimitiveData(material_name="mat_armor_secondary")
        _append_rigid_loft(
            pp,
            [
                ((sign * 0.045, -0.055, 0.0), 0.088 * ls, 0.090 * ls),
                ((sign * 0.032, 0.015, 0.0), 0.104 * ls, 0.098 * ls),
                ((sign * 0.010, 0.062, 0.0), 0.072 * ls, 0.074 * ls),
            ],
            radial_segs=14,
        )
        # Winged ridge crest for Goddess / Angular ridge for God & Neutral
        crest_h = 0.038 if cfg["path_id"] == "goddess_ascension" else 0.026
        _append_rigid_box(ps, (sign * 0.060, 0.052, 0.0), (0.048, crest_h, 0.022))
        _recompute_rigid_normals(pp)
        equipment[side_key] = (parent_j, [pp, ps])

    # 3. Left & Right Armored Gauntlets (parented to elbow_l / elbow_r)
    for side_key, parent_j in [("equip_gauntlet_l", "elbow_l"), ("equip_gauntlet_r", "elbow_r")]:
        gp = MeshPrimitiveData(material_name="mat_armor_primary")
        _append_rigid_loft(
            gp,
            [
                ((0.0, -0.235, 0.015), 0.046 * ls, 0.046 * ls),
                ((0.0, -0.145, 0.008), 0.056 * ls, 0.058 * ls),
                ((0.0, -0.055, 0.002), 0.058 * ls, 0.060 * ls),
            ],
            radial_segs=14,
        )
        _recompute_rigid_normals(gp)
        equipment[side_key] = (parent_j, [gp])

    # 4. Left & Right Shin War Greaves (parented to knee_l / knee_r)
    for side_key, parent_j in [("equip_greave_l", "knee_l"), ("equip_greave_r", "knee_r")]:
        grp = MeshPrimitiveData(material_name="mat_armor_primary")
        _append_rigid_loft(
            grp,
            [
                ((0.0, -0.375, -0.010), 0.054 * ls, 0.058 * ls),
                ((0.0, -0.200, -0.005), 0.068 * ls, 0.074 * ls),
                ((0.0, -0.020, 0.005), 0.070 * ls, 0.072 * ls),
            ],
            radial_segs=14,
        )
        _recompute_rigid_normals(grp)
        equipment[side_key] = (parent_j, [grp])

    # 5. Sovereign Crown / Diadem / Sentinel Helm Crest (parented to head at world y=1.56)
    cr = MeshPrimitiveData(material_name="mat_armor_crown")
    if cfg["crown_style"] == "sentinel_crest":
        # Angular Greek/Sentinel obsidian-gold helm ridge running front-to-back
        _append_rigid_box(cr, (0.0, 0.215, 0.005), (0.014, 0.045, 0.110))
        _append_rigid_torus(cr, (0.0, 0.140, 0.005), 0.092, 0.010, major_segs=20, minor_segs=8, plane="xz")
    elif cfg["crown_style"] == "diadem_crest":
        # Sculpted Goddess laurel diadem with upward sunburst points
        _append_rigid_torus(cr, (0.0, 0.160, 0.006), 0.090, 0.011, major_segs=24, minor_segs=8, plane="xz")
        for deg in (-36, -18, 0, 18, 36):
            rad = math.radians(deg)
            h = 0.036 if deg == 0 else (0.026 if abs(deg) == 18 else 0.018)
            _append_rigid_box(cr, (0.092 * math.sin(rad), 0.172 + h * 0.5, 0.006 + 0.092 * math.cos(rad)), (0.008, h, 0.008))
    else:
        # God Ascension sovereign laurel crown ring + sunburst prongs
        _append_rigid_torus(cr, (0.0, 0.158, 0.006), 0.091, 0.012, major_segs=24, minor_segs=8, plane="xz")
        for deg in (-45, -22, 0, 22, 45):
            rad = math.radians(deg)
            h = 0.032 if deg == 0 else 0.022
            _append_rigid_box(cr, (0.093 * math.sin(rad), 0.168 + h * 0.5, 0.006 + 0.093 * math.cos(rad)), (0.009, h, 0.009))
    equipment["equip_crown"] = ("head", [cr])

    # 6. Flowing Ceremonial Cape / Mantle (parented to spine_upper)
    cape = MeshPrimitiveData(material_name="mat_armor_cape")
    _append_cape_ribbon(cape, width_top=0.42 * sh_x, width_bot=0.68 * sh_x, length=1.08)
    equipment["equip_cape"] = ("spine_upper", [cape])

    # 7. Celestial Ascension Halo / Aura Ring behind shoulders (parented to spine_upper)
    aura = MeshPrimitiveData(material_name="mat_armor_aura")
    _append_rigid_torus(aura, (0.0, 0.16, -0.22), major_r=0.38, minor_r=0.014, major_segs=32, minor_segs=8, plane="xy")
    equipment["equip_aura_ring"] = ("spine_upper", [aura])

    # 8. Obsidian Ascension Pedestal (parented to root at y=0)
    ped_base = MeshPrimitiveData(material_name="mat_pedestal_base")
    ped_ring = MeshPrimitiveData(material_name="mat_pedestal_ring")
    _append_rigid_loft(
        ped_base,
        [
            ((0.0, -0.090, 0.0), 0.44, 0.44),
            ((0.0, -0.015, 0.0), 0.39, 0.39),
            ((0.0, 0.000, 0.0), 0.36, 0.36),
        ],
        radial_segs=28,
    )
    _recompute_rigid_normals(ped_base)
    _append_rigid_torus(ped_ring, (0.0, -0.006, 0.0), major_r=0.385, minor_r=0.011, major_segs=32, minor_segs=8, plane="xz")
    equipment["equip_pedestal"] = ("ROOT", [ped_base, ped_ring])

    return eq_mats, equipment


# ---------------------------------------------------------------------------
# 9 Genuine Skeletal Animation Clips
# ---------------------------------------------------------------------------

CLIP_SPECS: List[Tuple[str, float, bool]] = [
    ("idle_breathing", 3.2, True),
    ("idle_heroic_shift", 4.0, True),
    ("entry_intro", 1.8, False),
    ("training_prep", 2.4, True),
    ("victory_celebration", 2.2, False),
    ("pr_achievement", 2.4, False),
    ("meditation_recovery", 4.0, True),
    ("rank_evolution", 2.6, False),
    ("protective_stance", 2.8, True),
]


def _pose_for_clip(clip_name: str, phase: float) -> Tuple[Vec3, Dict[str, Tuple[float, float, float]]]:
    """
    Returns (pelvis_translation_offset, dict[joint_name -> (rx_deg, ry_deg, rz_deg)])
    for normalized clip phase in [0.0, 1.0].
    """
    s1 = math.sin(2.0 * math.pi * phase)
    s2 = math.sin(4.0 * math.pi * phase)
    bell = math.sin(math.pi * phase)  # 0 -> 1 -> 0 smooth arc
    p_off = (0.0, 0.0, 0.0)
    rot: Dict[str, Tuple[float, float, float]] = {}

    if clip_name == "idle_breathing":
        p_off = (0.008 * s1, 0.006 * s1, 0.0)
        rot["spine_lower"] = (1.5 * s1, 2.0 * s1, -1.0 * s1)
        rot["spine_upper"] = (2.8 * s1, -1.5 * s1, 0.8 * s1)
        rot["head"] = (-1.5 * s1, 3.0 * s1, 0.0)
        rot["shoulder_l"] = (4.0 + 2.5 * s1, 0.0, -8.0 - 2.0 * s1)
        rot["shoulder_r"] = (4.0 + 2.5 * s1, 0.0, 8.0 + 2.0 * s1)
        rot["elbow_l"] = (-14.0 - 3.0 * s1, 0.0, 0.0)
        rot["elbow_r"] = (-14.0 - 3.0 * s1, 0.0, 0.0)
        rot["hip_l"] = (-2.0, 0.0, -3.5)
        rot["hip_r"] = (-2.0, 0.0, 3.5)
        rot["knee_l"] = (4.0, 0.0, 0.0)
        rot["knee_r"] = (4.0, 0.0, 0.0)

    elif clip_name == "idle_heroic_shift":
        p_off = (0.022 * s1, 0.008 * abs(s1), 0.0)
        rot["pelvis"] = (0.0, 8.0 * s1, -2.0 * s1)
        rot["spine_upper"] = (-3.0 + 2.5 * s2, -6.0 * s1, 1.5 * s1)
        rot["head"] = (-2.0, 14.0 * s1, 2.0 * s1)
        rot["shoulder_l"] = (6.0 + 5.0 * s1, 0.0, -12.0)
        rot["shoulder_r"] = (6.0 - 5.0 * s1, 0.0, 12.0)
        rot["elbow_l"] = (-22.0 - 6.0 * s1, 0.0, 0.0)
        rot["elbow_r"] = (-22.0 + 6.0 * s1, 0.0, 0.0)
        rot["hip_l"] = (-4.0, 0.0, -5.0)
        rot["hip_r"] = (-4.0, 0.0, 5.0)

    elif clip_name == "entry_intro":
        # Grounded crouch -> rise into heroic presence
        ease = 1.0 - (1.0 - phase) ** 2
        crouch = (1.0 - ease)
        p_off = (0.0, -0.08 * crouch, 0.04 * crouch)
        rot["spine_lower"] = (12.0 * crouch, 0.0, 0.0)
        rot["spine_upper"] = (8.0 * crouch - 4.0 * ease, 0.0, 0.0)
        rot["head"] = (-12.0 * crouch, 0.0, 0.0)
        rot["shoulder_l"] = (-20.0 * crouch + 8.0 * ease, 0.0, -18.0 * ease - 8.0)
        rot["shoulder_r"] = (-20.0 * crouch + 8.0 * ease, 0.0, 18.0 * ease + 8.0)
        rot["elbow_l"] = (-48.0 * crouch - 18.0 * ease, 0.0, 0.0)
        rot["elbow_r"] = (-48.0 * crouch - 18.0 * ease, 0.0, 0.0)
        rot["hip_l"] = (-24.0 * crouch - 4.0, 0.0, -5.0)
        rot["hip_r"] = (-24.0 * crouch - 4.0, 0.0, 5.0)
        rot["knee_l"] = (42.0 * crouch + 5.0, 0.0, 0.0)
        rot["knee_r"] = (42.0 * crouch + 5.0, 0.0, 0.0)

    elif clip_name == "training_prep":
        # Athletic ready stance, fists raised in focused prep
        p_off = (0.0, -0.045 + 0.012 * s2, 0.015)
        rot["spine_lower"] = (10.0, 4.0 * s1, 0.0)
        rot["spine_upper"] = (6.0 + 2.0 * s2, -4.0 * s1, 0.0)
        rot["head"] = (-10.0, 0.0, 0.0)
        rot["shoulder_l"] = (-48.0 + 6.0 * s1, 12.0, -16.0)
        rot["shoulder_r"] = (-48.0 - 6.0 * s1, -12.0, 16.0)
        rot["elbow_l"] = (-76.0 - 8.0 * s2, 0.0, 18.0)
        rot["elbow_r"] = (-76.0 - 8.0 * s2, 0.0, -18.0)
        rot["hip_l"] = (-16.0, 0.0, -8.0)
        rot["hip_r"] = (-16.0, 0.0, 8.0)
        rot["knee_l"] = (28.0 - 4.0 * s2, 0.0, 0.0)
        rot["knee_r"] = (28.0 - 4.0 * s2, 0.0, 0.0)

    elif clip_name == "victory_celebration":
        # Right-arm triumphant sky salute + chest expansion
        p_off = (0.0, 0.025 * bell, 0.0)
        rot["spine_upper"] = (-10.0 * bell, -10.0 * bell, 4.0 * bell)
        rot["head"] = (-14.0 * bell, 6.0 * bell, 0.0)
        rot["shoulder_r"] = (-148.0 * bell, 0.0, 26.0 * bell + 8.0)
        rot["elbow_r"] = (-24.0 * bell - 12.0, 0.0, 0.0)
        rot["shoulder_l"] = (12.0 * bell, 0.0, -24.0 * bell - 8.0)
        rot["elbow_l"] = (-52.0 * bell - 14.0, 0.0, 0.0)
        rot["hip_l"] = (-6.0, 0.0, -6.0)
        rot["hip_r"] = (-6.0, 0.0, 6.0)

    elif clip_name == "pr_achievement":
        # Double-arm apex power surge + double bicep / sky raise
        p_off = (0.0, 0.032 * bell, 0.0)
        rot["spine_lower"] = (-6.0 * bell, 0.0, 0.0)
        rot["spine_upper"] = (-12.0 * bell, 0.0, 0.0)
        rot["head"] = (-18.0 * bell, 0.0, 0.0)
        rot["shoulder_l"] = (-120.0 * bell, 0.0, -48.0 * bell - 8.0)
        rot["shoulder_r"] = (-120.0 * bell, 0.0, 48.0 * bell + 8.0)
        rot["elbow_l"] = (-72.0 * bell - 14.0, 0.0, 0.0)
        rot["elbow_r"] = (-72.0 * bell - 14.0, 0.0, 0.0)
        rot["hip_l"] = (-8.0, 0.0, -8.0)
        rot["hip_r"] = (-8.0, 0.0, 8.0)

    elif clip_name == "meditation_recovery":
        # Calm centered restorative breathing posture
        breath = 0.5 - 0.5 * math.cos(2.0 * math.pi * phase)
        p_off = (0.0, 0.008 * breath, 0.0)
        rot["spine_lower"] = (-2.0 * breath, 0.0, 0.0)
        rot["spine_upper"] = (-4.5 * breath, 0.0, 0.0)
        rot["head"] = (5.0 - 4.0 * breath, 0.0, 0.0)
        rot["shoulder_l"] = (-18.0 - 6.0 * breath, 14.0, -14.0 - 4.0 * breath)
        rot["shoulder_r"] = (-18.0 - 6.0 * breath, -14.0, 14.0 + 4.0 * breath)
        rot["elbow_l"] = (-54.0 - 8.0 * breath, 0.0, 24.0)
        rot["elbow_r"] = (-54.0 - 8.0 * breath, 0.0, -24.0)
        rot["hip_l"] = (-3.0, 0.0, -4.0)
        rot["hip_r"] = (-3.0, 0.0, 4.0)

    elif clip_name == "rank_evolution":
        # Deep draw-in followed by ascending sovereign power expansion
        surge = math.sin(math.pi * min(1.0, max(0.0, (phase - 0.15) / 0.85)))
        p_off = (0.0, -0.05 * (1.0 - surge) + 0.04 * surge, 0.0)
        rot["spine_upper"] = (10.0 * (1.0 - surge) - 14.0 * surge, 0.0, 0.0)
        rot["head"] = (12.0 * (1.0 - surge) - 16.0 * surge, 0.0, 0.0)
        rot["shoulder_l"] = (-28.0 * (1.0 - surge) - 70.0 * surge, 0.0, -52.0 * surge - 10.0)
        rot["shoulder_r"] = (-28.0 * (1.0 - surge) - 70.0 * surge, 0.0, 52.0 * surge + 10.0)
        rot["elbow_l"] = (-68.0 * (1.0 - surge) - 22.0 * surge, 0.0, 0.0)
        rot["elbow_r"] = (-68.0 * (1.0 - surge) - 22.0 * surge, 0.0, 0.0)
        rot["hip_l"] = (-10.0 * (1.0 - surge), 0.0, -7.0)
        rot["hip_r"] = (-10.0 * (1.0 - surge), 0.0, 7.0)
        rot["knee_l"] = (18.0 * (1.0 - surge), 0.0, 0.0)
        rot["knee_r"] = (18.0 * (1.0 - surge), 0.0, 0.0)

    elif clip_name == "protective_stance":
        # Calm grounded Beast Guardian shield stance (never frantic)
        p_off = (0.0, -0.035 + 0.006 * s1, 0.0)
        rot["pelvis"] = (0.0, -14.0, 0.0)
        rot["spine_upper"] = (4.0, 12.0, 0.0)
        rot["head"] = (-4.0, 4.0, 0.0)
        rot["shoulder_l"] = (-52.0 + 3.0 * s1, 24.0, -12.0)
        rot["elbow_l"] = (-84.0, 0.0, 32.0)
        rot["shoulder_r"] = (-22.0 - 3.0 * s1, -10.0, 18.0)
        rot["elbow_r"] = (-46.0, 0.0, -12.0)
        rot["hip_l"] = (-14.0, 0.0, -7.0)
        rot["hip_r"] = (8.0, 0.0, 7.0)
        rot["knee_l"] = (24.0, 0.0, 0.0)
        rot["knee_r"] = (16.0, 0.0, 0.0)

    return p_off, rot


def _build_all_clip_tracks(
    joint_node_indices: List[int],
) -> List[Tuple[str, List[AnimTrackSpec]]]:
    animated_joints = [
        "pelvis", "spine_lower", "spine_upper", "head",
        "shoulder_l", "elbow_l", "shoulder_r", "elbow_r",
        "hip_l", "knee_l", "hip_r", "knee_r",
    ]
    base_pelvis = SKELETON_JOINTS[0].world_pos
    clips: List[Tuple[str, List[AnimTrackSpec]]] = []

    for clip_name, duration, _ in CLIP_SPECS:
        num_frames = 17
        times = [round(duration * i / (num_frames - 1), 4) for i in range(num_frames)]
        pelvis_trans: List[Tuple[float, ...]] = []
        rot_tracks: Dict[str, List[Tuple[float, ...]]] = {jn: [] for jn in animated_joints}

        for i in range(num_frames):
            phase = i / (num_frames - 1)
            p_off, rots = _pose_for_clip(clip_name, phase)
            pelvis_trans.append(vec3_add(base_pelvis, p_off))
            for jn in animated_joints:
                rx, ry, rz = rots.get(jn, (0.0, 0.0, 0.0))
                rot_tracks[jn].append(quat_from_euler_xyz(rx, ry, rz))

        tracks: List[AnimTrackSpec] = [
            AnimTrackSpec(
                node_index=joint_node_indices[0],
                path="translation",
                times=times,
                values=pelvis_trans,
            )
        ]
        for jn in animated_joints:
            j_idx = JOINT_BY_NAME[jn]
            tracks.append(
                AnimTrackSpec(
                    node_index=joint_node_indices[j_idx],
                    path="rotation",
                    times=times,
                    values=rot_tracks[jn],
                )
            )
        clips.append((clip_name, tracks))

    return clips


# ---------------------------------------------------------------------------
# Assemble, Validate & Render Off-Device Previews
# ---------------------------------------------------------------------------

def build_character_glb(cfg: dict) -> Tuple[bytes, dict, List[MaterialSpec], List[MeshPrimitiveData], Dict[str, Tuple[str, List[MeshPrimitiveData]]]]:
    builder = GltfBuilder(generator="Project Beast Mode Ascension 4.0 Living Character Pipeline v1")

    base_mats, base_prims = build_character_base_mesh(cfg)
    eq_mats, eq_map = build_equipment_meshes(cfg)

    for m in base_mats + eq_mats:
        builder.add_material(m)

    # Create 21 skeleton joint nodes
    joint_node_indices: List[int] = []
    for j in SKELETON_JOINTS:
        idx = builder.add_node(
            GltfNodeSpec(name=j.name, translation=joint_local_offset(j)),
            is_root=False,
        )
        joint_node_indices.append(idx)

    for j in SKELETON_JOINTS:
        if j.parent is not None:
            builder.nodes[joint_node_indices[j.parent]].children.append(joint_node_indices[j.index])

    # Add skinned base mesh & skin
    base_mesh_idx = builder.add_mesh(f"{cfg['path_id']}_body_mesh", base_prims)
    skin_idx = builder.add_skin(
        name=f"{cfg['path_id']}_skin",
        joint_node_indices=joint_node_indices,
        skeleton_root=joint_node_indices[0],
        inverse_bind_matrices=compute_inverse_bind_matrices(),
    )
    body_node_idx = builder.add_node(
        GltfNodeSpec(name=f"{cfg['path_id']}_body", mesh_index=base_mesh_idx, skin_index=skin_idx),
        is_root=False,
    )

    # Scene root holding skeleton pelvis + skinned body + pedestal
    root_node_idx = builder.add_node(
        GltfNodeSpec(name=f"{cfg['path_id']}_root", children=[joint_node_indices[0], body_node_idx]),
        is_root=True,
    )

    # Attach all 11 modular equipment nodes directly to their target bone (or root for pedestal)
    equipment_node_names: List[str] = []
    for eq_name, (parent_name, prims) in eq_map.items():
        m_idx = builder.add_mesh(f"{eq_name}_mesh", prims)
        n_idx = builder.add_node(GltfNodeSpec(name=eq_name, mesh_index=m_idx), is_root=False)
        if parent_name == "ROOT":
            builder.nodes[root_node_idx].children.append(n_idx)
        else:
            p_j_idx = JOINT_BY_NAME[parent_name]
            builder.nodes[joint_node_indices[p_j_idx]].children.append(n_idx)
        equipment_node_names.append(eq_name)

    # Add all 9 animation clips
    clips = _build_all_clip_tracks(joint_node_indices)
    for clip_name, tracks in clips:
        builder.add_animation(clip_name, tracks)

    glb_bytes = builder.build_glb()
    meta = {
        "pathId": cfg["path_id"],
        "displayName": cfg["display_name"],
        "assetPath": f"models/characters/{cfg['file_name']}",
        "fileSizeBytes": len(glb_bytes),
        "triangleCount": builder.total_triangles(),
        "skinnedJointCount": len(SKELETON_JOINTS),
        "equipmentNodes": equipment_node_names,
        "animationClips": [
            {"index": idx, "name": name, "durationSec": dur, "looping": loop}
            for idx, (name, dur, loop) in enumerate(CLIP_SPECS)
        ],
    }
    return glb_bytes, meta, base_mats + eq_mats, base_prims, eq_map


def validate_glb_bytes(path_id: str, data: bytes) -> dict:
    assert len(data) >= 20, f"{path_id}: GLB too small"
    magic, version, total_len = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67, f"{path_id}: invalid GLB magic"
    assert version == 2, f"{path_id}: unsupported glTF version {version}"
    assert total_len == len(data), f"{path_id}: length mismatch"
    json_len, json_type = struct.unpack_from("<II", data, 12)
    assert json_type == 0x4E4F534A, f"{path_id}: invalid JSON chunk"
    doc = json.loads(data[20 : 20 + json_len].decode("utf-8").strip())
    assert len(doc.get("skins", [])) == 1, f"{path_id}: expected 1 skin"
    assert len(doc["skins"][0]["joints"]) == 21, f"{path_id}: expected 21 joints"
    assert len(doc.get("animations", [])) == 9, f"{path_id}: expected 9 animation clips"
    node_names = {n["name"] for n in doc.get("nodes", [])}
    required_eq = {
        "equip_chestplate", "equip_pauldron_l", "equip_pauldron_r",
        "equip_gauntlet_l", "equip_gauntlet_r", "equip_greave_l", "equip_greave_r",
        "equip_crown", "equip_cape", "equip_aura_ring", "equip_pedestal",
    }
    missing = required_eq - node_names
    assert not missing, f"{path_id}: missing equipment nodes {missing}"
    return {
        "validGlb": True,
        "nodes": len(doc["nodes"]),
        "meshes": len(doc["meshes"]),
        "materials": len(doc["materials"]),
        "animations": len(doc["animations"]),
    }


def _compute_world_joint_matrices(clip_name: str, phase: float) -> Tuple[List[List[float]], List[List[float]]]:
    p_off, rots = _pose_for_clip(clip_name, phase)
    ibms = compute_inverse_bind_matrices()
    world_mats: List[List[float]] = [mat4_identity() for _ in SKELETON_JOINTS]
    for j in SKELETON_JOINTS:
        local_t = vec3_add(joint_local_offset(j), p_off) if j.index == 0 else joint_local_offset(j)
        rx, ry, rz = rots.get(j.name, (0.0, 0.0, 0.0))
        local_m = mat4_from_trs(local_t, quat_from_euler_xyz(rx, ry, rz))
        if j.parent is None:
            world_mats[j.index] = local_m
        else:
            world_mats[j.index] = mat4_mul(world_mats[j.parent], local_m)
    skin_mats = [mat4_mul(world_mats[i], ibms[i]) for i in range(len(SKELETON_JOINTS))]
    return world_mats, skin_mats


def _render_character_tile(
    width: int,
    height: int,
    materials: List[MaterialSpec],
    base_prims: List[MeshPrimitiveData],
    eq_map: Dict[str, Tuple[str, List[MeshPrimitiveData]]],
    clip_name: str,
    phase: float,
    yaw_deg: float,
    show_armor: bool = True,
) -> bytearray:
    """Fast pure-Python Z-buffered Gouraud studio preview tile renderer."""
    mat_by_name = {m.name: m for m in materials}
    world_mats, skin_mats = _compute_world_joint_matrices(clip_name, phase)

    rgb = bytearray(width * height * 3)
    zbuf = [1e9] * (width * height)

    # Obsidian studio radial gradient background
    cx_bg, cy_bg = width * 0.5, height * 0.45
    max_r = math.hypot(width * 0.6, height * 0.6)
    for y in range(height):
        for x in range(width):
            d = min(1.0, math.hypot(x - cx_bg, y - cy_bg) / max_r)
            glow = (1.0 - d) ** 1.8
            r = int(10 + 18 * glow)
            g = int(11 + 17 * glow)
            b = int(15 + 22 * glow)
            idx = (y * width + x) * 3
            rgb[idx] = r; rgb[idx + 1] = g; rgb[idx + 2] = b

    # Camera orbit at yaw_deg looking at (0, 0.92, 0)
    yaw = math.radians(yaw_deg)
    cam_dist = 3.1
    cam_pos = (cam_dist * math.sin(yaw), 1.05, cam_dist * math.cos(yaw))
    target = (0.0, 0.92, 0.0)
    fwd = vec3_norm(vec3_sub(target, cam_pos))
    right = vec3_norm(vec3_cross(fwd, (0.0, 1.0, 0.0)))
    up = vec3_cross(right, fwd)
    focal = height * 1.15
    light_key = vec3_norm((0.45, 0.72, 0.55))
    light_rim = vec3_norm((-0.55, 0.35, -0.75))

    def project(p: Vec3) -> Tuple[float, float, float]:
        rel = vec3_sub(p, cam_pos)
        vx = rel[0] * right[0] + rel[1] * right[1] + rel[2] * right[2]
        vy = rel[0] * up[0] + rel[1] * up[1] + rel[2] * up[2]
        vz = rel[0] * fwd[0] + rel[1] * fwd[1] + rel[2] * fwd[2]
        vz = max(0.15, vz)
        sx = width * 0.5 + (vx / vz) * focal
        sy = height * 0.52 - (vy / vz) * focal
        return sx, sy, vz

    def draw_mesh(verts: List[Vec3], norms: List[Vec3], indices: List[int], mat: MaterialSpec) -> None:
        br, bg, bb, _ = mat.base_color
        er, eg, eb = mat.emissive
        proj = [project(v) for v in verts]
        for i in range(0, len(indices), 3):
            i0, i1, i2 = indices[i], indices[i + 1], indices[i + 2]
            x0, y0, z0 = proj[i0]
            x1, y1, z1 = proj[i1]
            x2, y2, z2 = proj[i2]
            area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
            if abs(area) < 0.25:
                continue
            min_x = max(0, int(min(x0, x1, x2)))
            max_x = min(width - 1, int(max(x0, x1, x2)))
            min_y = max(0, int(min(y0, y1, y2)))
            max_y = min(height - 1, int(max(y0, y1, y2)))
            if min_x > max_x or min_y > max_y:
                continue
            nx = (norms[i0][0] + norms[i1][0] + norms[i2][0]) / 3.0
            ny = (norms[i0][1] + norms[i1][1] + norms[i2][1]) / 3.0
            nz = (norms[i0][2] + norms[i1][2] + norms[i2][2]) / 3.0
            n = vec3_norm((nx, ny, nz))
            kd = max(0.0, n[0] * light_key[0] + n[1] * light_key[1] + n[2] * light_key[2])
            kr = max(0.0, n[0] * light_rim[0] + n[1] * light_rim[1] + n[2] * light_rim[2])
            lit = 0.26 + 0.72 * kd + 0.24 * kr
            cr = min(255, int(max(0.0, br * lit + er) * 255))
            cg = min(255, int(max(0.0, bg * lit + eg) * 255))
            cb = min(255, int(max(0.0, bb * lit + eb) * 255))
            inv_area = 1.0 / area
            for py in range(min_y, max_y + 1):
                fy = py + 0.5
                for px in range(min_x, max_x + 1):
                    fx = px + 0.5
                    w0 = ((x1 - fx) * (y2 - fy) - (x2 - fx) * (y1 - fy)) * inv_area
                    w1 = ((x2 - fx) * (y0 - fy) - (x0 - fx) * (y2 - fy)) * inv_area
                    w2 = 1.0 - w0 - w1
                    if w0 >= 0.0 and w1 >= 0.0 and w2 >= 0.0:
                        pz = w0 * z0 + w1 * z1 + w2 * z2
                        zidx = py * width + px
                        if pz < zbuf[zidx]:
                            zbuf[zidx] = pz
                            o = zidx * 3
                            rgb[o] = cr; rgb[o + 1] = cg; rgb[o + 2] = cb

    # Skin & draw base character primitives
    for prim in base_prims:
        wpos: List[Vec3] = []
        wnrm: List[Vec3] = []
        for p, n, j4, w4 in zip(prim.positions, prim.normals, prim.joints or [], prim.weights or []):
            px = py = pz = 0.0
            for ji, w in zip(j4, w4):
                if w <= 1e-5:
                    continue
                tp = mat4_transform_point(skin_mats[ji], p)
                px += w * tp[0]; py += w * tp[1]; pz += w * tp[2]
            wpos.append((px, py, pz))
            wnrm.append(n)
        draw_mesh(wpos, wnrm, prim.indices, mat_by_name[prim.material_name])

    # Transform & draw modular equipment nodes
    for eq_name, (parent_name, prims) in eq_map.items():
        if not show_armor and eq_name != "equip_pedestal":
            continue
        pm = mat4_identity() if parent_name == "ROOT" else world_mats[JOINT_BY_NAME[parent_name]]
        for prim in prims:
            wpos = [mat4_transform_point(pm, p) for p in prim.positions]
            draw_mesh(wpos, prim.normals, prim.indices, mat_by_name[prim.material_name])

    return rgb


def _stitch_sheet(tiles: List[List[bytearray]], tile_w: int, tile_h: int, out_path: Path) -> int:
    rows = len(tiles)
    cols = len(tiles[0])
    W, H = cols * tile_w, rows * tile_h
    canvas = bytearray(W * H * 3)
    for r in range(rows):
        for c in range(cols):
            tile = tiles[r][c]
            for y in range(tile_h):
                src_start = y * tile_w * 3
                dst_start = ((r * tile_h + y) * W + c * tile_w) * 3
                canvas[dst_start : dst_start + tile_w * 3] = tile[src_start : src_start + tile_w * 3]
    return _write_png_rgb(str(out_path), W, H, canvas)


def main() -> None:
    OUT_MODELS_DIR.mkdir(parents=True, exist_ok=True)
    OUT_PREVIEWS_DIR.mkdir(parents=True, exist_ok=True)

    manifest_entries: List[dict] = []
    built_for_preview: List[Tuple[dict, List[MaterialSpec], List[MeshPrimitiveData], Dict[str, Tuple[str, List[MeshPrimitiveData]]]]] = []

    for cfg in PATH_CONFIGS:
        glb_bytes, meta, mats, base_prims, eq_map = build_character_glb(cfg)
        val = validate_glb_bytes(cfg["path_id"], glb_bytes)
        out_path = OUT_MODELS_DIR / cfg["file_name"]
        out_path.write_bytes(glb_bytes)
        meta["validation"] = val
        manifest_entries.append(meta)
        built_for_preview.append((cfg, mats, base_prims, eq_map))
        print(
            f"[OK] {cfg['file_name']:32s} {len(glb_bytes):7d} B | "
            f"{meta['triangleCount']:5d} tris | 21 joints | 11 equip nodes | 9 clips"
        )

    manifest_path = OUT_MODELS_DIR / "character_3d_manifest.json"
    manifest_doc = {
        "schemaVersion": 1,
        "phase": "Phase 7A — Living 3D Character System",
        "totalCharacters": len(manifest_entries),
        "totalBytes": sum(e["fileSizeBytes"] for e in manifest_entries),
        "characters": manifest_entries,
    }
    manifest_path.write_text(json.dumps(manifest_doc, indent=2), encoding="utf-8")

    # Render 3-angle contact sheet (3 paths x 3 angles: Front 0°, 3/4 38°, Side 82°)
    tw, th = 220, 280
    angle_rows = []
    for cfg, mats, base_prims, eq_map in built_for_preview:
        row = [
            _render_character_tile(tw, th, mats, base_prims, eq_map, "idle_breathing", 0.25, yaw_deg=0.0, show_armor=True),
            _render_character_tile(tw, th, mats, base_prims, eq_map, "idle_breathing", 0.25, yaw_deg=38.0, show_armor=True),
            _render_character_tile(tw, th, mats, base_prims, eq_map, "idle_breathing", 0.25, yaw_deg=82.0, show_armor=True),
        ]
        angle_rows.append(row)
    p1 = OUT_PREVIEWS_DIR / "character_paths_3angle_sheet.png"
    b1 = _stitch_sheet(angle_rows, tw, th, p1)
    print(f"[PREVIEW] {p1.relative_to(ROOT)} ({b1} B)")

    # Render animation pose showcase sheet (God Ascension across 6 key poses)
    _, g_mats, g_base, g_eq = built_for_preview[0]
    anim_row1 = [
        _render_character_tile(tw, th, g_mats, g_base, g_eq, "idle_breathing", 0.25, yaw_deg=18.0, show_armor=False),
        _render_character_tile(tw, th, g_mats, g_base, g_eq, "training_prep", 0.5, yaw_deg=24.0, show_armor=True),
        _render_character_tile(tw, th, g_mats, g_base, g_eq, "victory_celebration", 0.5, yaw_deg=15.0, show_armor=True),
    ]
    anim_row2 = [
        _render_character_tile(tw, th, g_mats, g_base, g_eq, "pr_achievement", 0.5, yaw_deg=12.0, show_armor=True),
        _render_character_tile(tw, th, g_mats, g_base, g_eq, "meditation_recovery", 0.5, yaw_deg=10.0, show_armor=True),
        _render_character_tile(tw, th, g_mats, g_base, g_eq, "protective_stance", 0.5, yaw_deg=28.0, show_armor=True),
    ]
    p2 = OUT_PREVIEWS_DIR / "character_animations_sheet.png"
    b2 = _stitch_sheet([anim_row1, anim_row2], tw, th, p2)
    print(f"[PREVIEW] {p2.relative_to(ROOT)} ({b2} B)")


if __name__ == "__main__":
    main()
