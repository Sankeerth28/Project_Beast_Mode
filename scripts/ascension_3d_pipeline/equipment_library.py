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
    Quat,
    Vec3,
    quat_from_euler_xyz,
    quat_from_to,
    quat_rotate_vec3,
    vec3_cross,
    vec3_len,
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
    """Sleek studio mat for floor core work (Reverse Crunch / Cable Crunch)."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_box(pad, (0.0, 0.018, 0.0), (0.72, 0.036, 1.85))
    _append_box(trim, (0.0, 0.020, 0.92), (0.72, 0.012, 0.025))
    _append_box(trim, (0.0, 0.020, -0.92), (0.72, 0.012, 0.025))
    return [MAT_EQ_PAD, MAT_EQ_GOLD_RING], [pad, trim]


# ---------------------------------------------------------------------------
# Phase 5.8 Stage B — Modular PBR Gym Machines & Animated Attachments
# ---------------------------------------------------------------------------

def build_chest_press_machine_frame(recline_deg: float = 4.0) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Seated Flat or Incline Chest Press machine frame with seat, backrest, and weight stack tower behind."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Heavy H-base footprint
    _append_box(frame, (0.0, 0.035, -0.22), (0.76, 0.06, 1.15))
    # Rear weight stack tower at z=-0.68
    _append_box(frame, (0.0, 0.88, -0.68), (0.48, 1.66, 0.24))
    for k in range(6):
        _append_box(trim if k == 3 else frame, (0.0, 0.24 + k * 0.11, -0.68), (0.36, 0.08, 0.16))
    # Overhead pivot arch supporting press arms
    _append_box(frame, (-0.34, 1.48, -0.34), (0.07, 0.08, 0.72))
    _append_box(frame, (0.34, 1.48, -0.34), (0.07, 0.08, 0.72))
    _append_cylinder(chrome, (0.0, 1.48, -0.08), 0.032, 0.78, axis="x", segs=10)
    # Seat post + cushioned seat
    _append_box(frame, (0.0, 0.23, 0.02), (0.09, 0.40, 0.09))
    _append_box(pad, (0.0, 0.45, 0.04), (0.34, 0.08, 0.36))
    # Backrest angled by recline_deg (upright for flat press, reclined ~24 deg for incline press)
    rad = math.radians(recline_deg)
    by = 0.48 + math.cos(rad) * 0.38
    bz = -0.15 - math.sin(rad) * 0.38
    _append_box(pad, (0.0, by, bz), (0.31, 0.76, 0.08), rot_deg=(-recline_deg, 0.0, 0.0))
    _append_box(frame, (0.0, by - 0.02, bz - 0.06), (0.14, 0.72, 0.05), rot_deg=(-recline_deg, 0.0, 0.0))
    _append_box(trim, (0.0, 0.45, 0.23), (0.34, 0.015, 0.02))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_machine_press_handle() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Single converging machine press handle grip + vertical lever arm stub centered at hand grip (0,0,0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    grip = MeshPrimitiveData(MAT_EQ_PAD.name)
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Horizontal knurled grip bar
    _append_cylinder(grip, (0.0, 0.0, 0.0), 0.018, 0.16, axis="x", segs=10)
    _append_cylinder(trim, (-0.08, 0.0, 0.0), 0.022, 0.016, axis="x", segs=10)
    _append_cylinder(trim, (0.08, 0.0, 0.0), 0.022, 0.016, axis="x", segs=10)
    # Lever tube going up toward overhead pivot
    _append_box(frame, (0.0, 0.16, -0.05), (0.042, 0.32, 0.042))
    _append_cylinder(chrome, (0.0, 0.0, -0.03), 0.014, 0.06, axis="z", segs=8)
    return [MAT_EQ_CHROME, MAT_EQ_PAD, MAT_EQ_FRAME, MAT_EQ_GOLD_RING], [chrome, grip, frame, trim]


def build_dual_cable_crossover_tower() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Twin cable crossover columns positioned left/right at x = ±0.92, z = -0.18 with overhead crossbar."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    for s in (-1.0, 1.0):
        x = s * 0.92
        _append_box(frame, (x, 0.035, -0.18), (0.34, 0.06, 0.56))
        _append_box(frame, (x, 1.05, -0.18), (0.14, 2.02, 0.18))
        _append_cylinder(chrome, (x - s * 0.06, 1.05, -0.06), 0.012, 1.92, axis="y", segs=8)
        # Mid-chest adjustable pulley carriage
        _append_box(trim, (x - s * 0.08, 1.32, -0.06), (0.09, 0.12, 0.10))
        _append_cylinder(chrome, (x - s * 0.11, 1.32, -0.02), 0.045, 0.03, axis="z", segs=10)
        # Weight stack silhouette
        for k in range(5):
            _append_box(trim if k == 2 else frame, (x, 0.25 + k * 0.11, -0.24), (0.22, 0.08, 0.14))
    # Overhead spanning pull-up crossbar
    _append_box(frame, (0.0, 2.06, -0.18), (1.96, 0.08, 0.12))
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_single_cable_tower(
    x_offset: float = 0.0,
    z_offset: float = 0.66,
    pulley_y: float = 1.88,
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Single functional cable column at (x_offset, 0, z_offset) with pulley carriage at pulley_y."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (x_offset, 0.035, z_offset), (0.44, 0.06, 0.56))
    _append_box(frame, (x_offset, 1.04, z_offset), (0.28, 2.02, 0.22))
    for k in range(6):
        _append_box(trim if k == 3 else frame, (x_offset, 0.24 + k * 0.11, z_offset), (0.22, 0.08, 0.16))
    # Chrome upright slide rail facing origin
    rail_x = x_offset + (-0.15 if x_offset > 0.2 else (0.15 if x_offset < -0.2 else 0.0))
    rail_z = z_offset + (-0.13 if z_offset > 0.2 else (0.13 if z_offset < -0.2 else 0.0))
    _append_cylinder(chrome, (rail_x, 1.04, rail_z), 0.014, 1.94, axis="y", segs=8)
    _append_box(trim, (rail_x, pulley_y, rail_z), (0.09, 0.11, 0.09))
    _append_cylinder(chrome, (rail_x, pulley_y, rail_z), 0.045, 0.032, axis="x", segs=10)
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_cable_d_handle() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Compact chrome & rubber D-handle centered at palm grip (0,0,0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    grip = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_cylinder(grip, (0.0, 0.0, 0.0), 0.016, 0.12, axis="x", segs=8)
    _append_box(chrome, (-0.06, 0.045, 0.0), (0.012, 0.09, 0.012))
    _append_box(chrome, (0.06, 0.045, 0.0), (0.012, 0.09, 0.012))
    _append_cylinder(trim, (0.0, 0.09, 0.0), 0.018, 0.035, axis="y", segs=8)
    return [MAT_EQ_CHROME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [chrome, grip, trim]


def build_triceps_rope_handle() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Single side of braided nylon triceps rope with flared rubber stopper centered at hand (0,0,0)."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_cylinder(pad, (0.0, 0.06, 0.0), 0.018, 0.22, axis="y", segs=8)
    _append_cylinder(pad, (0.0, -0.055, 0.0), 0.030, 0.038, axis="y", segs=10)
    _append_cylinder(trim, (0.0, 0.16, 0.0), 0.020, 0.025, axis="y", segs=8)
    return [MAT_EQ_PAD, MAT_EQ_GOLD_RING], [pad, trim]


def build_pec_deck_machine(reverse_facing: bool = False) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Pec Deck / Rear Delt Fly station with central upright column, seat, pad, and overhead pivot turret."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Reverse pec deck puts column & chest pad in front (+Z); standard pec deck puts backrest behind (-Z)
    post_z = 0.20 if reverse_facing else -0.22
    stack_z = 0.62 if reverse_facing else -0.62
    _append_box(frame, (0.0, 0.035, stack_z * 0.45), (0.64, 0.06, 1.10))
    _append_box(frame, (0.0, 0.94, stack_z), (0.44, 1.78, 0.24))
    for k in range(5):
        _append_box(trim if k == 2 else frame, (0.0, 0.24 + k * 0.11, stack_z), (0.34, 0.08, 0.16))
    # Overhead cam boom reaching over seat
    _append_box(frame, (0.0, 1.76, (stack_z + post_z) * 0.5), (0.12, 0.09, abs(stack_z - post_z) + 0.24))
    _append_cylinder(chrome, (-0.18, 1.72, post_z), 0.075, 0.04, axis="y", segs=12)
    _append_cylinder(chrome, (0.18, 1.72, post_z), 0.075, 0.04, axis="y", segs=12)
    # Seat & torso pad
    _append_box(frame, (0.0, 0.23, 0.0), (0.08, 0.40, 0.08))
    _append_box(pad, (0.0, 0.45, 0.0), (0.32, 0.08, 0.36))
    _append_box(pad, (0.0, 0.92, post_z), (0.28, 0.68, 0.08))
    _append_box(frame, (0.0, 0.66, post_z + (0.06 if reverse_facing else -0.06)), (0.08, 1.18, 0.08))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_pec_deck_handle_bar() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Vertical cylindrical pec-deck / rear-delt fly handle bar centered at hand grip (0,0,0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    grip = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_cylinder(grip, (0.0, 0.0, 0.0), 0.018, 0.20, axis="y", segs=10)
    _append_cylinder(chrome, (0.0, 0.24, 0.0), 0.016, 0.34, axis="y", segs=10)
    _append_cylinder(trim, (0.0, 0.11, 0.0), 0.024, 0.018, axis="y", segs=10)
    return [MAT_EQ_CHROME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [chrome, grip, trim]


def build_chest_supported_row_machine() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """45-degree incline Chest-Supported Row machine with footplates, angled chest pad, and front weight horn."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    iron = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.035, 0.10), (0.72, 0.06, 1.45))
    # Angled diamond footplates at z = -0.34
    _append_box(frame, (-0.18, 0.16, -0.34), (0.18, 0.04, 0.34), rot_deg=(28.0, 0.0, 0.0))
    _append_box(frame, (0.18, 0.16, -0.34), (0.18, 0.04, 0.34), rot_deg=(28.0, 0.0, 0.0))
    # Diagonal torso support beam & cushioned chest pad (45 deg)
    _append_box(frame, (0.0, 0.56, 0.06), (0.10, 0.96, 0.09), rot_deg=(-42.0, 0.0, 0.0))
    _append_box(pad, (0.0, 0.84, 0.18), (0.30, 0.56, 0.09), rot_deg=(-42.0, 0.0, 0.0))
    # Front lever pivot tower + weight plate
    _append_box(frame, (0.0, 0.42, 0.68), (0.48, 0.78, 0.14))
    _append_cylinder(iron, (-0.28, 0.44, 0.68), 0.18, 0.045, axis="x", segs=16)
    _append_cylinder(iron, (0.28, 0.44, 0.68), 0.18, 0.045, axis="x", segs=16)
    _append_cylinder(trim, (0.0, 0.44, 0.68), 0.036, 0.66, axis="x", segs=10)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [frame, pad, iron, trim]


