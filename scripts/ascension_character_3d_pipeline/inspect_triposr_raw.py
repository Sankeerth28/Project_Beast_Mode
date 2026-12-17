#!/usr/bin/env python3
"""
Render 4-angle Cycles inspection of the raw TripoSR helmet mesh (Vertex Color + Clay)
to visually verify orientation, silhouette fidelity, and surface quality before refinement.
"""

import math
import os
import sys

import bpy
from mathutils import Vector


def setup_cycles(samples: int = 32, res: int = 640) -> None:
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = samples
    scene.cycles.use_denoising = False
    scene.render.resolution_x = res
    scene.render.resolution_y = res
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "None"
    scene.view_settings.exposure = 0.25


def clear_scene() -> None:
    bpy.ops.wm.read_factory_settings(use_empty=True)


def setup_studio_world() -> None:
    world = bpy.data.worlds.new("StudioWorld")
    bpy.context.scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Color"].default_value = (0.14, 0.15, 0.18, 1.0)
    bg.inputs["Strength"].default_value = 0.7
    out = nt.nodes.new("ShaderNodeOutputWorld")
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])


def add_area_light(name, loc, rot_deg, energy, size, color=(1.0, 0.97, 0.92)):
    ld = bpy.data.lights.new(name=name, type="AREA")
    ld.energy = energy
    ld.size = size
    ld.color = color
    lo = bpy.data.objects.new(name=name, object_data=ld)
    bpy.context.collection.objects.link(lo)
    lo.location = loc
    lo.rotation_euler = tuple(math.radians(a) for a in rot_deg)
    return lo


def look_at(obj, target: Vector):
    direction = target - obj.location
    rot_quat = direction.to_track_quat("-Z", "Y")
    obj.rotation_euler = rot_quat.to_euler()


def make_vertex_color_material(obj) -> bpy.types.Material:
    mat = bpy.data.materials.new("RawTripoSR_VertexColor")
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Roughness"].default_value = 0.45
    bsdf.inputs["Metallic"].default_value = 0.25

    attr_name = None
    if obj.data.color_attributes:
        attr_name = obj.data.color_attributes[0].name
    if attr_name:
        vcol = nt.nodes.new("ShaderNodeVertexColor")
        vcol.layer_name = attr_name
        nt.links.new(vcol.outputs["Color"], bsdf.inputs["Base Color"])
    else:
        bsdf.inputs["Base Color"].default_value = (0.35, 0.35, 0.38, 1.0)

    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def make_clay_material() -> bpy.types.Material:
    mat = bpy.data.materials.new("RawTripoSR_Clay")
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Base Color"].default_value = (0.58, 0.56, 0.53, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.42
    bsdf.inputs["Metallic"].default_value = 0.08
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def main():
    argv = sys.argv
    idx = argv.index("--") + 1 if "--" in argv else len(argv)
    glb_path = argv[idx]
    out_dir = argv[idx + 1]
    os.makedirs(out_dir, exist_ok=True)

    clear_scene()
    setup_cycles(samples=24, res=512)
    setup_studio_world()

    bpy.ops.import_scene.gltf(filepath=glb_path)
    meshes = [o for o in bpy.context.scene.objects if o.type == "MESH"]
    if not meshes:
        raise RuntimeError("No mesh imported from GLB!")

    obj = meshes[0]
    bpy.context.view_layer.objects.active = obj
    # Print raw bounding box & color attributes for diagnostics
    bbox = [obj.matrix_world @ Vector(corner) for corner in obj.bound_box]
    bmin = Vector((min(v.x for v in bbox), min(v.y for v in bbox), min(v.z for v in bbox)))
    bmax = Vector((max(v.x for v in bbox), max(v.y for v in bbox), max(v.z for v in bbox)))
    center = (bmin + bmax) * 0.5
    size = bmax - bmin
    print(f"RAW_MESH: name={obj.name} verts={len(obj.data.vertices)} polys={len(obj.data.polygons)}")
    print(f"RAW_BBOX: min={tuple(round(x,3) for x in bmin)} max={tuple(round(x,3) for x in bmax)} size={tuple(round(x,3) for x in size)}")
    print(f"COLOR_ATTRS: {[a.name for a in obj.data.color_attributes]}")

    # Center at origin
    obj.location -= center
    bpy.context.view_layer.update()
    radius = max(size.x, size.y, size.z) * 0.5

    # Studio 3-point lighting
    add_area_light("Key", (radius * 2.4, -radius * 2.6, radius * 2.2), (55, 0, 38), 160, radius * 2.0, (1.0, 0.96, 0.90))
    add_area_light("Fill", (-radius * 2.6, -radius * 1.8, radius * 1.2), (65, 0, -45), 75, radius * 2.5, (0.85, 0.92, 1.0))
    add_area_light("Rim", (0.0, radius * 3.0, radius * 2.0), (120, 0, 0), 120, radius * 1.8, (1.0, 0.88, 0.70))

    cam_data = bpy.data.cameras.new("Cam")
    cam_data.lens = 55.0
    cam_obj = bpy.data.objects.new("Cam", cam_data)
    bpy.context.collection.objects.link(cam_obj)
    bpy.context.scene.camera = cam_obj

    dist = radius * 3.1
    # Render 4 turntable angles (0, 90, 180, 270 deg around Z) so we immediately identify Front/Side/Rear
    angles = [
        ("00_yaw0", 0),
        ("01_yaw90", 90),
        ("02_yaw180", 180),
        ("03_yaw270", 270),
    ]

    vcol_mat = make_vertex_color_material(obj)
    clay_mat = make_clay_material()

    for mode, mat in [("vcol", vcol_mat), ("clay", clay_mat)]:
        obj.data.materials.clear()
        obj.data.materials.append(mat)
        for tag, deg in angles:
            rad = math.radians(deg)
            cam_obj.location = Vector((math.sin(rad) * dist, -math.cos(rad) * dist, radius * 0.25))
            look_at(cam_obj, Vector((0.0, 0.0, 0.0)))
            bpy.context.scene.render.filepath = os.path.join(out_dir, f"raw_{mode}_{tag}.png")
            bpy.ops.render.render(write_still=True)

    print("RAW_INSPECTION_RENDERS_COMPLETE")


if __name__ == "__main__":
    main()
