"""
glTF 2.0 Binary (.glb) Builder for Project Beast Mode — Ascension 3.0.

Supports:
- Skinned meshes (POSITION, NORMAL, JOINTS_0 [UNSIGNED_BYTE VEC4], WEIGHTS_0 [FLOAT VEC4])
- Rigid/equipment meshes (POSITION, NORMAL)
- glTF 2.0 `skins` with column-major `inverseBindMatrices`
- Multi-primitive meshes and PBR Metallic-Roughness materials
- Keyframe animations (`rotation` quaternions & `translation` vectors)
- Strict glTF 2.0 4-byte chunk alignment and accessor min/max bounds
"""

from __future__ import annotations

import json
import math
import struct
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Sequence, Tuple

Vec3 = Tuple[float, float, float]
Quat = Tuple[float, float, float, float]  # (x, y, z, w)


# ---------------------------------------------------------------------------
# Linear Algebra Helpers (Right-Handed, Y-Up, Column-Major for glTF)
# ---------------------------------------------------------------------------

def vec3_add(a: Vec3, b: Vec3) -> Vec3:
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def vec3_sub(a: Vec3, b: Vec3) -> Vec3:
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def vec3_scale(a: Vec3, s: float) -> Vec3:
    return (a[0] * s, a[1] * s, a[2] * s)


def vec3_dot(a: Vec3, b: Vec3) -> float:
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def vec3_cross(a: Vec3, b: Vec3) -> Vec3:
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )


def vec3_len(a: Vec3) -> float:
    return math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])


def vec3_norm(a: Vec3) -> Vec3:
    length = vec3_len(a)
    if length < 1e-8:
        return (0.0, 1.0, 0.0)
    return (a[0] / length, a[1] / length, a[2] / length)


def quat_mul(q1: Quat, q2: Quat) -> Quat:
    x1, y1, z1, w1 = q1
    x2, y2, z2, w2 = q2
    return (
        w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2,
        w1 * y2 - x1 * z2 + y1 * w2 + z1 * x2,
        w1 * z2 + x1 * y2 - y1 * x2 + z1 * w2,
        w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2,
    )


def quat_norm(q: Quat) -> Quat:
    x, y, z, w = q
    n = math.sqrt(x * x + y * y + z * z + w * w)
    if n < 1e-8:
        return (0.0, 0.0, 0.0, 1.0)
    return (x / n, y / n, z / n, w / n)


def quat_from_axis_angle(axis: Vec3, angle_rad: float) -> Quat:
    ax, ay, az = vec3_norm(axis)
    half = 0.5 * angle_rad
    s = math.sin(half)
    return quat_norm((ax * s, ay * s, az * s, math.cos(half)))


def quat_from_euler_xyz(rx_deg: float, ry_deg: float, rz_deg: float) -> Quat:
    """Intrinsic Z-Y-X / extrinsic X-Y-Z rotation matching standard biomechanical angles."""
    qx = quat_from_axis_angle((1.0, 0.0, 0.0), math.radians(rx_deg))
    qy = quat_from_axis_angle((0.0, 1.0, 0.0), math.radians(ry_deg))
    qz = quat_from_axis_angle((0.0, 0.0, 1.0), math.radians(rz_deg))
    return quat_norm(quat_mul(qz, quat_mul(qy, qx)))


def quat_from_to(v_from: Vec3, v_to: Vec3) -> Quat:
    a = vec3_norm(v_from)
    b = vec3_norm(v_to)
    dot = max(-1.0, min(1.0, vec3_dot(a, b)))
    if dot > 0.99995:
        return (0.0, 0.0, 0.0, 1.0)
    if dot < -0.99995:
        ortho = vec3_cross((1.0, 0.0, 0.0), a)
        if vec3_len(ortho) < 1e-4:
            ortho = vec3_cross((0.0, 0.0, 1.0), a)
        return quat_from_axis_angle(ortho, math.pi)
    c = vec3_cross(a, b)
    return quat_norm((c[0], c[1], c[2], 1.0 + dot))