def build_row_lever_handle() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Neutral-grip row handle + lever arm stub centered at hand (0,0,0)."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    grip = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_cylinder(grip, (0.0, 0.0, 0.0), 0.017, 0.15, axis="y", segs=8)
    _append_box(frame, (0.0, -0.04, 0.16), (0.038, 0.038, 0.32))
    _append_cylinder(trim, (0.0, 0.08, 0.0), 0.022, 0.016, axis="y", segs=8)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, grip, trim]


def build_seated_cable_row_station() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Low seated cable row bench + twin angled footplates + front cable pulley tower."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Long low base rail
    _append_box(frame, (0.0, 0.035, 0.36), (0.56, 0.06, 1.85))
    # Bench pad
    _append_box(frame, (0.0, 0.22, -0.18), (0.12, 0.34, 0.62))
    _append_box(pad, (0.0, 0.42, -0.18), (0.32, 0.08, 0.72))
    # Angled steel footplates at z = +0.62
    _append_box(frame, (-0.17, 0.38, 0.64), (0.18, 0.32, 0.05), rot_deg=(18.0, 0.0, 0.0))
    _append_box(frame, (0.17, 0.38, 0.64), (0.18, 0.32, 0.05), rot_deg=(18.0, 0.0, 0.0))
    # Front pulley housing & weight stack at z = +1.08
    _append_box(frame, (0.0, 0.86, 1.08), (0.44, 1.66, 0.24))
    for k in range(5):
        _append_box(trim if k == 2 else frame, (0.0, 0.24 + k * 0.11, 1.08), (0.34, 0.08, 0.16))
    _append_cylinder(chrome, (0.0, 0.68, 0.92), 0.05, 0.035, axis="x", segs=10)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_v_bar_handle() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Close-grip seated row V-bar attachment centered between left/right palms at (0,0,0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    grip = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_cylinder(grip, (-0.075, 0.0, 0.0), 0.017, 0.14, axis="y", segs=8)
    _append_cylinder(grip, (0.075, 0.0, 0.0), 0.017, 0.14, axis="y", segs=8)
    _append_box(chrome, (-0.038, 0.0, 0.06), (0.016, 0.024, 0.13), rot_deg=(0.0, 26.0, 0.0))
    _append_box(chrome, (0.038, 0.0, 0.06), (0.016, 0.024, 0.13), rot_deg=(0.0, -26.0, 0.0))
    _append_cylinder(trim, (0.0, 0.0, 0.12), 0.020, 0.03, axis="z", segs=8)
    # Cable stub extending forward toward stack
    _append_cylinder(chrome, (0.0, 0.0, 0.42), 0.005, 0.56, axis="z", segs=6)
    return [MAT_EQ_CHROME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [chrome, grip, trim]


def build_preacher_curl_bench() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Preacher Curl bench with padded seat, 45-deg angled arm pad, and front bar rest cradle."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.035, 0.12), (0.64, 0.06, 1.12))
    # Seat post + pad
    _append_box(frame, (0.0, 0.24, -0.22), (0.08, 0.42, 0.08))
    _append_box(pad, (0.0, 0.46, -0.22), (0.32, 0.08, 0.34))
    # Front upright column & 45-degree preacher arm pad
    _append_box(frame, (0.0, 0.50, 0.30), (0.09, 0.92, 0.09))
    _append_box(pad, (0.0, 0.90, 0.26), (0.58, 0.38, 0.08), rot_deg=(45.0, 0.0, 0.0))
    _append_box(trim, (0.0, 1.03, 0.13), (0.58, 0.018, 0.02))
    # Bar cradle hooks below pad
    _append_box(chrome, (-0.22, 0.64, 0.44), (0.03, 0.10, 0.14))
    _append_box(chrome, (0.22, 0.64, 0.44), (0.03, 0.10, 0.14))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_ez_curl_bar() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Compact cambered EZ-curl bar with 5kg plates & gold collars centered at (0,0,0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    iron = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(chrome, (0.0, 0.0, 0.0), 0.015, 0.16, axis="x", segs=10)
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.18, 0.016, 0.0), 0.015, 0.22, axis="x", segs=10, rot_deg=(0.0, 0.0, s * 14.0))
        _append_cylinder(chrome, (s * 0.40, 0.0, 0.0), 0.022, 0.24, axis="x", segs=10)
        _append_cylinder(iron, (s * 0.38, 0.0, 0.0), 0.125, 0.034, axis="x", segs=16)
        _append_cylinder(trim, (s * 0.38, 0.0, 0.0), 0.095, 0.038, axis="x", segs=14)
        _append_cylinder(chrome, (s * 0.43, 0.0, 0.0), 0.030, 0.026, axis="x", segs=10)
    return [MAT_EQ_CHROME, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [chrome, iron, trim]


def build_leg_press_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """45-degree Leg Press machine static frame, reclined backrest, side grip handles, and twin guide rails."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Heavy ground rails
    _append_box(frame, (0.0, 0.035, 0.28), (0.88, 0.06, 2.05))
    # Reclined seat + 42-deg angled backrest behind athlete
    _append_box(pad, (0.0, 0.42, -0.14), (0.38, 0.08, 0.34), rot_deg=(-12.0, 0.0, 0.0))
    _append_box(pad, (0.0, 0.72, -0.52), (0.36, 0.09, 0.74), rot_deg=(42.0, 0.0, 0.0))
    _append_box(frame, (0.0, 0.56, -0.52), (0.14, 0.52, 0.14))
    # Side stability handles beside hips
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.30, 0.46, -0.16), 0.016, 0.28, axis="z", segs=8)
        # 45-degree chrome guide rails rising upward/forward
        _append_cylinder(chrome, (s * 0.36, 0.88, 0.48), 0.022, 1.56, axis="z", segs=10, rot_deg=(-45.0, 0.0, 0.0))
    # Front upright support columns for guide rails
    _append_box(frame, (-0.36, 0.74, 1.04), (0.08, 1.44, 0.09))
    _append_box(frame, (0.36, 0.74, 1.04), (0.08, 1.44, 0.09))
    _append_box(trim, (0.0, 1.42, 1.04), (0.80, 0.06, 0.08))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_leg_press_sled() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Animated 45-degree Leg Press footplate sled + loaded iron weight plates centered at foot contact (0,0,0)."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    iron = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Angled footplate tilted 45 deg facing athlete (-Z / -Y)
    _append_box(frame, (0.0, 0.0, 0.0), (0.64, 0.52, 0.06), rot_deg=(-45.0, 0.0, 0.0))
    _append_box(trim, (0.0, 0.16, 0.16), (0.64, 0.03, 0.03), rot_deg=(-45.0, 0.0, 0.0))
    # Side weight horns + plates
    for s in (-1.0, 1.0):
        _append_cylinder(iron, (s * 0.42, 0.12, 0.12), 0.20, 0.048, axis="x", segs=16)
        _append_cylinder(trim, (s * 0.42, 0.12, 0.12), 0.15, 0.052, axis="x", segs=14)
    return [MAT_EQ_FRAME, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [frame, iron, trim]


def build_leg_extension_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Leg Extension machine frame: seat, upright backrest, side handles, pivot hub at knee height, rear stack."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.035, -0.05), (0.68, 0.06, 1.18))
    _append_box(frame, (0.0, 0.28, -0.04), (0.12, 0.48, 0.44))
    _append_box(pad, (0.0, 0.54, 0.04), (0.38, 0.08, 0.46))
    _append_box(pad, (0.0, 0.92, -0.24), (0.34, 0.68, 0.08), rot_deg=(-10.0, 0.0, 0.0))
    # Side grip handles
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.24, 0.56, 0.02), 0.015, 0.28, axis="z", segs=8)
    # Knee pivot hub at (0, 0.52, 0.30)
    _append_cylinder(trim, (0.0, 0.52, 0.30), 0.055, 0.44, axis="x", segs=12)
    # Rear weight stack
    _append_box(frame, (0.0, 0.72, -0.56), (0.42, 1.38, 0.22))
    for k in range(5):
        _append_box(trim if k == 2 else frame, (0.0, 0.22 + k * 0.11, -0.56), (0.32, 0.08, 0.15))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_seated_leg_curl_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Seated Leg Curl machine frame: seat, backrest, cushioned lap restraint roller over thighs, knee pivot."""
    mats, prims = build_leg_extension_frame()
    frame, pad, chrome, trim = prims
    # Thigh hold-down lap roller pad above mid-thighs
    _append_box(frame, (-0.24, 0.68, 0.14), (0.045, 0.24, 0.045))
    _append_cylinder(pad, (0.0, 0.76, 0.14), 0.068, 0.42, axis="x", segs=12)
    _append_cylinder(trim, (0.0, 0.76, 0.14), 0.032, 0.46, axis="x", segs=8)
    return mats, [frame, pad, chrome, trim]


def build_leg_roller_arm(arm_length: float = 0.42, pad_z_offset: float = 0.055) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Pivoting shin/ankle roller pad centered at knee pivot (0,0,0), extending down -Y by arm_length."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (-0.22, -arm_length * 0.5, 0.0), (0.042, arm_length, 0.042))
    _append_cylinder(pad, (0.0, -arm_length, pad_z_offset), 0.058, 0.42, axis="x", segs=12)
    _append_cylinder(trim, (0.0, -arm_length, pad_z_offset), 0.024, 0.46, axis="x", segs=8)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_standing_calf_machine_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Standing Calf Raise machine: vertical guide tower, elevated calf block at y=0.14, weight stack."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.035, 0.18), (0.68, 0.06, 0.96))
    # Elevated diamond-plate calf block under balls of feet (top surface y = 0.14)
    _append_box(frame, (0.0, 0.07, 0.08), (0.52, 0.14, 0.22))
    _append_box(trim, (0.0, 0.14, 0.00), (0.52, 0.015, 0.03))
    # Front upright guide frame & weight stack at z = +0.52
    _append_box(frame, (0.0, 1.02, 0.52), (0.48, 1.98, 0.22))
    for k in range(6):
        _append_box(trim if k == 2 else frame, (0.0, 0.26 + k * 0.11, 0.52), (0.36, 0.08, 0.16))
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.26, 1.02, 0.34), 0.016, 1.90, axis="y", segs=8)
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_standing_calf_yoke() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Animated twin padded shoulder yokes + front handles centered between shoulders at (0,0,0)."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)

    _append_box(frame, (0.0, 0.07, 0.22), (0.48, 0.06, 0.12))
    for s in (-1.0, 1.0):
        _append_box(pad, (s * 0.165, 0.04, 0.0), (0.11, 0.08, 0.28))
        _append_box(frame, (s * 0.165, 0.07, 0.11), (0.06, 0.05, 0.28))
        _append_cylinder(chrome, (s * 0.24, -0.02, 0.22), 0.015, 0.18, axis="y", segs=8)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME], [frame, pad, chrome]


