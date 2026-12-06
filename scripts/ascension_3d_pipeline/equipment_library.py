"""
Modular Studio Gym Equipment Mesh Library for Project Beast Mode — Ascension 3.0.

Generates clean, chamfered, low-poly PBR equipment assets:
- Studio obsidian floor plinth
- Adjustable Incline Bench (30° chest press / 45° incline curl)
- Hex Dumbbells (attached directly to wrist joints)
- Lat Pulldown Station (tower, overhead pulley, seat, thigh pad, curved wide-grip bar)
- Olympic Barbell with iron plates (for Romanian Deadlift)
- Flat Exercise Bench / Mat (for Reverse Crunch)
"""

from __future__ import annotations

import math
from typing import List, Tuple

from gltf_builder import (
    MaterialSpec,
    MeshPrimitiveData,
    Vec3,
    quat_from_euler_xyz,
    quat_rotate_vec3,
    vec3_cross,
    vec3_norm,
    vec3_sub,
)

# Equipment PBR materials
MAT_EQ_FRAME = MaterialSpec("mat_eq_frame_steel", (0.14, 0.16, 0.19, 1.0), metallic=0.68, roughness=0.34)
MAT_EQ_PAD = MaterialSpec("mat_eq_leather_pad", (0.09, 0.10, 0.12, 1.0), metallic=0.05, roughness=0.70)
MAT_EQ_CHROME = MaterialSpec("mat_eq_chrome", (0.76, 0.80, 0.84, 1.0), metallic=0.92, roughness=0.20)
MAT_EQ_IRON = MaterialSpec("mat_eq_iron_plate", (0.17, 0.19, 0.22, 1.0), metallic=0.58, roughness=0.42)
MAT_EQ_GOLD_RING = MaterialSpec("mat_eq_spartan_trim", (0.78, 0.56, 0.18, 1.0), metallic=0.72, roughness=0.30)
MAT_EQ_FLOOR = MaterialSpec("mat_studio_plinth", (0.08, 0.10, 0.11, 1.0), metallic=0.08, roughness=0.78)


def _append_box(
    prim: MeshPrimitiveData,
    center: Vec3,
    size: Vec3,
    rot_deg: Tuple[float, float, float] = (0.0, 0.0, 0.0),
) -> None:
    hx, hy, hz = size[0] * 0.5, size[1] * 0.5, size[2] * 0.5
    q = quat_from_euler_xyz(*rot_deg)
    cx, cy, cz = center

    faces = [
        # (normal, 4 corners CCW)
        ((0, 0, 1), [(-hx, -hy, hz), (hx, -hy, hz), (hx, hy, hz), (-hx, hy, hz)]),
        ((0, 0, -1), [(hx, -hy, -hz), (-hx, -hy, -hz), (-hx, hy, -hz), (hx, hy, -hz)]),
        ((1, 0, 0), [(hx, -hy, hz), (hx, -hy, -hz), (hx, hy, -hz), (hx, hy, hz)]),
        ((-1, 0, 0), [(-hx, -hy, -hz), (-hx, -hy, hz), (-hx, hy, hz), (-hx, hy, -hz)]),
        ((0, 1, 0), [(-hx, hy, hz), (hx, hy, hz), (hx, hy, -hz), (-hx, hy, -hz)]),
        ((0, -1, 0), [(-hx, -hy, -hz), (hx, -hy, -hz), (hx, -hy, hz), (-hx, -hy, hz)]),
    ]
    for n, corners in faces:
        rn = vec3_norm(quat_rotate_vec3(q, n))
        base = len(prim.positions)
        for p in corners:
            rp = quat_rotate_vec3(q, p)
            prim.positions.append((cx + rp[0], cy + rp[1], cz + rp[2]))
            prim.normals.append(rn)
        prim.indices.extend([base, base + 1, base + 2, base, base + 2, base + 3])


