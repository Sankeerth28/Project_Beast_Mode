#!/usr/bin/env python3
"""
Project Beast Mode — Ascension 4.0 (Phase 7.1A)
Level 3 Warrior — Reconstructed Premium 3D Vertical Slice Generator & PBR Preview Renderer.

Replaces the featureless procedural mannequin for the Level 3 Warrior vertical slice with:
  1. Sculpted anatomical head (brow ridge, orbital sockets, eyes, nose bridge & nostrils,
     cheekbones, lips, square jaw, ears, layered close-cropped hair cap).
  2. Muscular athletic torso, shoulders, arms, articulated 5-finger clenched hands + thumbs,
     trousered legs, and laced leather armored boots grounded cleanly at Y = 0.0.
  3. Reference-faithful Level 3 Warrior layered antique bronze Greek-inspired armour
     matching `app/src/main/res/drawable-nodpi/img_warrior_warrior_1796558811456.jpg`:
       - 3-tier overlapping domed shoulder pauldrons with Greek-key meander band
       - Sculpted pectoral + 6-pack abdominal bronze muscle cuirass & collar trim
       - Dark stitched leather waist belt, brass buckle, hanging strap & pleated charcoal
         battle tunic skirt with antique-gold Greek-key hem border
       - Contoured forearm bronze gauntlets/vambraces with ridge & wrist cuff
       - Sculpted knee-cop & fluted shin bronze greaves
       - Carved multi-tier obsidian ceremonial sanctuary pedestal with bronze inlay
       - Modular crown, draped cloak & halo aura nodes preserved for rank evolution/cosmetics
  4. Real embedded glTF 2.0 PBR PNG textures (`baseColorTexture`, `normalTexture`,
     `metallicRoughnessTexture`, `occlusionTexture`) with clean `TEXCOORD_0` UVs and
     computed `TANGENT` frames (zero flat plastic materials).
  5. Full 21-joint smooth-skinned skeleton & all 9 upgraded living animation clips
     (25-keyframe smooth interpolation, grounded feet, natural breathing & weight shift).
  6. Real GLB-backed textured/normal-mapped PBR preview renders for visual review:
       - docs/previews/warrior_vertical_slice/warrior_v71a_turnaround_4view.png
       - docs/previews/warrior_vertical_slice/warrior_v71a_closeups_face_armour.png
       - docs/previews/warrior_vertical_slice/warrior_v71a_anim_idle_victory.png
       - docs/previews/warrior_vertical_slice/warrior_v71a_chamber_preview.png

Pure Python 3 stdlib (math, struct, zlib, json) — zero external dependencies required.
"""

from __future__ import annotations

import json
import math
import struct
import sys
import zlib
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple

ROOT = Path(__file__).resolve().parents[2]
PIPELINE_DIR = ROOT / "scripts" / "ascension_3d_pipeline"
sys.path.insert(0, str(PIPELINE_DIR))

from gltf_builder import (  # noqa: E402
    AnimTrackSpec,
    Quat,
    Vec3,
    mat4_from_trs,
    mat4_identity,
    mat4_invert_rigid,
    mat4_mul,
    mat4_transform_normal,
    mat4_transform_point,
    quat_from_euler_xyz,
    vec3_add,
    vec3_cross,
    vec3_dot,
    vec3_len,
    vec3_norm,
    vec3_scale,
    vec3_sub,
)
from anatomical_rig import (  # noqa: E402
    JOINT_BY_NAME,
    SKELETON_JOINTS,
    compute_inverse_bind_matrices,
    joint_local_offset,
)

OUT_MODELS_DIR = ROOT / "app" / "src" / "main" / "assets" / "models" / "characters"
OUT_PREVIEWS_DIR = ROOT / "docs" / "previews" / "warrior_vertical_slice"
OUT_GLB_PATH = OUT_MODELS_DIR / "warrior_rank3_vertical_slice.glb"

Vec2 = Tuple[float, float]
Vec4 = Tuple[float, float, float, float]


# ---------------------------------------------------------------------------
# Minimal Pure-Python PNG Encoder (RGB 8-bit)
# ---------------------------------------------------------------------------

def encode_png_rgb(width: int, height: int, rgb: bytes | bytearray) -> bytes:
    raw = bytearray()
    stride = width * 3
    for y in range(height):
        raw.append(0)  # filter type 0 (None)
        start = y * stride
        raw.extend(rgb[start : start + stride])

    def chunk(tag: bytes, payload: bytes) -> bytes:
        crc = zlib.crc32(tag + payload) & 0xFFFFFFFF
        return struct.pack(">I", len(payload)) + tag + payload + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=6)
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", idat)
        + chunk(b"IEND", b"")
    )


def clamp01(v: float) -> float:
    return 0.0 if v < 0.0 else (1.0 if v > 1.0 else v)


def smoothstep(edge0: float, edge1: float, x: float) -> float:
    if edge1 == edge0:
        return 0.0
    t = clamp01((x - edge0) / (edge1 - edge0))
    return t * t * (3.0 - 2.0 * t)


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def _hash2(ix: int, iy: int, seed: int = 0) -> float:
    n = (ix * 374761393 + iy * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFFFF) / float(0x1000000)


def value_noise2(x: float, y: float, seed: int = 0) -> float:
    ix = int(math.floor(x))
    iy = int(math.floor(y))
    fx = x - ix
    fy = y - iy
    ux = fx * fx * (3.0 - 2.0 * fx)
    uy = fy * fy * (3.0 - 2.0 * fy)
    a = _hash2(ix, iy, seed)
    b = _hash2(ix + 1, iy, seed)
    c = _hash2(ix, iy + 1, seed)
    d = _hash2(ix + 1, iy + 1, seed)
    return lerp(lerp(a, b, ux), lerp(c, d, ux), uy)


def fbm2(x: float, y: float, octaves: int = 4, seed: int = 0) -> float:
    val = 0.0
    amp = 0.5
    freq = 1.0
    norm = 0.0
    for i in range(octaves):
        val += amp * value_noise2(x * freq, y * freq, seed + i * 31)
        norm += amp
        amp *= 0.5
        freq *= 2.03
    return val / norm if norm > 0.0 else 0.5


def greek_key_pattern(u: float, v: float, repeats: int = 10) -> float:
    """Returns 1.0 on raised Greek-key meander lines, 0.0 on recessed background."""
    # Tile in [0, 1) x [0, 1)
    tx = (u * repeats) % 1.0
    ty = clamp01(v)
    gx = int(tx * 8.0) % 8
    gy = int(ty * 7.0)
    if gy > 6:
        gy = 6
    # Classic 8x7 meander motif
    grid = (
        "11111111",
        "00000000",
        "11111101",
        "10000101",
        "10110101",
        "10100101",
        "10111101",
    )
    return 1.0 if grid[gy][gx] == "1" else 0.0


def heightfield_to_normal_rgb(height: List[float], w: int, h: int, strength: float = 2.6) -> bytearray:
    out = bytearray(w * h * 3)
    for y in range(h):
        ym = (y - 1) % h
        yp = (y + 1) % h
        row = y * w
        row_m = ym * w
        row_p = yp * w
        for x in range(w):
            xm = (x - 1) % w
            xp = (x + 1) % w
            dx = (height[row + xp] - height[row + xm]) * strength
            dy = (height[row_p + x] - height[row_m + x]) * strength
            nx, ny, nz = -dx, -dy, 1.0
            inv = 1.0 / math.sqrt(nx * nx + ny * ny + nz * nz)
            nx *= inv
            ny *= inv
            nz *= inv
            o = (row + x) * 3
            out[o] = int(clamp01(nx * 0.5 + 0.5) * 255)
            out[o + 1] = int(clamp01(ny * 0.5 + 0.5) * 255)
            out[o + 2] = int(clamp01(nz * 0.5 + 0.5) * 255)
    return out


# ---------------------------------------------------------------------------
# Procedural High-Craft PBR Texture Generators (Embedded in GLB!)
# ---------------------------------------------------------------------------

@dataclass
class TextureSet:
    name: str
    width: int
    height: int
    albedo_rgb: bytearray
    normal_rgb: bytearray
    orm_rgb: bytearray  # R=AO, G=Roughness, B=Metallic (glTF 2.0 standard)
    albedo_png: bytes = b""
    normal_png: bytes = b""
    orm_png: bytes = b""

    def encode_pngs(self) -> None:
        self.albedo_png = encode_png_rgb(self.width, self.height, self.albedo_rgb)
        self.normal_png = encode_png_rgb(self.width, self.height, self.normal_rgb)
        self.orm_png = encode_png_rgb(self.width, self.height, self.orm_rgb)