def build_seated_calf_machine_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Seated Calf Raise station: compact base, low seat, elevated steel foot bar at z=+0.36."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.035, 0.18), (0.58, 0.06, 1.18))
    # Seat post + pad
    _append_box(frame, (0.0, 0.24, -0.14), (0.08, 0.42, 0.08))
    _append_box(pad, (0.0, 0.46, -0.14), (0.30, 0.08, 0.34))
    # Elevated foot bar under balls of feet (y = 0.14, z = +0.36)
    _append_box(frame, (0.0, 0.07, 0.38), (0.48, 0.14, 0.14))
    _append_box(trim, (0.0, 0.14, 0.32), (0.48, 0.016, 0.025))
    # Front lever pivot stanchion
    _append_box(frame, (0.0, 0.30, 0.64), (0.10, 0.56, 0.10))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_seated_calf_yoke() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Animated Seated Calf Raise knee yoke + weight horn centered between knees at (0,0,0)."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    iron = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.06, 0.16), (0.44, 0.05, 0.06))
    for s in (-1.0, 1.0):
        _append_cylinder(pad, (s * 0.13, 0.0, 0.0), 0.055, 0.16, axis="x", segs=10)
        _append_box(frame, (s * 0.18, 0.06, 0.16), (0.04, 0.05, 0.34))
    # Weight plate stacked at front horn
    _append_cylinder(iron, (0.0, 0.08, 0.30), 0.16, 0.045, axis="y", segs=16)
    _append_cylinder(trim, (0.0, 0.11, 0.30), 0.04, 0.05, axis="y", segs=8)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [frame, pad, iron, trim]


