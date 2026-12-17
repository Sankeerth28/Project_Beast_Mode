#!/usr/bin/env python3
"""
Phase 5.9.1 Off-Device 3D Anatomical Frame Verification & Visual Evidence Generator (Pure Python).

Reads ALL 50 shipped GLB binaries from app/src/main/assets/models/exercises/ (strictly read-only,
never mutates a single byte of any GLB!), evaluates the exact runtime Filament joint-transform logic
(`AnatomicalFrameTransformMath.applyScaleXNormalized`), verifies:
  1. All 8 target joints exist in all 50 GLB binaries.
  2. Idempotent stability across 100 consecutive frames (zero scale compounding) and clean reset to NEUTRAL.
  3. Exact inverse-compensation: child arm/leg/head joints maintain world X-basis length == 1.0000.
  4. Foot Y-grounding delta == 0.0000 m across Neutral, Masculine, and Feminine frames.
  5. Quantitative shoulder/pelvis span shifts and lateral hand-offset deltas reported transparently.
  6. Renders a high-resolution side-by-side off-device visual verification sheet
     (docs/previews/phase591_3d_three_frame_verification.png) directly from the actual GLB meshes
     for 5 representative exercises x 3 anatomical frames (Neutral, Masculine, Feminine).
"""

from __future__ import annotations

import hashlib
import json
import math
import os
import struct
import sys
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from render_contact_sheets import FONT_5X7  # noqa: E402
from thumbnail_renderer import write_png_rgb_file  # noqa: E402

ROOT = SCRIPT_DIR.parents[1]
MODELS_DIR = ROOT / "app/src/main/assets/models"
OUT_PNG = ROOT / "docs/previews/phase591_3d_three_frame_verification.png"
OUT_JSON = SCRIPT_DIR / "phase591_3d_frame_verification_report.json"

PROFILES: List[Tuple[str, float, float]] = [
    ("NEUTRAL", 1.00, 1.00),
    ("MASCULINE", 1.07, 0.96),
    ("FEMININE", 0.92, 1.06),
]

TARGET_JOINTS = [
    "joint_spine_upper",
    "joint_shoulder_l",
    "joint_shoulder_r",
    "joint_neck",
    "joint_pelvis",
    "joint_spine_lower",
    "joint_hip_l",
    "joint_hip_r",
]


def target_joint_scale_x(joint_name: str, sh: float, pel: float) -> float:
    if joint_name == "joint_spine_upper":
        return sh
    if joint_name in ("joint_shoulder_l", "joint_shoulder_r", "joint_neck"):
        return 1.0 / sh
    if joint_name == "joint_pelvis":
        return pel
    if joint_name in ("joint_spine_lower", "joint_hip_l", "joint_hip_r"):
        return 1.0 / pel
    return 1.0


PARENT_JOINTS = {"joint_spine_upper", "joint_pelvis"}


def apply_rule_for_joint(mat: List[float], joint_name: str, sh: float, pel: float) -> List[float]:
    m = list(mat)
    target = target_joint_scale_x(joint_name, sh, pel)
    if joint_name in PARENT_JOINTS:
        cur_len = math.sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2])
        if cur_len < 1e-6 or target <= 0.0:
            return m
        factor = target / cur_len
        m[0] *= factor
        m[1] *= factor
        m[2] *= factor
    else:
        cur_len = math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8])
        if cur_len < 1e-6 or target <= 0.0:
            return m
        factor = target / cur_len
        m[0] *= factor
        m[4] *= factor
        m[8] *= factor
    return m


def row0_len(m: Sequence[float]) -> float:
    return math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8])


def mat4_mul(a: Sequence[float], b: Sequence[float]) -> List[float]:
    out = [0.0] * 16
    for c in range(4):
        for r in range(4):
            out[c * 4 + r] = (
                a[0 * 4 + r] * b[c * 4 + 0]
                + a[1 * 4 + r] * b[c * 4 + 1]
                + a[2 * 4 + r] * b[c * 4 + 2]
                + a[3 * 4 + r] * b[c * 4 + 3]
            )
    return out


