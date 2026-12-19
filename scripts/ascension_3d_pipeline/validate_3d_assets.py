"""
Automated Structural & Kinematic Validator for Ascension 3.0 glTF 2.0 (.glb) Exercise Assets.

Verifies structural integrity (NOT clinical biomechanics or physical-device GPU rendering):
  1. GLB v2 magic header, version == 2, total byte length, JSON + BIN chunk alignment
  2. Valid single skin with exact 21 anatomical joints and 21 finite 4x4 inverseBindMatrices
  3. All vertex POSITION, NORMAL, WEIGHTS_0 buffers finite (no NaN/Inf) and weights sum to 1.0
  4. Valid animation clip(s) with monotonically increasing timestamps, finite unit quaternions,
     and cyclic loop continuity (`pose(start) ≈ pose(end)` within tight tolerance)
  5. Primary & secondary muscle materials exist in the glTF material table and are referenced
  6. Matching 240x150 model-derived PNG thumbnail exists in `res/drawable-nodpi/`
"""

from __future__ import annotations

import json
import math
import os
import struct
from typing import Any, Dict, List, Tuple


COMPONENT_STRUCT_FMT = {
    5120: ("b", 1),
    5121: ("B", 1),
    5122: ("h", 2),
    5123: ("H", 2),
    5125: ("I", 4),
    5126: ("f", 4),
}
TYPE_COMPONENTS = {
    "SCALAR": 1,
    "VEC2": 2,
    "VEC3": 3,
    "VEC4": 4,
    "MAT4": 16,
}


def _read_accessor(doc: Dict[str, Any], bin_data: bytes, accessor_idx: int) -> List[Tuple[float, ...]]:
    acc = doc["accessors"][accessor_idx]
    bv = doc["bufferViews"][acc["bufferView"]]
    fmt_char, comp_size = COMPONENT_STRUCT_FMT[acc["componentType"]]
    num_comps = TYPE_COMPONENTS[acc["type"]]
    count = acc["count"]
    byte_offset = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    stride = bv.get("byteStride", comp_size * num_comps)
    item_fmt = "<" + (fmt_char * num_comps)
    out: List[Tuple[float, ...]] = []
    for i in range(count):
        off = byte_offset + i * stride
        out.append(struct.unpack_from(item_fmt, bin_data, off))
    return out


