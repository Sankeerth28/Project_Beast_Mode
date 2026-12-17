#!/usr/bin/env python3
"""
Stage C3.1B — Analytic Corinthian Helmet Surface & Contour Parameterization.

Canonical local coordinate space (matches WarriorRig 'head' bone pivot (0, -0.0498, 1.7121)):
  - Origin (0, 0, 0): Eye-center height Z, head-bone Y.
  - -Y: Forward (face / nose direction)
  - +Y: Rear (occiput / nape)
  - +X: Helmet Right (character's left); symmetric across X = 0
  - +Z: Up (crown / crest)
"""

import math
from mathutils import Vector

# Dimensions carefully engineered around measured MakeHuman Warrior head anthropometry:
#   Eyes: x=[-0.047, +0.047], y=[-0.100, -0.076], z=[-0.015, +0.015]
#   Hair: x=[-0.068, +0.068], y=[-0.077, +0.102], z=[+0.044, +0.110]
#   Nose tip: y=-0.1287 at z=-0.036 | Ears: |x|=0.0927 | Jaw: |x|=0.0647, y_front=-0.118
# Outer shell thickness = 4.8mm inward, guaranteeing >= 10mm physical clearance everywhere!

Z_CROWN = 0.150
Z_DOME_BASE = 0.016
RX_BASE = 0.111
RY_FRONT = 0.143
RY_BACK = 0.146


def _smoothstep(edge0: float, edge1: float, x: float) -> float:
    if edge1 == edge0:
        return 0.0 if x < edge0 else 1.0
    t = max(0.0, min(1.0, (x - edge0) / (edge1 - edge0)))
    return t * t * (3.0 - 2.0 * t)


def eval_shell_point(az: float, z: float, offset: float = 0.0) -> Vector:
    p0 = _eval_raw(az, z)
    if abs(offset) < 1e-7:
        return p0
    return p0 + eval_shell_normal(az, z) * offset


def _eval_raw(az: float, z: float) -> Vector:
    abs_az = abs(az)
    sa = math.sin(az)
    ca = math.cos(az)

    if z >= Z_DOME_BASE:
        u = max(0.0, min(1.0, (z - Z_DOME_BASE) / (Z_CROWN - Z_DOME_BASE)))
        r_dome = math.pow(max(0.0, 1.0 - math.pow(u, 2.30)), 0.44)
        rx = RX_BASE * r_dome
        ry_f = RY_FRONT * r_dome
        ry_b = RY_BACK * r_dome
        temple_flat = 1.0 - 0.032 * (math.sin(az) ** 2) * _smoothstep(0.05, 0.55, u) * (1.0 - _smoothstep(0.65, 0.98, u))
        rx *= temple_flat
    else:
        d_below = Z_DOME_BASE - z
        rear_mask = _smoothstep(math.radians(98.0), math.radians(136.0), abs_az)
        cheek_mask = 1.0 - _smoothstep(math.radians(78.0), math.radians(104.0), abs_az)

        taper_x = 1.0 - cheek_mask * (0.095 * _smoothstep(0.0, 0.155, d_below))
        taper_yf = 1.0 - cheek_mask * (0.045 * _smoothstep(0.02, 0.155, d_below))

        flare_t = _smoothstep(0.022, 0.105, d_below) ** 1.45
        flare_back = rear_mask * 0.038 * flare_t
        flare_side = rear_mask * 0.020 * flare_t

        rx = RX_BASE * taper_x + flare_side
        ry_f = RY_FRONT * taper_yf
        ry_b = RY_BACK + flare_back

    ry = ry_f if ca >= 0.0 else ry_b
    x = rx * sa
    y = -ry * ca

    if ca > 0.0 and z < Z_CROWN - 0.008:
        front_ang = abs_az / math.radians(26.0)
        if front_ang < 1.0:
            keel_profile = math.pow(1.0 - front_ang, 2.2)
            z_env = _smoothstep(-0.075, -0.035, z) * (1.0 - _smoothstep(0.088, 0.125, z))
            nasal_boost = 0.0065 * (1.0 - _smoothstep(-0.008, 0.030, z)) * _smoothstep(-0.070, -0.045, z)
            y -= (0.0075 * z_env + nasal_boost) * keel_profile

    if ca > 0.2:
        brow_band = math.exp(-((z - 0.022) / 0.024) ** 2)
        brow_az = _smoothstep(math.radians(68.0), math.radians(15.0), abs_az)
        y -= 0.0045 * brow_band * brow_az

    return Vector((x, y, z))


