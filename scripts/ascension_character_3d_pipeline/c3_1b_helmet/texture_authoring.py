#!/usr/bin/env python3
"""
Stage C3.1B — Deterministic High-Resolution PBR Texture Authoring (Filament 1.56.0 PNG Compatible).

Generates crisp, non-AI-smeared, physically-based surface textures for:
  1. Horsehair Plume Hair-Cards (1024x1024 RGBA BaseColor+Alpha, Directional Strand Normal, ORM)
  2. Forged Obsidian Steel (1024x1024 Seamless Hammered Dimple Normal, Forged Roughness & Albedo Micro-Detail)
  3. Antique Bronze (1024x1024 Brushed Patina Normal/Roughness + Engraved Olympian Brow Scrollwork Normal/AO)

CRITICAL Blender Color-Management Note:
  `bpy.data.images.pixels` stores LINEAR floats even when `colorspace_settings.name == "sRGB"`.
  When saving PNG with `colorspace_settings.name == "sRGB"`, Blender converts linear -> sRGB.
  Therefore we convert authored sRGB albedo arrays to linear before `foreach_set` so the saved
  PNGs preserve exact target sRGB values without double-brightening!
"""

import math
import os
import bpy
import numpy as np


def _srgb_to_linear(c: np.ndarray) -> np.ndarray:
    c = np.clip(c, 0.0, 1.0)
    return np.where(c <= 0.04045, c / 12.92, np.power((c + 0.055) / 1.055, 2.4)).astype(np.float32)


def _save_image_rgba(arr_rgba: np.ndarray, path: str, colorspace: str = "sRGB", alpha: bool = False) -> str:
    h, w, c = arr_rgba.shape
    if c == 3:
        out = np.ones((h, w, 4), dtype=np.float32)
        out[:, :, :3] = np.clip(arr_rgba, 0.0, 1.0)
    else:
        out = np.clip(arr_rgba.astype(np.float32), 0.0, 1.0)

    if colorspace == "sRGB":
        out[:, :, :3] = _srgb_to_linear(out[:, :, :3])

    im = bpy.data.images.new(name=os.path.basename(path), width=w, height=h, alpha=alpha)
    im.colorspace_settings.name = colorspace
    im.pixels.foreach_set(out.ravel())
    im.filepath_raw = path
    im.file_format = "PNG"
    im.save()
    bpy.data.images.remove(im)
    return path


def _height_to_normal(height: np.ndarray, strength: float = 2.0) -> np.ndarray:
    """Convert periodic/smooth heightfield [H, W] -> OpenGL (+Y up) Tangent-Space Normal Map [H, W, 3]."""
    gx = (np.roll(height, -1, axis=1) - np.roll(height, 1, axis=1)) * 0.5 * strength
    gy = (np.roll(height, -1, axis=0) - np.roll(height, 1, axis=0)) * 0.5 * strength
    nx = -gx
    ny = -gy
    nz = np.ones_like(height)
    inv_len = 1.0 / np.maximum(1e-6, np.sqrt(nx * nx + ny * ny + nz * nz))
    return np.stack([nx * inv_len * 0.5 + 0.5, ny * inv_len * 0.5 + 0.5, nz * inv_len * 0.5 + 0.5], axis=2)


def _tileable_voronoi_hammered(size: int = 1024, n_cells: int = 24, seed: int = 42) -> np.ndarray:
    """Generate seamless tileable ball-peen hammered metal dimples (smooth round peen craters, zero cracked edges)."""
    rng = np.random.default_rng(seed)
    gx_pts = rng.uniform(0.18, 0.82, (n_cells, n_cells))
    gy_pts = rng.uniform(0.18, 0.82, (n_cells, n_cells))

    y = np.linspace(0.0, n_cells, size, endpoint=False, dtype=np.float32)
    x = np.linspace(0.0, n_cells, size, endpoint=False, dtype=np.float32)
    xx, yy = np.meshgrid(x, y)

    ix = np.floor(xx).astype(np.int32)
    iy = np.floor(yy).astype(np.int32)
    fx = xx - ix
    fy = yy - iy

    # Smooth quadratic/cosine spherical hammer indentations blended via smooth-min (zero harsh Voronoi seams!)
    height = np.ones((size, size), dtype=np.float32)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            nx_idx = (ix + dx) % n_cells
            ny_idx = (iy + dy) % n_cells
            px = dx + gx_pts[ny_idx, nx_idx] - fx
            py = dy + gy_pts[ny_idx, nx_idx] - fy
            r = np.sqrt(px * px + py * py)
            # Soft spherical hammer indent of radius ~0.68 cell
            t = np.clip(r / 0.68, 0.0, 1.0)
            # Smooth raised bowl: 0 at center, smoothly rising to 1.0 with zero slope at rim!
            dimple = 0.5 - 0.5 * np.cos(math.pi * t)
            # Smooth minimum blend so adjacent hammer blows overlap organically like real forged armor!
            height = np.minimum(height, dimple) + 0.12 * np.maximum(0.0, 0.25 - np.abs(height - dimple))

    return np.clip(height, 0.0, 1.0).astype(np.float32)


