#!/usr/bin/env python3
"""
Procedural original glTF 2.0 (.glb) generator for Project Beast Mode — Ascension 3.0.
Asset: Incline Dumbbell Press (incline_dumbbell_press.glb)
License: Original asset created for Project Beast Mode (no external copyrighted models).

Creates:
- Articulated 3D athletic figure lying at 30 degrees on a 3D incline weight bench
- Distinct PBR metallic-roughness materials for runtime Filament muscle highlighting:
  - mat_muscle_primary_upper_chest (Primary: Upper Chest)
  - mat_muscle_secondary_front_delts (Secondary: Front Delts)
  - mat_muscle_secondary_triceps (Secondary: Triceps)
  - mat_body_base, mat_bench_obsidian, mat_bench_steel, mat_dumbbell_plate, mat_dumbbell_steel
- Real glTF 2.0 hierarchical joint animation clip: "incline_press_cycle" (3.2s loop)
  with 45-degree scapular-plane shoulder path, vertical forearm tracking, and hand-locked dumbbells.
"""

import json
import math
import os
import struct


def vec_sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def vec_cross(a, b):
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )


def vec_norm(v):
    length = math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    if length < 1e-8:
        return (0.0, 1.0, 0.0)
    return (v[0] / length, v[1] / length, v[2] / length)


def quat_from_axis_angle(axis, angle_rad):
    ax, ay, az = vec_norm(axis)
    half = angle_rad * 0.5
    s = math.sin(half)
    c = math.cos(half)
    return [ax * s, ay * s, az * s, c]


def quat_mul(q1, q2):
    x1, y1, z1, w1 = q1
    x2, y2, z2, w2 = q2
    return [
        w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2,
        w1 * y2 - x1 * z2 + y1 * w2 + z1 * x2,
        w1 * z2 + x1 * y2 - y1 * x2 + z1 * w2,
        w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2,
    ]


def quat_from_euler_xyz(rx, ry, rz):
    qx = quat_from_axis_angle((1, 0, 0), rx)
    qy = quat_from_axis_angle((0, 1, 0), ry)
    qz = quat_from_axis_angle((0, 0, 1), rz)
    return quat_mul(qz, quat_mul(qy, qx))


