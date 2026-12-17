#!/usr/bin/env python3
"""
PROJECT BEAST MODE — ASCENSION 4.0 (Phase 7.1B — Pass 2 Studio Refinement)
Professional Blender 4.2 LTS + CC0 MakeHuman hm08 + Poly Haven CC0 Photo-Scanned PBR
Level 3 Warrior 3D Character Asset Pipeline.

License & Provenance:
- This authoring script: MIT License (Project Beast Mode, Author: Sankerth / @Sankeerth28).
- Base anatomical human mesh (`base.obj`), morph targets, high-poly eyeballs (`high-poly.obj`,
  `brown_eye.png`), and 53-bone Game Engine Rig/Weights: MakeHuman / MPFB2 — CC0 1.0 Public Domain.
- Photo-scanned PBR materials (`metal_plate_02`, `brown_leather`, `cotton_jersey`, `castle_wall_slates`):
  Poly Haven — CC0 1.0 Public Domain.
- Zero GPL code is included in the repository or runtime APK.

Usage (headless Blender 4.2 LTS):
  blender --background --python scripts/ascension_character_3d_pipeline/build_warrior_blender.py
"""

import bpy
import bmesh
import gzip
import json
import math
import os
import tempfile
import numpy as np
from mathutils import Vector, Matrix, Euler

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
WORK_ROOT = os.environ.get("BEAST_WORK_DIR", os.path.join(tempfile.gettempdir(), "beast_mode_3d_work"))
MPFB_DATA = os.environ.get("MPFB_DATA_DIR", os.path.join(WORK_ROOT, "mpfb2", "src", "mpfb", "data"))
CC0_ASSETS = os.environ.get("CC0_ASSETS_DIR", os.path.join(WORK_ROOT, "cc0_assets"))
WORK_TEX_DIR = os.environ.get("WARRIOR_WORK_TEX_DIR", os.path.join(WORK_ROOT, "warrior_baked_tex_v2"))
OUT_DIR_ASSETS = os.environ.get("WARRIOR_OUT_BLEND_DIR", os.path.join(REPO_ROOT, "assets_src", "characters"))
OUT_DIR_GLB = os.environ.get("WARRIOR_OUT_GLB_DIR", os.path.join(REPO_ROOT, "app", "src", "main", "assets", "models", "characters"))
OUT_GLB = os.path.join(OUT_DIR_GLB, "warrior_rank3_vertical_slice.glb")
OUT_BLEND = os.path.join(OUT_DIR_ASSETS, "warrior_rank3_source.blend")

os.makedirs(WORK_TEX_DIR, exist_ok=True)
os.makedirs(os.path.dirname(OUT_GLB), exist_ok=True)
os.makedirs(os.path.dirname(OUT_BLEND), exist_ok=True)


# ─────────────────────────────────────────────────────────────────────────────
# 1. LOAD & MORPH CC0 MAKEHUMAN hm08 ANATOMICAL HUMAN MESH
# ─────────────────────────────────────────────────────────────────────────────

def load_obj_raw(filepath):
    verts, uvs, faces_v, faces_uv = [], [], [], []
    with open(filepath, "r", encoding="utf-8") as f:
        for line in f:
            if line.startswith("v "):
                p = line.split()
                verts.append([float(p[1]), float(p[2]), float(p[3])])
            elif line.startswith("vt "):
                p = line.split()
                uvs.append([float(p[1]), float(p[2])])
            elif line.startswith("f "):
                toks = line.split()[1:]
                fv, fuv = [], []
                for t in toks:
                    sp = t.split("/")
                    fv.append(int(sp[0]) - 1)
                    fuv.append(int(sp[1]) - 1 if len(sp) > 1 and sp[1] else -1)
                faces_v.append(fv)
                faces_uv.append(fuv)
    return np.array(verts, dtype=np.float64), np.array(uvs, dtype=np.float64), faces_v, faces_uv


def apply_mh_target(V, rel_path, weight):
    full = os.path.join(MPFB_DATA, "targets", rel_path)
    if not os.path.exists(full):
        return
    with gzip.open(full, "rt", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            p = line.split()
            idx = int(p[0])
            V[idx, 0] += float(p[1]) * weight
            V[idx, 1] += float(p[2]) * weight
            V[idx, 2] += float(p[3]) * weight


def mh_to_blender_coords(V_mh, y_ground, scale=0.106):
    out = np.empty_like(V_mh)
    out[:, 0] = V_mh[:, 0] * scale
    out[:, 1] = -V_mh[:, 2] * scale
    out[:, 2] = (V_mh[:, 1] - y_ground) * scale
    return out


def build_morphed_hm08():
    V_raw, UVs, faces_v, faces_uv = load_obj_raw(os.path.join(MPFB_DATA, "3dobjs/base.obj"))
    vgroups = json.load(open(os.path.join(MPFB_DATA, "mesh_metadata/basemesh_vertex_groups.json")))

    morphs = [
        ("macrodetails/universal-male-young-maxmuscle-averageweight.target.gz", 0.78),
        ("macrodetails/universal-male-young-averagemuscle-averageweight.target.gz", 0.22),
        ("macrodetails/caucasian-male-young.target.gz", 0.65),
        ("macrodetails/asian-male-young.target.gz", 0.35),
        ("macrodetails/proportions/male-young-maxmuscle-averageweight-idealproportions.target.gz", 0.78),
        ("head/head-fat-decr.target.gz", 0.48),
        ("head/head-rectangular.target.gz", 0.34),
        ("forehead/forehead-temple-incr.target.gz", 0.26),
        ("chin/chin-bones-incr.target.gz", 0.68),
        ("chin/chin-width-incr.target.gz", 0.46),
        ("chin/chin-prominent-incr.target.gz", 0.42),
        ("chin/chin-height-incr.target.gz", 0.14),
        ("cheek/l-cheek-bones-incr.target.gz", 0.50),
        ("cheek/r-cheek-bones-incr.target.gz", 0.50),
        ("cheek/l-cheek-volume-decr.target.gz", 0.30),
        ("cheek/r-cheek-volume-decr.target.gz", 0.30),
        ("eyebrows/eyebrows-angle-down.target.gz", 0.72),
        ("eyebrows/eyebrows-trans-down.target.gz", 0.55),
        ("eyebrows/eyebrows-trans-forward.target.gz", 0.48),
        ("eyes/l-eye-height1-decr.target.gz", 0.38),
        ("eyes/r-eye-height1-decr.target.gz", 0.38),
        ("eyes/l-eye-height2-decr.target.gz", 0.34),
        ("eyes/r-eye-height2-decr.target.gz", 0.34),
        ("eyes/l-eye-eyefold-down.target.gz", 0.45),
        ("eyes/r-eye-eyefold-down.target.gz", 0.45),
        ("nose/nose-greek-incr.target.gz", 0.44),
        ("torso/measure-shoulder-dist-incr.target.gz", 0.44),
        ("arms/l-upperarm-muscle-incr.target.gz", 0.38),
        ("arms/r-upperarm-muscle-incr.target.gz", 0.38),
        ("arms/l-lowerarm-muscle-incr.target.gz", 0.42),
        ("arms/r-lowerarm-muscle-incr.target.gz", 0.42),
        ("legs/l-lowerleg-muscle-incr.target.gz", 0.32),
        ("legs/r-lowerleg-muscle-incr.target.gz", 0.32),
    ]
    for rel, w in morphs:
        apply_mh_target(V_raw, rel, w)

    body_set = set()
    for a, b in vgroups["body"]:
        body_set.update(range(a, b + 1))
    body_indices = sorted(body_set)
    y_ground = float(V_raw[body_indices, 1].min())
    # Lift body +0.020m so thick sculpted Warrior boot soles rest cleanly on Z = 0.000
    V_bl = mh_to_blender_coords(V_raw, y_ground=y_ground, scale=0.106)
    V_bl[:, 2] += 0.018

    # Keep natural clean hm08 anatomical lips (zero synthetic wavy crease)
    return V_raw, V_bl, UVs, faces_v, faces_uv, vgroups, body_set


def fit_mhclo_mesh(mhclo_path, obj_path, V_base_bl):
    _, obj_uvs, obj_fv, obj_fuv = load_obj_raw(obj_path)
    x_sc = y_sc = z_sc = None
    mappings = []
    in_verts = False
    with open(mhclo_path, "r", encoding="utf-8") as f:
        for raw in f:
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split()
            if parts[0] == "x_scale":
                x_sc = (int(parts[1]), int(parts[2]), float(parts[3]))
            elif parts[0] == "y_scale":
                y_sc = (int(parts[1]), int(parts[2]), float(parts[3]))
            elif parts[0] == "z_scale":
                z_sc = (int(parts[1]), int(parts[2]), float(parts[3]))
            elif parts[0] == "verts":
                in_verts = True
            elif in_verts:
                if len(parts) == 1:
                    mappings.append(("exact", int(parts[0])))
                elif len(parts) >= 9:
                    mappings.append((
                        "bary",
                        int(parts[0]), int(parts[1]), int(parts[2]),
                        float(parts[3]), float(parts[4]), float(parts[5]),
                        float(parts[6]), float(parts[7]), float(parts[8]),
                    ))
    sx = abs(V_base_bl[x_sc[1], 0] - V_base_bl[x_sc[0], 0]) / x_sc[2]
    sy_bl = abs(V_base_bl[z_sc[1], 1] - V_base_bl[z_sc[0], 1]) / z_sc[2]
    sz_bl = abs(V_base_bl[y_sc[1], 2] - V_base_bl[y_sc[0], 2]) / y_sc[2]

    out_v = np.zeros((len(mappings), 3), dtype=np.float64)
    for i, m in enumerate(mappings):
        if m[0] == "exact":
            out_v[i] = V_base_bl[m[1]]
        else:
            _, i0, i1, i2, w0, w1, w2, ox, oy, oz = m
            base_p = w0 * V_base_bl[i0] + w1 * V_base_bl[i1] + w2 * V_base_bl[i2]
            out_v[i] = base_p + np.array([ox * sx, -oz * sy_bl, oy * sz_bl])
    return out_v, obj_uvs, obj_fv, obj_fuv


def create_mesh_object(name, verts_np, faces_v, uvs_np=None, faces_uv=None):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts_np.tolist(), [], faces_v)
    mesh.update()
    if uvs_np is not None and faces_uv is not None and len(uvs_np) > 0:
        uv_layer = mesh.uv_layers.new(name="UVMap")
        for poly, fuv in zip(mesh.polygons, faces_uv):
            for li, uvi in zip(poly.loop_indices, fuv):
                if 0 <= uvi < len(uvs_np):
                    uv_layer.data[li].uv = (float(uvs_np[uvi][0]), float(uvs_np[uvi][1]))
    for poly in mesh.polygons:
        poly.use_smooth = True
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    return obj


def strip_outer_cornea_shells(eyes_obj):
    """
    MakeHuman high-poly eyes contain two nested shells per eye:
    - Outer 256-vert transparent cornea shell (turns opaque white under JPEG/non-alpha glTF!)
    - Inner 276-vert iris + pupil + sclera eyeball
    Removing the outer 256-vert shells reveals crisp dark brown irises & sclera with glossy clearcoat.
    """
    bm = bmesh.new()
    bm.from_mesh(eyes_obj.data)
    bm.verts.ensure_lookup_table()
    visited = set()
    to_delete = []
    for v in bm.verts:
        if v.index in visited:
            continue
        stack = [v]
        comp = []
        while stack:
            cur = stack.pop()
            if cur.index in visited:
                continue
            visited.add(cur.index)
            comp.append(cur)
            for e in cur.link_edges:
                ov = e.other_vert(cur)
                if ov.index not in visited:
                    stack.append(ov)
        if len(comp) == 256:
            to_delete.extend(comp)
    if to_delete:
        bmesh.ops.delete(bm, geom=to_delete, context="VERTS")
    bm.normal_update()
    bm.to_mesh(eyes_obj.data)
    bm.free()
    eyes_obj.data.update()


# ─────────────────────────────────────────────────────────────────────────────
# 2. PRE-TINTED DIRECT-EXPORT GLTF 2.0 CC0 PBR TEXTURE GENERATOR (512x512)
# ─────────────────────────────────────────────────────────────────────────────

def load_img(path, colorspace="sRGB"):
    img = bpy.data.images.load(path, check_existing=True)
    img.colorspace_settings.name = colorspace
    return img


def resize_and_tint_pbr_set(
    out_prefix,
    pbr_subdir,
    src_prefix,
    tint_rgb,
    contrast=1.0,
    brightness=1.0,
    rough_min=0.35,
    rough_max=0.65,
    metallic_val=0.0,
    target_size=512,
):
    """
    Downsample Poly Haven CC0 1K maps to crisp 512x512 and pre-bake the exact artistic albedo tint
    + AO depth + ORM (R=AO, G=Roughness, B=Metallic) directly into standalone PNGs.
    Because glTF 2.0 exports direct ImageTexture->BSDF links identically across Cycles and Filament,
    this guarantees ZERO washed-out/white material mismatches and keeps the GLB mobile-lean!
    """
    base_dir = os.path.join(CC0_ASSETS, "pbr", pbr_subdir)

    def read_resized(path, size):
        img = bpy.data.images.load(path)
        if img.size[0] != size or img.size[1] != size:
            img.scale(size, size)
        arr = np.array(img.pixels[:], dtype=np.float32).reshape(size, size, 4)
        bpy.data.images.remove(img)
        return arr

    def write_png(arr, path):
        h, w, _ = arr.shape
        img = bpy.data.images.new("_tmp_pbr_out", width=w, height=h, alpha=False)
        img.pixels = np.clip(arr, 0.0, 1.0).ravel()
        img.filepath_raw = path
        img.file_format = "PNG"
        img.save()
        bpy.data.images.remove(img)
        return path

    diff = read_resized(os.path.join(base_dir, f"{src_prefix}_Diffuse.jpg"), target_size)
    arm = read_resized(os.path.join(base_dir, f"{src_prefix}_arm.jpg"), target_size)
    nor = read_resized(os.path.join(base_dir, f"{src_prefix}_nor_gl.jpg"), target_size)

    # Convert diffuse luminance/variation with exact artistic tint & crevice AO
    rgb = diff[:, :, :3]
    lum = 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]
    lum = np.clip((lum - 0.5) * contrast + 0.5, 0.18, 1.0)
    ao = np.clip(arm[:, :, 0], 0.25, 1.0)
    ao_factor = 0.62 + 0.38 * ao

    tinted = np.ones((target_size, target_size, 4), dtype=np.float32)
    for ch in range(3):
        # Blend normalized texture detail with exact linear/sRGB tint
        base_ch = (0.35 * rgb[:, :, ch] + 0.65 * lum) * tint_rgb[ch] * brightness * ao_factor
        tinted[:, :, ch] = np.clip(base_ch, 0.0, 1.0)

    # Pack glTF 2.0 standard ORM: R=AO, G=Roughness, B=Metallic
    orm = np.ones((target_size, target_size, 4), dtype=np.float32)
    orm[:, :, 0] = ao
    orm[:, :, 1] = np.clip(rough_min + arm[:, :, 1] * (rough_max - rough_min), 0.08, 0.96)
    orm[:, :, 2] = metallic_val

    diff_path = write_png(tinted, os.path.join(WORK_TEX_DIR, f"{out_prefix}_diff.png"))
    orm_path = write_png(orm, os.path.join(WORK_TEX_DIR, f"{out_prefix}_orm.png"))
    nor_path = write_png(nor, os.path.join(WORK_TEX_DIR, f"{out_prefix}_nor.png"))
    return diff_path, orm_path, nor_path


