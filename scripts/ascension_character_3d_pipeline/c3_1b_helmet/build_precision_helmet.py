#!/usr/bin/env python3
"""
Stage C3.1B — Build Precision Corinthian Helmet, Author PBR Materials, Export Filament GLB,
Validate glTF 2.0 Structure & Render Standalone Craftsmanship Inspection Views.
"""

import json
import os
import struct
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import bpy
from mathutils import Vector

import texture_authoring
import helmet_geometry


OUT_ROOT = os.path.abspath("assets_src/characters/stage_c3_1b_helmet")
TEX_DIR = os.path.join(OUT_ROOT, "textures")
RENDER_DIR = os.path.join(OUT_ROOT, "renders")
BLEND_PATH = os.path.join(OUT_ROOT, "warrior_rank3_helmet_c3_1b.blend")
GLB_PATH = os.path.join(OUT_ROOT, "warrior_rank3_helmet_c3_1b.glb")
STATS_PATH = os.path.join(OUT_ROOT, "helmet_c3_1b_stats.json")


def _ensure_gltf_occlusion_group():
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


def _make_pbr_material(
    name: str,
    albedo_path: str,
    normal_path: str,
    orm_path: str,
    normal_strength: float = 1.0,
    alpha_mask: bool = False,
    alpha_cutoff: float = 0.42,
    double_sided: bool = False,
):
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
    out.location = (600, 0)

    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.location = (220, 0)
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    tex_col = nt.nodes.new("ShaderNodeTexImage")
    tex_col.location = (-420, 260)
    tex_col.image = _load_tex(albedo_path, "sRGB")
    if alpha_mask:
        tex_col.extension = "EXTEND"
        if "Specular IOR Level" in bsdf.inputs:
            bsdf.inputs["Specular IOR Level"].default_value = 0.14
    nt.links.new(tex_col.outputs["Color"], bsdf.inputs["Base Color"])
    if alpha_mask:
        math_clip = nt.nodes.new("ShaderNodeMath")
        math_clip.operation = "GREATER_THAN"
        math_clip.inputs[1].default_value = alpha_cutoff
        math_clip.location = (-80, 120)
        nt.links.new(tex_col.outputs["Alpha"], math_clip.inputs[0])
        nt.links.new(math_clip.outputs["Value"], bsdf.inputs["Alpha"])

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
    gltf_ao.node_tree = _ensure_gltf_occlusion_group()
    gltf_ao.location = (220, -340)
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


def _make_interior_leather_material():
    mat = bpy.data.materials.new("Mat_InteriorLeatherLining")
    mat.use_nodes = True
    mat.use_backface_culling = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (0.025, 0.019, 0.015, 1.0)
    bsdf.inputs["Metallic"].default_value = 0.0
    bsdf.inputs["Roughness"].default_value = 0.86
    return mat


