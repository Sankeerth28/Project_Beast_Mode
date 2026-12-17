#!/usr/bin/env python3
"""
Memory-Optimized Local CPU Runner for stabilityai/TripoSR (MIT License) — Stage C3.1 Proof-of-Sculpt.

100% Open-Source Dependency Stack (₹0 cost, zero nvdiffrast, zero CUDA):
  - stabilityai/TripoSR (MIT) + facebook/dino-vitb16 (Apache 2.0)
  - PyTorch CPU (BSD-3) with meta-device init + mmap zero-copy loading
  - PyMCubes (BSD-3) pure-CPU drop-in shim for torchmcubes
  - trimesh (MIT), einops (MIT), omegaconf (BSD-3), transformers (Apache 2.0), Pillow (HPND)
"""

import argparse
import collections
import gc
import json
import os
import sys
import tempfile
import time
import types

try:
    import resource
except ImportError:
    resource = None

import mcubes
import numpy as np
import torch
from PIL import Image


def _peak_rss_mb() -> float:
    if resource is not None:
        return resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024.0
    return 0.0


def install_cpu_shims() -> None:
    """Inject pure-CPU PyMCubes marching_cubes shim and optional unused module stubs."""
    shim = types.ModuleType("torchmcubes")

    def _marching_cubes(volume: torch.Tensor, isolevel: float = 0.0):
        vol_np = volume.detach().cpu().numpy().astype(np.float32, copy=False)
        # PyMCubes returns vertices in (axis0, axis1, axis2) = (x, y, z) order;
        # TripoSR isosurface.py flips [..., [2, 1, 0]] assuming torchmcubes (z, y, x).
        verts, faces = mcubes.marching_cubes(vol_np, float(isolevel))
        verts_zyx = np.ascontiguousarray(verts[:, [2, 1, 0]], dtype=np.float32)
        faces_i64 = np.ascontiguousarray(faces, dtype=np.int64)
        return torch.from_numpy(verts_zyx), torch.from_numpy(faces_i64)

    shim.marching_cubes = _marching_cubes
    sys.modules["torchmcubes"] = shim

    for optional_mod in ("rembg", "imageio"):
        if optional_mod not in sys.modules:
            sys.modules[optional_mod] = types.ModuleType(optional_mod)


def remove_white_studio_bg(img: Image.Image, white_thresh: int = 242) -> Image.Image:
    """Pure-NumPy border-connected flood fill white studio matting with anti-aliased de-fringing."""
    rgba = img.convert("RGBA")
    arr = np.array(rgba, dtype=np.uint8)
    rgb = arr[:, :, :3].astype(np.float32)
    h, w, _ = arr.shape

    min_c = rgb.min(axis=2)
    max_c = rgb.max(axis=2)
    sat = max_c - min_c
    is_near_white = (min_c >= white_thresh) & (sat <= 18)

    # BFS flood fill from image borders so bright metallic highlights inside the helmet stay opaque
    bg_mask = np.zeros((h, w), dtype=bool)
    q = collections.deque()
    for x in range(w):
        if is_near_white[0, x]:
            bg_mask[0, x] = True
            q.append((0, x))
        if is_near_white[h - 1, x] and not bg_mask[h - 1, x]:
            bg_mask[h - 1, x] = True
            q.append((h - 1, x))
    for y in range(1, h - 1):
        if is_near_white[y, 0] and not bg_mask[y, 0]:
            bg_mask[y, 0] = True
            q.append((y, 0))
        if is_near_white[y, w - 1] and not bg_mask[y, w - 1]:
            bg_mask[y, w - 1] = True
            q.append((y, w - 1))

    while q:
        cy, cx = q.popleft()
        for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
            if 0 <= ny < h and 0 <= nx < w and not bg_mask[ny, nx] and is_near_white[ny, nx]:
                bg_mask[ny, nx] = True
                q.append((ny, nx))

    # 2-pixel dilation of bg_mask to detect outer fringe without scipy
    dil1 = bg_mask.copy()
    dil1[1:, :] |= bg_mask[:-1, :]
    dil1[:-1, :] |= bg_mask[1:, :]
    dil1[:, 1:] |= bg_mask[:, :-1]
    dil1[:, :-1] |= bg_mask[:, 1:]
    dil2 = dil1.copy()
    dil2[1:, :] |= dil1[:-1, :]
    dil2[:-1, :] |= dil1[1:, :]
    dil2[:, 1:] |= dil1[:, :-1]
    dil2[:, :-1] |= dil1[:, 1:]

    alpha = np.ones((h, w), dtype=np.float32)
    alpha[bg_mask] = 0.0

    fringe = (~bg_mask) & dil2
    lum = (0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]) / 255.0
    fringe_alpha = np.clip((0.97 - lum) / 0.25, 0.0, 1.0)
    soft_fringe = fringe & (sat <= 28) & (lum >= 0.78)
    alpha[soft_fringe] = np.minimum(alpha[soft_fringe], fringe_alpha[soft_fringe])

    clean_rgb = rgb.copy()
    defringe = soft_fringe & (alpha > 0.05) & (alpha < 0.99)
    for c in range(3):
        clean_rgb[:, :, c][defringe] = np.clip(
            (rgb[:, :, c][defringe] - 255.0 * (1.0 - alpha[defringe])) / alpha[defringe],
            0.0,
            255.0,
        )

    out = np.zeros_like(arr)
    out[:, :, :3] = clean_rgb.astype(np.uint8)
    out[:, :, 3] = np.clip(alpha * 255.0, 0, 255).astype(np.uint8)
    return Image.fromarray(out, mode="RGBA")