def build_hip_thrust_bench() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Low heavy Hip Thrust bench (height 0.42m) positioned transversely behind athlete's upper back at z=-0.42."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.03, -0.44), (0.86, 0.05, 0.48))
    _append_box(frame, (-0.34, 0.21, -0.44), (0.08, 0.34, 0.08))
    _append_box(frame, (0.34, 0.21, -0.44), (0.08, 0.34, 0.08))
    _append_box(pad, (0.0, 0.40, -0.44), (0.82, 0.10, 0.34))
    _append_box(trim, (0.0, 0.40, -0.26), (0.82, 0.02, 0.02))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_padded_hip_thrust_barbell() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Olympic barbell with thick black foam hip pad centered at (0,0,0)."""
    mats, prims = build_olympic_barbell()
    chrome, iron, trim = prims
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    _append_cylinder(pad, (0.0, 0.0, 0.0), 0.046, 0.42, axis="x", segs=12)
    return [MAT_EQ_CHROME, MAT_EQ_IRON, MAT_EQ_GOLD_RING, MAT_EQ_PAD], [chrome, iron, trim, pad]


# ---------------------------------------------------------------------------
# Phase 5.8 Stage C — Modular Equipment Builders (23 Priority Exercises)
# ---------------------------------------------------------------------------

MAT_EQ_BAND = MaterialSpec(
    "mat_eq_resistance_band",
    (0.88, 0.62, 0.16, 1.0),
    metallic=0.04,
    roughness=0.58,
    emissive=(0.06, 0.035, 0.005),
)
MAT_EQ_CABLE = MaterialSpec(
    "mat_eq_steel_cable",
    (0.42, 0.46, 0.52, 1.0),
    metallic=0.78,
    roughness=0.30,
)


def align_segment_transform(
    p_start: Vec3,
    p_end: Vec3,
    cross_scale: float = 1.0,
) -> Tuple[Vec3, Quat, Vec3]:
    """
    Computes (translation, rotation, scale) to place a unit-length +Z segment
    (extending from z=0 to z=1) exactly between world points `p_start` and `p_end`.
    """
    delta = vec3_sub(p_end, p_start)
    length = max(0.04, vec3_len(delta))
    q = quat_from_to((0.0, 0.0, 1.0), delta)
    return p_start, q, (cross_scale, cross_scale, length)


def build_flat_bench(
    z_offset: float = 0.0,
    length: float = 1.18,
    top_y: float = 0.45,
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Horizontal flat training bench (pad top at `top_y`, centered around `z_offset`)."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    pad_h = 0.075
    pad_cy = top_y - pad_h * 0.5
    spine_y = top_y - pad_h - 0.035
    leg_h = spine_y - 0.03

    # Main floor base + cross feet
    _append_box(frame, (0.0, 0.025, z_offset - length * 0.42), (0.50, 0.05, 0.07))
    _append_box(frame, (0.0, 0.025, z_offset + length * 0.42), (0.50, 0.05, 0.07))
    # Vertical support posts
    _append_box(frame, (0.0, 0.05 + leg_h * 0.5, z_offset - length * 0.36), (0.07, leg_h, 0.07))
    _append_box(frame, (0.0, 0.05 + leg_h * 0.5, z_offset + length * 0.36), (0.07, leg_h, 0.07))
    # Longitudinal spine beam
    _append_box(frame, (0.0, spine_y, z_offset), (0.07, 0.06, length * 0.86))
    # Flat leather pad
    _append_box(pad, (0.0, pad_cy, z_offset), (0.31, pad_h, length))
    # Side gold trim stripe
    for s in (-1.0, 1.0):
        _append_box(trim, (s * 0.158, pad_cy, z_offset), (0.008, 0.016, length * 0.92))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_bench_press_rack_with_bench() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Flat bench integrated with twin upright J-hook barbell rack posts behind head."""
    mats, prims = build_flat_bench(z_offset=-0.04, length=1.22, top_y=0.45)
    frame, pad, trim = prims
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)

    # Rear twin rack uprights at x=±0.58, z=-0.56 (clear of shoulders and elbows)
    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.58, 0.03, -0.52), (0.10, 0.06, 0.62))
        _append_box(frame, (s * 0.58, 0.64, -0.58), (0.07, 1.20, 0.07))
        # J-hook catch brackets at y=0.96
        _append_box(chrome, (s * 0.58, 0.95, -0.50), (0.05, 0.04, 0.14))
        _append_box(chrome, (s * 0.58, 0.98, -0.44), (0.05, 0.06, 0.025))
    # Lower rear cross-brace connecting uprights
    _append_box(frame, (0.0, 0.12, -0.58), (1.16, 0.06, 0.06))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING, MAT_EQ_CHROME], [frame, pad, trim, chrome]