def _tileable_fbm(size: int = 1024, base_freq: int = 8, octaves: int = 4, seed: int = 7) -> np.ndarray:
    """Fast seamless periodic value-noise fBM via bilinear upsampling."""
    rng = np.random.default_rng(seed)
    out = np.zeros((size, size), dtype=np.float32)
    amp = 0.5
    norm = 0.0
    for o in range(octaves):
        freq = base_freq * (2 ** o)
        grid = rng.random((freq, freq), dtype=np.float32)
        u = np.linspace(0.0, freq, size, endpoint=False, dtype=np.float32)
        v = np.linspace(0.0, freq, size, endpoint=False, dtype=np.float32)
        x0 = np.floor(u).astype(np.int32)
        y0 = np.floor(v).astype(np.int32)
        x1 = (x0 + 1) % freq
        y1 = (y0 + 1) % freq
        tx = u - x0
        ty = v - y0
        tx = tx * tx * (3.0 - 2.0 * tx)
        ty = ty * ty * (3.0 - 2.0 * ty)
        val = (
            grid[np.ix_(y0, x0)] * (1 - ty)[:, None] * (1 - tx)[None, :]
            + grid[np.ix_(y0, x1)] * (1 - ty)[:, None] * tx[None, :]
            + grid[np.ix_(y1, x0)] * ty[:, None] * (1 - tx)[None, :]
            + grid[np.ix_(y1, x1)] * ty[:, None] * tx[None, :]
        )
        out += amp * val
        norm += amp
        amp *= 0.5
    return out / max(1e-6, norm)


def generate_obsidian_steel_textures(out_dir: str, size: int = 1024) -> dict:
    """Author forged dark obsidian steel hammered normal, micro-albedo, and roughness maps."""
    print("[TEX 1/3] Authoring Forged Obsidian Steel PBR textures...", flush=True)
    h_coarse = _tileable_voronoi_hammered(size, n_cells=26, seed=101)
    h_fine = _tileable_voronoi_hammered(size, n_cells=52, seed=202)
    fbm = _tileable_fbm(size, base_freq=10, octaves=4, seed=303)

    # Subtle authentic hand-peened hammered steel (not reptilian scales!)
    height = 0.58 * h_coarse + 0.24 * h_fine + 0.18 * fbm
    normal = _height_to_normal(height, strength=1.85)

    # Deep Forged Obsidian Charcoal Steel (#242830 .. #484E5A sRGB -> rich dark steel specular!)
    base_dark = np.array([34, 37, 44], dtype=np.float32) / 255.0
    base_light = np.array([72, 78, 88], dtype=np.float32) / 255.0
    tone = np.clip(0.18 + 0.58 * height + 0.24 * fbm, 0.0, 1.0)[..., None]
    albedo = base_dark * (1.0 - tone) + base_light * tone

    # Roughness: slightly matte in hammered dimples (0.50), satin steel sheen on forged crests (0.34)
    rough = np.clip(0.50 - 0.15 * h_coarse + 0.06 * (fbm - 0.5), 0.32, 0.56)
    metal = np.full((size, size), 0.84, dtype=np.float32)
    ao = np.clip(0.80 + 0.20 * height, 0.76, 1.0)
    orm = np.stack([ao, rough, metal], axis=2)

    return {
        "albedo": _save_image_rgba(albedo, os.path.join(out_dir, "obsidian_albedo.png"), "sRGB"),
        "normal": _save_image_rgba(normal, os.path.join(out_dir, "obsidian_normal.png"), "Non-Color"),
        "orm": _save_image_rgba(orm, os.path.join(out_dir, "obsidian_orm.png"), "Non-Color"),
    }