def make_direct_gltf_pbr_material(name, diff_path, orm_path, nor_path, metallic=0.0, normal_strength=0.85, uv_scale=(2.2, 2.2, 2.2)):
    """Build clean glTF 2.0-native Principled BSDF material with direct ImageTexture sockets."""
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()

    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Metallic"].default_value = metallic
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    tc = nt.nodes.new("ShaderNodeTexCoord")
    mp = nt.nodes.new("ShaderNodeMapping")
    mp.inputs["Scale"].default_value = uv_scale
    nt.links.new(tc.outputs["UV"], mp.inputs["Vector"])

    td = nt.nodes.new("ShaderNodeTexImage")
    td.image = load_img(diff_path, "sRGB")
    nt.links.new(mp.outputs["Vector"], td.inputs["Vector"])
    nt.links.new(td.outputs["Color"], bsdf.inputs["Base Color"])

    torm = nt.nodes.new("ShaderNodeTexImage")
    torm.image = load_img(orm_path, "Non-Color")
    nt.links.new(mp.outputs["Vector"], torm.inputs["Vector"])
    sep = nt.nodes.new("ShaderNodeSeparateColor")
    nt.links.new(torm.outputs["Color"], sep.inputs["Color"])
    nt.links.new(sep.outputs["Green"], bsdf.inputs["Roughness"])
    if metallic > 0.0:
        nt.links.new(sep.outputs["Blue"], bsdf.inputs["Metallic"])

    tn = nt.nodes.new("ShaderNodeTexImage")
    tn.image = load_img(nor_path, "Non-Color")
    nt.links.new(mp.outputs["Vector"], tn.inputs["Vector"])
    nm = nt.nodes.new("ShaderNodeNormalMap")
    nm.inputs["Strength"].default_value = normal_strength
    nt.links.new(tn.outputs["Color"], nm.inputs["Color"])
    nt.links.new(nm.outputs["Normal"], bsdf.inputs["Normal"])

    return mat


