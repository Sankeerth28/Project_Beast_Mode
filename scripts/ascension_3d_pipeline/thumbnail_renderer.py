"""
Pure-Python Model-Derived 3D Thumbnail Renderer (Phase 4.1 Studio-Lit Smooth Shading Upgrade).

Evaluates the exact posed glTF 2.0 skinned character mesh & equipment transforms using
linear-blend skinning, auto-frames the camera tightly onto the posed athlete (~80% fill),
applies smooth per-vertex Gouraud studio lighting over a neutral obsidian radial spotlight
(eliminating flat-faceted triangles and dark-green tint), and writes anti-aliased 240x150 PNGs.
"""

from __future__ import annotations

import math
import struct
import zlib
from typing import Dict, List, Sequence, Tuple

from gltf_builder import (
    MaterialSpec,
    MeshPrimitiveData,
    Vec3,
    mat4_mul,
    mat4_transform_normal,
    mat4_transform_point,
    vec3_add,
    vec3_cross,
    vec3_dot,
    vec3_norm,
    vec3_sub,
)


def _write_png_rgb(path: str, width: int, height: int, rgb_bytes: bytearray) -> int:
    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    raw_rows = bytearray()
    row_stride = width * 3
    for y in range(height):
        raw_rows.append(0)
        start = y * row_stride
        raw_rows.extend(rgb_bytes[start : start + row_stride])

    compressed = zlib.compress(bytes(raw_rows), level=9)
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)

    png = bytearray(b"\x89PNG\r\n\x1a\n")
    png.extend(chunk(b"IHDR", ihdr))
    png.extend(chunk(b"IDAT", compressed))
    png.extend(chunk(b"IEND", b""))

    with open(path, "wb") as f:
        f.write(png)
    return len(png)


def _skin_primitive_to_world(
    prim: MeshPrimitiveData,
    skin_mats: Sequence[Sequence[float]],
) -> Tuple[List[Vec3], List[Vec3]]:
    assert prim.joints is not None and prim.weights is not None
    out_pos: List[Vec3] = []
    out_nrm: List[Vec3] = []
    for p, n, j4, w4 in zip(prim.positions, prim.normals, prim.joints, prim.weights):
        px = py = pz = 0.0
        nx = ny = nz = 0.0
        for j_idx, w in zip(j4, w4):
            if w <= 1e-5:
                continue
            m = skin_mats[j_idx]
            tp = mat4_transform_point(m, p)
            tn = mat4_transform_normal(m, n)
            px += w * tp[0]
            py += w * tp[1]
            pz += w * tp[2]
            nx += w * tn[0]
            ny += w * tn[1]
            nz += w * tn[2]
        out_pos.append((px, py, pz))
        out_nrm.append(vec3_norm((nx, ny, nz)))
    return out_pos, out_nrm


def _rigid_primitive_to_world(
    prim: MeshPrimitiveData,
    world_mat: Sequence[float],
) -> Tuple[List[Vec3], List[Vec3]]:
    out_pos = [mat4_transform_point(world_mat, p) for p in prim.positions]
    out_nrm = [mat4_transform_normal(world_mat, n) for n in prim.normals]
    return out_pos, out_nrm


def _build_camera_basis(eye: Vec3, target: Vec3) -> Tuple[Vec3, Vec3, Vec3]:
    fwd = vec3_norm(vec3_sub(target, eye))
    right = vec3_norm(vec3_cross(fwd, (0.0, 1.0, 0.0)))
    up = vec3_norm(vec3_cross(right, fwd))
    return right, up, fwd


def _clamp_u8(v: float) -> int:
    v = max(0.0, min(1.0, v))
    return int(round((v ** 0.80) * 255.0))