def _setup_studio_scene(scene, bg_strength: float = 0.30):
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
    scene.cycles.samples = 28
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 6
    scene.cycles.diffuse_bounces = 3
    scene.cycles.glossy_bounces = 3
    scene.cycles.transparent_max_bounces = 12

    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.25

    world = bpy.data.worlds.new("StudioWorld")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = bg_strength

    tex_coord = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.0
    ramp.color_ramp.elements[0].color = (0.022, 0.025, 0.032, 1.0)
    ramp.color_ramp.elements[1].position = 1.0
    ramp.color_ramp.elements[1].color = (0.14, 0.16, 0.21, 1.0)
    nt.links.new(tex_coord.outputs["Generated"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    lights_col = bpy.data.collections.new("StudioLights")
    scene.collection.children.link(lights_col)

    def _add_area(name, loc, target, energy, color, size_x, size_y):
        ld = bpy.data.lights.new(name, type="AREA")
        ld.energy = energy
        ld.color = color
        ld.shape = "RECTANGLE"
        ld.size = size_x
        ld.size_y = size_y
        lo = bpy.data.objects.new(name, ld)
        lo.location = Vector(loc)
        d = Vector(target) - lo.location
        lo.rotation_euler = d.to_track_quat("-Z", "Y").to_euler()
        lights_col.objects.link(lo)
        return lo

    _add_area("KeyLight", (-0.75, -0.85, 0.65), (0.0, 0.0, 0.05), 58.0, (1.0, 0.94, 0.86), 0.65, 0.65)
    _add_area("FillLight", (0.85, -0.65, 0.28), (0.0, 0.0, 0.04), 26.0, (0.78, 0.87, 1.0), 0.90, 0.70)
    _add_area("RimLightL", (0.55, 0.95, 0.65), (0.0, 0.0, 0.08), 52.0, (0.94, 0.97, 1.0), 0.55, 0.85)
    _add_area("RimLightR", (-0.65, 0.80, 0.35), (0.0, 0.0, 0.05), 34.0, (1.0, 0.88, 0.72), 0.60, 0.60)
    _add_area("TopStrip", (0.0, -0.18, 0.95), (0.0, 0.02, 0.14), 20.0, (0.98, 0.96, 0.94), 0.35, 0.85)

    cam_data = bpy.data.cameras.new("StudioCam")
    cam_data.lens = 68.0
    cam_data.clip_start = 0.01
    cam_obj = bpy.data.objects.new("StudioCam", cam_data)
    lights_col.objects.link(cam_obj)
    scene.camera = cam_obj
    return cam_obj


def _aim_cam(cam_obj, loc, target, lens=68.0):
    cam_obj.location = Vector(loc)
    d = Vector(target) - cam_obj.location
    cam_obj.rotation_euler = d.to_track_quat("-Z", "Y").to_euler()
    cam_obj.data.lens = lens


def _render_view(scene, cam_obj, loc, target, out_path, res=(840, 840), lens=68.0, samples=28):
    _aim_cam(cam_obj, loc, target, lens=lens)
    scene.render.resolution_x = res[0]
    scene.render.resolution_y = res[1]
    scene.render.resolution_percentage = 100
    scene.cycles.samples = samples
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.film_transparent = False
    scene.render.filepath = out_path
    bpy.ops.render.render(write_still=True)
    print(f"  [RENDER] {os.path.relpath(out_path)}", flush=True)


def inspect_glb_filament_compatibility(glb_path: str) -> dict:
    with open(glb_path, "rb") as f:
        magic, version, total_len = struct.unpack("<4sII", f.read(12))
        assert magic == b"glTF" and version == 2, f"Invalid GLB header: {magic}, v{version}"
        chunk_len, chunk_type = struct.unpack("<I4s", f.read(8))
        assert chunk_type == b"JSON"
        gltf = json.loads(f.read(chunk_len).decode("utf-8"))

    ext_req = gltf.get("extensionsRequired", [])
    ext_used = gltf.get("extensionsUsed", [])
    images = gltf.get("images", [])
    img_mimes = sorted({im.get("mimeType", "unknown") for im in images})

    mat_summary = []
    for m in gltf.get("materials", []):
        pbr = m.get("pbrMetallicRoughness", {})
        mat_summary.append({
            "name": m.get("name"),
            "alphaMode": m.get("alphaMode", "OPAQUE"),
            "alphaCutoff": m.get("alphaCutoff"),
            "doubleSided": m.get("doubleSided", False),
            "hasBaseColorTex": "baseColorTexture" in pbr,
            "hasMetallicRoughnessTex": "metallicRoughnessTexture" in pbr,
            "hasNormalTex": "normalTexture" in m,
            "hasOcclusionTex": "occlusionTexture" in m,
        })

    total_tris = 0
    total_verts = 0
    has_tangents_all = True
    has_normals_all = True
    accessors = gltf.get("accessors", [])
    for mesh in gltf.get("meshes", []):
        for prim in mesh.get("primitives", []):
            attrs = prim.get("attributes", {})
            if "TANGENT" not in attrs:
                has_tangents_all = False
            if "NORMAL" not in attrs:
                has_normals_all = False
            if "POSITION" in attrs:
                total_verts += accessors[attrs["POSITION"]]["count"]
            if "indices" in prim:
                total_tris += accessors[prim["indices"]]["count"] // 3

    horsehair_mat = next((m for m in mat_summary if m["name"] == "Mat_HorsehairPlume"), {})

    return {
        "file_bytes": os.path.getsize(glb_path),
        "file_kib": round(os.path.getsize(glb_path) / 1024.0, 1),
        "gltf_version": version,
        "extensionsRequired": ext_req,
        "extensionsUsed": ext_used,
        "image_count": len(images),
        "image_mime_types": img_mimes,
        "webp_used": any("webp" in mt.lower() for mt in img_mimes),
        "total_vertices": total_verts,
        "total_triangles": total_tris,
        "all_primitives_have_normals": has_normals_all,
        "all_primitives_have_tangents": has_tangents_all,
        "horsehair_alpha_mode": horsehair_mat.get("alphaMode"),
        "horsehair_alpha_cutoff": horsehair_mat.get("alphaCutoff"),
        "materials": mat_summary,
        "filament_1_56_0_compatible": (
            not any("webp" in mt.lower() for mt in img_mimes)
            and len(ext_req) == 0
            and has_normals_all
            and has_tangents_all
            and horsehair_mat.get("alphaMode") == "MASK"
        ),
    }


def main():
    os.makedirs(OUT_ROOT, exist_ok=True)
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(RENDER_DIR, exist_ok=True)

    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene

    tex_paths = texture_authoring.author_all_textures(TEX_DIR, size=1024)

    mat_obsidian = _make_pbr_material(
        "Mat_ObsidianSteel",
        tex_paths["obsidian"]["albedo"],
        tex_paths["obsidian"]["normal"],
        tex_paths["obsidian"]["orm"],
        normal_strength=1.40,
    )
    mat_bronze = _make_pbr_material(
        "Mat_AntiqueBronze",
        tex_paths["bronze"]["albedo"],
        tex_paths["bronze"]["normal"],
        tex_paths["bronze"]["orm"],
        normal_strength=0.90,
    )
    mat_filigree = _make_pbr_material(
        "Mat_AntiqueBronzeFiligree",
        tex_paths["bronze"]["filigree_albedo"],
        tex_paths["bronze"]["filigree_normal"],
        tex_paths["bronze"]["filigree_orm"],
        normal_strength=1.55,
    )
    mat_horsehair = _make_pbr_material(
        "Mat_HorsehairPlume",
        tex_paths["horsehair"]["albedo_alpha"],
        tex_paths["horsehair"]["normal"],
        tex_paths["horsehair"]["orm"],
        normal_strength=1.10,
        alpha_mask=True,
        alpha_cutoff=0.40,
        double_sided=True,
    )
    mat_leather = _make_interior_leather_material()

    helmet_col = bpy.data.collections.new("WarriorRank3_Helmet_C3_1B")
    scene.collection.children.link(helmet_col)

    root_empty = bpy.data.objects.new("WarriorRank3_Helmet_C3_1B_Root", None)
    root_empty.empty_display_type = "ARROWS"
    root_empty.empty_display_size = 0.05
    helmet_col.objects.link(root_empty)

    print("[BUILD 1/6] Sculpting Precision Boundary-Aligned Corinthian Obsidian Shell...", flush=True)
    obj_shell = helmet_geometry.build_obsidian_shell(helmet_col, mat_obsidian, mat_leather)
    print("[BUILD 2/6] Sweeping Antique-Bronze Trim, Engraved Brow Filigree & 3D Volutes...", flush=True)
    obj_trim = helmet_geometry.build_bronze_trim_assembly(helmet_col, mat_bronze, mat_filigree)
    print("[BUILD 3/6] Modeling Forehead Double V-Chevron Rank 3 Insignia...", flush=True)
    obj_chev = helmet_geometry.build_double_chevron(helmet_col, mat_bronze)
    print("[BUILD 4/6] Sculpting Symmetrical Temple Olive Laurel Branches (26 3D Leaves)...", flush=True)
    obj_laurel = helmet_geometry.build_laurel_branches(helmet_col, mat_bronze)
    print("[BUILD 5/6] Constructing Architectural Stepped-Prow Bronze Crest Holder...", flush=True)
    obj_holder = helmet_geometry.build_crest_holder(helmet_col, mat_bronze)
    print("[BUILD 6/6] Building Layered Alpha-Masked Hair-Card Horsehair Plume...", flush=True)
    obj_crest = helmet_geometry.build_horsehair_crest(helmet_col, mat_horsehair)

    parts = [obj_shell, obj_trim, obj_chev, obj_laurel, obj_holder, obj_crest]
    for p in parts:
        p.parent = root_empty

    bpy.context.view_layer.update()
    part_stats = {}
    total_tris = 0
    total_verts = 0

    for obj in parts:
        if obj.modifiers:
            bpy.ops.object.select_all(action="DESELECT")
            obj.select_set(True)
            bpy.context.view_layer.objects.active = obj
            for mod in list(obj.modifiers):
                bpy.ops.object.modifier_apply(modifier=mod.name)

        me = obj.data
        me.calc_loop_triangles()
        tris = len(me.loop_triangles)
        verts = len(me.vertices)
        part_stats[obj.name] = {"vertices": verts, "triangles": tris, "faces": len(me.polygons)}
        total_tris += tris
        total_verts += verts

    print(f"[MESH STATS] Total Vertices: {total_verts:,} | Total Triangles: {total_tris:,}", flush=True)
    for k, v in part_stats.items():
        print(f"  - {k:24s}: {v['triangles']:6,d} tris ({v['vertices']:6,d} verts)", flush=True)

    bpy.ops.wm.save_as_mainfile(filepath=BLEND_PATH)
    print(f"[SAVED] {os.path.relpath(BLEND_PATH)}", flush=True)

    bpy.ops.object.select_all(action="DESELECT")
    root_empty.select_set(True)
    for obj in parts:
        obj.select_set(True)

    bpy.ops.export_scene.gltf(
        filepath=GLB_PATH,
        export_format="GLB",
        use_selection=True,
        export_apply=True,
        export_texcoords=True,
        export_normals=True,
        export_tangents=True,
        export_materials="EXPORT",
        export_image_format="AUTO",
        export_yup=True,
        export_draco_mesh_compression_enable=False,
    )
    glb_audit = inspect_glb_filament_compatibility(GLB_PATH)
    print(
        f"[GLB EXPORT] {os.path.relpath(GLB_PATH)} ({glb_audit['file_kib']} KiB) | "
        f"Tangents: {glb_audit['all_primitives_have_tangents']} | "
        f"Hair AlphaMode: {glb_audit['horsehair_alpha_mode']} | "
        f"Filament 1.56.0 Compatible: {glb_audit['filament_1_56_0_compatible']}",
        flush=True,
    )

    stats = {
        "stage": "Phase 7.1C - Stage C3.1B Precision Helmet Reconstruction",
        "parts": part_stats,
        "total_vertices": total_verts,
        "total_triangles": total_tris,
        "glb_audit": glb_audit,
        "texture_files": tex_paths,
    }
    with open(STATS_PATH, "w", encoding="utf-8") as f:
        json.dump(stats, f, indent=2)

    if "--no-renders" not in sys.argv:
        cam = _setup_studio_scene(scene, bg_strength=0.30)

        _render_view(scene, cam, (0.00, -0.92, 0.06), (0.0, 0.0, 0.055), os.path.join(RENDER_DIR, "01_front.png"), (760, 760), lens=72.0, samples=20)
        _render_view(scene, cam, (-0.64, -0.70, 0.16), (0.0, 0.0, 0.062), os.path.join(RENDER_DIR, "02_three_quarter.png"), (860, 860), lens=72.0, samples=24)
        _render_view(scene, cam, (-0.94, 0.00, 0.07), (0.0, 0.01, 0.062), os.path.join(RENDER_DIR, "03_side.png"), (760, 760), lens=72.0, samples=20)
        _render_view(scene, cam, (0.00, 0.92, 0.08), (0.0, 0.0, 0.055), os.path.join(RENDER_DIR, "04_rear.png"), (760, 760), lens=72.0, samples=20)

        _render_view(scene, cam, (-0.06, -0.40, 0.075), (0.0, -0.135, 0.048), os.path.join(RENDER_DIR, "05_closeup_chevron.png"), (720, 720), lens=92.0, samples=22)
        _render_view(scene, cam, (-0.42, -0.14, 0.14), (-0.085, 0.01, 0.068), os.path.join(RENDER_DIR, "06_closeup_laurel.png"), (720, 720), lens=88.0, samples=22)
        _render_view(scene, cam, (-0.30, -0.32, 0.025), (-0.055, -0.105, 0.002), os.path.join(RENDER_DIR, "07_closeup_bronze_edge.png"), (720, 720), lens=92.0, samples=22)
        _render_view(scene, cam, (-0.42, -0.30, 0.25), (0.0, -0.01, 0.175), os.path.join(RENDER_DIR, "08_closeup_crest.png"), (720, 720), lens=85.0, samples=22)

    print("[DONE] Stage C3.1B Precision Helmet Build complete!", flush=True)


if __name__ == "__main__":
    main()