def build_parallel_dip_station() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Heavy studio parallel dip bar station: grip rails at x=±0.29, y=1.20."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Ground H-base
    _append_box(frame, (0.0, 0.03, -0.34), (0.86, 0.06, 0.08))
    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.39, 0.03, 0.04), (0.08, 0.06, 0.96))
        # Rear angled vertical uprights rising to rail height
        _append_box(frame, (s * 0.34, 0.62, -0.34), (0.075, 1.18, 0.075))
        # Subtle cross-gusset
        _append_box(frame, (s * 0.34, 0.32, -0.18), (0.05, 0.05, 0.36), rot_deg=(-40.0, 0.0, 0.0))
        # Parallel cylindrical dip rails extending forward at x=±0.29, y=1.20
        _append_cylinder(chrome, (s * 0.29, 1.20, 0.02), 0.022, 0.72, axis="z", segs=10)
        # End caps & horizontal bracket back to upright
        _append_box(frame, (s * 0.315, 1.20, -0.34), (0.09, 0.05, 0.06))
        _append_cylinder(trim, (s * 0.29, 1.20, 0.37), 0.025, 0.025, axis="z", segs=10)
    # Rear upper stabilizer bar well behind athlete legs
    _append_box(frame, (0.0, 0.96, -0.34), (0.68, 0.055, 0.055))
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_pull_up_rig(bar_y: float = 2.18) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Freestanding twin-post studio pull-up rig with knurled overhead bar at y=bar_y."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.64, 0.03, 0.0), (0.08, 0.06, 1.08))
        _append_box(frame, (s * 0.64, bar_y * 0.52, -0.08), (0.075, bar_y + 0.06, 0.075))
        # Top forward cantilever arm holding the pull-up bar at z=0.04
        _append_box(frame, (s * 0.64, bar_y, -0.02), (0.075, 0.07, 0.22))
        _append_cylinder(trim, (s * 0.56, bar_y, 0.04), 0.026, 0.03, axis="x", segs=10)
    # Rear lower floor tie-beam
    _append_box(frame, (0.0, 0.03, -0.46), (1.30, 0.06, 0.08))
    # Overhead straight pull-up bar
    _append_cylinder(chrome, (0.0, bar_y, 0.04), 0.019, 1.26, axis="x", segs=12)
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_assisted_pull_up_frame(bar_y: float = 2.18) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Assisted Pull-Up machine: twin-post pull-up frame + rear counterweight stack & vertical guide rails."""
    mats, prims = build_pull_up_rig(bar_y=bar_y)
    frame, chrome, trim = prims
    # Rear weight stack housing at z = -0.46
    _append_box(frame, (0.0, 0.96, -0.46), (0.48, 1.88, 0.22))
    for k in range(6):
        _append_box(trim if k == 2 else frame, (0.0, 0.26 + k * 0.12, -0.46), (0.36, 0.085, 0.15))
    # Twin vertical chrome guide rods for kneeling counterweight pad
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.22, 0.88, -0.28), 0.014, 1.66, axis="y", segs=8)
    return mats, [frame, chrome, trim]


def build_assisted_knee_pad_sled() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Counterweighted kneeling platform pad centered at local origin (0,0,0) under knees."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(pad, (0.0, -0.03, 0.0), (0.46, 0.065, 0.30))
    _append_box(frame, (0.0, -0.075, -0.14), (0.48, 0.045, 0.36))
    _append_box(trim, (0.0, -0.03, 0.155), (0.46, 0.016, 0.012))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_inverted_row_rack(bar_y: float = 0.96, bar_z: float = -0.06) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Low rack / Smith bar positioned at y=bar_y for inverted bodyweight rows."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.62, 0.03, bar_z), (0.08, 0.06, 0.92))
        _append_box(frame, (s * 0.62, (bar_y + 0.14) * 0.5, bar_z), (0.075, bar_y + 0.14, 0.075))
        _append_cylinder(trim, (s * 0.54, bar_y, bar_z), 0.026, 0.03, axis="x", segs=10)
    _append_cylinder(chrome, (0.0, bar_y, bar_z), 0.019, 1.24, axis="x", segs=12)
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_band_anchor_post(
    z_pos: float = -0.82,
    ring_y: float = 1.24,
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Sleek vertical studio anchor stanchion with gold D-ring hook for resistance bands."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, 0.03, z_pos), (0.44, 0.06, 0.44))
    _append_box(frame, (0.0, 0.96, z_pos), (0.09, 1.88, 0.09))
    _append_box(trim, (0.0, ring_y, z_pos), (0.11, 0.04, 0.11))
    ring_z = z_pos + (0.07 if z_pos < 0.0 else -0.07)
    _append_cylinder(chrome, (0.0, ring_y, ring_z), 0.022, 0.045, axis="x", segs=10)
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_elastic_band_segment(
    radius: float = 0.011,
    material: MaterialSpec = MAT_EQ_BAND,
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """
    Unit-length (1.0 m) elastic band or cable segment extending from z=0.0 to z=1.0 along +Z.
    Pair with `align_segment_transform(p_start, p_end)` to connect any two dynamic points cleanly.
    """
    seg = MeshPrimitiveData(material.name)
    _append_cylinder(seg, (0.0, 0.0, 0.5), radius, 1.0, axis="z", segs=8)
    return [material], [seg]


def build_straight_cable_bar(width: float = 0.50) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Straight knurled chrome cable bar attachment centered at (0,0,0) along X."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(chrome, (0.0, 0.0, 0.0), 0.016, width, axis="x", segs=10)
    for s in (-1.0, 1.0):
        _append_cylinder(trim, (s * width * 0.5, 0.0, 0.0), 0.024, 0.022, axis="x", segs=10)
    # Center carabiner eye
    _append_cylinder(trim, (0.0, 0.026, 0.0), 0.012, 0.036, axis="z", segs=8)
    return [MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [chrome, trim]


# ---------------------------------------------------------------------------
# Stage D Modular PBR Equipment Builders (25 Strength Exercises)
# ---------------------------------------------------------------------------

def build_squat_power_rack(z_post: float = -0.32) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Open-front studio squat half-rack with twin uprights, J-hooks, and spotter arms."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    for s in (-1.0, 1.0):
        # Floor runner feet
        _append_box(frame, (s * 0.62, 0.03, z_post + 0.14), (0.08, 0.06, 1.18))
        # Vertical rack posts at x=±0.62, z=z_post
        _append_box(frame, (s * 0.62, 1.08, z_post), (0.075, 2.10, 0.075))
        # Safety spotter arms extending forward at y=0.66
        _append_box(frame, (s * 0.62, 0.66, z_post + 0.30), (0.065, 0.055, 0.56))
        _append_box(trim, (s * 0.62, 0.692, z_post + 0.30), (0.068, 0.012, 0.54))
        # J-hooks at y=1.40
        _append_box(chrome, (s * 0.62, 1.38, z_post + 0.09), (0.05, 0.04, 0.14))
        _append_box(chrome, (s * 0.62, 1.41, z_post + 0.15), (0.05, 0.06, 0.024))
    # Rear lower & top cross-beams
    _append_box(frame, (0.0, 0.08, z_post - 0.38), (1.26, 0.06, 0.06))
    _append_box(frame, (0.0, 2.08, z_post), (1.30, 0.07, 0.07))
    _append_box(trim, (0.0, 2.08, z_post + 0.038), (0.90, 0.016, 0.008))
    return [MAT_EQ_FRAME, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, chrome, trim]


def build_step_up_box(
    z_center: float = 0.24,
    top_y: float = 0.40,
    width: float = 0.56,
    depth: float = 0.46,
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Heavy plyometric / glute step-up box with matte textured top and gold rim accent."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    body_h = top_y - 0.03
    _append_box(frame, (0.0, body_h * 0.5, z_center), (width, body_h, depth))
    _append_box(pad, (0.0, top_y - 0.015, z_center), (width + 0.01, 0.03, depth + 0.01))
    _append_box(trim, (0.0, top_y - 0.035, z_center), (width + 0.014, 0.014, depth + 0.014))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_hip_abduction_machine_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Seated Hip Abduction Machine: contoured seat, angled backrest, rear weight stack, side handles."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Heavy H-base floor frame
    _append_box(frame, (0.0, 0.03, 0.06), (0.86, 0.06, 0.98))
    # Rear weight stack tower (z = -0.44)
    _append_box(frame, (0.0, 0.72, -0.44), (0.50, 1.38, 0.24))
    for k in range(6):
        _append_box(trim if k == 2 else frame, (0.0, 0.22 + k * 0.10, -0.44), (0.38, 0.072, 0.16))
    # Seat pedestal + horizontal seat pad (top at y=0.48)
    _append_box(frame, (0.0, 0.24, -0.02), (0.20, 0.40, 0.34))
    _append_box(pad, (0.0, 0.45, 0.02), (0.44, 0.065, 0.42))
    # Slightly reclined backrest pad behind pelvis/thoracic spine
    _append_box(frame, (0.0, 0.76, -0.22), (0.14, 0.56, 0.06), rot_deg=(-12.0, 0.0, 0.0))
    _append_box(pad, (0.0, 0.78, -0.17), (0.38, 0.50, 0.07), rot_deg=(-12.0, 0.0, 0.0))
    # Twin side grab handles next to seat
    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.29, 0.44, 0.02), (0.04, 0.04, 0.30))
        _append_cylinder(chrome, (s * 0.31, 0.47, 0.10), 0.015, 0.24, axis="z", segs=8)
        # Foot pegs forward-downward
        _append_box(frame, (s * 0.24, 0.14, 0.46), (0.14, 0.04, 0.14))
        _append_cylinder(trim, (s * 0.24, 0.17, 0.46), 0.018, 0.12, axis="x", segs=8)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_abduction_thigh_pad(side: float = 1.0) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """
    Pivoting outer-thigh lever arm + contoured knee pad for Seated Hip Abduction.
    Local origin sits at the hip pivot (`x=side*0.18, y=0.48, z=0.06`); arm extends along +Z.
    """
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (side * 0.07, -0.02, 0.20), (0.045, 0.045, 0.40))
    _append_box(pad, (side * 0.055, 0.04, 0.34), (0.065, 0.14, 0.20))
    _append_box(trim, (side * 0.09, 0.04, 0.34), (0.012, 0.12, 0.18))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_lying_leg_curl_machine_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Prone Lying Leg Curl Machine: contoured torso/thigh bench pads, front handles, side cam hub."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Floor rails
    _append_box(frame, (0.0, 0.03, 0.0), (0.64, 0.06, 1.56))
    # Support legs
    _append_box(frame, (0.0, 0.27, -0.52), (0.12, 0.48, 0.10))
    _append_box(frame, (0.0, 0.27, 0.46), (0.12, 0.48, 0.10))
    # Horizontal frame spine
    _append_box(frame, (0.0, 0.49, -0.04), (0.14, 0.07, 1.12))
    # Chest/torso pad (z = +0.16..+0.68, top y ≈ 0.58)
    _append_box(pad, (0.0, 0.55, 0.38), (0.38, 0.07, 0.58), rot_deg=(-4.0, 0.0, 0.0))
    # Hip/thigh pad (z = -0.34..+0.08, top y ≈ 0.58)
    _append_box(pad, (0.0, 0.55, -0.14), (0.38, 0.07, 0.46), rot_deg=(6.0, 0.0, 0.0))
    # Front hand-grip bars beneath chest pad
    for s in (-1.0, 1.0):
        _append_cylinder(chrome, (s * 0.25, 0.46, 0.66), 0.016, 0.22, axis="y", segs=8)
    # Pivot cam axle housing at knee axis (z = -0.44, y = 0.52)
    _append_cylinder(trim, (0.0, 0.52, -0.44), 0.042, 0.48, axis="x", segs=12)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_leg_curl_roller_arm() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """
    Pivoting ankle roller lever arm for Lying Leg Curl.
    Local origin sits at knee pivot `(0, 0.52, -0.44)`; arm extends along `-Z` to roller pad at `z = -0.36`.
    """
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.23, 0.0, -0.18), (0.04, 0.045, 0.38))
    _append_cylinder(pad, (0.0, 0.045, -0.36), 0.055, 0.48, axis="x", segs=12)
    for s in (-1.0, 1.0):
        _append_cylinder(trim, (s * 0.245, 0.045, -0.36), 0.058, 0.016, axis="x", segs=12)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_hyperextension_bench_45() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """45-degree Glute-Ham Back Extension bench with split hip pad, ankle rollers, and angled steel footplate."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Heavy floor base
    _append_box(frame, (0.0, 0.03, 0.0), (0.64, 0.06, 1.18))
    # 45° main diagonal spine rising from rear ankle end (z=-0.48, y=0.06) to front hip support (z=+0.18, y=0.72)
    _append_box(frame, (0.0, 0.40, -0.14), (0.10, 0.08, 0.94), rot_deg=(-45.0, 0.0, 0.0))
    # Vertical front support stanchion under hip pad
    _append_box(frame, (0.0, 0.38, 0.18), (0.09, 0.72, 0.09))
    # Contoured hip/pelvis support pads at (0, 0.76, 0.14) angled 45°
    for s in (-1.0, 1.0):
        _append_box(pad, (s * 0.12, 0.77, 0.12), (0.17, 0.08, 0.26), rot_deg=(-45.0, 0.0, 0.0))
    _append_box(trim, (0.0, 0.74, 0.15), (0.40, 0.016, 0.016))
    # Rear steel footplate at z=-0.46, y=0.14 (tilted 45°)
    _append_box(chrome, (0.0, 0.16, -0.46), (0.44, 0.03, 0.24), rot_deg=(45.0, 0.0, 0.0))
    # Rear calf/ankle lock rollers above heels at z=-0.38, y=0.30
    _append_cylinder(pad, (0.0, 0.30, -0.34), 0.052, 0.44, axis="x", segs=12)
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_floor_slider_disc() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Low-profile circular floor gliding slider disc centered at local origin (0, 0, 0)."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(pad, (0.0, 0.008, 0.0), 0.095, 0.016, axis="y", segs=14)
    _append_cylinder(trim, (0.0, 0.009, 0.0), 0.100, 0.008, axis="y", segs=14)
    return [MAT_EQ_PAD, MAT_EQ_GOLD_RING], [pad, trim]