def _append_cylinder(
    prim: MeshPrimitiveData,
    center: Vec3,
    radius: float,
    length: float,
    axis: str = "y",
    segs: int = 12,
    rot_deg: Tuple[float, float, float] = (0.0, 0.0, 0.0),
) -> None:
    q = quat_from_euler_xyz(*rot_deg)
    cx, cy, cz = center
    hl = length * 0.5

    def to_local(a_val: float, u_val: float, v_val: float) -> Vec3:
        if axis == "x":
            return (a_val, u_val, v_val)
        if axis == "z":
            return (u_val, v_val, a_val)
        return (u_val, a_val, v_val)

    # Side wall
    base = len(prim.positions)
    for i in range(segs):
        ang = 2.0 * math.pi * i / segs
        ca, sa = math.cos(ang), math.sin(ang)
        n_loc = to_local(0.0, ca, sa)
        rn = vec3_norm(quat_rotate_vec3(q, n_loc))
        for a_val in (-hl, hl):
            p_loc = to_local(a_val, radius * ca, radius * sa)
            rp = quat_rotate_vec3(q, p_loc)
            prim.positions.append((cx + rp[0], cy + rp[1], cz + rp[2]))
            prim.normals.append(rn)
    for i in range(segs):
        ni = (i + 1) % segs
        a0, a1 = base + i * 2, base + i * 2 + 1
        b0, b1 = base + ni * 2, base + ni * 2 + 1
        prim.indices.extend([a0, b1, b0, a0, a1, b1])

    # Caps
    for end_sign in (-1.0, 1.0):
        n_loc = to_local(end_sign, 0.0, 0.0)
        rn = vec3_norm(quat_rotate_vec3(q, n_loc))
        c_idx = len(prim.positions)
        cp = quat_rotate_vec3(q, to_local(end_sign * hl, 0.0, 0.0))
        prim.positions.append((cx + cp[0], cy + cp[1], cz + cp[2]))
        prim.normals.append(rn)
        ring_base = len(prim.positions)
        for i in range(segs):
            ang = 2.0 * math.pi * i / segs
            p_loc = to_local(end_sign * hl, radius * math.cos(ang), radius * math.sin(ang))
            rp = quat_rotate_vec3(q, p_loc)
            prim.positions.append((cx + rp[0], cy + rp[1], cz + rp[2]))
            prim.normals.append(rn)
        for i in range(segs):
            ni = (i + 1) % segs
            if end_sign > 0:
                prim.indices.extend([c_idx, ring_base + ni, ring_base + i])
            else:
                prim.indices.extend([c_idx, ring_base + i, ring_base + ni])


# ---------------------------------------------------------------------------
# Reusable Equipment Builders
# ---------------------------------------------------------------------------