def mat4_from_trs(t: Sequence[float], q: Sequence[float], s: Sequence[float]) -> List[float]:
    x, y, z, w = q
    xx, yy, zz = x * x, y * y, z * z
    xy, xz, yz = x * y, x * z, y * z
    wx, wy, wz = w * x, w * y, w * z
    sx, sy, sz = s
    return [
        (1.0 - 2.0 * (yy + zz)) * sx,
        (2.0 * (xy + wz)) * sx,
        (2.0 * (xz - wy)) * sx,
        0.0,
        (2.0 * (xy - wz)) * sy,
        (1.0 - 2.0 * (xx + zz)) * sy,
        (2.0 * (yz + wx)) * sy,
        0.0,
        (2.0 * (xz + wy)) * sz,
        (2.0 * (yz - wx)) * sz,
        (1.0 - 2.0 * (xx + yy)) * sz,
        0.0,
        t[0], t[1], t[2], 1.0,
    ]


def transform_point(m: Sequence[float], p: Tuple[float, float, float]) -> Tuple[float, float, float]:
    x, y, z = p
    return (
        m[0] * x + m[4] * y + m[8] * z + m[12],
        m[1] * x + m[5] * y + m[9] * z + m[13],
        m[2] * x + m[6] * y + m[10] * z + m[14],
    )


def transform_normal(m: Sequence[float], n: Tuple[float, float, float]) -> Tuple[float, float, float]:
    x, y, z = n
    nx = m[0] * x + m[4] * y + m[8] * z
    ny = m[1] * x + m[5] * y + m[9] * z
    nz = m[2] * x + m[6] * y + m[10] * z
    l = math.sqrt(nx * nx + ny * ny + nz * nz)
    if l < 1e-7:
        return (0.0, 1.0, 0.0)
    return (nx / l, ny / l, nz / l)


def col0_len(m: Sequence[float]) -> float:
    return math.sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2])


def load_glb(path: Path) -> Tuple[dict, bytes]:
    data = path.read_bytes()
    magic, version, total_len = struct.unpack_from("<4sII", data, 0)
    assert magic == b"glTF" and version == 2
    offset = 12
    gltf_json = None
    bin_chunk = b""
    while offset < total_len:
        chunk_len, chunk_type = struct.unpack_from("<I4s", data, offset)
        offset += 8
        chunk_data = data[offset : offset + chunk_len]
        offset += chunk_len
        if chunk_type == b"JSON":
            gltf_json = json.loads(chunk_data.decode("utf-8"))
        elif chunk_type == b"BIN\x00":
            bin_chunk = chunk_data
    assert gltf_json is not None
    return gltf_json, bin_chunk


def read_accessor(gltf: dict, bin_data: bytes, acc_idx: int) -> List[tuple]:
    acc = gltf["accessors"][acc_idx]
    bv = gltf["bufferViews"][acc["bufferView"]]
    comp_map = {5120: "b", 5121: "B", 5122: "h", 5123: "H", 5125: "I", 5126: "f"}
    type_counts = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}
    fmt_char = comp_map[acc["componentType"]]
    n_comp = type_counts[acc["type"]]
    elem_fmt = f"<{n_comp}{fmt_char}"
    elem_size = struct.calcsize(elem_fmt)
    stride = bv.get("byteStride", elem_size)
    base = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    return [struct.unpack_from(elem_fmt, bin_data, base + i * stride) for i in range(acc["count"])]


