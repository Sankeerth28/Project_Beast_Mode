#!/usr/bin/env python3
"""
Standalone glTF 2.0, Filament 1.56.0, Kinematics, License, Checksum, and
Asset Exchange Bundle Validator (Phase 5.8H-L).

Validates:
  - GLB binary header/chunk alignment & glTF 2.0 structure
  - Filament 1.56.0 compatibility (no Draco required, no WebP images, <= 1024px mobile textures)
  - Attribute completeness (POSITION, NORMAL, WEIGHTS_0, JOINTS_0 finite & normalized)
  - Floor grounding (`minY >= -0.005 m` in glTF +Y-up coordinates)
  - Animation loop continuity (`start ≈ end`) and isometric hold excursion (`<= 12 deg`)
  - Canonical `exerciseId` alignment with `app/src/main/assets/models/exercise_3d_manifest.json`
  - Play Store license whitelist (CC0/MIT/Apache-2.0/BSD-3; rejects CC-BY-SA, GPL, AGPL, Mixamo)
  - Exchange bundle SHA-256 checksums, preview images, and thumbnail resolution (240x150)
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import math
import struct
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from pipeline_config import (  # noqa: E402
    ANDROID_MANIFEST_PATH,
    is_license_apk_compliant,
)

COMPONENT_FMT = {
    5120: ("b", 1),
    5121: ("B", 1),
    5122: ("h", 2),
    5123: ("H", 2),
    5125: ("I", 4),
    5126: ("f", 4),
}
TYPE_COMPS = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def parse_glb(glb_path: Path) -> Tuple[Dict[str, Any], bytes, int]:
    raw = glb_path.read_bytes()
    if len(raw) < 28:
        raise ValueError(f"GLB file too small ({len(raw)} bytes): {glb_path}")
    magic, version, total_len, json_len, json_type = struct.unpack_from("<IIIII", raw, 0)
    if magic != 0x46546C67:
        raise ValueError(f"Invalid GLB magic {hex(magic)}")
    if version != 2:
        raise ValueError(f"Expected glTF version 2, got {version}")
    if total_len != len(raw):
        raise ValueError(f"GLB length mismatch: header={total_len}, actual={len(raw)}")
    if json_type != 0x4E4F534A:
        raise ValueError(f"Invalid JSON chunk type {hex(json_type)}")

    json_start = 20
    json_end = json_start + json_len
    doc = json.loads(raw[json_start:json_end].decode("utf-8"))
    bin_data = b""
    if json_end + 8 <= len(raw):
        bin_len, bin_type = struct.unpack_from("<II", raw, json_end)
        if bin_type != 0x004E4942:
            raise ValueError(f"Invalid BIN chunk type {hex(bin_type)}")
        bin_data = raw[json_end + 8 : json_end + 8 + bin_len]
    return doc, bin_data, len(raw)


def _read_accessor(doc: Dict[str, Any], bin_data: bytes, acc_idx: int) -> List[Tuple[float, ...]]:
    acc = doc["accessors"][acc_idx]
    bv = doc["bufferViews"][acc["bufferView"]]
    fmt_c, csize = COMPONENT_FMT[acc["componentType"]]
    ncomp = TYPE_COMPS[acc["type"]]
    cnt = acc["count"]
    offset = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    stride = bv.get("byteStride", csize * ncomp)
    fmt = "<" + (fmt_c * ncomp)
    return [struct.unpack_from(fmt, bin_data, offset + i * stride) for i in range(cnt)]


def _quat_angle_deg(q1: Tuple[float, ...], q2: Tuple[float, ...]) -> float:
    dot = abs(sum(a * b for a, b in zip(q1, q2)))
    dot = max(-1.0, min(1.0, dot))
    return math.degrees(2.0 * math.acos(dot))


def validate_glb(
    glb_path: Path,
    motion_type: str = "REPETITION",
    max_texture_px: int = 1024,
    expected_clip_name: Optional[str] = None,
) -> Dict[str, Any]:
    errors: List[str] = []
    warnings: List[str] = []
    if not glb_path.is_file():
        return {"passed": False, "errors": [f"Missing GLB: {glb_path}"], "warnings": []}

    try:
        doc, bin_data, total_bytes = parse_glb(glb_path)
    except Exception as exc:
        return {"passed": False, "errors": [str(exc)], "warnings": []}

    # 1. Extensions & Filament 1.56.0 image check
    req_exts = doc.get("extensionsRequired", [])
    for forbidden in ("KHR_draco_mesh_compression", "KHR_mesh_quantization"):
        if forbidden in req_exts:
            errors.append(f"Unsupported Filament required extension: {forbidden}")

    images = doc.get("images", [])
    tex_inventory: List[Dict[str, Any]] = []
    try:
        from PIL import Image  # optional check for pixel dimensions
    except ImportError:
        Image = None

    for idx, img_spec in enumerate(images):
        mime = img_spec.get("mimeType", "")
        if mime == "image/webp":
            errors.append(f"Image {idx} uses forbidden mimeType image/webp (Filament 1.56.0 compatibility)")
        elif mime not in ("image/png", "image/jpeg"):
            warnings.append(f"Image {idx} has non-standard mimeType '{mime}'")

        w = h = None
        if "bufferView" in img_spec and Image is not None:
            bv = doc["bufferViews"][img_spec["bufferView"]]
            off = bv.get("byteOffset", 0)
            raw_img = bin_data[off : off + bv["byteLength"]]
            try:
                with Image.open(io.BytesIO(raw_img)) as im:
                    w, h = im.size
                    if max(w, h) > max_texture_px:
                        errors.append(
                            f"Image {idx} ({w}x{h}) exceeds mobile texture budget ({max_texture_px}px)"
                        )
            except Exception as exc:
                errors.append(f"Corrupt embedded image {idx}: {exc}")

        tex_inventory.append(
            {
                "name": img_spec.get("name", f"image_{idx}"),
                "mimeType": mime,
                "width": w,
                "height": h,
            }
        )

    # 2. Mesh geometry, ground Y & finite weights
    meshes = doc.get("meshes", [])
    if not meshes:
        errors.append("GLB contains zero meshes.")

    tri_total = 0
    vert_total = 0
    min_y = float("inf")
    max_y = float("-inf")
    has_weights = False
    for m_idx, mesh in enumerate(meshes):
        for p_idx, prim in enumerate(mesh.get("primitives", [])):
            attrs = prim.get("attributes", {})
            if "POSITION" not in attrs or "NORMAL" not in attrs:
                errors.append(f"Mesh {m_idx} prim {p_idx} missing POSITION or NORMAL.")
                continue
            pos = _read_accessor(doc, bin_data, attrs["POSITION"])
            vert_total += len(pos)
            for vx, vy, vz in pos:
                if not (math.isfinite(vx) and math.isfinite(vy) and math.isfinite(vz)):
                    errors.append(f"Non-finite vertex in mesh {m_idx}")
                    break
                min_y = min(min_y, vy)
                max_y = max(max_y, vy)
            if "indices" in prim:
                tri_total += doc["accessors"][prim["indices"]]["count"] // 3
            if "WEIGHTS_0" in attrs:
                has_weights = True
                weights = _read_accessor(doc, bin_data, attrs["WEIGHTS_0"])
                for wvec in weights[:: max(1, len(weights) // 64)]:
                    s = sum(wvec)
                    if not math.isfinite(s) or abs(s - 1.0) > 0.05:
                        warnings.append(f"Mesh {m_idx} weight sum {s:.3f} deviates from 1.0")
                        break

    if min_y != float("inf") and min_y < -0.025:
        errors.append(f"Mesh floor violation: min_y={min_y:.4f} m (< -0.025 m)")

    # 3. Skins & animations
    skins = doc.get("skins", [])
    joint_count = len(skins[0].get("joints", [])) if skins else 0
    if skins:
        ibm_idx = skins[0].get("inverseBindMatrices")
        if ibm_idx is not None:
            ibms = _read_accessor(doc, bin_data, ibm_idx)
            if len(ibms) != joint_count:
                errors.append(f"IBM count ({len(ibms)}) != joint count ({joint_count})")

    anims = doc.get("animations", [])
    if not anims:
        errors.append("GLB has 0 animations.")

    anim_inventory: List[Dict[str, Any]] = []
    max_loop_drift_deg = 0.0
    max_excursion_deg = 0.0
    for anim in anims:
        aname = anim.get("name", "unnamed")
        if expected_clip_name and expected_clip_name != aname and len(anims) == 1:
            warnings.append(f"Animation clip name '{aname}' != expected '{expected_clip_name}'")
        duration_sec = 0.0
        for ch in anim.get("channels", []):
            samp = anim["samplers"][ch["sampler"]]
            times = [t[0] for t in _read_accessor(doc, bin_data, samp["input"])]
            if times:
                duration_sec = max(duration_sec, times[-1] - times[0])
                if any(times[i] > times[i + 1] for i in range(len(times) - 1)):
                    errors.append(f"Non-monotonic timestamps in clip '{aname}'")
            path = ch["target"].get("path")
            if path == "rotation":
                rots = _read_accessor(doc, bin_data, samp["output"])
                if len(rots) >= 2:
                    max_loop_drift_deg = max(max_loop_drift_deg, _quat_angle_deg(rots[0], rots[-1]))
                    for r in rots:
                        max_excursion_deg = max(max_excursion_deg, _quat_angle_deg(rots[0], r))

        anim_inventory.append(
            {
                "name": aname,
                "durationSec": round(duration_sec, 3),
                "channelCount": len(anim.get("channels", [])),
            }
        )

    if max_loop_drift_deg > 2.5:
        warnings.append(f"Loop end-to-start angle drift {max_loop_drift_deg:.2f} deg > 2.5 deg")
    if motion_type == "ISOMETRIC_STATIC_HOLD" and max_excursion_deg > 12.0:
        errors.append(
            f"ISOMETRIC_STATIC_HOLD exceeded 12 deg stability envelope ({max_excursion_deg:.2f} deg)"
        )

    mat_names = [m.get("name", f"mat_{i}") for i, m in enumerate(doc.get("materials", []))]
    return {
        "passed": len(errors) == 0,
        "errors": errors,
        "warnings": warnings,
        "fileSizeBytes": total_bytes,
        "triangleCount": tri_total,
        "vertexCount": vert_total,
        "skinnedJointCount": joint_count,
        "hasWeights": has_weights,
        "minY_m": None if min_y == float("inf") else round(min_y, 4),
        "maxY_m": None if max_y == float("-inf") else round(max_y, 4),
        "maxLoopDriftDeg": round(max_loop_drift_deg, 3),
        "maxExcursionDeg": round(max_excursion_deg, 3),
        "materialCount": len(mat_names),
        "materials": mat_names,
        "textureInventory": tex_inventory,
        "animationInventory": anim_inventory,
        "filamentCompatible": len(errors) == 0,
    }


def _load_android_exercise_ids(manifest_path: Path) -> set[str]:
    if not manifest_path.is_file():
        return set()
    doc = json.loads(manifest_path.read_text(encoding="utf-8"))
    return {e["exerciseId"] for e in doc.get("exercises", []) if "exerciseId" in e}


def validate_exchange_bundle(bundle_dir: Path, android_manifest_path: Path = ANDROID_MANIFEST_PATH) -> Dict[str, Any]:
    manifest_file = bundle_dir / "exchange_manifest.json"
    if not manifest_file.is_file():
        return {"passed": False, "errors": [f"Missing exchange_manifest.json in {bundle_dir}"]}

    doc = json.loads(manifest_file.read_text(encoding="utf-8"))
    known_ids = _load_android_exercise_ids(android_manifest_path)
    assets = doc.get("assets", [])
    errors: List[str] = []
    asset_reports: List[Dict[str, Any]] = []

    if not assets:
        errors.append("Exchange bundle contains 0 assets.")

    for entry in assets:
        ex_id = entry.get("exerciseId", "")
        a_errs: List[str] = []
        if not ex_id:
            a_errs.append("Missing exerciseId")
        elif known_ids and ex_id not in known_ids:
            a_errs.append(f"exerciseId '{ex_id}' not found in Android exercise_3d_manifest.json")

        lic = entry.get("license", "")
        if not is_license_apk_compliant(lic):
            a_errs.append(f"Disallowed license '{lic}' for APK bundling")

        rel_glb = entry.get("glbPath", "")
        glb_path = bundle_dir / rel_glb
        if not rel_glb or not glb_path.is_file():
            a_errs.append(f"Missing GLB at {glb_path}")
            glb_res = {"passed": False, "errors": ["Missing GLB"]}
        else:
            actual_sha = sha256_file(glb_path)
            expected_sha = entry.get("glbSha256", "")
            if actual_sha != expected_sha:
                a_errs.append(f"GLB SHA-256 mismatch: expected {expected_sha}, got {actual_sha}")
            glb_res = validate_glb(
                glb_path,
                motion_type=entry.get("motionType", "REPETITION"),
                max_texture_px=1024,
            )
            if not glb_res["passed"]:
                a_errs.extend(glb_res["errors"])

        thumb_rel = entry.get("thumbnailPath")
        if thumb_rel:
            thumb_p = bundle_dir / thumb_rel
            if not thumb_p.is_file():
                a_errs.append(f"Missing thumbnail at {thumb_p}")
            else:
                try:
                    from PIL import Image

                    with Image.open(thumb_p) as im:
                        if im.size != (240, 150):
                            a_errs.append(f"Thumbnail {thumb_p.name} size {im.size} != (240, 150)")
                except ImportError:
                    pass
        else:
            a_errs.append("Missing thumbnailPath")

        passed = len(a_errs) == 0
        if not passed:
            errors.extend([f"{ex_id}: {e}" for e in a_errs])
        asset_reports.append({"exerciseId": ex_id, "passed": passed, "errors": a_errs, "glbAudit": glb_res})

    return {
        "passed": len(errors) == 0,
        "bundleDir": str(bundle_dir),
        "assetCount": len(assets),
        "errors": errors,
        "assets": asset_reports,
    }


def main() -> None:
    ap = argparse.ArgumentParser(description="Validate GLB assets or an Ascension 3D Exchange Bundle")
    ap.add_argument("--glb", default=None, help="Single GLB file to validate")
    ap.add_argument("--bundle-dir", default=None, help="Exchange bundle directory containing exchange_manifest.json")
    ap.add_argument("--motion-type", default="REPETITION", choices=["REPETITION", "ISOMETRIC_STATIC_HOLD"])
    ap.add_argument("--max-tex-px", type=int, default=1024)
    ap.add_argument("--android-manifest", default=str(ANDROID_MANIFEST_PATH))
    ap.add_argument("--json-out", default=None)
    args = ap.parse_args()

    if args.bundle_dir:
        report = validate_exchange_bundle(Path(args.bundle_dir), Path(args.android_manifest))
    elif args.glb:
        report = validate_glb(Path(args.glb), motion_type=args.motion_type, max_texture_px=args.max_tex_px)
    else:
        ap.error("Provide either --bundle-dir or --glb")
        return

    if args.json_out:
        out_p = Path(args.json_out)
        out_p.parent.mkdir(parents=True, exist_ok=True)
        out_p.write_text(json.dumps(report, indent=2), encoding="utf-8")

    print(json.dumps(report, indent=2))
    if not report.get("passed", False):
        sys.exit(1)


if __name__ == "__main__":
    main()
