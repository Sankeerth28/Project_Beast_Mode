#!/usr/bin/env python3
"""
Stage C3.2B — Ascension Sanctuary Environment (Separate Environment Asset):
Matches Stage C2 Turnaround Backdrop & Details Panel 4:
  - Carved dark obsidian octagonal ceremonial pedestal (top z = 0.000) with
    beveled antique-bronze cornice, base plinth & geometric relief panels
  - Dark engraved stone Sanctuary floor (z = -0.34) with inlaid bronze medallion rings
  - Semi-circular architectural colonnade of fluted obsidian columns & tiered capitals
  - Controlled golden diagonal light shafts, rim lighting & dark atmospheric backdrop
"""

import math
import os
import bpy
import bmesh
from mathutils import Vector

from armour_sculpt_utils import finalize_mesh_object


def _make_stone_material(name: str, base_rgb: tuple, roughness: float = 0.72, metallic: float = 0.06):
    if name in bpy.data.materials:
        return bpy.data.materials[name]
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Base Color"].default_value = (*base_rgb, 1.0)
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metallic

    # Subtle procedural noise bump for carved stone authenticity (glTF-safe base fallback)
    tc = nt.nodes.new("ShaderNodeTexCoord")
    noise = nt.nodes.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = 18.0
    noise.inputs["Detail"].default_value = 6.0
    noise.inputs["Roughness"].default_value = 0.65
    bump = nt.nodes.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.14
    bump.inputs["Distance"].default_value = 0.006
    nt.links.new(tc.outputs["Object"], noise.inputs["Vector"])
    nt.links.new(noise.outputs["Fac"], bump.inputs["Height"])
    nt.links.new(bump.outputs["Normal"], bsdf.inputs["Normal"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def _make_bronze_trim_material(name: str = "Mat_SanctuaryBronze"):
    if name in bpy.data.materials:
        return bpy.data.materials[name]
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Base Color"].default_value = (0.34, 0.24, 0.12, 1.0)
    bsdf.inputs["Metallic"].default_value = 0.88
    bsdf.inputs["Roughness"].default_value = 0.34
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    return mat


def build_sanctuary_into_scene(scene, full_architecture: bool = True):
    """Build Ascension Sanctuary pedestal, engraved floor & fluted obsidian pillars into `scene`."""
    col_name = "Ascension_Sanctuary_Environment"
    if col_name in bpy.data.collections:
        old = bpy.data.collections[col_name]
        for o in list(old.objects):
            bpy.data.objects.remove(o, do_unlink=True)
        bpy.data.collections.remove(old)
    col = bpy.data.collections.new(col_name)
    scene.collection.children.link(col)

    mat_obs_stone = _make_stone_material("Mat_SanctuaryObsidianStone", (0.015, 0.017, 0.022), roughness=0.62, metallic=0.08)
    mat_floor_stone = _make_stone_material("Mat_SanctuaryFloorStone", (0.012, 0.014, 0.019), roughness=0.72, metallic=0.06)
    mat_bronze = _make_bronze_trim_material("Mat_SanctuaryBronze")

    # 1. OCTAGONAL CEREMONIAL PEDESTAL (Top surface at z = 0.000, Floor at z = -0.340)
    z_floor = -0.340
    bm_ped = bmesh.new()
    # Profile rings: (radius, z, mat_idx)
    ped_rings = [
        (0.78, z_floor, 0),
        (0.76, z_floor + 0.055, 0),
        (0.68, z_floor + 0.075, 1),  # bronze base molding
        (0.65, z_floor + 0.095, 0),
        (0.63, -0.075, 0),
        (0.69, -0.052, 1),           # bronze cornice rim
        (0.71, -0.015, 0),
        (0.69, 0.000, 0),
    ]
    n_sides = 8
    ring_verts = []
    for rad, zz, _ in ped_rings:
        pts = []
        for i in range(n_sides):
            ang = (i + 0.5) * (2.0 * math.pi / n_sides)
            pts.append(bm_ped.verts.new(Vector((rad * math.cos(ang), rad * math.sin(ang), zz))))
        ring_verts.append(pts)

    for ri in range(len(ped_rings) - 1):
        m_idx = ped_rings[ri][2]
        r0 = ring_verts[ri]
        r1 = ring_verts[ri + 1]
        for i in range(n_sides):
            i2 = (i + 1) % n_sides
            f = bm_ped.faces.new((r0[i], r0[i2], r1[i2], r1[i]))
            f.material_index = m_idx
            f.smooth = False
    # Top octagon cap + recessed bronze inlay ring
    f_top = bm_ped.faces.new(ring_verts[-1])
    f_top.material_index = 0
    f_top.smooth = False
    bmesh.ops.recalc_face_normals(bm_ped, faces=bm_ped.faces)
    obj_ped = finalize_mesh_object("Sanctuary_CeremonialPedestal", bm_ped, [mat_obs_stone, mat_bronze], col)

    # Top pedestal inlaid bronze octagon border + side relief X-frames (Panel 4 detail!)
    bm_ped_inlay = bmesh.new()
    for r_in, r_out, z_off in ((0.59, 0.635, 0.002),):
        v_in = [bm_ped_inlay.verts.new(Vector((r_in * math.cos((i + 0.5) * math.pi / 4), r_in * math.sin((i + 0.5) * math.pi / 4), z_off))) for i in range(8)]
        v_out = [bm_ped_inlay.verts.new(Vector((r_out * math.cos((i + 0.5) * math.pi / 4), r_out * math.sin((i + 0.5) * math.pi / 4), z_off))) for i in range(8)]
        for i in range(8):
            i2 = (i + 1) % 8
            f = bm_ped_inlay.faces.new((v_in[i], v_in[i2], v_out[i2], v_out[i]))
            f.material_index = 0
    bmesh.ops.recalc_face_normals(bm_ped_inlay, faces=bm_ped_inlay.faces)
    finalize_mesh_object("Sanctuary_PedestalBronzeInlay", bm_ped_inlay, [mat_bronze], col)

    # 2. DARK STONE SANCTUARY FLOOR + CONCENTRIC BRONZE FLOOR RINGS
    bm_fl = bmesh.new()
    bmesh.ops.create_circle(bm_fl, cap_ends=True, cap_tris=False, segments=64, radius=9.0)
    for v in bm_fl.verts:
        v.co.z = z_floor
    finalize_mesh_object("Sanctuary_StoneFloor", bm_fl, [mat_floor_stone], col)

    bm_rings = bmesh.new()
    for r_in, r_out in ((0.96, 1.03), (1.36, 1.41)):
        segs = 64
        vi = [bm_rings.verts.new(Vector((r_in * math.cos(2 * math.pi * k / segs), r_in * math.sin(2 * math.pi * k / segs), z_floor + 0.003))) for k in range(segs)]
        vo = [bm_rings.verts.new(Vector((r_out * math.cos(2 * math.pi * k / segs), r_out * math.sin(2 * math.pi * k / segs), z_floor + 0.003))) for k in range(segs)]
        for k in range(segs):
            k2 = (k + 1) % segs
            bm_rings.faces.new((vi[k], vi[k2], vo[k2], vo[k]))
    bmesh.ops.recalc_face_normals(bm_rings, faces=bm_rings.faces)
    finalize_mesh_object("Sanctuary_FloorMedallionRings", bm_rings, [mat_bronze], col)

    if full_architecture:
        # 3. 6 FLUTED ANCIENT OBSIDIAN COLUMNS + CAPITALS framing the background Sanctuary
        col_positions = [
            (-2.15, 2.35),
            (-0.95, 3.35),
            ( 0.95, 3.35),
            ( 2.15, 2.35),
            (-2.85, 0.35),
            ( 2.85, 0.35),
        ]
        bm_cols = bmesh.new()
        n_flutes = 24
        for cx, cy in col_positions:
            # Stepped square stone plinth
            for h_p, w_p, m_i in ((0.18, 0.42, 0), (0.06, 0.36, 1)):
                z0 = z_floor if m_i == 0 else z_floor + 0.18
                res = bmesh.ops.create_cube(bm_cols, size=1.0)
                for v in res["verts"]:
                    v.co.x = cx + v.co.x * (w_p * 2.0)
                    v.co.y = cy + v.co.y * (w_p * 2.0)
                    v.co.z = z0 + (v.co.z + 0.5) * h_p
                for v in res["verts"]:
                    for f in v.link_faces:
                        f.material_index = m_i

            # Fluted column shaft (z_floor + 0.24 .. z_floor + 4.20)
            z_s0 = z_floor + 0.24
            z_s1 = z_floor + 4.15
            shaft_rings = []
            for idx_r in range(8):
                frac = idx_r / 7.0
                rz = 0.27 * (1.0 - frac) + 0.235 * frac
                zz = z_s0 * (1.0 - frac) + z_s1 * frac
                ring = []
                for k in range(n_flutes):
                    ang = 2.0 * math.pi * (k / n_flutes)
                    flute = 0.012 if (k % 2 == 1) else 0.0
                    rr = rz - flute
                    ring.append(bm_cols.verts.new(Vector((cx + rr * math.cos(ang), cy + rr * math.sin(ang), zz))))
                shaft_rings.append(ring)
            for si in range(len(shaft_rings) - 1):
                for k in range(n_flutes):
                    k2 = (k + 1) % n_flutes
                    f = bm_cols.faces.new((shaft_rings[si][k], shaft_rings[si][k2], shaft_rings[si + 1][k2], shaft_rings[si + 1][k]))
                    f.material_index = 0
                    f.smooth = True

            # Tiered Doric/Corinthian Capital + Bronze Neck Collar
            for z_c, h_c, w_c, m_i in ((z_s1, 0.07, 0.28, 1), (z_s1 + 0.07, 0.22, 0.39, 0)):
                res = bmesh.ops.create_cube(bm_cols, size=1.0)
                for v in res["verts"]:
                    v.co.x = cx + v.co.x * (w_c * 2.0)
                    v.co.y = cy + v.co.y * (w_c * 2.0)
                    v.co.z = z_c + (v.co.z + 0.5) * h_c
                for v in res["verts"]:
                    for f in v.link_faces:
                        f.material_index = m_i

        bmesh.ops.recalc_face_normals(bm_cols, faces=bm_cols.faces)
        finalize_mesh_object("Sanctuary_FlutedColumns", bm_cols, [mat_obs_stone, mat_bronze], col)

    # 4. Sanctuary Atmospheric World & Golden Diagonal Key + Cool Rim Studio Lights
    world = bpy.data.worlds.new("AscensionSanctuaryWorld")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = 0.36
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.0
    ramp.color_ramp.elements[0].color = (0.015, 0.018, 0.024, 1.0)
    ramp.color_ramp.elements[1].position = 1.0
    ramp.color_ramp.elements[1].color = (0.14, 0.11, 0.075, 1.0)
    nt.links.new(tc.outputs["Generated"], sep.inputs["Vector"])
    nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
    nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    lcol_name = "_SanctuaryLighting"
    if lcol_name in bpy.data.collections:
        old_l = bpy.data.collections[lcol_name]
        for o in list(old_l.objects):
            bpy.data.objects.remove(o, do_unlink=True)
        bpy.data.collections.remove(old_l)
    lcol = bpy.data.collections.new(lcol_name)
    scene.collection.children.link(lcol)

    def _area(name, loc, target, energy, color, sx, sy):
        ld = bpy.data.lights.new(name, type="AREA")
        ld.energy = energy
        ld.color = color
        ld.shape = "RECTANGLE"
        ld.size = sx
        ld.size_y = sy
        lo = bpy.data.objects.new(name, ld)
        lo.location = Vector(loc)
        lo.rotation_euler = (Vector(target) - lo.location).to_track_quat("-Z", "Y").to_euler()
        lo.visible_camera = False
        lcol.objects.link(lo)
        return lo

    # Hero Warm Golden Sanctuary Shaft + Fill + Silhouette Rim Lights
    _area("SanctuaryGoldenShaft", (2.15, -2.10, 3.25), (0.0, 0.0, 1.00), 340.0, (1.0, 0.87, 0.65), 1.35, 1.85)
    _area("SanctuaryHeroKey", (-1.85, -2.25, 2.35), (0.0, 0.0, 1.05), 220.0, (1.0, 0.94, 0.86), 1.40, 1.65)
    _area("SanctuaryCoolFill", (2.30, -1.65, 1.35), (0.0, 0.0, 0.92), 105.0, (0.72, 0.82, 1.0), 1.80, 1.80)
    _area("SanctuaryRimL", (-1.25, 1.65, 2.15), (0.0, 0.0, 1.10), 235.0, (0.95, 0.96, 1.0), 1.00, 1.50)
    _area("SanctuaryRimR", (1.25, 1.65, 1.85), (0.0, 0.0, 0.98), 195.0, (1.0, 0.82, 0.56), 1.00, 1.50)
    _area("SanctuaryTop", (0.0, -0.35, 3.05), (0.0, 0.0, 1.40), 75.0, (1.0, 0.96, 0.88), 0.95, 1.40)

    return col


def export_standalone_sanctuary():
    """Generate standalone `ascension_sanctuary_c3_2b.blend` and `.glb` separate from character GLB."""
    out_dir = os.path.abspath("assets_src/characters/stage_c3_2b_warrior")
    os.makedirs(out_dir, exist_ok=True)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    build_sanctuary_into_scene(scene, full_architecture=True)
    blend_out = os.path.join(out_dir, "ascension_sanctuary_c3_2b.blend")
    glb_out = os.path.join(out_dir, "ascension_sanctuary_c3_2b.glb")
    bpy.ops.wm.save_as_mainfile(filepath=blend_out)
    bpy.ops.object.select_all(action="DESELECT")
    for o in bpy.data.collections["Ascension_Sanctuary_Environment"].objects:
        o.select_set(True)
    bpy.ops.export_scene.gltf(
        filepath=glb_out,
        export_format="GLB",
        use_selection=True,
        export_yup=True,
        export_materials="EXPORT",
        export_tangents=True,
    )
    print(f"[SANCTUARY] Saved {os.path.relpath(glb_out)} ({os.path.getsize(glb_out)//1024} KiB)", flush=True)


if __name__ == "__main__":
    export_standalone_sanctuary()