class MeshData:
    def __init__(self):
        self.positions = []
        self.normals = []
        self.indices = []

    def add_box(self, sx, sy, sz, cx=0.0, cy=0.0, cz=0.0):
        hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
        faces = [
            # +Z
            ((0, 0, 1), [(-hx, -hy, hz), (hx, -hy, hz), (hx, hy, hz), (-hx, hy, hz)]),
            # -Z
            ((0, 0, -1), [(hx, -hy, -hz), (-hx, -hy, -hz), (-hx, hy, -hz), (hx, hy, -hz)]),
            # +X
            ((1, 0, 0), [(hx, -hy, hz), (hx, -hy, -hz), (hx, hy, -hz), (hx, hy, hz)]),
            # -X
            ((-1, 0, 0), [(-hx, -hy, -hz), (-hx, -hy, hz), (-hx, hy, hz), (-hx, hy, -hz)]),
            # +Y
            ((0, 1, 0), [(-hx, hy, hz), (hx, hy, hz), (hx, hy, -hz), (-hx, hy, -hz)]),
            # -Y
            ((0, -1, 0), [(-hx, -hy, -hz), (hx, -hy, -hz), (hx, -hy, hz), (-hx, -hy, hz)]),
        ]
        for normal, verts in faces:
            base = len(self.positions)
            for vx, vy, vz in verts:
                self.positions.append((vx + cx, vy + cy, vz + cz))
                self.normals.append(normal)
            self.indices.extend([base, base + 1, base + 2, base, base + 2, base + 3])

    def add_ellipsoid(self, rx, ry, rz, cx=0.0, cy=0.0, cz=0.0, stacks=10, slices=14):
        base = len(self.positions)
        for i in range(stacks + 1):
            phi = math.pi * i / stacks
            sp = math.sin(phi)
            cp = math.cos(phi)
            for j in range(slices + 1):
                theta = 2.0 * math.pi * j / slices
                st = math.sin(theta)
                ct = math.cos(theta)
                nx, ny, nz = sp * ct, cp, sp * st
                self.positions.append((cx + rx * nx, cy + ry * ny, cz + rz * nz))
                # Proper ellipsoid normal
                self.normals.append(vec_norm((nx / max(rx, 1e-4), ny / max(ry, 1e-4), nz / max(rz, 1e-4))))
        stride = slices + 1
        for i in range(stacks):
            for j in range(slices):
                a = base + i * stride + j
                b = base + (i + 1) * stride + j
                c = base + (i + 1) * stride + j + 1
                d = base + i * stride + j + 1
                self.indices.extend([a, b, c, a, c, d])

    def add_cylinder_y(self, r_bottom, r_top, height, cx=0.0, cy=0.0, cz=0.0, segs=12):
        # Cylinder centered around cy along Y axis
        y0 = cy - height * 0.5
        y1 = cy + height * 0.5
        base = len(self.positions)
        for i in range(segs + 1):
            ang = 2.0 * math.pi * i / segs
            ca, sa = math.cos(ang), math.sin(ang)
            n = vec_norm((ca, (r_bottom - r_top) / max(height, 1e-4), sa))
            self.positions.append((cx + r_bottom * ca, y0, cz + r_bottom * sa))
            self.normals.append(n)
            self.positions.append((cx + r_top * ca, y1, cz + r_top * sa))
            self.normals.append(n)
        for i in range(segs):
            i0 = base + i * 2
            i1 = i0 + 1
            i2 = i0 + 2
            i3 = i0 + 3
            self.indices.extend([i0, i2, i3, i0, i3, i1])
        # Bottom cap
        bot_center = len(self.positions)
        self.positions.append((cx, y0, cz))
        self.normals.append((0.0, -1.0, 0.0))
        bot_ring = len(self.positions)
        for i in range(segs):
            ang = 2.0 * math.pi * i / segs
            self.positions.append((cx + r_bottom * math.cos(ang), y0, cz + r_bottom * math.sin(ang)))
            self.normals.append((0.0, -1.0, 0.0))
        for i in range(segs):
            nxt = (i + 1) % segs
            self.indices.extend([bot_center, bot_ring + nxt, bot_ring + i])
        # Top cap
        top_center = len(self.positions)
        self.positions.append((cx, y1, cz))
        self.normals.append((0.0, 1.0, 0.0))
        top_ring = len(self.positions)
        for i in range(segs):
            ang = 2.0 * math.pi * i / segs
            self.positions.append((cx + r_top * math.cos(ang), y1, cz + r_top * math.sin(ang)))
            self.normals.append((0.0, 1.0, 0.0))
        for i in range(segs):
            nxt = (i + 1) % segs
            self.indices.extend([top_center, top_ring + i, top_ring + nxt])

    def add_cylinder_x(self, radius, length, cx=0.0, cy=0.0, cz=0.0, segs=6):
        # Hex/round cylinder along X axis (ideal for dumbbell handle & hex plates)
        x0 = cx - length * 0.5
        x1 = cx + length * 0.5
        base = len(self.positions)
        for i in range(segs + 1):
            ang = 2.0 * math.pi * i / segs
            ca, sa = math.cos(ang), math.sin(ang)
            n = (0.0, ca, sa)
            self.positions.append((x0, cy + radius * ca, cz + radius * sa))
            self.normals.append(n)
            self.positions.append((x1, cy + radius * ca, cz + radius * sa))
            self.normals.append(n)
        for i in range(segs):
            i0 = base + i * 2
            i1 = i0 + 1
            i2 = i0 + 2
            i3 = i0 + 3
            self.indices.extend([i0, i1, i3, i0, i3, i2])
        # Left cap (-X)
        lc = len(self.positions)
        self.positions.append((x0, cy, cz))
        self.normals.append((-1.0, 0.0, 0.0))
        lr = len(self.positions)
        for i in range(segs):
            ang = 2.0 * math.pi * i / segs
            self.positions.append((x0, cy + radius * math.cos(ang), cz + radius * math.sin(ang)))
            self.normals.append((-1.0, 0.0, 0.0))
        for i in range(segs):
            nxt = (i + 1) % segs
            self.indices.extend([lc, lr + i, lr + nxt])
        # Right cap (+X)
        rc = len(self.positions)
        self.positions.append((x1, cy, cz))
        self.normals.append((1.0, 0.0, 0.0))
        rr = len(self.positions)
        for i in range(segs):
            ang = 2.0 * math.pi * i / segs
            self.positions.append((x1, cy + radius * math.cos(ang), cz + radius * math.sin(ang)))
            self.normals.append((1.0, 0.0, 0.0))
        for i in range(segs):
            nxt = (i + 1) % segs
            self.indices.extend([rc, rr + nxt, rr + i])


