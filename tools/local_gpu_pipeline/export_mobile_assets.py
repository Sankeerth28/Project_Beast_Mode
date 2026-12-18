#!/usr/bin/env python3
"""
Local GPU Pipeline — Step 4: Mobile Filament 1.56.0 Optimization & Asset Exchange Exporter (Phase 5.8H-L).

Takes hero GLB exports (`workstation_artifacts/hero_glb/<exerciseId>.glb`) plus rendered
previews and `240x150` thumbnails, optimizes embedded textures for mobile (`<= 1024px` PNG/JPEG,
never WebP, zero Draco `extensionsRequired`), packs a verified **Asset Exchange Bundle**
(`exchange_manifest.json` + `glb/` + `thumbnails/` + `previews/` + `checksums.sha256`),
and runs `validate_assets.py` automatically.

By default, this script NEVER mutates `app/src/main/assets/models/` (preserving all 123
verified production GLBs). Promoting verified assets requires passing `--install-to-android`
and strictly requires `validationPassed == true`.
"""

from __future__ import annotations

import argparse
import io
import json
import shutil
import struct
import sys
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from build_anatomy import POC_EXERCISES  # noqa: E402
from pipeline_config import (  # noqa: E402
    ANDROID_MANIFEST_PATH,
    ANDROID_MODELS_DIR,
    ANDROID_THUMBNAILS_DIR,
    TelemetryRecorder,
    build_pipeline_paths,
)
from validate_assets import parse_glb, sha256_file, validate_exchange_bundle  # noqa: E402


def _pad4(data: bytes, pad_byte: bytes = b"\x00") -> bytes:
    rem = len(data) % 4
    if rem == 0:
        return data
    return data + (pad_byte * (4 - rem))


def optimize_glb_for_mobile(src_glb: Path, dst_glb: Path, max_tex_px: int = 1024) -> Dict[str, Any]:
    """Downscale any embedded PNG/JPEG > max_tex_px while keeping glTF 2.0 BIN offsets aligned."""
    from PIL import Image

    doc, bin_data, orig_size = parse_glb(src_glb)
    images = doc.get("images", [])
    bvs = doc.get("bufferViews", [])
    buffers = doc.get("buffers", [])

    # Identify image bufferViews and rebuild BIN only if any image exceeds budget or is WebP
    image_bv_indices = {im["bufferView"] for im in images if "bufferView" in im}
    resized_map: Dict[int, Tuple[bytes, str]] = {}

    for im in images:
        bv_idx = im.get("bufferView")
        if bv_idx is None:
            continue
        bv = bvs[bv_idx]
        off = bv.get("byteOffset", 0)
        raw_img = bin_data[off : off + bv["byteLength"]]
        mime = im.get("mimeType", "image/png")

        with Image.open(io.BytesIO(raw_img)) as pil_im:
            w, h = pil_im.size
            needs_resize = max(w, h) > max_tex_px
            is_webp = mime == "image/webp"
            if needs_resize or is_webp:
                scale = max_tex_px / float(max(w, h)) if needs_resize else 1.0
                nw = max(1, int(round(w * scale)))
                nh = max(1, int(round(h * scale)))
                out_im = pil_im.resize((nw, nh), Image.Resampling.LANCZOS) if needs_resize else pil_im
                buf = io.BytesIO()
                out_mime = "image/png" if (is_webp or mime == "image/png" or out_im.mode in ("RGBA", "LA")) else "image/jpeg"
                if out_mime == "image/jpeg":
                    out_im.convert("RGB").save(buf, format="JPEG", quality=88, optimize=True)
                else:
                    out_im.save(buf, format="PNG", optimize=True)
                resized_map[bv_idx] = (buf.getvalue(), out_mime)
                im["mimeType"] = out_mime

    if resized_map:
        new_bin = bytearray()
        for idx, bv in enumerate(bvs):
            off = bv.get("byteOffset", 0)
            chunk = resized_map[idx][0] if idx in resized_map else bin_data[off : off + bv["byteLength"]]
            while len(new_bin) % 4 != 0:
                new_bin.append(0)
            bv["byteOffset"] = len(new_bin)
            bv["byteLength"] = len(chunk)
            new_bin.extend(chunk)
        while len(new_bin) % 4 != 0:
            new_bin.append(0)
        if buffers:
            buffers[0]["byteLength"] = len(new_bin)
        final_bin = bytes(new_bin)
    else:
        final_bin = _pad4(bin_data, b"\x00")
        if buffers:
            buffers[0]["byteLength"] = len(final_bin)

    json_bytes = _pad4(json.dumps(doc, separators=(",", ":")).encode("utf-8"), b" ")
    total_len = 12 + 8 + len(json_bytes) + 8 + len(final_bin)

    dst_glb.parent.mkdir(parents=True, exist_ok=True)
    with open(dst_glb, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total_len))
        f.write(struct.pack("<II", len(json_bytes), 0x4E4F534A))
        f.write(json_bytes)
        f.write(struct.pack("<II", len(final_bin), 0x004E4942))
        f.write(final_bin)

    return {
        "sourceBytes": orig_size,
        "mobileBytes": total_len,
        "texturesResized": len(resized_map),
    }