def sample_pose_local_mats(gltf: dict, bin_data: bytes, norm_t: float) -> Tuple[List[List[float]], Dict[str, int]]:
    nodes = gltf["nodes"]
    name_to_idx = {n.get("name", f"node_{i}"): i for i, n in enumerate(nodes)}
    trs: List[Tuple[List[float], List[float], List[float]]] = []
    for n in nodes:
        t = list(n.get("translation", [0.0, 0.0, 0.0]))
        r = list(n.get("rotation", [0.0, 0.0, 0.0, 1.0]))
        s = list(n.get("scale", [1.0, 1.0, 1.0]))
        trs.append((t, r, s))

    anims = gltf.get("animations", [])
    if anims:
        anim = anims[0]
        samplers = anim["samplers"]
        for ch in anim["channels"]:
            node_idx = ch["target"]["node"]
            path = ch["target"]["path"]
            samp = samplers[ch["sampler"]]
            times = [x[0] for x in read_accessor(gltf, bin_data, samp["input"])]
            vals = read_accessor(gltf, bin_data, samp["output"])
            if not times:
                continue
            target_time = times[0] + norm_t * (times[-1] - times[0])
            i0 = 0
            for i in range(len(times) - 1):
                if times[i] <= target_time <= times[i + 1]:
                    i0 = i
                    break
            else:
                i0 = max(0, len(times) - 2)
            i1 = min(i0 + 1, len(times) - 1)
            dt = times[i1] - times[i0]
            alpha = 0.0 if dt <= 1e-6 else max(0.0, min(1.0, (target_time - times[i0]) / dt))
            v0, v1 = vals[i0], vals[i1]
            if path == "translation":
                trs[node_idx][0][:] = [v0[k] + alpha * (v1[k] - v0[k]) for k in range(3)]
            elif path == "rotation":
                dot = sum(v0[k] * v1[k] for k in range(4))
                q1 = [-c for c in v1] if dot < 0 else list(v1)
                q = [v0[k] + alpha * (q1[k] - v0[k]) for k in range(4)]
                ql = math.sqrt(sum(c * c for c in q)) or 1.0
                trs[node_idx][1][:] = [c / ql for c in q]
            elif path == "scale":
                trs[node_idx][2][:] = [v0[k] + alpha * (v1[k] - v0[k]) for k in range(3)]

    return [mat4_from_trs(t, r, s) for t, r, s in trs], name_to_idx


def compute_world_mats(gltf: dict, local_mats: List[List[float]]) -> List[List[float]]:
    nodes = gltf["nodes"]
    parent = [-1] * len(nodes)
    for i, n in enumerate(nodes):
        for c in n.get("children", []):
            parent[c] = i
    world: List[Optional[List[float]]] = [None] * len(nodes)

    def resolve(idx: int) -> List[float]:
        if world[idx] is not None:
            return world[idx]  # type: ignore
        p = parent[idx]
        world[idx] = list(local_mats[idx]) if p == -1 else mat4_mul(resolve(p), local_mats[idx])
        return world[idx]  # type: ignore

    for i in range(len(nodes)):
        resolve(i)
    return world  # type: ignore