def make_eye_material():
    # Pre-flatten brown_eye.png over dark natural sclera so JPEG/glTF never shows white alpha fringe
    src = bpy.data.images.load(os.path.join(CC0_ASSETS, "eyes/brown_eye.png"))
    w, h = 512, 512
    src.scale(w, h)
    px = np.array(src.pixels[:], dtype=np.float32).reshape(h, w, 4)
    bpy.data.images.remove(src)
    # Composite over natural warm sclera & shift iris to deep natural espresso-brown (no red cast!)
    sclera_bg = np.array([0.82, 0.80, 0.78], dtype=np.float32)
    alpha = px[:, :, 3:4]
    rgb = px[:, :, :3] * alpha + sclera_bg * (1.0 - alpha)
    # Identify darker iris pixels (where luminance < 0.65) and shift red-brown toward rich dark espresso-umber
    lum = 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]
    iris_mask = np.clip((0.68 - lum) / 0.28, 0.0, 1.0)[:, :, None]
    espresso_rgb = np.stack([
        rgb[:, :, 0] * 0.44 + lum * 0.16,
        rgb[:, :, 1] * 0.46 + lum * 0.14,
        rgb[:, :, 2] * 0.48 + lum * 0.11,
    ], axis=-1)
    final_rgb = rgb * (1.0 - iris_mask) + espresso_rgb * iris_mask
    out_arr = np.ones((h, w, 4), dtype=np.float32)
    out_arr[:, :, :3] = np.clip(final_rgb * 0.94, 0.0, 1.0)
    eye_png = os.path.join(WORK_TEX_DIR, "warrior_eye_brown.png")
    img = bpy.data.images.new("_eye_out", width=w, height=h, alpha=False)
    img.pixels = out_arr.ravel()
    img.filepath_raw = eye_png
    img.file_format = "PNG"
    img.save()
    bpy.data.images.remove(img)

    mat = bpy.data.materials.new("mat_warrior_eyes")
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Metallic"].default_value = 0.0
    bsdf.inputs["Roughness"].default_value = 0.07
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = load_img(eye_png, "sRGB")
    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def build_greek_meander_band_texture(out_path, bg_rgb=(24, 26, 32), fg_rgb=(118, 102, 74)):
    W, H = 512, 128
    img = bpy.data.images.new("_MeanderTex2", width=W, height=H, alpha=False)
    arr = np.zeros((H, W, 4), dtype=np.float32)
    arr[:, :, 0] = bg_rgb[0] / 255.0
    arr[:, :, 1] = bg_rgb[1] / 255.0
    arr[:, :, 2] = bg_rgb[2] / 255.0
    arr[:, :, 3] = 1.0

    yy, xx = np.mgrid[0:H, 0:W]
    weave = 0.018 * np.sin(xx * 0.9) * np.sin(yy * 0.9)
    for c in range(3):
        arr[:, :, c] = np.clip(arr[:, :, c] + weave, 0, 1)

    fg = np.array([fg_rgb[0] / 255.0, fg_rgb[1] / 255.0, fg_rgb[2] / 255.0], dtype=np.float32)
    arr[14:20, :, :3] = fg
    arr[H - 20:H - 14, :, :3] = fg
    cell = 64
    for rep in range(W // cell):
        x0 = rep * cell
        arr[28:35, x0 + 6:x0 + 58, :3] = fg
        arr[92:99, x0 + 6:x0 + 44, :3] = fg
        arr[28:99, x0 + 51:x0 + 58, :3] = fg
        arr[48:99, x0 + 6:x0 + 13, :3] = fg
        arr[48:55, x0 + 6:x0 + 38, :3] = fg
        arr[48:79, x0 + 31:x0 + 38, :3] = fg
        arr[72:79, x0 + 19:x0 + 38, :3] = fg
        arr[62:79, x0 + 19:x0 + 26, :3] = fg
        arr[92:99, x0:x0 + 13, :3] = fg
        arr[92:99, x0 + 51:x0 + 64, :3] = fg

    img.pixels = arr.ravel()
    img.filepath_raw = out_path
    img.file_format = "PNG"
    img.save()
    bpy.data.images.remove(img)
    return out_path


def make_meander_tunic_material(name, tex_path, cloth_nor_path):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Metallic"].default_value = 0.05
    bsdf.inputs["Roughness"].default_value = 0.84
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = load_img(tex_path, "sRGB")
    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])

    tc = nt.nodes.new("ShaderNodeTexCoord")
    mp = nt.nodes.new("ShaderNodeMapping")
    mp.inputs["Scale"].default_value = (4.0, 2.0, 1.0)
    nt.links.new(tc.outputs["UV"], mp.inputs["Vector"])
    tn = nt.nodes.new("ShaderNodeTexImage")
    tn.image = load_img(cloth_nor_path, "Non-Color")
    nt.links.new(mp.outputs["Vector"], tn.inputs["Vector"])
    nm = nt.nodes.new("ShaderNodeNormalMap")
    nm.inputs["Strength"].default_value = 0.45
    nt.links.new(tn.outputs["Color"], nm.inputs["Color"])
    nt.links.new(nm.outputs["Normal"], bsdf.inputs["Normal"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def make_simple_pbr_material(name, rgba, metallic=0.85, roughness=0.32, emissive=(0.0, 0.0, 0.0), emissive_strength=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    if emissive_strength > 0.0 and "Emission Color" in bsdf.inputs:
        bsdf.inputs["Emission Color"].default_value = (emissive[0], emissive[1], emissive[2], 1.0)
        bsdf.inputs["Emission Strength"].default_value = emissive_strength
    return mat


def bake_warrior_skin_textures(body_obj, head_pos, eye_l, eye_r):
    """
    Bake 1024x1024 realistic athletic Warrior skin Diffuse + Roughness + Normal maps
    onto MakeHuman hm08 UVs with crisp feathered eyebrows, rich 3-day jawline/chin/mustache
    stubble, natural buzz-cut hairline fade, and matte athletic skin pore detail.
    """
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    requested_dev = os.environ.get("BEAST_CYCLES_DEVICE", "AUTO").upper()
    scene.cycles.device = "CPU"
    if requested_dev in ("AUTO", "OPTIX", "CUDA"):
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            for backend in (("OPTIX", "CUDA") if requested_dev in ("AUTO", "OPTIX") else ("CUDA",)):
                try:
                    prefs.compute_device_type = backend
                    prefs.get_devices()
                    gpus = [d for d in prefs.devices if d.type == backend]
                    if gpus:
                        for d in prefs.devices:
                            d.use = (d.type == backend)
                        scene.cycles.device = "GPU"
                        break
                except Exception:
                    continue
        except Exception:
            scene.cycles.device = "CPU"
    scene.cycles.samples = 16
    scene.cycles.use_denoising = False

    bake_mat = bpy.data.materials.new("_TempSkinBakeV2")
    bake_mat.use_nodes = True
    nt = bake_mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    tex_lips = nt.nodes.new("ShaderNodeTexImage")
    tex_lips.image = load_img(os.path.join(MPFB_DATA, "textures/mpfb_lips.jpg"), "Non-Color")
    tex_lids = nt.nodes.new("ShaderNodeTexImage")
    tex_lids.image = load_img(os.path.join(MPFB_DATA, "textures/mpfb_eyelids.jpg"), "Non-Color")
    tex_ears = nt.nodes.new("ShaderNodeTexImage")
    tex_ears.image = load_img(os.path.join(MPFB_DATA, "textures/mpfb_ears.jpg"), "Non-Color")

    tc = nt.nodes.new("ShaderNodeTexCoord")
    noise_macro = nt.nodes.new("ShaderNodeTexNoise")
    noise_macro.inputs["Scale"].default_value = 16.0
    noise_macro.inputs["Detail"].default_value = 6.0
    noise_macro.inputs["Roughness"].default_value = 0.62
    nt.links.new(tc.outputs["Object"], noise_macro.inputs["Vector"])

    noise_pores = nt.nodes.new("ShaderNodeTexNoise")
    noise_pores.inputs["Scale"].default_value = 280.0
    noise_pores.inputs["Detail"].default_value = 8.0
    noise_pores.inputs["Roughness"].default_value = 0.72
    nt.links.new(tc.outputs["Object"], noise_pores.inputs["Vector"])

    # Warm olive-tan athletic warrior skin (linear space, matching img_warrior_warrior_1796558811456.jpg)
    mix_skin = nt.nodes.new("ShaderNodeMix")
    mix_skin.data_type = "RGBA"
    mix_skin.inputs["A"].default_value = (0.31, 0.175, 0.115, 1.0)
    mix_skin.inputs["B"].default_value = (0.44, 0.26, 0.175, 1.0)
    nt.links.new(noise_macro.outputs["Fac"], mix_skin.inputs["Factor"])

    # Natural muted lip tone
    mix_lips = nt.nodes.new("ShaderNodeMix")
    mix_lips.data_type = "RGBA"
    mix_lips.inputs["B"].default_value = (0.24, 0.10, 0.088, 1.0)
    nt.links.new(tex_lips.outputs["Color"], mix_lips.inputs["Factor"])
    nt.links.new(mix_skin.outputs["Result"], mix_lips.inputs["A"])

    # Deepened lash line & eyelid crease for intense heroic gaze
    mix_lids = nt.nodes.new("ShaderNodeMix")
    mix_lids.data_type = "RGBA"
    mix_lids.blend_type = "MULTIPLY"
    mix_lids.inputs["B"].default_value = (0.42, 0.34, 0.31, 1.0)
    nt.links.new(tex_lids.outputs["Color"], mix_lids.inputs["Factor"])
    nt.links.new(mix_lips.outputs["Result"], mix_lids.inputs["A"])

    # Ear shading
    mix_ears = nt.nodes.new("ShaderNodeMix")
    mix_ears.data_type = "RGBA"
    mix_ears.inputs["B"].default_value = (0.33, 0.175, 0.115, 1.0)
    nt.links.new(tex_ears.outputs["Color"], mix_ears.inputs["Factor"])
    nt.links.new(mix_lids.outputs["Result"], mix_ears.inputs["A"])

    # Subtle ambient occlusion in anatomical creases (nostrils, eye sockets, collarbone, neck, fingers)
    ao = nt.nodes.new("ShaderNodeAmbientOcclusion")
    ao.samples = 16
    ao.inputs["Distance"].default_value = 0.068
    nt.links.new(mix_ears.outputs["Result"], ao.inputs["Color"])

    mix_ao = nt.nodes.new("ShaderNodeMix")
    mix_ao.data_type = "RGBA"
    mix_ao.blend_type = "MULTIPLY"
    mix_ao.inputs["Factor"].default_value = 0.45
    nt.links.new(mix_ears.outputs["Result"], mix_ao.inputs["A"])
    nt.links.new(ao.outputs["Color"], mix_ao.inputs["B"])

    # 3D-computed facial hair mask: R=scalp buzz-cut, G=feathered eyebrows, B=3-day Warrior beard stubble
    attr = nt.nodes.new("ShaderNodeAttribute")
    attr.attribute_name = "WarriorFaceMask"
    sep = nt.nodes.new("ShaderNodeSeparateColor")
    nt.links.new(attr.outputs["Color"], sep.inputs["Color"])

    # Fine textured stubble grain
    noise_stub = nt.nodes.new("ShaderNodeTexNoise")
    noise_stub.inputs["Scale"].default_value = 540.0
    noise_stub.inputs["Detail"].default_value = 7.0
    nt.links.new(tc.outputs["Object"], noise_stub.inputs["Vector"])

    stub_rng = nt.nodes.new("ShaderNodeMapRange")
    stub_rng.inputs["From Min"].default_value = 0.25
    stub_rng.inputs["From Max"].default_value = 0.78
    stub_rng.inputs["To Min"].default_value = 0.35
    stub_rng.inputs["To Max"].default_value = 0.88
    nt.links.new(noise_stub.outputs["Fac"], stub_rng.inputs["Value"])

    mul_stub = nt.nodes.new("ShaderNodeMath")
    mul_stub.operation = "MULTIPLY"
    nt.links.new(sep.outputs["Blue"], mul_stub.inputs[0])
    nt.links.new(stub_rng.outputs["Result"], mul_stub.inputs[1])

    mix_stub = nt.nodes.new("ShaderNodeMix")
    mix_stub.data_type = "RGBA"
    mix_stub.inputs["B"].default_value = (0.042, 0.030, 0.024, 1.0)
    nt.links.new(mul_stub.outputs["Value"], mix_stub.inputs["Factor"])
    nt.links.new(mix_ao.outputs["Result"], mix_stub.inputs["A"])

    # Feathered dark masculine eyebrows (textured by hair noise so zero painted-bar look!)
    noise_brow = nt.nodes.new("ShaderNodeTexNoise")
    noise_brow.inputs["Scale"].default_value = 420.0
    noise_brow.inputs["Detail"].default_value = 6.0
    nt.links.new(tc.outputs["Object"], noise_brow.inputs["Vector"])

    brow_rng = nt.nodes.new("ShaderNodeMapRange")
    brow_rng.inputs["From Min"].default_value = 0.20
    brow_rng.inputs["From Max"].default_value = 0.78
    brow_rng.inputs["To Min"].default_value = 0.65
    brow_rng.inputs["To Max"].default_value = 1.0
    nt.links.new(noise_brow.outputs["Fac"], brow_rng.inputs["Value"])

    mul_brow = nt.nodes.new("ShaderNodeMath")
    mul_brow.operation = "MULTIPLY"
    nt.links.new(sep.outputs["Green"], mul_brow.inputs[0])
    nt.links.new(brow_rng.outputs["Result"], mul_brow.inputs[1])

    mix_brow = nt.nodes.new("ShaderNodeMix")
    mix_brow.data_type = "RGBA"
    mix_brow.inputs["B"].default_value = (0.018, 0.014, 0.012, 1.0)
    nt.links.new(mul_brow.outputs["Value"], mix_brow.inputs["Factor"])
    nt.links.new(mix_stub.outputs["Result"], mix_brow.inputs["A"])

    # Crisp buzz-cut hair fade directly across cranium + temples + sideburns
    mix_scalp = nt.nodes.new("ShaderNodeMix")
    mix_scalp.data_type = "RGBA"
    mix_scalp.inputs["B"].default_value = (0.022, 0.018, 0.015, 1.0)
    nt.links.new(sep.outputs["Red"], mix_scalp.inputs["Factor"])
    nt.links.new(mix_brow.outputs["Result"], mix_scalp.inputs["A"])

    nt.links.new(mix_scalp.outputs["Result"], bsdf.inputs["Base Color"])

    # Matte-natural athletic skin roughness (0.52-0.68, zero wax/plastic look)
    r_map = nt.nodes.new("ShaderNodeMapRange")
    r_map.inputs["To Min"].default_value = 0.52
    r_map.inputs["To Max"].default_value = 0.68
    nt.links.new(noise_pores.outputs["Fac"], r_map.inputs["Value"])
    nt.links.new(r_map.outputs["Result"], bsdf.inputs["Roughness"])

    # Subtle pore + brow/stubble micro-bump
    bump = nt.nodes.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.14
    bump.inputs["Distance"].default_value = 0.0012
    nt.links.new(noise_pores.outputs["Fac"], bump.inputs["Height"])
    nt.links.new(bump.outputs["Normal"], bsdf.inputs["Normal"])

    # Compute exact 3D facial masks on hm08 corners
    me = body_obj.data
    ca = me.color_attributes.new(name="WarriorFaceMask", type="FLOAT_COLOR", domain="CORNER")
    eye_z = 0.5 * (eye_l.z + eye_r.z)
    eye_y = 0.5 * (eye_l.y + eye_r.y)

    for poly in me.polygons:
        for li in poly.loop_indices:
            co = me.vertices[me.loops[li].vertex_index].co
            x, y, z = co.x, co.y, co.z
            ax = abs(x)

            # 1. Buzz-cut hairline (crisp masculine forehead hairline + temple fade + clean behind ears)
            # Keep ears completely free of hair!
            in_ear = (ax > 0.078 and (eye_y + 0.055) < y < (eye_y + 0.115) and (eye_z - 0.040) < z < (eye_z + 0.025))
            hair_z_front = eye_z + 0.062 + 0.008 * math.exp(-((ax - 0.042) / 0.018) ** 2)
            back_t = max(0.0, min(1.0, (y - (eye_y + 0.028)) / 0.072))
            hair_z_thresh = hair_z_front * (1.0 - back_t) + (eye_z - 0.036) * back_t
            sideburn = 0.0
            if not in_ear and ax > 0.064 and (eye_y + 0.026) < y < (eye_y + 0.062) and (eye_z - 0.024) < z < (eye_z + 0.055):
                sideburn = 0.65 * max(0.0, min(1.0, (ax - 0.062) / 0.010))
            hair_v = 0.0 if in_ear else max(sideburn, max(0.0, min(1.0, (z - hair_z_thresh) / 0.014)))
            if y < eye_y + 0.024 and z < eye_z + 0.052:
                hair_v = 0.0
            if z < eye_z - 0.052:
                hair_v = 0.0

            # 2. Sharp masculine sculpted eyebrows (determined inner downward angle, clean arch, tapered tail)
            brow_v = 0.0
            if y < eye_y + 0.022 and 0.009 < ax < 0.057:
                t_b = (ax - 0.009) / 0.048
                # Natural straight-masculine warrior brow contour
                brow_cz = eye_z + 0.019 + 0.0055 * math.sin(t_b * math.pi * 0.78) - 0.003 * (1.0 - t_b)
                half_h = 0.0055 * (1.0 - 0.48 * (t_b ** 1.6))
                dz = abs(z - brow_cz)
                if dz < half_h:
                    edge_x = min(1.0, (ax - 0.009) / 0.005) * min(1.0, (0.057 - ax) / 0.008)
                    edge_z = max(0.0, 1.0 - (dz / half_h) ** 1.6)
                    brow_v = edge_x * edge_z * 0.94

            # 3. Defined 3-day Warrior beard stubble (jawline, chin, lower cheeks, upper lip mustache)
            stub_v = 0.0
            if y < eye_y + 0.068 and (eye_z - 0.132) < z < (eye_z - 0.036):
                jaw_top_z = (eye_z - 0.046) - 0.014 * (ax / 0.074) + 0.022 * max(0.0, (y - (eye_y + 0.012)) / 0.055)
                if z < jaw_top_z:
                    top_fade = max(0.0, min(1.0, (jaw_top_z - z) / 0.014))
                    bot_fade = max(0.0, min(1.0, (z - (eye_z - 0.124)) / 0.022))
                    # Keep lips clear
                    lip_clear = 1.0
                    if ax < 0.027 and (eye_z - 0.076) < z < (eye_z - 0.057) and y < eye_y + 0.015:
                        lip_clear = 0.0
                    # Stronger density on chin & mustache
                    chin_boost = 1.15 if (ax < 0.032 and z < eye_z - 0.072) else 1.0
                    stub_v = min(1.0, top_fade * bot_fade * lip_clear * 0.78 * chin_boost)

            ca.data[li].color = (hair_v, brow_v, stub_v, 1.0)

    body_obj.data.materials.clear()
    body_obj.data.materials.append(bake_mat)
    bpy.ops.object.select_all(action="DESELECT")
    body_obj.select_set(True)
    bpy.context.view_layer.objects.active = body_obj

    def run_bake(bake_type, img_name, out_path, colorspace="sRGB"):
        img = bpy.data.images.new(img_name, width=1024, height=1024, alpha=False)
        img.colorspace_settings.name = colorspace
        img_node = nt.nodes.new("ShaderNodeTexImage")
        img_node.image = img
        nt.nodes.active = img_node
        if bake_type == "DIFFUSE":
            scene.render.bake.use_pass_direct = False
            scene.render.bake.use_pass_indirect = False
            scene.render.bake.use_pass_color = True
        scene.render.bake.margin = 6
        bpy.ops.object.bake(type=bake_type)
        img.filepath_raw = out_path
        img.file_format = "PNG"
        img.save()
        nt.nodes.remove(img_node)
        return out_path

    diff_out = run_bake("DIFFUSE", "WarriorSkinDiffV2", os.path.join(WORK_TEX_DIR, "warrior_skin_diff.png"), "sRGB")
    rough_out = run_bake("ROUGHNESS", "WarriorSkinRoughV2", os.path.join(WORK_TEX_DIR, "warrior_skin_rough.png"), "Non-Color")
    nor_out = run_bake("NORMAL", "WarriorSkinNorV2", os.path.join(WORK_TEX_DIR, "warrior_skin_nor.png"), "Non-Color")

    # PER-PIXEL 1024x1024 RAZOR-SHARP WARRIOR EYEBROWS, 3-DAY BEARD & BUZZ HAIRLINE!
    # Bake exact 3D local position into a float image so every single texel gets crisp hair-strand detail
    # instead of blurry low-res vertex-color interpolation!
    pos_mat = bpy.data.materials.new("_TempPosBake")
    pos_mat.use_nodes = True
    pnt = pos_mat.node_tree
    pnt.nodes.clear()
    pout = pnt.nodes.new("ShaderNodeOutputMaterial")
    pemit = pnt.nodes.new("ShaderNodeEmission")
    pgeom = pnt.nodes.new("ShaderNodeNewGeometry")
    # Encode position in [0, 1] range: X in [-1,1]->(x+1)/2, Y in [-1,1]->(y+1)/2, Z in [0,2.2]->z/2.2
    psep = pnt.nodes.new("ShaderNodeSeparateXYZ")
    pcomb = pnt.nodes.new("ShaderNodeCombineXYZ")
    pnt.links.new(pgeom.outputs["Position"], psep.inputs["Vector"])
    for ch, sc, off in [("X", 0.5, 0.5), ("Y", 0.5, 0.5), ("Z", 1.0 / 2.2, 0.0)]:
        m_mul = pnt.nodes.new("ShaderNodeMath")
        m_mul.operation = "MULTIPLY_ADD"
        m_mul.inputs[1].default_value = sc
        m_mul.inputs[2].default_value = off
        pnt.links.new(psep.outputs[ch], m_mul.inputs[0])
        pnt.links.new(m_mul.outputs["Value"], pcomb.inputs[ch])
    pnt.links.new(pcomb.outputs["Vector"], pemit.inputs["Color"])
    pnt.links.new(pemit.outputs["Emission"], pout.inputs["Surface"])

    body_obj.data.materials.clear()
    body_obj.data.materials.append(pos_mat)
    pos_img = bpy.data.images.new("_PosMap1024", width=1024, height=1024, alpha=False, float_buffer=True)
    pos_img.colorspace_settings.name = "Non-Color"
    p_node = pnt.nodes.new("ShaderNodeTexImage")
    p_node.image = pos_img
    pnt.nodes.active = p_node
    scene.render.bake.margin = 4
    bpy.ops.object.bake(type="EMIT")

    pos_arr = np.array(pos_img.pixels[:], dtype=np.float32).reshape(1024, 1024, 4)
    X = pos_arr[:, :, 0] * 2.0 - 1.0
    Y = pos_arr[:, :, 1] * 2.0 - 1.0
    Z = pos_arr[:, :, 2] * 2.2
    AX = np.abs(X)

    # Load baked diffuse sRGB & real MakeHuman mpfb_lips mask (keeps BOTH lips 100% organic & beard-free!)
    d_img = bpy.data.images.load(diff_out)
    d_arr = np.array(d_img.pixels[:], dtype=np.float32).reshape(1024, 1024, 4)
    bpy.data.images.remove(d_img)

    lip_img = bpy.data.images.load(os.path.join(MPFB_DATA, "textures/mpfb_lips.jpg"))
    if lip_img.size[0] != 1024 or lip_img.size[1] != 1024:
        lip_img.scale(1024, 1024)
    lip_mask_raw = np.array(lip_img.pixels[:], dtype=np.float32).reshape(1024, 1024, 4)[:, :, 0]
    bpy.data.images.remove(lip_img)
    # Gently dilate lip mask by 2px so stubble never bleeds onto lip vermilion border
    lip_dil = np.maximum.reduce([
        lip_mask_raw,
        np.roll(lip_mask_raw, 2, axis=0), np.roll(lip_mask_raw, -2, axis=0),
        np.roll(lip_mask_raw, 2, axis=1), np.roll(lip_mask_raw, -2, axis=1),
        np.roll(lip_mask_raw, 4, axis=0), np.roll(lip_mask_raw, -4, axis=0),
    ])
    lip_clear = np.clip(1.0 - lip_dil * 2.2, 0.0, 1.0)

    # Organic high-resolution stochastic micro-grain for natural 3-day stubble & fine brow texture (ZERO stripe artifacts!)
    rng = np.random.default_rng(42)
    fine_dots = rng.random((1024, 1024), dtype=np.float32)
    coarse_patch = rng.random((256, 256), dtype=np.float32).repeat(4, axis=0).repeat(4, axis=1)
    # Softly mix fine pore-scale stubble follicles with subtle natural density variation
    stubble_tex = np.clip(0.32 + 0.48 * fine_dots + 0.22 * coarse_patch, 0.0, 1.0)
    brow_tex = np.clip(0.76 + 0.24 * fine_dots, 0.60, 1.0)

    # Valid face/head mask (exclude zero-baked background pixels)
    head_mask = (Z > eye_z - 0.16) & (Z < eye_z + 0.16) & (AX < 0.14)

    # A. NATURAL DARK MASCULINE WARRIOR EYEBROWS (feathered organic brow arch — zero stripes!)
    brow_region = head_mask & (Y < eye_y + 0.018) & (AX > 0.008) & (AX < 0.056)
    t_b = np.clip((AX - 0.008) / 0.048, 0.0, 1.0)
    brow_cz = eye_z + 0.0155 + 0.0062 * np.sin(t_b * math.pi * 0.72) - 0.0028 * (1.0 - t_b)
    brow_hh = 0.0056 * (1.0 - 0.52 * (t_b ** 1.5))
    dz_b = np.abs(Z - brow_cz)
    brow_edge_x = np.clip((AX - 0.008) / 0.005, 0.0, 1.0) * np.clip((0.056 - AX) / 0.010, 0.0, 1.0)
    brow_edge_z = np.clip(1.0 - (dz_b / np.maximum(brow_hh, 1e-5)) ** 1.7, 0.0, 1.0)
    brow_alpha = np.where(brow_region, brow_edge_x * brow_edge_z * brow_tex * 0.84, 0.0)

    # B. NATURAL SOFT 3-DAY WARRIOR STUBBLE (follows real jawline & chin + mustache; clean lips via mpfb_lips!)
    jaw_top = (eye_z - 0.046) - 0.016 * (AX / 0.075) + 0.028 * np.clip((Y - (eye_y + 0.014)) / 0.056, 0.0, 1.0)
    beard_region = head_mask & (Y < eye_y + 0.072) & (Z > eye_z - 0.132) & (Z < jaw_top)
    # Generous soft cheek fade (26mm feather) so there is NEVER a hard painted beard line!
    top_f = np.clip((jaw_top - Z) / 0.026, 0.0, 1.0) ** 1.35
    bot_f = np.clip((Z - (eye_z - 0.128)) / 0.028, 0.0, 1.0)
    cheek_cut = np.clip(1.0 - np.maximum(0.0, (Z - (eye_z - 0.062)) / 0.022) * np.clip((AX - 0.026) / 0.030, 0.0, 1.0), 0.25, 1.0)
    # Subtle natural chin & mustache definition
    chin_boost = np.where((AX < 0.036) & (Z < eye_z - 0.078), 1.18, 1.0)
    beard_alpha = np.where(
        beard_region,
        np.clip(top_f * bot_f * cheek_cut * chin_boost * lip_clear * stubble_tex * 0.44, 0.0, 0.48),
        0.0,
    )

    # C. CRISP BUZZ-CUT FOREHEAD HAIRLINE & TAPERED TEMPLE SIDEBURNS (soft natural edge, zero sharp sticker!)
    in_ear = (AX > 0.075) & (Y > eye_y + 0.052) & (Y < eye_y + 0.118) & (Z > eye_z - 0.042) & (Z < eye_z + 0.028)
    hair_z_front = eye_z + 0.058 + 0.007 * np.exp(-((AX - 0.044) / 0.014) ** 2)
    back_t = np.clip((Y - (eye_y + 0.022)) / 0.068, 0.0, 1.0)
    hair_z_thr = hair_z_front * (1.0 - back_t) + (eye_z - 0.038) * back_t
    sideburn_mask = (~in_ear) & (AX > 0.062) & (Y > eye_y + 0.028) & (Y < eye_y + 0.060) & (Z > eye_z - 0.024) & (Z < eye_z + 0.054)
    sb_bot = np.clip((Z - (eye_z - 0.024)) / 0.022, 0.0, 1.0)
    sb_fwd = np.clip((Y - (eye_y + 0.028)) / 0.014, 0.0, 1.0)
    sideburn_a = np.where(sideburn_mask, np.clip((AX - 0.060) / 0.012, 0.0, 1.0) * sb_bot * sb_fwd * 0.68, 0.0)
    scalp_a = np.where((~in_ear) & head_mask & (Z > eye_z - 0.050), np.clip((Z - hair_z_thr) / 0.012, 0.0, 1.0), 0.0)
    scalp_a = np.where((Y < eye_y + 0.018) & (Z < eye_z + 0.048), 0.0, scalp_a)
    hairline_alpha = np.maximum(sideburn_a, scalp_a) * (0.82 + 0.18 * fine_dots)

    brow_col = np.array([0.085, 0.065, 0.052], dtype=np.float32)
    beard_col = np.array([0.14, 0.10, 0.078], dtype=np.float32)
    hair_col = np.array([0.09, 0.074, 0.064], dtype=np.float32)

    rgb = d_arr[:, :, :3]
    rgb = rgb * (1.0 - beard_alpha[:, :, None]) + beard_col * beard_alpha[:, :, None]
    rgb = rgb * (1.0 - brow_alpha[:, :, None]) + brow_col * brow_alpha[:, :, None]
    rgb = rgb * (1.0 - hairline_alpha[:, :, None]) + hair_col * hairline_alpha[:, :, None]
    d_arr[:, :, :3] = np.clip(rgb, 0.0, 1.0)

    out_d = bpy.data.images.new("_SkinDiffFinal", width=1024, height=1024, alpha=False)
    out_d.pixels = d_arr.ravel()
    out_d.filepath_raw = diff_out
    out_d.file_format = "PNG"
    out_d.save()
    bpy.data.images.remove(out_d)
    bpy.data.images.remove(pos_img)
    bpy.data.materials.remove(pos_mat)

    # Clean direct glTF skin material
    skin_mat = bpy.data.materials.new("mat_warrior_skin")
    skin_mat.use_nodes = True
    snt = skin_mat.node_tree
    snt.nodes.clear()
    sout = snt.nodes.new("ShaderNodeOutputMaterial")
    sbsdf = snt.nodes.new("ShaderNodeBsdfPrincipled")
    sbsdf.inputs["Metallic"].default_value = 0.0
    snt.links.new(sbsdf.outputs["BSDF"], sout.inputs["Surface"])

    nd = snt.nodes.new("ShaderNodeTexImage")
    nd.image = load_img(diff_out, "sRGB")
    snt.links.new(nd.outputs["Color"], sbsdf.inputs["Base Color"])

    nr = snt.nodes.new("ShaderNodeTexImage")
    nr.image = load_img(rough_out, "Non-Color")
    snt.links.new(nr.outputs["Color"], sbsdf.inputs["Roughness"])

    nn = snt.nodes.new("ShaderNodeTexImage")
    nn.image = load_img(nor_out, "Non-Color")
    nmap = snt.nodes.new("ShaderNodeNormalMap")
    nmap.inputs["Strength"].default_value = 0.65
    snt.links.new(nn.outputs["Color"], nmap.inputs["Color"])
    snt.links.new(nmap.outputs["Normal"], sbsdf.inputs["Normal"])

    body_obj.data.materials.clear()
    body_obj.data.materials.append(skin_mat)
    body_obj.data.color_attributes.remove(ca)
    bpy.data.materials.remove(bake_mat)
    return skin_mat


# ─────────────────────────────────────────────────────────────────────────────
# 3. CLEAN SCULPTED PARAMETRIC + SHRINKWRAP ARMOUR & CLOTHING BUILDERS
# ─────────────────────────────────────────────────────────────────────────────

def assign_triplanar_uvs(obj, scale=2.5):
    me = obj.data
    uv_layer = me.uv_layers.active or me.uv_layers.new(name="UVMap")
    for poly in me.polygons:
        n = poly.normal
        ax, ay, az = abs(n.x), abs(n.y), abs(n.z)
        for li in poly.loop_indices:
            co = me.vertices[me.loops[li].vertex_index].co
            if az >= ax and az >= ay:
                u, v = co.x * scale, co.y * scale
            elif ax >= ay:
                u, v = co.y * scale, co.z * scale
            else:
                u, v = co.x * scale, co.z * scale
            uv_layer.data[li].uv = (u, v)


def shrinkwrap_solidify_plate(name, verts_grid, body_obj, offset=0.012, thickness=0.006, bevel_w=0.0018, material=None, uv_scale=3.0, flip_faces=False):
    """
    Build a razor-clean curved armor plate from a smooth parametric quad grid,
    Shrinkwrap it cleanly onto the real morphed hm08 anatomy, and Solidify + Bevel
    for crisp forged-metal edges (ZERO jagged quad-cutout borders!).
    """
    bm = bmesh.new()
    bm_grid = []
    for row in verts_grid:
        bm_grid.append([bm.verts.new(pt) for pt in row])
    nv, nu = len(bm_grid), len(bm_grid[0])
    for iv in range(nv - 1):
        for iu in range(nu - 1):
            quad = (bm_grid[iv][iu], bm_grid[iv][iu + 1], bm_grid[iv + 1][iu + 1], bm_grid[iv + 1][iu])
            if flip_faces:
                quad = tuple(reversed(quad))
            bm.faces.new(quad)
    bm.normal_update()
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True

    obj = bpy.data.objects.new(name, me)
    bpy.context.scene.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj

    if body_obj is not None:
        sw = obj.modifiers.new("Shrinkwrap", "SHRINKWRAP")
        sw.target = body_obj
        sw.wrap_method = "NEAREST_SURFACEPOINT"
        sw.wrap_mode = "ABOVE_SURFACE"
        sw.offset = offset
        bpy.ops.object.modifier_apply(modifier=sw.name)

    # Gentle smooth for forged curve continuity
    sm = obj.modifiers.new("Smooth", "SMOOTH")
    sm.factor = 0.35
    sm.iterations = 2
    bpy.ops.object.modifier_apply(modifier=sm.name)

    if thickness > 0.0:
        sol = obj.modifiers.new("Solidify", "SOLIDIFY")
        sol.thickness = thickness
        sol.offset = 1.0
        sol.use_rim = True
        bpy.ops.object.modifier_apply(modifier=sol.name)

    if bevel_w > 0.0:
        bev = obj.modifiers.new("Bevel", "BEVEL")
        bev.width = bevel_w
        bev.segments = 1
        bev.limit_method = "ANGLE"
        bev.angle_limit = math.radians(40.0)
        bpy.ops.object.modifier_apply(modifier=bev.name)

    assign_triplanar_uvs(obj, scale=uv_scale)
    if material is not None:
        obj.data.materials.clear()
        obj.data.materials.append(material)
    return obj


def extract_clean_clothing_shell(name, body_obj, face_predicate, offset=0.005, thickness=0.004, smooth_iters=3, material=None, uv_scale=2.8):
    """Extract clean conformal clothing shell (trousers, undershirt, under-vest) with smooth border relaxation."""
    bm = bmesh.new()
    bm.from_mesh(body_obj.data)
    bm.verts.ensure_lookup_table()
    bm.faces.ensure_lookup_table()
    keep = set(f for f in bm.faces if face_predicate(f.calc_center_median(), f.normal))
    if not keep:
        bm.free()
        return None
    bmesh.ops.delete(bm, geom=[f for f in bm.faces if f not in keep], context="FACES")
    loose = [v for v in bm.verts if not v.link_faces]
    if loose:
        bmesh.ops.delete(bm, geom=loose, context="VERTS")
    bm.normal_update()

    # Smooth boundary vertices cleanly to eliminate raw triangle stair-stepping!
    boundary_verts = [v for v in bm.verts if v.is_boundary]
    for _ in range(max(4, smooth_iters * 2)):
        if boundary_verts:
            bmesh.ops.smooth_vert(bm, verts=boundary_verts, factor=0.5, use_axis_x=True, use_axis_y=True, use_axis_z=True)
    bmesh.ops.smooth_vert(bm, verts=bm.verts[:], factor=0.35, use_axis_x=True, use_axis_y=True, use_axis_z=True)
    bm.normal_update()

    for v in bm.verts:
        v.co += v.normal * offset

    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    obj = bpy.data.objects.new(name, me)
    bpy.context.scene.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj

    if thickness > 0.0:
        sol = obj.modifiers.new("Solidify", "SOLIDIFY")
        sol.thickness = thickness
        sol.offset = 1.0
        sol.use_rim = True
        bpy.ops.object.modifier_apply(modifier=sol.name)

    assign_triplanar_uvs(obj, scale=uv_scale)
    if material:
        obj.data.materials.append(material)
    return obj


def add_rivets_mesh(name, points_and_normals, radius=0.0040, material=None):
    bm = bmesh.new()
    for pt, nrm in points_and_normals:
        p = Vector(pt)
        n = Vector(nrm).normalized()
        q = Vector((0, 0, 1)).rotation_difference(n)
        mat = Matrix.Translation(p) @ q.to_matrix().to_4x4()
        res = bmesh.ops.create_uvsphere(bm, u_segments=8, v_segments=5, radius=radius, matrix=mat)
        for v in res["verts"]:
            local = mat.inverted() @ v.co
            local.z *= 0.55
            v.co = mat @ local
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    obj = bpy.data.objects.new(name, me)
    bpy.context.scene.collection.objects.link(obj)
    assign_triplanar_uvs(obj, scale=5.0)
    if material:
        obj.data.materials.append(material)
    return obj


def join_objects(name, objs):
    objs = [o for o in objs if o is not None]
    bpy.ops.object.select_all(action="DESELECT")
    for o in objs:
        o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    if len(objs) > 1:
        bpy.ops.object.join()
    res = bpy.context.view_layer.objects.active
    res.name = name
    return res


def create_smooth_buzz_hair_cap(body_obj, head_pos, eye_l, eye_r, mat_hair):
    """
    Build a smooth, clean skull-hugging cropped Warrior buzz-cut cap shrunk directly onto
    the real hm08 cranium with a clean elliptical forehead/temple/nape hairline (ZERO stair-step
    jaggies, ZERO ear overlap, tapering seamlessly into the baked skin fade!).
    """
    eye_z = 0.5 * (eye_l.z + eye_r.z)
    eye_y = 0.5 * (eye_l.y + eye_r.y)
    # Cranium center slightly behind eyes and above eye level
    cx, cy, cz = 0.0, eye_y + 0.088, eye_z + 0.042
    bm = bmesh.new()
    nu, nv = 32, 14
    rings = []
    for iv in range(nv + 1):
        v = iv / nv  # 0 = top crown, 1 = hairline edge
        row = []
        for iu in range(nu):
            ang = 2.0 * math.pi * iu / nu  # 0 = right (+X), -pi/2 = front (-Y), +pi/2 = back (+Y)
            # Front (-Y) stops high at forehead hairline; back (+Y) drops smoothly toward nape; sides clear ears!
            front_w = max(0.0, -math.sin(ang))
            back_w = max(0.0, math.sin(ang))
            side_w = abs(math.cos(ang))
            max_theta = 0.88 * front_w + 1.56 * back_w + 1.06 * side_w * (1.0 - 0.5 * front_w - 0.3 * back_w)
            # Clean smooth clamp
            max_theta = max(0.84, min(1.54, max_theta))
            theta = 0.06 + v * (max_theta - 0.06)
            rx, ry, rz = 0.095, 0.114, 0.112
            px = cx + rx * math.sin(theta) * math.cos(ang)
            py = cy + ry * math.sin(theta) * math.sin(ang)
            pz = cz + rz * math.cos(theta)
            row.append(bm.verts.new((px, py, pz)))
        rings.append(row)

    # Cap crown pole
    crown_v = bm.verts.new((cx, cy, cz + 0.114))
    for iu in range(nu):
        iu2 = (iu + 1) % nu
        bm.faces.new((crown_v, rings[0][iu2], rings[0][iu]))
    for iv in range(nv):
        for iu in range(nu):
            iu2 = (iu + 1) % nu
            bm.faces.new((rings[iv][iu], rings[iv][iu2], rings[iv + 1][iu2], rings[iv + 1][iu]))

    bm.normal_update()
    me = bpy.data.meshes.new("warrior_hair_cap")
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    obj = bpy.data.objects.new("warrior_hair_cap", me)
    bpy.context.scene.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj

    sw = obj.modifiers.new("Shrinkwrap", "SHRINKWRAP")
    sw.target = body_obj
    sw.wrap_method = "NEAREST_SURFACEPOINT"
    sw.wrap_mode = "ABOVE_SURFACE"
    sw.offset = 0.0005
    bpy.ops.object.modifier_apply(modifier=sw.name)

    sm = obj.modifiers.new("Smooth", "SMOOTH")
    sm.factor = 0.45
    sm.iterations = 3
    bpy.ops.object.modifier_apply(modifier=sm.name)

    # Taper buzz-cut hair volume smoothly to 0 at boundary edge so ZERO hard swimming-cap seam line shows!
    bm_h = bmesh.new()
    bm_h.from_mesh(obj.data)
    bm_h.normal_update()
    b_verts = {v for v in bm_h.verts if v.is_boundary}
    near_b = {ov for v in b_verts for e in v.link_edges for ov in (e.other_vert(v),) if ov not in b_verts}
    for v in bm_h.verts:
        if v in b_verts:
            v.co -= v.normal * 0.0004
        elif v in near_b:
            v.co += v.normal * 0.0012
        else:
            v.co += v.normal * 0.0032
    bm_h.normal_update()
    bm_h.to_mesh(obj.data)
    bm_h.free()

    assign_triplanar_uvs(obj, scale=12.0)
    obj.data.materials.append(mat_hair)
    return obj


def build_sculpted_cuirass_and_belt(body_obj, sh_l, sp1, sp2, sp3, neck_pos, pelvis_pos, mat_cuirass, mat_bronze, mat_accent, mat_leather, mat_tunic, mat_meander):
    """
    Build clean, museum-grade layered mythological Warrior torso armour:
    - Smooth charcoal crew-neck undershirt
    - Smooth dark espresso ribbed leather under-vest
    - Razor-crisp sculpted antique bronze L & R pectoral plates (Shrinkwrap + Solidify + Bevel)
    - 6 crisp individually bevelled segmented antique bronze abdominal plates
    - Sculpted antique bronze rear backplate
    - Forged brass dome rivets
    - Wide stitched dark leather waist belt with sculpted bronze buckle, hanging strap, and V-plate
    - Tailored charcoal battle tunic skirt with crisp woven Greek-key meander hem border
    """
    waist_z = pelvis_pos.z + 0.088
    chest_top_z = neck_pos.z - 0.022
    parts = []

    # 1. Clean Charcoal Crew-Neck Undershirt (stops cleanly INSIDE smooth torus collar so ZERO stair-step neckline shows!)
    undershirt = extract_clean_clothing_shell(
        "_undershirt", body_obj,
        lambda c, n: (waist_z - 0.04) < c.z < (neck_pos.z - 0.022)
        and abs(c.x) < (abs(sh_l.x) + 0.048)
        and math.hypot(c.x, c.y + 0.01) > 0.055,
        offset=0.0045, thickness=0.0038, smooth_iters=5, material=mat_tunic, uv_scale=3.0
    )
    parts.append(undershirt)

    # Smooth circular charcoal crew-neck collar ring (clean finished neckline!)
    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.082, minor_radius=0.013, major_segments=36, minor_segments=12,
        location=(0.0, -0.010, neck_pos.z - 0.020), rotation=(0.24, 0.0, 0.0)
    )
    collar = bpy.context.active_object
    collar.scale = (1.12, 0.96, 0.95)
    bpy.ops.object.transform_apply(scale=True)
    for p in collar.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(collar, scale=4.0)
    collar.data.materials.append(mat_tunic)
    parts.append(collar)

    # 2. Clean Dark Espresso Leather Under-Vest wrapping torso (high smooth_iters removes belly-button depression!)
    vest = extract_clean_clothing_shell(
        "_leather_vest", body_obj,
        lambda c, n: (waist_z - 0.036) < c.z < (chest_top_z - 0.022)
        and abs(c.x) < (abs(sh_l.x) + 0.008),
        offset=0.0095, thickness=0.0058, smooth_iters=9, material=mat_leather, uv_scale=3.0
    )
    parts.append(vest)

    # 3. Razor-Clean Sculpted Pectoral Plates (Heroic V-neck Roman/Greek muscle cuirass — ZERO neck spikes!)
    pec_z0, pec_z1 = sp2.z + 0.050, neck_pos.z - 0.068
    pec_objs = []
    for sgn, pname in [(+1.0, "_pec_l"), (-1.0, "_pec_r")]:
        grid = []
        for iv in range(11):
            v = iv / 10.0  # 0=bottom pec rim, 1=top clavicle rim
            z_base = pec_z0 + v * (pec_z1 - pec_z0)
            # Sculpted heroic V-taper width
            w_outer = (0.148 + 0.042 * math.sin(v * math.pi * 0.72)) * (0.95 if v > 0.85 else 1.0)
            w_inner = 0.008 + 0.022 * (max(0.0, (v - 0.55) / 0.45) ** 1.3)  # graceful V-neck opening at collarbone
            row = []
            for iu in range(11):
                u = iu / 10.0  # 0=center sternum, 1=outer chest wrap
                # Classic heroic V-neck slope DOWN toward center sternum (never climbs up neck!)
                v_dip = -0.046 * ((1.0 - u) ** 1.6) * (v ** 1.4)
                bot_arc = -0.014 * math.sin(u * math.pi) * (1.0 - v)
                z_cur = z_base + v_dip + bot_arc
                x = sgn * (w_inner + u * (w_outer - w_inner))
                y = -0.185 + 0.095 * (u ** 1.8)
                row.append((x, y, z_cur))
            grid.append(row)
        pobj = shrinkwrap_solidify_plate(
            pname, grid, body_obj, offset=0.0155, thickness=0.0078, bevel_w=0.0022,
            material=mat_cuirass, uv_scale=2.8, flip_faces=(sgn < 0)
        )
        pec_objs.append(pobj)
        parts.append(pobj)

    # Forged antique-bronze shoulder straps bridging top of pectoral cuirass cleanly over trapezius to backplate
    for sgn, sname in [(+1.0, "_cuirass_strap_l"), (-1.0, "_cuirass_strap_r")]:
        s_grid = []
        for iv in range(11):
            t = iv / 10.0  # 0=front pec top, 0.5=trapezius crest, 1.0=backplate top
            ang = -math.pi * 0.45 + t * math.pi * 0.90
            y = 0.135 * math.sin(ang) - 0.005
            z = (neck_pos.z - 0.066) + 0.048 * math.cos(ang)
            row = []
            for iu in range(5):
                u = iu / 4.0
                x = sgn * (0.092 + u * 0.046)
                row.append((x, y, z))
            s_grid.append(row)
        sobj = shrinkwrap_solidify_plate(
            sname, s_grid, body_obj, offset=0.0135, thickness=0.0062, bevel_w=0.0015,
            material=mat_accent, uv_scale=3.8, flip_faces=(sgn < 0)
        )
        parts.append(sobj)

    # 4. Crisp Broad 6-Panel Segmented Antique Bronze Abdominal Plates (matches 2D Warrior sculpted cuirass!)
    ab_bands = [
        (sp2.z - 0.004, sp2.z + 0.044, 0.118),
        (sp3.z - 0.012, sp2.z - 0.010, 0.108),
        (waist_z - 0.004, sp3.z - 0.018, 0.096),
    ]
    ab_objs = []
    for r_i, (zb0, zb1, w_out) in enumerate(ab_bands):
        for sgn in (+1.0, -1.0):
            grid = []
            for iv in range(6):
                v = iv / 5.0
                z = zb0 + v * (zb1 - zb0)
                row = []
                for iu in range(7):
                    u = iu / 6.0
                    x = sgn * (0.007 + u * (w_out - 0.007))
                    y = -0.175 + 0.056 * (u ** 1.7)
                    row.append((x, y, z))
                grid.append(row)
            ab = shrinkwrap_solidify_plate(
                f"_ab_{r_i}_{'l' if sgn > 0 else 'r'}", grid, body_obj,
                offset=0.0165, thickness=0.0068, bevel_w=0.0018,
                material=mat_cuirass, uv_scale=3.2, flip_faces=(sgn < 0)
            )
            ab_objs.append(ab)
            parts.append(ab)

    # Side oblique riveted dark-leather rib straps connecting front cuirass to backplate
    for r_z in [sp2.z + 0.020, sp3.z + 0.006]:
        for sgn in (+1.0, -1.0):
            ob_grid = []
            for iv in range(4):
                z = r_z - 0.016 + (iv / 3.0) * 0.032
                row = []
                for iu in range(7):
                    ang = -math.pi * 0.34 + (iu / 6.0) * math.pi * 0.68
                    x = sgn * (0.148 * math.cos(ang * 0.35))
                    y = 0.140 * math.sin(ang)
                    row.append((x, y, z))
                ob_grid.append(row)
            parts.append(shrinkwrap_solidify_plate(
                f"_oblique_{r_z:.2f}_{'l' if sgn > 0 else 'r'}", ob_grid, body_obj,
                offset=0.013, thickness=0.0052, bevel_w=0.0012,
                material=mat_leather, uv_scale=4.0, flip_faces=(sgn < 0)
            ))

    # 5. Sculpted Rear Antique Bronze Backplate (smooth clean 360° heroic silhouette!)
    back_grid = []
    for iv in range(11):
        v = iv / 10.0
        z = (waist_z + 0.005) + v * ((neck_pos.z - 0.072) - (waist_z + 0.005))
        half_w = 0.125 + 0.046 * (v ** 0.85)
        row = []
        for iu in range(13):
            u = (iu / 12.0) * 2.0 - 1.0
            x = u * half_w
            y = 0.185 - 0.075 * (u ** 2)
            row.append((x, y, z))
        back_grid.append(row)
    backplate = shrinkwrap_solidify_plate(
        "_backplate", back_grid, body_obj, offset=0.014, thickness=0.007, bevel_w=0.0020,
        material=mat_cuirass, uv_scale=2.8, flip_faces=True
    )
    parts.append(backplate)

    # Forged brass dome rivets on pectoral & ab corners
    riv_pts = []
    for pobj in pec_objs + ab_objs:
        vs = [v.co for v in pobj.data.vertices if v.co.y < -0.05]
        if vs:
            xs = [v.x for v in vs]
            zs = [v.z for v in vs]
            cz = 0.5 * (min(zs) + max(zs))
            for tx in [min(xs) + 0.012, max(xs) - 0.012]:
                cl = min(vs, key=lambda v: (v.x - tx) ** 2 + (v.z - cz) ** 2)
                riv_pts.append(((cl.x, cl.y - 0.002, cl.z), (cl.x * 1.4, -1.0, 0.05)))
    parts.append(add_rivets_mesh("_cuirass_rivets", riv_pts, radius=0.0038, material=mat_accent))

    # 6. Wide Stitched Dark Leather Waist Belt + V-Plate + Sculpted Antique Bronze Buckle + Hanging Strap
    belt = extract_clean_clothing_shell(
        "_belt_band", body_obj,
        lambda c, n: (waist_z - 0.068) < c.z < (waist_z + 0.006) and abs(c.x) < 0.22,
        offset=0.016, thickness=0.0085, smooth_iters=4, material=mat_leather, uv_scale=3.2
    )
    parts.append(belt)

    # V-shaped lower bronze abdominal guard
    v_grid = []
    for iv in range(7):
        v = iv / 6.0  # 0=bottom tip, 1=top belt edge
        z = (waist_z - 0.110) + v * 0.088
        hw = 0.018 + v * 0.072
        row = []
        for iu in range(9):
            u = (iu / 8.0) * 2.0 - 1.0
            row.append((u * hw, -0.175 + 0.03 * (u ** 2), z))
        v_grid.append(row)
    vplate = shrinkwrap_solidify_plate(
        "_belt_vplate", v_grid, body_obj, offset=0.0175, thickness=0.007, bevel_w=0.0016,
        material=mat_bronze, uv_scale=3.6, flip_faces=False
    )
    parts.append(vplate)

    front_ys = [v.co.y for v in belt.data.vertices if abs(v.co.x) < 0.03 and v.co.y < 0]
    by = min(front_ys) - 0.003 if front_ys else -0.138
    bz = waist_z - 0.032

    # Hollow-framed sculpted bronze buckle (outer frame + pin)
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0.008, by - 0.005, bz))
    buckle = bpy.context.active_object
    buckle.scale = (0.056, 0.014, 0.052)
    bpy.ops.object.transform_apply(scale=True)
    b = buckle.modifiers.new("Bevel", "BEVEL")
    b.width = 0.006
    b.segments = 2
    bpy.ops.object.modifier_apply(modifier=b.name)
    for p in buckle.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(buckle, scale=6.0)
    buckle.data.materials.append(mat_accent)
    parts.append(buckle)

    # Angled dark leather belt tongue
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0.064, by - 0.006, bz - 0.064))
    tongue = bpy.context.active_object
    tongue.scale = (0.028, 0.008, 0.128)
    tongue.rotation_euler = Euler((0.05, 0.22, -0.16), "XYZ")
    bpy.ops.object.transform_apply(scale=True, rotation=True)
    b2 = tongue.modifiers.new("Bevel", "BEVEL")
    b2.width = 0.0025
    b2.segments = 1
    bpy.ops.object.modifier_apply(modifier=b2.name)
    for p in tongue.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(tongue, scale=4.5)
    tongue.data.materials.append(mat_leather)
    parts.append(tongue)

    belt_rivs = [((sx, by + 0.015 * abs(sx) / 0.12, bz), (sx * 2.2, -1.0, 0.0)) for sx in [-0.115, -0.068, 0.078, 0.118]]
    parts.append(add_rivets_mesh("_belt_studs", belt_rivs, radius=0.0044, material=mat_accent))

    # 7. Tailored 360° Draped Dark Charcoal Battle Tunic Skirt (flush under belt, clears thighs cleanly, unbroken Greek-key hem!)
    tunic_top_z = waist_z - 0.036
    tunic_bot_z = pelvis_pos.z - 0.232
    meander_band_h = 0.056

    # Measure actual pelvis/hip cross-section at waist & mid-thigh so skirt sits flush under belt and NEVER clips thighs!
    hip_vs = [v.co for v in body_obj.data.vertices if (tunic_bot_z - 0.02) < v.co.z < (tunic_top_z + 0.02) and abs(v.co.x) < 0.26]
    top_vs = [v for v in hip_vs if v.z > tunic_top_z - 0.04]
    bot_vs = [v for v in hip_vs if v.z < tunic_bot_z + 0.08]
    top_rx = max(abs(v.x) for v in top_vs) + 0.006 if top_vs else 0.165
    top_yf = min(v.y for v in top_vs) - 0.006 if top_vs else -0.118
    top_yb = max(v.y for v in top_vs) + 0.006 if top_vs else 0.118
    bot_rx = max(abs(v.x) for v in bot_vs) + 0.024 if bot_vs else 0.235
    bot_yf = min(v.y for v in bot_vs) - 0.026 if bot_vs else -0.155
    bot_yb = max(v.y for v in bot_vs) + 0.022 if bot_vs else 0.155

    bm = bmesh.new()
    nu_t, nz_t = 44, 10
    t_rings = []
    for iz in range(nz_t + 1):
        tz = iz / nz_t
        # Smooth anatomical S-curve flare from tucked waist over glutes/quads to draped hem
        ft = tz ** 0.72
        z = tunic_top_z + tz * (tunic_bot_z - tunic_top_z)
        rx = top_rx + ft * (bot_rx - top_rx)
        yf = top_yf + ft * (bot_yf - top_yf)
        yb = top_yb + ft * (bot_yb - top_yb)
        yc = 0.5 * (yf + yb)
        ry = 0.5 * (yb - yf)
        row = []
        for iu in range(nu_t):
            ang = 2.0 * math.pi * iu / nu_t
            ca, sa = math.cos(ang), math.sin(ang)
            fold = 0.0040 * math.sin(ang * 10.0) * (0.15 + 0.85 * tz)
            px = (rx + fold) * ca
            py = yc + (ry + fold) * sa
            row.append(bm.verts.new((px, py, z)))
        t_rings.append(row)

    uv_layer = bm.loops.layers.uv.new("UVMap")
    for iz in range(nz_t):
        for iu in range(nu_t):
            iu2 = (iu + 1) % nu_t
            f = bm.faces.new((t_rings[iz][iu], t_rings[iz + 1][iu], t_rings[iz + 1][iu2], t_rings[iz][iu2]))
            is_hem = iz >= nz_t - 2
            f.material_index = 1 if is_hem else 0
            u0 = (iu / nu_t) * 3.0
            u1 = ((iu + 1) / nu_t) * 3.0
            for idx_l, loop in enumerate(f.loops):
                co = loop.vert.co
                u_val = u0 if idx_l in (0, 1) else u1
                v_val = (co.z - tunic_bot_z) / (meander_band_h if is_hem else (tunic_top_z - tunic_bot_z))
                loop[uv_layer].uv = (u_val, max(0.0, min(1.0, v_val)))

    me_t = bpy.data.meshes.new("_tunic_skirt_360")
    bm.to_mesh(me_t)
    bm.free()
    for p in me_t.polygons:
        p.use_smooth = True
    tunic_obj = bpy.data.objects.new("_tunic_skirt_360", me_t)
    bpy.context.scene.collection.objects.link(tunic_obj)
    bpy.context.view_layer.objects.active = tunic_obj
    sol = tunic_obj.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.0055
    sol.offset = 0.5
    bpy.ops.object.modifier_apply(modifier=sol.name)
    tunic_obj.data.materials.append(mat_tunic)
    tunic_obj.data.materials.append(mat_meander)
    parts.append(tunic_obj)

    return join_objects("equip_chestplate", parts)