def build_studio_plinth(radius: float = 0.85) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    floor = MeshPrimitiveData(MAT_EQ_FLOOR.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    # Sleek obsidian platform top at y=0.0, subtle thin metallic ring recessed below edge
    _append_cylinder(floor, (0.0, -0.015, 0.0), radius, 0.030, axis="y", segs=28)
    _append_cylinder(trim, (0.0, -0.024, 0.0), radius + 0.016, 0.012, axis="y", segs=28)
    return [MAT_EQ_FLOOR, MAT_EQ_GOLD_RING], [floor, trim]


def build_hex_dumbbell(radius: float = 0.072, width: float = 0.28) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Centered at grip origin (0,0,0), handle aligned along X axis."""
    handle = MeshPrimitiveData(MAT_EQ_CHROME.name)
    heads = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(handle, (0.0, 0.0, 0.0), 0.017, width * 0.56, axis="x", segs=10)
    head_len = width * 0.24
    offset = width * 0.38
    for s in (-1.0, 1.0):
        _append_cylinder(heads, (s * offset, 0.0, 0.0), radius, head_len, axis="x", segs=6)
        _append_cylinder(trim, (s * (offset - head_len * 0.52), 0.0, 0.0), radius * 0.72, 0.010, axis="x", segs=6)
    return [MAT_EQ_CHROME, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [handle, heads, trim]


def build_incline_bench(backrest_angle_deg: float = 34.0) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """
    Adjustable incline bench oriented along Z axis (athlete faces +Z, backrest tilts toward -Z).
    Seat center around y=0.45, z=+0.12; backrest starts at (0, 0.45, -0.08) rising toward -Z.
    """
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Floor rails & spine beam
    _append_box(frame, (0.0, 0.04, -0.10), (0.08, 0.06, 1.24))
    _append_box(frame, (0.0, 0.03, 0.48), (0.48, 0.05, 0.07))
    _append_box(frame, (0.0, 0.03, -0.66), (0.54, 0.05, 0.07))
    # Front & rear upright posts
    _append_box(frame, (0.0, 0.22, 0.24), (0.06, 0.36, 0.06))
    _append_box(frame, (0.0, 0.26, -0.44), (0.06, 0.44, 0.06))

    # Seat pad
    _append_box(pad, (0.0, 0.43, 0.14), (0.30, 0.07, 0.36), rot_deg=(-8.0, 0.0, 0.0))

    # Angled backrest pad (pivoting around z = -0.06, y = 0.44)
    rad = math.radians(backrest_angle_deg)
    blen = 0.82
    by = 0.44 + math.sin(rad) * (blen * 0.5)
    bz = -0.06 - math.cos(rad) * (blen * 0.5)
    _append_box(pad, (0.0, by, bz), (0.29, 0.07, blen), rot_deg=(backrest_angle_deg, 0.0, 0.0))
    # Backrest frame backing & gold accent rail
    _append_box(frame, (0.0, by - 0.045, bz - 0.025), (0.12, 0.04, blen * 0.92), rot_deg=(backrest_angle_deg, 0.0, 0.0))
    _append_box(trim, (0.0, 0.42, 0.33), (0.31, 0.015, 0.02))

    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_lat_pulldown_station() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Lat pulldown frame: tower at z=+0.58, overhead beam to z=+0.06, seat at z=-0.04, thigh rollers at z=+0.18."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Base frame
    _append_box(frame, (0.0, 0.035, 0.22), (0.64, 0.06, 1.10))
    # Weight stack tower at front (+Z)
    _append_box(frame, (0.0, 1.05, 0.62), (0.42, 2.04, 0.24))
    # Weight stack plates silhouette
    for k in range(6):
        _append_box(trim if k == 2 else frame, (0.0, 0.25 + k * 0.11, 0.62), (0.32, 0.08, 0.16))
    # Overhead pulley arm extending back over athlete
    _append_box(frame, (0.0, 2.05, 0.34), (0.10, 0.10, 0.68))
    _append_cylinder(chrome, (0.0, 1.98, 0.04), 0.055, 0.04, axis="x", segs=12)
    # Seat post & padded seat
    _append_box(frame, (0.0, 0.24, -0.05), (0.08, 0.40, 0.08))
    _append_box(pad, (0.0, 0.46, -0.04), (0.32, 0.08, 0.38))
    # Thigh hold-down roller assembly
    _append_box(frame, (0.0, 0.44, 0.20), (0.06, 0.48, 0.06))
    _append_cylinder(pad, (-0.14, 0.64, 0.20), 0.052, 0.20, axis="x", segs=10)
    _append_cylinder(pad, (0.14, 0.64, 0.20), 0.052, 0.20, axis="x", segs=10)

    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_lat_pulldown_bar() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Wide-grip angled lat bar + vertical cable stub centered at bar center (0,0,0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    grip = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Center straight bar
    _append_cylinder(chrome, (0.0, 0.0, 0.0), 0.015, 0.72, axis="x", segs=10)
    # Angled outer grip wings
    for s in (-1.0, 1.0):
        _append_cylinder(grip, (s * 0.44, -0.032, 0.0), 0.018, 0.22, axis="x", segs=10, rot_deg=(0.0, 0.0, -s * 18.0))
    # Center carabiner swivel + vertical cable line reaching upward
    _append_cylinder(trim, (0.0, 0.04, 0.0), 0.022, 0.05, axis="y", segs=8)
    _append_cylinder(chrome, (0.0, 0.44, 0.0), 0.005, 0.80, axis="y", segs=6)
    return [MAT_EQ_CHROME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [chrome, grip, trim]


def build_olympic_barbell() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Olympic barbell centered at (0,0,0), shaft along X axis, chamfered iron plates on sleeves."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    iron = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(chrome, (0.0, 0.0, 0.0), 0.015, 1.82, axis="x", segs=12)
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.68, 0.0, 0.0), 0.024, 0.34, axis="x", segs=10)
        # Inner 20kg bumper plate + outer 10kg plate + gold collar
        _append_cylinder(iron, (s * 0.59, 0.0, 0.0), 0.205, 0.042, axis="x", segs=18)
        _append_cylinder(trim, (s * 0.59, 0.0, 0.0), 0.165, 0.046, axis="x", segs=18)
        _append_cylinder(iron, (s * 0.66, 0.0, 0.0), 0.165, 0.034, axis="x", segs=16)
        _append_cylinder(chrome, (s * 0.71, 0.0, 0.0), 0.036, 0.035, axis="x", segs=10)
    return [MAT_EQ_CHROME, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [chrome, iron, trim]


def build_floor_exercise_mat() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Sleek studio mat for floor core work (Reverse Crunch)."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_box(pad, (0.0, 0.018, 0.0), (0.72, 0.036, 1.85))
    _append_box(trim, (0.0, 0.020, 0.92), (0.72, 0.012, 0.025))
    _append_box(trim, (0.0, 0.020, -0.92), (0.72, 0.012, 0.025))
    return [MAT_EQ_PAD, MAT_EQ_GOLD_RING], [pad, trim]
