#!/usr/bin/env python3
"""
Stage C3.2 — Shared PBR Material Library & Heroic Skin/Face/Leather/Cloth Texture Authoring
(Filament 1.56.0 glTF 2.0 PNG Compatible; Zero Extension Dependencies).

Reuses the exact Stage C3.1B helmet obsidian, antique-bronze, filigree, and horsehair textures
so every piece of Level 3 Warrior equipment shares 100% consistent metallic/roughness response.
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
    if name == "Mat_WarriorHair" and "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.05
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
    """Author Oiled Leather (#2D2018) and Charcoal Cloth (#1C2026) Filament PNG maps."""
    os.makedirs(out_dir, exist_ok=True)
    print("[TEX C3.2 1/4] Authoring Oiled Leather & Charcoal Woven Cloth PBR maps...", flush=True)

    # 1. Oiled Leather (#2D2018)
    fbm_l1 = helm_tex._tileable_fbm(size, base_freq=10, octaves=4, seed=811)
    fbm_l2 = helm_tex._tileable_fbm(size, base_freq=36, octaves=3, seed=812)
    pebble = helm_tex._tileable_voronoi_hammered(size, n_cells=58, seed=813)
    h_leather = 0.42 * pebble + 0.36 * fbm_l1 + 0.22 * fbm_l2
    nor_leather = helm_tex._height_to_normal(h_leather, strength=1.55)

    dark_l = np.array([33, 22, 16], dtype=np.float32) / 255.0
    worn_l = np.array([72, 49, 34], dtype=np.float32) / 255.0
    tone_l = np.clip(0.22 + 0.50 * fbm_l1 + 0.28 * pebble, 0.0, 1.0)[..., None]
    alb_leather = dark_l * (1.0 - tone_l) + worn_l * tone_l
    rough_l = np.clip(0.68 - 0.14 * pebble + 0.08 * (fbm_l1 - 0.5), 0.50, 0.76)
    ao_l = np.clip(0.84 + 0.16 * pebble, 0.78, 1.0)
    met_l = np.full((size, size), 0.02, dtype=np.float32)
    orm_leather = np.stack([ao_l, rough_l, met_l], axis=2)

    # 2. Charcoal Battle-Twill Cloth (#1C2026)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u = xx / size
    v = yy / size
    twill = 0.5 + 0.5 * np.sin((u * 180.0 + v * 180.0) * 2.0 * math.pi)
    cross = 0.5 + 0.5 * np.sin((u * 180.0 - v * 180.0) * 2.0 * math.pi)
    fbm_c = helm_tex._tileable_fbm(size, base_freq=12, octaves=4, seed=914)
    h_cloth = 0.45 * twill + 0.25 * cross + 0.30 * fbm_c
    nor_cloth = helm_tex._height_to_normal(h_cloth, strength=1.30)

    c_dark = np.array([22, 25, 31], dtype=np.float32) / 255.0
    c_light = np.array([42, 47, 56], dtype=np.float32) / 255.0
    tone_c = np.clip(0.25 + 0.45 * fbm_c + 0.30 * twill, 0.0, 1.0)[..., None]
    alb_cloth = c_dark * (1.0 - tone_c) + c_light * tone_c
    rough_c = np.clip(0.86 + 0.08 * (fbm_c - 0.5) - 0.04 * twill, 0.78, 0.94)
    ao_c = np.clip(0.86 + 0.14 * twill, 0.80, 1.0)
    met_c = np.zeros((size, size), dtype=np.float32)
    orm_cloth = np.stack([ao_c, rough_c, met_c], axis=2)

    # 3. Buzz-Cut Hair Cap Texture (deep jet-espresso #181412, matte roughness ~0.92, zero grey shine)
    fbm_h = helm_tex._tileable_fbm(256, base_freq=28, octaves=3, seed=955)
    rng_h = np.random.default_rng(956)
    fol = rng_h.uniform(0.0, 1.0, (256, 256)).astype(np.float32)
    h_hair = 0.55 * fol + 0.45 * fbm_h
    nor_hair = helm_tex._height_to_normal(h_hair, strength=1.8)
    alb_hair = np.stack([
        0.048 + 0.032 * h_hair,
        0.036 + 0.025 * h_hair,
        0.030 + 0.020 * h_hair,
    ], axis=2)
    orm_hair = np.stack([
        np.clip(0.75 + 0.25 * h_hair, 0.7, 1.0),
        np.clip(0.88 + 0.08 * (1.0 - h_hair), 0.85, 0.96),
        np.zeros((256, 256), dtype=np.float32),
    ], axis=2)

    # 4. Heroic Hazel-Bronze Spartan Eye Texture (512x512)
    es = 512
    ey, ex = np.mgrid[0:es, 0:es].astype(np.float32)
    eu = ex / es - 0.5
    ev = ey / es - 0.5
    r = np.sqrt(eu * eu + ev * ev)
    ang = np.arctan2(ev, eu)

    # Iris radius ~0.22 in MakeHuman eye UV, pupil ~0.075
    radial_fibers = (
        0.5
        + 0.30 * np.sin(ang * 42.0 + 3.0 * np.sin(r * 45.0))
        + 0.20 * np.sin(ang * 87.0 - 2.0 * np.cos(r * 60.0))
    )
    sclera = np.array([218, 210, 202], dtype=np.float32) / 255.0
    sclera_edge = np.array([155, 132, 124], dtype=np.float32) / 255.0
    sclera_fade = np.clip((r - 0.24) / 0.25, 0.0, 1.0)[..., None]
    eye_col = sclera * (1.0 - 0.45 * sclera_fade) + sclera_edge * (0.45 * sclera_fade)

    iris_outer = np.array([34, 24, 16], dtype=np.float32) / 255.0
    iris_mid = np.array([104, 68, 36], dtype=np.float32) / 255.0
    iris_amber = np.array([158, 114, 58], dtype=np.float32) / 255.0

    t_iris = np.clip((r - 0.078) / 0.145, 0.0, 1.0)
    iris_c = iris_amber * (1.0 - t_iris[..., None]) + iris_mid * t_iris[..., None]
    iris_c = iris_c * (0.76 + 0.44 * radial_fibers[..., None])
    limbal = np.clip((r - 0.195) / 0.028, 0.0, 1.0)[..., None]
    iris_c = iris_c * (1.0 - 0.78 * limbal) + iris_outer * (0.78 * limbal)

    in_iris = np.clip((0.232 - r) / 0.012, 0.0, 1.0)[..., None]
    eye_col = eye_col * (1.0 - in_iris) + iris_c * in_iris
    in_pupil = np.clip((0.082 - r) / 0.008, 0.0, 1.0)[..., None]
    eye_col = eye_col * (1.0 - in_pupil) + np.array([0.018, 0.018, 0.020], dtype=np.float32) * in_pupil

    return {
        "leather": {
            "albedo": helm_tex._save_image_rgba(alb_leather, os.path.join(out_dir, "oiled_leather_albedo.png"), "sRGB"),
            "normal": helm_tex._save_image_rgba(nor_leather, os.path.join(out_dir, "oiled_leather_normal.png"), "Non-Color"),
            "orm": helm_tex._save_image_rgba(orm_leather, os.path.join(out_dir, "oiled_leather_orm.png"), "Non-Color"),
        },
        "cloth": {
            "albedo": helm_tex._save_image_rgba(alb_cloth, os.path.join(out_dir, "charcoal_cloth_albedo.png"), "sRGB"),
            "normal": helm_tex._save_image_rgba(nor_cloth, os.path.join(out_dir, "charcoal_cloth_normal.png"), "Non-Color"),
            "orm": helm_tex._save_image_rgba(orm_cloth, os.path.join(out_dir, "charcoal_cloth_orm.png"), "Non-Color"),
        },
        "hair": {
            "albedo": helm_tex._save_image_rgba(alb_hair, os.path.join(out_dir, "buzz_hair_albedo.png"), "sRGB"),
            "normal": helm_tex._save_image_rgba(nor_hair, os.path.join(out_dir, "buzz_hair_normal.png"), "Non-Color"),
            "orm": helm_tex._save_image_rgba(orm_hair, os.path.join(out_dir, "buzz_hair_orm.png"), "Non-Color"),
        },
        "eyes": {
            "albedo": helm_tex._save_image_rgba(eye_col, os.path.join(out_dir, "warrior_eyes_albedo.png"), "sRGB"),
        },
    }


def author_warrior_skin_from_mesh(body_obj, out_dir: str, size: int = 1024) -> dict:
    """
    Bake exact 3D local coordinates & anatomical AO from `warrior_body` in UV space, then
    synthesize razor-sharp per-pixel 1024x1024 heroic Spartan skin (#B6896A), sculpted brows,
    3-day stubble follicles, lip/eyelid contrast, and seamless buzz-cut hairline.
    """
    os.makedirs(out_dir, exist_ok=True)
    print("[TEX C3.2 2/4] Baking 3D Position + AO & synthesizing 1024x1024 High-Craft Warrior Face/Skin...", flush=True)

    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    req = os.environ.get("BEAST_CYCLES_DEVICE", "AUTO").upper()
    scene.cycles.device = "CPU"
    if req in ("AUTO", "OPTIX", "CUDA"):
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            order = ("OPTIX", "CUDA") if req in ("AUTO", "OPTIX") else ("CUDA",)
            for backend in order:
                try:
                    prefs.compute_device_type = backend
                    prefs.get_devices()
                    if any(d.type == backend for d in prefs.devices):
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

    orig_mats = list(body_obj.data.materials)

    # 1. Bake normalized 3D local position into float32 buffer:
    #    X in [-0.70, +0.70] -> (x+0.70)/1.40
    #    Y in [-0.50, +0.20] -> (y+0.50)/0.70
    #    Z in [-0.05, +1.95] -> (z+0.05)/2.00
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

    # Hide other scene meshes while baking position/AO so hair cap & trousers don't cast false black shadows
    hidden_bake = []
    for o in bpy.data.objects:
        if o != body_obj and o.type == "MESH" and not o.hide_render:
            o.hide_render = True
            hidden_bake.append(o)

    try:
        scene.cycles.samples = 1
        scene.render.bake.margin = 8
        bpy.ops.object.bake(type="EMIT")
        pos_arr = np.array(pos_img.pixels[:], dtype=np.float32).reshape((size, size, 4))

        # 2. Bake Ambient Occlusion (socket, nostrils, lips, musculature creases)
        ao_mat = bpy.data.materials.new("_BakeAoMat")
        ao_mat.use_nodes = True
        ant = ao_mat.node_tree
        ant.nodes.clear()
        aout = ant.nodes.new("ShaderNodeOutputMaterial")
        aemit = ant.nodes.new("ShaderNodeEmission")
        ao_node = ant.nodes.new("ShaderNodeAmbientOcclusion")
        ao_node.samples = 16
        ao_node.inputs["Distance"].default_value = 0.040
        ant.links.new(ao_node.outputs["AO"], aemit.inputs["Color"])
        ant.links.new(aemit.outputs["Emission"], aout.inputs["Surface"])

        ao_img = bpy.data.images.new("_BakeAoFloat", width=size, height=size, alpha=False, float_buffer=True)
        ao_img.colorspace_settings.name = "Non-Color"
        atex = ant.nodes.new("ShaderNodeTexImage")
        atex.image = ao_img
        ant.nodes.active = atex

        body_obj.data.materials.clear()
        body_obj.data.materials.append(ao_mat)
        scene.cycles.samples = 12
        bpy.ops.object.bake(type="EMIT")
        ao_arr = np.clip(np.array(ao_img.pixels[:], dtype=np.float32).reshape((size, size, 4))[:, :, 0], 0.45, 1.0)
    finally:
        for o in hidden_bake:
            o.hide_render = False

    # Recover exact 3D world coords
    x = (pos_arr[:, :, 0] - 0.50) * 1.40
    y = pos_arr[:, :, 1] * 0.70 - 0.50
    z = pos_arr[:, :, 2] * 2.00 - 0.05
    ax = np.abs(x)

    eye_y = -0.1375
    eye_z = 1.7115

    # Procedural skin noise & pores
    fbm_macro = helm_tex._tileable_fbm(size, base_freq=10, octaves=4, seed=701)
    fbm_pores = helm_tex._tileable_fbm(size, base_freq=72, octaves=3, seed=702)
    rng = np.random.default_rng(703)
    micro_follicle = rng.uniform(0.0, 1.0, (size, size)).astype(np.float32)

    # Target Natural Skin #B6896A (warm Mediterranean olive-tan matching Stage C2 Details Panel 2)
    skin_base = np.array([204, 158, 126], dtype=np.float32) / 255.0
    skin_warm = np.array([182, 134, 102], dtype=np.float32) / 255.0
    skin_flush = np.array([196, 132, 106], dtype=np.float32) / 255.0

    macro_t = np.clip(0.25 + 0.50 * fbm_macro, 0.0, 1.0)[..., None]
    col = skin_base * (1.0 - macro_t * 0.40) + skin_warm * (macro_t * 0.40)

    # Subtle warm flush on nose bridge, cheeks
    cheek_mask = np.exp(-(((ax - 0.036) / 0.022) ** 2 + ((y - (eye_y + 0.008)) / 0.018) ** 2 + ((z - (eye_z - 0.024)) / 0.016) ** 2))
    nose_mask = np.exp(-(((ax) / 0.012) ** 2 + ((z - (eye_z - 0.022)) / 0.024) ** 2)) * (y < eye_y + 0.005)
    warm_w = np.clip(0.24 * cheek_mask + 0.18 * nose_mask, 0.0, 0.30)[..., None]
    col = col * (1.0 - warm_w) + skin_flush * warm_w

    # Gentle anatomical AO + orbital crease (keep biceps/cheeks glowing naturally, no dark blotches)
    ao_shade = np.power(ao_arr, 1.15)[..., None]
    col = col * (0.72 + 0.28 * ao_shade)

    # Upper & lower eyelid crease + hero intensity around eyes
    lid_ring = np.exp(-(((ax - 0.032) / 0.013) ** 2 + ((z - eye_z) / 0.010) ** 2)) * (y < eye_y + 0.016)
    col = col * (1.0 - 0.26 * lid_ring[..., None])

    # Masculine natural muted lip tone (center z ~ eye_z - 0.066)
    lip_w = np.exp(-(((ax) / 0.022) ** 2 + ((z - (eye_z - 0.066)) / 0.0082) ** 2)) * (y < eye_y + 0.016)
    lip_col = np.array([152, 98, 86], dtype=np.float32) / 255.0
    col = col * (1.0 - 0.50 * lip_w[..., None]) + lip_col * (0.50 * lip_w[..., None])

    # Razor-sharp sculpted masculine eyebrows (inner frown determination + hair grain)
    t_b = np.clip((ax - 0.008) / 0.050, 0.0, 1.0)
    brow_cz = eye_z + 0.018 + 0.0050 * np.sin(t_b * math.pi * 0.78) - 0.0035 * (1.0 - t_b)
    half_h = 0.0046 * (1.0 - 0.45 * (t_b ** 1.6))
    dz_b = np.abs(z - brow_cz)
    in_brow_zone = (y < eye_y + 0.018) & (ax > 0.008) & (ax < 0.058) & (dz_b < half_h)
    edge_bx = np.clip((ax - 0.008) / 0.004, 0.0, 1.0) * np.clip((0.058 - ax) / 0.007, 0.0, 1.0)
    edge_bz = np.clip(1.0 - (dz_b / np.maximum(1e-5, half_h)) ** 1.5, 0.0, 1.0)
    brow_strands = 0.62 + 0.38 * (0.5 + 0.5 * np.sin(x * 1650.0 + z * 900.0))
    brow_mask = np.where(in_brow_zone, edge_bx * edge_bz * brow_strands * 0.94, 0.0)[..., None]
    brow_col = np.array([22, 17, 14], dtype=np.float32) / 255.0
    col = col * (1.0 - brow_mask) + brow_col * brow_mask

    # Soft natural 3-day Warrior beard stubble (subtle shadow + fine follicle texture, feathered cheeks/neck)
    jaw_top_z = (eye_z - 0.045) - 0.014 * (ax / 0.072) + 0.020 * np.clip((y - (eye_y + 0.012)) / 0.052, 0.0, 1.0)
    in_jaw = (y < eye_y + 0.064) & (z > eye_z - 0.128) & (z < jaw_top_z)
    top_f = np.clip((jaw_top_z - z) / 0.022, 0.0, 1.0)
    bot_f = np.clip((z - (eye_z - 0.124)) / 0.026, 0.0, 1.0)
    back_f = np.clip((eye_y + 0.062 - y) / 0.020, 0.0, 1.0)
    lip_excl = np.clip((np.abs(z - (eye_z - 0.066)) - 0.009) / 0.006, 0.0, 1.0)
    lip_excl = np.where(ax > 0.026, np.maximum(lip_excl, np.clip((ax - 0.026) / 0.010, 0.0, 1.0)), lip_excl)
    chin_boost = np.where((ax < 0.032) & (z < eye_z - 0.074), 1.12, 1.0)
    fine_grain = 0.65 + 0.35 * (0.5 * fbm_pores + 0.5 * micro_follicle)
    stub_mask = np.where(
        in_jaw,
        np.clip(top_f * bot_f * back_f * lip_excl * chin_boost * 0.36 * fine_grain, 0.0, 0.46),
        0.0,
    )[..., None]
    stub_col = np.array([42, 32, 26], dtype=np.float32) / 255.0
    col = col * (1.0 - stub_mask) + stub_col * stub_mask

    # Smooth realistic athletic buzz-cut hairline + softly tapered temple arch (full ear clean, zero temple notch!)
    in_ear = (ax > 0.068) & (y > -0.072) & (y < 0.016) & (z > 1.652) & (z < 1.745)
    # Front forehead hairline contour in z: subtle widow's peak + soft arch at temples
    hair_z_front = eye_z + 0.056 + 0.007 * np.exp(-(((ax - 0.042) / 0.018) ** 2))
    # Smooth continuous arch from forehead (-0.114) past temple (-0.088) to nape (-0.020) — zero hard box corners!
    back_t = np.clip((y - (-0.112)) / 0.075, 0.0, 1.0)
    back_t_smooth = back_t * back_t * (3.0 - 2.0 * back_t)
    hair_z_thresh = hair_z_front * (1.0 - back_t_smooth) + (eye_z - 0.048) * back_t_smooth

    # Gentle tapered sideburn / temple arch smoothly clearing front of ear
    temple_drop = 0.026 * np.exp(-(((y - (-0.094)) / 0.014) ** 2)) * np.clip((ax - 0.056) / 0.015, 0.0, 1.0)
    hair_z_thresh = hair_z_thresh - temple_drop

    crown_w = np.clip((z - hair_z_thresh) / 0.015, 0.0, 1.0)
    hair_dither = 0.88 + 0.12 * (0.5 * fbm_pores + 0.5 * micro_follicle)
    scalp_w = np.where((~in_ear) & (z > eye_z - 0.055), np.clip(crown_w * hair_dither, 0.0, 1.0), 0.0)
    hair_col = np.array([10, 8, 7], dtype=np.float32) / 255.0
    col = col * (1.0 - scalp_w[..., None] * 0.96) + hair_col * (scalp_w[..., None] * 0.96)

    # Skin micro-normal & ORM (ultra-matte hair hairline + natural skin roughness)
    skin_h = 0.70 * fbm_pores + 0.30 * micro_follicle * np.clip(stub_mask[:, :, 0] * 1.4 + brow_mask[:, :, 0] + scalp_w, 0.15, 1.0)
    skin_norm = helm_tex._height_to_normal(skin_h, strength=0.45)
    skin_rough = np.clip(0.56 + 0.10 * (fbm_pores - 0.5) + 0.12 * brow_mask[:, :, 0] + 0.08 * stub_mask[:, :, 0] + 0.42 * scalp_w, 0.48, 0.98)
    skin_metal = np.zeros((size, size), dtype=np.float32)
    skin_orm = np.stack([ao_arr, skin_rough, skin_metal], axis=2)

    # Restore materials & remove temp bake data
    body_obj.data.materials.clear()
    for m in orig_mats:
        body_obj.data.materials.append(m)
    bpy.data.images.remove(pos_img)
    bpy.data.images.remove(ao_img)
    bpy.data.materials.remove(pos_mat)
    bpy.data.materials.remove(ao_mat)

    return {
        "albedo": helm_tex._save_image_rgba(col, os.path.join(out_dir, "warrior_skin_albedo.png"), "sRGB"),
        "normal": helm_tex._save_image_rgba(skin_norm, os.path.join(out_dir, "warrior_skin_normal.png"), "Non-Color"),
        "orm": helm_tex._save_image_rgba(skin_orm, os.path.join(out_dir, "warrior_skin_orm.png"), "Non-Color"),
    }


def build_shared_warrior_materials(tex_dir: str, skin_tex: dict, misc_tex: dict) -> dict:
    """Create all shared Filament-verified PBR materials for the Stage C3.2 Level 3 Warrior."""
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
            normal_strength=0.80,
        ),
        "hair": make_pbr_material(
            "Mat_WarriorHair",
            misc_tex["hair"]["albedo"],
            misc_tex["hair"]["normal"],
            misc_tex["hair"]["orm"],
            normal_strength=1.10,
        ),
        "skin": make_pbr_material(
            "Mat_WarriorSkin",
            skin_tex["albedo"],
            skin_tex["normal"],
            skin_tex["orm"],
            normal_strength=0.75,
        ),
        "eyes": _make_eye_material(misc_tex["eyes"]["albedo"]),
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
    bsdf.inputs["Roughness"].default_value = 0.14
    bsdf.inputs["Metallic"].default_value = 0.0
    if "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.42
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = _load_tex(eye_albedo_path, "sRGB")
    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat
