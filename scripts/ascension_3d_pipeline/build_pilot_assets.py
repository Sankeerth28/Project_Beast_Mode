"""
Stage A & Stage B Pilot Exercise Asset Generator for Project Beast Mode — Ascension 3.0.

Generates 6 representative, smoothly skinned anatomical glTF 2.0 (.glb) assets (one per major
muscle group) and 6 matching model-derived anti-aliased PNG thumbnails:
  1. Chest     (Stage A upgraded pilot): incline_db_press -> incline_dumbbell_press.glb
  2. Back      (Stage B pilot):          lat_pulldown     -> lat_pulldown.glb
  3. Shoulders (Stage B pilot):          db_lateral_raise -> db_lateral_raise.glb
  4. Arms      (Stage B pilot):          incline_db_curl  -> incline_db_curl.glb
  5. Legs      (Stage B pilot):          romanian_deadlift-> romanian_deadlift.glb
  6. Core      (Stage B pilot):          reverse_crunch   -> reverse_crunch.glb

STOPS at Stage A/B quality checkpoint — does NOT mass-produce the remaining 21 exercises
before human visual and technique sign-off.
"""

from __future__ import annotations

import json
import math
import os
import struct
import sys
from dataclasses import dataclass, field
from typing import Callable, Dict, List, Optional, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

from anatomical_rig import (
    JOINT_BY_NAME,
    SKELETON_JOINTS,
    build_anatomical_character_primitives,
    compute_inverse_bind_matrices,
    evaluate_skeleton_world_matrices,
    joint_local_offset,
    solve_two_bone_ik_world,
)
from equipment_library import (
    build_floor_exercise_mat,
    build_hex_dumbbell,
    build_incline_bench,
    build_lat_pulldown_bar,
    build_lat_pulldown_station,
    build_olympic_barbell,
    build_studio_plinth,
)
from gltf_builder import (
    AnimTrackSpec,
    GltfBuilder,
    GltfNodeSpec,
    MaterialSpec,
    MeshPrimitiveData,
    Quat,
    Vec3,
    mat4_from_trs,
    mat4_identity,
    mat4_mul,
    quat_from_euler_xyz,
    quat_norm,
    vec3_add,
)
from thumbnail_renderer import render_model_thumbnail_png

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
MODELS_OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "models")
DRAWABLE_OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "drawable")


def smoothstep01(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return t * t * (3.0 - 2.0 * t)


def rep_phase(u: float) -> float:
    """
    Smooth biomechanically realistic repetition curve over u in [0, 1]:
    - 0.00 -> 0.42: concentric drive (0 -> 1)
    - 0.42 -> 0.54: peak squeeze hold (~1.0)
    - 0.54 -> 0.94: controlled eccentric lower (1 -> 0)
    - 0.94 -> 1.00: bottom stretch pause (0)
    """
    if u < 0.42:
        return smoothstep01(u / 0.42)
    if u < 0.54:
        return 1.0
    if u < 0.94:
        return 1.0 - smoothstep01((u - 0.54) / 0.40)
    return 0.0


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def lerp3(a: Vec3, b: Vec3, t: float) -> Vec3:
    return (lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t))


@dataclass
class FramePose:
    pelvis_translation: Vec3
    joint_rotations: Dict[int, Quat]
    extra_node_translations: Dict[str, Vec3]
    extra_node_rotations: Dict[str, Quat]
    extra_node_scales: Dict[str, Vec3] = field(default_factory=dict)


@dataclass
class PilotExerciseRecipe:
    exercise_id: str
    display_name: str
    major_group: str
    glb_filename: str
    thumbnail_filename: str
    clip_name: str
    duration_sec: float
    primary_materials: Dict[str, str]
    secondary_materials: Dict[str, str]
    thumb_yaw: float
    thumb_pitch: float
    thumb_dist: float
    thumb_target_y: float
    thumb_u: float
    camera_target_y: float
    setup_equipment: Callable[[GltfBuilder, List[int]], Tuple[Dict[str, int], List[Tuple[str, List[MeshPrimitiveData], Optional[int]]]]]
    pose_at: Callable[[float], FramePose]


# ---------------------------------------------------------------------------
# 1. CHEST (Stage A Upgraded Pilot): Incline Dumbbell Press
# ---------------------------------------------------------------------------

def _setup_incline_press_eq(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_mats, plinth_prims = build_studio_plinth(0.95)
    bench_mats, bench_prims = build_incline_bench(34.0)
    db_mats, db_prims = build_hex_dumbbell(0.072, 0.28)
    for m in plinth_mats + bench_mats + db_mats:
        builder.add_material(m)

    plinth_mesh = builder.add_mesh("StudioPlinth", plinth_prims)
    bench_mesh = builder.add_mesh("InclineBench34", bench_prims)
    db_mesh = builder.add_mesh("HexDumbbell", db_prims)

    plinth_node = builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=plinth_mesh), is_root=True)
    bench_node = builder.add_node(GltfNodeSpec("incline_bench", mesh_index=bench_mesh), is_root=True)

    # Parent dumbbells directly onto wrist_l (8) and wrist_r (12) for zero drift!
    db_l_node = builder.add_node(
        GltfNodeSpec("dumbbell_left", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh)
    )
    db_r_node = builder.add_node(
        GltfNodeSpec("dumbbell_right", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh)
    )
    builder.nodes[joint_nodes[8]].children.append(db_l_node)
    builder.nodes[joint_nodes[12]].children.append(db_r_node)

    return {}, [
        ("static", plinth_prims, None),
        ("static", bench_prims, None),
        ("joint_8", db_prims, 8),
        ("joint_12", db_prims, 12),
    ]