def generate_antique_bronze_textures(out_dir: str, size: int = 1024) -> dict:
    """Author brushed aged antique bronze + dedicated engraved Olympian scrollwork brow texture."""
    print("[TEX 2/3] Authoring Antique Bronze & Engraved Brow Filigree PBR textures...", flush=True)
    fbm_patina = _tileable_fbm(size, base_freq=8, octaves=4, seed=404)
    rng = np.random.default_rng(505)
    streak_row = rng.normal(0.0, 1.0, (size, 32)).astype(np.float32)
    u_idx = np.linspace(0, 32, size, endpoint=False)
    i0 = np.floor(u_idx).astype(np.int32)
    i1 = (i0 + 1) % 32
    t = (u_idx - i0)[None, :]
    streaks = streak_row[:, i0] * (1.0 - t) + streak_row[:, i1] * t
    streaks = (streaks - streaks.min()) / max(1e-6, streaks.max() - streaks.min())

    height = 0.55 * streaks + 0.45 * fbm_patina
    normal = _height_to_normal(height, strength=0.85)

    # Desaturated Aged Spartan Antique Bronze/Brass (less orange-copper, more museum champagne-olive bronze!)
    brz_patina = np.array([102, 85, 56], dtype=np.float32) / 255.0
    brz_satin = np.array([170, 146, 102], dtype=np.float32) / 255.0
    tone = np.clip(0.32 + 0.48 * fbm_patina + 0.20 * streaks, 0.0, 1.0)[..., None]
    albedo = brz_patina * (1.0 - tone) + brz_satin * tone

    fbm_micro = _tileable_fbm(size, base_freq=24, octaves=3, seed=606)
    rough = np.clip(0.38 - 0.14 * fbm_patina + 0.08 * (1.0 - streaks) + 0.07 * (fbm_micro - 0.5), 0.22, 0.52)
    metal = np.full((size, size), 0.88, dtype=np.float32)
    ao = np.clip(0.82 + 0.18 * fbm_patina, 0.78, 1.0)
    orm = np.stack([ao, rough, metal], axis=2)

    # Dedicated Engraved Olympian Filigree / Scrollwork Strip (for the brow-arch plates above eyes!)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u = xx / size
    v = yy / size

    border_rail = np.clip(1.0 - np.abs(v - 0.10) / 0.075, 0.0, 1.0) + np.clip(1.0 - np.abs(v - 0.90) / 0.075, 0.0, 1.0)
    border_rail = np.clip(border_rail, 0.0, 1.0)

    n_scrolls = 6.0
    phase = u * n_scrolls * 2.0 * math.pi
    vine_v = 0.50 + 0.17 * np.sin(phase)
    dist_vine = np.abs(v - vine_v)
    vine_relief = np.exp(-((dist_vine / 0.045) ** 2))

    curl_u = (u * n_scrolls) % 1.0
    c1_d = np.sqrt(((curl_u - 0.25) * 1.4) ** 2 + ((v - 0.36) * 2.4) ** 2)
    c2_d = np.sqrt(((curl_u - 0.75) * 1.4) ** 2 + ((v - 0.64) * 2.4) ** 2)
    curl_ring = np.exp(-(((c1_d - 0.24) / 0.055) ** 2)) + np.exp(-(((c2_d - 0.24) / 0.055) ** 2))
    interior_gate = np.clip((v - 0.16) / 0.05, 0.0, 1.0) * np.clip((0.84 - v) / 0.05, 0.0, 1.0)
    scroll_relief = np.clip(np.maximum(vine_relief, 0.85 * curl_ring) * interior_gate, 0.0, 1.0)

    filigree_h = np.clip(0.30 + 0.45 * border_rail + 0.45 * scroll_relief + 0.08 * height, 0.0, 1.0)
    filigree_norm = _height_to_normal(filigree_h, strength=5.0)
    recess_mask = interior_gate * (1.0 - scroll_relief)
    filigree_albedo = albedo * (1.0 - 0.50 * recess_mask[..., None]) + np.array([0.07, 0.06, 0.04], dtype=np.float32) * (0.20 * recess_mask[..., None])
    filigree_albedo = np.clip(filigree_albedo + 0.08 * np.maximum(border_rail, scroll_relief)[..., None], 0.0, 1.0)
    filigree_rough = np.clip(rough + 0.24 * recess_mask - 0.06 * np.maximum(border_rail, scroll_relief), 0.24, 0.68)
    filigree_ao = np.clip(1.0 - 0.46 * recess_mask, 0.48, 1.0)
    filigree_orm = np.stack([filigree_ao, filigree_rough, metal], axis=2)

    return {
        "albedo": _save_image_rgba(albedo, os.path.join(out_dir, "bronze_albedo.png"), "sRGB"),
        "normal": _save_image_rgba(normal, os.path.join(out_dir, "bronze_normal.png"), "Non-Color"),
        "orm": _save_image_rgba(orm, os.path.join(out_dir, "bronze_orm.png"), "Non-Color"),
        "filigree_albedo": _save_image_rgba(filigree_albedo, os.path.join(out_dir, "bronze_filigree_albedo.png"), "sRGB"),
        "filigree_normal": _save_image_rgba(filigree_norm, os.path.join(out_dir, "bronze_filigree_normal.png"), "Non-Color"),
        "filigree_orm": _save_image_rgba(filigree_orm, os.path.join(out_dir, "bronze_filigree_orm.png"), "Non-Color"),
    }