def create_seated_3tier_pauldron(name, side_sign, sh_pos, el_pos, mat_bronze, mat_accent, mat_leather):
    """
    Build a 3-tier sculpted antique bronze Greek shoulder pauldron aligned precisely to the
    upperarm bone axis (sh_pos -> el_pos) so that when the arm drops into heroic stance,
    all 3 overlapping tiers & bicep strap hug the outer deltoid cleanly with ZERO floating gaps!
    """
    arm_dir = (el_pos - sh_pos).normalized()  # pointing down-outward along resting hm08 upperarm
    # Construct local orthonormal frame on upperarm:
    # u_down = along upperarm axis; u_out = perpendicular outward-upward over deltoid cap; u_fwd = front-back
    world_up = Vector((0, 0, 1))
    u_fwd = arm_dir.cross(Vector((side_sign, 0, 0))).normalized()
    if u_fwd.y > 0:
        u_fwd = -u_fwd  # ensure u_fwd points toward front (-Y)
    u_out = u_fwd.cross(arm_dir).normalized()
    if u_out.z < 0:
        u_out = -u_out  # ensure u_out points upward-outward over shoulder top!

    def to_world(along_arm, out_rad, phi):
        # phi = 0 is top-outer deltoid crest (u_out), -pi/2 = front (u_fwd), +pi/2 = back (-u_fwd)
        return (
            sh_pos
            + arm_dir * along_arm
            + u_out * (out_rad * math.cos(phi))
            + u_fwd * (-out_rad * math.sin(phi))
        )

    parts = []
    # 1. Main sculpted shoulder dome (hugs deltoid crest from clavicle edge out over upper bicep)
    bm = bmesh.new()
    nu, nv = 22, 12
    grid = []
    for iv in range(nv + 1):
        v = iv / nv  # 0=inner shoulder/collar lip, 1=outer deltoid rim
        along = -0.025 + v * 0.145
        # Smooth bell profile matching muscular deltoid
        rad = 0.072 + 0.032 * math.sin(v * math.pi * 0.85) + (0.008 if v > 0.88 else 0.0)
        # Raised inner collar ridge near neck
        if v < 0.16:
            rad += 0.012 * (1.0 - v / 0.16)
        row = []
        for iu in range(nu + 1):
            u = iu / nu
            phi = -math.pi * 0.56 + u * math.pi * 1.12
            row.append(bm.verts.new(to_world(along, rad, phi)))
        grid.append(row)
    for iv in range(nv):
        for iu in range(nu):
            quad = (grid[iv][iu], grid[iv][iu + 1], grid[iv + 1][iu + 1], grid[iv + 1][iu])
            if side_sign < 0:
                quad = tuple(reversed(quad))
            bm.faces.new(quad)
    bm.normal_update()
    me = bpy.data.meshes.new(f"{name}_dome")
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    dome = bpy.data.objects.new(f"{name}_dome", me)
    bpy.context.scene.collection.objects.link(dome)
    bpy.context.view_layer.objects.active = dome
    sol = dome.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.0068
    sol.offset = 1.0
    bpy.ops.object.modifier_apply(modifier=sol.name)
    assign_triplanar_uvs(dome, scale=3.5)
    dome.data.materials.append(mat_bronze)
    parts.append(dome)

    # 2. Two overlapping forged lower lame tiers hugging outer upper arm seamlessly
    for t_i, (a0, a1, r_base, mat_t) in enumerate([
        (0.095, 0.148, 0.082, mat_accent),
        (0.132, 0.184, 0.076, mat_bronze),
    ]):
        bm_t = bmesh.new()
        t_grid = []
        for iv in range(5):
            v = iv / 4.0
            along = a0 + v * (a1 - a0)
            rad = r_base + v * 0.006
            row = []
            for iu in range(18):
                u = iu / 17.0
                phi = -math.pi * 0.46 + u * math.pi * 0.92
                row.append(bm_t.verts.new(to_world(along, rad, phi)))
            t_grid.append(row)
        for iv in range(4):
            for iu in range(17):
                quad = (t_grid[iv][iu], t_grid[iv][iu + 1], t_grid[iv + 1][iu + 1], t_grid[iv + 1][iu])
                if side_sign < 0:
                    quad = tuple(reversed(quad))
                bm_t.faces.new(quad)
        bm_t.normal_update()
        me_t = bpy.data.meshes.new(f"{name}_tier{t_i}")
        bm_t.to_mesh(me_t)
        bm_t.free()
        for p in me_t.polygons:
            p.use_smooth = True
        tobj = bpy.data.objects.new(f"{name}_tier{t_i}", me_t)
        bpy.context.scene.collection.objects.link(tobj)
        bpy.context.view_layer.objects.active = tobj
        sol = tobj.modifiers.new("Solidify", "SOLIDIFY")
        sol.thickness = 0.0055
        sol.offset = 1.0
        bpy.ops.object.modifier_apply(modifier=sol.name)
        assign_triplanar_uvs(tobj, scale=4.0)
        tobj.data.materials.append(mat_t)
        parts.append(tobj)

    # Forged bronze rivets along main pauldron rim
    riv_pts = []
    for k in range(6):
        phi = -math.pi * 0.44 + (k / 5.0) * math.pi * 0.88
        pt = to_world(0.112, 0.098, phi)
        nrm = (u_out * math.cos(phi) + u_fwd * (-math.sin(phi))).normalized()
        riv_pts.append((pt, nrm))
    parts.append(add_rivets_mesh(f"{name}_rivs", riv_pts, radius=0.0044, material=mat_accent))

    # Dark leather bicep cinch strap encircling upperarm neatly beneath lower lame
    bm_s = bmesh.new()
    s_grid = []
    for iv in range(3):
        along = 0.168 + iv * 0.010
        row = []
        for iu in range(20):
            phi = 2.0 * math.pi * iu / 20.0
            row.append(bm_s.verts.new(to_world(along, 0.068, phi)))
        s_grid.append(row)
    for iv in range(2):
        for iu in range(20):
            iu2 = (iu + 1) % 20
            bm_s.faces.new((s_grid[iv][iu], s_grid[iv][iu2], s_grid[iv + 1][iu2], s_grid[iv + 1][iu]))
    me_s = bpy.data.meshes.new(f"{name}_strap")
    bm_s.to_mesh(me_s)
    bm_s.free()
    for p in me_s.polygons:
        p.use_smooth = True
    sobj = bpy.data.objects.new(f"{name}_strap", me_s)
    bpy.context.scene.collection.objects.link(sobj)
    bpy.context.view_layer.objects.active = sobj
    sol = sobj.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.004
    sol.offset = 1.0
    bpy.ops.object.modifier_apply(modifier=sol.name)
    assign_triplanar_uvs(sobj, scale=4.5)
    sobj.data.materials.append(mat_leather)
    parts.append(sobj)

    return join_objects(name, parts)