def _pose_incline_db_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.56, 0.04)
    rots: Dict[int, Quat] = {
        # Seated reclining cleanly onto the 34° incline backrest
        0: quat_from_euler_xyz(-54.0, 0.0, 0.0),
        1: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        2: quat_from_euler_xyz(2.0, 0.0, 0.0),
        3: quat_from_euler_xyz(14.0, 0.0, 0.0),
        4: quat_from_euler_xyz(12.0, 0.0, 0.0),
        # Subtle scapular retraction & depression
        5: quat_from_euler_xyz(0.0, -6.0, 4.0),
        9: quat_from_euler_xyz(0.0, 6.0, -4.0),
        # Grounded seated leg stance with knees bent ~90° and feet planted firmly
        13: quat_from_euler_xyz(-34.0, -10.0, -6.0),
        14: quat_from_euler_xyz(86.0, 0.0, 0.0),
        15: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        17: quat_from_euler_xyz(-34.0, 10.0, 6.0),
        18: quat_from_euler_xyz(86.0, 0.0, 0.0),
        19: quat_from_euler_xyz(-4.0, 0.0, 0.0),
    }

    # Scapular-plane converging press path (45° tuck, hands stay above elbows vertically!)
    hand_l = lerp3((-0.34, 0.89, -0.18), (-0.17, 1.38, -0.10), p)
    hand_r = lerp3((0.34, 0.89, -0.18), (0.17, 1.38, -0.10), p)
    pole_l = lerp3((-0.55, 0.56, -0.22), (-0.42, 0.92, -0.18), p)
    pole_r = lerp3((0.55, 0.56, -0.22), (0.42, 0.92, -0.18), p)

    sh_l, el_l = solve_two_bone_ik_world(6, 7, 8, hand_l, pole_l, pelvis, rots)
    sh_r, el_r = solve_two_bone_ik_world(10, 11, 12, hand_r, pole_r, pelvis, rots)
    rots[6], rots[7] = sh_l, el_l
    rots[10], rots[11] = sh_r, el_r
    rots[8] = quat_from_euler_xyz(0.0, 12.0, -10.0)
    rots[12] = quat_from_euler_xyz(0.0, -12.0, 10.0)

    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 2. BACK (Stage B Pilot): Lat Pulldown
# ---------------------------------------------------------------------------

def _setup_lat_pulldown_eq(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_mats, plinth_prims = build_studio_plinth(1.05)
    station_mats, station_prims = build_lat_pulldown_station()
    bar_mats, bar_prims = build_lat_pulldown_bar()
    for m in plinth_mats + station_mats + bar_mats:
        builder.add_material(m)

    plinth_mesh = builder.add_mesh("StudioPlinth", plinth_prims)
    station_mesh = builder.add_mesh("LatPulldownStation", station_prims)
    bar_mesh = builder.add_mesh("LatPulldownBar", bar_prims)

    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=plinth_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("lat_station", mesh_index=station_mesh), is_root=True)
    bar_node = builder.add_node(
        GltfNodeSpec("lat_bar", translation=(0.0, 1.72, 0.04), mesh_index=bar_mesh),
        is_root=True,
    )
    return {"lat_bar": bar_node}, [
        ("static", plinth_prims, None),
        ("static", station_prims, None),
        ("extra:lat_bar", bar_prims, None),
    ]