class GlbBuilder:
    def __init__(self):
        self.bin_data = bytearray()
        self.buffer_views = []
        self.accessors = []
        self.materials = []
        self.meshes = []
        self.nodes = []
        self.animations = []
        self.total_triangles = 0

    def _pad4(self):
        rem = len(self.bin_data) % 4
        if rem:
            self.bin_data.extend(b"\x00" * (4 - rem))

    def add_accessor_vec3(self, tuples, target=34962):
        self._pad4()
        offset = len(self.bin_data)
        xs = [t[0] for t in tuples]
        ys = [t[1] for t in tuples]
        zs = [t[2] for t in tuples]
        for x, y, z in tuples:
            self.bin_data.extend(struct.pack("<fff", float(x), float(y), float(z)))
        length = len(self.bin_data) - offset
        bv_idx = len(self.buffer_views)
        bv = {"buffer": 0, "byteOffset": offset, "byteLength": length}
        if target is not None:
            bv["target"] = target
        self.buffer_views.append(bv)
        acc_idx = len(self.accessors)
        self.accessors.append(
            {
                "bufferView": bv_idx,
                "componentType": 5126,  # FLOAT
                "count": len(tuples),
                "type": "VEC3",
                "min": [min(xs), min(ys), min(zs)],
                "max": [max(xs), max(ys), max(zs)],
            }
        )
        return acc_idx

    def add_accessor_vec4(self, tuples):
        self._pad4()
        offset = len(self.bin_data)
        for x, y, z, w in tuples:
            self.bin_data.extend(struct.pack("<ffff", float(x), float(y), float(z), float(w)))
        length = len(self.bin_data) - offset
        bv_idx = len(self.buffer_views)
        self.buffer_views.append({"buffer": 0, "byteOffset": offset, "byteLength": length})
        acc_idx = len(self.accessors)
        self.accessors.append(
            {
                "bufferView": bv_idx,
                "componentType": 5126,
                "count": len(tuples),
                "type": "VEC4",
            }
        )
        return acc_idx

    def add_accessor_scalar_float(self, values):
        self._pad4()
        offset = len(self.bin_data)
        for v in values:
            self.bin_data.extend(struct.pack("<f", float(v)))
        length = len(self.bin_data) - offset
        bv_idx = len(self.buffer_views)
        self.buffer_views.append({"buffer": 0, "byteOffset": offset, "byteLength": length})
        acc_idx = len(self.accessors)
        self.accessors.append(
            {
                "bufferView": bv_idx,
                "componentType": 5126,
                "count": len(values),
                "type": "SCALAR",
                "min": [min(values)],
                "max": [max(values)],
            }
        )
        return acc_idx

    def add_accessor_indices(self, indices):
        self._pad4()
        offset = len(self.bin_data)
        for idx in indices:
            self.bin_data.extend(struct.pack("<H", int(idx)))
        length = len(self.bin_data) - offset
        bv_idx = len(self.buffer_views)
        self.buffer_views.append(
            {"buffer": 0, "byteOffset": offset, "byteLength": length, "target": 34963}
        )
        acc_idx = len(self.accessors)
        self.accessors.append(
            {
                "bufferView": bv_idx,
                "componentType": 5123,  # UNSIGNED_SHORT
                "count": len(indices),
                "type": "SCALAR",
                "min": [min(indices)],
                "max": [max(indices)],
            }
        )
        return acc_idx

    def add_material(self, name, base_color, metallic=0.1, roughness=0.65, emissive=(0.0, 0.0, 0.0)):
        idx = len(self.materials)
        self.materials.append(
            {
                "name": name,
                "pbrMetallicRoughness": {
                    "baseColorFactor": list(base_color),
                    "metallicFactor": metallic,
                    "roughnessFactor": roughness,
                },
                "emissiveFactor": list(emissive),
                "doubleSided": False,
            }
        )
        return idx

    def add_mesh(self, name, mesh_data: MeshData, material_idx: int):
        pos_acc = self.add_accessor_vec3(mesh_data.positions, target=34962)
        norm_acc = self.add_accessor_vec3(mesh_data.normals, target=34962)
        idx_acc = self.add_accessor_indices(mesh_data.indices)
        self.total_triangles += len(mesh_data.indices) // 3
        m_idx = len(self.meshes)
        self.meshes.append(
            {
                "name": name,
                "primitives": [
                    {
                        "attributes": {"POSITION": pos_acc, "NORMAL": norm_acc},
                        "indices": idx_acc,
                        "material": material_idx,
                    }
                ],
            }
        )
        return m_idx

    def add_node(self, name, mesh=None, translation=None, rotation=None, scale=None, children=None):
        idx = len(self.nodes)
        node = {"name": name}
        if mesh is not None:
            node["mesh"] = mesh
        if translation is not None:
            node["translation"] = [float(v) for v in translation]
        if rotation is not None:
            node["rotation"] = [float(v) for v in rotation]
        if scale is not None:
            node["scale"] = [float(v) for v in scale]
        if children is not None:
            node["children"] = list(children)
        self.nodes.append(node)
        return idx

    def build_glb(self, root_nodes):
        self._pad4()
        gltf = {
            "asset": {
                "version": "2.0",
                "generator": "Project Beast Mode Ascension 3.0 Procedural Asset Pipeline",
                "copyright": "Original procedural exercise asset for Project Beast Mode",
            },
            "scene": 0,
            "scenes": [{"name": "InclineDumbbellPressScene", "nodes": root_nodes}],
            "nodes": self.nodes,
            "meshes": self.meshes,
            "materials": self.materials,
            "accessors": self.accessors,
            "bufferViews": self.buffer_views,
            "buffers": [{"byteLength": len(self.bin_data)}],
            "animations": self.animations,
        }
        json_bytes = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
        json_pad = (4 - (len(json_bytes) % 4)) % 4
        json_bytes += b" " * json_pad

        bin_pad = (4 - (len(self.bin_data) % 4)) % 4
        bin_bytes = bytes(self.bin_data) + (b"\x00" * bin_pad)

        total_length = 12 + 8 + len(json_bytes) + 8 + len(bin_bytes)
        header = struct.pack("<III", 0x46546C67, 2, total_length)
        json_chunk = struct.pack("<II", len(json_bytes), 0x4E4F534A) + json_bytes
        bin_chunk = struct.pack("<II", len(bin_bytes), 0x004E4942) + bin_bytes
        return header + json_chunk + bin_chunk