def validate_glb_asset(
    glb_path: str,
    expected_clip_name: str,
    expected_primary_mats: List[str],
    expected_secondary_mats: List[str],
    thumbnail_path: str,
    expected_joint_count: int = 21,
    motion_type: str = "REPETITION",
) -> Dict[str, Any]:
    errors: List[str] = []
    if not os.path.isfile(glb_path):
        return {"ok": False, "errors": [f"Missing GLB file: {glb_path}"]}

    with open(glb_path, "rb") as f:
        raw = f.read()

    if len(raw) < 28:
        return {"ok": False, "errors": [f"GLB too short ({len(raw)} bytes)"]}

    magic, version, total_len, json_len, json_type = struct.unpack_from("<IIIII", raw, 0)
    if magic != 0x46546C67:
        errors.append(f"Invalid GLB magic: {hex(magic)}")
    if version != 2:
        errors.append(f"Expected glTF version 2, got {version}")
    if total_len != len(raw):
        errors.append(f"Header length {total_len} != actual bytes {len(raw)}")
    if json_type != 0x4E4F534A:
        errors.append(f"Expected JSON chunk type 0x4E4F534A, got {hex(json_type)}")

    json_start = 20
    json_end = json_start + json_len
    doc = json.loads(raw[json_start:json_end].decode("utf-8"))

    bin_header_off = json_end
    bin_len, bin_type = struct.unpack_from("<II", raw, bin_header_off)
    if bin_type != 0x004E4942:
        errors.append(f"Expected BIN chunk type 0x004E4942, got {hex(bin_type)}")
    bin_data = raw[bin_header_off + 8 : bin_header_off + 8 + bin_len]

    # 1. Skin & 21 joints & IBMs
    skins = doc.get("skins", [])
    if len(skins) != 1:
        errors.append(f"Expected 1 skin, found {len(skins)}")
    joint_count = 0
    if skins:
        joints = skins[0].get("joints", [])
        joint_count = len(joints)
        if joint_count != expected_joint_count:
            errors.append(f"Expected {expected_joint_count} joints, found {joint_count}")
        ibm_idx = skins[0].get("inverseBindMatrices")
        if ibm_idx is None:
            errors.append("Skin missing inverseBindMatrices accessor")
        else:
            ibms = _read_accessor(doc, bin_data, ibm_idx)
            if len(ibms) != expected_joint_count:
                errors.append(f"IBM count {len(ibms)} != {expected_joint_count}")
            for j_i, mat in enumerate(ibms):
                if any(not math.isfinite(v) for v in mat):
                    errors.append(f"Non-finite IBM at joint {j_i}")
                    break

    # 2. Geometry: triangles, finite positions/normals, unit-sum weights
    triangle_count = 0
    used_material_indices = set()
    for mesh_i, mesh in enumerate(doc.get("meshes", [])):
        for prim_i, prim in enumerate(mesh.get("primitives", [])):
            if "material" in prim:
                used_material_indices.add(prim["material"])
            if "indices" in prim:
                idx_acc = doc["accessors"][prim["indices"]]
                triangle_count += idx_acc["count"] // 3
            attrs = prim.get("attributes", {})
            pos_vals = _read_accessor(doc, bin_data, attrs["POSITION"])
            for v in pos_vals:
                if not all(math.isfinite(c) for c in v):
                    errors.append(f"Non-finite POSITION in mesh {mesh_i} prim {prim_i}")
                    break
            if "NORMAL" in attrs:
                nrm_vals = _read_accessor(doc, bin_data, attrs["NORMAL"])
                for n in nrm_vals:
                    mag = math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
                    if not math.isfinite(mag) or mag < 0.5 or mag > 1.5:
                        errors.append(f"Invalid NORMAL magnitude {mag:.3f} in mesh {mesh_i} prim {prim_i}")
                        break
            if "WEIGHTS_0" in attrs:
                wt_vals = _read_accessor(doc, bin_data, attrs["WEIGHTS_0"])
                for w in wt_vals:
                    s = sum(w)
                    if not all(math.isfinite(c) and c >= -1e-4 for c in w) or abs(s - 1.0) > 1e-2:
                        errors.append(f"Unnormalized skin weights (sum={s:.4f}) in mesh {mesh_i} prim {prim_i}")
                        break

    # 3. Materials
    mat_names = [m.get("name", "") for m in doc.get("materials", [])]
    used_mat_names = {mat_names[idx] for idx in used_material_indices if 0 <= idx < len(mat_names)}
    for pm in expected_primary_mats:
        if pm not in used_mat_names:
            errors.append(f"Missing or unreferenced primary muscle material: {pm}")
    for sm in expected_secondary_mats:
        if sm not in used_mat_names:
            errors.append(f"Missing or unreferenced secondary muscle material: {sm}")

    # 4. Animations: timestamps, finite unit quaternions, loop continuity, motion excursion
    animations = doc.get("animations", [])
    channel_count = 0
    duration_sec = 0.0
    max_loop_pos_delta = 0.0
    max_loop_quat_delta = 0.0
    max_joint_excursion_deg = 0.0
    if len(animations) < 1:
        errors.append("GLB has zero animations")
    else:
        anim = animations[0]
        if expected_clip_name and anim.get("name") != expected_clip_name:
            errors.append(f"Expected clip '{expected_clip_name}', found '{anim.get('name')}'")
        channels = anim.get("channels", [])
        samplers = anim.get("samplers", [])
        channel_count = len(channels)
        if channel_count < 3:
            errors.append(f"Suspiciously few animation channels ({channel_count})")
        for ch_i, ch in enumerate(channels):
            smp = samplers[ch["sampler"]]
            times = [t[0] for t in _read_accessor(doc, bin_data, smp["input"])]
            if len(times) < 2:
                errors.append(f"Channel {ch_i} has < 2 keyframes")
                continue
            duration_sec = max(duration_sec, times[-1])
            for k in range(1, len(times)):
                if times[k] <= times[k - 1]:
                    errors.append(f"Non-monotonic timestamps in channel {ch_i}")
                    break
            vals = _read_accessor(doc, bin_data, smp["output"])
            path = ch["target"]["path"]
            if path == "rotation":
                for q in vals:
                    qlen = math.sqrt(sum(c * c for c in q))
                    if not math.isfinite(qlen) or abs(qlen - 1.0) > 1e-2:
                        errors.append(f"Non-unit quaternion (len={qlen:.4f}) in channel {ch_i}")
                        break
                q0, q1 = vals[0], vals[-1]
                dot = abs(sum(a * b for a, b in zip(q0, q1)))
                delta = 1.0 - min(1.0, dot)
                max_loop_quat_delta = max(max_loop_quat_delta, delta)
                if delta > 0.015:
                    errors.append(f"Loop rotation discontinuity ({delta:.4f}) in channel {ch_i}")
                for qv in vals[1:]:
                    d0 = min(1.0, abs(sum(a * b for a, b in zip(q0, qv))))
                    ang_deg = math.degrees(2.0 * math.acos(d0))
                    if ang_deg > max_joint_excursion_deg:
                        max_joint_excursion_deg = ang_deg
            elif path == "translation":
                for v in vals:
                    if not all(math.isfinite(c) for c in v):
                        errors.append(f"Non-finite translation in channel {ch_i}")
                        break
                v0, v1 = vals[0], vals[-1]
                dist = math.sqrt(sum((a - b) ** 2 for a, b in zip(v0, v1)))
                max_loop_pos_delta = max(max_loop_pos_delta, dist)
                if dist > 0.01:
                    errors.append(f"Loop translation discontinuity ({dist:.4f}m) in channel {ch_i}")
            elif path == "scale":
                for v in vals:
                    if not all(math.isfinite(c) and c > 1e-4 for c in v):
                        errors.append(f"Non-finite or non-positive scale in channel {ch_i}")
                        break
                v0, v1 = vals[0], vals[-1]
                dist = math.sqrt(sum((a - b) ** 2 for a, b in zip(v0, v1)))
                if dist > 0.015:
                    errors.append(f"Loop scale discontinuity ({dist:.4f}) in channel {ch_i}")

        # Isometric & static stretch hold check: genuine static holds must NOT exhibit large artificial rep swings
        if motion_type == "ISOMETRIC_STATIC_HOLD" and max_joint_excursion_deg > 12.0:
            errors.append(
                f"Isometric static hold exceeded stability envelope ({max_joint_excursion_deg:.2f} deg > 12.0 deg)"
            )
        if motion_type == "STATIC_STRETCH_HOLD" and max_joint_excursion_deg > 16.0:
            errors.append(
                f"Static stretch hold exceeded calm breathing envelope ({max_joint_excursion_deg:.2f} deg > 16.0 deg)"
            )

    # 5. Thumbnail integrity (240x150 PNG)
    thumb_bytes = 0
    if not os.path.isfile(thumbnail_path):
        errors.append(f"Missing thumbnail PNG: {thumbnail_path}")
    else:
        with open(thumbnail_path, "rb") as tf:
            tdata = tf.read()
        thumb_bytes = len(tdata)
        if len(tdata) < 24 or tdata[:8] != b"\x89PNG\r\n\x1a\n":
            errors.append(f"Invalid PNG signature: {thumbnail_path}")
        else:
            pw, ph = struct.unpack(">II", tdata[16:24])
            if pw != 240 or ph != 150:
                errors.append(f"Expected 240x150 thumbnail, got {pw}x{ph}")

    return {
        "ok": len(errors) == 0,
        "errors": errors,
        "fileSizeBytes": len(raw),
        "thumbnailSizeBytes": thumb_bytes,
        "triangleCount": triangle_count,
        "nodeCount": len(doc.get("nodes", [])),
        "skinnedJointCount": joint_count,
        "animationChannelCount": channel_count,
        "durationSec": round(duration_sec, 3),
        "maxLoopPositionDeltaM": round(max_loop_pos_delta, 6),
        "maxLoopQuatDelta": round(max_loop_quat_delta, 6),
        "maxJointExcursionDeg": round(max_joint_excursion_deg, 2),
        "motionType": motion_type,
    }