def _pose_lat_pulldown(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.56, -0.04)
    # Slight controlled torso lean back (8° at top -> 18° at bottom) driving elbows down to ribs
    lean = lerp(-6.0, -18.0, p)
    rots: Dict[int, Quat] = {
        0: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        1: quat_from_euler_xyz(lean * 0.6, 0.0, 0.0),
        2: quat_from_euler_xyz(lerp(2.0, -6.0, p), 0.0, 0.0),
        3: quat_from_euler_xyz(lerp(-4.0, 8.0, p), 0.0, 0.0),
        4: quat_from_euler_xyz(lerp(-4.0, 6.0, p), 0.0, 0.0),
        # Clavicle elevation at top stretch -> scapular depression at bottom squeeze
        5: quat_from_euler_xyz(0.0, 0.0, lerp(-14.0, 8.0, p)),
        9: quat_from_euler_xyz(0.0, 0.0, lerp(14.0, -8.0, p)),
        # Seated knees locked beneath thigh rollers
        13: quat_from_euler_xyz(-88.0, -4.0, -3.0),
        14: quat_from_euler_xyz(90.0, 0.0, 0.0),
        15: quat_from_euler_xyz(0.0, 0.0, 0.0),
        17: quat_from_euler_xyz(-88.0, 4.0, 3.0),
        18: quat_from_euler_xyz(90.0, 0.0, 0.0),
        19: quat_from_euler_xyz(0.0, 0.0, 0.0),
    }

    bar_pos = lerp3((0.0, 1.66, 0.06), (0.0, 1.12, 0.14), p)
    grip_x = 0.40
    hand_l = (bar_pos[0] - grip_x, bar_pos[1] - 0.025, bar_pos[2])
    hand_r = (bar_pos[0] + grip_x, bar_pos[1] - 0.025, bar_pos[2])
    # Elbows stay tucked slightly in front & drive straight downward toward hips
    pole_l = lerp3((-0.44, 1.28, 0.16), (-0.42, 0.72, 0.04), p)
    pole_r = lerp3((0.44, 1.28, 0.16), (0.42, 0.72, 0.04), p)

    sh_l, el_l = solve_two_bone_ik_world(6, 7, 8, hand_l, pole_l, pelvis, rots)
    sh_r, el_r = solve_two_bone_ik_world(10, 11, 12, hand_r, pole_r, pelvis, rots)
    rots[6], rots[7] = sh_l, el_l
    rots[10], rots[11] = sh_r, el_r

    return FramePose(pelvis, rots, {"lat_bar": bar_pos}, {})


# ---------------------------------------------------------------------------
# 3. SHOULDERS (Stage B Pilot): Dumbbell Lateral Raise
# ---------------------------------------------------------------------------

def _setup_lateral_raise_eq(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_mats, plinth_prims = build_studio_plinth(0.85)
    db_mats, db_prims = build_hex_dumbbell(0.060, 0.24)
    for m in plinth_mats + db_mats:
        builder.add_material(m)

    plinth_mesh = builder.add_mesh("StudioPlinth", plinth_prims)
    db_mesh = builder.add_mesh("HexDumbbellLight", db_prims)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=plinth_mesh), is_root=True)

    # Rotate dumbbell 90° around Y so handle aligns front-to-back along fist at neutral grip
    q_grip = quat_from_euler_xyz(0.0, 90.0, 0.0)
    db_l = builder.add_node(GltfNodeSpec("dumbbell_left", translation=(0.0, -0.045, 0.015), rotation=q_grip, mesh_index=db_mesh))
    db_r = builder.add_node(GltfNodeSpec("dumbbell_right", translation=(0.0, -0.045, 0.015), rotation=q_grip, mesh_index=db_mesh))
    builder.nodes[joint_nodes[8]].children.append(db_l)
    builder.nodes[joint_nodes[12]].children.append(db_r)

    return {}, [
        ("static", plinth_prims, None),
        ("joint_8_rotY90", db_prims, 8),
        ("joint_12_rotY90", db_prims, 12),
    ]


def _pose_db_lateral_raise(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.93, 0.0)
    rots: Dict[int, Quat] = {
        # Athletic standing stance, slight 8° forward torso lean, soft knee unlock
        0: quat_from_euler_xyz(6.0, 0.0, 0.0),
        1: quat_from_euler_xyz(4.0, 0.0, 0.0),
        2: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        3: quat_from_euler_xyz(-6.0, 0.0, 0.0),
        4: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        5: quat_from_euler_xyz(0.0, 0.0, lerp(2.0, -6.0, p)),
        9: quat_from_euler_xyz(0.0, 0.0, lerp(-2.0, 6.0, p)),
        13: quat_from_euler_xyz(-10.0, -4.0, -4.0),
        14: quat_from_euler_xyz(12.0, 0.0, 0.0),
        15: quat_from_euler_xyz(-6.0, 0.0, 0.0),
        17: quat_from_euler_xyz(-10.0, 4.0, 4.0),
        18: quat_from_euler_xyz(12.0, 0.0, 0.0),
        19: quat_from_euler_xyz(-6.0, 0.0, 0.0),
    }

    # Scapular plane abduction (~22° forward of frontal plane), leading with elbows to shoulder height
    angle = lerp(12.0, 86.0, p)
    rad = math.radians(angle)
    arm_reach = 0.50  # soft 18° elbow bend
    hx = 0.21 + arm_reach * math.sin(rad) * 0.92
    hy = 1.38 - arm_reach * math.cos(rad)
    hz = 0.04 + arm_reach * math.sin(rad) * 0.34

    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    # Pole vector keeps elbows slightly behind and slightly elevated relative to wrists
    pole_l = (-hx * 0.85, hy + 0.04, hz - 0.30)
    pole_r = (hx * 0.85, hy + 0.04, hz - 0.30)

    sh_l, el_l = solve_two_bone_ik_world(6, 7, 8, hand_l, pole_l, pelvis, rots)
    sh_r, el_r = solve_two_bone_ik_world(10, 11, 12, hand_r, pole_r, pelvis, rots)
    rots[6], rots[7] = sh_l, el_l
    rots[10], rots[11] = sh_r, el_r

    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 4. ARMS (Stage B Pilot): Incline Dumbbell Curl