def generate_face_skin_textures(size: int = 384) -> TextureSet:
    """
    UV-aligned warrior portrait face & head skin texture:
      u = 0.5 -> center of face (+Z)
      v = 0.0 -> top of cranium, v = 1.0 -> base of neck/jaw
    Includes realistic eyes, brows, nose shadow, lips, cheek warmth, and masculine jaw stubble.
    """
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)

    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            du = u - 0.5  # -0.5..0.5, 0 is center of nose
            adu = abs(du)

            # Warm athletic sun-tanned skin base with micro variation
            n_pore = fbm2(u * 42.0, v * 42.0, 3, seed=11)
            n_tone = fbm2(u * 9.0, v * 9.0, 3, seed=17)

            r = 0.67 + (n_tone - 0.5) * 0.055 + (n_pore - 0.5) * 0.025
            g = 0.47 + (n_tone - 0.5) * 0.045 + (n_pore - 0.5) * 0.020
            b = 0.36 + (n_tone - 0.5) * 0.038 + (n_pore - 0.5) * 0.018
            rough = 0.56 + (n_pore - 0.5) * 0.08
            ao = 0.96
            h_val = 0.5 + (n_pore - 0.5) * 0.04

            # Cheek & nose bridge warmth (subsurface scattering tint)
            cheek_d = math.hypot((adu - 0.095) / 0.068, (v - 0.59) / 0.068)
            if cheek_d < 1.0:
                cw = (1.0 - cheek_d) ** 2 * 0.065
                r += cw * 0.85
                g -= cw * 0.14
                b -= cw * 0.22

            # Natural athletic hairline & tapered sideburns (lowered forehead v ~ 0.32)
            hair_edge = 0.325 + 0.026 * math.cos(adu * 14.0) + 0.055 * smoothstep(0.11, 0.23, adu)
            back_hair = smoothstep(0.20, 0.28, adu) * smoothstep(0.84, 0.60, v)
            top_hair = smoothstep(hair_edge + 0.030, hair_edge - 0.015, v)
            sideburn = (
                smoothstep(0.140, 0.170, adu)
                * smoothstep(0.235, 0.190, adu)
                * smoothstep(0.35, 0.41, v)
                * smoothstep(0.68, 0.56, v)
            )
            hair_mask = max(top_hair, back_hair, sideburn * 0.88)
            if hair_mask > 0.01:
                strand = fbm2(u * 64.0, v * 16.0, 2, seed=29)
                hr = 0.085 + strand * 0.05
                hg = 0.065 + strand * 0.04
                hb = 0.055 + strand * 0.03
                r = lerp(r, hr, hair_mask)
                g = lerp(g, hg, hair_mask)
                b = lerp(b, hb, hair_mask)
                rough = lerp(rough, 0.74, hair_mask)
                h_val += hair_mask * (strand - 0.5) * 0.14

            # Masculine short beard / jaw stubble (lower cheeks, chin, upper lip)
            jaw_zone = (
                smoothstep(0.59, 0.67, v)
                * smoothstep(0.93, 0.79, v)
                * smoothstep(0.195, 0.110, adu)
            )
            mustache_zone = (
                smoothstep(0.630, 0.658, v)
                * smoothstep(0.712, 0.686, v)
                * smoothstep(0.075, 0.035, adu)
            )
            stubble_noise = value_noise2(u * 140.0, v * 140.0, seed=43)
            stubble = clamp01(max(jaw_zone * 0.78, mustache_zone * 0.86)) * (0.58 + 0.42 * stubble_noise)
            if stubble > 0.01:
                r = lerp(r, 0.17, stubble * 0.62)
                g = lerp(g, 0.125, stubble * 0.62)
                b = lerp(b, 0.10, stubble * 0.62)
                rough = lerp(rough, 0.72, stubble * 0.5)
                h_val += stubble * (stubble_noise - 0.5) * 0.08

            # Sculpted brow shadow & bold expressive dark warrior eyebrows
            brow_y = 0.440 - 0.015 * math.sin(clamp01((adu - 0.015) / 0.090) * math.pi)
            brow_x = smoothstep(0.012, 0.026, adu) * smoothstep(0.118, 0.090, adu)
            brow_band = smoothstep(0.022, 0.005, abs(v - brow_y)) * brow_x
            if brow_band > 0.01:
                b_hair = fbm2(u * 85.0, v * 28.0, 2, seed=53)
                bm = brow_band * (0.78 + 0.22 * b_hair)
                r = lerp(r, 0.09, bm)
                g = lerp(g, 0.07, bm)
                b = lerp(b, 0.055, bm)
                rough = lerp(rough, 0.72, bm)
                h_val += bm * 0.14

            # Orbital socket ambient occlusion shading
            eye_cx = 0.060
            eye_cy = 0.495
            orb_d = math.hypot((adu - eye_cx) / 0.048, (v - (eye_cy - 0.006)) / 0.038)
            if orb_d < 1.0:
                occ = (1.0 - orb_d) ** 1.6 * 0.26
                r *= (1.0 - occ)
                g *= (1.0 - occ * 1.04)
                b *= (1.0 - occ * 1.02)
                ao *= (1.0 - occ * 0.65)

            # Almond eye (sclera, dark espresso iris, pupil, lash line, specular glint)
            ex = (adu - eye_cx) / 0.030
            ey = (v - eye_cy) / 0.0155
            eye_oval = ex * ex + ey * ey
            if eye_oval < 1.05:
                # Upper eyelid crease & lash line
                if ey < -0.55 and eye_oval < 1.05:
                    r, g, b = 0.12, 0.09, 0.08
                    rough = 0.55
                elif eye_oval < 0.88:
                    # Sclera (slightly warm off-white, shaded at corners)
                    edge_sh = 1.0 - 0.22 * eye_oval
                    r, g, b = 0.86 * edge_sh, 0.84 * edge_sh, 0.82 * edge_sh
                    rough = 0.18
                    # Iris
                    ir_d = math.hypot((adu - eye_cx) / 0.0135, (v - eye_cy) / 0.0135)
                    if ir_d < 1.0:
                        limbal = smoothstep(0.75, 1.0, ir_d)
                        r = lerp(0.24, 0.08, limbal)
                        g = lerp(0.16, 0.06, limbal)
                        b = lerp(0.11, 0.05, limbal)
                        # Pupil
                        if ir_d < 0.45:
                            r, g, b = 0.04, 0.04, 0.05
                        # Crisp studio catchlight
                        glint = math.hypot((du - (eye_cx if du >= 0 else -eye_cx) - 0.004) / 0.0045, (v - (eye_cy - 0.004)) / 0.0045)
                        if glint < 1.0:
                            gw = (1.0 - glint) ** 2
                            r = lerp(r, 0.98, gw)
                            g = lerp(g, 0.96, gw)
                            b = lerp(b, 0.92, gw)
                    h_val += 0.08

            # Nose bridge highlight & nostril crevices
            nose_bridge = smoothstep(0.022, 0.003, adu) * smoothstep(0.46, 0.51, v) * smoothstep(0.625, 0.585, v)
            if nose_bridge > 0.01:
                r = min(0.95, r + nose_bridge * 0.065)
                g = min(0.85, g + nose_bridge * 0.050)
                b = min(0.75, b + nose_bridge * 0.040)
                rough = lerp(rough, 0.40, nose_bridge * 0.5)
                h_val += nose_bridge * 0.16
            nostril_d = math.hypot((adu - 0.016) / 0.009, (v - 0.620) / 0.007)
            if nostril_d < 1.0:
                nm = (1.0 - nostril_d) ** 1.5
                r *= (1.0 - 0.52 * nm)
                g *= (1.0 - 0.56 * nm)
                b *= (1.0 - 0.56 * nm)
                ao *= (1.0 - 0.55 * nm)
                h_val -= 0.18 * nm

            # Sculpted natural masculine lips & mouth line
            lip_w = 0.046
            lip_y = 0.708
            if adu < lip_w:
                lx = adu / lip_w
                # Upper & lower lip contour
                upper_h = 0.014 * (1.0 - lx * lx) * (0.85 + 0.15 * math.cos(lx * math.pi * 2.0))
                lower_h = 0.016 * (1.0 - lx * lx)
                dy_lip = v - lip_y
                if -upper_h <= dy_lip <= lower_h:
                    lip_fade = smoothstep(1.0, 0.72, lx)
                    r = lerp(r, 0.64, lip_fade * 0.72)
                    g = lerp(g, 0.39, lip_fade * 0.72)
                    b = lerp(b, 0.34, lip_fade * 0.72)
                    rough = lerp(rough, 0.38, lip_fade * 0.6)
                    h_val += 0.10 * lip_fade
                # Mouth parting line
                line_m = smoothstep(0.0042, 0.0008, abs(dy_lip)) * smoothstep(1.0, 0.82, lx)
                if line_m > 0.01:
                    r *= (1.0 - 0.46 * line_m)
                    g *= (1.0 - 0.50 * line_m)
                    b *= (1.0 - 0.50 * line_m)
                    h_val -= 0.16 * line_m

            # Under-chin / neck AO
            neck_ao = smoothstep(0.84, 0.94, v) * 0.24
            r *= (1.0 - neck_ao)
            g *= (1.0 - neck_ao)
            b *= (1.0 - neck_ao)
            ao *= (1.0 - neck_ao * 0.8)

            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(r) * 255)
            albedo[o + 1] = int(clamp01(g) * 255)
            albedo[o + 2] = int(clamp01(b) * 255)
            orm[o] = int(clamp01(ao) * 255)
            orm[o + 1] = int(clamp01(rough) * 255)
            orm[o + 2] = 0  # non-metallic skin
            height[idx] = clamp01(h_val)

    normal = heightfield_to_normal_rgb(height, w, h, strength=2.2)
    ts = TextureSet("face_skin", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


def generate_body_skin_textures(size: int = 192) -> TextureSet:
    """Athletic sun-tanned warm skin PBR textures for arms, hands, knuckles & neck."""
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)
    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            n1 = fbm2(u * 28.0, v * 28.0, 3, seed=61)
            n2 = fbm2(u * 8.0, v * 8.0, 2, seed=67)
            r = 0.65 + (n2 - 0.5) * 0.05 + (n1 - 0.5) * 0.025
            g = 0.45 + (n2 - 0.5) * 0.04 + (n1 - 0.5) * 0.020
            b = 0.34 + (n2 - 0.5) * 0.032 + (n1 - 0.5) * 0.018
            # Subtle bicep/tricep muscle contour shading
            shade = 0.90 + 0.10 * math.sin(v * math.pi)
            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(r * shade) * 255)
            albedo[o + 1] = int(clamp01(g * shade) * 255)
            albedo[o + 2] = int(clamp01(b * shade) * 255)
            orm[o] = int(clamp01(0.90 + 0.08 * n2) * 255)
            orm[o + 1] = int(clamp01(0.56 + (n1 - 0.5) * 0.09) * 255)
            orm[o + 2] = 0
            height[idx] = 0.5 + (n1 - 0.5) * 0.07
    normal = heightfield_to_normal_rgb(height, w, h, strength=2.0)
    ts = TextureSet("body_skin", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


def generate_hair_textures(size: int = 192) -> TextureSet:
    """Close-cropped dark espresso-charcoal warrior hair with directional strand normal map."""
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)
    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            strand = fbm2(u * 54.0, v * 14.0, 3, seed=73)
            clump = fbm2(u * 16.0, v * 6.0, 2, seed=79)
            r = 0.085 + strand * 0.055 + (clump - 0.5) * 0.025
            g = 0.065 + strand * 0.042 + (clump - 0.5) * 0.020
            b = 0.055 + strand * 0.032 + (clump - 0.5) * 0.016
            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(r) * 255)
            albedo[o + 1] = int(clamp01(g) * 255)
            albedo[o + 2] = int(clamp01(b) * 255)
            orm[o] = int(clamp01(0.78 + 0.20 * strand) * 255)
            orm[o + 1] = int(clamp01(0.72 - 0.12 * strand) * 255)
            orm[o + 2] = 0
            height[idx] = clamp01(0.35 + 0.45 * strand + 0.15 * clump)
    normal = heightfield_to_normal_rgb(height, w, h, strength=3.0)
    ts = TextureSet("hair", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


def generate_weathered_bronze_textures(size: int = 384, include_cuirass_sculpt: bool = False) -> TextureSet:
    """
    Weathered dark antique Greek bronze armour PBR atlas matching the Warrior portrait:
      - Hand-hammered dark bronze patina, battle micro-scratches, embossed Greek-key bands
      - Optional sculpted pectoral & 6-pack AO/relief ONLY for the cuirass texture set!
    """
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)

    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            hammer = fbm2(u * 22.0, v * 22.0, 4, seed=101)
            patina = fbm2(u * 7.5, v * 7.5, 3, seed=107)
            scratch = value_noise2(u * 80.0 + v * 25.0, v * 12.0, seed=113)
            scratch_mark = smoothstep(0.84, 0.95, scratch)

            # Deep weathered antique bronze matching Warrior portrait (gunmetal-bronze patina)
            br = lerp(0.35, 0.56, hammer)
            bg = lerp(0.26, 0.42, hammer)
            bb = lerp(0.14, 0.24, hammer)

            pat_w = smoothstep(0.40, 0.78, patina) * 0.45
            br = lerp(br, 0.16, pat_w)
            bg = lerp(bg, 0.13, pat_w)
            bb = lerp(bb, 0.09, pat_w)

            if scratch_mark > 0.01:
                br = lerp(br, 0.76, scratch_mark * 0.45)
                bg = lerp(bg, 0.62, scratch_mark * 0.45)
                bb = lerp(bb, 0.36, scratch_mark * 0.45)

            metal = lerp(0.88, 0.54, pat_w)
            rough = lerp(0.30, 0.56, pat_w) - scratch_mark * 0.10
            ao = 1.0 - pat_w * 0.45
            hv = 0.50 + (hammer - 0.5) * 0.14 - pat_w * 0.08 - scratch_mark * 0.06

            # Embossed anatomical Greek bronze cuirass crease/relief ONLY on cuirass texture!
            if include_cuirass_sculpt:
                du_c = abs(u - 0.5)
                if du_c < 0.24 and 0.18 < v < 0.82:
                    pec_curve = 0.575 - 0.045 * (du_c / 0.16) ** 2
                    under_pec = smoothstep(0.030, 0.004, abs(v - pec_curve)) * smoothstep(0.19, 0.02, du_c)
                    sternum = smoothstep(0.024, 0.003, du_c) * smoothstep(0.55, 0.62, v) * smoothstep(0.80, 0.72, v)
                    linea = smoothstep(0.018, 0.002, du_c) * smoothstep(0.20, 0.26, v) * smoothstep(0.57, 0.52, v)
                    ab_grooves = 0.0
                    for gy in (0.31, 0.415, 0.515):
                        ab_grooves = max(ab_grooves, smoothstep(0.016, 0.003, abs(v - gy)) * smoothstep(0.125, 0.02, du_c))
                    oblique_line = smoothstep(0.018, 0.003, abs(du_c - 0.115)) * smoothstep(0.22, 0.28, v) * smoothstep(0.56, 0.50, v)

                    groove = clamp01(max(under_pec * 0.95, sternum * 0.85, linea * 0.80, ab_grooves * 0.85, oblique_line * 0.65))
                    if groove > 0.01:
                        br *= (1.0 - 0.44 * groove)
                        bg *= (1.0 - 0.46 * groove)
                        bb *= (1.0 - 0.48 * groove)
                        ao *= (1.0 - 0.46 * groove)
                        rough = min(0.75, rough + 0.18 * groove)
                        hv -= 0.24 * groove

                    pec_dome = math.exp(-(((du_c - 0.088) / 0.055) ** 2 + ((v - 0.675) / 0.068) ** 2))
                    ab_crown = 0.0
                    for ay in (0.26, 0.36, 0.465):
                        ab_crown = max(ab_crown, math.exp(-(((du_c - 0.052) / 0.036) ** 2 + ((v - ay) / 0.032) ** 2)))
                    crown = clamp01(max(pec_dome, ab_crown * 0.85))
                    if crown > 0.01:
                        br = min(0.86, br + 0.12 * crown)
                        bg = min(0.70, bg + 0.10 * crown)
                        bb = min(0.40, bb + 0.05 * crown)
                        rough = max(0.22, rough - 0.10 * crown)
                        hv += 0.16 * crown

            # Embossed Greek-key meander band near bottom & top edges of plates
            in_band = 0.0
            bv = 0.0
            if 0.05 <= v <= 0.15:
                in_band = 1.0
                bv = (v - 0.05) / 0.10
            elif 0.85 <= v <= 0.95:
                in_band = 1.0
                bv = (v - 0.85) / 0.10

            if in_band > 0.5:
                gk = greek_key_pattern(u, bv, repeats=12)
                if gk > 0.5:
                    br = min(0.92, br * 1.18 + 0.06)
                    bg = min(0.78, bg * 1.18 + 0.05)
                    bb = min(0.44, bb * 1.14 + 0.02)
                    metal = 0.90
                    rough = 0.26
                    hv += 0.22
                else:
                    br *= 0.56
                    bg *= 0.54
                    bb *= 0.50
                    metal = 0.45
                    rough = 0.64
                    ao *= 0.68
                    hv -= 0.18

            # Raised border lips framing the bands
            if abs(v - 0.045) < 0.012 or abs(v - 0.158) < 0.012 or abs(v - 0.842) < 0.012 or abs(v - 0.955) < 0.012:
                br = min(0.88, br + 0.09)
                bg = min(0.74, bg + 0.07)
                bb = min(0.40, bb + 0.03)
                hv += 0.18
                rough = 0.26

            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(br) * 255)
            albedo[o + 1] = int(clamp01(bg) * 255)
            albedo[o + 2] = int(clamp01(bb) * 255)
            orm[o] = int(clamp01(ao) * 255)
            orm[o + 1] = int(clamp01(rough) * 255)
            orm[o + 2] = int(clamp01(metal) * 255)
            height[idx] = clamp01(hv)

    normal = heightfield_to_normal_rgb(height, w, h, strength=3.4)
    ts = TextureSet("cuirass_bronze" if include_cuirass_sculpt else "weathered_bronze", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


def generate_tunic_leather_textures(size: int = 256) -> TextureSet:
    """
    Charcoal woven battle tunic skirt & dark stitched leather texture:
      - Deep matte slate-charcoal woven fabric with vertical fold grain
      - Authentic antique-gold Greek-key hem border along v in [0.80..0.93]
    """
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)

    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            weave = 0.5 + 0.25 * math.sin(u * 260.0) * math.sin(v * 260.0)
            grain = fbm2(u * 18.0, v * 10.0, 3, seed=131)
            pleat = 0.5 + 0.5 * math.cos(u * math.pi * 24.0)

            r = 0.13 + grain * 0.045 + weave * 0.015 - (1.0 - pleat) * 0.03
            g = 0.15 + grain * 0.048 + weave * 0.015 - (1.0 - pleat) * 0.03
            b = 0.19 + grain * 0.055 + weave * 0.018 - (1.0 - pleat) * 0.035
            metal = 0.04
            rough = 0.84 - weave * 0.06
            ao = 0.76 + 0.22 * pleat
            hv = 0.5 + (pleat - 0.5) * 0.20 + (weave - 0.5) * 0.08

            # Antique gold Greek-key woven hem trim near skirt bottom
            if 0.80 <= v <= 0.93:
                bv = (v - 0.80) / 0.13
                gk = greek_key_pattern(u, bv, repeats=14)
                if gk > 0.5:
                    r, g, b = 0.66, 0.51, 0.24
                    metal = 0.62
                    rough = 0.42
                    hv += 0.16
                else:
                    r *= 0.72
                    g *= 0.72
                    b *= 0.74
                    ao *= 0.82

            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(r) * 255)
            albedo[o + 1] = int(clamp01(g) * 255)
            albedo[o + 2] = int(clamp01(b) * 255)
            orm[o] = int(clamp01(ao) * 255)
            orm[o + 1] = int(clamp01(rough) * 255)
            orm[o + 2] = int(clamp01(metal) * 255)
            height[idx] = clamp01(hv)

    normal = heightfield_to_normal_rgb(height, w, h, strength=2.8)
    ts = TextureSet("tunic_charcoal", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


def generate_leather_strap_textures(size: int = 192) -> TextureSet:
    """Worn dark brown stitched leather for belt, harness straps, and laced boots."""
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)

    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            pebble = fbm2(u * 36.0, v * 36.0, 3, seed=151)
            wear = fbm2(u * 9.0, v * 9.0, 2, seed=157)
            r = 0.26 + wear * 0.10 + (pebble - 0.5) * 0.04
            g = 0.17 + wear * 0.07 + (pebble - 0.5) * 0.03
            b = 0.11 + wear * 0.04 + (pebble - 0.5) * 0.02
            rough = 0.68 - wear * 0.12
            hv = 0.5 + (pebble - 0.5) * 0.14
            # Edge stitch lines
            if (0.10 < v < 0.16 or 0.84 < v < 0.90) and ((int(u * 40.0) % 2) == 0):
                r += 0.14
                g += 0.11
                b += 0.07
                hv += 0.16
            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(r) * 255)
            albedo[o + 1] = int(clamp01(g) * 255)
            albedo[o + 2] = int(clamp01(b) * 255)
            orm[o] = int(clamp01(0.86 + 0.12 * pebble) * 255)
            orm[o + 1] = int(clamp01(rough) * 255)
            orm[o + 2] = 10  # subtle leather sheen
            height[idx] = clamp01(hv)

    normal = heightfield_to_normal_rgb(height, w, h, strength=2.6)
    ts = TextureSet("leather_strap", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


def generate_obsidian_stone_textures(size: int = 256) -> TextureSet:
    """Carved obsidian ceremonial sanctuary pedestal stone with chiseled bevels & mineral veining."""
    w = h = size
    albedo = bytearray(w * h * 3)
    orm = bytearray(w * h * 3)
    height = [0.5] * (w * h)

    for y in range(h):
        v = y / (h - 1)
        for x in range(w):
            u = x / (w - 1)
            stone = fbm2(u * 14.0, v * 14.0, 4, seed=181)
            fine = fbm2(u * 44.0, v * 44.0, 2, seed=191)
            vein = abs(fbm2(u * 7.0 + stone * 0.8, v * 7.0, 3, seed=197) - 0.5)
            vein_line = smoothstep(0.06, 0.01, vein)

            r = 0.095 + stone * 0.055 + fine * 0.02 + vein_line * 0.08
            g = 0.105 + stone * 0.060 + fine * 0.02 + vein_line * 0.07
            b = 0.130 + stone * 0.070 + fine * 0.025 + vein_line * 0.04
            rough = 0.58 + (1.0 - stone) * 0.22 - vein_line * 0.18
            metal = 0.14 + vein_line * 0.25
            hv = 0.5 + (stone - 0.5) * 0.20 + (fine - 0.5) * 0.08

            # Carved ashlar stone block joints
            if abs((u * 8.0) % 1.0) < 0.035 or abs(v - 0.50) < 0.02:
                r *= 0.55
                g *= 0.55
                b *= 0.58
                hv -= 0.24
                rough = 0.82

            idx = y * w + x
            o = idx * 3
            albedo[o] = int(clamp01(r) * 255)
            albedo[o + 1] = int(clamp01(g) * 255)
            albedo[o + 2] = int(clamp01(b) * 255)
            orm[o] = int(clamp01(0.75 + 0.25 * stone) * 255)
            orm[o + 1] = int(clamp01(rough) * 255)
            orm[o + 2] = int(clamp01(metal) * 255)
            height[idx] = clamp01(hv)

    normal = heightfield_to_normal_rgb(height, w, h, strength=3.2)
    ts = TextureSet("obsidian_stone", w, h, albedo, normal, orm)
    ts.encode_pngs()
    return ts


# ---------------------------------------------------------------------------
# Textured glTF 2.0 Data Structures & Builder (UV + Tangent + Embedded PNGs)
# ---------------------------------------------------------------------------

@dataclass
class TexMaterialSpec:
    name: str
    base_color: Vec4 = (1.0, 1.0, 1.0, 1.0)
    metallic: float = 1.0
    roughness: float = 1.0
    emissive: Vec3 = (0.0, 0.0, 0.0)
    double_sided: bool = False
    texture_set: Optional[TextureSet] = None
    normal_scale: float = 1.0
    occlusion_strength: float = 0.85


@dataclass
class TexPrimitiveData:
    material_name: str
    positions: List[Vec3] = field(default_factory=list)
    normals: List[Vec3] = field(default_factory=list)
    uvs: List[Vec2] = field(default_factory=list)
    tangents: List[Vec4] = field(default_factory=list)
    indices: List[int] = field(default_factory=list)
    joints: Optional[List[Tuple[int, int, int, int]]] = None
    weights: Optional[List[Tuple[float, float, float, float]]] = None

    def triangle_count(self) -> int:
        return len(self.indices) // 3


def recompute_normals_and_tangents(prim: TexPrimitiveData) -> None:
    """Computes smooth vertex normals and glTF-compliant orthogonal VEC4 tangents."""
    n_verts = len(prim.positions)
    if n_verts == 0:
        return
    acc_n = [[0.0, 0.0, 0.0] for _ in range(n_verts)]
    acc_t = [[0.0, 0.0, 0.0] for _ in range(n_verts)]
    acc_b = [[0.0, 0.0, 0.0] for _ in range(n_verts)]

    for i in range(0, len(prim.indices), 3):
        i0, i1, i2 = prim.indices[i], prim.indices[i + 1], prim.indices[i + 2]
        p0, p1, p2 = prim.positions[i0], prim.positions[i1], prim.positions[i2]
        e1 = vec3_sub(p1, p0)
        e2 = vec3_sub(p2, p0)
        fn = vec3_cross(e1, e2)
        for idx in (i0, i1, i2):
            acc_n[idx][0] += fn[0]
            acc_n[idx][1] += fn[1]
            acc_n[idx][2] += fn[2]

        uv0, uv1, uv2 = prim.uvs[i0], prim.uvs[i1], prim.uvs[i2]
        du1, dv1 = uv1[0] - uv0[0], uv1[1] - uv0[1]
        du2, dv2 = uv2[0] - uv0[0], uv2[1] - uv0[1]
        denom = du1 * dv2 - du2 * dv1
        if abs(denom) > 1e-8:
            r = 1.0 / denom
            tx = (e1[0] * dv2 - e2[0] * dv1) * r
            ty = (e1[1] * dv2 - e2[1] * dv1) * r
            tz = (e1[2] * dv2 - e2[2] * dv1) * r
            bx = (e2[0] * du1 - e1[0] * du2) * r
            by = (e2[1] * du1 - e1[1] * du2) * r
            bz = (e2[2] * du1 - e1[2] * du2) * r
            for idx in (i0, i1, i2):
                acc_t[idx][0] += tx
                acc_t[idx][1] += ty
                acc_t[idx][2] += tz
                acc_b[idx][0] += bx
                acc_b[idx][1] += by
                acc_b[idx][2] += bz

    prim.normals = []
    prim.tangents = []
    for i in range(n_verts):
        n = vec3_norm((acc_n[i][0], acc_n[i][1], acc_n[i][2]))
        prim.normals.append(n)
        t = (acc_t[i][0], acc_t[i][1], acc_t[i][2])
        if vec3_len(t) < 1e-6:
            # Deterministic fallback tangent orthogonal to normal
            ref = (1.0, 0.0, 0.0) if abs(n[0]) < 0.85 else (0.0, 0.0, 1.0)
            t = vec3_norm(vec3_cross(ref, n))
            prim.tangents.append((t[0], t[1], t[2], 1.0))
        else:
            # Gram-Schmidt orthogonalize
            dot_nt = vec3_dot(n, t)
            to = vec3_norm((t[0] - n[0] * dot_nt, t[1] - n[1] * dot_nt, t[2] - n[2] * dot_nt))
            b = (acc_b[i][0], acc_b[i][1], acc_b[i][2])
            hand = -1.0 if vec3_dot(vec3_cross(n, to), b) < 0.0 else 1.0
            prim.tangents.append((to[0], to[1], to[2], hand))


@dataclass
class GltfNode:
    name: str
    translation: Vec3 = (0.0, 0.0, 0.0)
    rotation: Quat = (0.0, 0.0, 0.0, 1.0)
    scale: Vec3 = (1.0, 1.0, 1.0)
    mesh_index: Optional[int] = None
    skin_index: Optional[int] = None
    children: List[int] = field(default_factory=list)


class TexturedGltfBuilder:
    def __init__(self, generator: str) -> None:
        self.generator = generator
        self.materials: List[TexMaterialSpec] = []
        self.mat_idx: Dict[str, int] = {}
        self.meshes: List[Tuple[str, List[TexPrimitiveData]]] = []
        self.nodes: List[GltfNode] = []
        self.scene_roots: List[int] = []
        self.skins: List[Tuple[str, List[int], int, List[List[float]]]] = []
        self.animations: List[Tuple[str, List[AnimTrackSpec]]] = []

    def add_material(self, mat: TexMaterialSpec) -> int:
        if mat.name in self.mat_idx:
            return self.mat_idx[mat.name]
        idx = len(self.materials)
        self.materials.append(mat)
        self.mat_idx[mat.name] = idx
        return idx

    def add_mesh(self, name: str, prims: List[TexPrimitiveData]) -> int:
        idx = len(self.meshes)
        self.meshes.append((name, prims))
        return idx

    def add_node(self, node: GltfNode, is_root: bool = False) -> int:
        idx = len(self.nodes)
        self.nodes.append(node)
        if is_root:
            self.scene_roots.append(idx)
        return idx

    def add_skin(self, name: str, joints: List[int], skel: int, ibms: List[List[float]]) -> int:
        idx = len(self.skins)
        self.skins.append((name, joints, skel, ibms))
        return idx

    def add_animation(self, name: str, tracks: List[AnimTrackSpec]) -> int:
        idx = len(self.animations)
        self.animations.append((name, tracks))
        return idx

    def total_triangles(self) -> int:
        return sum(p.triangle_count() for _, prims in self.meshes for p in prims)

    def build_glb(self) -> bytes:
        bin_buf = bytearray()
        buffer_views: List[dict] = []
        accessors: List[dict] = []
        images: List[dict] = []
        textures: List[dict] = []
        samplers: List[dict] = [
            {
                "magFilter": 9729,  # LINEAR
                "minFilter": 9987,  # LINEAR_MIPMAP_LINEAR
                "wrapS": 10497,     # REPEAT
                "wrapT": 10497,     # REPEAT
            }
        ]

        def append_bv(raw: bytes, target: Optional[int] = None) -> int:
            while len(bin_buf) % 4 != 0:
                bin_buf.append(0)
            offset = len(bin_buf)
            bin_buf.extend(raw)
            bv: dict = {"buffer": 0, "byteOffset": offset, "byteLength": len(raw)}
            if target is not None:
                bv["target"] = target
            idx = len(buffer_views)
            buffer_views.append(bv)
            return idx

        def add_acc(
            raw: bytes,
            component_type: int,
            acc_type: str,
            count: int,
            target: Optional[int] = None,
            min_v: Optional[List[float]] = None,
            max_v: Optional[List[float]] = None,
        ) -> int:
            bv_idx = append_bv(raw, target)
            acc: dict = {
                "bufferView": bv_idx,
                "componentType": component_type,
                "count": count,
                "type": acc_type,
            }
            if min_v is not None:
                acc["min"] = min_v
            if max_v is not None:
                acc["max"] = max_v
            idx = len(accessors)
            accessors.append(acc)
            return idx

        # Deduplicate embedded TextureSets by name
        tex_cache: Dict[str, Tuple[int, int, int]] = {}

        def ensure_textures(ts: TextureSet) -> Tuple[int, int, int]:
            if ts.name in tex_cache:
                return tex_cache[ts.name]
            ids: List[int] = []
            for label, png_bytes in (
                ("albedo", ts.albedo_png),
                ("normal", ts.normal_png),
                ("orm", ts.orm_png),
            ):
                bv_idx = append_bv(png_bytes, target=None)
                img_idx = len(images)
                images.append({"bufferView": bv_idx, "mimeType": "image/png", "name": f"{ts.name}_{label}"})
                tex_idx = len(textures)
                textures.append({"sampler": 0, "source": img_idx, "name": f"{ts.name}_{label}_tex"})
                ids.append(tex_idx)
            triple = (ids[0], ids[1], ids[2])
            tex_cache[ts.name] = triple
            return triple

        gltf_materials: List[dict] = []
        for mat in self.materials:
            pbr: dict = {
                "baseColorFactor": list(mat.base_color),
                "metallicFactor": mat.metallic,
                "roughnessFactor": mat.roughness,
            }
            m_dict: dict = {"name": mat.name, "pbrMetallicRoughness": pbr}
            if mat.texture_set is not None:
                t_alb, t_nrm, t_orm = ensure_textures(mat.texture_set)
                pbr["baseColorTexture"] = {"index": t_alb}
                pbr["metallicRoughnessTexture"] = {"index": t_orm}
                m_dict["normalTexture"] = {"index": t_nrm, "scale": mat.normal_scale}
                m_dict["occlusionTexture"] = {"index": t_orm, "strength": mat.occlusion_strength}
            if any(c > 0.0 for c in mat.emissive):
                m_dict["emissiveFactor"] = list(mat.emissive)
            if mat.double_sided:
                m_dict["doubleSided"] = True
            gltf_materials.append(m_dict)

        gltf_meshes: List[dict] = []
        for m_name, prims in self.meshes:
            out_prims: List[dict] = []
            for p in prims:
                if not p.positions or not p.indices:
                    continue
                n_v = len(p.positions)
                xs = [v[0] for v in p.positions]
                ys = [v[1] for v in p.positions]
                zs = [v[2] for v in p.positions]
                pos_raw = struct.pack(f"<{n_v * 3}f", *[c for v in p.positions for c in v])
                nrm_raw = struct.pack(f"<{n_v * 3}f", *[c for v in p.normals for c in v])
                uv_raw = struct.pack(f"<{n_v * 2}f", *[c for v in p.uvs for c in v])
                tan_raw = struct.pack(f"<{n_v * 4}f", *[c for v in p.tangents for c in v])

                pos_acc = add_acc(
                    pos_raw, 5126, "VEC3", n_v, 34962,
                    [min(xs), min(ys), min(zs)], [max(xs), max(ys), max(zs)],
                )
                nrm_acc = add_acc(nrm_raw, 5126, "VEC3", n_v, 34962)
                uv_acc = add_acc(uv_raw, 5126, "VEC2", n_v, 34962)
                tan_acc = add_acc(tan_raw, 5126, "VEC4", n_v, 34962)

                attrs: dict = {
                    "POSITION": pos_acc,
                    "NORMAL": nrm_acc,
                    "TEXCOORD_0": uv_acc,
                    "TANGENT": tan_acc,
                }
                if p.joints is not None and p.weights is not None:
                    j_raw = struct.pack(f"<{n_v * 4}B", *[c for v in p.joints for c in v])
                    w_raw = struct.pack(f"<{n_v * 4}f", *[c for v in p.weights for c in v])
                    attrs["JOINTS_0"] = add_acc(j_raw, 5121, "VEC4", n_v, 34962)
                    attrs["WEIGHTS_0"] = add_acc(w_raw, 5126, "VEC4", n_v, 34962)

                max_idx = max(p.indices)
                if max_idx < 65536:
                    idx_raw = struct.pack(f"<{len(p.indices)}H", *p.indices)
                    idx_acc = add_acc(idx_raw, 5123, "SCALAR", len(p.indices), 34963)
                else:
                    idx_raw = struct.pack(f"<{len(p.indices)}I", *p.indices)
                    idx_acc = add_acc(idx_raw, 5125, "SCALAR", len(p.indices), 34963)

                out_prims.append(
                    {
                        "attributes": attrs,
                        "indices": idx_acc,
                        "material": self.mat_idx[p.material_name],
                    }
                )
            gltf_meshes.append({"name": m_name, "primitives": out_prims})

        gltf_nodes: List[dict] = []
        for n in self.nodes:
            nd: dict = {"name": n.name}
            if n.translation != (0.0, 0.0, 0.0):
                nd["translation"] = list(n.translation)
            if n.rotation != (0.0, 0.0, 0.0, 1.0):
                nd["rotation"] = list(n.rotation)
            if n.scale != (1.0, 1.0, 1.0):
                nd["scale"] = list(n.scale)
            if n.mesh_index is not None:
                nd["mesh"] = n.mesh_index
            if n.skin_index is not None:
                nd["skin"] = n.skin_index
            if n.children:
                nd["children"] = list(n.children)
            gltf_nodes.append(nd)

        gltf_skins: List[dict] = []
        for s_name, joints, skel, ibms in self.skins:
            flat = [v for m in ibms for v in m]
            ibm_raw = struct.pack(f"<{len(flat)}f", *flat)
            ibm_acc = add_acc(ibm_raw, 5126, "MAT4", len(ibms))
            gltf_skins.append(
                {
                    "name": s_name,
                    "joints": joints,
                    "skeleton": skel,
                    "inverseBindMatrices": ibm_acc,
                }
            )

        gltf_anims: List[dict] = []
        for a_name, tracks in self.animations:
            a_samplers: List[dict] = []
            a_channels: List[dict] = []
            for tr in tracks:
                t_raw = struct.pack(f"<{len(tr.times)}f", *tr.times)
                t_acc = add_acc(t_raw, 5126, "SCALAR", len(tr.times), None, [min(tr.times)], [max(tr.times)])
                if tr.path == "rotation":
                    v_raw = struct.pack(f"<{len(tr.values) * 4}f", *[c for q in tr.values for c in q])
                    v_acc = add_acc(v_raw, 5126, "VEC4", len(tr.values))
                else:
                    v_raw = struct.pack(f"<{len(tr.values) * 3}f", *[c for v in tr.values for c in v])
                    v_acc = add_acc(v_raw, 5126, "VEC3", len(tr.values))
                s_idx = len(a_samplers)
                a_samplers.append({"input": t_acc, "interpolation": "LINEAR", "output": v_acc})
                a_channels.append({"sampler": s_idx, "target": {"node": tr.node_index, "path": tr.path}})
            gltf_anims.append({"name": a_name, "samplers": a_samplers, "channels": a_channels})

        while len(bin_buf) % 4 != 0:
            bin_buf.append(0)

        doc: dict = {
            "asset": {"version": "2.0", "generator": self.generator},
            "scene": 0,
            "scenes": [{"name": "AscensionWarriorChamber", "nodes": self.scene_roots}],
            "nodes": gltf_nodes,
            "meshes": gltf_meshes,
            "materials": gltf_materials,
            "samplers": samplers,
            "images": images,
            "textures": textures,
            "skins": gltf_skins,
            "animations": gltf_anims,
            "accessors": accessors,
            "bufferViews": buffer_views,
            "buffers": [{"byteLength": len(bin_buf)}],
        }
        json_bytes = json.dumps(doc, separators=(",", ":")).encode("utf-8")
        while len(json_bytes) % 4 != 0:
            json_bytes += b" "

        total_len = 12 + 8 + len(json_bytes) + 8 + len(bin_buf)
        header = struct.pack("<III", 0x46546C67, 2, total_len)
        c_json = struct.pack("<II", len(json_bytes), 0x4E4F534A) + json_bytes
        c_bin = struct.pack("<II", len(bin_buf), 0x004E4942) + bytes(bin_buf)
        return header + c_json + c_bin


# ---------------------------------------------------------------------------
# High-Craft Sculpted Mesh Builders (With Clean UVs & Smooth Skinning)
# ---------------------------------------------------------------------------

def append_uv_loft(
    prim: TexPrimitiveData,
    rings: List[Tuple[Vec3, float, float, Optional[Tuple[int, int, int, int]], Optional[Tuple[float, float, float, float]], Optional[object]]],
    radial_segs: int = 28,
    cap_bottom: bool = True,
    cap_top: bool = True,
    u_scale: float = 1.0,
    v_range: Tuple[float, float] = (0.0, 1.0),
    u_offset: float = 0.0,
) -> None:
    """
    Lofts a smooth UV-mapped surface along `rings`.
    Each ring: (center_xyz, rx, rz, joints4_or_None, weights4_or_None, radius_mod_fn_or_None)
    radius_mod_fn(ang_rad) -> (dx_scale, dz_scale, local_dy) where ang = 0 is +Z (front!), +pi/2 is +X!
    NOTE: Using ang=0 at -Z or +Z cleanly aligns UV u=0.5 directly on front (+Z)!
    """
    n_rings = len(rings)
    if n_rings < 2:
        return
    skinned = prim.joints is not None
    base_v = len(prim.positions)
    cols = radial_segs + 1  # seam vertex duplicated for clean UV wrap!

    v0, v1 = v_range
    for r_idx, (center, rx, rz, j4, w4, mod_fn) in enumerate(rings):
        t_v = r_idx / (n_rings - 1)
        v_coord = lerp(v0, v1, t_v)
        cx, cy, cz = center
        for s in range(cols):
            u_frac = s / radial_segs
            # u_frac = 0.5 -> ang = pi -> front (+Z)! Back seam sits at u=0 / u=1 (-Z).
            ang = u_frac * 2.0 * math.pi  # 0 => -Z, pi/2 => -X, pi => +Z, 3pi/2 => +X
            sx_dir = -math.sin(ang)
            sz_dir = -math.cos(ang)
            rmx, rmz, dy = mod_fn(ang) if mod_fn is not None else (1.0, 1.0, 0.0)
            px = cx + rx * rmx * sx_dir
            py = cy + dy
            pz = cz + rz * rmz * sz_dir
            prim.positions.append((px, py, pz))
            prim.normals.append((0.0, 1.0, 0.0))
            prim.uvs.append(((u_frac * u_scale + u_offset) % 1.0 if u_scale == 1.0 and u_offset == 0.0 else u_frac * u_scale + u_offset, v_coord))
            if skinned:
                prim.joints.append(j4 or (0, 0, 0, 0))
                prim.weights.append(w4 or (1.0, 0.0, 0.0, 0.0))

    # Determine winding so normals point outward regardless of top-to-bottom or bottom-to-top ring order
    ascending_y = rings[-1][0][1] >= rings[0][0][1]
    for r in range(n_rings - 1):
        r0 = base_v + r * cols
        r1 = base_v + (r + 1) * cols
        for s in range(radial_segs):
            a, b, c, d = r0 + s, r0 + s + 1, r1 + s + 1, r1 + s
            if ascending_y:
                prim.indices.extend([a, b, c, a, c, d])
            else:
                prim.indices.extend([a, c, b, a, d, c])

    if cap_bottom:
        c0, _, _, j4, w4, _ = rings[0]
        ci = len(prim.positions)
        prim.positions.append((c0[0], c0[1] - 0.002 if ascending_y else c0[1] + 0.002, c0[2]))
        prim.normals.append((0.0, -1.0 if ascending_y else 1.0, 0.0))
        prim.uvs.append((0.5, v0))
        if skinned:
            prim.joints.append(j4 or (0, 0, 0, 0))
            prim.weights.append(w4 or (1.0, 0.0, 0.0, 0.0))
        for s in range(radial_segs):
            if ascending_y:
                prim.indices.extend([ci, base_v + s + 1, base_v + s])
            else:
                prim.indices.extend([ci, base_v + s, base_v + s + 1])

    if cap_top:
        ct, _, _, j4, w4, _ = rings[-1]
        ci = len(prim.positions)
        prim.positions.append((ct[0], ct[1] + 0.002 if ascending_y else ct[1] - 0.002, ct[2]))
        prim.normals.append((0.0, 1.0 if ascending_y else -1.0, 0.0))
        prim.uvs.append((0.5, v1))
        if skinned:
            prim.joints.append(j4 or (0, 0, 0, 0))
            prim.weights.append(w4 or (1.0, 0.0, 0.0, 0.0))
        rt = base_v + (n_rings - 1) * cols
        for s in range(radial_segs):
            if ascending_y:
                prim.indices.extend([ci, rt + s, rt + s + 1])
            else:
                prim.indices.extend([ci, rt + s + 1, rt + s])


def append_uv_ellipsoid(
    prim: TexPrimitiveData,
    center: Vec3,
    radii: Vec3,
    j4: Optional[Tuple[int, int, int, int]] = None,
    w4: Optional[Tuple[float, float, float, float]] = None,
    stacks: int = 14,
    slices: int = 20,
    rot_euler: Vec3 = (0.0, 0.0, 0.0),
) -> None:
    cx, cy, cz = center
    rx, ry, rz = radii
    q = quat_from_euler_xyz(*rot_euler) if rot_euler != (0.0, 0.0, 0.0) else (0.0, 0.0, 0.0, 1.0)
    m = mat4_from_trs((0.0, 0.0, 0.0), q)
    skinned = prim.joints is not None
    base_v = len(prim.positions)
    cols = slices + 1
    for st in range(stacks + 1):
        phi = math.pi * st / stacks  # 0 (top) .. pi (bottom)
        sp, cp = math.sin(phi), math.cos(phi)
        v = st / stacks
        for sl in range(cols):
            u = sl / slices
            ang = u * 2.0 * math.pi
            lx = rx * sp * (-math.sin(ang))
            ly = ry * cp
            lz = rz * sp * (-math.cos(ang))
            px, py, pz = mat4_transform_point(m, (lx, ly, lz))
            prim.positions.append((cx + px, cy + py, cz + pz))
            prim.normals.append(vec3_norm((px / max(1e-4, rx), py / max(1e-4, ry), pz / max(1e-4, rz))))
            prim.uvs.append((u, v))
            if skinned:
                prim.joints.append(j4 or (0, 0, 0, 0))
                prim.weights.append(w4 or (1.0, 0.0, 0.0, 0.0))
    for st in range(stacks):
        for sl in range(slices):
            a = base_v + st * cols + sl
            b = a + 1
            c = a + cols + 1
            d = a + cols
            prim.indices.extend([a, c, b, a, d, c])


def append_curved_armor_shell(
    prim: TexPrimitiveData,
    u_segs: int,
    v_segs: int,
    eval_fn,
    thickness: float = 0.008,
    uv_u_range: Tuple[float, float] = (0.0, 1.0),
    uv_v_range: Tuple[float, float] = (0.0, 1.0),
) -> None:
    """
    Creates a solid double-walled curved bronze armour plate (outer surface + inner wall +
    beveled perimeter rim) so every pauldron lame, gauntlet, greave, and cuirass has real thickness.
    eval_fn(u, v) -> (px, py, pz, nx, ny, nz) where u,v in [0..1].
    """
    outer_pts: List[List[Vec3]] = []
    inner_pts: List[List[Vec3]] = []
    for iv in range(v_segs + 1):
        v = iv / v_segs
        row_o: List[Vec3] = []
        row_i: List[Vec3] = []
        for iu in range(u_segs + 1):
            u = iu / u_segs
            px, py, pz, nx, ny, nz = eval_fn(u, v)
            nn = vec3_norm((nx, ny, nz))
            row_o.append((px, py, pz))
            row_i.append((px - nn[0] * thickness, py - nn[1] * thickness, pz - nn[2] * thickness))
        outer_pts.append(row_o)
        inner_pts.append(row_i)

    cols = u_segs + 1
    # Outer shell
    base_o = len(prim.positions)
    for iv in range(v_segs + 1):
        vv = lerp(uv_v_range[0], uv_v_range[1], iv / v_segs)
        for iu in range(cols):
            uu = lerp(uv_u_range[0], uv_u_range[1], iu / u_segs)
            prim.positions.append(outer_pts[iv][iu])
            prim.normals.append((0.0, 1.0, 0.0))
            prim.uvs.append((uu, vv))
    for iv in range(v_segs):
        for iu in range(u_segs):
            a = base_o + iv * cols + iu
            b = a + 1
            c = a + cols + 1
            d = a + cols
            prim.indices.extend([a, c, b, a, d, c])

    # Inner shell (reversed winding)
    base_i = len(prim.positions)
    for iv in range(v_segs + 1):
        vv = lerp(uv_v_range[0], uv_v_range[1], iv / v_segs)
        for iu in range(cols):
            uu = lerp(uv_u_range[0], uv_u_range[1], iu / u_segs)
            prim.positions.append(inner_pts[iv][iu])
            prim.normals.append((0.0, -1.0, 0.0))
            prim.uvs.append((uu, vv))
    for iv in range(v_segs):
        for iu in range(u_segs):
            a = base_i + iv * cols + iu
            b = a + 1
            c = a + cols + 1
            d = a + cols
            prim.indices.extend([a, b, c, a, c, d])

    # Stitch 4 rim edges for watertight metal thickness
    def stitch_edge(o_list: List[int], i_list: List[int], flip: bool) -> None:
        for k in range(len(o_list) - 1):
            a, b = o_list[k], o_list[k + 1]
            c, d = i_list[k + 1], i_list[k]
            if not flip:
                prim.indices.extend([a, b, c, a, c, d])
            else:
                prim.indices.extend([a, c, b, a, d, c])

    stitch_edge([base_o + iu for iu in range(cols)], [base_i + iu for iu in range(cols)], flip=False)
    stitch_edge(
        [base_o + v_segs * cols + iu for iu in range(cols)],
        [base_i + v_segs * cols + iu for iu in range(cols)],
        flip=True,
    )
    stitch_edge(
        [base_o + iv * cols for iv in range(v_segs + 1)],
        [base_i + iv * cols for iv in range(v_segs + 1)],
        flip=True,
    )
    stitch_edge(
        [base_o + iv * cols + u_segs for iv in range(v_segs + 1)],
        [base_i + iv * cols + u_segs for iv in range(v_segs + 1)],
        flip=False,
    )


def append_uv_torus(
    prim: TexPrimitiveData,
    center: Vec3,
    major_r: float,
    minor_r: float,
    major_segs: int = 36,
    minor_segs: int = 12,
    plane: str = "xz",
) -> None:
    cx, cy, cz = center
    base_v = len(prim.positions)
    cols = minor_segs + 1
    for i in range(major_segs + 1):
        u = i / major_segs
        theta = u * 2.0 * math.pi
        ct, st = math.cos(theta), math.sin(theta)
        for j in range(cols):
            v = j / minor_segs
            phi = v * 2.0 * math.pi
            cp, sp = math.cos(phi), math.sin(phi)
            r = major_r + minor_r * cp
            if plane == "xy":
                px, py, pz = cx + r * ct, cy + r * st, cz + minor_r * sp
                nx, ny, nz = cp * ct, cp * st, sp
            else:
                px, py, pz = cx + r * ct, cy + minor_r * sp, cz + r * st
                nx, ny, nz = cp * ct, sp, cp * st
            prim.positions.append((px, py, pz))
            prim.normals.append(vec3_norm((nx, ny, nz)))
            prim.uvs.append((u * 4.0, v))
    for i in range(major_segs):
        for j in range(minor_segs):
            a = base_v + i * cols + j
            b = base_v + (i + 1) * cols + j
            c = b + 1
            d = a + 1
            prim.indices.extend([a, b, c, a, c, d])


# ---------------------------------------------------------------------------
# Sculpted Level 3 Warrior Base Character (Head, Face, Hair, Hands, Boots)
# ---------------------------------------------------------------------------

def build_warrior_sculpted_head(face_prim: TexPrimitiveData, hair_prim: TexPrimitiveData) -> None:
    """
    Sculpts a realistic masculine warrior head matching the portrait:
      - Cranium, temples, brow ridge, recessed orbital sockets, protruding nose bridge & tip,
        zygomatic cheekbones, sculpted upper/lower lips, strong square jaw & chin, ears,
        and separate close-cropped dark hair cap.
    Skinned cleanly to head (4) & neck (3).
    """
    j_head = (4, 3, 0, 0)
    w_head = (1.0, 0.0, 0.0, 0.0)

    # Head center ~ (0, 1.665, 0.015), top ~ 1.795, chin ~ 1.538, neck junction ~ 1.495
    head_y_min = 1.500
    head_y_max = 1.795
    n_stacks = 26
    n_slices = 36

    base_v = len(face_prim.positions)
    cols = n_slices + 1
    for st in range(n_stacks + 1):
        v = st / n_stacks  # 0.0 = crown top, 1.0 = lower neck/jaw
        # Map v to elevation angle & anatomical cross-section
        y = lerp(head_y_max, head_y_min, v)

        # Base cranial-facial profile rx, rz, front_z_shift
        if v < 0.06:
            t = v / 0.06
            rx = 0.012 + 0.056 * math.sin(t * math.pi * 0.5)
            rz = 0.012 + 0.068 * math.sin(t * math.pi * 0.5)
            cz = 0.004
        elif v < 0.36:
            # Forehead & cranium
            t = (v - 0.06) / 0.30
            rx = lerp(0.068, 0.088, math.sin(t * math.pi * 0.65))
            rz = lerp(0.080, 0.102, math.sin(t * math.pi * 0.65))
            cz = lerp(0.004, 0.010, t)
        elif v < 0.72:
            # Brow -> eyes -> cheekbones -> mouth
            t = (v - 0.36) / 0.36
            rx = lerp(0.088, 0.074, t ** 1.2)
            rz = lerp(0.102, 0.094, t)
            cz = lerp(0.010, 0.018, t)
        elif v < 0.86:
            # Strong masculine jaw & chin taper
            t = (v - 0.72) / 0.14
            rx = lerp(0.074, 0.050, smoothstep(0.0, 1.0, t))
            rz = lerp(0.094, 0.068, smoothstep(0.0, 1.0, t))
            cz = lerp(0.018, 0.012, t)
        else:
            # Neck transition
            t = (v - 0.86) / 0.14
            rx = lerp(0.056, 0.062, t)
            rz = lerp(0.060, 0.064, t)
            cz = lerp(0.004, -0.002, t)

        neck_blend = smoothstep(0.76, 0.96, v)
        j4 = (4, 3, 2, 0)
        w4 = (1.0 - neck_blend, neck_blend * 0.85, neck_blend * 0.15, 0.0)

        for sl in range(cols):
            u = sl / n_slices  # u = 0.5 is dead front (+Z)!
            ang = u * 2.0 * math.pi
            sx = -math.sin(ang)  # -1..1
            sz = -math.cos(ang)  # +1 at u=0.5 (front), -1 at u=0/1 (back)
            du = u - 0.5
            adu = abs(du)

            # Base point
            px = rx * sx
            pz = cz + rz * sz
            py = y

            # --- Sculpted Facial Anatomy Displacement (Front hemisphere sz > 0) ---
            if sz > 0.0 and 0.25 < v < 0.90:
                # 1. Brow ridge protrusion (v ~ 0.43..0.47)
                brow = math.exp(-((v - 0.445) / 0.032) ** 2) * smoothstep(0.16, 0.03, adu)
                pz += 0.0085 * brow

                # 2. Recessed eye sockets (v ~ 0.495, adu ~ 0.060)
                sock = math.exp(-(((adu - 0.060) / 0.036) ** 2 + ((v - 0.495) / 0.030) ** 2))
                pz -= 0.0095 * sock

                # 3. Sculpted Nose bridge, tip & alae (v ~ 0.47..0.625, adu < 0.035)
                nose_len = smoothstep(0.455, 0.515, v) * smoothstep(0.640, 0.605, v)
                nose_w = math.exp(-(adu / 0.019) ** 2)
                nose_profile = 0.009 + 0.014 * smoothstep(0.48, 0.60, v)
                pz += nose_len * nose_w * nose_profile
                # Nostril wings
                alae = math.exp(-(((adu - 0.022) / 0.011) ** 2 + ((v - 0.608) / 0.016) ** 2))
                pz += 0.007 * alae

                # 4. Zygomatic cheekbones (v ~ 0.56..0.62, adu ~ 0.11)
                cheek = math.exp(-(((adu - 0.105) / 0.045) ** 2 + ((v - 0.585) / 0.042) ** 2))
                px += (0.006 if sx > 0 else -0.006) * cheek
                pz += 0.005 * cheek

                # 5. Upper & lower sculpted lips (v ~ 0.708)
                lip_u = math.exp(-(((v - 0.698) / 0.011) ** 2 + (adu / 0.042) ** 2))
                lip_l = math.exp(-(((v - 0.718) / 0.012) ** 2 + (adu / 0.038) ** 2))
                mouth_cleft = math.exp(-(((v - 0.708) / 0.004) ** 2 + (adu / 0.042) ** 2))
                pz += 0.0065 * lip_u + 0.0072 * lip_l - 0.0038 * mouth_cleft

                # 6. Strong square warrior chin & mandibular jaw angle
                chin = math.exp(-(((v - 0.805) / 0.038) ** 2 + (adu / 0.045) ** 2))
                pz += 0.011 * chin
                jaw_corner = math.exp(-(((v - 0.760) / 0.048) ** 2 + ((adu - 0.155) / 0.045) ** 2))
                px += (0.0085 if sx > 0 else -0.0085) * jaw_corner

            # Occipital back-of-skull contour (sz < -0.2)
            if sz < -0.2 and 0.15 < v < 0.70:
                occ = math.exp(-((v - 0.42) / 0.18) ** 2)
                pz -= 0.009 * occ * (-sz)

            face_prim.positions.append((px, py, pz))
            face_prim.normals.append((0.0, 1.0, 0.0))
            face_prim.uvs.append((u, v))
            face_prim.joints.append(j4)
            face_prim.weights.append(w4)

    for st in range(n_stacks):
        for sl in range(n_slices):
            a = base_v + st * cols + sl
            b = a + 1
            c = a + cols + 1
            d = a + cols
            face_prim.indices.extend([a, c, b, a, d, c])

    # Sculpted Left & Right Ears (skinned to head)
    for side in (-1.0, 1.0):
        append_uv_ellipsoid(
            face_prim,
            center=(side * 0.088, 1.635, -0.004),
            radii=(0.014, 0.030, 0.020),
            j4=j_head,
            w4=w_head,
            stacks=8,
            slices=12,
            rot_euler=(6.0, side * -18.0, side * 12.0),
        )

    # Sculpted Close-Cropped Athletic Warrior Hair Cap (rounded crew-cut hugging cranium smoothly!)
    h_stacks = 14
    h_slices = 32
    h_base = len(hair_prim.positions)
    h_cols = h_slices + 1
    for st in range(h_stacks + 1):
        tv = st / h_stacks
        for sl in range(h_slices + 1):
            u = sl / h_slices
            ang = u * 2.0 * math.pi
            sx = -math.sin(ang)
            sz = -math.cos(ang)
            adu = abs(u - 0.5)

            # Natural low athletic buzz-cut hairline across forehead (0.315) & tapered back (0.64)
            max_v = 0.315 + 0.022 * math.cos(adu * 10.0) if sz > 0.20 else lerp(0.35, 0.64, clamp01((-sz + 0.20) / 1.20))
            v = lerp(0.008, max_v, tv)
            # Tight buzz-cut silhouette hugging exact skull curvature (+3.5mm) — zero puffy beanie!
            if v < 0.06:
                t = v / 0.06
                rx = (0.012 + 0.056 * math.sin(t * math.pi * 0.5)) + 0.0032
                rz = (0.012 + 0.068 * math.sin(t * math.pi * 0.5)) + 0.0036
                cz = 0.004
            elif v < 0.36:
                t = (v - 0.06) / 0.30
                rx = lerp(0.068, 0.088, math.sin(t * math.pi * 0.65)) + 0.0038
                rz = lerp(0.080, 0.102, math.sin(t * math.pi * 0.65)) + 0.0042
                cz = lerp(0.004, 0.010, t)
            else:
                t = (v - 0.36) / 0.36
                rx = lerp(0.088, 0.074, t ** 1.2) + 0.0034
                rz = lerp(0.102, 0.094, t) + 0.0038
                cz = lerp(0.010, 0.018, t)

            y = lerp(head_y_max + 0.0035, head_y_min, v)
            px = rx * sx
            py = y
            pz = cz + rz * sz
            hair_prim.positions.append((px, py, pz))
            hair_prim.normals.append((0.0, 1.0, 0.0))
            hair_prim.uvs.append((u * 2.0, tv))
            hair_prim.joints.append(j_head)
            hair_prim.weights.append(w_head)

    for st in range(h_stacks):
        for sl in range(h_slices):
            a = h_base + st * h_cols + sl
            b = a + 1
            c = a + h_cols + 1
            d = a + h_cols
            hair_prim.indices.extend([a, c, b, a, d, c])


def build_articulated_fist(
    skin_prim: TexPrimitiveData,
    side: float,  # -1 = left, +1 = right
) -> None:
    """
    Sculpts an anatomical clenched 5-finger warrior fist (palm, knuckle ridge, 4 curled fingers,
    and opposing thumb) skinned to wrist_l (8) or wrist_r (12).
    """
    w_idx = 8 if side < 0 else 12
    e_idx = 7 if side < 0 else 11
    wx, wy, wz = SKELETON_JOINTS[w_idx].world_pos
    j4 = (w_idx, e_idx, 0, 0)
    w4 = (0.94, 0.06, 0.0, 0.0)

    # Palm core
    append_uv_ellipsoid(
        skin_prim,
        center=(wx + side * 0.004, wy - 0.044, wz + 0.006),
        radii=(0.032, 0.046, 0.026),
        j4=j4,
        w4=w4,
        stacks=10,
        slices=14,
        rot_euler=(4.0, 0.0, side * -6.0),
    )
    # 4 distinct curled fingers (index, middle, ring, pinky) along Z axis
    finger_specs = [
        (0.025, 0.0115, 0.028),   # index
        (0.009, 0.0120, 0.030),   # middle
        (-0.008, 0.0112, 0.028),  # ring
        (-0.023, 0.0098, 0.024),  # pinky
    ]
    for fz_off, f_rad, f_len in finger_specs:
        # Proximal phalanx curling inward toward thigh
        append_uv_ellipsoid(
            skin_prim,
            center=(wx + side * 0.010, wy - 0.088, wz + 0.008 + fz_off),
            radii=(f_rad * 1.15, f_len * 0.72, f_rad * 0.95),
            j4=j4,
            w4=w4,
            stacks=7,
            slices=10,
            rot_euler=(0.0, 0.0, side * 24.0),
        )
        # Middle/distal curled tip tucked inward
        append_uv_ellipsoid(
            skin_prim,
            center=(wx - side * 0.010, wy - 0.098, wz + 0.008 + fz_off),
            radii=(f_rad * 1.10, f_rad * 1.25, f_rad * 0.92),
            j4=j4,
            w4=w4,
            stacks=6,
            slices=10,
        )
    # Opposing curled thumb across front of index/middle knuckles
    append_uv_ellipsoid(
        skin_prim,
        center=(wx - side * 0.012, wy - 0.064, wz + 0.036),
        radii=(0.013, 0.024, 0.013),
        j4=j4,
        w4=w4,
        stacks=7,
        slices=10,
        rot_euler=(38.0, side * -22.0, side * 18.0),
    )
    append_uv_ellipsoid(
        skin_prim,
        center=(wx - side * 0.004, wy - 0.082, wz + 0.028),
        radii=(0.012, 0.017, 0.011),
        j4=j4,
        w4=w4,
        stacks=6,
        slices=10,
        rot_euler=(70.0, 0.0, side * -12.0),
    )


def build_warrior_base_body() -> List[TexPrimitiveData]:
    """
    Constructs the high-craft smooth-skinned warrior base mesh:
      - `mat_warrior_face_skin` (sculpted head & ears)
      - `mat_warrior_hair` (layered close-cropped hair cap)
      - `mat_warrior_body_skin` (neck, athletic upper torso under-layer, muscular arms, 5-finger fists)
      - `mat_warrior_tunic` (fitted dark charcoal battle trousers & under-tunic)
      - `mat_warrior_leather` (laced leather armored boots grounded at Y = 0.0)
    """
    face_prim = TexPrimitiveData("mat_warrior_face_skin", joints=[], weights=[])
    hair_prim = TexPrimitiveData("mat_warrior_hair", joints=[], weights=[])
    skin_prim = TexPrimitiveData("mat_warrior_body_skin", joints=[], weights=[])
    tunic_prim = TexPrimitiveData("mat_warrior_tunic", joints=[], weights=[])
    boot_prim = TexPrimitiveData("mat_warrior_leather", joints=[], weights=[])

    # 1. Sculpted Head & Hair
    build_warrior_sculpted_head(face_prim, hair_prim)

    # 2. Muscular Neck & Trapezius Bridge
    neck_rings = [
        ((0.0, 1.38, -0.005), 0.155, 0.105, (2, 3, 0, 0), (0.85, 0.15, 0.0, 0.0), None),
        ((0.0, 1.43, -0.003), 0.105, 0.082, (3, 2, 0, 0), (0.60, 0.40, 0.0, 0.0), None),
        ((0.0, 1.47, 0.000), 0.068, 0.068, (3, 4, 0, 0), (0.80, 0.20, 0.0, 0.0), None),
        ((0.0, 1.52, 0.004), 0.060, 0.062, (3, 4, 0, 0), (0.40, 0.60, 0.0, 0.0), None),
    ]
    append_uv_loft(skin_prim, neck_rings, radial_segs=26, cap_bottom=True, cap_top=True)

    # 3. Athletic Upper Torso under-shell (charcoal sleeveless athletic tunic under cuirass)
    def torso_mod(ang: float) -> Tuple[float, float, float]:
        # ang = pi -> front (+Z), ang = 0 -> back (-Z)
        front = -math.cos(ang)
        lat = abs(math.sin(ang))
        pec = 0.08 * max(0.0, front) * (lat ** 1.2)
        cleft = -0.05 * math.exp(-((front - 1.0) / 0.18) ** 2) if front > 0.7 else 0.0
        spine = -0.06 * math.exp(-((front + 1.0) / 0.22) ** 2) if front < -0.7 else 0.0
        return 1.0 + 0.04 * lat, 1.0 + pec + cleft + spine, 0.0

    torso_rings = [
        ((0.0, 0.90, 0.00), 0.176, 0.124, (0, 1, 0, 0), (0.95, 0.05, 0.0, 0.0), None),
        ((0.0, 0.99, 0.00), 0.168, 0.118, (0, 1, 0, 0), (0.60, 0.40, 0.0, 0.0), None),
        ((0.0, 1.09, 0.00), 0.162, 0.114, (1, 0, 2, 0), (0.75, 0.15, 0.10, 0.0), None),
        ((0.0, 1.20, 0.01), 0.182, 0.126, (1, 2, 0, 0), (0.45, 0.55, 0.0, 0.0), torso_mod),
        ((0.0, 1.31, 0.015), 0.212, 0.142, (2, 1, 0, 0), (0.85, 0.15, 0.0, 0.0), torso_mod),
        ((0.0, 1.40, 0.005), 0.224, 0.130, (2, 3, 0, 0), (0.90, 0.10, 0.0, 0.0), torso_mod),
        ((0.0, 1.45, -0.002), 0.138, 0.092, (2, 3, 0, 0), (0.65, 0.35, 0.0, 0.0), None),
    ]
    append_uv_loft(tunic_prim, torso_rings, radial_segs=32, cap_bottom=True, cap_top=True, v_range=(0.05, 0.72))

    # 4. Muscular Arms (Deltoid -> Bicep/Tricep -> Elbow -> Forearm -> Wrist -> 5-Finger Fist)
    for side in (-1.0, 1.0):
        sh_i = 6 if side < 0 else 10
        el_i = 7 if side < 0 else 11
        wr_i = 8 if side < 0 else 12
        cl_i = 5 if side < 0 else 9

        # Deltoid cap (muscular heroic warrior shoulders)
        sh_pos = SKELETON_JOINTS[sh_i].world_pos
        append_uv_ellipsoid(
            skin_prim,
            center=(sh_pos[0] + side * 0.012, sh_pos[1] - 0.005, sh_pos[2]),
            radii=(0.075, 0.078, 0.072),
            j4=(sh_i, cl_i, 2, 0),
            w4=(0.75, 0.18, 0.07, 0.0),
            stacks=12,
            slices=18,
        )

        # Muscular Arm tube from shoulder down to wrist (heroic bicep/tricep fullness)
        el_pos = SKELETON_JOINTS[el_i].world_pos
        wr_pos = SKELETON_JOINTS[wr_i].world_pos

        def arm_mod(ang: float) -> Tuple[float, float, float]:
            front = -math.cos(ang)
            return 1.0, 1.0 + 0.11 * max(0.0, front) + 0.08 * max(0.0, -front), 0.0

        arm_rings = [
            ((sh_pos[0] + side * 0.014, sh_pos[1] - 0.025, sh_pos[2]), 0.068, 0.068, (sh_i, cl_i, 0, 0), (0.85, 0.15, 0.0, 0.0), None),
            ((lerp(sh_pos[0], el_pos[0], 0.35) + side * 0.010, lerp(sh_pos[1], el_pos[1], 0.35), sh_pos[2] + 0.004), 0.065, 0.069, (sh_i, el_i, 0, 0), (0.90, 0.10, 0.0, 0.0), arm_mod),
            ((lerp(sh_pos[0], el_pos[0], 0.70) + side * 0.006, lerp(sh_pos[1], el_pos[1], 0.70), el_pos[2] + 0.002), 0.058, 0.062, (sh_i, el_i, 0, 0), (0.72, 0.28, 0.0, 0.0), arm_mod),
            ((el_pos[0] + side * 0.003, el_pos[1], el_pos[2]), 0.050, 0.052, (el_i, sh_i, 0, 0), (0.65, 0.35, 0.0, 0.0), None),
            ((lerp(el_pos[0], wr_pos[0], 0.30), lerp(el_pos[1], wr_pos[1], 0.30), lerp(el_pos[2], wr_pos[2], 0.30) + 0.004), 0.052, 0.054, (el_i, wr_i, 0, 0), (0.85, 0.15, 0.0, 0.0), None),
            ((lerp(el_pos[0], wr_pos[0], 0.72), lerp(el_pos[1], wr_pos[1], 0.72), lerp(el_pos[2], wr_pos[2], 0.72)), 0.041, 0.040, (el_i, wr_i, 0, 0), (0.45, 0.55, 0.0, 0.0), None),
            ((wr_pos[0], wr_pos[1], wr_pos[2]), 0.036, 0.032, (wr_i, el_i, 0, 0), (0.85, 0.15, 0.0, 0.0), None),
        ]
        append_uv_loft(skin_prim, arm_rings, radial_segs=22, cap_bottom=True, cap_top=True)

        # Articulated 5-finger clenched warrior fist
        build_articulated_fist(skin_prim, side)

    # 5. Athletic Legs (Dark Charcoal Fitted Trousers) + Armored Laced Leather Boots (grounded at Y = 0.0!)
    for side in (-1.0, 1.0):
        hp_i = 13 if side < 0 else 17
        kn_i = 14 if side < 0 else 18
        an_i = 15 if side < 0 else 19
        ft_i = 16 if side < 0 else 20

        hp = SKELETON_JOINTS[hp_i].world_pos
        kn = SKELETON_JOINTS[kn_i].world_pos
        an = SKELETON_JOINTS[an_i].world_pos

        def leg_mod(ang: float) -> Tuple[float, float, float]:
            front = -math.cos(ang)
            return 1.0, 1.0 + 0.08 * max(0.0, front) + 0.05 * max(0.0, -front), 0.0

        # Thigh & knee in dark charcoal trousers
        thigh_rings = [
            ((hp[0], hp[1] + 0.02, hp[2]), 0.096, 0.100, (hp_i, 0, 0, 0), (0.72, 0.28, 0.0, 0.0), None),
            ((lerp(hp[0], kn[0], 0.35), lerp(hp[1], kn[1], 0.35), 0.008), 0.092, 0.098, (hp_i, kn_i, 0, 0), (0.90, 0.10, 0.0, 0.0), leg_mod),
            ((lerp(hp[0], kn[0], 0.72), lerp(hp[1], kn[1], 0.72), 0.008), 0.076, 0.080, (hp_i, kn_i, 0, 0), (0.65, 0.35, 0.0, 0.0), leg_mod),
            ((kn[0], kn[1], kn[2]), 0.064, 0.068, (kn_i, hp_i, 0, 0), (0.72, 0.28, 0.0, 0.0), None),
            ((lerp(kn[0], an[0], 0.32), lerp(kn[1], an[1], 0.32), -0.006), 0.068, 0.074, (kn_i, an_i, 0, 0), (0.88, 0.12, 0.0, 0.0), None),
            ((lerp(kn[0], an[0], 0.68), lerp(kn[1], an[1], 0.68), -0.008), 0.054, 0.058, (kn_i, an_i, 0, 0), (0.62, 0.38, 0.0, 0.0), None),
        ]
        append_uv_loft(tunic_prim, thigh_rings, radial_segs=24, cap_bottom=True, cap_top=True, v_range=(0.05, 0.65))

        # Laced Leather Armored Boot Shaft + Ankle + Grounded Boot Sole (Y = 0.000!)
        boot_shaft = [
            ((an[0], 0.22, -0.006), 0.058, 0.062, (kn_i, an_i, 0, 0), (0.55, 0.45, 0.0, 0.0), None),
            ((an[0], 0.14, -0.008), 0.050, 0.054, (an_i, kn_i, 0, 0), (0.80, 0.20, 0.0, 0.0), None),
            ((an[0], 0.08, -0.004), 0.048, 0.054, (an_i, ft_i, 0, 0), (0.85, 0.15, 0.0, 0.0), None),
            ((an[0], 0.04, 0.032), 0.052, 0.088, (an_i, ft_i, 0, 0), (0.45, 0.55, 0.0, 0.0), None),
            ((an[0], 0.015, 0.048), 0.055, 0.118, (ft_i, an_i, 0, 0), (0.85, 0.15, 0.0, 0.0), None),
            ((an[0], 0.000, 0.048), 0.056, 0.120, (ft_i, an_i, 0, 0), (0.90, 0.10, 0.0, 0.0), None),
        ]
        append_uv_loft(boot_prim, boot_shaft, radial_segs=22, cap_bottom=True, cap_top=True)

        # Sculpted boot toe cap & heel bumper
        append_uv_ellipsoid(
            boot_prim,
            center=(an[0], 0.034, 0.132),
            radii=(0.048, 0.032, 0.052),
            j4=(ft_i, an_i, 0, 0),
            w4=(0.92, 0.08, 0.0, 0.0),
            stacks=8,
            slices=14,
        )

    prims = [face_prim, hair_prim, skin_prim, tunic_prim, boot_prim]
    for p in prims:
        recompute_normals_and_tangents(p)
    return prims


# ---------------------------------------------------------------------------
# Layered Level 3 Warrior Armour & Obsidian Sanctuary Pedestal (11 Modular Nodes)
# ---------------------------------------------------------------------------

def build_warrior_equipment_nodes() -> Dict[str, Tuple[str, List[TexPrimitiveData]]]:
    """
    All 11 modular bone-parented equipment nodes matching Character3DAssetManifest:
      equip_chestplate -> spine_upper (Sculpted pectoral+6-pack bronze cuirass + belt + pleated skirt!)
      equip_pauldron_l -> shoulder_l  (3-tier overlapping bronze Greek pauldrons!)
      equip_pauldron_r -> shoulder_r
      equip_gauntlet_l -> elbow_l     (Contoured fluted bronze vambrace + leather straps!)
      equip_gauntlet_r -> elbow_r
      equip_greave_l   -> knee_l      (Sculpted knee-cop + fluted shin greave!)
      equip_greave_r   -> knee_r
      equip_crown      -> head        (Spartan gold laurel wreath)
      equip_cape       -> spine_upper (Draped ribbed warrior mantle)
      equip_aura_ring  -> pelvis      (Sanctuary halo ring)
      equip_pedestal   -> ROOT        (Carved multi-tier obsidian ceremonial plinth)
    """
    eq: Dict[str, Tuple[str, List[TexPrimitiveData]]] = {}

    # 1. EQUIP_CHESTPLATE (Local to spine_upper at world Y=1.28)
    cuirass_bronze = TexPrimitiveData("mat_cuirass_primary")
    cuirass_trim = TexPrimitiveData("mat_armor_accent")
    cuirass_leather = TexPrimitiveData("mat_warrior_leather")
    cuirass_skirt = TexPrimitiveData("mat_warrior_tunic")

    # Sculpted Greek Anatomical Muscle Cuirass (pronounced pectoral shelf, 6-pack abs, oblique ribs, zero rear poke-through!)
    def make_cuirass_mod(v_frac: float):
        def mod(ang: float) -> Tuple[float, float, float]:
            front = -math.cos(ang)  # +1 at front (+Z), -1 at back (-Z)
            lat = abs(math.sin(ang))
            rmx = 1.0 + 0.05 * lat
            rmz = 1.0
            if front > 0.0:
                # Pronounced sculpted twin pectoral plates + sharp under-pec shelf
                pec_v = math.exp(-((v_frac - 0.75) / 0.125) ** 2)
                pec_h = math.exp(-((lat - 0.40) / 0.25) ** 2)
                under_pec_cut = math.exp(-((v_frac - 0.61) / 0.038) ** 2) * smoothstep(0.75, 0.10, lat)
                rmz += (0.24 * pec_v * pec_h - 0.075 * under_pec_cut) * (front ** 1.1)
                # Deep sternal cleft between pectorals
                cleft = math.exp(-(lat / 0.13) ** 2) * pec_v
                rmz -= 0.12 * cleft * front
                # Crisp sculpted 6-pack abdominal plates (3 pairs along v_frac 0.14..0.58)
                if 0.12 < v_frac < 0.60:
                    ab_row = max(0.0, math.sin((v_frac - 0.12) / 0.48 * math.pi * 3.0)) ** 0.85
                    ab_col = math.exp(-((lat - 0.21) / 0.135) ** 2)
                    linea_alba = math.exp(-(lat / 0.075) ** 2)
                    rmz += (0.145 * ab_row * ab_col - 0.068 * linea_alba) * (front ** 1.3)
            else:
                # Full sculpted bronze backplate (clears inner torso cleanly with zero clipping!)
                back = -front
                scap = math.exp(-((v_frac - 0.72) / 0.17) ** 2) * math.exp(-((lat - 0.38) / 0.26) ** 2)
                spine_ch = math.exp(-(lat / 0.12) ** 2)
                rmz += (0.14 + 0.10 * scap - 0.06 * spine_ch) * back
            return rmx, rmz, 0.0
        return mod

    cuirass_rings = []
    n_cr = 22
    for i in range(n_cr):
        t = i / (n_cr - 1)  # 0 = waist (-0.28), 1 = collar (+0.175)
        y = lerp(-0.285, 0.175, t)
        # Heroic athletic V-taper profile (broad shoulders, tapered sculpted waist)
        rx = lerp(0.176, 0.236, smoothstep(0.0, 0.76, t)) * (1.0 - 0.28 * smoothstep(0.84, 1.0, t))
        rz = lerp(0.132, 0.156, smoothstep(0.0, 0.74, t)) * (1.0 - 0.24 * smoothstep(0.84, 1.0, t))
        cz = 0.012 * math.sin(t * math.pi)
        cuirass_rings.append(((0.0, y, cz), rx, rz, None, None, make_cuirass_mod(t)))
    append_uv_loft(cuirass_bronze, cuirass_rings, radial_segs=42, cap_bottom=True, cap_top=True, v_range=(0.16, 0.84))

    # Raised dark-charcoal inner tunic neck collar + forged bronze gorget collar rim
    append_uv_loft(
        cuirass_skirt,
        [
            ((0.0, 0.165, 0.002), 0.122, 0.100, None, None, None),
            ((0.0, 0.200, 0.002), 0.088, 0.082, None, None, None),
        ],
        radial_segs=28,
        cap_bottom=False,
        cap_top=True,
        v_range=(0.10, 0.40),
    )
    append_uv_torus(cuirass_trim, (0.0, 0.175, 0.004), major_r=0.114, minor_r=0.015, major_segs=32, minor_segs=10, plane="xz")
    for side in (-1.0, 1.0):
        append_curved_armor_shell(
            cuirass_trim,
            u_segs=6,
            v_segs=12,
            eval_fn=lambda u, v, s=side: (
                s * lerp(0.102, 0.158, u),
                0.158 + 0.036 * math.sin(v * math.pi) - 0.02 * abs(v - 0.5),
                lerp(-0.118, 0.128, v),
                s * 0.25,
                0.95,
                lerp(-0.45, 0.45, v),
            ),
            thickness=0.010,
            uv_u_range=(0.0, 0.35),
            uv_v_range=(0.04, 0.16),
        )

    # Thick Weathered Leather Waist Belt (local Y ~ -0.25 to -0.34)
    belt_rings = [
        ((0.0, -0.345, 0.002), 0.188, 0.144, None, None, None),
        ((0.0, -0.300, 0.004), 0.193, 0.148, None, None, None),
        ((0.0, -0.255, 0.004), 0.188, 0.144, None, None, None),
    ]
    append_uv_loft(cuirass_leather, belt_rings, radial_segs=34, cap_bottom=True, cap_top=True)

    # Solid Sculpted Forged Brass Belt Buckle (closed UV ellipsoid plate — never backface culled!)
    append_uv_ellipsoid(
        cuirass_trim,
        center=(0.0, -0.300, 0.152),
        radii=(0.052, 0.048, 0.016),
        stacks=10,
        slices=16,
    )
    # Center sculpted hanging leather belt tongue (solid tapered strip!)
    append_uv_loft(
        cuirass_leather,
        [
            ((0.0, -0.555, 0.186), 0.018, 0.007, None, None, None),
            ((0.0, -0.455, 0.172), 0.026, 0.009, None, None, None),
            ((0.0, -0.340, 0.156), 0.030, 0.010, None, None, None),
        ],
        radial_segs=14,
        cap_bottom=True,
        cap_top=True,
    )

    # Pleated Charcoal Battle Tunic Skirt (Pteruges/Kilt with Greek-key hem border!)
    def make_pleat_mod(flare_t: float):
        def mod(ang: float) -> Tuple[float, float, float]:
            pleat = 1.0 + (0.045 * flare_t) * math.cos(ang * 14.0)
            return pleat, pleat, 0.0
        return mod

    skirt_rings = [
        ((0.0, -0.325, 0.002), 0.186, 0.142, None, None, make_pleat_mod(0.15)),
        ((0.0, -0.410, 0.003), 0.208, 0.158, None, None, make_pleat_mod(0.45)),
        ((0.0, -0.520, 0.004), 0.234, 0.176, None, None, make_pleat_mod(0.75)),
        ((0.0, -0.640, 0.004), 0.258, 0.192, None, None, make_pleat_mod(1.00)),
        ((0.0, -0.685, 0.004), 0.266, 0.198, None, None, make_pleat_mod(1.05)),
    ]
    append_uv_loft(
        cuirass_skirt,
        skirt_rings,
        radial_segs=44,
        cap_bottom=False,
        cap_top=True,
        v_range=(0.05, 0.96),
    )

    for p in (cuirass_bronze, cuirass_trim, cuirass_leather, cuirass_skirt):
        recompute_normals_and_tangents(p)
    eq["equip_chestplate"] = ("spine_upper", [cuirass_bronze, cuirass_trim, cuirass_leather, cuirass_skirt])

    # 2. EQUIP_PAULDRON_L / R (Local to shoulder_l/r — Fitted 3-Tier Overlapping Sculpted Greek Bronze Pauldrons!)
    for side, eq_name, joint_name in (
        (-1.0, "equip_pauldron_l", "shoulder_l"),
        (1.0, "equip_pauldron_r", "shoulder_r"),
    ):
        p_bronze = TexPrimitiveData("mat_armor_primary")
        p_trim = TexPrimitiveData("mat_armor_accent")

        # Solid domed top shoulder cap hugging deltoid seamlessly
        append_uv_ellipsoid(
            p_bronze,
            center=(side * 0.024, 0.015, 0.002),
            radii=(0.088, 0.080, 0.088),
            stacks=12,
            slices=22,
        )

        # 3 fitted cascading bronze lames hugging the upper deltoid curve cleanly (NO pagoda roof flare!)
        tier_specs = [
            # (y_top, y_bot, r_x, r_z, uv_v0, uv_v1)
            (0.068, -0.028, 0.095, 0.096, 0.18, 0.78),   # Upper cap rim
            (-0.008, -0.088, 0.098, 0.096, 0.04, 0.45),  # Mid overlapping lame
            (-0.068, -0.142, 0.095, 0.092, 0.80, 0.97),  # Lower lame w/ Greek-key band!
        ]
        for y_top, y_bot, r_x, r_z, uv0, uv1 in tier_specs:
            def eval_lame(u: float, v: float, s=side, yt=y_top, yb=y_bot, rx=r_x, rz=r_z):
                az = lerp(-2.10, 2.10, u)
                # Hug downward along the curve of the upper arm
                arc = math.sin(lerp(0.55, 1.75, v))
                y = lerp(yt, yb, v) - 0.012 * (1.0 - math.cos(az * 0.5))
                x = s * (0.012 + rx * arc * math.cos(az * 0.48))
                z = rz * arc * math.sin(az)
                nx = s * math.cos(az * 0.48)
                ny = 0.35 * (1.0 - v)
                nz = math.sin(az)
                return (x, y, z, nx, ny, nz)

            append_curved_armor_shell(
                p_bronze,
                u_segs=18,
                v_segs=8,
                eval_fn=eval_lame,
                thickness=0.008,
                uv_u_range=(0.0, 0.85),
                uv_v_range=(uv0, uv1),
            )

        # Raised sculpted shoulder crest rim hugging cap
        append_uv_torus(p_trim, (side * 0.024, 0.022, 0.0), major_r=0.084, minor_r=0.0085, major_segs=26, minor_segs=8, plane="xz")
        recompute_normals_and_tangents(p_bronze)
        recompute_normals_and_tangents(p_trim)
        eq[eq_name] = (joint_name, [p_bronze, p_trim])

    # 3. EQUIP_GAUNTLET_L / R (Local to elbow_l/r — Contoured Bronze Vambrace/Bracer + Leather Straps!)
    for side, eq_name, joint_name in (
        (-1.0, "equip_gauntlet_l", "elbow_l"),
        (1.0, "equip_gauntlet_r", "elbow_r"),
    ):
        g_bronze = TexPrimitiveData("mat_armor_primary")
        g_trim = TexPrimitiveData("mat_armor_accent")
        g_strap = TexPrimitiveData("mat_warrior_leather")

        def vambrace_mod(ang: float, s=side) -> Tuple[float, float, float]:
            # Subtle raised dorsal ridge on outer forearm
            outer = -math.sin(ang) * s
            ridge = 0.09 * max(0.0, outer) ** 3
            return 1.0 + ridge, 1.0, 0.0

        # Elbow (0) down to wrist (-0.24) — +7mm radial clearance over muscular forearm (zero clipping!)
        g_rings = [
            ((0.0, -0.232, 0.015), 0.048, 0.046, None, None, vambrace_mod),
            ((0.0, -0.175, 0.011), 0.055, 0.054, None, None, vambrace_mod),
            ((0.0, -0.105, 0.006), 0.062, 0.062, None, None, vambrace_mod),
            ((0.0, -0.045, 0.003), 0.064, 0.064, None, None, vambrace_mod),
        ]
        append_uv_loft(g_bronze, g_rings, radial_segs=26, cap_bottom=True, cap_top=True, v_range=(0.04, 0.96))
        # Wrist cuff trim & elbow cuff trim
        append_uv_torus(g_trim, (0.0, -0.228, 0.015), major_r=0.048, minor_r=0.0065, major_segs=24, minor_segs=8, plane="xz")
        append_uv_torus(g_trim, (0.0, -0.048, 0.003), major_r=0.064, minor_r=0.0065, major_segs=24, minor_segs=8, plane="xz")
        # Twin leather vambrace straps
        append_uv_torus(g_strap, (0.0, -0.185, 0.012), major_r=0.054, minor_r=0.0055, major_segs=20, minor_segs=6, plane="xz")
        append_uv_torus(g_strap, (0.0, -0.095, 0.005), major_r=0.062, minor_r=0.0055, major_segs=20, minor_segs=6, plane="xz")

        for p in (g_bronze, g_trim, g_strap):
            recompute_normals_and_tangents(p)
        eq[eq_name] = (joint_name, [g_bronze, g_trim, g_strap])

    # 4. EQUIP_GREAVE_L / R (Local to knee_l/r — Sculpted Knee-Cop + Fluted Bronze Shin Greaves!)
    for side, eq_name, joint_name in (
        (-1.0, "equip_greave_l", "knee_l"),
        (1.0, "equip_greave_r", "knee_r"),
    ):
        gr_bronze = TexPrimitiveData("mat_armor_primary")
        gr_trim = TexPrimitiveData("mat_armor_accent")
        gr_strap = TexPrimitiveData("mat_warrior_leather")

        def greave_mod(ang: float) -> Tuple[float, float, float]:
            # Pronounced fluted central shin ridge along front (+Z where -cos(ang) = +1)
            front = -math.cos(ang)
            ridge = 0.14 * max(0.0, front) ** 3.0
            flute = 0.03 * math.cos(ang * 6.0) * max(0.0, front)
            return 1.0, 1.0 + ridge + flute, 0.0

        # Knee (0.04) down to ankle (-0.37)
        gr_rings = [
            ((0.0, -0.365, -0.004), 0.058, 0.062, None, None, greave_mod),
            ((0.0, -0.265, -0.004), 0.065, 0.072, None, None, greave_mod),
            ((0.0, -0.145, -0.002), 0.076, 0.084, None, None, greave_mod),
            ((0.0, -0.045, 0.002), 0.074, 0.082, None, None, greave_mod),
            ((0.0, 0.025, 0.006), 0.070, 0.076, None, None, greave_mod),
        ]
        append_uv_loft(gr_bronze, gr_rings, radial_segs=28, cap_bottom=True, cap_top=True, v_range=(0.04, 0.96))

        # Sculpted domed Bronze Knee-Cop (Patella Guard)
        append_curved_armor_shell(
            gr_trim,
            u_segs=12,
            v_segs=8,
            eval_fn=lambda u, v: (
                0.062 * math.sin(lerp(-1.25, 1.25, u)),
                lerp(-0.035, 0.068, v),
                0.042 + 0.052 * math.cos(lerp(-1.25, 1.25, u)) * math.sin(lerp(0.25, 2.85, v)),
                math.sin(lerp(-1.25, 1.25, u)),
                (v - 0.5) * 0.4,
                1.0,
            ),
            thickness=0.008,
            uv_u_range=(0.0, 0.5),
            uv_v_range=(0.16, 0.84),
        )
        # Calf leather straps
        append_uv_torus(gr_strap, (0.0, -0.11, -0.004), major_r=0.076, minor_r=0.006, major_segs=22, minor_segs=6, plane="xz")
        append_uv_torus(gr_strap, (0.0, -0.28, -0.006), major_r=0.064, minor_r=0.006, major_segs=22, minor_segs=6, plane="xz")

        for p in (gr_bronze, gr_trim, gr_strap):
            recompute_normals_and_tangents(p)
        eq[eq_name] = (joint_name, [gr_bronze, gr_trim, gr_strap])

    # 5. EQUIP_CROWN (Local to head — Sculpted Spartan Gold Laurel Diadem, revealed at Rank 5+/cosmetic)
    crown_prim = TexPrimitiveData("mat_armor_accent")
    append_uv_torus(crown_prim, (0.0, 0.168, 0.008), major_r=0.102, minor_r=0.009, major_segs=32, minor_segs=10, plane="xz")
    for k in range(12):
        ang = math.radians(-110 + k * 20)
        lx = 0.106 * math.sin(ang)
        lz = 0.008 + 0.106 * math.cos(ang)
        append_uv_ellipsoid(
            crown_prim,
            center=(lx, 0.184, lz),
            radii=(0.011, 0.022, 0.005),
            stacks=6,
            slices=8,
            rot_euler=(18.0, math.degrees(ang), 14.0 if k % 2 == 0 else -14.0),
        )
    recompute_normals_and_tangents(crown_prim)
    eq["equip_crown"] = ("head", [crown_prim])

    # 6. EQUIP_CAPE (Local to spine_upper — Sculpted Ribbed Spartan Mantle, revealed at Rank 3+/cosmetic)
    cape_prim = TexPrimitiveData("mat_cape")
    append_curved_armor_shell(
        cape_prim,
        u_segs=18,
        v_segs=14,
        eval_fn=lambda u, v: (
            (u - 0.5) * lerp(0.42, 0.68, v),
            0.145 - v * 1.08,
            -0.145 - 0.075 * v - 0.022 * math.cos((u - 0.5) * math.pi * 6.0) * (0.25 + 0.75 * v),
            0.0,
            0.1,
            -1.0,
        ),
        thickness=0.006,
    )
    recompute_normals_and_tangents(cape_prim)
    eq["equip_cape"] = ("spine_upper", [cape_prim])

    # 7. EQUIP_AURA_RING (Local to pelvis — Celestial Ascension Sanctuary Halo, revealed at Rank 6+/cosmetic)
    aura_prim = TexPrimitiveData("mat_aura")
    append_uv_torus(aura_prim, (0.0, 0.52, -0.22), major_r=0.46, minor_r=0.014, major_segs=42, minor_segs=10, plane="xy")
    recompute_normals_and_tangents(aura_prim)
    eq["equip_aura_ring"] = ("pelvis", [aura_prim])

    # 8. EQUIP_PEDESTAL (Local to ROOT — Carved Multi-Tier Obsidian Ceremonial Sanctuary Pedestal!)
    ped_stone = TexPrimitiveData("mat_pedestal_stone")
    ped_ring = TexPrimitiveData("mat_pedestal_ring")
    ped_rings = [
        ((0.0, -0.145, 0.0), 0.66, 0.66, None, None, None),
        ((0.0, -0.105, 0.0), 0.64, 0.64, None, None, None),
        ((0.0, -0.095, 0.0), 0.56, 0.56, None, None, None),
        ((0.0, -0.040, 0.0), 0.54, 0.54, None, None, None),
        ((0.0, -0.018, 0.0), 0.48, 0.48, None, None, None),
        ((0.0, 0.000, 0.0), 0.46, 0.46, None, None, None),  # Boots stand flush at Y = 0.000!
    ]
    append_uv_loft(ped_stone, ped_rings, radial_segs=40, cap_bottom=True, cap_top=True)
    # Inlaid antique bronze sanctuary trim rings
    append_uv_torus(ped_ring, (0.0, -0.016, 0.0), major_r=0.478, minor_r=0.010, major_segs=44, minor_segs=10, plane="xz")
    append_uv_torus(ped_ring, (0.0, -0.098, 0.0), major_r=0.565, minor_r=0.011, major_segs=44, minor_segs=10, plane="xz")
    recompute_normals_and_tangents(ped_stone)
    recompute_normals_and_tangents(ped_ring)
    eq["equip_pedestal"] = ("ROOT", [ped_stone, ped_ring])

    return eq


# ---------------------------------------------------------------------------
# Upgraded Living Skeletal Animation Engine (All 9 Clips — 25 Keyframes, Grounded!)
# ---------------------------------------------------------------------------

CLIP_SPECS = [
    ("idle_breathing", 3.2, True),
    ("idle_heroic_shift", 4.0, True),
    ("entry_intro", 2.0, False),
    ("training_prep", 2.6, True),
    ("victory_celebration", 2.4, False),
    ("pr_achievement", 2.6, False),
    ("meditation_recovery", 3.8, True),
    ("rank_evolution", 3.0, False),
    ("protective_stance", 2.8, True),
]


def _pose_for_clip(clip_name: str, phase: float) -> Tuple[Vec3, Dict[str, Vec3]]:
    """
    Upgraded grounded warrior kinematics:
      - Smooth organic breathing (clavicle + upper spine rise, subtle arm settle)
      - Natural contrapposto warrior stance (slight heroic chest-out posture, relaxed fists, grounded boots)
      - Subtle head scan & weight transfer so the character feels genuinely alive
    """
    # Base heroic grounded warrior stance (never stiff T-pose!)
    p_off: Vec3 = (0.0, -0.006, 0.0)
    rot: Dict[str, Vec3] = {
        "pelvis": (0.0, -4.0, 0.0),
        "spine_lower": (-1.5, 2.0, 0.0),
        "spine_upper": (-2.5, 2.5, 0.0),
        "neck": (1.0, 0.0, 0.0),
        "head": (1.5, 0.5, 0.0),
        "clavicle_l": (0.0, 0.0, 2.0),
        "clavicle_r": (0.0, 0.0, -2.0),
        "shoulder_l": (3.5, 6.0, -10.5),
        "shoulder_r": (3.5, -6.0, 10.5),
        "elbow_l": (-15.0, 0.0, 5.0),
        "elbow_r": (-15.0, 0.0, -5.0),
        "wrist_l": (0.0, 8.0, -4.0),
        "wrist_r": (0.0, -8.0, 4.0),
        "hip_l": (-2.5, 4.0, -4.2),
        "hip_r": (-2.5, -4.0, 4.2),
        "knee_l": (4.5, 0.0, 0.0),
        "knee_r": (4.5, 0.0, 0.0),
        "ankle_l": (-2.0, 0.0, 4.0),
        "ankle_r": (-2.0, 0.0, -4.0),
    }

    s1 = math.sin(2.0 * math.pi * phase)
    c1 = math.cos(2.0 * math.pi * phase)
    breath = 0.5 - 0.5 * c1

    if clip_name == "idle_breathing":
        # Natural deep chest breathing + subtle contrapposto weight shift + calm warrior gaze
        shift = math.sin(2.0 * math.pi * phase)
        p_off = (0.008 * shift, -0.006 + 0.005 * breath, 0.0)
        rot["pelvis"] = (0.0, -5.0 + 2.5 * shift, 1.2 * shift)
        rot["spine_lower"] = (-1.5 - 1.2 * breath, 2.5 - 1.5 * shift, -1.2 * shift)
        rot["spine_upper"] = (-3.0 - 2.2 * breath, 3.0 - 1.0 * shift, 0.0)
        rot["head"] = (1.5 - 1.8 * breath, 2.0 + 4.5 * math.sin(2.0 * math.pi * phase + 0.6), 0.8 * shift)
        rot["clavicle_l"] = (0.0, 0.0, 2.0 + 2.4 * breath)
        rot["clavicle_r"] = (0.0, 0.0, -2.0 - 2.4 * breath)
        rot["shoulder_l"] = (4.0 - 2.5 * breath, 6.0, -11.0 - 2.2 * breath)
        rot["shoulder_r"] = (4.0 - 2.5 * breath, -6.0, 11.0 + 2.2 * breath)
        rot["elbow_l"] = (-16.0 - 2.5 * breath, 0.0, 5.0)
        rot["elbow_r"] = (-16.0 - 2.5 * breath, 0.0, -5.0)
        rot["hip_l"] = (-3.0 - 1.0 * shift, 5.0, -4.5 - 1.0 * shift)
        rot["hip_r"] = (-2.0 + 1.0 * shift, -5.0, 4.5 - 1.0 * shift)
        rot["knee_l"] = (5.0 + 1.5 * shift, 0.0, 0.0)
        rot["knee_r"] = (4.0 - 1.5 * shift, 0.0, 0.0)
        rot["ankle_l"] = (-2.0 - 0.5 * shift, 0.0, 4.2)
        rot["ankle_r"] = (-2.0 + 0.5 * shift, 0.0, -4.2)

    elif clip_name == "idle_heroic_shift":
        sway = math.sin(2.0 * math.pi * phase)
        p_off = (0.015 * sway, -0.008 + 0.006 * breath, 0.0)
        rot["pelvis"] = (0.0, -8.0 + 6.0 * sway, 1.8 * sway)
        rot["spine_upper"] = (-4.0 - 2.0 * breath, 8.0 - 4.0 * sway, -1.5 * sway)
        rot["head"] = (-1.5, 7.0 * sway, -1.2 * sway)
        rot["shoulder_l"] = (-6.0 - 4.0 * breath, 8.0, -13.0 - 3.0 * breath)
        rot["shoulder_r"] = (8.0 - 3.0 * breath, -8.0, 12.0 + 2.0 * breath)
        rot["elbow_l"] = (-24.0 - 4.0 * breath, 0.0, 8.0)
        rot["elbow_r"] = (-18.0 - 3.0 * breath, 0.0, -6.0)
        rot["hip_l"] = (-5.0 + 2.0 * sway, 6.0, -5.5)
        rot["hip_r"] = (-2.0 - 2.0 * sway, -6.0, 5.5)
        rot["knee_l"] = (8.0 - 2.0 * sway, 0.0, 0.0)
        rot["knee_r"] = (5.0 + 2.0 * sway, 0.0, 0.0)

    elif clip_name == "entry_intro":
        e = 1.0 - (1.0 - phase) ** 3
        p_off = (0.0, -0.045 * (1.0 - e) - 0.006, 0.04 * (1.0 - e))
        rot["spine_upper"] = (12.0 * (1.0 - e) - 3.5 * e, -14.0 * (1.0 - e), 0.0)
        rot["head"] = (10.0 * (1.0 - e), -10.0 * (1.0 - e), 0.0)
        rot["shoulder_l"] = (-24.0 * (1.0 - e) + 4.0 * e, 8.0, -18.0 + 7.0 * e)
        rot["shoulder_r"] = (-14.0 * (1.0 - e) + 4.0 * e, -8.0, 18.0 - 7.0 * e)
        rot["elbow_l"] = (-44.0 * (1.0 - e) - 16.0 * e, 0.0, 8.0)
        rot["elbow_r"] = (-38.0 * (1.0 - e) - 16.0 * e, 0.0, -8.0)
        rot["hip_l"] = (-16.0 * (1.0 - e) - 3.0 * e, 4.0, -5.0)
        rot["hip_r"] = (-10.0 * (1.0 - e) - 3.0 * e, -4.0, 5.0)
        rot["knee_l"] = (28.0 * (1.0 - e) + 5.0 * e, 0.0, 0.0)
        rot["knee_r"] = (20.0 * (1.0 - e) + 5.0 * e, 0.0, 0.0)

    elif clip_name == "training_prep":
        pulse = 0.5 - 0.5 * math.cos(4.0 * math.pi * phase)
        p_off = (0.0, -0.055 + 0.012 * pulse, 0.015)
        rot["pelvis"] = (6.0, -10.0, 0.0)
        rot["spine_upper"] = (8.0 + 3.0 * pulse, 10.0, 0.0)
        rot["head"] = (-8.0, 0.0, 0.0)
        rot["shoulder_l"] = (-42.0 - 6.0 * pulse, 18.0, -16.0)
        rot["shoulder_r"] = (-46.0 - 6.0 * pulse, -18.0, 16.0)
        rot["elbow_l"] = (-82.0 - 6.0 * pulse, 0.0, 16.0)
        rot["elbow_r"] = (-86.0 - 6.0 * pulse, 0.0, -16.0)
        rot["hip_l"] = (-20.0 + 3.0 * pulse, 6.0, -7.0)
        rot["hip_r"] = (-14.0 + 3.0 * pulse, -6.0, 7.0)
        rot["knee_l"] = (34.0 - 4.0 * pulse, 0.0, 0.0)
        rot["knee_r"] = (28.0 - 4.0 * pulse, 0.0, 0.0)
        rot["ankle_l"] = (-14.0, 0.0, 6.5)
        rot["ankle_r"] = (-14.0, 0.0, -6.5)

    elif clip_name == "victory_celebration":
        # Grounded Spartan chest-salute -> triumphant raised right fist!
        peak = math.sin(math.pi * min(1.0, phase * 1.15)) ** 1.3
        p_off = (0.0, -0.006 + 0.022 * peak, 0.0)
        rot["pelvis"] = (0.0, -6.0 + 8.0 * peak, 0.0)
        rot["spine_upper"] = (-3.0 - 9.0 * peak, 4.0 + 4.0 * peak, -3.0 * peak)
        rot["head"] = (-11.0 * peak, 5.0 * peak, 0.0)
        rot["clavicle_r"] = (0.0, 0.0, -12.0 * peak)
        rot["shoulder_r"] = (4.0 - 134.0 * peak, -10.0, 11.0 + 26.0 * peak)
        rot["elbow_r"] = (-16.0 - 24.0 * peak, 0.0, -8.0)
        rot["shoulder_l"] = (4.0 - 24.0 * peak, 10.0, -11.0 - 16.0 * peak)
        rot["elbow_l"] = (-16.0 - 46.0 * peak, 0.0, 14.0)
        rot["hip_l"] = (-4.0, 5.0, -6.5)
        rot["hip_r"] = (-4.0, -5.0, 6.5)
        rot["knee_l"] = (6.0, 0.0, 0.0)
        rot["knee_r"] = (6.0, 0.0, 0.0)

    elif clip_name == "pr_achievement":
        peak = math.sin(math.pi * phase) ** 1.2
        p_off = (0.0, -0.015 + 0.030 * peak, 0.0)
        rot["spine_upper"] = (-12.0 * peak, 0.0, 0.0)
        rot["head"] = (-14.0 * peak, 0.0, 0.0)
        rot["clavicle_l"] = (0.0, 0.0, 14.0 * peak)
        rot["clavicle_r"] = (0.0, 0.0, -14.0 * peak)
        rot["shoulder_l"] = (-128.0 * peak, 10.0, -34.0 * peak - 10.0)
        rot["shoulder_r"] = (-128.0 * peak, -10.0, 34.0 * peak + 10.0)
        rot["elbow_l"] = (-32.0 * peak - 14.0, 0.0, 10.0)
        rot["elbow_r"] = (-32.0 * peak - 14.0, 0.0, -10.0)
        rot["hip_l"] = (-5.0, 5.0, -7.0)
        rot["hip_r"] = (-5.0, -5.0, 7.0)

    elif clip_name == "meditation_recovery":
        p_off = (0.0, -0.008 + 0.008 * breath, 0.0)
        rot["spine_lower"] = (-2.0 * breath, 0.0, 0.0)
        rot["spine_upper"] = (-4.5 * breath, 0.0, 0.0)
        rot["head"] = (5.0 - 4.0 * breath, 0.0, 0.0)
        rot["shoulder_l"] = (-16.0 - 6.0 * breath, 14.0, -13.0 - 4.0 * breath)
        rot["shoulder_r"] = (-16.0 - 6.0 * breath, -14.0, 13.0 + 4.0 * breath)
        rot["elbow_l"] = (-54.0 - 8.0 * breath, 0.0, 22.0)
        rot["elbow_r"] = (-54.0 - 8.0 * breath, 0.0, -22.0)

    elif clip_name == "rank_evolution":
        surge = math.sin(math.pi * clamp01((phase - 0.14) / 0.86))
        p_off = (0.0, -0.045 * (1.0 - surge) + 0.032 * surge, 0.0)
        rot["spine_upper"] = (10.0 * (1.0 - surge) - 14.0 * surge, 0.0, 0.0)
        rot["head"] = (10.0 * (1.0 - surge) - 15.0 * surge, 0.0, 0.0)
        rot["shoulder_l"] = (-26.0 * (1.0 - surge) - 68.0 * surge, 0.0, -48.0 * surge - 10.0)
        rot["shoulder_r"] = (-26.0 * (1.0 - surge) - 68.0 * surge, 0.0, 48.0 * surge + 10.0)
        rot["elbow_l"] = (-66.0 * (1.0 - surge) - 20.0 * surge, 0.0, 0.0)
        rot["elbow_r"] = (-66.0 * (1.0 - surge) - 20.0 * surge, 0.0, 0.0)
        rot["hip_l"] = (-12.0 * (1.0 - surge) - 3.0, 0.0, -6.5)
        rot["hip_r"] = (-12.0 * (1.0 - surge) - 3.0, 0.0, 6.5)
        rot["knee_l"] = (22.0 * (1.0 - surge) + 4.0, 0.0, 0.0)
        rot["knee_r"] = (22.0 * (1.0 - surge) + 4.0, 0.0, 0.0)

    elif clip_name == "protective_stance":
        p_off = (0.0, -0.038 + 0.006 * s1, 0.0)
        rot["pelvis"] = (0.0, -14.0, 0.0)
        rot["spine_upper"] = (4.0, 12.0, 0.0)
        rot["head"] = (-4.0, 4.0, 0.0)
        rot["shoulder_l"] = (-52.0 + 3.0 * s1, 24.0, -12.0)
        rot["elbow_l"] = (-84.0, 0.0, 32.0)
        rot["shoulder_r"] = (-22.0 - 3.0 * s1, -10.0, 18.0)
        rot["elbow_r"] = (-46.0, 0.0, -12.0)
        rot["hip_l"] = (-15.0, 4.0, -7.0)
        rot["hip_r"] = (6.0, -4.0, 7.0)
        rot["knee_l"] = (26.0, 0.0, 0.0)
        rot["knee_r"] = (16.0, 0.0, 0.0)

    return p_off, rot


def build_all_clip_tracks(joint_node_indices: List[int]) -> List[Tuple[str, List[AnimTrackSpec]]]:
    animated_joints = [
        "pelvis", "spine_lower", "spine_upper", "neck", "head",
        "clavicle_l", "shoulder_l", "elbow_l", "wrist_l",
        "clavicle_r", "shoulder_r", "elbow_r", "wrist_r",
        "hip_l", "knee_l", "ankle_l",
        "hip_r", "knee_r", "ankle_r",
    ]
    base_pelvis = SKELETON_JOINTS[0].world_pos
    clips: List[Tuple[str, List[AnimTrackSpec]]] = []

    for clip_name, duration, _ in CLIP_SPECS:
        num_frames = 25
        times = [round(duration * i / (num_frames - 1), 4) for i in range(num_frames)]
        pelvis_trans: List[Tuple[float, ...]] = []
        rot_tracks: Dict[str, List[Tuple[float, ...]]] = {jn: [] for jn in animated_joints}

        for i in range(num_frames):
            phase = i / (num_frames - 1)
            p_off, rots = _pose_for_clip(clip_name, phase)
            pelvis_trans.append(vec3_add(base_pelvis, p_off))
            for jn in animated_joints:
                rx, ry, rz = rots.get(jn, (0.0, 0.0, 0.0))
                rot_tracks[jn].append(quat_from_euler_xyz(rx, ry, rz))

        tracks: List[AnimTrackSpec] = [
            AnimTrackSpec(node_index=joint_node_indices[0], path="translation", times=times, values=pelvis_trans)
        ]
        for jn in animated_joints:
            j_idx = JOINT_BY_NAME[jn]
            tracks.append(
                AnimTrackSpec(node_index=joint_node_indices[j_idx], path="rotation", times=times, values=rot_tracks[jn])
            )
        clips.append((clip_name, tracks))

    return clips


# ---------------------------------------------------------------------------
# Real PBR Textured + Normal-Mapped Software Renderer (Visual Evidence!)
# ---------------------------------------------------------------------------

def _compute_world_joint_matrices(clip_name: str, phase: float) -> Tuple[List[List[float]], List[List[float]]]:
    p_off, rots = _pose_for_clip(clip_name, phase)
    ibms = compute_inverse_bind_matrices()
    world_mats: List[List[float]] = [mat4_identity() for _ in SKELETON_JOINTS]
    for j in SKELETON_JOINTS:
        local_t = vec3_add(joint_local_offset(j), p_off) if j.index == 0 else joint_local_offset(j)
        rx, ry, rz = rots.get(j.name, (0.0, 0.0, 0.0))
        local_m = mat4_from_trs(local_t, quat_from_euler_xyz(rx, ry, rz))
        if j.parent is None:
            world_mats[j.index] = local_m
        else:
            world_mats[j.index] = mat4_mul(world_mats[j.parent], local_m)
    skin_mats = [mat4_mul(world_mats[i], ibms[i]) for i in range(len(SKELETON_JOINTS))]
    return world_mats, skin_mats


def render_pbr_tile(
    width: int,
    height: int,
    mat_by_name: Dict[str, TexMaterialSpec],
    base_prims: List[TexPrimitiveData],
    eq_map: Dict[str, Tuple[str, List[TexPrimitiveData]]],
    active_eq: set,
    clip_name: str,
    phase: float,
    yaw_deg: float,
    pitch_deg: float = 6.0,
    cam_dist: float = 2.95,
    target: Vec3 = (0.0, 0.90, 0.0),
    fov_scale: float = 1.25,
) -> bytearray:
    """
    Real textured, normal-mapped, Blinn-Phong/GGX-approximated PBR software renderer reading
    the EXACT GLB vertex buffers, UVs, normals, tangents, skinning weights & embedded textures.
    """
    world_mats, skin_mats = _compute_world_joint_matrices(clip_name, phase)
    rgb = bytearray(width * height * 3)
    zbuf = [1e9] * (width * height)

    # Cinematic Obsidian Sanctuary Chamber gradient background with warm overhead aura glow
    cx_bg, cy_bg = width * 0.50, height * 0.36
    max_r = math.hypot(width * 0.65, height * 0.65)
    for y in range(height):
        vy = y / max(1, height - 1)
        for x in range(width):
            d = min(1.0, math.hypot(x - cx_bg, y - cy_bg) / max_r)
            glow = (1.0 - d) ** 2.2
            floor_g = smoothstep(0.76, 1.0, vy) * 0.45
            r = int(9 + 34 * glow + 12 * floor_g)
            g = int(10 + 28 * glow + 10 * floor_g)
            b = int(14 + 22 * glow + 16 * floor_g)
            o = (y * width + x) * 3
            rgb[o] = r
            rgb[o + 1] = g
            rgb[o + 2] = b

    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    cp = math.cos(pitch)
    cam_pos = (
        target[0] + cam_dist * cp * math.sin(yaw),
        target[1] + cam_dist * math.sin(pitch),
        target[2] + cam_dist * cp * math.cos(yaw),
    )
    fwd = vec3_norm(vec3_sub(target, cam_pos))
    right = vec3_norm(vec3_cross(fwd, (0.0, 1.0, 0.0)))
    up = vec3_cross(right, fwd)
    focal = height * fov_scale

    # 3-point Obsidian Sanctuary Studio Lighting:
    # Warm golden key light, cool steel rim light, soft fill
    l_key = vec3_norm((0.52, 0.68, 0.52))
    l_key_col = (1.12, 1.02, 0.86)
    l_rim = vec3_norm((-0.62, 0.36, -0.70))
    l_rim_col = (0.48, 0.66, 0.88)
    l_fill = vec3_norm((-0.35, 0.15, 0.92))
    l_fill_col = (0.34, 0.36, 0.42)

    def project(p: Vec3) -> Tuple[float, float, float]:
        rel = vec3_sub(p, cam_pos)
        vx = rel[0] * right[0] + rel[1] * right[1] + rel[2] * right[2]
        vy = rel[0] * up[0] + rel[1] * up[1] + rel[2] * up[2]
        vz = rel[0] * fwd[0] + rel[1] * fwd[1] + rel[2] * fwd[2]
        vz = max(0.08, vz)
        return width * 0.5 + (vx / vz) * focal, height * 0.50 - (vy / vz) * focal, vz

    def draw_prim(wpos: List[Vec3], wnrm: List[Vec3], wtan: List[Vec4], uvs: List[Vec2], indices: List[int], mat: TexMaterialSpec) -> None:
        proj = [project(v) for v in wpos]
        ts = mat.texture_set
        tw = ts.width if ts else 0
        th = ts.height if ts else 0
        t_alb = ts.albedo_rgb if ts else None
        t_nrm = ts.normal_rgb if ts else None
        t_orm = ts.orm_rgb if ts else None
        bc_r, bc_g, bc_b, _ = mat.base_color
        em_r, em_g, em_b = mat.emissive
        m_fac = mat.metallic
        r_fac = mat.roughness

        for i in range(0, len(indices), 3):
            i0, i1, i2 = indices[i], indices[i + 1], indices[i + 2]
            x0, y0, z0 = proj[i0]
            x1, y1, z1 = proj[i1]
            x2, y2, z2 = proj[i2]
            area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
            if abs(area) < 0.20:
                continue
            # Backface cull unless double_sided
            if not mat.double_sided and area > 0.0:
                continue
            min_x = max(0, int(min(x0, x1, x2)))
            max_x = min(width - 1, int(max(x0, x1, x2)))
            min_y = max(0, int(min(y0, y1, y2)))
            max_y = min(height - 1, int(max(y0, y1, y2)))
            if min_x > max_x or min_y > max_y:
                continue

            p0, p1, p2 = wpos[i0], wpos[i1], wpos[i2]
            n0, n1, n2 = wnrm[i0], wnrm[i1], wnrm[i2]
            t0, t1, t2 = wtan[i0], wtan[i1], wtan[i2]
            uv0, uv1, uv2 = uvs[i0], uvs[i1], uvs[i2]
            inv_area = 1.0 / area
            hand = t0[3]

            for py in range(min_y, max_y + 1):
                fy = py + 0.5
                row_off = py * width
                for px in range(min_x, max_x + 1):
                    fx = px + 0.5
                    w0 = ((x1 - fx) * (y2 - fy) - (x2 - fx) * (y1 - fy)) * inv_area
                    w1 = ((x2 - fx) * (y0 - fy) - (x0 - fx) * (y2 - fy)) * inv_area
                    w2 = 1.0 - w0 - w1
                    if w0 < 0.0 or w1 < 0.0 or w2 < 0.0:
                        continue
                    pz = w0 * z0 + w1 * z1 + w2 * z2
                    zidx = row_off + px
                    if pz >= zbuf[zidx]:
                        continue
                    zbuf[zidx] = pz

                    # Interpolated world normal & tangent
                    nx = w0 * n0[0] + w1 * n1[0] + w2 * n2[0]
                    ny = w0 * n0[1] + w1 * n1[1] + w2 * n2[1]
                    nz = w0 * n0[2] + w1 * n1[2] + w2 * n2[2]
                    n_len = math.sqrt(nx * nx + ny * ny + nz * nz)
                    if n_len > 1e-6:
                        nx /= n_len; ny /= n_len; nz /= n_len

                    if ts is not None:
                        uu = (w0 * uv0[0] + w1 * uv1[0] + w2 * uv2[0]) % 1.0
                        vv = clamp01(w0 * uv0[1] + w1 * uv1[1] + w2 * uv2[1])
                        tx_i = min(tw - 1, int(uu * tw))
                        ty_i = min(th - 1, int(vv * th))
                        to = (ty_i * tw + tx_i) * 3
                        ar = (t_alb[to] / 255.0) * bc_r
                        ag = (t_alb[to + 1] / 255.0) * bc_g
                        ab = (t_alb[to + 2] / 255.0) * bc_b
                        ao = t_orm[to] / 255.0
                        rough = clamp01((t_orm[to + 1] / 255.0) * r_fac)
                        metal = clamp01((t_orm[to + 2] / 255.0) * m_fac)

                        # Perturb normal using tangent-space normal map!
                        mnx = (t_nrm[to] / 255.0) * 2.0 - 1.0
                        mny = (t_nrm[to + 1] / 255.0) * 2.0 - 1.0
                        mnz = (t_nrm[to + 2] / 255.0) * 2.0 - 1.0
                        tx = w0 * t0[0] + w1 * t1[0] + w2 * t2[0]
                        ty = w0 * t0[1] + w1 * t1[1] + w2 * t2[1]
                        tz = w0 * t0[2] + w1 * t1[2] + w2 * t2[2]
                        tl = math.sqrt(tx * tx + ty * ty + tz * tz)
                        if tl > 1e-6:
                            tx /= tl; ty /= tl; tz /= tl
                            bx = (ny * tz - nz * ty) * hand
                            by = (nz * tx - nx * tz) * hand
                            bz = (nx * ty - ny * tx) * hand
                            pnx = tx * mnx + bx * mny + nx * mnz
                            pny = ty * mnx + by * mny + ny * mnz
                            pnz = tz * mnx + bz * mny + nz * mnz
                            pl = math.sqrt(pnx * pnx + pny * pny + pnz * pnz)
                            if pl > 1e-6:
                                nx = pnx / pl; ny = pny / pl; nz = pnz / pl
                    else:
                        ar, ag, ab = bc_r, bc_g, bc_b
                        ao = 1.0
                        rough = clamp01(r_fac)
                        metal = clamp01(m_fac)

                    # View direction from shaded fragment to camera
                    wx = w0 * p0[0] + w1 * p1[0] + w2 * p2[0]
                    wy = w0 * p0[1] + w1 * p1[1] + w2 * p2[1]
                    wz = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
                    vx = cam_pos[0] - wx
                    vy = cam_pos[1] - wy
                    vz = cam_pos[2] - wz
                    vl = math.sqrt(vx * vx + vy * vy + vz * vz)
                    if vl > 1e-6:
                        vx /= vl; vy /= vl; vz /= vl

                    # Diffuse & GGX-like specular lobes
                    nd_k = max(0.0, nx * l_key[0] + ny * l_key[1] + nz * l_key[2])
                    nd_r = max(0.0, nx * l_rim[0] + ny * l_rim[1] + nz * l_rim[2])
                    nd_f = max(0.0, nx * l_fill[0] + ny * l_fill[1] + nz * l_fill[2])

                    # Halfway vector for key light specular
                    hx = l_key[0] + vx; hy = l_key[1] + vy; hz = l_key[2] + vz
                    hl = math.sqrt(hx * hx + hy * hy + hz * hz)
                    nh_k = max(0.0, (nx * hx + ny * hy + nz * hz) / hl) if hl > 1e-6 else 0.0
                    shininess = 4.0 + (1.0 - rough) ** 2 * 96.0
                    spec_k = (nh_k ** shininess) * (0.18 + 0.82 * (1.0 - rough))

                    # Fresnel rim glow on metallic armor
                    nv = max(0.0, nx * vx + ny * vy + nz * vz)
                    fresnel = ((1.0 - nv) ** 3.2) * (0.25 + 0.65 * metal)

                    diff_w = 1.0 - metal * 0.72
                    spec_r = lerp(0.06, ar, metal)
                    spec_g = lerp(0.06, ag, metal)
                    spec_b = lerp(0.06, ab, metal)

                    # Ambient hemisphere (warm sky, dark obsidian bounce)
                    amb = (0.22 + 0.10 * max(0.0, ny)) * ao

                    cr = (
                        ar * diff_w * (amb + nd_k * l_key_col[0] * 0.85 + nd_f * l_fill_col[0] + nd_r * l_rim_col[0] * 0.45)
                        + spec_r * (spec_k * l_key_col[0] * 1.45 + fresnel * (l_rim_col[0] * 0.9 + 0.25))
                        + em_r
                    )
                    cg = (
                        ag * diff_w * (amb + nd_k * l_key_col[1] * 0.85 + nd_f * l_fill_col[1] + nd_r * l_rim_col[1] * 0.45)
                        + spec_g * (spec_k * l_key_col[1] * 1.45 + fresnel * (l_rim_col[1] * 0.9 + 0.22))
                        + em_g
                    )
                    cb = (
                        ab * diff_w * (amb + nd_k * l_key_col[2] * 0.85 + nd_f * l_fill_col[2] + nd_r * l_rim_col[2] * 0.45)
                        + spec_b * (spec_k * l_key_col[2] * 1.45 + fresnel * (l_rim_col[2] * 0.9 + 0.20))
                        + em_b
                    )

                    # Subtle ACES-like filmic tonemapping + gamma
                    def tm(c: float) -> int:
                        c = max(0.0, c)
                        mapped = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14)
                        return int(clamp01(mapped ** 0.92) * 255)

                    o = zidx * 3
                    rgb[o] = tm(cr)
                    rgb[o + 1] = tm(cg)
                    rgb[o + 2] = tm(cb)

    # Skin & draw base character meshes
    for prim in base_prims:
        wpos: List[Vec3] = []
        wnrm: List[Vec3] = []
        wtan: List[Vec4] = []
        for p, n, t, j4, w4 in zip(prim.positions, prim.normals, prim.tangents, prim.joints or [], prim.weights or []):
            px = py = pz = 0.0
            nx = ny = nz = 0.0
            tx = ty = tz = 0.0
            for ji, w in zip(j4, w4):
                if w <= 1e-5:
                    continue
                sm = skin_mats[ji]
                tp = mat4_transform_point(sm, p)
                tn = mat4_transform_normal(sm, n)
                tt = mat4_transform_normal(sm, (t[0], t[1], t[2]))
                px += w * tp[0]; py += w * tp[1]; pz += w * tp[2]
                nx += w * tn[0]; ny += w * tn[1]; nz += w * tn[2]
                tx += w * tt[0]; ty += w * tt[1]; tz += w * tt[2]
            wpos.append((px, py, pz))
            wnrm.append(vec3_norm((nx, ny, nz)))
            tn3 = vec3_norm((tx, ty, tz))
            wtan.append((tn3[0], tn3[1], tn3[2], t[3]))
        draw_prim(wpos, wnrm, wtan, prim.uvs, prim.indices, mat_by_name[prim.material_name])

    # Transform & draw active modular equipment nodes
    for eq_name, (parent_name, prims) in eq_map.items():
        if eq_name not in active_eq:
            continue
        pm = mat4_identity() if parent_name == "ROOT" else world_mats[JOINT_BY_NAME[parent_name]]
        for prim in prims:
            wpos = [mat4_transform_point(pm, p) for p in prim.positions]
            wnrm = [mat4_transform_normal(pm, n) for n in prim.normals]
            wtan = []
            for t in prim.tangents:
                tt = mat4_transform_normal(pm, (t[0], t[1], t[2]))
                wtan.append((tt[0], tt[1], tt[2], t[3]))
            draw_prim(wpos, wnrm, wtan, prim.uvs, prim.indices, mat_by_name[prim.material_name])

    return rgb