def quat_rotate_vec3(q: Quat, v: Vec3) -> Vec3:
    qx, qy, qz, qw = q
    ux, uy, uz = qx, qy, qz
    vx, vy, vz = v
    t = vec3_scale(vec3_cross((ux, uy, uz), (vx, vy, vz)), 2.0)
    return vec3_add(vec3_add(v, vec3_scale(t, qw)), vec3_cross((ux, uy, uz), t))


def mat4_identity() -> List[float]:
    return [
        1.0, 0.0, 0.0, 0.0,
        0.0, 1.0, 0.0, 0.0,
        0.0, 0.0, 1.0, 0.0,
        0.0, 0.0, 0.0, 1.0,
    ]


def mat4_from_trs(t: Vec3, q: Quat, s: Vec3 = (1.0, 1.0, 1.0)) -> List[float]:
    """Returns 16 floats in column-major order (glTF convention)."""
    x, y, z, w = quat_norm(q)
    xx, yy, zz = x * x, y * y, z * z
    xy, xz, yz = x * y, x * z, y * z
    wx, wy, wz = w * x, w * y, w * z
    sx, sy, sz = s
    return [
        (1.0 - 2.0 * (yy + zz)) * sx,
        (2.0 * (xy + wz)) * sx,
        (2.0 * (xz - wy)) * sx,
        0.0,
        (2.0 * (xy - wz)) * sy,
        (1.0 - 2.0 * (xx + zz)) * sy,
        (2.0 * (yz + wx)) * sy,
        0.0,
        (2.0 * (xz + wy)) * sz,
        (2.0 * (yz - wx)) * sz,
        (1.0 - 2.0 * (xx + yy)) * sz,
        0.0,
        t[0], t[1], t[2], 1.0,
    ]


def mat4_mul(a: Sequence[float], b: Sequence[float]) -> List[float]:
    """Column-major 4x4 matrix multiply: out = a * b."""
    out = [0.0] * 16
    for col in range(4):
        for row in range(4):
            out[col * 4 + row] = (
                a[0 * 4 + row] * b[col * 4 + 0]
                + a[1 * 4 + row] * b[col * 4 + 1]
                + a[2 * 4 + row] * b[col * 4 + 2]
                + a[3 * 4 + row] * b[col * 4 + 3]
            )
    return out


def mat4_transform_point(m: Sequence[float], p: Vec3) -> Vec3:
    x, y, z = p
    return (
        m[0] * x + m[4] * y + m[8] * z + m[12],
        m[1] * x + m[5] * y + m[9] * z + m[13],
        m[2] * x + m[6] * y + m[10] * z + m[14],
    )


def mat4_transform_normal(m: Sequence[float], n: Vec3) -> Vec3:
    x, y, z = n
    return vec3_norm((
        m[0] * x + m[4] * y + m[8] * z,
        m[1] * x + m[5] * y + m[9] * z,
        m[2] * x + m[6] * y + m[10] * z,
    ))


def mat4_invert_rigid(t: Vec3) -> List[float]:
    """Inverse of a pure-translation bind matrix (since our bind joints have identity rotation)."""
    return [
        1.0, 0.0, 0.0, 0.0,
        0.0, 1.0, 0.0, 0.0,
        0.0, 0.0, 1.0, 0.0,
        -t[0], -t[1], -t[2], 1.0,
    ]


# ---------------------------------------------------------------------------
# Geometry Primitives
# ---------------------------------------------------------------------------

@dataclass
class MeshPrimitiveData:
    material_name: str
    positions: List[Vec3] = field(default_factory=list)
    normals: List[Vec3] = field(default_factory=list)
    indices: List[int] = field(default_factory=list)
    joints: Optional[List[Tuple[int, int, int, int]]] = None
    weights: Optional[List[Tuple[float, float, float, float]]] = None

    def triangle_count(self) -> int:
        return len(self.indices) // 3


@dataclass
class MaterialSpec:
    name: str
    base_color: Tuple[float, float, float, float]
    metallic: float = 0.05
    roughness: float = 0.55
    emissive: Tuple[float, float, float] = (0.0, 0.0, 0.0)
    double_sided: bool = False