# ---------------------------------------------------------------------------

def _setup_incline_curl_eq(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_mats, plinth_prims = build_studio_plinth(0.95)
    bench_mats, bench_prims = build_incline_bench(46.0)
    db_mats, db_prims = build_hex_dumbbell(0.064, 0.25)
    for m in plinth_mats + bench_mats + db_mats:
        builder.add_material(m)

    plinth_mesh = builder.add_mesh("StudioPlinth", plinth_prims)
    bench_mesh = builder.add_mesh("InclineBench46", bench_prims)
    db_mesh = builder.add_mesh("HexDumbbellCurl", db_prims)

    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=plinth_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("incline_bench_46", mesh_index=bench_mesh), is_root=True)

    db_l = builder.add_node(GltfNodeSpec("dumbbell_left", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh))
    db_r = builder.add_node(GltfNodeSpec("dumbbell_right", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh))
    builder.nodes[joint_nodes[8]].children.append(db_l)
    builder.nodes[joint_nodes[12]].children.append(db_r)

    return {}, [
        ("static", plinth_prims, None),
        ("static", bench_prims, None),
        ("joint_8", db_prims, 8),
        ("joint_12", db_prims, 12),
    ]


def _pose_incline_db_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.56, 0.03)
    rots: Dict[int, Quat] = {
        # Reclined at ~45° on incline bench so long head of biceps starts fully stretched behind torso
        0: quat_from_euler_xyz(-42.0, 0.0, 0.0),
        1: quat_from_euler_xyz(-3.0, 0.0, 0.0),
        2: quat_from_euler_xyz(2.0, 0.0, 0.0),
        3: quat_from_euler_xyz(12.0, 0.0, 0.0),
        4: quat_from_euler_xyz(10.0, 0.0, 0.0),
        13: quat_from_euler_xyz(-46.0, -8.0, -5.0),
        14: quat_from_euler_xyz(88.0, 0.0, 0.0),
        15: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        17: quat_from_euler_xyz(-46.0, 8.0, 5.0),
        18: quat_from_euler_xyz(88.0, 0.0, 0.0),
        19: quat_from_euler_xyz(-2.0, 0.0, 0.0),
    }

    # Upper arms hang vertically behind torso line (fixed shoulder extension!), strict elbow flexion curl
    rots[6] = quat_from_euler_xyz(42.0, 0.0, -7.0)
    rots[10] = quat_from_euler_xyz(42.0, 0.0, 7.0)
    curl_deg = lerp(-10.0, -128.0, p)
    rots[7] = quat_from_euler_xyz(curl_deg, 0.0, 0.0)
    rots[11] = quat_from_euler_xyz(curl_deg, 0.0, 0.0)
    # Supinated wrist twist into peak contraction
    rots[8] = quat_from_euler_xyz(0.0, lerp(-12.0, 12.0, p), 0.0)
    rots[12] = quat_from_euler_xyz(0.0, lerp(12.0, -12.0, p), 0.0)

    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 5. LEGS (Stage B Pilot): Romanian Deadlift (RDL)
# ---------------------------------------------------------------------------

def _setup_rdl_eq(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_mats, plinth_prims = build_studio_plinth(1.05)
    bar_mats, bar_prims = build_olympic_barbell()
    for m in plinth_mats + bar_mats:
        builder.add_material(m)

    plinth_mesh = builder.add_mesh("StudioPlinth", plinth_prims)
    bar_mesh = builder.add_mesh("OlympicBarbell", bar_prims)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=plinth_mesh), is_root=True)
    bar_node = builder.add_node(
        GltfNodeSpec("barbell_root", translation=(0.0, 0.78, 0.14), mesh_index=bar_mesh),
        is_root=True,
    )
    return {"barbell_root": bar_node}, [
        ("static", plinth_prims, None),
        ("extra:barbell_root", bar_prims, None),
    ]