def stitch_grid(tiles: List[List[bytearray]], tile_w: int, tile_h: int, out_path: Path) -> int:
    rows = len(tiles)
    cols = len(tiles[0])
    W, H = cols * tile_w, rows * tile_h
    canvas = bytearray(W * H * 3)
    for r in range(rows):
        for c in range(cols):
            tile = tiles[r][c]
            for y in range(tile_h):
                s = y * tile_w * 3
                d = ((r * tile_h + y) * W + c * tile_w) * 3
                canvas[d : d + tile_w * 3] = tile[s : s + tile_w * 3]
    png = encode_png_rgb(W, H, canvas)
    out_path.write_bytes(png)
    return len(png)


# ---------------------------------------------------------------------------
# Main Build, Structural Validation & Visual Preview Pipeline
# ---------------------------------------------------------------------------

def main() -> None:
    OUT_MODELS_DIR.mkdir(parents=True, exist_ok=True)
    OUT_PREVIEWS_DIR.mkdir(parents=True, exist_ok=True)

    print("Generating embedded 384/256/192 PBR texture sets (BaseColor + Normal + ORM)...")
    ts_face = generate_face_skin_textures(384)
    ts_body = generate_body_skin_textures(192)
    ts_hair = generate_hair_textures(192)
    ts_bronze = generate_weathered_bronze_textures(384, include_cuirass_sculpt=False)
    ts_cuirass = generate_weathered_bronze_textures(384, include_cuirass_sculpt=True)
    ts_tunic = generate_tunic_leather_textures(256)
    ts_leather = generate_leather_strap_textures(192)
    ts_obsidian = generate_obsidian_stone_textures(256)

    materials = [
        TexMaterialSpec("mat_warrior_face_skin", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_face, normal_scale=0.85),
        TexMaterialSpec("mat_warrior_body_skin", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_body, normal_scale=0.75),
        TexMaterialSpec("mat_warrior_hair", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_hair, normal_scale=1.0),
        TexMaterialSpec("mat_cuirass_primary", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_cuirass, normal_scale=1.20),
        TexMaterialSpec("mat_armor_primary", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_bronze, normal_scale=1.15),
        TexMaterialSpec("mat_armor_accent", (1.08, 1.02, 0.88, 1.0), metallic=1.0, roughness=0.85, texture_set=ts_bronze, normal_scale=1.10),
        TexMaterialSpec("mat_warrior_tunic", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, double_sided=True, texture_set=ts_tunic, normal_scale=1.0),
        TexMaterialSpec("mat_warrior_leather", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_leather, normal_scale=1.0),
        TexMaterialSpec("mat_cape", (0.58, 0.11, 0.13, 1.0), metallic=0.05, roughness=0.84, double_sided=True, texture_set=ts_tunic, normal_scale=0.8),
        TexMaterialSpec("mat_aura", (0.96, 0.78, 0.24, 1.0), metallic=0.2, roughness=0.25, emissive=(0.68, 0.54, 0.16)),
        TexMaterialSpec("mat_pedestal_stone", (1.0, 1.0, 1.0, 1.0), metallic=1.0, roughness=1.0, texture_set=ts_obsidian, normal_scale=1.1),
        TexMaterialSpec("mat_pedestal_ring", (0.94, 0.76, 0.30, 1.0), metallic=0.92, roughness=0.28, emissive=(0.18, 0.14, 0.04), texture_set=ts_bronze),
    ]
    mat_by_name = {m.name: m for m in materials}

    print("Sculpting Level 3 Warrior anatomy, 5-finger hands & layered bronze armour...")
    base_prims = build_warrior_base_body()
    eq_map = build_warrior_equipment_nodes()

    builder = TexturedGltfBuilder(
        generator="Project Beast Mode Ascension 4.0 Phase 7.1A Warrior Vertical Slice Pipeline"
    )
    for m in materials:
        builder.add_material(m)

    joint_node_indices: List[int] = []
    for j in SKELETON_JOINTS:
        idx = builder.add_node(GltfNode(name=j.name, translation=joint_local_offset(j)), is_root=False)
        joint_node_indices.append(idx)
    for j in SKELETON_JOINTS:
        if j.parent is not None:
            builder.nodes[joint_node_indices[j.parent]].children.append(joint_node_indices[j.index])

    base_mesh_idx = builder.add_mesh("warrior_rank3_body_mesh", base_prims)
    skin_idx = builder.add_skin(
        "warrior_rank3_skin",
        joint_node_indices,
        joint_node_indices[0],
        compute_inverse_bind_matrices(),
    )
    body_node_idx = builder.add_node(
        GltfNode(name="warrior_rank3_body", mesh_index=base_mesh_idx, skin_index=skin_idx),
        is_root=False,
    )
    root_node_idx = builder.add_node(
        GltfNode(name="warrior_rank3_root", children=[joint_node_indices[0], body_node_idx]),
        is_root=True,
    )

    for eq_name, (parent_name, prims) in eq_map.items():
        m_idx = builder.add_mesh(f"{eq_name}_mesh", prims)
        n_idx = builder.add_node(GltfNode(name=eq_name, mesh_index=m_idx), is_root=False)
        if parent_name == "ROOT":
            builder.nodes[root_node_idx].children.append(n_idx)
        else:
            builder.nodes[joint_node_indices[JOINT_BY_NAME[parent_name]]].children.append(n_idx)

    for clip_name, tracks in build_all_clip_tracks(joint_node_indices):
        builder.add_animation(clip_name, tracks)

    glb_bytes = builder.build_glb()
    OUT_GLB_PATH.write_bytes(glb_bytes)

    # Structural validation of the generated GLB binary
    magic, ver, total_len = struct.unpack_from("<III", glb_bytes, 0)
    assert magic == 0x46546C67 and ver == 2 and total_len == len(glb_bytes)
    j_len, j_type = struct.unpack_from("<II", glb_bytes, 12)
    assert j_type == 0x4E4F534A
    doc = json.loads(glb_bytes[20 : 20 + j_len].decode("utf-8").strip())
    assert len(doc["skins"][0]["joints"]) == 21
    assert len(doc["animations"]) == 9
    assert len(doc["images"]) >= 18  # 7 TextureSets x 3 PBR maps = 21 embedded PNGs!
    assert len(doc["textures"]) >= 18

    total_tris = builder.total_triangles()
    summary = {
        "assetPath": "models/characters/warrior_rank3_vertical_slice.glb",
        "fileSizeBytes": len(glb_bytes),
        "fileSizeKiB": round(len(glb_bytes) / 1024.0, 2),
        "triangleCount": total_tris,
        "skinnedJointCount": len(SKELETON_JOINTS),
        "equipmentNodeCount": len(eq_map),
        "animationClipCount": len(doc["animations"]),
        "embeddedImageCount": len(doc["images"]),
        "materialCount": len(doc["materials"]),
        "textureSets": [ts.name for ts in (ts_face, ts_body, ts_hair, ts_bronze, ts_tunic, ts_leather, ts_obsidian)],
    }
    (OUT_PREVIEWS_DIR / "warrior_vertical_slice_metrics.json").write_text(
        json.dumps(summary, indent=2), encoding="utf-8"
    )
    print(f"Built {OUT_GLB_PATH.name}: {total_tris} tris, {len(glb_bytes)/1024:.1f} KiB, {len(doc['images'])} embedded PBR maps.")

    # Level 3 Warrior active equipment set (matches portrait!)
    lvl3_eq = {
        "equip_pedestal",
        "equip_chestplate",
        "equip_pauldron_l",
        "equip_pauldron_r",
        "equip_gauntlet_l",
        "equip_gauntlet_r",
        "equip_greave_l",
        "equip_greave_r",
    }

    print("Rendering 4-view turnaround (Front, 3/4 Hero, Side, Rear)...")
    t_front = render_pbr_tile(300, 420, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.25, yaw_deg=0.0, pitch_deg=5.0, cam_dist=2.85, target=(0.0, 0.90, 0.0))
    t_34 = render_pbr_tile(300, 420, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.25, yaw_deg=26.0, pitch_deg=6.0, cam_dist=2.85, target=(0.0, 0.90, 0.0))
    t_side = render_pbr_tile(300, 420, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.25, yaw_deg=90.0, pitch_deg=5.0, cam_dist=2.85, target=(0.0, 0.90, 0.0))
    t_rear = render_pbr_tile(300, 420, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.25, yaw_deg=180.0, pitch_deg=6.0, cam_dist=2.85, target=(0.0, 0.90, 0.0))
    stitch_grid([[t_front, t_34, t_side, t_rear]], 300, 420, OUT_PREVIEWS_DIR / "warrior_v71a_turnaround_4view.png")

    print("Rendering Face & Armour close-up inspection sheet...")
    c_face = render_pbr_tile(360, 360, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.15, yaw_deg=10.0, pitch_deg=3.0, cam_dist=0.78, target=(0.0, 1.63, 0.02), fov_scale=1.55)
    c_armour = render_pbr_tile(360, 360, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.25, yaw_deg=22.0, pitch_deg=8.0, cam_dist=1.35, target=(0.0, 1.18, 0.02), fov_scale=1.35)
    c_hands = render_pbr_tile(360, 360, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", 0.25, yaw_deg=32.0, pitch_deg=6.0, cam_dist=1.25, target=(0.08, 0.84, 0.02), fov_scale=1.35)
    stitch_grid([[c_face, c_armour, c_hands]], 360, 360, OUT_PREVIEWS_DIR / "warrior_v71a_closeups_face_armour.png")

    print("Rendering Idle & Victory skeletal animation strips...")
    idle_strip = [
        render_pbr_tile(240, 340, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_breathing", ph, yaw_deg=18.0, pitch_deg=6.0, cam_dist=2.95, target=(0.0, 0.92, 0.0))
        for ph in (0.0, 0.25, 0.50, 0.75)
    ]
    vic_strip = [
        render_pbr_tile(240, 340, mat_by_name, base_prims, eq_map, lvl3_eq, "victory_celebration", ph, yaw_deg=18.0, pitch_deg=6.0, cam_dist=3.05, target=(0.0, 0.95, 0.0))
        for ph in (0.0, 0.28, 0.52, 0.85)
    ]
    stitch_grid([idle_strip, vic_strip], 240, 340, OUT_PREVIEWS_DIR / "warrior_v71a_anim_idle_victory.png")

    print("Rendering dramatic Obsidian Sanctuary Chamber hero composition...")
    hero = render_pbr_tile(520, 680, mat_by_name, base_prims, eq_map, lvl3_eq, "idle_heroic_shift", 0.22, yaw_deg=20.0, pitch_deg=7.0, cam_dist=2.72, target=(0.0, 0.92, 0.0), fov_scale=1.22)
    (OUT_PREVIEWS_DIR / "warrior_v71a_chamber_preview.png").write_bytes(encode_png_rgb(520, 680, hero))

    print("Done! All Level 3 Warrior vertical slice assets & PBR previews generated.")


if __name__ == "__main__":
    main()