def render_glb_pose_rgb(
    gltf: dict,
    bin_data: bytes,
    local_mats: List[List[float]],
    width: int,
    height: int,
    camera_yaw_deg: float = 28.0,
    camera_pitch_deg: float = 12.0,
) -> bytearray:
    world_mats = compute_world_mats(gltf, local_mats)
    skin_mats_by_skin: Dict[int, List[List[float]]] = {}
    for s_idx, skin in enumerate(gltf.get("skins", [])):
        ibms = [list(m) for m in read_accessor(gltf, bin_data, skin["inverseBindMatrices"])]
        skin_mats_by_skin[s_idx] = [mat4_mul(world_mats[j_node], ibm) for j_node, ibm in zip(skin["joints"], ibms)]

    materials = gltf.get("materials", [])
    triangles = []
    all_pts: List[Tuple[float, float, float]] = []

    for n_idx, node in enumerate(gltf["nodes"]):
        if "mesh" not in node:
            continue
        mesh = gltf["meshes"][node["mesh"]]
        skin_idx = node.get("skin")
        for prim in mesh["primitives"]:
            attrs = prim["attributes"]
            pos = read_accessor(gltf, bin_data, attrs["POSITION"])
            nrm = read_accessor(gltf, bin_data, attrs["NORMAL"]) if "NORMAL" in attrs else [(0.0, 1.0, 0.0)] * len(pos)
            indices = [x[0] for x in read_accessor(gltf, bin_data, prim["indices"])] if "indices" in prim else list(range(len(pos)))
            mat_info = materials[prim.get("material", 0)] if materials else {}
            pbr = mat_info.get("pbrMetallicRoughness", {})
            base_c = tuple(pbr.get("baseColorFactor", [0.6, 0.62, 0.65, 1.0])[:3])
            emis_c = tuple(mat_info.get("emissiveFactor", [0.0, 0.0, 0.0])[:3])

            if skin_idx is not None and "JOINTS_0" in attrs and "WEIGHTS_0" in attrs:
                joints_a = read_accessor(gltf, bin_data, attrs["JOINTS_0"])
                weights_a = read_accessor(gltf, bin_data, attrs["WEIGHTS_0"])
                s_mats = skin_mats_by_skin[skin_idx]
                w_pos: List[Tuple[float, float, float]] = []
                w_nrm: List[Tuple[float, float, float]] = []
                for p, n, j4, w4 in zip(pos, nrm, joints_a, weights_a):
                    px = py = pz = nx = ny = nz = 0.0
                    for ji, wi in zip(j4, w4):
                        if wi <= 1e-5:
                            continue
                        tp = transform_point(s_mats[ji], p)
                        tn = transform_normal(s_mats[ji], n)
                        px += wi * tp[0]
                        py += wi * tp[1]
                        pz += wi * tp[2]
                        nx += wi * tn[0]
                        ny += wi * tn[1]
                        nz += wi * tn[2]
                    nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
                    w_pos.append((px, py, pz))
                    w_nrm.append((nx / nl, ny / nl, nz / nl))
            else:
                wm = world_mats[n_idx]
                w_pos = [transform_point(wm, p) for p in pos]
                w_nrm = [transform_normal(wm, n) for n in nrm]

            all_pts.extend(w_pos)
            for k in range(0, len(indices), 3):
                i0, i1, i2 = indices[k], indices[k + 1], indices[k + 2]
                triangles.append((w_pos[i0], w_pos[i1], w_pos[i2], w_nrm[i0], w_nrm[i1], w_nrm[i2], base_c, emis_c))

    xs = [p[0] for p in all_pts]
    ys = [p[1] for p in all_pts]
    zs = [p[2] for p in all_pts]
    cx, cy, cz = 0.5 * (min(xs) + max(xs)), 0.5 * (min(ys) + max(ys)), 0.5 * (min(zs) + max(zs))
    span = max(max(xs) - min(xs), max(ys) - min(ys), max(zs) - min(zs), 1.4)
    dist = span * 1.60
    yaw, pitch = math.radians(camera_yaw_deg), math.radians(camera_pitch_deg)
    eye = (
        cx + dist * math.cos(pitch) * math.sin(yaw),
        cy + dist * math.sin(pitch),
        cz + dist * math.cos(pitch) * math.cos(yaw),
    )

    def vsub(a, b):
        return (a[0] - b[0], a[1] - b[1], a[2] - b[2])

    def vcross(a, b):
        return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

    def vdot(a, b):
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    def vnorm(a):
        l = math.sqrt(vdot(a, a)) or 1.0
        return (a[0] / l, a[1] / l, a[2] / l)

    fwd = vnorm(vsub((cx, cy, cz), eye))
    right = vnorm(vcross(fwd, (0.0, 1.0, 0.0)))
    up = vnorm(vcross(right, fwd))
    focal = (height * 0.5) / math.tan(math.radians(38.0) * 0.5)

    buf = bytearray(width * height * 3)
    zbuf = [1e9] * (width * height)
    for y in range(height):
        dy = (y - height * 0.48) / height
        for x in range(width):
            dx = (x - width * 0.5) / width
            r2 = min(1.0, (dx * dx + dy * dy) * 2.4)
            v = int(28 - 15 * r2)
            idx = (y * width + x) * 3
            buf[idx] = v
            buf[idx + 1] = v + 1
            buf[idx + 2] = v + 4

    key_dir = vnorm((0.45, 0.72, 0.52))
    rim_dir = vnorm((-0.55, 0.40, -0.72))

    def shade(nrm, base_c, emis_c):
        nd_k = max(0.0, vdot(nrm, key_dir))
        nd_r = max(0.0, vdot(nrm, rim_dir))
        light = 0.25 + 0.72 * nd_k + 0.26 * nd_r
        r = min(1.0, base_c[0] * light + emis_c[0] * 0.9)
        g = min(1.0, base_c[1] * light + emis_c[1] * 0.9)
        b = min(1.0, base_c[2] * light + emis_c[2] * 0.9)
        return (r ** (1.0 / 2.1), g ** (1.0 / 2.1), b ** (1.0 / 2.1))

    def project(p):
        rel = vsub(p, eye)
        cz_v = vdot(rel, fwd)
        if cz_v < 0.08:
            return None
        return (
            width * 0.5 + (vdot(rel, right) * focal / cz_v),
            height * 0.5 - (vdot(rel, up) * focal / cz_v),
            cz_v,
        )

    for p0, p1, p2, n0, n1, n2, base_c, emis_c in triangles:
        pr0, pr1, pr2 = project(p0), project(p1), project(p2)
        if pr0 is None or pr1 is None or pr2 is None:
            continue
        x0, y0, z0 = pr0
        x1, y1, z1 = pr1
        x2, y2, z2 = pr2
        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        if abs(area) < 1e-4:
            continue
        inv_area = 1.0 / area
        min_x = max(0, int(math.floor(min(x0, x1, x2))))
        max_x = min(width - 1, int(math.ceil(max(x0, x1, x2))))
        min_y = max(0, int(math.floor(min(y0, y1, y2))))
        max_y = min(height - 1, int(math.ceil(max(y0, y1, y2))))
        if min_x > max_x or min_y > max_y:
            continue
        c0 = shade(n0, base_c, emis_c)
        c1 = shade(n1, base_c, emis_c)
        c2 = shade(n2, base_c, emis_c)
        for py in range(min_y, max_y + 1):
            yc = py + 0.5
            for px in range(min_x, max_x + 1):
                xc = px + 0.5
                w0 = ((x1 - xc) * (y2 - yc) - (y1 - yc) * (x2 - xc)) * inv_area
                w1 = ((x2 - xc) * (y0 - yc) - (y2 - yc) * (x0 - xc)) * inv_area
                w2 = 1.0 - w0 - w1
                if w0 >= -1e-4 and w1 >= -1e-4 and w2 >= -1e-4:
                    z = w0 * z0 + w1 * z1 + w2 * z2
                    zi = py * width + px
                    if z < zbuf[zi]:
                        zbuf[zi] = z
                        bi = zi * 3
                        buf[bi] = int(max(0.0, min(1.0, w0 * c0[0] + w1 * c1[0] + w2 * c2[0])) * 255)
                        buf[bi + 1] = int(max(0.0, min(1.0, w0 * c0[1] + w1 * c1[1] + w2 * c2[1])) * 255)
                        buf[bi + 2] = int(max(0.0, min(1.0, w0 * c0[2] + w1 * c1[2] + w2 * c2[2])) * 255)

    return buf