def create_sculpted_vambrace(name, side_sign, body_obj, el_p, ha_p, mat_bronze, mat_accent, mat_leather):
    """Build clean sculpted bronze & stitched leather forearm vambrace + fingerless dorsal hand-guard."""
    axis = ha_p - el_p
    arm_len = axis.length
    axis_u = axis.normalized()

    def proj_t(c):
        return (c - el_p).dot(axis_u) / max(arm_len, 1e-4)

    def rad_d(c):
        d = c - el_p
        return (d - axis_u * d.dot(axis_u)).length

    sleeve = extract_clean_clothing_shell(
        f"{name}_leather", body_obj,
        lambda c, n: (side_sign * c.x > 0.25) and 0.14 < proj_t(c) < 1.02 and rad_d(c) < 0.080,
        offset=0.005, thickness=0.0045, smooth_iters=3, material=mat_leather, uv_scale=4.0
    )
    plate = extract_clean_clothing_shell(
        f"{name}_bronze", body_obj,
        lambda c, n: (side_sign * c.x > 0.25) and 0.18 < proj_t(c) < 0.94 and rad_d(c) < 0.080 and (side_sign * n.x > -0.20),
        offset=0.009, thickness=0.006, smooth_iters=3, material=mat_bronze, uv_scale=3.8
    )
    cuff = extract_clean_clothing_shell(
        f"{name}_handguard", body_obj,
        lambda c, n: (side_sign * c.x > 0.25) and 0.92 < proj_t(c) < 1.15 and rad_d(c) < 0.065 and (side_sign * n.x > 0.05 or n.y < -0.1),
        offset=0.007, thickness=0.005, smooth_iters=2, material=mat_accent, uv_scale=4.5
    )
    return join_objects(name, [sleeve, plate, cuff])