def _pose_romanian_deadlift(u: float) -> FramePose:
    # u=0 standing lockout -> u=0.45 deep hamstring hip-hinge stretch -> u=0.94 standing lockout
    h = rep_phase(u)  # 0 = tall lockout, 1 = deep hip hinge stretch
    # Pelvis shifts backward as hips hinge to keep center of mass over midfoot
    pelvis = lerp3((0.0, 0.93, 0.00), (0.0, 0.85, -0.24), h)

    # Neutral rigid spine hinging cleanly from the hips (6° -> 66°)
    torso_pitch = lerp(6.0, 68.0, h)
    knee_flex = lerp(8.0, 22.0, h)
    ankle_dorsi = -knee_flex * 0.55

    rots: Dict[int, Quat] = {
        0: quat_from_euler_xyz(torso_pitch, 0.0, 0.0),
        1: quat_from_euler_xyz(2.0, 0.0, 0.0),
        2: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        # Neutral cervical spine (gaze follows torso angle)
        3: quat_from_euler_xyz(lerp(-4.0, -14.0, h), 0.0, 0.0),
        4: quat_from_euler_xyz(lerp(0.0, -8.0, h), 0.0, 0.0),
        # Lat engagement keeping barbell hugged close to thighs/shins
        5: quat_from_euler_xyz(0.0, -6.0, 4.0),
        9: quat_from_euler_xyz(0.0, 6.0, -4.0),
        # Legs stay grounded via hip counter-rotation + soft knee bend
        13: quat_from_euler_xyz(-(torso_pitch + knee_flex * 0.45), 0.0, -2.0),
        14: quat_from_euler_xyz(knee_flex, 0.0, 0.0),
        15: quat_from_euler_xyz(ankle_dorsi, 0.0, 0.0),
        17: quat_from_euler_xyz(-(torso_pitch + knee_flex * 0.45), 0.0, 2.0),
        18: quat_from_euler_xyz(knee_flex, 0.0, 0.0),
        19: quat_from_euler_xyz(ankle_dorsi, 0.0, 0.0),
    }

    # Barbell tracks vertically tight against thighs/mid-shin!
    bar_pos = lerp3((0.0, 0.77, 0.145), (0.0, 0.36, 0.165), h)
    hand_l = (-0.28, bar_pos[1], bar_pos[2])
    hand_r = (0.28, bar_pos[1], bar_pos[2])
    pole_l = (-0.32, bar_pos[1] + 0.35, bar_pos[2] - 0.18)
    pole_r = (0.32, bar_pos[1] + 0.35, bar_pos[2] - 0.18)

    sh_l, el_l = solve_two_bone_ik_world(6, 7, 8, hand_l, pole_l, pelvis, rots)
    sh_r, el_r = solve_two_bone_ik_world(10, 11, 12, hand_r, pole_r, pelvis, rots)
    rots[6], rots[7] = sh_l, el_l
    rots[10], rots[11] = sh_r, el_r

    return FramePose(pelvis, rots, {"barbell_root": bar_pos}, {})


# ---------------------------------------------------------------------------
# 6. CORE (Stage B Pilot): Reverse Crunch
# ---------------------------------------------------------------------------

def _setup_reverse_crunch_eq(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_mats, plinth_prims = build_studio_plinth(1.10)
    mat_mats, mat_prims = build_floor_exercise_mat()
    for m in plinth_mats + mat_mats:
        builder.add_material(m)

    plinth_mesh = builder.add_mesh("StudioPlinth", plinth_prims)
    mat_mesh = builder.add_mesh("ExerciseMat", mat_prims)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=plinth_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("exercise_mat", mesh_index=mat_mesh), is_root=True)
    return {}, [
        ("static", plinth_prims, None),
        ("static", mat_prims, None),
    ]


def _pose_reverse_crunch(u: float) -> FramePose:
    p = rep_phase(u)
    # Supine on exercise mat (head toward -Z, feet toward +Z)
    # Pelvis lifts gently off the mat as lumbar spine curls knees toward chest
    pelvis = lerp3((0.0, 0.145, -0.02), (0.0, 0.255, -0.08), p)

    # Base supine orientation: pelvis X=-90°, then posterior pelvic tilt curls pelvis upward (+34°)
    pelvis_pitch = lerp(-90.0, -56.0, p)
    # Upper torso stays anchored flat on mat by compensating lumbar flexion!
    lumbar_curl = lerp(0.0, -24.0, p)
    upper_back_anchor = lerp(0.0, -10.0, p)

    rots: Dict[int, Quat] = {
        0: quat_from_euler_xyz(pelvis_pitch, 0.0, 0.0),
        1: quat_from_euler_xyz(lumbar_curl, 0.0, 0.0),
        2: quat_from_euler_xyz(upper_back_anchor, 0.0, 0.0),
        3: quat_from_euler_xyz(10.0, 0.0, 0.0),
        4: quat_from_euler_xyz(8.0, 0.0, 0.0),
        # Arms braced flat at sides on mat for stability
        6: quat_from_euler_xyz(4.0, 0.0, -14.0),
        7: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        10: quat_from_euler_xyz(4.0, 0.0, 14.0),
        11: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        # Bent-knee hip flexion driving thighs from 75° to 128° toward chest
        13: quat_from_euler_xyz(lerp(-74.0, -124.0, p), 0.0, -3.0),
        14: quat_from_euler_xyz(lerp(86.0, 112.0, p), 0.0, 0.0),
        15: quat_from_euler_xyz(12.0, 0.0, 0.0),
        17: quat_from_euler_xyz(lerp(-74.0, -124.0, p), 0.0, 3.0),
        18: quat_from_euler_xyz(lerp(86.0, 112.0, p), 0.0, 0.0),
        19: quat_from_euler_xyz(12.0, 0.0, 0.0),
    }

    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# Master Recipe Registry (Stage A + Stage B — 6 Representative Major Groups)
