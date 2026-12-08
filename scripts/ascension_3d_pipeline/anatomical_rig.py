"""
Reusable Smooth-Skinned Anatomical Character Rig & Muscle Topology Builder (Ascension 3.0 Phase 4.1).

Upgrades the character mesh with higher-resolution anatomically sculpted cross-sections,
flush tapered muscle plates, brighter studio-readable slate graphite PBR shading, and
smooth dual-bone skinning across all 21 joints:
- 21-joint anatomical skeleton with continuous smooth-blended vertex weights
- Sculpted torso (sternal cleft, V-taper lats, oblique waist, spinal groove, glute contour),
  contoured shoulders, continuous sculpted arms & legs, athletic head/jaw/neck, hands, and shoes
- Flush anatomically contoured muscle-group overlays mapped to canonical `mat_muscle_*` materials
  (Primary = Warm Amber, Secondary = System Blue)
- Analytic 2-bone IK solver so hands lock cleanly onto dumbbells, barbells, and cable bars.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Dict, List, Optional, Tuple

from gltf_builder import (
    MaterialSpec,
    MeshPrimitiveData,
    Quat,
    Vec3,
    mat4_from_trs,
    mat4_invert_rigid,
    mat4_mul,
    mat4_transform_point,
    quat_from_euler_xyz,
    quat_from_to,
    quat_mul,
    quat_norm,
    quat_rotate_vec3,
    vec3_add,
    vec3_cross,
    vec3_dot,
    vec3_len,
    vec3_norm,
    vec3_scale,
    vec3_sub,
)

# ---------------------------------------------------------------------------
# Phase 4.1 Unified Visual Language Palette (Studio-Readable Slate Graphite)
# ---------------------------------------------------------------------------
COLOR_BODY_GRAPHITE = (0.34, 0.38, 0.44, 1.0)
COLOR_SHORTS_OBSIDIAN = (0.14, 0.16, 0.21, 1.0)
COLOR_SHORTS_TRIM = (0.82, 0.62, 0.22, 1.0)
COLOR_SHOE_CARBON = (0.19, 0.22, 0.27, 1.0)

# Primary: Warm Amber (#F59E0B), Secondary: System Blue (#38BDF8), Inactive: Slate Graphite
COLOR_PRIMARY_AMBER = (0.98, 0.64, 0.06, 1.0)
EMISSIVE_PRIMARY_AMBER = (0.38, 0.20, 0.02)
COLOR_SECONDARY_BLUE = (0.26, 0.76, 0.98, 1.0)
EMISSIVE_SECONDARY_BLUE = (0.09, 0.28, 0.44)


@dataclass(frozen=True)
class JointDef:
    index: int
    name: str
    parent: Optional[int]
    world_pos: Vec3


# 21-joint athletic humanoid skeleton (meters, standing bind pose facing +Z)
SKELETON_JOINTS: List[JointDef] = [
    JointDef(0, "pelvis", None, (0.0, 0.94, 0.0)),
    JointDef(1, "spine_lower", 0, (0.0, 1.08, 0.0)),
    JointDef(2, "spine_upper", 1, (0.0, 1.28, 0.0)),
    JointDef(3, "neck", 2, (0.0, 1.46, 0.0)),
    JointDef(4, "head", 3, (0.0, 1.56, 0.01)),
    JointDef(5, "clavicle_l", 2, (-0.065, 1.41, 0.0)),
    JointDef(6, "shoulder_l", 5, (-0.215, 1.40, 0.0)),
    JointDef(7, "elbow_l", 6, (-0.230, 1.11, -0.01)),
    JointDef(8, "wrist_l", 7, (-0.235, 0.85, 0.01)),
    JointDef(9, "clavicle_r", 2, (0.065, 1.41, 0.0)),
    JointDef(10, "shoulder_r", 9, (0.215, 1.40, 0.0)),
    JointDef(11, "elbow_r", 10, (0.230, 1.11, -0.01)),
    JointDef(12, "wrist_r", 11, (0.235, 0.85, 0.01)),
    JointDef(13, "hip_l", 0, (-0.105, 0.91, 0.0)),
    JointDef(14, "knee_l", 13, (-0.112, 0.50, 0.01)),
    JointDef(15, "ankle_l", 14, (-0.112, 0.08, -0.01)),
    JointDef(16, "foot_l", 15, (-0.112, 0.03, 0.11)),
    JointDef(17, "hip_r", 0, (0.105, 0.91, 0.0)),
    JointDef(18, "knee_r", 17, (0.112, 0.50, 0.01)),
    JointDef(19, "ankle_r", 18, (0.112, 0.08, -0.01)),
    JointDef(20, "foot_r", 19, (0.112, 0.03, 0.11)),
]

JOINT_BY_NAME: Dict[str, int] = {j.name: j.index for j in SKELETON_JOINTS}


def joint_local_offset(j: JointDef) -> Vec3:
    if j.parent is None:
        return j.world_pos
    p = SKELETON_JOINTS[j.parent].world_pos
    return vec3_sub(j.world_pos, p)


def compute_inverse_bind_matrices() -> List[List[float]]:
    return [mat4_invert_rigid(j.world_pos) for j in SKELETON_JOINTS]


# ---------------------------------------------------------------------------
# Sculpted Anatomical Cross-Section Modulators & Smooth Mesh Builders
# ---------------------------------------------------------------------------

def _anatomical_radius_modulation(shape_mode: str, ang: float) -> Tuple[float, float]:
    """
    Returns subtle harmonic (rx_mult, rz_mult) anatomical shaping around a cross-section ring
    where ang = +pi/2 is front (+Z), ang = -pi/2 is back (-Z), ang = 0/pi are lateral (+/-X).
    """
    ca = math.cos(ang)
    sa = math.sin(ang)
    if shape_mode == "torso_chest":
        # Sculpted sternal cleft at front center + bilateral pec swell + spinal groove in back
        front_cleft = -0.075 * math.exp(-((sa - 1.0) ** 2) * 28.0) if sa > 0.7 else 0.0
        pec_swell = 0.085 * (sa ** 2) * (ca ** 2) * 4.0 if sa > 0.0 else 0.0
        spine_groove = -0.075 * math.exp(-((sa + 1.0) ** 2) * 28.0) if sa < -0.7 else 0.0
        lat_wing = 0.055 * (ca ** 2) * (1.0 - max(0.0, sa) * 0.5)
        return 1.0 + lat_wing, 1.0 + front_cleft + pec_swell + spine_groove
    if shape_mode == "torso_abs":
        # Subtle rectus ridge + oblique waist pinch + lumbar spine groove
        ab_ridge = 0.055 * max(0.0, sa) * (1.0 - 0.35 * math.exp(-((sa - 1.0) ** 2) * 32.0))
        spine_groove = -0.08 * math.exp(-((sa + 1.0) ** 2) * 24.0) if sa < -0.6 else 0.0
        return 0.98 + 0.02 * abs(ca), 1.0 + ab_ridge + spine_groove
    if shape_mode == "torso_pelvis":
        # Sculpted gluteal contour on posterior with central cleft
        glute_cleft = -0.10 * math.exp(-((sa + 1.0) ** 2) * 28.0) if sa < -0.7 else 0.0
        glute_swell = 0.13 * (sa ** 2) * (ca ** 2) * 4.0 if sa < 0.0 else 0.0
        return 1.02, 1.0 + glute_cleft + glute_swell
    if shape_mode == "limb_thigh":
        # Anterior quad sweep + posterior hamstring fullness
        quad = 0.075 * max(0.0, sa) ** 1.5
        ham = 0.045 * max(0.0, -sa) ** 1.5
        return 1.0 + 0.03 * (ca ** 2), 1.0 + quad + ham
    if shape_mode == "limb_calf":
        # Posterior gastrocnemius fullness + anterior shin taper
        gastroc = 0.11 * max(0.0, -sa) ** 1.6
        shin = -0.06 * max(0.0, sa) ** 2.0
        return 1.0, 1.0 + gastroc + shin
    if shape_mode == "limb_upper_arm":
        # Subtle anterior bicep & posterior tricep fullness
        return 1.0, 1.0 + 0.06 * abs(sa)
    return 1.0, 1.0


def _append_lofted_tube(
    prim: MeshPrimitiveData,
    rings: List[Tuple[Vec3, float, float, float, Tuple[int, int, int, int], Tuple[float, float, float, float], str]],
    radial_segs: int = 18,
    cap_bottom: bool = True,
    cap_top: bool = True,
    z_squash_back: float = 1.0,
) -> None:
    """
    Appends a smooth anatomically sculpted lofted tube along cross-section rings.
    Each ring: (center_xyz, rx, rz, front_bias_z, joints4, weights4, shape_mode)
    """
    assert prim.joints is not None and prim.weights is not None
    # Ensure consistent bottom-to-top ring ordering so outward triangle winding & normals are NEVER inverted!
    if len(rings) >= 2 and rings[-1][0][1] < rings[0][0][1]:
        rings = list(reversed(rings))
    base_v = len(prim.positions)
    num_rings = len(rings)

    for center, rx, rz, z_bias, joints, weights, shape_mode in rings:
        cx, cy, cz = center
        for s in range(radial_segs):
            ang = (2.0 * math.pi * s) / radial_segs
            ca = math.cos(ang)
            sa = math.sin(ang)
            rx_m, rz_m = _anatomical_radius_modulation(shape_mode, ang)
            rz_eff = (rz if sa >= 0 else rz * z_squash_back) * rz_m
            x = cx + rx * rx_m * ca
            z = cz + z_bias + rz_eff * sa
            y = cy
            prim.positions.append((x, y, z))
            prim.normals.append((0.0, 0.0, 0.0))
            prim.joints.append(joints)
            prim.weights.append(weights)

    for r in range(num_rings - 1):
        r0 = base_v + r * radial_segs
        r1 = base_v + (r + 1) * radial_segs
        for s in range(radial_segs):
            sn = (s + 1) % radial_segs
            a, b = r0 + s, r0 + sn
            c, d = r1 + sn, r1 + s
            prim.indices.extend([a, c, b, a, d, c])

    if cap_bottom and num_rings > 0:
        c0, _, _, zb0, j0, w0, _ = rings[0]
        cap_idx = len(prim.positions)
        prim.positions.append((c0[0], c0[1] - 0.006, c0[2] + zb0))
        prim.normals.append((0.0, -1.0, 0.0))
        prim.joints.append(j0)
        prim.weights.append(w0)
        r0 = base_v
        for s in range(radial_segs):
            sn = (s + 1) % radial_segs
            prim.indices.extend([cap_idx, r0 + s, r0 + sn])

    if cap_top and num_rings > 0:
        ct, _, _, zbt, jt, wt, _ = rings[-1]
        cap_idx = len(prim.positions)
        prim.positions.append((ct[0], ct[1] + 0.006, ct[2] + zbt))
        prim.normals.append((0.0, 1.0, 0.0))
        prim.joints.append(jt)
        prim.weights.append(wt)
        rt = base_v + (num_rings - 1) * radial_segs
        for s in range(radial_segs):
            sn = (s + 1) % radial_segs
            prim.indices.extend([cap_idx, rt + sn, rt + s])


def _append_skinned_ellipsoid(
    prim: MeshPrimitiveData,
    center: Vec3,
    radii: Vec3,
    joints: Tuple[int, int, int, int],
    weights: Tuple[float, float, float, float],
    lat_segs: int = 9,
    lon_segs: int = 14,
    tilt_deg: Tuple[float, float, float] = (0.0, 0.0, 0.0),
    taper_y: float = 0.0,
) -> None:
    """
    Appends a smooth sculpted anatomical muscle contour or organic volume with optional
    vertical taper (`taper_y` in [-0.4..0.4]) so muscle bellies taper naturally toward tendons.
    """
    assert prim.joints is not None and prim.weights is not None
    q_tilt = quat_from_euler_xyz(*tilt_deg)
    rx, ry, rz = radii
    cx, cy, cz = center
    base_v = len(prim.positions)

    for i in range(lat_segs + 1):
        v = i / lat_segs
        phi = math.pi * v  # 0 (top) to pi (bottom)
        sp = math.sin(phi)
        cp = math.cos(phi)
        taper = max(0.45, 1.0 + taper_y * cp)
        for j in range(lon_segs + 1):
            u = j / lon_segs
            theta = 2.0 * math.pi * u
            local_p = (rx * taper * sp * math.cos(theta), ry * cp, rz * taper * sp * math.sin(theta))
            rp = quat_rotate_vec3(q_tilt, local_p)
            prim.positions.append((cx + rp[0], cy + rp[1], cz + rp[2]))
            local_n = vec3_norm((
                sp * math.cos(theta) / max(rx * taper, 1e-4),
                cp / max(ry, 1e-4),
                sp * math.sin(theta) / max(rz * taper, 1e-4),
            ))
            rn = vec3_norm(quat_rotate_vec3(q_tilt, local_n))
            prim.normals.append(rn)
            prim.joints.append(joints)
            prim.weights.append(weights)

    stride = lon_segs + 1
    for i in range(lat_segs):
        for j in range(lon_segs):
            a = base_v + i * stride + j
            b = a + 1
            c = a + stride
            d = c + 1
            if i != 0:
                prim.indices.extend([a, b, d])
            if i != lat_segs - 1:
                prim.indices.extend([a, d, c])


def recompute_smooth_normals(prim: MeshPrimitiveData) -> None:
    """Computes area-weighted smooth vertex normals across all triangles in the primitive."""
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


# ---------------------------------------------------------------------------
# Build Master Skinned Anatomical Character Mesh
# ---------------------------------------------------------------------------

def _build_limb_tube(
    prim: MeshPrimitiveData,
    profile: List[Tuple[Vec3, float, float, Tuple[int, int, int, int], Tuple[float, float, float, float], str]],
    radial_segs: int = 16,
    cap_ends: bool = True,
) -> None:
    rings = [(c, rx, rz, 0.0, j, w, sm) for (c, rx, rz, j, w, sm) in profile]
    _append_lofted_tube(prim, rings, radial_segs=radial_segs, cap_bottom=cap_ends, cap_top=cap_ends)


ANATOMICAL_BUILD_PROFILES: Dict[str, Dict[str, float]] = {
    "neutral": {
        "shoulder_x": 1.00,
        "waist_x": 1.00,
        "hip_x": 1.00,
        "chest_z": 1.00,
        "limb_scale": 1.00,
    },
    "masculine": {
        "shoulder_x": 1.07,
        "waist_x": 0.99,
        "hip_x": 0.96,
        "chest_z": 1.04,
        "limb_scale": 1.04,
    },
    "feminine": {
        "shoulder_x": 0.91,
        "waist_x": 0.90,
        "hip_x": 1.07,
        "chest_z": 0.98,
        "limb_scale": 0.94,
    },
}


def build_anatomical_character_primitives(
    primary_materials: Dict[str, str],
    secondary_materials: Dict[str, str],
    build_profile: str = "neutral",
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """
    Builds the complete skinned athletic character:
    - `mat_body_graphite`: Continuous sculpted studio-slate torso, arms, legs, neck, head
    - `mat_athletic_shorts`: Fitted matte obsidian compression shorts + gold waistband accent
    - `mat_athletic_shoes`: Sculpted training shoes on feet
    - Dedicated flush sculpted muscle-group primitives for Primary (Warm Amber) & Secondary (System Blue)
    - Supports `build_profile` (`neutral`, `masculine`, `feminine`) using the identical 21-joint rig
      so animations remain 100% shared without duplicating animation data.
    """
    prof = ANATOMICAL_BUILD_PROFILES.get(build_profile, ANATOMICAL_BUILD_PROFILES["neutral"])
    sh_x = prof["shoulder_x"]
    wa_x = prof["waist_x"]
    hp_x = prof["hip_x"]
    ch_z = prof["chest_z"]

    materials: List[MaterialSpec] = [
        MaterialSpec("mat_body_graphite", COLOR_BODY_GRAPHITE, metallic=0.08, roughness=0.44),
        MaterialSpec("mat_athletic_shorts", COLOR_SHORTS_OBSIDIAN, metallic=0.04, roughness=0.70),
        MaterialSpec("mat_shorts_trim", COLOR_SHORTS_TRIM, metallic=0.55, roughness=0.32),
        MaterialSpec("mat_athletic_shoes", COLOR_SHOE_CARBON, metallic=0.14, roughness=0.42),
    ]

    def make_prim(mat_name: str) -> MeshPrimitiveData:
        return MeshPrimitiveData(material_name=mat_name, joints=[], weights=[])

    body = make_prim("mat_body_graphite")
    shorts = make_prim("mat_athletic_shorts")
    shorts_trim = make_prim("mat_shorts_trim")
    shoes = make_prim("mat_athletic_shoes")

    # 1. CONTINUOUS SCULPTED ATHLETIC TORSO (Pelvis -> Tapered Waist -> Ribcage/Chest -> Traps -> Neck)
    torso_rings = [
        ((0.0, 0.865, 0.000), 0.142 * hp_x, 0.104 * hp_x, -0.004, (0, 1, 0, 0), (1.00, 0.00, 0.0, 0.0), "torso_pelvis"),
        ((0.0, 0.935, 0.000), 0.156 * hp_x, 0.114 * hp_x, -0.004, (0, 1, 0, 0), (0.90, 0.10, 0.0, 0.0), "torso_pelvis"),
        ((0.0, 1.005, 0.000), 0.144 * wa_x, 0.104, 0.002, (0, 1, 0, 0), (0.60, 0.40, 0.0, 0.0), "torso_abs"),
        ((0.0, 1.075, 0.000), 0.136 * wa_x, 0.098, 0.006, (0, 1, 2, 0), (0.20, 0.72, 0.08, 0.0), "torso_abs"),
        ((0.0, 1.150, 0.000), 0.148 * (0.5 * wa_x + 0.5 * sh_x), 0.106, 0.008, (1, 2, 0, 0), (0.50, 0.50, 0.0, 0.0), "torso_abs"),
        ((0.0, 1.225, 0.000), 0.172 * sh_x, 0.118 * ch_z, 0.010, (1, 2, 0, 0), (0.22, 0.78, 0.0, 0.0), "torso_chest"),
        ((0.0, 1.300, 0.000), 0.198 * sh_x, 0.128 * ch_z, 0.012, (2, 5, 9, 0), (0.88, 0.06, 0.06, 0.0), "torso_chest"),
        ((0.0, 1.368, 0.000), 0.212 * sh_x, 0.126 * ch_z, 0.008, (2, 5, 9, 0), (0.82, 0.09, 0.09, 0.0), "torso_chest"),
        ((0.0, 1.418, 0.000), 0.184 * sh_x, 0.104, 0.002, (2, 3, 5, 9), (0.60, 0.24, 0.08, 0.08), "none"),
        ((0.0, 1.455, 0.000), 0.092, 0.074, 0.000, (2, 3, 0, 0), (0.26, 0.74, 0.0, 0.0), "none"),
        ((0.0, 1.495, 0.000), 0.060, 0.060, 0.002, (3, 4, 0, 0), (0.76, 0.24, 0.0, 0.0), "none"),
        ((0.0, 1.545, 0.000), 0.054, 0.056, 0.005, (3, 4, 0, 0), (0.42, 0.58, 0.0, 0.0), "none"),
    ]
    _append_lofted_tube(body, torso_rings, radial_segs=22, cap_bottom=True, cap_top=True, z_squash_back=0.92)

    # Sculpted athletic head loft (chin -> jaw -> cheeks -> brow -> cranium)
    head_rings = [
        ((0.0, 1.542, 0.022), 0.036, 0.044, 0.014, (4, 3, 0, 0), (0.88, 0.12, 0.0, 0.0), "none"),
        ((0.0, 1.572, 0.018), 0.058, 0.068, 0.012, (4, 3, 0, 0), (0.94, 0.06, 0.0, 0.0), "none"),
        ((0.0, 1.612, 0.014), 0.072, 0.084, 0.008, (4, 3, 0, 0), (0.97, 0.03, 0.0, 0.0), "none"),
        ((0.0, 1.660, 0.010), 0.080, 0.094, 0.004, (4, 3, 0, 0), (1.00, 0.00, 0.0, 0.0), "none"),
        ((0.0, 1.710, 0.006), 0.074, 0.088, 0.000, (4, 0, 0, 0), (1.00, 0.00, 0.0, 0.0), "none"),
        ((0.0, 1.746, 0.004), 0.048, 0.056, 0.000, (4, 0, 0, 0), (1.00, 0.00, 0.0, 0.0), "none"),
    ]
    _append_lofted_tube(body, head_rings, radial_segs=18, cap_bottom=True, cap_top=True)

    # 2. CONTINUOUS SMOOTH-SKINNED LEFT & RIGHT ARMS (Seamless Deltoid Collar -> Bicep/Tricep -> Forearm -> Hand)
    for side, clav, sh, el, wr in [
        (-1.0, 5, 6, 7, 8),
        (1.0, 9, 10, 11, 12),
    ]:
        arm_profile = [
            ((side * 0.168, 1.402, 0.000), 0.068, 0.064, (2, clav, sh, 0), (0.35, 0.35, 0.30, 0.0), "none"),
            ((side * 0.208, 1.385, -0.002), 0.066, 0.064, (clav, sh, 0, 0), (0.22, 0.78, 0.0, 0.0), "limb_upper_arm"),
            ((side * 0.220, 1.318, -0.004), 0.058, 0.060, (sh, 0, 0, 0), (1.00, 0.0, 0.0, 0.0), "limb_upper_arm"),
            ((side * 0.225, 1.230, -0.006), 0.056, 0.062, (sh, el, 0, 0), (0.92, 0.08, 0.0, 0.0), "limb_upper_arm"),
            ((side * 0.229, 1.150, -0.008), 0.046, 0.048, (sh, el, 0, 0), (0.66, 0.34, 0.0, 0.0), "none"),
            ((side * 0.230, 1.105, -0.010), 0.044, 0.046, (sh, el, 0, 0), (0.45, 0.55, 0.0, 0.0), "none"),
            ((side * 0.232, 1.035, -0.004), 0.048, 0.050, (sh, el, 0, 0), (0.12, 0.88, 0.0, 0.0), "none"),
            ((side * 0.234, 0.945, 0.004), 0.039, 0.041, (el, wr, 0, 0), (0.85, 0.15, 0.0, 0.0), "none"),
            ((side * 0.235, 0.865, 0.010), 0.030, 0.028, (el, wr, 0, 0), (0.40, 0.60, 0.0, 0.0), "none"),
            ((side * 0.235, 0.828, 0.012), 0.032, 0.026, (wr, 0, 0, 0), (1.00, 0.0, 0.0, 0.0), "none"),
        ]
        _build_limb_tube(body, arm_profile, radial_segs=16, cap_ends=True)
        _append_skinned_ellipsoid(
            body, (side * 0.235, 0.794, 0.016), (0.034, 0.046, 0.035),
            (wr, 0, 0, 0), (1.0, 0.0, 0.0, 0.0), lat_segs=7, lon_segs=12, taper_y=-0.18
        )

    # 3. CONTINUOUS SMOOTH-SKINNED LEFT & RIGHT LEGS (Hip -> Sculpted Quad/Ham -> Knee -> Gastroc Calf -> Ankle -> Shoe)
    for side, hip, kn, ank, ft in [
        (-1.0, 13, 14, 15, 16),
        (1.0, 17, 18, 19, 20),
    ]:
        leg_profile = [
            ((side * 0.104, 0.920, 0.000), 0.092, 0.098, (0, hip, 0, 0), (0.45, 0.55, 0.0, 0.0), "limb_thigh"),
            ((side * 0.108, 0.815, 0.006), 0.088, 0.096, (0, hip, 0, 0), (0.12, 0.88, 0.0, 0.0), "limb_thigh"),
            ((side * 0.110, 0.680, 0.010), 0.080, 0.088, (hip, kn, 0, 0), (0.94, 0.06, 0.0, 0.0), "limb_thigh"),
            ((side * 0.111, 0.568, 0.010), 0.064, 0.070, (hip, kn, 0, 0), (0.75, 0.25, 0.0, 0.0), "limb_thigh"),
            ((side * 0.112, 0.495, 0.010), 0.056, 0.060, (hip, kn, 0, 0), (0.45, 0.55, 0.0, 0.0), "none"),
            ((side * 0.112, 0.395, -0.004), 0.059, 0.066, (hip, kn, 0, 0), (0.10, 0.90, 0.0, 0.0), "limb_calf"),
            ((side * 0.112, 0.275, -0.008), 0.048, 0.054, (kn, ank, 0, 0), (0.88, 0.12, 0.0, 0.0), "limb_calf"),
            ((side * 0.112, 0.145, -0.010), 0.036, 0.040, (kn, ank, 0, 0), (0.55, 0.45, 0.0, 0.0), "none"),
            ((side * 0.112, 0.078, -0.006), 0.034, 0.038, (ank, ft, 0, 0), (0.80, 0.20, 0.0, 0.0), "none"),
        ]
        _build_limb_tube(body, leg_profile, radial_segs=16, cap_ends=True)

        _append_skinned_ellipsoid(
            shoes, (side * 0.112, 0.042, 0.052), (0.049, 0.040, 0.124),
            (ank, ft, 0, 0), (0.55, 0.45, 0.0, 0.0), lat_segs=7, lon_segs=12
        )

    # 4. ATHLETIC COMPRESSION SHORTS + METALLIC GOLD WAISTBAND TRIM
    shorts_torso = [
        ((0.0, 0.855, 0.00), 0.151 * hp_x, 0.116 * hp_x, -0.004, (0, 1, 0, 0), (0.95, 0.05, 0.0, 0.0), "torso_pelvis"),
        ((0.0, 0.935, 0.00), 0.163 * hp_x, 0.122 * hp_x, -0.004, (0, 1, 0, 0), (0.88, 0.12, 0.0, 0.0), "torso_pelvis"),
        ((0.0, 0.992, 0.00), 0.153 * wa_x, 0.112, 0.002, (0, 1, 0, 0), (0.62, 0.38, 0.0, 0.0), "torso_abs"),
    ]
    _append_lofted_tube(shorts, shorts_torso, radial_segs=20, cap_bottom=True, cap_top=True)
    trim_rings = [
        ((0.0, 0.986, 0.00), 0.156 * wa_x, 0.115, 0.002, (0, 1, 0, 0), (0.62, 0.38, 0.0, 0.0), "torso_abs"),
        ((0.0, 1.008, 0.00), 0.155 * wa_x, 0.114, 0.002, (0, 1, 0, 0), (0.56, 0.44, 0.0, 0.0), "torso_abs"),
    ]
    _append_lofted_tube(shorts_trim, trim_rings, radial_segs=20, cap_bottom=False, cap_top=False)
    for side, hip in [(-1.0, 13), (1.0, 17)]:
        short_leg = [
            ((side * 0.105, 0.905, 0.002), 0.097, 0.104, (0, hip, 0, 0), (0.40, 0.60, 0.0, 0.0), "limb_thigh"),
            ((side * 0.109, 0.775, 0.007), 0.093, 0.100, (0, hip, 0, 0), (0.08, 0.92, 0.0, 0.0), "limb_thigh"),
            ((side * 0.110, 0.682, 0.010), 0.085, 0.092, (hip, 0, 0, 0), (1.00, 0.0, 0.0, 0.0), "limb_thigh"),
        ]
        _build_limb_tube(shorts, short_leg, radial_segs=16, cap_ends=True)

    recompute_smooth_normals(body)
    recompute_smooth_normals(shorts)
    recompute_smooth_normals(shorts_trim)
    recompute_smooth_normals(shoes)

    prims: List[MeshPrimitiveData] = [body, shorts, shorts_trim, shoes]

    # 5. FLUSH ANATOMICALLY CONTOURED MUSCLE OVERLAY PRIMITIVES
    all_zone_specs: List[Tuple[str, str, bool]] = []
    for zone, mat_name in primary_materials.items():
        all_zone_specs.append((zone, mat_name, True))
    for zone, mat_name in secondary_materials.items():
        if zone not in primary_materials:
            all_zone_specs.append((zone, mat_name, False))

    for zone, mat_name, is_primary in all_zone_specs:
        if is_primary:
            materials.append(
                MaterialSpec(
                    mat_name,
                    COLOR_PRIMARY_AMBER,
                    metallic=0.08,
                    roughness=0.36,
                    emissive=EMISSIVE_PRIMARY_AMBER,
                )
            )
        else:
            materials.append(
                MaterialSpec(
                    mat_name,
                    COLOR_SECONDARY_BLUE,
                    metallic=0.08,
                    roughness=0.40,
                    emissive=EMISSIVE_SECONDARY_BLUE,
                )
            )
        m_prim = make_prim(mat_name)
        _populate_muscle_zone_geometry(m_prim, zone)
        recompute_smooth_normals(m_prim)
        if m_prim.indices:
            prims.append(m_prim)

    return materials, prims


def _populate_muscle_zone_geometry(prim: MeshPrimitiveData, zone: str) -> None:
    """Sculpts flush, tapered bilateral anatomical muscle plates skinned to their driving bones."""
    if zone == "upper_chest":
        for side, clav in [(-1.0, 5), (1.0, 9)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.088, 1.344, 0.106), (0.088, 0.044, 0.038),
                (2, clav, 0, 0), (0.82, 0.18, 0.0, 0.0),
                lat_segs=9, lon_segs=14, tilt_deg=(6.0, -side * 16.0, side * 8.0), taper_y=-0.10
            )
    elif zone == "chest":
        for side, clav in [(-1.0, 5), (1.0, 9)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.088, 1.308, 0.098), (0.094, 0.062, 0.028),
                (2, clav, 0, 0), (0.85, 0.15, 0.0, 0.0),
                lat_segs=9, lon_segs=14, tilt_deg=(4.0, -side * 15.0, side * 5.0), taper_y=0.06
            )
    elif zone == "front_delts":
        for side, clav, sh in [(-1.0, 5, 6), (1.0, 9, 10)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.194, 1.374, 0.026), (0.044, 0.058, 0.034),
                (sh, clav, 0, 0), (0.78, 0.22, 0.0, 0.0),
                lat_segs=9, lon_segs=12, tilt_deg=(10.0, -side * 16.0, 0.0), taper_y=0.20
            )
    elif zone == "lateral_delts":
        for side, clav, sh in [(-1.0, 5, 6), (1.0, 9, 10)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.214, 1.374, 0.000), (0.042, 0.070, 0.050),
                (sh, clav, 0, 0), (0.82, 0.18, 0.0, 0.0),
                lat_segs=9, lon_segs=14, tilt_deg=(0.0, 0.0, -side * 8.0), taper_y=0.24
            )
    elif zone == "rear_delts":
        for side, clav, sh in [(-1.0, 5, 6), (1.0, 9, 10)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.194, 1.374, -0.030), (0.044, 0.056, 0.032),
                (sh, clav, 0, 0), (0.78, 0.22, 0.0, 0.0),
                lat_segs=9, lon_segs=12, tilt_deg=(-10.0, side * 16.0, 0.0), taper_y=0.18
            )
    elif zone == "upper_traps":
        for side, clav in [(-1.0, 5), (1.0, 9)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.088, 1.430, -0.018), (0.076, 0.032, 0.042),
                (2, 3, clav, 0), (0.45, 0.35, 0.20, 0.0),
                lat_segs=8, lon_segs=12, tilt_deg=(-8.0, 0.0, -side * 22.0)
            )
    elif zone == "lats":
        for side in (-1.0, 1.0):
            _append_skinned_ellipsoid(
                prim, (side * 0.124, 1.248, -0.056), (0.074, 0.132, 0.038),
                (2, 1, 0, 0), (0.72, 0.28, 0.0, 0.0),
                lat_segs=10, lon_segs=14, tilt_deg=(-5.0, side * 24.0, -side * 10.0), taper_y=0.26
            )
    elif zone == "mid_back" or zone == "upper_back":
        for side in (-1.0, 1.0):
            _append_skinned_ellipsoid(
                prim, (side * 0.062, 1.326, -0.074), (0.064, 0.082, 0.030),
                (2, 1, 0, 0), (0.85, 0.15, 0.0, 0.0),
                lat_segs=9, lon_segs=12, tilt_deg=(-4.0, side * 10.0, 0.0), taper_y=0.12
            )
    elif zone == "lower_back":
        for side in (-1.0, 1.0):
            _append_skinned_ellipsoid(
                prim, (side * 0.046, 1.080, -0.070), (0.048, 0.098, 0.034),
                (1, 0, 0, 0), (0.72, 0.28, 0.0, 0.0),
                lat_segs=8, lon_segs=12
            )
    elif zone == "biceps":
        for side, sh, el in [(-1.0, 6, 7), (1.0, 10, 11)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.224, 1.236, 0.034), (0.048, 0.106, 0.046),
                (sh, el, 0, 0), (0.86, 0.14, 0.0, 0.0),
                lat_segs=9, lon_segs=12, taper_y=0.06
            )
    elif zone == "triceps":
        for side, sh, el in [(-1.0, 6, 7), (1.0, 10, 11)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.226, 1.242, -0.038), (0.048, 0.102, 0.042),
                (sh, el, 0, 0), (0.86, 0.14, 0.0, 0.0),
                lat_segs=9, lon_segs=12, taper_y=0.16
            )
    elif zone == "forearms":
        for side, el, wr in [(-1.0, 7, 8), (1.0, 11, 12)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.233, 1.005, 0.014), (0.046, 0.090, 0.042),
                (el, wr, 0, 0), (0.82, 0.18, 0.0, 0.0),
                lat_segs=8, lon_segs=12, taper_y=0.28
            )
    elif zone == "glutes":
        for side, hip in [(-1.0, 13), (1.0, 17)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.088, 0.892, -0.068), (0.088, 0.098, 0.058),
                (0, hip, 0, 0), (0.58, 0.42, 0.0, 0.0),
                lat_segs=9, lon_segs=14
            )
    elif zone == "hamstrings":
        for side, hip, kn in [(-1.0, 13, 14), (1.0, 17, 18)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.110, 0.690, -0.042), (0.068, 0.168, 0.054),
                (hip, kn, 0, 0), (0.85, 0.15, 0.0, 0.0),
                lat_segs=9, lon_segs=14, taper_y=0.14
            )
    elif zone == "quads":
        for side, hip, kn in [(-1.0, 13, 14), (1.0, 17, 18)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.112, 0.698, 0.048), (0.072, 0.168, 0.054),
                (hip, kn, 0, 0), (0.85, 0.15, 0.0, 0.0),
                lat_segs=9, lon_segs=14, taper_y=0.14
            )
    elif zone == "calves":
        for side, kn, ank in [(-1.0, 14, 15), (1.0, 18, 19)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.112, 0.360, -0.036), (0.052, 0.112, 0.044),
                (kn, ank, 0, 0), (0.88, 0.12, 0.0, 0.0),
                lat_segs=8, lon_segs=12, taper_y=0.26
            )
    elif zone == "abs":
        rows = [
            (1.196, (1, 2, 0, 0), (0.65, 0.35, 0.0, 0.0)),
            (1.116, (1, 0, 0, 0), (0.82, 0.18, 0.0, 0.0)),
            (1.034, (0, 1, 0, 0), (0.65, 0.35, 0.0, 0.0)),
        ]
        for y_pos, j4, w4 in rows:
            for side in (-1.0, 1.0):
                _append_skinned_ellipsoid(
                    prim, (side * 0.044, y_pos, 0.100), (0.046, 0.044, 0.032),
                    j4, w4, lat_segs=7, lon_segs=12
                )
    elif zone == "hip_flexors":
        for side, hip in [(-1.0, 13), (1.0, 17)]:
            _append_skinned_ellipsoid(
                prim, (side * 0.094, 0.905, 0.076), (0.054, 0.068, 0.036),
                (0, hip, 0, 0), (0.45, 0.55, 0.0, 0.0),
                lat_segs=7, lon_segs=12
            )
    elif zone == "obliques":
        for side in (-1.0, 1.0):
            _append_skinned_ellipsoid(
                prim, (side * 0.126, 1.090, 0.048), (0.036, 0.098, 0.056),
                (1, 0, 2, 0), (0.64, 0.20, 0.16, 0.0),
                lat_segs=8, lon_segs=12, taper_y=-0.12
            )


# ---------------------------------------------------------------------------
# Forward Kinematics & Analytic 2-Bone Arm/Leg IK Solver
# ---------------------------------------------------------------------------

def evaluate_skeleton_world_matrices(
    pelvis_translation: Vec3,
    joint_local_rotations: Dict[int, Quat],
) -> List[List[float]]:
    """Computes column-major world matrices for all 21 joints."""
    world_mats: List[List[float]] = [mat4_from_trs((0, 0, 0), (0, 0, 0, 1)) for _ in SKELETON_JOINTS]
    for j in SKELETON_JOINTS:
        rot = joint_local_rotations.get(j.index, (0.0, 0.0, 0.0, 1.0))
        if j.parent is None:
            local = mat4_from_trs(pelvis_translation, rot)
            world_mats[j.index] = local
        else:
            offset = joint_local_offset(j)
            local = mat4_from_trs(offset, rot)
            world_mats[j.index] = mat4_mul(world_mats[j.parent], local)
    return world_mats


def _quat_conj(q: Quat) -> Quat:
    return (-q[0], -q[1], -q[2], q[3])


def _world_rotation_of(joint_idx: int, joint_local_rotations: Dict[int, Quat]) -> Quat:
    chain: List[int] = []
    cur: Optional[int] = joint_idx
    while cur is not None:
        chain.append(cur)
        cur = SKELETON_JOINTS[cur].parent
    q = (0.0, 0.0, 0.0, 1.0)
    for idx in reversed(chain):
        q = quat_mul(q, joint_local_rotations.get(idx, (0.0, 0.0, 0.0, 1.0)))
    return quat_norm(q)


def solve_two_bone_ik_world(
    root_idx: int,
    mid_idx: int,
    end_idx: int,
    target_world: Vec3,
    pole_world: Vec3,
    pelvis_translation: Vec3,
    joint_local_rotations: Dict[int, Quat],
) -> Tuple[Quat, Quat]:
    """
    Exact analytic 2-bone IK solver returning `(root_local_quat, mid_local_quat)` so that
    `end_idx` reaches `target_world` with the elbow/knee pointing toward `pole_world`.
    """
    parent_idx = SKELETON_JOINTS[root_idx].parent
    assert parent_idx is not None
    world_mats = evaluate_skeleton_world_matrices(pelvis_translation, joint_local_rotations)
    root_pos = mat4_transform_point(world_mats[root_idx], (0.0, 0.0, 0.0))
    parent_world_q = _world_rotation_of(parent_idx, joint_local_rotations)

    v_upper_bind = joint_local_offset(SKELETON_JOINTS[mid_idx])
    v_lower_bind = joint_local_offset(SKELETON_JOINTS[end_idx])
    l1 = vec3_len(v_upper_bind)
    l2 = vec3_len(v_lower_bind)

    to_target = vec3_sub(target_world, root_pos)
    dist = vec3_len(to_target)
    max_reach = (l1 + l2) * 0.996
    min_reach = abs(l1 - l2) + 0.02
    dist_clamped = max(min_reach, min(max_reach, dist))

    dir_t = vec3_norm(to_target)
    cos_a = (l1 * l1 + dist_clamped * dist_clamped - l2 * l2) / (2.0 * l1 * dist_clamped)
    cos_a = max(-1.0, min(1.0, cos_a))
    sin_a = math.sqrt(max(0.0, 1.0 - cos_a * cos_a))

    pole_vec = vec3_sub(pole_world, root_pos)
    proj = vec3_sub(pole_vec, vec3_scale(dir_t, vec3_dot(pole_vec, dir_t)))
    if vec3_len(proj) < 1e-5:
        proj = vec3_cross(dir_t, (0.0, 1.0, 0.0))
        if vec3_len(proj) < 1e-5:
            proj = (0.0, 0.0, 1.0)
    bend_dir = vec3_norm(proj)

    mid_world = vec3_add(
        root_pos,
        vec3_add(vec3_scale(dir_t, l1 * cos_a), vec3_scale(bend_dir, l1 * sin_a)),
    )
    end_clamped = vec3_add(root_pos, vec3_scale(dir_t, dist_clamped))

    desired_upper_world = vec3_norm(vec3_sub(mid_world, root_pos))
    desired_lower_world = vec3_norm(vec3_sub(end_clamped, mid_world))

    inv_parent_q = _quat_conj(parent_world_q)
    desired_upper_in_parent = quat_rotate_vec3(inv_parent_q, desired_upper_world)
    root_local_q = quat_from_to(v_upper_bind, desired_upper_in_parent)

    root_world_q = quat_norm(quat_mul(parent_world_q, root_local_q))
    inv_root_q = _quat_conj(root_world_q)
    desired_lower_in_root = quat_rotate_vec3(inv_root_q, desired_lower_world)
    mid_local_q = quat_from_to(v_lower_bind, desired_lower_in_root)

    return root_local_q, mid_local_q