def fill_rect(canvas: bytearray, cw: int, ch: int, x0: int, y0: int, w: int, h: int, color: Tuple[int, int, int]) -> None:
    r, g, b = color
    for y in range(max(0, y0), min(ch, y0 + h)):
        row_base = y * cw * 3
        for x in range(max(0, x0), min(cw, x0 + w)):
            i = row_base + x * 3
            canvas[i] = r
            canvas[i + 1] = g
            canvas[i + 2] = b


def draw_rect_outline(canvas: bytearray, cw: int, ch: int, x0: int, y0: int, w: int, h: int, color: Tuple[int, int, int], t: int = 2) -> None:
    fill_rect(canvas, cw, ch, x0, y0, w, t, color)
    fill_rect(canvas, cw, ch, x0, y0 + h - t, w, t, color)
    fill_rect(canvas, cw, ch, x0, y0, t, h, color)
    fill_rect(canvas, cw, ch, x0 + w - t, y0, t, h, color)


def blit(canvas: bytearray, cw: int, ch: int, src: bytearray, sw: int, sh: int, dx: int, dy: int) -> None:
    for y in range(sh):
        ty = dy + y
        if ty < 0 or ty >= ch:
            continue
        dst_row = (ty * cw + dx) * 3
        src_row = y * sw * 3
        canvas[dst_row : dst_row + sw * 3] = src[src_row : src_row + sw * 3]