def create_sculpted_greave_and_warrior_boot(name, side_sign, body_obj, knee_pos, ankle_pos, mat_bronze, mat_accent, mat_leather):
    """
    Build museum-grade lower leg armour matching img_warrior_warrior_1796558811456.jpg:
    - Faceted pentagonal antique bronze knee poleyn
    - Contoured antique bronze shin greave with raised central crest + rear dark leather straps
    - REAL closed sculpted dark espresso Warrior combat boot (rounded reinforced leather toe-cap,
      ankle shaft, heel counter, riveted bronze instep strap, chunky treaded sole grounded at Z = 0.0 —
      ZERO visible bare toes!)
    """
    parts = []

    # 1. Contoured bronze shin greave (front + sides wrapping calf cleanly)
    greave = extract_clean_clothing_shell(
        f"{name}_shin", body_obj,
        lambda c, n: (side_sign * c.x > 0.02)
        and (ankle_pos.z + 0.040) < c.z < (knee_pos.z - 0.012)
        and (c.y < ankle_pos.y + 0.045),
        offset=0.0095, thickness=0.0068, smooth_iters=3, material=mat_bronze, uv_scale=3.2
    )
    parts.append(greave)

    # Rear dark leather greave straps
    for sz in [ankle_pos.z + 0.14, ankle_pos.z + 0.29]:
        strap = extract_clean_clothing_shell(
            f"{name}_strap_{sz:.2f}", body_obj,
            lambda c, n, target_z=sz: (side_sign * c.x > 0.02) and (target_z - 0.014) < c.z < (target_z + 0.014),
            offset=0.0075, thickness=0.005, smooth_iters=2, material=mat_leather, uv_scale=4.2
        )
        parts.append(strap)

    # 2. Faceted pentagonal antique bronze knee poleyn
    bm_k = bmesh.new()
    kx, ky, kz = knee_pos.x + side_sign * 0.004, knee_pos.y - 0.068, knee_pos.z + 0.010
    ring = [
        (0.0, -0.016, 0.064),
        (0.050, 0.012, 0.024),
        (0.044, 0.018, -0.034),
        (0.0, -0.010, -0.058),
        (-0.044, 0.018, -0.034),
        (-0.050, 0.012, 0.024),
    ]
    cv = bm_k.verts.new((kx, ky - 0.024, kz + 0.004))
    ovs = [bm_k.verts.new((kx + rx, ky + ry, kz + rz)) for rx, ry, rz in ring]
    for i in range(len(ovs)):
        bm_k.faces.new((cv, ovs[i], ovs[(i + 1) % len(ovs)]))
    me_k = bpy.data.meshes.new(f"{name}_knee")
    bm_k.to_mesh(me_k)
    bm_k.free()
    for p in me_k.polygons:
        p.use_smooth = True
    kobj = bpy.data.objects.new(f"{name}_knee", me_k)
    bpy.context.scene.collection.objects.link(kobj)
    bpy.context.view_layer.objects.active = kobj
    sub = kobj.modifiers.new("Subsurf", "SUBSURF")
    sub.levels = 1
    bpy.ops.object.modifier_apply(modifier=sub.name)
    sol = kobj.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.007
    sol.offset = 1.0
    bpy.ops.object.modifier_apply(modifier=sol.name)
    assign_triplanar_uvs(kobj, scale=4.0)
    kobj.data.materials.append(mat_accent)
    parts.append(kobj)

    # 3. REAL Closed Sculpted Leather Warrior Combat Boot (generous reinforced toe-cap; ZERO bare toes!)
    foot_vs = [v.co for v in body_obj.data.vertices if (side_sign * v.co.x > 0.02) and v.co.z < (ankle_pos.z + 0.04)]
    min_x = min(v.x for v in foot_vs) - 0.017
    max_x = max(v.x for v in foot_vs) + 0.017
    min_y = min(v.y for v in foot_vs) - 0.032   # reinforced closed toe cap extends cleanly past toes (-Y)
    max_y = max(v.y for v in foot_vs) + 0.016   # rear heel (+Y)
    cx = 0.5 * (min_x + max_x)
    cy = 0.5 * (min_y + max_y)
    half_w = 0.5 * (max_x - min_x)
    foot_len = max_y - min_y

    # Sculpted closed boot last (smooth anatomical loft from sole -> reinforced toe box -> instep -> ankle shaft)
    bm_b = bmesh.new()
    nu = 20
    slices = [
        # (z, y_front, y_back, half_width)
        (0.016, min_y + 0.000, max_y - 0.002, half_w * 0.98),
        (0.048, min_y + 0.004, max_y - 0.004, half_w * 1.00),
        (0.074, min_y + 0.030, max_y - 0.006, half_w * 0.94),
        (0.102, min_y + 0.095, max_y - 0.008, half_w * 0.86),
        (ankle_pos.z + 0.048, ankle_pos.y - 0.062, ankle_pos.y + 0.064, half_w * 0.82),
        (ankle_pos.z + 0.098, ankle_pos.y - 0.062, ankle_pos.y + 0.064, half_w * 0.85),
    ]
    rings = []
    for sz, yf, yb, hw in slices:
        ymid = 0.5 * (yf + yb)
        ry = 0.5 * (yb - yf)
        row = []
        for iu in range(nu):
            ang = 2.0 * math.pi * iu / nu
            # Slightly squarer heel, cleanly rounded toe box
            px = cx + hw * math.cos(ang)
            py = ymid + ry * math.sin(ang)
            row.append(bm_b.verts.new((px, py, sz)))
        rings.append(row)

    for ir in range(len(rings) - 1):
        for iu in range(nu):
            iu2 = (iu + 1) % nu
            bm_b.faces.new((rings[ir][iu], rings[ir][iu2], rings[ir + 1][iu2], rings[ir + 1][iu]))
    # Cap bottom & top cleanly
    bm_b.faces.new(list(reversed(rings[0])))
    bm_b.faces.new(rings[-1])
    bm_b.normal_update()

    me_b = bpy.data.meshes.new(f"{name}_boot_body")
    bm_b.to_mesh(me_b)
    bm_b.free()
    for p in me_b.polygons:
        p.use_smooth = True
    boot_body = bpy.data.objects.new(f"{name}_boot_body", me_b)
    bpy.context.scene.collection.objects.link(boot_body)
    bpy.context.view_layer.objects.active = boot_body
    sub_b = boot_body.modifiers.new("Subsurf", "SUBSURF")
    sub_b.levels = 1
    bpy.ops.object.modifier_apply(modifier=sub_b.name)
    assign_triplanar_uvs(boot_body, scale=4.2)
    boot_body.data.materials.append(mat_leather)
    parts.append(boot_body)

    # Thick sculpted contoured Warrior boot sole grounded precisely at Z = 0.000
    bm_sole = bmesh.new()
    s_rings = []
    for sz, shrink in [(0.000, 0.98), (0.011, 1.03), (0.022, 1.00)]:
        row = []
        for iu in range(nu):
            ang = 2.0 * math.pi * iu / nu
            px = cx + (half_w * 1.04 * shrink) * math.cos(ang)
            py = cy + (0.5 * foot_len * 1.03 * shrink) * math.sin(ang)
            row.append(bm_sole.verts.new((px, py, sz)))
        s_rings.append(row)
    for ir in range(len(s_rings) - 1):
        for iu in range(nu):
            iu2 = (iu + 1) % nu
            bm_sole.faces.new((s_rings[ir][iu], s_rings[ir][iu2], s_rings[ir + 1][iu2], s_rings[ir + 1][iu]))
    bm_sole.faces.new(list(reversed(s_rings[0])))
    bm_sole.faces.new(s_rings[-1])
    bm_sole.normal_update()
    me_sole = bpy.data.meshes.new(f"{name}_boot_sole")
    bm_sole.to_mesh(me_sole)
    bm_sole.free()
    for p in me_sole.polygons:
        p.use_smooth = True
    sole_obj = bpy.data.objects.new(f"{name}_boot_sole", me_sole)
    bpy.context.scene.collection.objects.link(sole_obj)
    assign_triplanar_uvs(sole_obj, scale=5.0)
    sole_obj.data.materials.append(mat_leather)
    parts.append(sole_obj)

    # Riveted antique bronze instep buckle strap over boot bridge
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(cx, ankle_pos.y - 0.062, ankle_pos.z + 0.008))
    bstrap = bpy.context.active_object
    bstrap.scale = (half_w * 1.92, 0.036, 0.024)
    bstrap.rotation_euler = Euler((0.46, 0.0, 0.0), "XYZ")
    bpy.ops.object.transform_apply(scale=True, rotation=True)
    bev = bstrap.modifiers.new("Bevel", "BEVEL")
    bev.width = 0.004
    bev.segments = 1
    bpy.ops.object.modifier_apply(modifier=bev.name)
    for p in bstrap.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(bstrap, scale=5.0)
    bstrap.data.materials.append(mat_accent)
    parts.append(bstrap)

    return join_objects(name, parts)


def create_obsidian_sanctuary_pedestal(mat_stone, mat_ring, mat_bronze):
    """Dark carved Obsidian Sanctuary ceremonial plinth + stepped inlaid gold dais (Z <= 0.000)."""
    parts = []
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0, 0, -0.028))
    slab = bpy.context.active_object
    slab.scale = (0.76, 0.72, 0.056)
    bpy.ops.object.transform_apply(scale=True)
    b = slab.modifiers.new("Bevel", "BEVEL")
    b.width = 0.012
    b.segments = 2
    bpy.ops.object.modifier_apply(modifier=b.name)
    for p in slab.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(slab, scale=1.6)
    slab.data.materials.append(mat_stone)
    parts.append(slab)

    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0, 0, -0.195))
    body = bpy.context.active_object
    body.scale = (0.68, 0.64, 0.28)
    bpy.ops.object.transform_apply(scale=True)
    b2 = body.modifiers.new("Bevel", "BEVEL")
    b2.width = 0.009
    b2.segments = 1
    bpy.ops.object.modifier_apply(modifier=b2.name)
    for p in body.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(body, scale=1.6)
    body.data.materials.append(mat_stone)
    parts.append(body)

    for sx in (-0.31, 0.31):
        for sy in (-0.29, 0.29):
            bpy.ops.mesh.primitive_cube_add(size=1.0, location=(sx, sy, -0.195))
            pil = bpy.context.active_object
            pil.scale = (0.075, 0.075, 0.29)
            bpy.ops.object.transform_apply(scale=True)
            bp = pil.modifiers.new("Bevel", "BEVEL")
            bp.width = 0.007
            bp.segments = 1
            bpy.ops.object.modifier_apply(modifier=bp.name)
            assign_triplanar_uvs(pil, scale=2.0)
            pil.data.materials.append(mat_stone)
            parts.append(pil)

    for loc, rot in [
        ((0.0, -0.324, -0.185), (math.pi / 2, 0, 0)),
        ((0.0, 0.324, -0.185), (math.pi / 2, 0, 0)),
        ((-0.344, 0.0, -0.185), (math.pi / 2, 0, math.pi / 2)),
        ((0.344, 0.0, -0.185), (math.pi / 2, 0, math.pi / 2)),
    ]:
        bpy.ops.mesh.primitive_torus_add(
            major_radius=0.072, minor_radius=0.009, major_segments=24, minor_segments=8,
            location=loc, rotation=rot
        )
        med = bpy.context.active_object
        for p in med.data.polygons:
            p.use_smooth = True
        assign_triplanar_uvs(med, scale=4.0)
        med.data.materials.append(mat_bronze)
        parts.append(med)

    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0, 0, -0.060))
    trim = bpy.context.active_object
    trim.scale = (0.725, 0.685, 0.010)
    bpy.ops.object.transform_apply(scale=True)
    assign_triplanar_uvs(trim, scale=3.0)
    trim.data.materials.append(mat_ring)
    parts.append(trim)

    bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=0.98, depth=0.06, location=(0, 0, -0.365))
    dais = bpy.context.active_object
    bd = dais.modifiers.new("Bevel", "BEVEL")
    bd.width = 0.010
    bd.segments = 1
    bpy.ops.object.modifier_apply(modifier=bd.name)
    for p in dais.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(dais, scale=1.2)
    dais.data.materials.append(mat_stone)
    parts.append(dais)

    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.84, minor_radius=0.008, major_segments=48, minor_segments=8,
        location=(0, 0, -0.332)
    )
    fr = bpy.context.active_object
    for p in fr.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(fr, scale=3.0)
    fr.data.materials.append(mat_ring)
    parts.append(fr)

    return join_objects("equip_pedestal", parts)