def render_model_thumbnail_png(
    output_path: str,
    skinned_prims: Sequence[MeshPrimitiveData],
    joint_world_mats: Sequence[Sequence[float]],
    inverse_bind_mats: Sequence[Sequence[float]],
    rigid_instances: Sequence[Tuple[Sequence[MeshPrimitiveData], Sequence[float]]],
    materials_by_name: Dict[str, MaterialSpec],
    camera_yaw_deg: float = 36.0,
    camera_pitch_deg: float = 18.0,
    camera_distance: float = 2.45,
    target_y: float = 0.85,
    width: int = 240,
    height: int = 150,
    supersample: int = 2,
) -> int:
    """
    Renders the exact posed 3D exercise asset from a tightly auto-framed Ascension 3/4 studio
    camera with smooth per-vertex Gouraud shading over a neutral obsidian studio backdrop.
    """
    skin_mats = [mat4_mul(w, ibm) for w, ibm in zip(joint_world_mats, inverse_bind_mats)]

    # Pre-skin all character primitives and compute athlete bounding box for crisp ~80% auto-framing
    skinned_world: List[Tuple[List[Vec3], List[Vec3], List[int], MaterialSpec]] = []
    min_x = min_y = min_z = float("inf")
    max_x = max_y = max_z = float("-inf")
    for prim in skinned_prims:
        pos_w, nrm_w = _skin_primitive_to_world(prim, skin_mats)
        skinned_world.append((pos_w, nrm_w, prim.indices, materials_by_name[prim.material_name]))
        for px, py, pz in pos_w:
            if px < min_x: min_x = px
            if py < min_y: min_y = py
            if pz < min_z: min_z = pz
            if px > max_x: max_x = px
            if py > max_y: max_y = py
            if pz > max_z: max_z = pz

    cx_box = (min_x + max_x) * 0.5 if min_x < max_x else 0.0
    cy_box = (min_y + max_y) * 0.52 if min_y < max_y else target_y
    cz_box = (min_z + max_z) * 0.5 if min_z < max_z else 0.0
    extent_y = max(0.85, (max_y - min_y) + 0.16) if min_y < max_y else 1.65
    extent_xz = max(0.75, max(max_x - min_x, max_z - min_z) + 0.18) if min_x < max_x else 1.0

    fov_y_deg = 38.0
    fov_y = math.radians(fov_y_deg)
    tan_half_y = math.tan(fov_y * 0.5)
    aspect = width / float(height)
    # Fit full athlete + weights cleanly (~78-82% viewport fill) with zero head or dumbbell cropping
    dist_y = (extent_y * 0.68) / tan_half_y
    dist_x = (extent_xz * 0.72) / (tan_half_y * aspect)
    auto_dist = max(1.65, min(camera_distance * 1.05, max(dist_y, dist_x) + 0.42))

    key_dir = vec3_norm((0.50, 0.78, 0.42))
    fill_dir = vec3_norm((-0.68, 0.32, 0.62))
    rim_dir = vec3_norm((-0.45, 0.42, -0.78))

    yaw_rad = math.radians(camera_yaw_deg)
    pitch_rad = math.radians(camera_pitch_deg)
    horiz = auto_dist * math.cos(pitch_rad)
    target = (cx_box, cy_box, cz_box)
    eye = (
        target[0] + horiz * math.sin(yaw_rad),
        target[1] + auto_dist * math.sin(pitch_rad),
        target[2] + horiz * math.cos(yaw_rad),
    )
    cam_right, cam_up, cam_fwd = _build_camera_basis(eye, target)

    sw = width * supersample
    sh = height * supersample
    focal = (sh * 0.5) / tan_half_y
    cx = sw * 0.5
    cy = sh * 0.5

    # Neutral Obsidian Studio Backdrop (clean cool slate radial spotlight, ZERO dark-green tint)
    color_buf = bytearray(sw * sh * 3)
    z_buf = [float("inf")] * (sw * sh)
    for y in range(sh):
        ty = y / max(1, sh - 1)
        for x in range(sw):
            dx = (x - cx) / sw
            dy = (y - cy * 0.88) / sh
            glow = max(0.0, 1.0 - math.sqrt(dx * dx + dy * dy) * 1.85)
            r = int(17 + 22 * glow + 7 * (1.0 - ty))
            g = int(19 + 25 * glow + 8 * (1.0 - ty))
            b = int(26 + 34 * glow + 12 * (1.0 - ty))
            idx = (y * sw + x) * 3
            color_buf[idx] = r
            color_buf[idx + 1] = g
            color_buf[idx + 2] = b

    def shade_vertex(pos: Vec3, nrm: Vec3, mat: MaterialSpec) -> Tuple[float, float, float]:
        br, bg, bb, _ = mat.base_color
        er, eg, eb = mat.emissive
        spec_boost = 0.30 if mat.metallic > 0.40 else 0.12

        view_dir = vec3_norm(vec3_sub(eye, pos))
        ndotl = max(0.0, vec3_dot(nrm, key_dir))
        fill = max(0.0, vec3_dot(nrm, fill_dir)) * 0.34
        rim = max(0.0, vec3_dot(nrm, rim_dir)) * 0.52
        fresnel = (1.0 - max(0.0, vec3_dot(nrm, view_dir))) ** 2.1
        half_v = vec3_norm(vec3_add(key_dir, view_dir))
        spec = (max(0.0, vec3_dot(nrm, half_v)) ** 18.0) * spec_boost

        cr = br * (0.36 + 0.92 * ndotl + fill) + 0.22 * rim + 0.22 * fresnel * br + spec + er * 0.92
        cg = bg * (0.36 + 0.90 * ndotl + fill) + 0.26 * rim + 0.24 * fresnel * bg + spec + eg * 0.92
        cb = bb * (0.38 + 0.88 * ndotl + fill) + 0.36 * rim + 0.28 * fresnel * bb + spec + eb * 0.92
        return cr, cg, cb

    def rasterize_mesh(positions: List[Vec3], normals: List[Vec3], indices: List[int], mat: MaterialSpec) -> None:
        proj_pts: List[Tuple[float, float, float]] = []
        v_colors: List[Tuple[float, float, float]] = []
        for p, n in zip(positions, normals):
            rel = vec3_sub(p, eye)
            vx = vec3_dot(rel, cam_right)
            vy = vec3_dot(rel, cam_up)
            vz = vec3_dot(rel, cam_fwd)
            if vz > 0.08:
                inv_z = focal / vz
                proj_pts.append((cx + vx * inv_z, cy - vy * inv_z, vz))
            else:
                proj_pts.append((0.0, 0.0, -1.0))
            v_colors.append(shade_vertex(p, n, mat))

        for t_idx in range(0, len(indices), 3):
            i0, i1, i2 = indices[t_idx], indices[t_idx + 1], indices[t_idx + 2]
            sx0, sy0, z0 = proj_pts[i0]
            sx1, sy1, z1 = proj_pts[i1]
            sx2, sy2, z2 = proj_pts[i2]
            if z0 <= 0.08 or z1 <= 0.08 or z2 <= 0.08:
                continue

            area = (sx1 - sx0) * (sy2 - sy0) - (sy1 - sy0) * (sx2 - sx0)
            if abs(area) < 0.05:
                continue

            p0, p1, p2 = positions[i0], positions[i1], positions[i2]
            face_n = vec3_norm(vec3_cross(vec3_sub(p1, p0), vec3_sub(p2, p0)))
            tri_center = (
                (p0[0] + p1[0] + p2[0]) / 3.0,
                (p0[1] + p1[1] + p2[1]) / 3.0,
                (p0[2] + p1[2] + p2[2]) / 3.0,
            )
            view_dir = vec3_norm(vec3_sub(eye, tri_center))
            if vec3_dot(face_n, view_dir) < -0.22:
                continue

            c0r, c0g, c0b = v_colors[i0]
            c1r, c1g, c1b = v_colors[i1]
            c2r, c2g, c2b = v_colors[i2]

            min_x_i = max(0, int(math.floor(min(sx0, sx1, sx2))))
            max_x_i = min(sw - 1, int(math.ceil(max(sx0, sx1, sx2))))
            min_y_i = max(0, int(math.floor(min(sy0, sy1, sy2))))
            max_y_i = min(sh - 1, int(math.ceil(max(sy0, sy1, sy2))))
            if min_x_i > max_x_i or min_y_i > max_y_i:
                continue

            inv_area = 1.0 / area
            for py in range(min_y_i, max_y_i + 1):
                py_c = py + 0.5
                row_off = py * sw
                for px in range(min_x_i, max_x_i + 1):
                    px_c = px + 0.5
                    w0 = ((sx1 - px_c) * (sy2 - py_c) - (sy1 - py_c) * (sx2 - px_c)) * inv_area
                    if w0 < -1e-4:
                        continue
                    w1 = ((sx2 - px_c) * (sy0 - py_c) - (sy2 - py_c) * (sx0 - px_c)) * inv_area
                    if w1 < -1e-4:
                        continue
                    w2 = 1.0 - w0 - w1
                    if w2 < -1e-4:
                        continue
                    z = w0 * z0 + w1 * z1 + w2 * z2
                    p_idx = row_off + px
                    if z < z_buf[p_idx]:
                        z_buf[p_idx] = z
                        c_idx = p_idx * 3
                        color_buf[c_idx] = _clamp_u8(w0 * c0r + w1 * c1r + w2 * c2r)
                        color_buf[c_idx + 1] = _clamp_u8(w0 * c0g + w1 * c1g + w2 * c2g)
                        color_buf[c_idx + 2] = _clamp_u8(w0 * c0b + w1 * c1b + w2 * c2b)

    for pos_w, nrm_w, indices, mat in skinned_world:
        rasterize_mesh(pos_w, nrm_w, indices, mat)

    for prim_list, w_mat in rigid_instances:
        for prim in prim_list:
            pos_w, nrm_w = _rigid_primitive_to_world(prim, w_mat)
            rasterize_mesh(pos_w, nrm_w, prim.indices, materials_by_name[prim.material_name])

    out_rgb = bytearray(width * height * 3)
    inv_ss = 1.0 / (supersample * supersample)
    for y in range(height):
        for x in range(width):
            sr = sg = sb = 0
            for dy in range(supersample):
                ry = (y * supersample + dy) * sw
                for dx in range(supersample):
                    idx = (ry + (x * supersample + dx)) * 3
                    sr += color_buf[idx]
                    sg += color_buf[idx + 1]
                    sb += color_buf[idx + 2]
            o_idx = (y * width + x) * 3
            out_rgb[o_idx] = int(sr * inv_ss)
            out_rgb[o_idx + 1] = int(sg * inv_ss)
            out_rgb[o_idx + 2] = int(sb * inv_ss)

    if output_path is None:
        return out_rgb
    return _write_png_rgb(output_path, width, height, out_rgb)


def write_png_rgb_file(path: str, width: int, height: int, rgb_bytes: bytearray) -> int:
    return _write_png_rgb(path, width, height, rgb_bytes)