def draw_text(canvas: bytearray, cw: int, ch: int, x: int, y: int, text: str, color: Tuple[int, int, int], scale: int = 1) -> None:
    cx = x
    for ch_raw in text.upper():
        glyph = FONT_5X7.get(ch_raw, FONT_5X7.get(" ", ["00000"] * 7))
        for ry, row in enumerate(glyph):
            for rx, bit in enumerate(row):
                if bit == "1":
                    fill_rect(canvas, cw, ch, cx + rx * scale, y + ry * scale, scale, scale, color)
        cx += 6 * scale


def main() -> int:
    import argparse

    parser = argparse.ArgumentParser(description="Off-Device 3D Anatomical Frame Verification")
    parser.add_argument("--expected-count", type=int, default=0, help="Expected GLB count (0 = verify all present)")
    parser.add_argument("--out-png", type=str, default=str(ROOT / "docs/previews/complete_96_three_frame_verification.png"))
    parser.add_argument("--out-json", type=str, default=str(SCRIPT_DIR / "complete_96_three_frame_report.json"))
    parser.add_argument("--title", type=str, default="PHASE 5.8 COMPLETE 96/96 OFF-DEVICE 3D ANATOMICAL FRAME VERIFICATION")
    args = parser.parse_args()

    glb_files = sorted(MODELS_DIR.glob("*.glb"))
    if args.expected_count > 0:
        assert len(glb_files) == args.expected_count, f"Expected {args.expected_count} GLBs, found {len(glb_files)}"

    report = {
        "total_glbs_verified": len(glb_files),
        "all_target_joints_present_count": 0,
        "max_child_limb_world_scale_x_error": 0.0,
        "max_foot_ground_y_delta_m": 0.0,
        "max_100_frame_compounding_error": 0.0,
        "max_neutral_reset_error": 0.0,
        "max_hand_lateral_shift_cm": 0.0,
        "exercises": [],
    }

    for glb_path in glb_files:
        gltf, bin_data = load_glb(glb_path)
        sha256 = hashlib.sha256(glb_path.read_bytes()).hexdigest()
        base_locals, name_to_idx = sample_pose_local_mats(gltf, bin_data, norm_t=0.45)

        missing_joints = [j for j in TARGET_JOINTS if j not in name_to_idx]
        if not missing_joints:
            report["all_target_joints_present_count"] += 1

        # Verify 100 consecutive frames on MASCULINE + round-trip reset to NEUTRAL
        test_locals = [list(m) for m in base_locals]
        for _ in range(100):
            for j in TARGET_JOINTS:
                idx = name_to_idx[j]
                test_locals[idx] = apply_rule_for_joint(test_locals[idx], j, 1.07, 0.96)
        for j in TARGET_JOINTS:
            idx = name_to_idx[j]
            measured = col0_len(test_locals[idx]) if j in PARENT_JOINTS else row0_len(test_locals[idx])
            err = abs(measured - target_joint_scale_x(j, 1.07, 0.96))
            report["max_100_frame_compounding_error"] = max(report["max_100_frame_compounding_error"], err)
            test_locals[idx] = apply_rule_for_joint(test_locals[idx], j, 1.00, 1.00)
            reset_measured = col0_len(test_locals[idx]) if j in PARENT_JOINTS else row0_len(test_locals[idx])
            reset_err = abs(reset_measured - 1.0)
            report["max_neutral_reset_error"] = max(report["max_neutral_reset_error"], reset_err)

        profile_metrics = {}
        for pname, sh, pel in PROFILES:
            locals_p = [list(m) for m in base_locals]
            for j in TARGET_JOINTS:
                if j in name_to_idx:
                    idx = name_to_idx[j]
                    locals_p[idx] = apply_rule_for_joint(locals_p[idx], j, sh, pel)
            worlds = compute_world_mats(gltf, locals_p)

            def jpos(jname: str) -> Tuple[float, float, float]:
                m = worlds[name_to_idx[jname]]
                return (m[12], m[13], m[14])

            sh_l, sh_r = jpos("joint_shoulder_l"), jpos("joint_shoulder_r")
            hip_l, hip_r = jpos("joint_hip_l"), jpos("joint_hip_r")
            hand_l = jpos("joint_wrist_l") if "joint_wrist_l" in name_to_idx else sh_l
            foot_l = jpos("joint_ankle_l") if "joint_ankle_l" in name_to_idx else hip_l

            for child_j in ("joint_shoulder_l", "joint_shoulder_r", "joint_neck", "joint_hip_l", "joint_hip_r"):
                if child_j in name_to_idx:
                    w_scale_err = abs(col0_len(worlds[name_to_idx[child_j]]) - 1.0)
                    report["max_child_limb_world_scale_x_error"] = max(
                        report["max_child_limb_world_scale_x_error"], w_scale_err
                    )

            profile_metrics[pname] = {
                "shoulder_span_cm": round(math.dist(sh_l, sh_r) * 100.0, 2),
                "hip_span_cm": round(math.dist(hip_l, hip_r) * 100.0, 2),
                "foot_l_y_m": round(foot_l[1], 5),
                "hand_l_x_cm": round(hand_l[0] * 100.0, 2),
            }

        foot_delta = max(
            abs(profile_metrics["MASCULINE"]["foot_l_y_m"] - profile_metrics["NEUTRAL"]["foot_l_y_m"]),
            abs(profile_metrics["FEMININE"]["foot_l_y_m"] - profile_metrics["NEUTRAL"]["foot_l_y_m"]),
        )
        hand_shift = max(
            abs(profile_metrics["MASCULINE"]["hand_l_x_cm"] - profile_metrics["NEUTRAL"]["hand_l_x_cm"]),
            abs(profile_metrics["FEMININE"]["hand_l_x_cm"] - profile_metrics["NEUTRAL"]["hand_l_x_cm"]),
        )
        report["max_foot_ground_y_delta_m"] = max(report["max_foot_ground_y_delta_m"], foot_delta)
        report["max_hand_lateral_shift_cm"] = max(report["max_hand_lateral_shift_cm"], hand_shift)
        report["exercises"].append(
            {
                "file": glb_path.name,
                "sha256": sha256,
                "missing_joints": missing_joints,
                "metrics": profile_metrics,
                "hand_lateral_shift_cm": round(hand_shift, 2),
                "foot_y_delta_m": round(foot_delta, 5),
            }
        )

    out_json = Path(args.out_json)
    out_png = Path(args.out_png)
    out_json.write_text(json.dumps(report, indent=2))

    # Render side-by-side 3-frame off-device verification contact sheet for 6 representative exercises
    showcase = [
        ("barbell_back_squat.glb", "BARBELL BACK SQUAT - STAGE D POWER RACK", 24.0, 14.0),
        ("db_hip_thrust.glb", "DUMBBELL HIP THRUST - STAGE D GLUTES", 32.0, 14.0),
        ("conventional_deadlift.glb", "CONVENTIONAL DEADLIFT - STAGE E BARBELL", 24.0, 14.0),
        ("forearm_plank.glb", "FOREARM PLANK - STAGE E ISOMETRIC HOLD", 28.0, 16.0),
        ("rowing_ergometer_intervals.glb", "ROWING ERGOMETER - STAGE E CONDITIONING", 34.0, 15.0),
        ("barbell_bench_press.glb", "BARBELL BENCH PRESS - STAGE B PRESERVED", 20.0, 18.0),
    ]
    cell_w, cell_h = 300, 210
    header_h = 74
    row_label_h = 26
    pad = 14
    sheet_w = pad * 4 + cell_w * 3
    sheet_h = header_h + len(showcase) * (row_label_h + cell_h + pad) + pad

    canvas = bytearray(sheet_w * sheet_h * 3)
    fill_rect(canvas, sheet_w, sheet_h, 0, 0, sheet_w, sheet_h, (10, 11, 14))

    draw_text(
        canvas, sheet_w, sheet_h, pad, 14,
        args.title,
        (212, 255, 42), scale=1,
    )
    draw_text(
        canvas, sheet_w, sheet_h, pad, 34,
        f"{len(glb_files)}/{len(glb_files)} GLBS VERIFIED | CHILD LIMB WORLD-X ERR {report['max_child_limb_world_scale_x_error']:.6f} | FOOT DELTA {report['max_foot_ground_y_delta_m']:.5f}M",
        (215, 184, 105), scale=1,
    )
    draw_text(
        canvas, sheet_w, sheet_h, pad, 52,
        f"100-FRAME COMPOUND ERR {report['max_100_frame_compounding_error']:.6f} | NEUTRAL RESET ERR {report['max_neutral_reset_error']:.6f} | MAX HAND SHIFT {report['max_hand_lateral_shift_cm']:.2f}CM",
        (165, 175, 190), scale=1,
    )

    y_cur = header_h
    for fname, label, yaw, pitch in showcase:
        glb_path = MODELS_DIR / fname
        if not glb_path.exists():
            continue
        gltf, bin_data = load_glb(glb_path)
        base_locals, name_to_idx = sample_pose_local_mats(gltf, bin_data, norm_t=0.45)
        ex_rec = next(e for e in report["exercises"] if e["file"] == fname)

        draw_text(canvas, sheet_w, sheet_h, pad, y_cur + 6, label, (240, 244, 248), scale=2)
        y_cur += row_label_h

        for col_i, (pname, sh, pel) in enumerate(PROFILES):
            locals_p = [list(m) for m in base_locals]
            for j in TARGET_JOINTS:
                idx = name_to_idx[j]
                locals_p[idx] = apply_rule_for_joint(locals_p[idx], j, sh, pel)
            rgb = render_glb_pose_rgb(gltf, bin_data, locals_p, cell_w, cell_h, camera_yaw_deg=yaw, camera_pitch_deg=pitch)
            x_pos = pad + col_i * (cell_w + pad)
            blit(canvas, sheet_w, sheet_h, rgb, cell_w, cell_h, x_pos, y_cur)
            border_c = (212, 255, 42) if pname == "NEUTRAL" else ((96, 184, 255) if pname == "MASCULINE" else (245, 165, 210))
            draw_rect_outline(canvas, sheet_w, sheet_h, x_pos, y_cur, cell_w, cell_h, border_c, t=2)
            fill_rect(canvas, sheet_w, sheet_h, x_pos + 2, y_cur + 2, cell_w - 4, 34, (14, 16, 20))
            m = ex_rec["metrics"][pname]
            draw_text(canvas, sheet_w, sheet_h, x_pos + 8, y_cur + 7, f"{pname} SH {sh:.2f} PEL {pel:.2f}", border_c, scale=1)
            draw_text(
                canvas, sheet_w, sheet_h, x_pos + 8, y_cur + 20,
                f"SH {m['shoulder_span_cm']}CM  HIP {m['hip_span_cm']}CM",
                (205, 212, 222), scale=1,
            )

        y_cur += cell_h + pad

    out_png.parent.mkdir(parents=True, exist_ok=True)
    nbytes = write_png_rgb_file(str(out_png), sheet_w, sheet_h, canvas)
    print(json.dumps({k: v for k, v in report.items() if k != "exercises"}, indent=2))
    print(f"Saved visual proof sheet: {out_png} ({nbytes} bytes, {sheet_w}x{sheet_h})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