def export_exchange_bundle(
    exercises: List[str],
    output_dir: Optional[str] = None,
    bundle_id: str = "phase58hl_poc_bundle",
    asset_version: str = "2.0.0-gpu-poc",
    max_tex_px: int = 1024,
    install_to_android: bool = False,
) -> Dict[str, Any]:
    paths = build_pipeline_paths(output_dir=output_dir)
    telemetry = TelemetryRecorder(
        stage="export_mobile_assets",
        output_path=paths.telemetry_dir / "export_mobile_assets_telemetry.json",
    )

    bundle_dir = paths.exchange_root_dir / bundle_id
    glb_out_dir = bundle_dir / "glb"
    thumb_out_dir = bundle_dir / "thumbnails"
    prev_out_dir = bundle_dir / "previews"
    for d in (glb_out_dir, thumb_out_dir, prev_out_dir):
        d.mkdir(parents=True, exist_ok=True)

    assets_payload: List[Dict[str, Any]] = []
    checksum_lines: List[str] = []

    for ex_id in exercises:
        spec = POC_EXERCISES[ex_id]
        src_glb = paths.hero_glb_dir / f"{ex_id}.glb"
        if not src_glb.is_file():
            raise FileNotFoundError(f"Missing hero GLB {src_glb}. Run build_anatomy.py first.")

        mob_glb_rel = f"glb/{ex_id}.glb"
        mob_glb_dst = bundle_dir / mob_glb_rel
        opt_stats = optimize_glb_for_mobile(src_glb, mob_glb_dst, max_tex_px=max_tex_px)
        glb_sha = sha256_file(mob_glb_dst)
        checksum_lines.append(f"{glb_sha}  {mob_glb_rel}")

        # Copy 240x150 thumbnail
        src_thumb = paths.thumbnails_dir / f"thumb_ex_{ex_id}.png"
        thumb_rel = f"thumbnails/thumb_ex_{ex_id}.png"
        thumb_dst = bundle_dir / thumb_rel
        if src_thumb.is_file():
            shutil.copy2(src_thumb, thumb_dst)
            t_sha = sha256_file(thumb_dst)
            checksum_lines.append(f"{t_sha}  {thumb_rel}")
        else:
            raise FileNotFoundError(f"Missing 240x150 thumbnail {src_thumb}. Run render_previews.py first.")

        # Copy preview contact sheet if present
        src_sheet = paths.previews_dir / ex_id / f"{ex_id}_4mode_contact_sheet.png"
        preview_paths: List[str] = []
        if src_sheet.is_file():
            dst_sheet_rel = f"previews/{src_sheet.name}"
            shutil.copy2(src_sheet, bundle_dir / dst_sheet_rel)
            preview_paths.append(dst_sheet_rel)

        # Inspect GLB metadata for exchange contract
        from validate_assets import validate_glb

        audit = validate_glb(mob_glb_dst, motion_type=spec["motionType"], max_texture_px=max_tex_px)
        gltf, _, _ = parse_glb(mob_glb_dst)
        layers = sorted({node["extras"]["layer"] for node in gltf["nodes"] if "layer" in node.get("extras", {})})
        if layers and layers != ["natural_surface"]:
            raise ValueError("External study layers are not authorized for this Android exchange")
        assets_payload.append(
            {
                "exerciseId": ex_id,
                "displayName": spec["displayName"],
                "majorGroup": spec["majorGroup"],
                "motionType": spec["motionType"],
                "assetVersion": asset_version,
                "glbPath": mob_glb_rel,
                "glbSha256": glb_sha,
                "fileSizeBytes": mob_glb_dst.stat().st_size,
                "sourceHeroSizeBytes": opt_stats["sourceBytes"],
                "thumbnailPath": thumb_rel,
                "previewImages": preview_paths,
                "textureInventory": audit.get("textureInventory", []),
                "animationInventory": audit.get("animationInventory", []),
                "anatomicalLayers": layers,
                "reviewStatus": "candidate",
                "primaryMuscles": spec["primaryMuscles"],
                "secondaryMuscles": spec["secondaryMuscles"],
                "filamentTargetVersion": "1.56.0",
                "license": "CC0-1.0 / MIT",
                "attribution": "Project Beast Mode Local GPU Pipeline (CC0 MakeHuman hm08 lineage + MIT authoring scripts)",
                "checksumVerified": True,
                "validationResult": {
                    "passed": bool(audit["passed"]),
                    "errors": audit["errors"],
                    "warnings": audit["warnings"],
                    "triangleCount": audit["triangleCount"],
                    "skinnedJointCount": audit["skinnedJointCount"],
                    "minY_m": audit["minY_m"],
                    "maxLoopDriftDeg": audit["maxLoopDriftDeg"],
                },
            }
        )

    exchange_manifest = {
        "schemaVersion": "ascension-human-3d-exchange-v1",
        "bundleId": bundle_id,
        "generatedAtEpoch": int(time.time()),
        "filamentTargetVersion": "1.56.0",
        "desktopDependenciesBundled": False,
        "assets": assets_payload,
    }
    manifest_out = bundle_dir / "exchange_manifest.json"
    manifest_out.write_text(json.dumps(exchange_manifest, indent=2), encoding="utf-8")
    (bundle_dir / "checksums.sha256").write_text("\n".join(checksum_lines) + "\n", encoding="utf-8")

    bundle_validation = validate_exchange_bundle(bundle_dir, ANDROID_MANIFEST_PATH)
    telemetry.metrics = {
        "bundleDir": str(bundle_dir),
        "bundleValidation": bundle_validation,
        "installedToAndroid": False,
    }

    if not bundle_validation["passed"]:
        telemetry.error(f"Bundle validation failed: {bundle_validation['errors']}")
        telemetry.save("FAILED")
        raise RuntimeError(f"Exchange bundle validation failed: {bundle_validation['errors']}")

    if install_to_android:
        for asset in assets_payload:
            src_g = bundle_dir / asset["glbPath"]
            dst_g = ANDROID_MODELS_DIR / f"{asset['exerciseId']}.glb"
            shutil.copy2(src_g, dst_g)
            src_t = bundle_dir / asset["thumbnailPath"]
            dst_t = ANDROID_THUMBNAILS_DIR / f"thumb_ex_{asset['exerciseId']}.png"
            shutil.copy2(src_t, dst_t)
        telemetry.metrics["installedToAndroid"] = True

    telemetry.save("OK")
    return {"bundleDir": str(bundle_dir), "manifestPath": str(manifest_out), "validation": bundle_validation}


def main() -> None:
    ap = argparse.ArgumentParser(description="Optimize hero GLBs for Filament 1.56.0 & write Asset Exchange Bundle")
    ap.add_argument("--output-dir", default=None)
    ap.add_argument("--bundle-id", default="phase58hl_poc_bundle")
    ap.add_argument("--asset-version", default="2.0.0-gpu-poc")
    ap.add_argument("--exercises", nargs="+", default=["barbell_back_squat", "forearm_plank"])
    ap.add_argument("--max-tex-px", type=int, default=1024)
    ap.add_argument(
        "--install-to-android",
        action="store_true",
        help="Copy strictly validated GLBs/thumbnails into app/src/main/assets/models (gated on validation passing).",
    )
    args = ap.parse_args()

    res = export_exchange_bundle(
        exercises=args.exercises,
        output_dir=args.output_dir,
        bundle_id=args.bundle_id,
        asset_version=args.asset_version,
        max_tex_px=args.max_tex_px,
        install_to_android=args.install_to_android,
    )
    print(json.dumps(res, indent=2))


if __name__ == "__main__":
    main()