# ---------------------------------------------------------------------------

PILOT_RECIPES: List[PilotExerciseRecipe] = [
    PilotExerciseRecipe(
        exercise_id="incline_db_press",
        display_name="Incline Dumbbell Press",
        major_group="Chest",
        glb_filename="incline_dumbbell_press.glb",
        thumbnail_filename="thumb_ex_incline_db_press.png",
        clip_name="incline_press_cycle",
        duration_sec=3.2,
        primary_materials={"upper_chest": "mat_muscle_primary_upper_chest"},
        secondary_materials={
            "front_delts": "mat_muscle_secondary_front_delts",
            "triceps": "mat_muscle_secondary_triceps",
        },
        thumb_yaw=42.0,
        thumb_pitch=20.0,
        thumb_dist=2.30,
        thumb_target_y=0.78,
        thumb_u=0.44,
        camera_target_y=0.05,
        setup_equipment=_setup_incline_press_eq,
        pose_at=_pose_incline_db_press,
    ),
    PilotExerciseRecipe(
        exercise_id="lat_pulldown",
        display_name="Lat Pulldown",
        major_group="Back",
        glb_filename="lat_pulldown.glb",
        thumbnail_filename="thumb_ex_lat_pulldown.png",
        clip_name="lat_pulldown_cycle",
        duration_sec=3.0,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={
            "biceps": "mat_muscle_secondary_biceps",
            "mid_back": "mat_muscle_secondary_mid_back",
        },
        thumb_yaw=146.0,  # Rear 3/4 view showcases sculpted V-taper lats clearly!
        thumb_pitch=18.0,
        thumb_dist=2.65,
        thumb_target_y=1.02,
        thumb_u=0.45,
        camera_target_y=0.08,
        setup_equipment=_setup_lat_pulldown_eq,
        pose_at=_pose_lat_pulldown,
    ),
    PilotExerciseRecipe(
        exercise_id="db_lateral_raise",
        display_name="Dumbbell Lateral Raise",
        major_group="Shoulders",
        glb_filename="db_lateral_raise.glb",
        thumbnail_filename="thumb_ex_db_lateral_raise.png",
        clip_name="lateral_raise_cycle",
        duration_sec=2.8,
        primary_materials={"lateral_delts": "mat_muscle_primary_lateral_delts"},
        secondary_materials={"upper_traps": "mat_muscle_secondary_upper_traps"},
        thumb_yaw=28.0,
        thumb_pitch=16.0,
        thumb_dist=2.45,
        thumb_target_y=0.98,
        thumb_u=0.46,
        camera_target_y=0.08,
        setup_equipment=_setup_lateral_raise_eq,
        pose_at=_pose_db_lateral_raise,
    ),
    PilotExerciseRecipe(
        exercise_id="incline_db_curl",
        display_name="Incline Dumbbell Curl",
        major_group="Arms",
        glb_filename="incline_db_curl.glb",
        thumbnail_filename="thumb_ex_incline_db_curl.png",
        clip_name="incline_curl_cycle",
        duration_sec=3.0,
        primary_materials={"biceps": "mat_muscle_primary_biceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=52.0,
        thumb_pitch=18.0,
        thumb_dist=2.25,
        thumb_target_y=0.76,
        thumb_u=0.46,
        camera_target_y=0.04,
        setup_equipment=_setup_incline_curl_eq,
        pose_at=_pose_incline_db_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="romanian_deadlift",
        display_name="Romanian Deadlift",
        major_group="Legs",
        glb_filename="romanian_deadlift.glb",
        thumbnail_filename="thumb_ex_romanian_deadlift.png",
        clip_name="rdl_hinge_cycle",
        duration_sec=3.4,
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "lower_back": "mat_muscle_secondary_lower_back",
        },
        thumb_yaw=116.0,  # Posterior-lateral angle clearly shows hamstrings + glutes + neutral hinge
        thumb_pitch=16.0,
        thumb_dist=2.55,
        thumb_target_y=0.80,
        thumb_u=0.44,
        camera_target_y=0.04,
        setup_equipment=_setup_rdl_eq,
        pose_at=_pose_romanian_deadlift,
    ),
    PilotExerciseRecipe(
        exercise_id="reverse_crunch",
        display_name="Reverse Crunch",
        major_group="Core",
        glb_filename="reverse_crunch.glb",
        thumbnail_filename="thumb_ex_reverse_crunch.png",
        clip_name="reverse_crunch_cycle",
        duration_sec=2.8,
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={"hip_flexors": "mat_muscle_secondary_hip_flexors"},
        thumb_yaw=58.0,
        thumb_pitch=28.0,
        thumb_dist=2.20,
        thumb_target_y=0.35,
        thumb_u=0.46,
        camera_target_y=-0.10,
        setup_equipment=_setup_reverse_crunch_eq,
        pose_at=_pose_reverse_crunch,
    ),
]