def create_modular_cosmetic_nodes(head_top_z, shoulder_z, mat_cape, mat_crown, mat_aura):
    bm = bmesh.new()
    nx, nz = 12, 10
    grid = []
    for iz in range(nz + 1):
        t = iz / nz
        z = shoulder_z + 0.02 - t * 1.18
        w = 0.22 + t * 0.16
        y = 0.155 + t * 0.14
        row = []
        for ix in range(nx + 1):
            u = (ix / nx) * 2.0 - 1.0
            fold = 0.018 * math.sin(u * math.pi * 4.0) * (0.2 + 0.8 * t)
            row.append(bm.verts.new((u * w, y + fold - 0.04 * (u ** 2), z)))
        grid.append(row)
    for iz in range(nz):
        for ix in range(nx):
            bm.faces.new((grid[iz][ix], grid[iz][ix + 1], grid[iz + 1][ix + 1], grid[iz + 1][ix]))
    me = bpy.data.meshes.new("equip_cape")
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    cape = bpy.data.objects.new("equip_cape", me)
    bpy.context.scene.collection.objects.link(cape)
    bpy.context.view_layer.objects.active = cape
    sol = cape.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.005
    bpy.ops.object.modifier_apply(modifier=sol.name)
    assign_triplanar_uvs(cape, scale=2.0)
    cape.data.materials.append(mat_cape)

    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.098, minor_radius=0.008, major_segments=28, minor_segments=8,
        location=(0, -0.028, head_top_z - 0.048), rotation=(0.14, 0, 0)
    )
    crown = bpy.context.active_object
    crown.name = "equip_crown"
    for p in crown.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(crown, scale=4.0)
    crown.data.materials.append(mat_crown)

    bpy.ops.mesh.primitive_torus_add(
        major_radius=0.34, minor_radius=0.009, major_segments=40, minor_segments=8,
        location=(0, 0.16, shoulder_z + 0.14), rotation=(math.pi / 2, 0, 0)
    )
    aura = bpy.context.active_object
    aura.name = "equip_aura_ring"
    for p in aura.data.polygons:
        p.use_smooth = True
    assign_triplanar_uvs(aura, scale=3.0)
    aura.data.materials.append(mat_aura)
    return cape, crown, aura


# ─────────────────────────────────────────────────────────────────────────────
# 4. RIGGING & NATURAL ANIMATIONS (53-BONE GAME ENGINE RIG + 9 CLIPS)
# ─────────────────────────────────────────────────────────────────────────────

def create_game_engine_armature(V_bl, vgroups):
    rig_def = json.load(open(os.path.join(MPFB_DATA, "rigs/standard/rig.game_engine.json")))
    weights_def = json.load(open(os.path.join(MPFB_DATA, "rigs/standard/weights.game_engine.json")))["weights"]

    def group_center(cube_name):
        idxs = []
        for a, b in vgroups[cube_name]:
            idxs.extend(range(a, b + 1))
        return Vector(V_bl[idxs].mean(axis=0))

    def resolve_pt(spec):
        st = spec.get("strategy", "DEFAULT")
        if st == "CUBE" and spec.get("cube_name") in vgroups:
            return group_center(spec["cube_name"])
        elif st == "MEAN" and spec.get("vertex_indices"):
            idxs = [i for i in spec["vertex_indices"] if i < len(V_bl)]
            if idxs:
                return Vector(V_bl[idxs].mean(axis=0))
        elif st == "VERTEX" and "vertex_index" in spec:
            return Vector(V_bl[spec["vertex_index"]])
        elif st == "XYZ" and spec.get("vertex_indices"):
            vi = spec["vertex_indices"]
            return Vector((V_bl[vi[0], 0], V_bl[vi[2], 1], V_bl[vi[1], 2]))
        dp = spec.get("default_position", [0, 0, 0])
        return Vector((dp[0] * 0.106, -dp[2] * 0.106, dp[1] * 0.106))

    arm_data = bpy.data.armatures.new("WarriorRig")
    arm_obj = bpy.data.objects.new("WarriorRig", arm_data)
    bpy.context.scene.collection.objects.link(arm_obj)
    bpy.context.view_layer.objects.active = arm_obj
    bpy.ops.object.mode_set(mode="EDIT")

    ebones = {}
    for bname, binfo in rig_def.items():
        eb = arm_data.edit_bones.new(bname)
        head = resolve_pt(binfo["head"])
        tail = resolve_pt(binfo["tail"])
        if (tail - head).length < 0.008:
            tail = head + Vector((0, 0, 0.04))
        eb.head = head
        eb.tail = tail
        eb.roll = float(binfo.get("roll", 0.0))
        ebones[bname] = eb

    for bname, binfo in rig_def.items():
        pname = binfo.get("parent", "")
        if pname and pname in ebones:
            ebones[bname].parent = ebones[pname]
            ebones[bname].use_connect = False

    bpy.ops.object.mode_set(mode="OBJECT")
    return arm_obj, weights_def


def apply_weights_to_body(body_obj, arm_obj, weights_def, body_vert_map):
    for bname, pairs in weights_def.items():
        if not pairs:
            continue
        vg = body_obj.vertex_groups.get(bname) or body_obj.vertex_groups.new(name=bname)
        for v_old, w in pairs:
            v_new = body_vert_map.get(int(v_old))
            if v_new is not None and w > 1e-4:
                vg.add([v_new], float(w), "REPLACE")
    mod = body_obj.modifiers.new("Armature", "ARMATURE")
    mod.object = arm_obj
    body_obj.parent = arm_obj


def transfer_weights_from_body(target_obj, body_obj, arm_obj):
    for b in arm_obj.data.bones:
        if b.name not in target_obj.vertex_groups:
            target_obj.vertex_groups.new(name=b.name)
    dt = target_obj.modifiers.new("WeightTransfer", "DATA_TRANSFER")
    dt.object = body_obj
    dt.use_vert_data = True
    dt.data_types_verts = {"VGROUP_WEIGHTS"}
    dt.vert_mapping = "POLYINTERP_NEAREST"
    bpy.context.view_layer.objects.active = target_obj
    bpy.ops.object.modifier_apply(modifier=dt.name)
    mod = target_obj.modifiers.new("Armature", "ARMATURE")
    mod.object = arm_obj
    target_obj.parent = arm_obj


def parent_rigid_to_bone(obj, arm_obj, bone_name):
    vg = obj.vertex_groups.new(name=bone_name)
    vg.add(list(range(len(obj.data.vertices))), 1.0, "REPLACE")
    mod = obj.modifiers.new("Armature", "ARMATURE")
    mod.object = arm_obj
    obj.parent = arm_obj


def set_bone_rot(arm_obj, bname, rx_deg, ry_deg, rz_deg, frame):
    pb = arm_obj.pose.bones.get(bname)
    if pb is None:
        return
    pb.rotation_mode = "XYZ"
    pb.rotation_euler = Euler((math.radians(rx_deg), math.radians(ry_deg), math.radians(rz_deg)), "XYZ")
    pb.keyframe_insert(data_path="rotation_euler", frame=frame)


def apply_heroic_base_pose(arm_obj, frame, arm_relax=44.0, fist_curl=62.0, elbow_bend=12.0):
    set_bone_rot(arm_obj, "clavicle_l", 0.0, 0.0, -3.5, frame)
    set_bone_rot(arm_obj, "clavicle_r", 0.0, 0.0, 3.5, frame)
    set_bone_rot(arm_obj, "upperarm_l", 4.0, 0.0, -arm_relax, frame)
    set_bone_rot(arm_obj, "upperarm_r", 4.0, 0.0, arm_relax, frame)
    set_bone_rot(arm_obj, "lowerarm_l", 0.0, -elbow_bend, 6.0, frame)
    set_bone_rot(arm_obj, "lowerarm_r", 0.0, elbow_bend, -6.0, frame)
    set_bone_rot(arm_obj, "hand_l", 0.0, 0.0, -3.0, frame)
    set_bone_rot(arm_obj, "hand_r", 0.0, 0.0, 3.0, frame)

    for side, sgn in [("l", 1.0), ("r", -1.0)]:
        for finger in ["index", "middle", "ring", "pinky"]:
            set_bone_rot(arm_obj, f"{finger}_01_{side}", fist_curl * 0.85, 0.0, 0.0, frame)
            set_bone_rot(arm_obj, f"{finger}_02_{side}", fist_curl * 1.12, 0.0, 0.0, frame)
            set_bone_rot(arm_obj, f"{finger}_03_{side}", fist_curl * 0.78, 0.0, 0.0, frame)
        set_bone_rot(arm_obj, f"thumb_01_{side}", 18.0, sgn * 22.0, -sgn * 14.0, frame)
        set_bone_rot(arm_obj, f"thumb_02_{side}", 24.0, 0.0, 0.0, frame)
        set_bone_rot(arm_obj, f"thumb_03_{side}", 28.0, 0.0, 0.0, frame)

    set_bone_rot(arm_obj, "pelvis", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "spine_01", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "spine_02", -2.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "spine_03", -2.5, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "neck_01", 2.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "head", 1.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "thigh_l", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "thigh_r", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "calf_l", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "calf_r", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "foot_l", 0.0, 0.0, 0.0, frame)
    set_bone_rot(arm_obj, "foot_r", 0.0, 0.0, 0.0, frame)