def build_incline_dumbbell_press(out_path: str):
    b = GlbBuilder()

    # Materials (named cleanly for runtime Filament material lookup & muscle highlight)
    mat_body = b.add_material("mat_body_base", (0.28, 0.32, 0.36, 1.0), metallic=0.18, roughness=0.58)
    mat_shorts = b.add_material("mat_athletic_gear", (0.10, 0.13, 0.16, 1.0), metallic=0.05, roughness=0.78)
    mat_primary_chest = b.add_material(
        "mat_muscle_primary_upper_chest",
        (0.72, 0.96, 0.28, 1.0),
        metallic=0.15,
        roughness=0.42,
        emissive=(0.24, 0.42, 0.06),
    )
    mat_secondary_delts = b.add_material(
        "mat_muscle_secondary_front_delts",
        (0.24, 0.72, 0.96, 1.0),
        metallic=0.15,
        roughness=0.46,
        emissive=(0.06, 0.22, 0.38),
    )
    mat_secondary_triceps = b.add_material(
        "mat_muscle_secondary_triceps",
        (0.24, 0.72, 0.96, 1.0),
        metallic=0.15,
        roughness=0.46,
        emissive=(0.06, 0.22, 0.38),
    )
    mat_bench_pad = b.add_material("mat_bench_obsidian", (0.09, 0.11, 0.13, 1.0), metallic=0.05, roughness=0.72)
    mat_bench_steel = b.add_material("mat_bench_steel", (0.45, 0.49, 0.54, 1.0), metallic=0.85, roughness=0.28)
    mat_db_handle = b.add_material("mat_dumbbell_steel", (0.78, 0.80, 0.84, 1.0), metallic=0.92, roughness=0.22)
    mat_db_plate = b.add_material("mat_dumbbell_plate", (0.14, 0.16, 0.18, 1.0), metallic=0.55, roughness=0.45)
    mat_floor = b.add_material("mat_gym_floor_platform", (0.07, 0.09, 0.10, 1.0), metallic=0.1, roughness=0.88)

    # --- 1. Gym Floor Platform & 30-Degree Incline Bench ---
    floor_m = MeshData()
    floor_m.add_box(1.55, 0.03, 1.75, 0.0, -0.015, 0.05)
    mesh_floor = b.add_mesh("gym_floor_platform", floor_m, mat_floor)

    bench_frame_m = MeshData()
    # Spine rail
    bench_frame_m.add_box(0.08, 0.06, 1.18, 0.0, 0.12, 0.02)
    # Rear & front stabilizer feet
    bench_frame_m.add_box(0.56, 0.05, 0.07, 0.0, 0.025, -0.52)
    bench_frame_m.add_box(0.48, 0.05, 0.07, 0.0, 0.025, 0.54)
    # Front upright & rear incline support post
    bench_frame_m.add_box(0.07, 0.38, 0.07, 0.0, 0.24, 0.30)
    bench_frame_m.add_box(0.07, 0.58, 0.07, 0.0, 0.34, -0.34)
    mesh_bench_frame = b.add_mesh("bench_frame", bench_frame_m, mat_bench_steel)

    # Seat pad (slightly angled for hip stability)
    seat_pad_m = MeshData()
    seat_pad_m.add_box(0.30, 0.065, 0.34, 0.0, 0.0, 0.0)
    mesh_seat_pad = b.add_mesh("bench_seat_pad", seat_pad_m, mat_bench_pad)

    # Backrest pad (30 degrees incline)
    back_pad_m = MeshData()
    back_pad_m.add_box(0.30, 0.065, 0.82, 0.0, 0.0, 0.0)
    mesh_back_pad = b.add_mesh("bench_back_pad", back_pad_m, mat_bench_pad)

    # --- 2. Athletic Mannequin Meshes ---
    # Pelvis / Hips
    pelvis_m = MeshData()
    pelvis_m.add_ellipsoid(0.165, 0.105, 0.115, 0.0, 0.0, 0.0)
    mesh_pelvis = b.add_mesh("athlete_pelvis", pelvis_m, mat_shorts)

    # Torso core & ribcage (local Y = along spine toward head, local Z = anterior chest forward)
    torso_m = MeshData()
    torso_m.add_cylinder_y(0.135, 0.185, 0.44, 0.0, 0.24, 0.0, segs=14)
    torso_m.add_ellipsoid(0.175, 0.12, 0.11, 0.0, 0.44, -0.01)
    # Neck + sculpted athletic head
    torso_m.add_cylinder_y(0.052, 0.048, 0.10, 0.0, 0.54, 0.0, segs=10)
    torso_m.add_ellipsoid(0.088, 0.112, 0.098, 0.0, 0.66, 0.01)
    mesh_torso = b.add_mesh("athlete_torso_head", torso_m, mat_body)

    # PRIMARY MUSCLE: Upper Chest (Clavicular Pectoralis Major — left & right sculpted plates)
    chest_m = MeshData()
    chest_m.add_ellipsoid(0.098, 0.078, 0.052, -0.092, 0.0, 0.0)
    chest_m.add_ellipsoid(0.098, 0.078, 0.052, 0.092, 0.0, 0.0)
    mesh_upper_chest = b.add_mesh("muscle_upper_chest", chest_m, mat_primary_chest)

    # SECONDARY MUSCLE: Front Delts (Anterior Deltoid caps on shoulder joints)
    delt_m = MeshData()
    delt_m.add_ellipsoid(0.068, 0.074, 0.068, 0.0, 0.0, 0.018)
    mesh_front_delt = b.add_mesh("muscle_front_delts", delt_m, mat_secondary_delts)

    # Upper Arm base + SECONDARY MUSCLE: Triceps belly (posterior aspect of upper arm)
    upper_arm_m = MeshData()
    upper_arm_m.add_cylinder_y(0.052, 0.046, 0.28, 0.0, -0.14, 0.0, segs=12)
    mesh_upper_arm = b.add_mesh("athlete_upper_arm", upper_arm_m, mat_body)

    tricep_m = MeshData()
    tricep_m.add_ellipsoid(0.038, 0.105, 0.042, 0.0, -0.14, -0.032)
    mesh_tricep = b.add_mesh("muscle_triceps", tricep_m, mat_secondary_triceps)

    # Forearm + Hand
    forearm_m = MeshData()
    forearm_m.add_cylinder_y(0.042, 0.032, 0.25, 0.0, -0.125, 0.0, segs=10)
    forearm_m.add_ellipsoid(0.038, 0.045, 0.035, 0.0, -0.27, 0.0)
    mesh_forearm = b.add_mesh("athlete_forearm_hand", forearm_m, mat_body)

    # Dumbbell (handle + two hex iron plates)
    db_handle_m = MeshData()
    db_handle_m.add_cylinder_x(0.017, 0.15, 0.0, 0.0, 0.0, segs=10)
    mesh_db_handle = b.add_mesh("dumbbell_handle", db_handle_m, mat_db_handle)

    db_plates_m = MeshData()
    db_plates_m.add_cylinder_x(0.072, 0.058, -0.105, 0.0, 0.0, segs=6)
    db_plates_m.add_cylinder_x(0.072, 0.058, 0.105, 0.0, 0.0, segs=6)
    mesh_db_plates = b.add_mesh("dumbbell_plates", db_plates_m, mat_db_plate)

    # Thighs, Calves & Athletic Shoes (planted firmly on floor)
    thigh_m = MeshData()
    thigh_m.add_cylinder_y(0.078, 0.062, 0.42, 0.0, -0.21, 0.0, segs=12)
    mesh_thigh = b.add_mesh("athlete_thigh", thigh_m, mat_shorts)

    calf_m = MeshData()
    calf_m.add_cylinder_y(0.055, 0.038, 0.40, 0.0, -0.20, 0.0, segs=10)
    calf_m.add_box(0.095, 0.07, 0.22, 0.0, -0.42, 0.06)
    mesh_calf = b.add_mesh("athlete_calf_shoe", calf_m, mat_body)

    # --- 3. Assemble Scene Graph Hierarchy ---
    # Bench assembly
    node_floor = b.add_node("gym_floor_node", mesh=mesh_floor)
    node_bench_frame = b.add_node("bench_frame_node", mesh=mesh_bench_frame)
    node_seat_pad = b.add_node(
        "bench_seat_pad_node",
        mesh=mesh_seat_pad,
        translation=(0.0, 0.45, 0.27),
        rotation=quat_from_euler_xyz(math.radians(-10.0), 0.0, 0.0),
    )
    node_back_pad = b.add_node(
        "bench_back_pad_node",
        mesh=mesh_back_pad,
        translation=(0.0, 0.65, -0.20),
        rotation=quat_from_euler_xyz(math.radians(30.0), 0.0, 0.0),
    )

    # Left & Right dumbbells attached to hands
    node_db_l_handle = b.add_node("dumbbell_left_handle", mesh=mesh_db_handle)
    node_db_l_plates = b.add_node("dumbbell_left_plates", mesh=mesh_db_plates)
    node_db_l = b.add_node(
        "dumbbell_left",
        translation=(0.0, -0.28, 0.02),
        rotation=quat_from_euler_xyz(0.0, math.radians(-12.0), 0.0),
        children=[node_db_l_handle, node_db_l_plates],
    )

    node_db_r_handle = b.add_node("dumbbell_right_handle", mesh=mesh_db_handle)
    node_db_r_plates = b.add_node("dumbbell_right_plates", mesh=mesh_db_plates)
    node_db_r = b.add_node(
        "dumbbell_right",
        translation=(0.0, -0.28, 0.02),
        rotation=quat_from_euler_xyz(0.0, math.radians(12.0), 0.0),
        children=[node_db_r_handle, node_db_r_plates],
    )

    # Forearm / Elbow joints (children of shoulder/upper arm at y=-0.28)
    node_elbow_l = b.add_node(
        "elbow_joint_l",
        mesh=mesh_forearm,
        translation=(0.0, -0.28, 0.0),
        children=[node_db_l],
    )
    node_elbow_r = b.add_node(
        "elbow_joint_r",
        mesh=mesh_forearm,
        translation=(0.0, -0.28, 0.0),
        children=[node_db_r],
    )

    # Upper arm meshes + triceps + front delts attached to shoulder joints
    node_tricep_l = b.add_node("tricep_mesh_l", mesh=mesh_tricep)
    node_delt_l = b.add_node("front_delt_mesh_l", mesh=mesh_front_delt)
    node_shoulder_l = b.add_node(
        "shoulder_joint_l",
        mesh=mesh_upper_arm,
        translation=(-0.215, 0.42, 0.03),
        children=[node_delt_l, node_tricep_l, node_elbow_l],
    )

    node_tricep_r = b.add_node("tricep_mesh_r", mesh=mesh_tricep)
    node_delt_r = b.add_node("front_delt_mesh_r", mesh=mesh_front_delt)
    node_shoulder_r = b.add_node(
        "shoulder_joint_r",
        mesh=mesh_upper_arm,
        translation=(0.215, 0.42, 0.03),
        children=[node_delt_r, node_tricep_r, node_elbow_r],
    )

    # Primary muscle: Upper Chest node attached to torso
    node_upper_chest = b.add_node(
        "upper_chest_muscle_node",
        mesh=mesh_upper_chest,
        translation=(0.0, 0.37, 0.125),
    )

    # Torso inclined 60 deg from vertical (= 30 deg backrest above horizontal: torso +Y points back-up)
    # Wait: if bench backrest goes from (0, 0.45, 0.14) up-back toward (0, 0.85, -0.55),
    # rotating around X by -60 degrees maps local +Y (0,1,0) -> (0, cos(-60)=0.5, -sin(-60)=+0.866) wait:
    # Right-handed rotation around +X by angle a:
    # y' = y*cos(a) - z*sin(a), z' = y*sin(a) + z*cos(a)
    # For local +Y to tilt BACKWARD (-Z) and UP (+Y) at 30 deg above horizontal:
    # y' = sin(30)=0.5, z' = -cos(30)=-0.866 => cos(a)=0.5, sin(a)=-0.866 => a = -60 deg!
    # Check local +Z (chest front): y' = -sin(-60)=+0.866 (UP!), z' = cos(-60)=+0.5 (FORWARD!).
    # That means pressing UP in world space (+Y) corresponds closely to torso local +Z (anterior chest)!
    node_torso = b.add_node(
        "athlete_torso_node",
        mesh=mesh_torso,
        translation=(0.0, 0.56, 0.14),
        rotation=quat_from_euler_xyz(math.radians(-58.0), 0.0, 0.0),
        children=[node_upper_chest, node_shoulder_l, node_shoulder_r],
    )

    # Legs planted firmly on floor
    node_calf_l = b.add_node(
        "calf_l",
        mesh=mesh_calf,
        translation=(0.0, -0.42, 0.0),
        rotation=quat_from_euler_xyz(math.radians(82.0), 0.0, 0.0),
    )
    node_thigh_l = b.add_node(
        "thigh_l",
        mesh=mesh_thigh,
        translation=(-0.115, 0.53, 0.24),
        rotation=quat_from_euler_xyz(math.radians(-78.0), math.radians(-10.0), 0.0),
        children=[node_calf_l],
    )

    node_calf_r = b.add_node(
        "calf_r",
        mesh=mesh_calf,
        translation=(0.0, -0.42, 0.0),
        rotation=quat_from_euler_xyz(math.radians(82.0), 0.0, 0.0),
    )
    node_thigh_r = b.add_node(
        "thigh_r",
        mesh=mesh_thigh,
        translation=(0.115, 0.53, 0.24),
        rotation=quat_from_euler_xyz(math.radians(-78.0), math.radians(10.0), 0.0),
        children=[node_calf_r],
    )

    node_pelvis = b.add_node(
        "athlete_pelvis_node",
        mesh=mesh_pelvis,
        translation=(0.0, 0.54, 0.20),
    )

    node_athlete_root = b.add_node(
        "athlete_root",
        children=[node_pelvis, node_torso, node_thigh_l, node_thigh_r],
    )

    node_scene_root = b.add_node(
        "incline_dumbbell_press_root",
        children=[node_floor, node_bench_frame, node_seat_pad, node_back_pad, node_athlete_root],
    )

    # --- 4. Keyframe Animation: "incline_press_cycle" (3.2 seconds smooth rep) ---
    # Rep timing:
    # 0.00 -> 0.55 (1.76s): Controlled eccentric descent to upper-chest stretch
    # 0.55 -> 0.65 (0.32s): Brief controlled bottom pause (no bouncing!)
    # 0.65 -> 0.94 (0.93s): Smooth concentric drive upward with slight inward convergence
    # 0.94 -> 1.00 (0.19s): Top peak squeeze before next rep
    duration = 3.2
    num_frames = 33
    times = [duration * i / (num_frames - 1) for i in range(num_frames)]

    def rep_phase(u):
        # Returns p in [0.0 = bottom stretch, 1.0 = top lockout]
        if u < 0.52:
            t = u / 0.52
            return 0.5 * (1.0 + math.cos(math.pi * t))  # 1 -> 0 smooth eccentric
        elif u < 0.62:
            return 0.0  # controlled bottom pause
        elif u < 0.92:
            t = (u - 0.62) / 0.30
            return 0.5 * (1.0 - math.cos(math.pi * t))  # 0 -> 1 concentric drive
        else:
            return 1.0  # controlled top lockout

    sh_l_rots = []
    sh_r_rots = []
    el_l_rots = []
    el_r_rots = []
    chest_scales = []

    for i in range(num_frames):
        u = i / (num_frames - 1)
        p = rep_phase(u)

        # In torso local frame:
        # Local +Z points up-and-forward (vertical world press axis is ~local +Z tilted +32 deg toward +Y).
        # Upper arm mesh extends along local -Y from (0,0,0) to (0,-0.28,0).
        # Rotating around X by +90 deg swings local -Y to local +Z (straight out from chest!).
        # At bottom (p=0): elbows ~45 deg abducted outward (Z rot), slightly below torso plane (X rot ~ +52 deg).
        # At top (p=1): arms driven up toward world +Y (X rot ~ +120 deg) with inward convergence (Z rot smaller).
        rx_sh = math.radians(52.0 + 66.0 * p)
        rz_sh_mag = math.radians(46.0 - 34.0 * p)  # Left = -rz, Right = +rz
        ry_sh_mag = math.radians(14.0 - 10.0 * p)

        sh_l_rots.append(quat_from_euler_xyz(rx_sh, -ry_sh_mag, -rz_sh_mag))
        sh_r_rots.append(quat_from_euler_xyz(rx_sh, ry_sh_mag, rz_sh_mag))

        # Elbow flexion keeps forearms vertical throughout the press:
        # At bottom (p=0): elbow flexed ~86 deg forward so dumbbells sit cleanly above elbows.
        # At top (p=1): elbow extends smoothly to soft lockout (~12 deg).
        rx_el = math.radians(82.0 * (1.0 - p) + 10.0)
        rz_el_mag = math.radians(32.0 * (1.0 - p))
        el_l_rots.append(quat_from_euler_xyz(rx_el, 0.0, rz_el_mag))
        el_r_rots.append(quat_from_euler_xyz(rx_el, 0.0, -rz_el_mag))

        # Subtle upper-chest contraction expansion at top lockout
        sc = 1.0 + 0.055 * p
        chest_scales.append((1.0 + 0.03 * p, sc, 1.0 + 0.08 * p))

    time_acc = b.add_accessor_scalar_float(times)
    sh_l_acc = b.add_accessor_vec4(sh_l_rots)
    sh_r_acc = b.add_accessor_vec4(sh_r_rots)
    el_l_acc = b.add_accessor_vec4(el_l_rots)
    el_r_acc = b.add_accessor_vec4(el_r_rots)
    chest_acc = b.add_accessor_vec3(chest_scales, target=None)

    b.animations.append(
        {
            "name": "incline_press_cycle",
            "samplers": [
                {"input": time_acc, "interpolation": "LINEAR", "output": sh_l_acc},
                {"input": time_acc, "interpolation": "LINEAR", "output": sh_r_acc},
                {"input": time_acc, "interpolation": "LINEAR", "output": el_l_acc},
                {"input": time_acc, "interpolation": "LINEAR", "output": el_r_acc},
                {"input": time_acc, "interpolation": "LINEAR", "output": chest_acc},
            ],
            "channels": [
                {"sampler": 0, "target": {"node": node_shoulder_l, "path": "rotation"}},
                {"sampler": 1, "target": {"node": node_shoulder_r, "path": "rotation"}},
                {"sampler": 2, "target": {"node": node_elbow_l, "path": "rotation"}},
                {"sampler": 3, "target": {"node": node_elbow_r, "path": "rotation"}},
                {"sampler": 4, "target": {"node": node_upper_chest, "path": "scale"}},
            ],
        }
    )

    glb_bytes = b.build_glb([node_scene_root])
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(glb_bytes)

    print(
        f"Generated {out_path}: {len(glb_bytes)} bytes, "
        f"{b.total_triangles} triangles, {len(b.nodes)} nodes, "
        f"{len(b.materials)} materials, {len(b.animations)} animation(s) ({duration}s)"
    )


if __name__ == "__main__":
    build_incline_dumbbell_press("app/src/main/assets/models/incline_dumbbell_press.glb")