def eval_shell_normal(az: float, z: float) -> Vector:
    if z >= Z_CROWN - 0.0015:
        return Vector((0.0, 0.0, 1.0))
    d_az = 0.0025
    d_z = 0.0015
    z_lo = max(-0.165, z - d_z)
    z_hi = min(Z_CROWN - 0.0005, z + d_z)

    p_az_p = _eval_raw(az + d_az, z)
    p_az_m = _eval_raw(az - d_az, z)
    p_z_p = _eval_raw(az, z_hi)
    p_z_m = _eval_raw(az, z_lo)

    t_az = p_az_p - p_az_m
    t_z = p_z_p - p_z_m
    # At az=0 (front, -Y): t_az = (+X), t_z = (+Z) => (+X) x (+Z) = (-Y) = strictly OUTWARD!
    n = t_az.cross(t_z)
    if n.length < 1e-9:
        return Vector((math.sin(az), -math.cos(az), 0.0)).normalized()
    return n.normalized()


def eval_shell_frame(az: float, z: float):
    p = _eval_raw(az, z)
    n = eval_shell_normal(az, z)
    d_az = 0.0025
    t_az = (_eval_raw(az + d_az, z) - _eval_raw(az - d_az, z)).normalized()
    t_z = n.cross(t_az).normalized()
    t_az = t_z.cross(n).normalized()
    return p, n, t_az, t_z


def lower_rim_z(abs_az: float) -> float:
    deg = math.degrees(abs_az)
    if deg <= 8.5:
        t = deg / 8.5
        return -0.056 + 0.012 * (t ** 1.6)
    elif deg < 23.0:
        return -0.044
    elif deg <= 32.0:
        t = (deg - 23.0) / 9.0
        return -0.142 + 0.004 * (t ** 1.5)
    elif deg <= 76.0:
        t = (deg - 32.0) / 44.0
        return -0.138 + 0.066 * (t ** 1.35)
    elif deg <= 112.0:
        t = (deg - 76.0) / 36.0
        arch = math.sin(t * math.pi)
        base = -0.072 * (1.0 - t) + (-0.074) * t
        return base + 0.082 * (arch ** 0.78)
    else:
        t = (deg - 112.0) / 68.0
        s = t * t * (3.0 - 2.0 * t)
        return -0.074 - 0.014 * s


def eye_contour_points(side: int = 1, n_upper: int = 18, n_lower: int = 18):
    u0 = (math.radians(7.8), 0.016)
    u1 = (math.radians(17.5), 0.033)
    u2 = (math.radians(34.5), 0.030)
    u3 = (math.radians(48.0), 0.004)

    l0 = (math.radians(48.0), 0.004)
    l1 = (math.radians(38.0), -0.015)
    l2 = (math.radians(28.0), -0.024)
    l3 = (math.radians(21.5), -0.025)

    def _cubic(p0, p1, p2, p3, t):
        mt = 1.0 - t
        a = (mt**3) * p0[0] + 3 * (mt**2) * t * p1[0] + 3 * mt * (t**2) * p2[0] + (t**3) * p3[0]
        z = (mt**3) * p0[1] + 3 * (mt**2) * t * p1[1] + 3 * mt * (t**2) * p2[1] + (t**3) * p3[1]
        return (side * a, z)

    upper = [_cubic(u0, u1, u2, u3, i / n_upper) for i in range(n_upper + 1)]
    lower = [_cubic(l0, l1, l2, l3, i / n_lower) for i in range(n_lower + 1)]
    return upper, lower


def forehead_diadem_z(abs_az: float) -> float:
    deg = math.degrees(abs_az)
    if deg <= 60.0:
        t = deg / 60.0
        return 0.104 - 0.059 * (t ** 0.88)
    else:
        t = (deg - 60.0) / 120.0
        s = t * t * (3.0 - 2.0 * t)
        return 0.045 - 0.023 * s


def upper_crown_rib_curve(side: int = 1, n_pts: int = 38):
    pts = []
    for i in range(n_pts + 1):
        t = i / n_pts
        if t <= 0.18:
            u = t / 0.18
            az = math.radians(22.0 + 9.0 * u)
            z0 = forehead_diadem_z(math.radians(22.0))
            z = z0 + (0.110 - z0) * (u ** 0.82)
        else:
            u = (t - 0.18) / 0.82
            az = math.radians(31.0 + 135.0 * u)
            z_end = forehead_diadem_z(math.radians(166.0))
            z = 0.110 + 0.015 * math.sin(u * math.pi) - (0.110 - z_end) * (u ** 1.48)
        pts.append((side * az, z))
    return pts