# ---------------------------------------------------------------------------
# Build & Validate All 6 Stage A/B Pilots
# ---------------------------------------------------------------------------

def build_single_pilot(recipe: PilotExerciseRecipe, num_keyframes: int = 33) -> dict:
    builder = GltfBuilder()

    # 1. Build smooth-skinned anatomical character mesh
    char_mats, char_prims = build_anatomical_character_primitives(
        primary_materials=recipe.primary_materials,
        secondary_materials=recipe.secondary_materials,
    )
    for m in char_mats:
        builder.add_material(m)
    char_mesh_idx = builder.add_mesh(f"Athlete_{recipe.exercise_id}", char_prims)

    # 2. Build 21-joint skeleton node hierarchy initialized at u=0 pose
    initial_pose = recipe.pose_at(0.0)
    joint_node_indices: List[int] = []
    for j in SKELETON_JOINTS:
        t = initial_pose.pelvis_translation if j.parent is None else joint_local_offset(j)
        r = initial_pose.joint_rotations.get(j.index, (0.0, 0.0, 0.0, 1.0))
        node_idx = builder.add_node(
            GltfNodeSpec(name=f"joint_{j.name}", translation=t, rotation=r),
            is_root=(j.parent is None),
        )
        joint_node_indices.append(node_idx)

    for j in SKELETON_JOINTS:
        if j.parent is not None:
            builder.nodes[joint_node_indices[j.parent]].children.append(joint_node_indices[j.index])

    ibms = compute_inverse_bind_matrices()
    skin_idx = builder.add_skin(
        name="AscensionAthleteSkin",
        joint_node_indices=joint_node_indices,
        skeleton_root=joint_node_indices[0],
        inverse_bind_matrices=ibms,
    )
    builder.add_node(
        GltfNodeSpec(name="athlete_skinned_mesh", mesh_index=char_mesh_idx, skin_index=skin_idx),
        is_root=True,
    )

    # 3. Attach modular gym equipment
    extra_nodes, thumb_rigid_specs = recipe.setup_equipment(builder, joint_node_indices)

    # 4. Sample smooth keyframe tracks across full rep cycle (u in [0, 1])
    times = [recipe.duration_sec * (k / (num_keyframes - 1)) for k in range(num_keyframes)]
    pelvis_translations: List[Vec3] = []
    joint_rot_tracks: Dict[int, List[Quat]] = {j.index: [] for j in SKELETON_JOINTS}
    extra_trans_tracks: Dict[str, List[Vec3]] = {name: [] for name in extra_nodes}

    for k in range(num_keyframes):
        u = k / (num_keyframes - 1)
        pose = recipe.pose_at(u)
        pelvis_translations.append(pose.pelvis_translation)
        for j in SKELETON_JOINTS:
            q = quat_norm(pose.joint_rotations.get(j.index, (0.0, 0.0, 0.0, 1.0)))
            # Ensure hemisphere continuity for clean SLERP/NLERP interpolation
            if joint_rot_tracks[j.index]:
                prev = joint_rot_tracks[j.index][-1]
                if prev[0] * q[0] + prev[1] * q[1] + prev[2] * q[2] + prev[3] * q[3] < 0.0:
                    q = (-q[0], -q[1], -q[2], -q[3])
            joint_rot_tracks[j.index].append(q)
        for name in extra_nodes:
            extra_trans_tracks[name].append(pose.extra_node_translations.get(name, (0.0, 0.0, 0.0)))

    tracks: List[AnimTrackSpec] = [
        AnimTrackSpec(joint_node_indices[0], "translation", times, pelvis_translations)
    ]
    for j in SKELETON_JOINTS:
        rots_seq = joint_rot_tracks[j.index]
        # Only emit channels that are non-identity or animated to keep GLB lean
        is_non_identity = any(abs(q[3] - 1.0) > 1e-4 or abs(q[0]) + abs(q[1]) + abs(q[2]) > 1e-4 for q in rots_seq)
        if is_non_identity:
            tracks.append(AnimTrackSpec(joint_node_indices[j.index], "rotation", times, rots_seq))
    for name, node_idx in extra_nodes.items():
        tracks.append(AnimTrackSpec(node_idx, "translation", times, extra_trans_tracks[name]))

    builder.add_animation(recipe.clip_name, tracks)

    # 5. Export GLB
    os.makedirs(MODELS_OUT_DIR, exist_ok=True)
    glb_path = os.path.join(MODELS_OUT_DIR, recipe.glb_filename)
    glb_bytes = builder.build_glb()
    with open(glb_path, "wb") as f:
        f.write(glb_bytes)

    # 6. Render genuine model-derived PNG thumbnail from exact posed GLB geometry
    os.makedirs(DRAWABLE_OUT_DIR, exist_ok=True)
    thumb_path = os.path.join(DRAWABLE_OUT_DIR, recipe.thumbnail_filename)
    thumb_pose = recipe.pose_at(recipe.thumb_u)
    world_mats = evaluate_skeleton_world_matrices(
        thumb_pose.pelvis_translation, thumb_pose.joint_rotations
    )
    rigid_instances: List[Tuple[List[MeshPrimitiveData], List[float]]] = []
    for tag, prim_list, j_idx in thumb_rigid_specs:
        if tag == "static":
            rigid_instances.append((prim_list, mat4_identity()))
        elif tag.startswith("joint_") and j_idx is not None:
            local_q = quat_from_euler_xyz(0.0, 90.0, 0.0) if "rotY90" in tag else (0.0, 0.0, 0.0, 1.0)
            local_m = mat4_from_trs((0.0, -0.045, 0.015), local_q)
            rigid_instances.append((prim_list, mat4_mul(world_mats[j_idx], local_m)))
        elif tag.startswith("extra:"):
            ex_name = tag.split(":", 1)[1]
            ex_t = thumb_pose.extra_node_translations.get(ex_name, (0.0, 0.0, 0.0))
            rigid_instances.append((prim_list, mat4_from_trs(ex_t, (0.0, 0.0, 0.0, 1.0))))

    materials_map = {m.name: m for m in builder.materials}
    thumb_bytes_len = render_model_thumbnail_png(
        output_path=thumb_path,
        skinned_prims=char_prims,
        joint_world_mats=world_mats,
        inverse_bind_mats=ibms,
        rigid_instances=rigid_instances,
        materials_by_name=materials_map,
        camera_yaw_deg=recipe.thumb_yaw,
        camera_pitch_deg=recipe.thumb_pitch,
        camera_distance=recipe.thumb_dist,
        target_y=recipe.thumb_target_y,
        width=240,
        height=150,
        supersample=2,
    )

    # 7. Automated Binary GLB & PNG Verification
    magic, version, total_len, json_len, json_type = struct.unpack("<IIIII", glb_bytes[:20])
    assert magic == 0x46546C67 and version == 2 and total_len == len(glb_bytes) and json_type == 0x4E4F534A
    doc = json.loads(glb_bytes[20 : 20 + json_len].decode("utf-8"))
    assert len(doc.get("skins", [])) == 1, "Expected glTF skin!"
    assert len(doc["skins"][0]["joints"]) == len(SKELETON_JOINTS)
    assert len(doc.get("animations", [])) == 1
    assert doc["animations"][0]["name"] == recipe.clip_name

    with open(thumb_path, "rb") as tf:
        png_head = tf.read(24)
    assert png_head[:8] == b"\x89PNG\r\n\x1a\n"
    pw, ph = struct.unpack(">II", png_head[16:24])
    assert pw == 240 and ph == 150

    return {
        "exerciseId": recipe.exercise_id,
        "displayName": recipe.display_name,
        "majorGroup": recipe.major_group,
        "assetPath": f"models/{recipe.glb_filename}",
        "thumbnailPath": f"res/drawable/{recipe.thumbnail_filename}",
        "thumbnailDrawableName": os.path.splitext(recipe.thumbnail_filename)[0],
        "clipName": recipe.clip_name,
        "durationSec": recipe.duration_sec,
        "fileSizeBytes": len(glb_bytes),
        "thumbnailSizeBytes": thumb_bytes_len,
        "triangleCount": builder.total_triangles(),
        "nodeCount": len(builder.nodes),
        "skinnedJointCount": len(SKELETON_JOINTS),
        "animationChannelCount": len(doc["animations"][0]["channels"]),
        "primaryMuscleMaterials": sorted(recipe.primary_materials.values()),
        "secondaryMuscleMaterials": sorted(recipe.secondary_materials.values()),
        "cameraTargetY": recipe.camera_target_y,
    }