def compute_animation_signature(glb_path: str) -> str:
    """
    Computes a deterministic motion-trajectory fingerprint across all animated joint/node tracks
    at 5 normalized phase samples (`0%, 25%, 50%, 75%, 100%`) so duplicate or cosmetically renamed
    animations are detected reliably across the entire 96-exercise library.
    """
    import hashlib

    with open(glb_path, "rb") as f:
        raw = f.read()
    _, _, _, json_len, _ = struct.unpack_from("<IIIII", raw, 0)
    doc = json.loads(raw[20 : 20 + json_len].decode("utf-8"))
    bin_len, _ = struct.unpack_from("<II", raw, 20 + json_len)
    bin_data = raw[28 + json_len : 28 + json_len + bin_len]

    nodes = doc.get("nodes", [])
    anim = doc["animations"][0]
    samplers = anim["samplers"]
    entries: List[str] = []
    for ch in anim["channels"]:
        node_idx = ch["target"]["node"]
        node_name = nodes[node_idx].get("name", f"node_{node_idx}")
        path = ch["target"]["path"]
        vals = _read_accessor(doc, bin_data, samplers[ch["sampler"]]["output"])
        n = len(vals)
        sample_indices = [0, n // 4, n // 2, (3 * n) // 4, n - 1]
        sampled = []
        for idx in sample_indices:
            v = vals[min(max(idx, 0), n - 1)]
            if path == "rotation" and v[3] < 0.0:
                v = tuple(-c for c in v)
            sampled.append(",".join(f"{c:.3f}" for c in v))
        entries.append(f"{node_name}:{path}=" + "|".join(sampled))
    entries.sort()
    payload = "\n".join(entries).encode("utf-8")
    return hashlib.sha256(payload).hexdigest()


def detect_duplicate_animations(glb_paths_by_id: Dict[str, str]) -> Tuple[Dict[str, str], List[Tuple[str, str]]]:
    """Returns `(signatures_by_id, duplicate_pairs)` across a dictionary of exercise GLB paths."""
    sigs: Dict[str, str] = {}
    seen: Dict[str, str] = {}
    duplicates: List[Tuple[str, str]] = []
    for ex_id, path in sorted(glb_paths_by_id.items()):
        sig = compute_animation_signature(path)
        sigs[ex_id] = sig
        if sig in seen:
            duplicates.append((seen[sig], ex_id))
        else:
            seen[sig] = ex_id
    return sigs, duplicates