@dataclass
class GltfNodeSpec:
    name: str
    translation: Vec3 = (0.0, 0.0, 0.0)
    rotation: Quat = (0.0, 0.0, 0.0, 1.0)
    scale: Vec3 = (1.0, 1.0, 1.0)
    mesh_index: Optional[int] = None
    skin_index: Optional[int] = None
    children: List[int] = field(default_factory=list)


@dataclass
class AnimTrackSpec:
    node_index: int
    path: str  # "rotation" or "translation"
    times: List[float]
    values: List[Tuple[float, ...]]


class GltfBuilder:
    def __init__(self, generator: str = "Project Beast Mode Ascension 3.0 Skinned Pipeline v2") -> None:
        self.generator = generator
        self.materials: List[MaterialSpec] = []
        self.material_index_by_name: Dict[str, int] = {}
        self.meshes: List[Tuple[str, List[MeshPrimitiveData]]] = []
        self.nodes: List[GltfNodeSpec] = []
        self.scene_roots: List[int] = []
        self.skins: List[Tuple[str, List[int], int, List[List[float]]]] = []
        self.animations: List[Tuple[str, List[AnimTrackSpec]]] = []

    def add_material(self, mat: MaterialSpec) -> int:
        if mat.name in self.material_index_by_name:
            return self.material_index_by_name[mat.name]
        idx = len(self.materials)
        self.materials.append(mat)
        self.material_index_by_name[mat.name] = idx
        return idx

    def add_mesh(self, name: str, primitives: List[MeshPrimitiveData]) -> int:
        idx = len(self.meshes)
        self.meshes.append((name, primitives))
        return idx

    def add_node(self, node: GltfNodeSpec, is_root: bool = False) -> int:
        idx = len(self.nodes)
        self.nodes.append(node)
        if is_root:
            self.scene_roots.append(idx)
        return idx

    def add_skin(
        self,
        name: str,
        joint_node_indices: List[int],
        skeleton_root: int,
        inverse_bind_matrices: List[List[float]],
    ) -> int:
        idx = len(self.skins)
        self.skins.append((name, joint_node_indices, skeleton_root, inverse_bind_matrices))
        return idx

    def add_animation(self, name: str, tracks: List[AnimTrackSpec]) -> int:
        idx = len(self.animations)
        self.animations.append((name, tracks))
        return idx

    def total_triangles(self) -> int:
        total = 0
        for _, prims in self.meshes:
            for p in prims:
                total += p.triangle_count()
        return total

    def build_glb(self) -> bytes:
        bin_blob = bytearray()
        buffer_views: List[dict] = []
        accessors: List[dict] = []

        def align4() -> None:
            rem = len(bin_blob) % 4
            if rem != 0:
                bin_blob.extend(b"\x00" * (4 - rem))

        def add_view(raw: bytes, target: Optional[int] = None) -> int:
            align4()
            offset = len(bin_blob)
            bin_blob.extend(raw)
            bv: dict = {
                "buffer": 0,
                "byteOffset": offset,
                "byteLength": len(raw),
            }
            if target is not None:
                bv["target"] = target
            idx = len(buffer_views)
            buffer_views.append(bv)
            return idx

        def add_accessor(
            bv_idx: int,
            comp_type: int,
            count: int,
            acc_type: str,
            min_vals: Optional[List[float]] = None,
            max_vals: Optional[List[float]] = None,
        ) -> int:
            acc: dict = {
                "bufferView": bv_idx,
                "componentType": comp_type,
                "count": count,
                "type": acc_type,
            }
            if min_vals is not None:
                acc["min"] = min_vals
            if max_vals is not None:
                acc["max"] = max_vals
            idx = len(accessors)
            accessors.append(acc)
            return idx

        # Serialize meshes
        gltf_meshes: List[dict] = []
        for mesh_name, prims in self.meshes:
            gltf_prims: List[dict] = []
            for p in prims:
                if not p.positions or not p.indices:
                    continue
                mat_idx = self.material_index_by_name[p.material_name]

                # POSITION (FLOAT VEC3)
                pos_bytes = bytearray()
                min_p = [float("inf"), float("inf"), float("inf")]
                max_p = [float("-inf"), float("-inf"), float("-inf")]
                for x, y, z in p.positions:
                    pos_bytes.extend(struct.pack("<fff", x, y, z))
                    min_p[0] = min(min_p[0], x)
                    min_p[1] = min(min_p[1], y)
                    min_p[2] = min(min_p[2], z)
                    max_p[0] = max(max_p[0], x)
                    max_p[1] = max(max_p[1], y)
                    max_p[2] = max(max_p[2], z)
                pos_bv = add_view(bytes(pos_bytes), target=34962)
                pos_acc = add_accessor(pos_bv, 5126, len(p.positions), "VEC3", min_p, max_p)

                # NORMAL (FLOAT VEC3)
                nrm_bytes = bytearray()
                for nx, ny, nz in p.normals:
                    nrm_bytes.extend(struct.pack("<fff", nx, ny, nz))
                nrm_bv = add_view(bytes(nrm_bytes), target=34962)
                nrm_acc = add_accessor(nrm_bv, 5126, len(p.normals), "VEC3")

                attrs: dict = {
                    "POSITION": pos_acc,
                    "NORMAL": nrm_acc,
                }

                # Optional skinning attributes (JOINTS_0 UNSIGNED_BYTE VEC4, WEIGHTS_0 FLOAT VEC4)
                if p.joints is not None and p.weights is not None:
                    j_bytes = bytearray()
                    for j0, j1, j2, j3 in p.joints:
                        j_bytes.extend(struct.pack("<BBBB", j0, j1, j2, j3))
                    j_bv = add_view(bytes(j_bytes), target=34962)
                    j_acc = add_accessor(j_bv, 5121, len(p.joints), "VEC4")

                    w_bytes = bytearray()
                    for w0, w1, w2, w3 in p.weights:
                        s = w0 + w1 + w2 + w3
                        if s > 1e-6:
                            w0, w1, w2, w3 = w0 / s, w1 / s, w2 / s, w3 / s
                        else:
                            w0, w1, w2, w3 = 1.0, 0.0, 0.0, 0.0
                        w_bytes.extend(struct.pack("<ffff", w0, w1, w2, w3))
                    w_bv = add_view(bytes(w_bytes), target=34962)
                    w_acc = add_accessor(w_bv, 5126, len(p.weights), "VEC4")

                    attrs["JOINTS_0"] = j_acc
                    attrs["WEIGHTS_0"] = w_acc

                # INDICES (UNSIGNED_SHORT SCALAR)
                idx_bytes = bytearray()
                for i in p.indices:
                    idx_bytes.extend(struct.pack("<H", i))
                idx_bv = add_view(bytes(idx_bytes), target=34963)
                idx_acc = add_accessor(
                    idx_bv, 5123, len(p.indices), "SCALAR",
                    [min(p.indices)], [max(p.indices)]
                )

                gltf_prims.append({
                    "attributes": attrs,
                    "indices": idx_acc,
                    "material": mat_idx,
                    "mode": 4,
                })
            gltf_meshes.append({"name": mesh_name, "primitives": gltf_prims})

        # Serialize skins
        gltf_skins: List[dict] = []
        for skin_name, joints, skel_root, ibms in self.skins:
            ibm_bytes = bytearray()
            for mat in ibms:
                ibm_bytes.extend(struct.pack("<16f", *mat))
            ibm_bv = add_view(bytes(ibm_bytes))
            ibm_acc = add_accessor(ibm_bv, 5126, len(ibms), "MAT4")
            gltf_skins.append({
                "name": skin_name,
                "joints": joints,
                "skeleton": skel_root,
                "inverseBindMatrices": ibm_acc,
            })

        # Serialize animations
        gltf_anims: List[dict] = []
        for anim_name, tracks in self.animations:
            samplers: List[dict] = []
            channels: List[dict] = []
            # Share identical time arrays to keep GLB compact
            time_acc_cache: Dict[Tuple[float, ...], int] = {}
            for track in tracks:
                t_key = tuple(round(t, 5) for t in track.times)
                if t_key in time_acc_cache:
                    t_acc = time_acc_cache[t_key]
                else:
                    t_bytes = bytearray()
                    for t in track.times:
                        t_bytes.extend(struct.pack("<f", t))
                    t_bv = add_view(bytes(t_bytes))
                    t_acc = add_accessor(
                        t_bv, 5126, len(track.times), "SCALAR",
                        [min(track.times)], [max(track.times)]
                    )
                    time_acc_cache[t_key] = t_acc

                v_bytes = bytearray()
                if track.path == "rotation":
                    for q in track.values:
                        qn = quat_norm((q[0], q[1], q[2], q[3]))
                        v_bytes.extend(struct.pack("<ffff", qn[0], qn[1], qn[2], qn[3]))
                    v_bv = add_view(bytes(v_bytes))
                    v_acc = add_accessor(v_bv, 5126, len(track.values), "VEC4")
                else:
                    for v in track.values:
                        v_bytes.extend(struct.pack("<fff", v[0], v[1], v[2]))
                    v_bv = add_view(bytes(v_bytes))
                    v_acc = add_accessor(v_bv, 5126, len(track.values), "VEC3")

                sampler_idx = len(samplers)
                samplers.append({
                    "input": t_acc,
                    "interpolation": "LINEAR",
                    "output": v_acc,
                })
                channels.append({
                    "sampler": sampler_idx,
                    "target": {
                        "node": track.node_index,
                        "path": track.path,
                    },
                })
            gltf_anims.append({
                "name": anim_name,
                "samplers": samplers,
                "channels": channels,
            })

        # Serialize materials
        gltf_materials: List[dict] = []
        for m in self.materials:
            mat_dict: dict = {
                "name": m.name,
                "pbrMetallicRoughness": {
                    "baseColorFactor": list(m.base_color),
                    "metallicFactor": m.metallic,
                    "roughnessFactor": m.roughness,
                },
            }
            if any(abs(c) > 1e-4 for c in m.emissive):
                mat_dict["emissiveFactor"] = list(m.emissive)
            if m.double_sided:
                mat_dict["doubleSided"] = True
            gltf_materials.append(mat_dict)

        # Serialize nodes
        gltf_nodes: List[dict] = []
        for n in self.nodes:
            nd: dict = {"name": n.name}
            if n.translation != (0.0, 0.0, 0.0):
                nd["translation"] = list(n.translation)
            if n.rotation != (0.0, 0.0, 0.0, 1.0):
                nd["rotation"] = list(quat_norm(n.rotation))
            if n.scale != (1.0, 1.0, 1.0):
                nd["scale"] = list(n.scale)
            if n.mesh_index is not None:
                nd["mesh"] = n.mesh_index
            if n.skin_index is not None:
                nd["skin"] = n.skin_index
            if n.children:
                nd["children"] = list(n.children)
            gltf_nodes.append(nd)

        align4()
        gltf_doc: dict = {
            "asset": {
                "version": "2.0",
                "generator": self.generator,
            },
            "scene": 0,
            "scenes": [{"name": "AscensionExerciseScene", "nodes": self.scene_roots}],
            "nodes": gltf_nodes,
            "materials": gltf_materials,
            "meshes": gltf_meshes,
            "buffers": [{"byteLength": len(bin_blob)}],
            "bufferViews": buffer_views,
            "accessors": accessors,
        }
        if gltf_skins:
            gltf_doc["skins"] = gltf_skins
        if gltf_anims:
            gltf_doc["animations"] = gltf_anims

        json_bytes = json.dumps(gltf_doc, separators=(",", ":")).encode("utf-8")
        while len(json_bytes) % 4 != 0:
            json_bytes += b" "

        total_length = 12 + 8 + len(json_bytes) + 8 + len(bin_blob)
        out = bytearray()
        # GLB Header
        out.extend(struct.pack("<III", 0x46546C67, 2, total_length))
        # JSON Chunk
        out.extend(struct.pack("<II", len(json_bytes), 0x4E4F534A))
        out.extend(json_bytes)
        # BIN Chunk
        out.extend(struct.pack("<II", len(bin_blob), 0x004E4942))
        out.extend(bin_blob)
        return bytes(out)
