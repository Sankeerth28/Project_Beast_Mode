#!/usr/bin/env python3
"""
Stage C3.2B — Unified Material System (Matching Approved Stage C3.1B Helmet Benchmark)
+ 2048x2048 Hero Skin/Face Bake (Soft Feathered Hairline, Rich Stubble, Pore Detail)
+ Mobile RGB PNG Texture Optimization Support.
"""

import math
import os
import sys
import bpy
import numpy as np

HELMET_TEX_DIR = os.path.abspath("assets_src/characters/stage_c3_1b_helmet/textures")
C3_1B_SCRIPT_DIR = os.path.abspath("scripts/ascension_character_3d_pipeline/c3_1b_helmet")
if C3_1B_SCRIPT_DIR not in sys.path:
    sys.path.insert(0, C3_1B_SCRIPT_DIR)

import texture_authoring as helm_tex


def _save_image_rgb(arr: np.ndarray, out_path: str, colorspace: str = "sRGB", size_override: int = None) -> str:
    """Save opaque PNG as strict 24-bit RGB (3 channels, ~25-40% smaller than RGBA in GLB)."""
    h, w = arr.shape[:2]
    if size_override and size_override < w:
        step = max(1, w // size_override)
        arr = arr[::step, ::step]
        h, w = arr.shape[:2]

    rgba = np.ones((h, w, 4), dtype=np.float32)
    rgba[:, :, :3] = np.clip(arr[:, :, :3], 0.0, 1.0)
    img = bpy.data.images.new(os.path.basename(out_path), width=w, height=h, alpha=False, float_buffer=False)
    img.colorspace_settings.name = colorspace
    img.pixels.foreach_set(rgba.ravel())
    img.filepath_raw = out_path
    img.file_format = "PNG"

    scene = bpy.context.scene
    old_cm = scene.render.image_settings.color_mode
    old_cd = scene.render.image_settings.color_depth
    scene.render.image_settings.color_mode = "RGB"
    scene.render.image_settings.color_depth = "8"
    img.save_render(out_path, scene=scene)
    scene.render.image_settings.color_mode = old_cm
    scene.render.image_settings.color_depth = old_cd
    bpy.data.images.remove(img)
    return out_path


def ensure_gltf_occlusion_group():
    name = "glTF Material Output"
    if name in bpy.data.node_groups:
        return bpy.data.node_groups[name]
    ng = bpy.data.node_groups.new(name, "ShaderNodeTree")
    ng.interface.new_socket(name="Occlusion", in_out="INPUT", socket_type="NodeSocketFloat")
    return ng


def _load_tex(path: str, colorspace: str = "sRGB"):
    img = bpy.data.images.load(path, check_existing=True)
    img.colorspace_settings.name = colorspace
    img.pack()
    return img


def make_pbr_material(
    name: str,
    albedo_path: str,
    normal_path: str,
    orm_path: str,
    normal_strength: float = 1.0,
    alpha_mask: bool = False,
    alpha_cutoff: float = 0.40,
    double_sided: bool = False,
):
    if name in bpy.data.materials:
        bpy.data.materials.remove(bpy.data.materials[name])
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    mat.use_backface_culling = not double_sided
    if alpha_mask:
        if hasattr(mat, "blend_method"):
            mat.blend_method = "CLIP"
        if hasattr(mat, "alpha_threshold"):
            mat.alpha_threshold = alpha_cutoff

    nt = mat.node_tree
    nt.nodes.clear()

    out = nt.nodes.new("ShaderNodeOutputMaterial")
    out.location = (640, 0)

    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.location = (240, 0)
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    tex_col = nt.nodes.new("ShaderNodeTexImage")
    tex_col.location = (-420, 260)
    tex_col.image = _load_tex(albedo_path, "sRGB")
    if alpha_mask:
        tex_col.extension = "EXTEND"
        if "Specular IOR Level" in bsdf.inputs:
            bsdf.inputs["Specular IOR Level"].default_value = 0.14
        math_clip = nt.nodes.new("ShaderNodeMath")
        math_clip.operation = "GREATER_THAN"
        math_clip.inputs[1].default_value = alpha_cutoff
        math_clip.location = (-80, 120)
        nt.links.new(tex_col.outputs["Alpha"], math_clip.inputs[0])
        nt.links.new(math_clip.outputs["Value"], bsdf.inputs["Alpha"])
    nt.links.new(tex_col.outputs["Color"], bsdf.inputs["Base Color"])

    tex_orm = nt.nodes.new("ShaderNodeTexImage")
    tex_orm.location = (-420, -40)
    tex_orm.image = _load_tex(orm_path, "Non-Color")
    if alpha_mask:
        tex_orm.extension = "EXTEND"

    sep = nt.nodes.new("ShaderNodeSeparateColor")
    sep.location = (-140, -40)
    nt.links.new(tex_orm.outputs["Color"], sep.inputs["Color"])
    nt.links.new(sep.outputs["Green"], bsdf.inputs["Roughness"])
    nt.links.new(sep.outputs["Blue"], bsdf.inputs["Metallic"])

    gltf_ao = nt.nodes.new("ShaderNodeGroup")
    gltf_ao.node_tree = ensure_gltf_occlusion_group()
    gltf_ao.location = (240, -340)
    nt.links.new(sep.outputs["Red"], gltf_ao.inputs["Occlusion"])

    tex_norm = nt.nodes.new("ShaderNodeTexImage")
    tex_norm.location = (-420, -340)
    tex_norm.image = _load_tex(normal_path, "Non-Color")
    if alpha_mask:
        tex_norm.extension = "EXTEND"

    nmap = nt.nodes.new("ShaderNodeNormalMap")
    nmap.location = (-100, -340)
    nmap.inputs["Strength"].default_value = normal_strength
    nt.links.new(tex_norm.outputs["Color"], nmap.inputs["Color"])
    nt.links.new(nmap.outputs["Normal"], bsdf.inputs["Normal"])

    return mat


def author_leather_and_cloth_textures(out_dir: str, size: int = 1024) -> dict:
    """Author Oiled Leather (#2D2018), Charcoal Battle-Twill (#1C2026) & Spartan Hazel Eyes."""
    os.makedirs(out_dir, exist_ok=True)
    print("[TEX C3.2B 1/3] Authoring Oiled Leather, Woven Battle-Twill & Hero Eyes (RGB PNG)...", flush=True)

    # 1. Oiled Leather (#2D2018) with fine pebble grain + natural sheen contrast
    fbm_l1 = helm_tex._tileable_fbm(size, base_freq=10, octaves=4, seed=811)
    fbm_l2 = helm_tex._tileable_fbm(size, base_freq=40, octaves=3, seed=812)
    pebble = helm_tex._tileable_voronoi_hammered(size, n_cells=64, seed=813)
    h_leather = 0.44 * pebble + 0.34 * fbm_l1 + 0.22 * fbm_l2
    nor_leather = helm_tex._height_to_normal(h_leather, strength=1.65)

    dark_l = np.array([30, 20, 14], dtype=np.float32) / 255.0
    worn_l = np.array([76, 51, 34], dtype=np.float32) / 255.0
    tone_l = np.clip(0.20 + 0.50 * fbm_l1 + 0.30 * pebble, 0.0, 1.0)[..., None]
    alb_leather = dark_l * (1.0 - tone_l) + worn_l * tone_l
    rough_l = np.clip(0.66 - 0.14 * pebble + 0.08 * (fbm_l1 - 0.5), 0.48, 0.75)
    ao_l = np.clip(0.82 + 0.18 * pebble, 0.76, 1.0)
    met_l = np.full((size, size), 0.02, dtype=np.float32)
    orm_leather = np.stack([ao_l, rough_l, met_l], axis=2)

    # 2. Charcoal Battle-Twill Cloth (#1C2026) — deeper matte woven texture
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u = xx / size
    v = yy / size
    twill = 0.5 + 0.5 * np.sin((u * 190.0 + v * 190.0) * 2.0 * math.pi)
    cross = 0.5 + 0.5 * np.sin((u * 190.0 - v * 190.0) * 2.0 * math.pi)
    fbm_c = helm_tex._tileable_fbm(size, base_freq=10, octaves=4, seed=914)
    h_cloth = 0.48 * twill + 0.24 * cross + 0.28 * fbm_c
    nor_cloth = helm_tex._height_to_normal(h_cloth, strength=1.35)

    c_dark = np.array([20, 23, 29], dtype=np.float32) / 255.0
    c_light = np.array([40, 45, 54], dtype=np.float32) / 255.0
    tone_c = np.clip(0.22 + 0.46 * fbm_c + 0.32 * twill, 0.0, 1.0)[..., None]
    alb_cloth = c_dark * (1.0 - tone_c) + c_light * tone_c
    rough_c = np.clip(0.87 + 0.07 * (fbm_c - 0.5) - 0.03 * twill, 0.80, 0.95)
    ao_c = np.clip(0.84 + 0.16 * twill, 0.78, 1.0)
    met_c = np.zeros((size, size), dtype=np.float32)
    orm_cloth = np.stack([ao_c, rough_c, met_c], axis=2)

    # 3. Heroic Hazel-Olive Spartan Eyes (512x512 RGB with subtle upper-lid sclera ambient shadow)
    es = 512
    ey, ex = np.mgrid[0:es, 0:es].astype(np.float32)
    eu = ex / es - 0.5
    ev = ey / es - 0.5
    r = np.sqrt(eu * eu + ev * ev)
    ang = np.arctan2(ev, eu)

    radial_fibers = (
        0.5
        + 0.30 * np.sin(ang * 44.0 + 3.0 * np.sin(r * 45.0))
        + 0.20 * np.sin(ang * 89.0 - 2.0 * np.cos(r * 62.0))
    )
    sclera = np.array([214, 206, 198], dtype=np.float32) / 255.0
    sclera_edge = np.array([148, 126, 118], dtype=np.float32) / 255.0
    sclera_fade = np.clip((r - 0.24) / 0.25, 0.0, 1.0)[..., None]
    eye_col = sclera * (1.0 - 0.48 * sclera_fade) + sclera_edge * (0.48 * sclera_fade)

    # Subtle upper-lid shadow cast onto upper eyeball for realistic grounded depth
    upper_shadow = np.clip((ev - 0.04) / 0.18, 0.0, 1.0)[..., None]
    eye_col = eye_col * (1.0 - 0.40 * upper_shadow)

    iris_outer = np.array([18, 12, 8], dtype=np.float32) / 255.0
    iris_mid = np.array([68, 46, 24], dtype=np.float32) / 255.0
    iris_amber = np.array([116, 82, 38], dtype=np.float32) / 255.0

    t_iris = np.clip((r - 0.088) / 0.138, 0.0, 1.0)
    iris_c = iris_amber * (1.0 - t_iris[..., None]) + iris_mid * t_iris[..., None]
    iris_c = iris_c * (0.72 + 0.44 * radial_fibers[..., None])
    limbal = np.clip((r - 0.190) / 0.032, 0.0, 1.0)[..., None]
    iris_c = iris_c * (1.0 - 0.85 * limbal) + iris_outer * (0.85 * limbal)

    in_iris = np.clip((0.230 - r) / 0.012, 0.0, 1.0)[..., None]
    eye_col = eye_col * (1.0 - in_iris) + iris_c * in_iris
    in_pupil = np.clip((0.094 - r) / 0.008, 0.0, 1.0)[..., None]
    eye_col = eye_col * (1.0 - in_pupil) + np.array([0.012, 0.012, 0.014], dtype=np.float32) * in_pupil

    return {
        "leather": {
            "albedo": _save_image_rgb(alb_leather, os.path.join(out_dir, "oiled_leather_albedo.png"), "sRGB"),
            "normal": _save_image_rgb(nor_leather, os.path.join(out_dir, "oiled_leather_normal.png"), "Non-Color"),
            "orm": _save_image_rgb(orm_leather, os.path.join(out_dir, "oiled_leather_orm.png"), "Non-Color"),
        },
        "cloth": {
            "albedo": _save_image_rgb(alb_cloth, os.path.join(out_dir, "charcoal_cloth_albedo.png"), "sRGB"),
            "normal": _save_image_rgb(nor_cloth, os.path.join(out_dir, "charcoal_cloth_normal.png"), "Non-Color"),
            "orm": _save_image_rgb(orm_cloth, os.path.join(out_dir, "charcoal_cloth_orm.png"), "Non-Color"),
        },
        "eyes": {
            "albedo": _save_image_rgb(eye_col, os.path.join(out_dir, "warrior_eyes_albedo.png"), "sRGB"),
        },
    }


def author_warrior_skin_from_mesh(body_obj, out_dir: str, size: int = 2048) -> dict:
    """
    Bake exact 3D local coordinates & anatomical AO at 2048x2048 from `warrior_body` in UV space,
    synthesizing razor-sharp Spartan face & skin (#B6896A):
      - Softly feathered athletic buzz-cut hairline & tapered temple fade (zero stair-stepping!)
      - Rich sculpted eyebrows + natural upper/lower eyelash/eyelid contrast
      - Balanced 3-day jawline beard stubble + sculpted mustache & soul-patch matching Stage C2 Details Panel 2
      - Subtle warm skin undertones, pore micro-normal, and clavicle/bicep/face AO
    """
    os.makedirs(out_dir, exist_ok=True)
    print(f"[TEX C3.2B 2/3] Baking {size}x{size} High-Craft Face/Skin Position + AO...", flush=True)

    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.use_denoising = False

    orig_mats = list(body_obj.data.materials)

    pos_mat = bpy.data.materials.new("_BakePosMat")
    pos_mat.use_nodes = True
    pnt = pos_mat.node_tree
    pnt.nodes.clear()
    pout = pnt.nodes.new("ShaderNodeOutputMaterial")
    pemit = pnt.nodes.new("ShaderNodeEmission")
    pgeom = pnt.nodes.new("ShaderNodeNewGeometry")
    psep = pnt.nodes.new("ShaderNodeSeparateXYZ")
    pcomb = pnt.nodes.new("ShaderNodeCombineXYZ")
    pnt.links.new(pgeom.outputs["Position"], psep.inputs["Vector"])

    for ch, sc, off in [("X", 1.0 / 1.40, 0.50), ("Y", 1.0 / 0.70, 0.50 / 0.70), ("Z", 1.0 / 2.00, 0.05 / 2.00)]:
        m = pnt.nodes.new("ShaderNodeMath")
        m.operation = "MULTIPLY_ADD"
        m.inputs[1].default_value = sc
        m.inputs[2].default_value = off
        pnt.links.new(psep.outputs[ch], m.inputs[0])
        pnt.links.new(m.outputs["Value"], pcomb.inputs[ch])

    pnt.links.new(pcomb.outputs["Vector"], pemit.inputs["Color"])
    pnt.links.new(pemit.outputs["Emission"], pout.inputs["Surface"])

    pos_img = bpy.data.images.new("_BakePosFloat", width=size, height=size, alpha=False, float_buffer=True)
    pos_img.colorspace_settings.name = "Non-Color"
    ptex = pnt.nodes.new("ShaderNodeTexImage")
    ptex.image = pos_img
    pnt.nodes.active = ptex

    body_obj.data.materials.clear()
    body_obj.data.materials.append(pos_mat)
    bpy.ops.object.select_all(action="DESELECT")
    body_obj.select_set(True)
    bpy.context.view_layer.objects.active = body_obj

    hidden_bake = []
    for o in bpy.data.objects:
        if o != body_obj and o.type == "MESH" and not o.hide_render:
            o.hide_render = True
            hidden_bake.append(o)

    try:
        scene.cycles.samples = 1
        scene.render.bake.margin = 10
        bpy.ops.object.bake(type="EMIT")
        pos_arr = np.array(pos_img.pixels[:], dtype=np.float32).reshape((size, size, 4))

        ao_mat = bpy.data.materials.new("_BakeAoMat")
        ao_mat.use_nodes = True
        ant = ao_mat.node_tree
        ant.nodes.clear()
        aout = ant.nodes.new("ShaderNodeOutputMaterial")
        aemit = ant.nodes.new("ShaderNodeEmission")
        ao_node = ant.nodes.new("ShaderNodeAmbientOcclusion")
        ao_node.samples = 12
        ao_node.inputs["Distance"].default_value = 0.042
        ant.links.new(ao_node.outputs["AO"], aemit.inputs["Color"])
        ant.links.new(aemit.outputs["Emission"], aout.inputs["Surface"])

        ao_img = bpy.data.images.new("_BakeAoFloat", width=size, height=size, alpha=False, float_buffer=True)
        ao_img.colorspace_settings.name = "Non-Color"
        atex = ant.nodes.new("ShaderNodeTexImage")
        atex.image = ao_img
        ant.nodes.active = atex

        body_obj.data.materials.clear()
        body_obj.data.materials.append(ao_mat)
        scene.cycles.samples = 8
        bpy.ops.object.bake(type="EMIT")
        ao_arr = np.clip(np.array(ao_img.pixels[:], dtype=np.float32).reshape((size, size, 4))[:, :, 0], 0.42, 1.0)
    finally:
        for o in hidden_bake:
            o.hide_render = False

    x = (pos_arr[:, :, 0] - 0.50) * 1.40
    y = pos_arr[:, :, 1] * 0.70 - 0.50
    z = pos_arr[:, :, 2] * 2.00 - 0.05
    ax = np.abs(x)

    eye_y = -0.1380
    eye_z = 1.7115

    fbm_macro = helm_tex._tileable_fbm(size, base_freq=10, octaves=4, seed=701)
    fbm_pores = helm_tex._tileable_fbm(size, base_freq=92, octaves=3, seed=702)
    rng = np.random.default_rng(703)
    micro_follicle = rng.uniform(0.0, 1.0, (size, size)).astype(np.float32)

    # Target Reference Skin #B6896A under AgX key lighting (warm sun-weathered bronze-olive)
    skin_base = np.array([148, 102, 76], dtype=np.float32) / 255.0
    skin_warm = np.array([124, 82, 58], dtype=np.float32) / 255.0
    skin_flush = np.array([152, 92, 72], dtype=np.float32) / 255.0

    macro_t = np.clip(0.24 + 0.52 * fbm_macro, 0.0, 1.0)[..., None]
    col = skin_base * (1.0 - macro_t * 0.46) + skin_warm * (macro_t * 0.46)

    # Warm flush on cheekbones, nasal bridge & ears
    cheek_mask = np.exp(-(((ax - 0.036) / 0.022) ** 2 + ((y - (eye_y + 0.008)) / 0.018) ** 2 + ((z - (eye_z - 0.025)) / 0.016) ** 2))
    nose_mask = np.exp(-(((ax) / 0.011) ** 2 + ((z - (eye_z - 0.024)) / 0.024) ** 2)) * (y < eye_y + 0.005)
    ear_warm = np.exp(-(((ax - 0.078) / 0.012) ** 2 + ((y - (-0.040)) / 0.024) ** 2 + ((z - 1.700) / 0.024) ** 2))
    warm_w = np.clip(0.22 * cheek_mask + 0.16 * nose_mask + 0.16 * ear_warm, 0.0, 0.28)[..., None]
    col = col * (1.0 - warm_w) + skin_flush * warm_w

    ao_shade = np.power(ao_arr, 1.24)[..., None]
    col = col * (0.64 + 0.36 * ao_shade)

    # Orbital crease + natural dark eyelash border framing upper & lower lids
    lid_ring = np.exp(-(((ax - 0.032) / 0.014) ** 2 + ((z - (eye_z + 0.002)) / 0.010) ** 2)) * (y < eye_y + 0.016)
    col = col * (1.0 - 0.34 * lid_ring[..., None])
    lash_line = np.exp(-(((ax - 0.032) / 0.0115) ** 2 + ((z - (eye_z + 0.0042)) / 0.0024) ** 2)) * (y < eye_y + 0.014)
    col = col * (1.0 - 0.62 * lash_line[..., None])

    # Masculine sculpted lips & philtrum shading
    lip_w = np.exp(-(((ax) / 0.022) ** 2 + ((z - (eye_z - 0.067)) / 0.0080) ** 2)) * (y < eye_y + 0.016)
    lip_col = np.array([112, 66, 58], dtype=np.float32) / 255.0
    col = col * (1.0 - 0.50 * lip_w[..., None]) + lip_col * (0.50 * lip_w[..., None])

    # Natural high-density sculpted eyebrows (micro-hair noise texture — ZERO sine-stripe hatching!)
    t_b = np.clip((ax - 0.007) / 0.050, 0.0, 1.0)
    brow_cz = eye_z + 0.0175 + 0.0045 * np.sin(t_b * math.pi * 0.78) - 0.0038 * (1.0 - t_b)
    half_h = 0.0048 * (1.0 - 0.45 * (t_b ** 1.5))
    dz_b = np.abs(z - brow_cz)
    in_brow_zone = (y < eye_y + 0.018) & (ax > 0.007) & (ax < 0.057) & (dz_b < half_h)
    edge_bx = np.clip((ax - 0.007) / 0.006, 0.0, 1.0) * np.clip((0.057 - ax) / 0.010, 0.0, 1.0)
    edge_bz = np.clip(1.0 - (dz_b / np.maximum(1e-5, half_h)) ** 1.75, 0.0, 1.0)
    brow_grain = 0.76 + 0.24 * (0.55 * fbm_pores + 0.45 * micro_follicle)
    brow_mask = np.where(in_brow_zone, edge_bx * edge_bz * brow_grain * 0.86, 0.0)[..., None]
    brow_col = np.array([20, 15, 12], dtype=np.float32) / 255.0
    col = col * (1.0 - brow_mask) + brow_col * brow_mask

    # Richer disciplined Spartan stubble + mustache + soul patch matching Stage C2 Details Panel 2
    jaw_top_z = (eye_z - 0.044) - 0.012 * (ax / 0.072) + 0.022 * np.clip((y - (eye_y + 0.012)) / 0.052, 0.0, 1.0)
    in_jaw = (y < eye_y + 0.066) & (z > eye_z - 0.130) & (z < jaw_top_z)
    top_f = np.clip((jaw_top_z - z) / 0.024, 0.0, 1.0)
    bot_f = np.clip((z - (eye_z - 0.126)) / 0.026, 0.0, 1.0)
    back_f = np.clip((eye_y + 0.064 - y) / 0.020, 0.0, 1.0)
    lip_excl = np.clip((np.abs(z - (eye_z - 0.067)) - 0.009) / 0.006, 0.0, 1.0)
    lip_excl = np.where(ax > 0.025, np.maximum(lip_excl, np.clip((ax - 0.025) / 0.010, 0.0, 1.0)), lip_excl)
    mustache_w = np.exp(-(((ax) / 0.024) ** 2 + ((z - (eye_z - 0.054)) / 0.0065) ** 2)) * (y < eye_y + 0.010)
    soul_w = np.exp(-(((ax) / 0.011) ** 2 + ((z - (eye_z - 0.078)) / 0.0075) ** 2)) * (y < eye_y + 0.010)
    chin_boost = np.where((ax < 0.034) & (z < eye_z - 0.074), 1.22, 1.0)
    fine_grain = 0.56 + 0.44 * (0.45 * fbm_pores + 0.55 * micro_follicle)
    raw_stub = np.where(
        in_jaw,
        np.clip(top_f * bot_f * back_f * lip_excl * chin_boost * 0.48 * fine_grain, 0.0, 0.58),
        0.0,
    )
    raw_stub = np.maximum(raw_stub, np.clip((0.48 * mustache_w + 0.44 * soul_w) * fine_grain, 0.0, 0.55))
    stub_mask = raw_stub[..., None]
    stub_col = np.array([26, 19, 15], dtype=np.float32) / 255.0
    col = col * (1.0 - stub_mask) + stub_col * stub_mask

    # Soft feathered buzz-cut hairline + continuous temple-to-sideburn fade (exact pinna bounds: full ear skin, full scalp hair!)
    ear_dist = np.sqrt(((y - (-0.041)) / 0.020) ** 2 + ((z - 1.696) / 0.031) ** 2)
    ax_ear = np.clip((ax - 0.0742) / 0.0045, 0.0, 1.0)
    ear_mask_raw = np.clip(1.0 - (ear_dist - 0.86) / 0.24, 0.0, 1.0) * ax_ear
    ear_clear = 1.0 - np.clip(ear_mask_raw, 0.0, 1.0)

    hair_z_front = eye_z + 0.054 + 0.007 * np.exp(-(((ax - 0.040) / 0.018) ** 2))
    back_t = np.clip((y - (-0.112)) / 0.068, 0.0, 1.0)
    back_t_smooth = back_t * back_t * (3.0 - 2.0 * back_t)
    hair_z_thresh = hair_z_front * (1.0 - back_t_smooth) + (eye_z - 0.048) * back_t_smooth

    # Smooth temple & sideburn extension cleanly connecting scalp down in front of ear
    temple_bridge = (
        np.exp(-(((y - (-0.070)) / 0.032) ** 2))
        * np.clip((ax - 0.048) / 0.016, 0.0, 1.0)
        * np.clip((z - 1.674) / 0.022, 0.0, 1.0)
    )
    hair_z_thresh = hair_z_thresh - 0.036 * np.exp(-(((y - (-0.074)) / 0.028) ** 2)) * np.clip((ax - 0.052) / 0.016, 0.0, 1.0)

    crown_w = np.clip((z - hair_z_thresh) / 0.020, 0.0, 1.0)
    crown_w = np.maximum(crown_w, 0.78 * temple_bridge)
    hair_dither = 0.80 + 0.20 * (0.45 * fbm_pores + 0.55 * micro_follicle)
    scalp_w = np.clip(crown_w * ear_clear * hair_dither, 0.0, 1.0)
    hair_col = np.array([14, 11, 10], dtype=np.float32) / 255.0
    col = col * (1.0 - scalp_w[..., None] * 0.94) + hair_col * (scalp_w[..., None] * 0.94)

    skin_h = 0.65 * fbm_pores + 0.35 * micro_follicle * np.clip(raw_stub * 1.5 + brow_mask[:, :, 0] + scalp_w, 0.15, 1.0)
    skin_norm = helm_tex._height_to_normal(skin_h, strength=0.48)
    skin_rough = np.clip(0.55 + 0.10 * (fbm_pores - 0.5) + 0.12 * brow_mask[:, :, 0] + 0.08 * raw_stub + 0.42 * scalp_w, 0.48, 0.98)
    skin_metal = np.zeros((size, size), dtype=np.float32)
    skin_orm = np.stack([ao_arr, skin_rough, skin_metal], axis=2)

    body_obj.data.materials.clear()
    for m in orig_mats:
        body_obj.data.materials.append(m)
    bpy.data.images.remove(pos_img)
    bpy.data.images.remove(ao_img)
    bpy.data.materials.remove(pos_mat)
    bpy.data.materials.remove(ao_mat)

    return {
        "albedo": _save_image_rgb(col, os.path.join(out_dir, "warrior_skin_albedo.png"), "sRGB"),
        "normal": _save_image_rgb(skin_norm, os.path.join(out_dir, "warrior_skin_normal.png"), "Non-Color"),
        "orm": _save_image_rgb(skin_orm, os.path.join(out_dir, "warrior_skin_orm.png"), "Non-Color"),
        "albedo_arr": col,
        "normal_arr": skin_norm,
        "orm_arr": skin_orm,
    }


def _make_eye_material(eye_albedo_path: str):
    name = "Mat_WarriorEyes"
    if name in bpy.data.materials:
        bpy.data.materials.remove(bpy.data.materials[name])
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Roughness"].default_value = 0.16
    bsdf.inputs["Metallic"].default_value = 0.0
    if "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.36
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = _load_tex(eye_albedo_path, "sRGB")
    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def build_shared_warrior_materials(skin_tex: dict, misc_tex: dict) -> dict:
    """Create all shared Filament-verified PBR materials matching the Stage C3.1B helmet benchmark."""
    return {
        "obsidian": make_pbr_material(
            "Mat_ObsidianSteel",
            os.path.join(HELMET_TEX_DIR, "obsidian_albedo.png"),
            os.path.join(HELMET_TEX_DIR, "obsidian_normal.png"),
            os.path.join(HELMET_TEX_DIR, "obsidian_orm.png"),
            normal_strength=1.40,
        ),
        "bronze": make_pbr_material(
            "Mat_AntiqueBronze",
            os.path.join(HELMET_TEX_DIR, "bronze_albedo.png"),
            os.path.join(HELMET_TEX_DIR, "bronze_normal.png"),
            os.path.join(HELMET_TEX_DIR, "bronze_orm.png"),
            normal_strength=0.90,
        ),
        "filigree": make_pbr_material(
            "Mat_AntiqueBronzeFiligree",
            os.path.join(HELMET_TEX_DIR, "bronze_filigree_albedo.png"),
            os.path.join(HELMET_TEX_DIR, "bronze_filigree_normal.png"),
            os.path.join(HELMET_TEX_DIR, "bronze_filigree_orm.png"),
            normal_strength=1.55,
        ),
        "leather": make_pbr_material(
            "Mat_OiledLeather",
            misc_tex["leather"]["albedo"],
            misc_tex["leather"]["normal"],
            misc_tex["leather"]["orm"],
            normal_strength=0.95,
        ),
        "cloth": make_pbr_material(
            "Mat_CharcoalCloth",
            misc_tex["cloth"]["albedo"],
            misc_tex["cloth"]["normal"],
            misc_tex["cloth"]["orm"],
            normal_strength=0.85,
        ),
        "skin": make_pbr_material(
            "Mat_WarriorSkin",
            skin_tex["albedo"],
            skin_tex["normal"],
            skin_tex["orm"],
            normal_strength=0.72,
        ),
        "eyes": _make_eye_material(misc_tex["eyes"]["albedo"]),
    }


def downscale_textures_for_mobile(tex_dir: str, mobile_tex_dir: str, skin_tex: dict):
    """
    Create 512x512 RGB PNG derivatives of tileable PBR maps + 1024x1024 RGB PNG of skin
    for `warrior_rank3_c3_2b_mobile.glb` (slashing GLB texture payload by ~70%!).
    """
    import subprocess
    os.makedirs(mobile_tex_dir, exist_ok=True)
    mapping = {}

    # 1. Helmet textures -> 512x512 RGB (keep horsehair_albedo_alpha RGBA 512x512)
    for fn in os.listdir(HELMET_TEX_DIR):
        if not fn.endswith(".png"):
            continue
        src = os.path.join(HELMET_TEX_DIR, fn)
        dst = os.path.join(mobile_tex_dir, fn)
        if "albedo_alpha" in fn:
            subprocess.check_call(["convert", src, "-resize", "512x512", "-strip", dst])
        else:
            subprocess.check_call(["convert", src, "-resize", "512x512", "-alpha", "off", "-type", "TrueColor", "-strip", dst])
        mapping[fn] = dst

    # 2. Leather & Cloth -> 512x512 RGB; Eyes -> 256x256 RGB
    for fn in os.listdir(tex_dir):
        if not fn.endswith(".png"):
            continue
        src = os.path.join(tex_dir, fn)
        dst = os.path.join(mobile_tex_dir, fn)
        if fn.startswith("warrior_skin_"):
            subprocess.check_call(["convert", src, "-resize", "1024x1024", "-alpha", "off", "-type", "TrueColor", "-strip", dst])
        elif fn.startswith("warrior_eyes_"):
            subprocess.check_call(["convert", src, "-resize", "256x256", "-alpha", "off", "-type", "TrueColor", "-strip", dst])
        else:
            subprocess.check_call(["convert", src, "-resize", "512x512", "-alpha", "off", "-type", "TrueColor", "-strip", dst])
        mapping[fn] = dst

    # Swap image filepaths inside packed Blender images to mobile paths and re-pack
    for img in bpy.data.images:
        base = os.path.basename(img.filepath or img.name)
        if base in mapping:
            img.unpack(method="REMOVE")
            img.filepath = mapping[base]
            img.reload()
            img.pack()