def main() -> None:
    results = []
    total_glb = 0
    total_png = 0
    for recipe in PILOT_RECIPES:
        info = build_single_pilot(recipe)
        results.append(info)
        total_glb += info["fileSizeBytes"]
        total_png += info["thumbnailSizeBytes"]
        print(
            f"[OK] {info['majorGroup']:9s} | {info['exerciseId']:18s} | "
            f"GLB: {info['fileSizeBytes']:7d} B ({info['triangleCount']:4d} tris, {info['skinnedJointCount']} joints, "
            f"{info['animationChannelCount']:2d} tracks) | PNG: {info['thumbnailSizeBytes']:5d} B (240x150)"
        )
    print(f"TOTAL 6 PILOTS -> GLB: {total_glb} B ({total_glb / 1024:.1f} KB) | PNG: {total_png} B ({total_png / 1024:.1f} KB)")

    metrics_path = os.path.join(SCRIPT_DIR, "pilot_manifest_metrics.json")
    with open(metrics_path, "w", encoding="utf-8") as f:
        json.dump(
            {
                "stage": "Stage A + Stage B Quality Checkpoint (6 representative major-group pilots)",
                "totalGlbBytes": total_glb,
                "totalThumbnailBytes": total_png,
                "pilots": results,
            },
            f,
            indent=2,
        )


if __name__ == "__main__":
    main()