def generate_horsehair_card_textures(out_dir: str, size: int = 1024) -> dict:
    """
    Author mobile-optimized directional horsehair hair-card textures (Filament 1.56.0 alphaMode: MASK).
      - 420 razor-fine bristles in deep jet-obsidian charcoal with subtle warm-brown streak!
    """
    print("[TEX 3/3] Authoring Layered Horsehair Crest Strand & Alpha-Mask textures...", flush=True)
    rng = np.random.default_rng(707)

    v = np.linspace(0.0, 1.0, size, dtype=np.float32)[:, None]
    u = np.linspace(0.0, 1.0, size, dtype=np.float32)[None, :]

    n_strands = 460
    strand_u0 = np.linspace(0.0, 1.0, n_strands, endpoint=False) + rng.uniform(-0.0020, 0.0020, n_strands)
    strand_width = rng.uniform(0.0012, 0.0029, n_strands)
    # Organic clump-length variation so top crest tips break up naturally instead of forming a uniform ridge
    clump_env = 0.5 + 0.5 * np.sin(strand_u0 * 2.0 * math.pi * 19.0 + rng.uniform(-0.4, 0.4, n_strands))
    strand_len = np.clip(rng.uniform(0.80, 0.996, n_strands) - 0.045 * (1.0 - clump_env), 0.76, 0.998)
    strand_curve = rng.uniform(-0.011, 0.011, n_strands)
    strand_shade = rng.uniform(0.0, 1.0, n_strands)
    strand_warm = rng.uniform(0.0, 1.0, n_strands)

    density = np.zeros((size, size), dtype=np.float32)
    fiber_nx = np.zeros((size, size), dtype=np.float32)
    shade_acc = np.zeros((size, size), dtype=np.float32)
    warm_acc = np.zeros((size, size), dtype=np.float32)
    weight_acc = np.zeros((size, size), dtype=np.float32)

    u_1d = u[0]
    v_1d = v[:, 0]
    for idx in range(n_strands):
        center_u = strand_u0[idx] + strand_curve[idx] * (v_1d ** 1.6)
        l_max = strand_len[idx]
        t_tip = np.clip((l_max - v_1d) / 0.11, 0.0, 1.0)
        half_w = strand_width[idx] * (0.45 + 0.55 * np.sqrt(t_tip))

        u_min = max(0.0, float(center_u.min() - half_w.max() * 1.5))
        u_max = min(1.0, float(center_u.max() + half_w.max() * 1.5))
        c0 = max(0, int(u_min * size))
        c1 = min(size, int(math.ceil(u_max * size)) + 1)
        if c1 <= c0:
            continue

        du = u_1d[None, c0:c1] - center_u[:, None]
        hw = np.maximum(1e-5, half_w[:, None])
        norm_d = du / hw
        inside = (np.abs(norm_d) < 1.0) & (v_1d[:, None] <= l_max)
        if not np.any(inside):
            continue

        cyl = np.sqrt(np.maximum(0.0, 1.0 - np.minimum(1.0, norm_d * norm_d))) * t_tip[:, None]
        w_pix = np.where(inside, cyl, 0.0)
        density[:, c0:c1] = np.maximum(density[:, c0:c1], w_pix)
        fiber_nx[:, c0:c1] += np.where(inside, norm_d * w_pix, 0.0)
        shade_acc[:, c0:c1] += strand_shade[idx] * w_pix
        warm_acc[:, c0:c1] += strand_warm[idx] * w_pix
        weight_acc[:, c0:c1] += w_pix

    root_solid = np.clip((0.82 - v) / 0.14, 0.0, 1.0)
    micro_strand = 0.5 + 0.5 * np.sin(u * 2.0 * math.pi * 520.0 + 3.0 * np.sin(v * 8.0 + u * 25.0))
    clump_wave = 0.5 + 0.5 * np.sin(u * 2.0 * math.pi * 64.0 + 0.8 * np.sin(v * 6.0))

    alpha = np.clip(np.maximum(density * 1.45, root_solid * (0.88 + 0.12 * micro_strand)), 0.0, 1.0)
    edge_feather = np.clip(u / 0.015, 0.0, 1.0) * np.clip((1.0 - u) / 0.015, 0.0, 1.0)
    alpha = np.clip(alpha * (0.60 + 0.40 * edge_feather), 0.0, 1.0)

    avg_nx = fiber_nx / np.maximum(1e-4, weight_acc)
    micro_nx = np.cos(u * 2.0 * math.pi * 520.0 + 3.0 * np.sin(v * 8.0 + u * 25.0)) * 0.42
    nx_total = np.clip(0.72 * avg_nx + 0.35 * micro_nx + 0.15 * np.cos(u * 2.0 * math.pi * 64.0), -0.88, 0.88)
    ny_total = np.clip(0.08 * np.sin(v * 18.0 + u * 40.0), -0.25, 0.25)
    nz_total = np.sqrt(np.maximum(0.08, 1.0 - nx_total * nx_total - ny_total * ny_total))
    normal = np.stack([nx_total * 0.5 + 0.5, ny_total * 0.5 + 0.5, nz_total * 0.5 + 0.5], axis=2)

    avg_shade = shade_acc / np.maximum(1e-4, weight_acc)
    avg_warm = warm_acc / np.maximum(1e-4, weight_acc)
    root_ao = np.clip(0.30 + 0.70 * (v ** 0.55), 0.28, 1.0)
    tip_lighten = np.clip((v - 0.60) / 0.40, 0.0, 1.0) * 0.14

    # Rich Jet-Black Charcoal Horsehair (matches dark charcoal crest on helmet_approved_studio_3q.jpg!)
    dark_hair = np.array([11, 12, 14], dtype=np.float32) / 255.0
    mid_ash = np.array([32, 34, 38], dtype=np.float32) / 255.0
    warm_ash = np.array([52, 42, 32], dtype=np.float32) / 255.0

    strand_t = np.clip(0.28 * micro_strand + 0.44 * avg_shade + 0.20 * clump_wave + tip_lighten, 0.0, 1.0)[..., None]
    hair_col = dark_hair * (1.0 - strand_t) + mid_ash * strand_t
    warm_sel = np.clip((avg_warm - 0.68) / 0.32, 0.0, 1.0)[..., None] * 0.58
    hair_col = hair_col * (1.0 - warm_sel) + warm_ash * warm_sel
    hair_col = np.clip(hair_col * root_ao[..., None], 0.02, 0.25)

    rgba = np.concatenate([hair_col, alpha[..., None]], axis=2)

    ao_map = np.clip(root_ao * (0.78 + 0.22 * clump_wave), 0.28, 1.0)
    rough_map = np.clip(0.76 + 0.14 * (1.0 - avg_shade) - 0.05 * micro_strand, 0.66, 0.92)
    metal_map = np.full((size, size), 0.02, dtype=np.float32)
    orm = np.stack([ao_map, rough_map, metal_map], axis=2)

    return {
        "albedo_alpha": _save_image_rgba(rgba, os.path.join(out_dir, "horsehair_albedo_alpha.png"), "sRGB", alpha=True),
        "normal": _save_image_rgba(normal, os.path.join(out_dir, "horsehair_normal.png"), "Non-Color"),
        "orm": _save_image_rgba(orm, os.path.join(out_dir, "horsehair_orm.png"), "Non-Color"),
    }


def author_all_textures(out_dir: str, size: int = 1024) -> dict:
    os.makedirs(out_dir, exist_ok=True)
    return {
        "obsidian": generate_obsidian_steel_textures(out_dir, size=size),
        "bronze": generate_antique_bronze_textures(out_dir, size=size),
        "horsehair": generate_horsehair_card_textures(out_dir, size=size),
    }