def build_ankle_cable_cuff() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Padded ankle strap cuff with chrome D-ring centered at local origin (0, 0, 0)."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(pad, (0.0, 0.0, 0.0), 0.052, 0.08, axis="y", segs=12)
    _append_cylinder(trim, (0.0, 0.0, 0.0), 0.054, 0.014, axis="y", segs=12)
    _append_cylinder(chrome, (0.0, 0.0, 0.062), 0.016, 0.024, axis="x", segs=8)
    return [MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [pad, chrome, trim]


# ---------------------------------------------------------------------------
# Stage E Modular PBR Equipment Builders (Final 21 Original Exercises)
# ---------------------------------------------------------------------------

def build_calf_raise_step(z_center: float = 0.04, top_y: float = 0.14) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Elevated steel & rubber calf-raise block allowing full heel dorsiflexion below step level."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, (top_y - 0.02) * 0.5, z_center), (0.54, top_y - 0.02, 0.28))
    _append_box(pad, (0.0, top_y - 0.01, z_center), (0.55, 0.022, 0.29))
    _append_box(trim, (0.0, top_y - 0.026, z_center - 0.145), (0.55, 0.012, 0.012))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_trap_bar() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Hexagonal Olympic Trap Bar centered around athlete stance at local origin (0, 0, 0)."""
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    plate = MeshPrimitiveData(MAT_EQ_IRON.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Hexagonal tubular frame (left/right parallel neutral handles at x=±0.31)
    for s in (-1.0, 1.0):
        # Side neutral grip handles (raised +0.06 above sleeve axis)
        _append_cylinder(chrome, (s * 0.31, 0.055, 0.0), 0.016, 0.42, axis="z", segs=8)
        # Vertical risers from side frame up to high handles
        _append_cylinder(chrome, (s * 0.31, 0.025, -0.20), 0.015, 0.07, axis="y", segs=8)
        _append_cylinder(chrome, (s * 0.31, 0.025, 0.20), 0.015, 0.07, axis="y", segs=8)
        # Side outer horizontal bars
        _append_cylinder(chrome, (s * 0.31, 0.0, 0.0), 0.017, 0.46, axis="z", segs=8)
        # Angled front/rear hex rails closing to z=±0.38
        _append_box(chrome, (s * 0.16, 0.0, 0.30), (0.34, 0.032, 0.032), rot_deg=(0.0, -s * 24.0, 0.0))
        _append_box(chrome, (s * 0.16, 0.0, -0.30), (0.34, 0.032, 0.032), rot_deg=(0.0, s * 24.0, 0.0))
        # Outer loading sleeves + bumper plates
        _append_cylinder(chrome, (s * 0.54, 0.0, 0.0), 0.024, 0.44, axis="x", segs=10)
        _append_cylinder(plate, (s * 0.56, 0.0, 0.0), 0.20, 0.055, axis="x", segs=18)
        _append_cylinder(plate, (s * 0.63, 0.0, 0.0), 0.18, 0.042, axis="x", segs=18)
        _append_cylinder(trim, (s * 0.595, 0.0, 0.0), 0.204, 0.010, axis="x", segs=18)
        _append_cylinder(trim, (s * 0.67, 0.0, 0.0), 0.032, 0.022, axis="x", segs=10)
    return [MAT_EQ_CHROME, MAT_EQ_IRON, MAT_EQ_GOLD_RING], [chrome, plate, trim]


def build_kettlebell() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Cast-iron studio kettlebell with grip handle centered at local origin (0, 0, 0) and bell hanging below."""
    plate = MeshPrimitiveData(MAT_EQ_IRON.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Top horizontal grip handle centered at (0, 0, 0)
    _append_cylinder(chrome, (0.0, 0.0, 0.0), 0.017, 0.14, axis="x", segs=10)
    # Curved side horns connecting down to bell body
    for s in (-1.0, 1.0):
        _append_cylinder(plate, (s * 0.068, -0.055, 0.0), 0.016, 0.11, axis="y", segs=8)
    # Spherical/cylindrical heavy bell body below handle (center y = -0.17)
    _append_cylinder(plate, (0.0, -0.17, 0.0), 0.095, 0.14, axis="y", segs=16)
    _append_cylinder(plate, (0.0, -0.17, 0.0), 0.105, 0.075, axis="y", segs=16)
    _append_cylinder(trim, (0.0, -0.11, 0.0), 0.088, 0.014, axis="y", segs=16)
    return [MAT_EQ_IRON, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [plate, chrome, trim]


def build_jump_rope_handle() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Compact knurled conditioning jump rope handle centered at (0, 0, 0) along X."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(frame, (0.0, 0.0, 0.0), 0.014, 0.14, axis="x", segs=10)
    _append_cylinder(trim, (0.0, 0.0, 0.0), 0.016, 0.020, axis="x", segs=10)
    return [MAT_EQ_FRAME, MAT_EQ_GOLD_RING], [frame, trim]


def build_incline_treadmill() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Athletic motorized treadmill pitched at 8° incline with side handrails and front console."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Inclined running deck (centered at z=0.0, y=0.14, pitched -8° so +Z front is higher)
    _append_box(frame, (0.0, 0.14, 0.0), (0.68, 0.10, 1.56), rot_deg=(-8.0, 0.0, 0.0))
    _append_box(pad, (0.0, 0.195, 0.0), (0.54, 0.022, 1.46), rot_deg=(-8.0, 0.0, 0.0))
    # Rear lift base & front motor hood
    _append_box(frame, (0.0, 0.04, -0.66), (0.68, 0.08, 0.22))
    _append_box(frame, (0.0, 0.15, 0.68), (0.72, 0.24, 0.34))
    # Twin front console uprights & side handrails
    for s in (-1.0, 1.0):
        _append_box(frame, (s * 0.34, 0.72, 0.64), (0.055, 1.12, 0.075), rot_deg=(-10.0, 0.0, 0.0))
        _append_cylinder(chrome, (s * 0.34, 1.06, 0.34), 0.020, 0.56, axis="z", segs=8)
    # Angled display console at front (y=1.26, z=0.58)
    _append_box(frame, (0.0, 1.24, 0.58), (0.68, 0.26, 0.08), rot_deg=(-42.0, 0.0, 0.0))
    _append_box(trim, (0.0, 1.25, 0.54), (0.52, 0.16, 0.02), rot_deg=(-42.0, 0.0, 0.0))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_treadmill_belt_marker() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Subtle gold speed-strip slat gliding along treadmill belt to convey forward belt motion."""
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    _append_box(trim, (0.0, 0.0, 0.0), (0.48, 0.012, 0.045), rot_deg=(-8.0, 0.0, 0.0))
    return [MAT_EQ_GOLD_RING], [trim]


def build_rowing_ergometer_frame() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Indoor Rowing Ergometer: flywheel turbine housing, monorail slide beam, and angled footplates."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    chrome = MeshPrimitiveData(MAT_EQ_CHROME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    # Rear & front floor stabilizer legs
    _append_box(frame, (0.0, 0.03, -0.78), (0.54, 0.06, 0.08))
    _append_box(frame, (0.0, 0.03, 0.72), (0.54, 0.06, 0.08))
    # Support stanchions
    _append_box(frame, (0.0, 0.18, -0.78), (0.08, 0.30, 0.08))
    _append_box(frame, (0.0, 0.24, 0.56), (0.10, 0.44, 0.10))
    # Main aluminum monorail slide beam (y=0.31, z=-0.78..+0.56)
    _append_box(chrome, (0.0, 0.31, -0.12), (0.08, 0.055, 1.38))
    # Angled twin foot stretchers at z=+0.48, y=0.32
    for s in (-1.0, 1.0):
        _append_box(pad, (s * 0.14, 0.31, 0.48), (0.13, 0.28, 0.04), rot_deg=(-35.0, 0.0, 0.0))
    # Front flywheel drum housing at z=+0.84, y=0.52
    _append_cylinder(frame, (0.0, 0.52, 0.84), 0.24, 0.16, axis="x", segs=18)
    _append_cylinder(trim, (0.0, 0.52, 0.84), 0.16, 0.175, axis="x", segs=16)
    # Performance monitor arm & display
    _append_box(frame, (0.0, 0.78, 0.68), (0.04, 0.32, 0.04), rot_deg=(24.0, 0.0, 0.0))
    _append_box(frame, (0.0, 0.92, 0.60), (0.18, 0.14, 0.03), rot_deg=(-20.0, 0.0, 0.0))
    _append_box(trim, (0.0, 0.92, 0.585), (0.14, 0.09, 0.01), rot_deg=(-20.0, 0.0, 0.0))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_CHROME, MAT_EQ_GOLD_RING], [frame, pad, chrome, trim]


def build_rowing_sliding_seat() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Contoured rowing ergometer sliding seat centered at local origin (0, 0, 0)."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_box(frame, (0.0, -0.025, 0.0), (0.14, 0.05, 0.22))
    _append_box(pad, (0.0, 0.02, 0.0), (0.32, 0.05, 0.25))
    _append_box(trim, (0.0, 0.02, -0.128), (0.28, 0.014, 0.010))
    return [MAT_EQ_FRAME, MAT_EQ_PAD, MAT_EQ_GOLD_RING], [frame, pad, trim]


def build_rowing_handle_bar() -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Ergonomic rowing handle bar centered at (0, 0, 0) along X."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    _append_cylinder(pad, (0.0, 0.0, 0.0), 0.017, 0.44, axis="x", segs=10)
    _append_cylinder(trim, (0.0, 0.0, 0.016), 0.014, 0.04, axis="z", segs=8)
    return [MAT_EQ_PAD, MAT_EQ_GOLD_RING], [pad, trim]


# ---------------------------------------------------------------------------
# Stage F4 Modular PBR Equipment Builders (Prep, Stretch & Recovery)
# ---------------------------------------------------------------------------

def build_foam_roller(radius: float = 0.075, length: float = 0.46) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """High-density matte charcoal EVA foam roller with gold end rings centered at local (0, 0, 0) along X."""
    pad = MeshPrimitiveData(MAT_EQ_PAD.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)

    _append_cylinder(pad, (0.0, 0.0, 0.0), radius, length, axis="x", segs=16)
    _append_cylinder(frame, (0.0, 0.0, 0.0), radius * 0.62, length + 0.008, axis="x", segs=14)
    for s in (-1.0, 1.0):
        _append_cylinder(trim, (s * (length * 0.5 - 0.018), 0.0, 0.0), radius + 0.003, 0.018, axis="x", segs=16)
    return [MAT_EQ_PAD, MAT_EQ_FRAME, MAT_EQ_GOLD_RING], [pad, frame, trim]


def build_wall_support_panel(
    x_pos: float = 0.0,
    z_pos: float = 0.56,
    width: float = 0.78,
    height: float = 2.05,
    is_side_wall: bool = False,
) -> Tuple[List[MaterialSpec], List[MeshPrimitiveData]]:
    """Open studio doorway pillar / support frame so athlete stays unobstructed across all camera angles."""
    frame = MeshPrimitiveData(MAT_EQ_FRAME.name)
    trim = MeshPrimitiveData(MAT_EQ_GOLD_RING.name)

    if is_side_wall:
        # Slim vertical doorway jamb pillar + floor base plate (never blocks side camera)
        _append_box(frame, (x_pos, height * 0.5, z_pos), (0.075, height, 0.13))
        _append_box(frame, (x_pos, 0.025, z_pos), (0.14, 0.05, 0.34))
        _append_box(trim, (x_pos, 1.26, z_pos), (0.085, 0.025, 0.145))
    else:
        # Open studio support frame (two slim upright rails + horizontal support bar at chest/hand height)
        half_w = max(0.24, width * 0.44)
        for sx in (-1.0, 1.0):
            _append_box(frame, (x_pos + sx * half_w, height * 0.5, z_pos), (0.06, height, 0.065))
        _append_box(frame, (x_pos, height - 0.03, z_pos), (half_w * 2.0 + 0.06, 0.06, 0.065))
        _append_box(frame, (x_pos, 0.025, z_pos), (half_w * 2.0 + 0.12, 0.05, 0.12))
        _append_box(trim, (x_pos, 1.28, z_pos), (half_w * 2.0 + 0.02, 0.032, 0.075))
    return [MAT_EQ_FRAME, MAT_EQ_GOLD_RING], [frame, trim]