def build_all_9_animations(arm_obj):
    bpy.context.view_layer.objects.active = arm_obj
    bpy.ops.object.mode_set(mode="POSE")
    arm_obj.animation_data_create()

    clip_specs = [
        ("idle_breathing", 70),
        ("idle_heroic_shift", 80),
        ("entry_intro", 48),
        ("training_prep", 60),
        ("victory_celebration", 56),
        ("pr_achievement", 60),
        ("meditation_recovery", 84),
        ("rank_evolution", 70),
        ("protective_stance", 64),
    ]

    for clip_name, total_frames in clip_specs:
        action = bpy.data.actions.new(name=clip_name)
        arm_obj.animation_data.action = action
        for pb in arm_obj.pose.bones:
            pb.rotation_mode = "XYZ"
            pb.rotation_euler = (0.0, 0.0, 0.0)
            pb.location = (0.0, 0.0, 0.0)

        n_steps = 12
        for k in range(n_steps + 1):
            t = k / n_steps
            frame = int(round(1 + t * (total_frames - 1)))
            s = math.sin(2.0 * math.pi * t)
            c = 0.5 - 0.5 * math.cos(2.0 * math.pi * t)

            apply_heroic_base_pose(arm_obj, frame)

            if clip_name == "idle_breathing":
                set_bone_rot(arm_obj, "spine_02", -2.0 - 2.2 * c, 0.8 * s, 0.0, frame)
                set_bone_rot(arm_obj, "spine_03", -2.5 - 2.6 * c, 1.2 * s, 0.0, frame)
                set_bone_rot(arm_obj, "clavicle_l", 0.0, 0.0, -3.5 + 2.0 * c, frame)
                set_bone_rot(arm_obj, "clavicle_r", 0.0, 0.0, 3.5 - 2.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_l", 4.0 + 1.4 * c, 0.0, -44.0 + 2.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", 4.0 + 1.4 * c, 0.0, 44.0 - 2.0 * c, frame)
                set_bone_rot(arm_obj, "head", 1.0 + 1.2 * c, 4.5 * s, 0.6 * s, frame)

            elif clip_name == "idle_heroic_shift":
                set_bone_rot(arm_obj, "pelvis", 0.0, 4.0 * s, 1.5 * s, frame)
                set_bone_rot(arm_obj, "spine_01", -1.0, -2.0 * s, -1.0 * s, frame)
                set_bone_rot(arm_obj, "spine_03", -4.0 - 2.0 * c, -3.0 * s, 0.0, frame)
                set_bone_rot(arm_obj, "upperarm_l", 5.5, 0.0, -42.0 + 3.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", 5.5, 0.0, 42.0 - 3.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -18.0 - 4.0 * c, 8.0, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 18.0 + 4.0 * c, -8.0, frame)
                set_bone_rot(arm_obj, "head", -1.5, -5.5 * s, 0.0, frame)

            elif clip_name == "entry_intro":
                ease = 1.0 - (1.0 - min(1.0, t * 1.25)) ** 3
                set_bone_rot(arm_obj, "spine_02", -8.0 * (1.0 - ease) - 2.0, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "upperarm_l", 10.0 * (1.0 - ease) + 4.0, 0.0, -34.0 - 10.0 * ease, frame)
                set_bone_rot(arm_obj, "upperarm_r", 10.0 * (1.0 - ease) + 4.0, 0.0, 34.0 + 10.0 * ease, frame)
                set_bone_rot(arm_obj, "head", 8.0 * (1.0 - ease) + 1.0, 0.0, 0.0, frame)

            elif clip_name == "training_prep":
                set_bone_rot(arm_obj, "spine_01", 8.0 * c, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "spine_03", -4.0 * c, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "upperarm_l", -32.0 * c + 4.0, 10.0 * c, -44.0 + 20.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", -32.0 * c + 4.0, -10.0 * c, 44.0 - 20.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -64.0 * c - 12.0, 10.0, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 64.0 * c + 12.0, -10.0, frame)
                set_bone_rot(arm_obj, "head", -6.0 * c, 0.0, 0.0, frame)

            elif clip_name == "victory_celebration":
                # Triumphant Warrior double-arm / heroic fist raise outward & upward (ZERO torso clipping!)
                set_bone_rot(arm_obj, "spine_02", -5.0 * c - 2.0, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "spine_03", -6.5 * c - 2.5, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "clavicle_l", 0.0, 0.0, -3.5 + 10.0 * c, frame)
                set_bone_rot(arm_obj, "clavicle_r", 0.0, 0.0, 3.5 - 10.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_l", 4.0 - 18.0 * c, -12.0 * c, -44.0 + 96.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", 4.0 - 18.0 * c, 12.0 * c, 44.0 - 96.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -52.0 * c - 12.0, 6.0, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 52.0 * c + 12.0, -6.0, frame)
                set_bone_rot(arm_obj, "head", -9.0 * c, 0.0, 0.0, frame)

            elif clip_name == "pr_achievement":
                set_bone_rot(arm_obj, "spine_02", -7.0 * c - 2.0, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "clavicle_l", 0.0, 0.0, -3.5 + 12.0 * c, frame)
                set_bone_rot(arm_obj, "clavicle_r", 0.0, 0.0, 3.5 - 12.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_l", 4.0 - 24.0 * c, -10.0 * c, -44.0 + 112.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", 4.0 - 24.0 * c, 10.0 * c, 44.0 - 112.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -38.0 * c - 12.0, 6.0, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 38.0 * c + 12.0, -6.0, frame)
                set_bone_rot(arm_obj, "head", -12.0 * c, 0.0, 0.0, frame)

            elif clip_name == "meditation_recovery":
                set_bone_rot(arm_obj, "spine_02", -1.0 - 3.5 * c, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "spine_03", -1.5 - 3.5 * c, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "upperarm_l", -8.0 * c + 4.0, 0.0, -44.0 + 6.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", -8.0 * c + 4.0, 0.0, 44.0 - 6.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -24.0 * c - 12.0, 6.0, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 24.0 * c + 12.0, -6.0, frame)
                set_bone_rot(arm_obj, "head", 6.0 * c, 0.0, 0.0, frame)

            elif clip_name == "rank_evolution":
                set_bone_rot(arm_obj, "spine_02", -8.0 * c - 2.0, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "spine_03", -6.0 * c - 2.5, 0.0, 0.0, frame)
                set_bone_rot(arm_obj, "upperarm_l", 10.0 * c + 4.0, -10.0 * c, -44.0 + 30.0 * c, frame)
                set_bone_rot(arm_obj, "upperarm_r", 10.0 * c + 4.0, 10.0 * c, 44.0 - 30.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -24.0 * c - 12.0, 6.0, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 24.0 * c + 12.0, -6.0, frame)
                set_bone_rot(arm_obj, "head", -14.0 * c, 0.0, 0.0, frame)

            elif clip_name == "protective_stance":
                set_bone_rot(arm_obj, "spine_01", 6.0 * c, 10.0 * c, 0.0, frame)
                set_bone_rot(arm_obj, "upperarm_l", -38.0 * c + 4.0, 16.0 * c, -44.0 + 24.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_l", 0.0, -72.0 * c - 12.0, 12.0, frame)
                set_bone_rot(arm_obj, "upperarm_r", -20.0 * c + 4.0, -10.0 * c, 44.0 - 16.0 * c, frame)
                set_bone_rot(arm_obj, "lowerarm_r", 0.0, 48.0 * c + 12.0, -8.0, frame)
                set_bone_rot(arm_obj, "head", -2.0, -10.0 * c, 0.0, frame)

        for fc in action.fcurves:
            for kp in fc.keyframe_points:
                kp.interpolation = "BEZIER"
                kp.handle_left_type = "AUTO_CLAMPED"
                kp.handle_right_type = "AUTO_CLAMPED"

        track = arm_obj.animation_data.nla_tracks.new()
        track.name = clip_name
        strip = track.strips.new(clip_name, 1, action)
        strip.action_frame_start = 1
        strip.action_frame_end = total_frames
        track.mute = False

    arm_obj.animation_data.action = None
    bpy.ops.object.mode_set(mode="OBJECT")


def triangulate_all_meshes():
    """Ensure every mesh is strictly triangulated so glTF 2.0 exports clean TANGENT frames with 0 errors."""
    for obj in list(bpy.data.objects):
        if obj.type != "MESH":
            continue
        bpy.ops.object.select_all(action="DESELECT")
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj
        tri = obj.modifiers.new("TriangulateForGltf", "TRIANGULATE")
        tri.quad_method = "BEAUTY"
        tri.ngon_method = "BEAUTY"
        bpy.ops.object.modifier_apply(modifier=tri.name)


# ─────────────────────────────────────────────────────────────────────────────
# 5. MAIN EXECUTION
# ─────────────────────────────────────────────────────────────────────────────

def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.scene.render.fps = 24

    print("[Phase 7.1B v2] Step 1: Loading & morphing CC0 MakeHuman hm08 anatomical base mesh...")
    V_raw, V_bl, UVs, faces_v, faces_uv, vgroups, body_set = build_morphed_hm08()

    body_old_to_new, body_verts = {}, []
    for old_i in sorted(body_set):
        body_old_to_new[old_i] = len(body_verts)
        body_verts.append(V_bl[old_i])
    body_verts = np.array(body_verts, dtype=np.float64)

    body_faces_v, body_faces_uv = [], []
    for fv, fuv in zip(faces_v, faces_uv):
        if all(i in body_old_to_new for i in fv):
            body_faces_v.append([body_old_to_new[i] for i in fv])
            body_faces_uv.append(fuv)
    body_obj = create_mesh_object("warrior_body", body_verts, body_faces_v, UVs, body_faces_uv)

    def jpos(name):
        idxs = []
        for a, b in vgroups[name]:
            idxs.extend(range(a, b + 1))
        return Vector(V_bl[idxs].mean(axis=0))

    eye_l, eye_r = jpos("joint-l-eye"), jpos("joint-r-eye")
    head_pos, head_top, neck_pos = jpos("joint-head"), jpos("joint-head-2"), jpos("joint-neck")
    sh_l, sh_r = jpos("joint-l-shoulder"), jpos("joint-r-shoulder")
    el_l, el_r = jpos("joint-l-elbow"), jpos("joint-r-elbow")
    ha_l, ha_r = jpos("joint-l-hand"), jpos("joint-r-hand")
    sp1, sp2, sp3 = jpos("joint-spine-1"), jpos("joint-spine-2"), jpos("joint-spine-3")
    pelvis_pos = jpos("joint-pelvis")
    knee_l, knee_r = jpos("joint-l-knee"), jpos("joint-r-knee")
    ankle_l, ankle_r = jpos("joint-l-ankle"), jpos("joint-r-ankle")

    print("[Phase 7.1B v2] Step 2: Fitting CC0 MakeHuman eyeballs (stripping opaque cornea shell)...")
    eye_v, eye_uvs, eye_fv, eye_fuv = fit_mhclo_mesh(
        os.path.join(CC0_ASSETS, "eyes/high-poly.mhclo"),
        os.path.join(CC0_ASSETS, "eyes/high-poly.obj"),
        V_bl,
    )
    eyes_obj = create_mesh_object("warrior_eyes", eye_v, eye_fv, eye_uvs, eye_fuv)
    strip_outer_cornea_shells(eyes_obj)
    eyes_obj.data.materials.append(make_eye_material())

    print("[Phase 7.1B v2] Step 3: Baking 1024x1024 Warrior skin + feathered eyebrows + 3-day stubble + hairline...")
    bake_warrior_skin_textures(body_obj, head_pos, eye_l, eye_r)

    print("[Phase 7.1B v2] Step 4: Preparing pre-tinted 512x512 glTF-native CC0 PBR material sets...")
    cuir_d, cuir_o, cuir_n = resize_and_tint_pbr_set(
        "bronze_cuirass", "metal_plate_02", "metal_plate_02",
        tint_rgb=(0.68, 0.52, 0.31), contrast=1.12, brightness=1.18,
        rough_min=0.34, rough_max=0.56, metallic_val=0.84, target_size=512
    )
    arm_d, arm_o, arm_n = resize_and_tint_pbr_set(
        "bronze_armor", "metal_plate_02", "metal_plate_02",
        tint_rgb=(0.62, 0.47, 0.28), contrast=1.10, brightness=1.15,
        rough_min=0.36, rough_max=0.58, metallic_val=0.84, target_size=512
    )
    acc_d, acc_o, acc_n = resize_and_tint_pbr_set(
        "bronze_accent", "metal_plate_02", "metal_plate_02",
        tint_rgb=(0.82, 0.65, 0.37), contrast=1.08, brightness=1.22,
        rough_min=0.26, rough_max=0.46, metallic_val=0.88, target_size=512
    )
    lth_d, lth_o, lth_n = resize_and_tint_pbr_set(
        "dark_leather", "brown_leather", "brown_leather",
        tint_rgb=(0.24, 0.16, 0.11), contrast=1.15, brightness=1.12,
        rough_min=0.48, rough_max=0.72, metallic_val=0.04, target_size=512
    )
    clo_d, clo_o, clo_n = resize_and_tint_pbr_set(
        "charcoal_cloth", "cotton_jersey", "cotton_jersey",
        tint_rgb=(0.13, 0.145, 0.18), contrast=1.08, brightness=1.02,
        rough_min=0.78, rough_max=0.92, metallic_val=0.0, target_size=512
    )
    stn_d, stn_o, stn_n = resize_and_tint_pbr_set(
        "obsidian_stone", "castle_wall_slates", "castle_wall_slates",
        tint_rgb=(0.14, 0.155, 0.20), contrast=1.25, brightness=1.05,
        rough_min=0.54, rough_max=0.82, metallic_val=0.06, target_size=512
    )
    cap_d, cap_o, cap_n = resize_and_tint_pbr_set(
        "crimson_cape", "cotton_jersey", "cotton_jersey",
        tint_rgb=(0.45, 0.08, 0.10), contrast=1.08, brightness=1.05,
        rough_min=0.76, rough_max=0.90, metallic_val=0.0, target_size=512
    )
    hir_d, hir_o, hir_n = resize_and_tint_pbr_set(
        "buzz_hair", "cotton_jersey", "cotton_jersey",
        tint_rgb=(0.06, 0.05, 0.042), contrast=1.20, brightness=0.95,
        rough_min=0.72, rough_max=0.88, metallic_val=0.0, target_size=256
    )

    mat_cuirass_primary = make_direct_gltf_pbr_material("mat_cuirass_primary", cuir_d, cuir_o, cuir_n, metallic=0.84, normal_strength=0.80, uv_scale=(2.4, 2.4, 2.4))
    mat_armor_primary = make_direct_gltf_pbr_material("mat_armor_primary", arm_d, arm_o, arm_n, metallic=0.84, normal_strength=0.85, uv_scale=(2.8, 2.8, 2.8))
    mat_armor_accent = make_direct_gltf_pbr_material("mat_armor_accent", acc_d, acc_o, acc_n, metallic=0.88, normal_strength=0.75, uv_scale=(3.2, 3.2, 3.2))
    mat_leather = make_direct_gltf_pbr_material("mat_warrior_leather", lth_d, lth_o, lth_n, metallic=0.04, normal_strength=0.95, uv_scale=(2.6, 2.6, 2.6))
    mat_tunic = make_direct_gltf_pbr_material("mat_warrior_tunic", clo_d, clo_o, clo_n, metallic=0.0, normal_strength=0.65, uv_scale=(3.2, 3.2, 3.2))
    mat_stone = make_direct_gltf_pbr_material("mat_pedestal_stone", stn_d, stn_o, stn_n, metallic=0.06, normal_strength=1.05, uv_scale=(1.6, 1.6, 1.6))
    mat_cape = make_direct_gltf_pbr_material("mat_cape", cap_d, cap_o, cap_n, metallic=0.0, normal_strength=0.65, uv_scale=(2.5, 2.5, 2.5))
    mat_hair = make_direct_gltf_pbr_material("mat_warrior_hair", hir_d, hir_o, hir_n, metallic=0.0, normal_strength=0.55, uv_scale=(10.0, 10.0, 10.0))

    meander_png = build_greek_meander_band_texture(os.path.join(WORK_TEX_DIR, "tunic_meander.png"))
    mat_meander = make_meander_tunic_material("mat_warrior_meander", meander_png, clo_n)
    mat_pedestal_ring = make_simple_pbr_material(
        "mat_pedestal_ring", (0.85, 0.65, 0.24, 1.0), metallic=0.90, roughness=0.26,
        emissive=(0.95, 0.72, 0.22), emissive_strength=0.85
    )
    mat_aura = make_simple_pbr_material(
        "mat_aura", (0.95, 0.76, 0.26, 1.0), metallic=0.20, roughness=0.25,
        emissive=(0.98, 0.78, 0.24), emissive_strength=1.40
    )

    print("[Phase 7.1B v2] Step 5: Sculpting clean buzz-cut hair cap & full charcoal trousers...")
    hair_cap = create_smooth_buzz_hair_cap(body_obj, head_pos, eye_l, eye_r, mat_hair)

    # Full charcoal combat trousers (strict abs(x) < 0.28 so hands are NEVER touched; runs down to boot top!)
    waist_z = pelvis_pos.z + 0.088
    trousers_obj = extract_clean_clothing_shell(
        "warrior_trousers", body_obj,
        lambda c, n: abs(c.x) < 0.285 and (ankle_l.z + 0.055) < c.z < (waist_z - 0.015),
        offset=0.0058, thickness=0.0042, smooth_iters=3, material=mat_tunic, uv_scale=2.8
    )

    print("[Phase 7.1B v2] Step 6: Building crisp Shrinkwrap forged armour, pauldrons, vambraces, greaves & closed boots...")
    chestplate_obj = build_sculpted_cuirass_and_belt(
        body_obj, sh_l, sp1, sp2, sp3, neck_pos, pelvis_pos,
        mat_cuirass_primary, mat_armor_primary, mat_armor_accent, mat_leather, mat_tunic, mat_meander
    )
    pauldron_l = create_seated_3tier_pauldron("equip_pauldron_l", +1.0, sh_l, el_l, mat_armor_primary, mat_armor_accent, mat_leather)
    pauldron_r = create_seated_3tier_pauldron("equip_pauldron_r", -1.0, sh_r, el_r, mat_armor_primary, mat_armor_accent, mat_leather)
    gauntlet_l = create_sculpted_vambrace("equip_gauntlet_l", +1.0, body_obj, el_l, ha_l, mat_armor_primary, mat_armor_accent, mat_leather)
    gauntlet_r = create_sculpted_vambrace("equip_gauntlet_r", -1.0, body_obj, el_r, ha_r, mat_armor_primary, mat_armor_accent, mat_leather)
    greave_l = create_sculpted_greave_and_warrior_boot("equip_greave_l", +1.0, body_obj, knee_l, ankle_l, mat_armor_primary, mat_armor_accent, mat_leather)
    greave_r = create_sculpted_greave_and_warrior_boot("equip_greave_r", -1.0, body_obj, knee_r, ankle_r, mat_armor_primary, mat_armor_accent, mat_leather)
    pedestal_obj = create_obsidian_sanctuary_pedestal(mat_stone, mat_pedestal_ring, mat_armor_primary)
    cape_obj, crown_obj, aura_obj = create_modular_cosmetic_nodes(head_top.z, sh_l.z, mat_cape, mat_armor_accent, mat_aura)

    print("[Phase 7.1B v3] Step 7: Hiding covered boot-interior foot skin, triangulating & rigging 53-bone skeleton...")
    # Shrink covered foot-interior vertices inside boots slightly inward so ZERO toes can ever poke through!
    for v in body_obj.data.vertices:
        if v.co.z < ankle_l.z + 0.015:
            v.co.y = v.co.y * 0.72 + ankle_l.y * 0.28
            v.co.z = max(v.co.z, 0.032)
    body_obj.data.update()

    triangulate_all_meshes()
    arm_obj, weights_def = create_game_engine_armature(V_bl, vgroups)
    apply_weights_to_body(body_obj, arm_obj, weights_def, body_old_to_new)

    parent_rigid_to_bone(eyes_obj, arm_obj, "head")
    parent_rigid_to_bone(hair_cap, arm_obj, "head")
    parent_rigid_to_bone(crown_obj, arm_obj, "head")
    transfer_weights_from_body(trousers_obj, body_obj, arm_obj)
    transfer_weights_from_body(chestplate_obj, body_obj, arm_obj)
    transfer_weights_from_body(gauntlet_l, body_obj, arm_obj)
    transfer_weights_from_body(gauntlet_r, body_obj, arm_obj)
    transfer_weights_from_body(greave_l, body_obj, arm_obj)
    transfer_weights_from_body(greave_r, body_obj, arm_obj)
    parent_rigid_to_bone(pauldron_l, arm_obj, "upperarm_l")
    parent_rigid_to_bone(pauldron_r, arm_obj, "upperarm_r")
    parent_rigid_to_bone(cape_obj, arm_obj, "spine_03")
    parent_rigid_to_bone(aura_obj, arm_obj, "spine_03")
    parent_rigid_to_bone(pedestal_obj, arm_obj, "Root")

    print("[Phase 7.1B v2] Step 8: Authoring all 9 natural living RPG animations...")
    build_all_9_animations(arm_obj)

    bpy.ops.file.pack_all()
    bpy.ops.wm.save_as_mainfile(filepath=OUT_BLEND, compress=True)
    print(f"[Phase 7.1B v2] Saved editable source .blend -> {OUT_BLEND} ({os.path.getsize(OUT_BLEND):,} bytes)")

    bpy.ops.export_scene.gltf(
        filepath=OUT_GLB,
        export_format="GLB",
        export_image_format="JPEG",
        export_image_quality=85,
        export_texcoords=True,
        export_normals=True,
        export_tangents=True,
        export_materials="EXPORT",
        export_skins=True,
        export_all_influences=False,
        export_animations=True,
        export_animation_mode="NLA_TRACKS",
        export_bake_animation=True,
        export_frame_step=2,
        export_optimize_animation_size=True,
        export_yup=True,
    )
    glb_sz = os.path.getsize(OUT_GLB)
    print(f"[Phase 7.1B v2] Exported production GLB -> {OUT_GLB} ({glb_sz:,} bytes / {glb_sz/(1024*1024):.2f} MiB)")


if __name__ == "__main__":
    main()