def resize_and_center_foreground(rgba: Image.Image, ratio: float = 0.85, size: int = 512) -> Image.Image:
    """Crop to foreground bbox, center at target ratio, composite over 50% gray (TripoSR default)."""
    arr = np.array(rgba, dtype=np.uint8)
    ys, xs = np.where(arr[:, :, 3] > 20)
    if len(xs) == 0 or len(ys) == 0:
        raise ValueError("Foreground extraction produced an empty mask.")
    x0, x1 = int(xs.min()), int(xs.max()) + 1
    y0, y1 = int(ys.min()), int(ys.max()) + 1
    cropped = rgba.crop((x0, y0, x1, y1))

    cw, ch = cropped.size
    max_dim = max(cw, ch)
    canvas_dim = int(round(max_dim / ratio))
    canvas = Image.new("RGBA", (canvas_dim, canvas_dim), (0, 0, 0, 0))
    canvas.paste(cropped, ((canvas_dim - cw) // 2, (canvas_dim - ch) // 2), cropped)
    canvas = canvas.resize((size, size), Image.Resampling.LANCZOS)

    c_arr = np.array(canvas, dtype=np.float32) / 255.0
    rgb = c_arr[:, :, :3] * c_arr[:, :, 3:4] + (1.0 - c_arr[:, :, 3:4]) * 0.5
    return Image.fromarray(np.clip(rgb * 255.0, 0, 255).astype(np.uint8), mode="RGB")


def ensure_outward_normals(mesh) -> bool:
    """Verify outward-facing triangle winding; flip if inverted."""
    verts = np.asarray(mesh.vertices)
    faces = np.asarray(mesh.faces)
    if len(faces) == 0:
        return False
    center = verts.mean(axis=0)
    v0 = verts[faces[:, 0]]
    v1 = verts[faces[:, 1]]
    v2 = verts[faces[:, 2]]
    fn = np.cross(v1 - v0, v2 - v0)
    tri_centers = (v0 + v1 + v2) / 3.0
    dots = np.einsum("ij,ij->i", fn, tri_centers - center)
    if float(np.median(dots)) < 0.0:
        mesh.faces = faces[:, ::-1]
        return True
    return False


def main() -> None:
    work_root = os.environ.get("BEAST_WORK_DIR", os.path.join(tempfile.gettempdir(), "beast_mode_3d_work"))
    parser = argparse.ArgumentParser(description="Local GPU/CPU TripoSR (MIT) runner")
    parser.add_argument("--input", required=True, help="Path to clean isolated input image")
    parser.add_argument("--output-dir", required=True, help="Output directory")
    parser.add_argument("--name", default="helmet_triposr_raw", help="Output base filename")
    parser.add_argument(
        "--triposr-repo",
        default=os.environ.get("TRIPOSR_REPO_DIR", os.path.join(work_root, "TripoSR")),
        help="Path to cloned TripoSR repo",
    )
    parser.add_argument(
        "--model-dir",
        default=os.environ.get("TRIPOSR_WEIGHTS_DIR", os.path.join(work_root, "triposr_weights")),
        help="Local directory with config.yaml & model.ckpt",
    )
    parser.add_argument("--mc-resolution", type=int, default=192, help="Marching cubes resolution (192 or 256)")
    parser.add_argument("--threshold", type=float, default=25.0, help="Density threshold (default 25.0)")
    parser.add_argument("--chunk-size", type=int, default=8192, help="Decoder chunk size")
    parser.add_argument("--foreground-ratio", type=float, default=0.85, help="Foreground ratio")
    parser.add_argument("--threads", type=int, default=4, help="CPU threads")
    parser.add_argument("--device", choices=["auto", "cuda", "cpu"], default="auto", help="Execution device")
    args = parser.parse_args()

    t0 = time.time()
    os.makedirs(args.output_dir, exist_ok=True)
    torch.set_num_threads(args.threads)
    if args.device == "cuda":
        if not torch.cuda.is_available():
            raise RuntimeError("CUDA requested for TripoSR, but torch.cuda.is_available() is False.")
        exec_device = "cuda"
    elif args.device == "cpu":
        exec_device = "cpu"
    else:
        exec_device = "cuda" if torch.cuda.is_available() else "cpu"

    install_cpu_shims()
    sys.path.insert(0, args.triposr_repo)

    from huggingface_hub import hf_hub_download
    from omegaconf import OmegaConf
    from tsr.system import TSR

    print(f"[1/5] Preprocessing isolated image: {args.input}", flush=True)
    src_img = Image.open(args.input)
    rgba = remove_white_studio_bg(src_img)
    rgba_path = os.path.join(args.output_dir, f"{args.name}_rgba.png")
    rgba.save(rgba_path)

    prepped = resize_and_center_foreground(rgba, ratio=args.foreground_ratio, size=512)
    input_512_path = os.path.join(args.output_dir, f"{args.name}_input_512.png")
    prepped.save(input_512_path)
    print(f"      Saved 512px gray-bg TripoSR input -> {input_512_path}", flush=True)

    print("[2/5] Loading stabilityai/TripoSR (MIT) via meta-device + mmap zero-copy...", flush=True)
    t_load = time.time()
    if args.model_dir and os.path.isfile(os.path.join(args.model_dir, "model.ckpt")):
        config_path = os.path.join(args.model_dir, "config.yaml")
        weight_path = os.path.join(args.model_dir, "model.ckpt")
    else:
        config_path = hf_hub_download(repo_id="stabilityai/TripoSR", filename="config.yaml")
        weight_path = hf_hub_download(repo_id="stabilityai/TripoSR", filename="model.ckpt")

    cfg = OmegaConf.load(config_path)
    OmegaConf.resolve(cfg)

    # Zero-byte model instantiation on meta device avoids duplicating 1.68 GB in RAM
    with torch.device("meta"):
        model = TSR(cfg)

    ckpt = torch.load(weight_path, map_location="cpu", weights_only=True, mmap=True)
    missing, unexpected = model.load_state_dict(ckpt, strict=False, assign=True)
    del ckpt

    # Re-materialize non-persistent buffers (image_mean, image_std) on CPU
    model.image_tokenizer.register_buffer(
        "image_mean",
        torch.as_tensor([0.485, 0.456, 0.406], dtype=torch.float32).reshape(1, 1, 3, 1, 1),
        persistent=False,
    )
    model.image_tokenizer.register_buffer(
        "image_std",
        torch.as_tensor([0.229, 0.224, 0.225], dtype=torch.float32).reshape(1, 1, 3, 1, 1),
        persistent=False,
    )
    # Materialize any remaining meta buffers (if any) safely
    for name, buf in list(model.named_buffers()):
        if buf.is_meta:
            raise RuntimeError(f"Unexpected meta buffer after load: {name}")
    for name, p in list(model.named_parameters()):
        if p.is_meta:
            raise RuntimeError(f"Unexpected meta parameter after load: {name}")

    gc.collect()
    if exec_device == "cuda":
        model.to("cuda")
    model.renderer.set_chunk_size(args.chunk_size)
    model.eval()
    rss_load = _peak_rss_mb()
    print(f"      Model ready on {exec_device.upper()} in {time.time() - t_load:.1f}s (missing={len(missing)}, unexpected={len(unexpected)}, peak RSS {rss_load:.0f} MB)", flush=True)

    print(f"[3/5] Running TripoSR feed-forward triplane transformer on {exec_device.upper()}...", flush=True)
    t_inf = time.time()
    with torch.no_grad():
        scene_codes = model([prepped], device=exec_device)
    rss_inf = _peak_rss_mb()
    print(f"      Triplane scene code computed in {time.time() - t_inf:.1f}s (peak RSS {rss_inf:.0f} MB)", flush=True)

    # Release encoder & transformer backbone before marching cubes
    del model.image_tokenizer
    del model.backbone
    del model.tokenizer
    gc.collect()

    print(f"[4/5] Extracting mesh (mc_resolution={args.mc_resolution}, threshold={args.threshold})...", flush=True)
    t_mc = time.time()
    with torch.no_grad():
        meshes = model.extract_mesh(
            scene_codes,
            has_vertex_color=True,
            resolution=args.mc_resolution,
            threshold=args.threshold,
        )
    mesh = meshes[0]
    flipped = ensure_outward_normals(mesh)
    print(f"      Extracted mesh in {time.time() - t_mc:.1f}s (verts={len(mesh.vertices)}, faces={len(mesh.faces)}, flipped={flipped})", flush=True)

    print("[5/5] Exporting raw TripoSR OBJ & GLB with vertex colors...", flush=True)
    obj_path = os.path.join(args.output_dir, f"{args.name}.obj")
    glb_path = os.path.join(args.output_dir, f"{args.name}.glb")
    mesh.export(obj_path)
    mesh.export(glb_path)

    rss_mb = _peak_rss_mb()
    bounds = mesh.bounds.tolist()
    extents = mesh.extents.tolist()
    stats = {
        "model": "stabilityai/TripoSR",
        "model_license": "MIT",
        "backbone_encoder": "facebook/dino-vitb16",
        "backbone_license": "Apache-2.0",
        "isosurface_backend": "PyMCubes marching_cubes (BSD-3)",
        "device": exec_device,
        "input_image": args.input,
        "preprocessed_512": input_512_path,
        "mc_resolution": args.mc_resolution,
        "threshold": args.threshold,
        "vertices": int(len(mesh.vertices)),
        "faces": int(len(mesh.faces)),
        "is_watertight": bool(mesh.is_watertight),
        "winding_flipped": bool(flipped),
        "bounds_min": bounds[0],
        "bounds_max": bounds[1],
        "extents": extents,
        "obj_path": obj_path,
        "glb_path": glb_path,
        "obj_bytes": os.path.getsize(obj_path),
        "glb_bytes": os.path.getsize(glb_path),
        "elapsed_seconds": round(time.time() - t0, 2),
        "peak_rss_mb": round(rss_mb, 1),
    }
    stats_path = os.path.join(args.output_dir, f"{args.name}_stats.json")
    with open(stats_path, "w", encoding="utf-8") as f:
        json.dump(stats, f, indent=2)

    print("=== TRIPOSR RECONSTRUCTION COMPLETE ===", flush=True)
    print(json.dumps(stats, indent=2), flush=True)


if __name__ == "__main__":
    main()
