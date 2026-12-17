"""
Phase 5.8 Stage D — 25 Strength 3D Exercise Recipes (Expanding Coverage from 50/96 to 75/96).

Defines unique, biomechanically grounded pose and equipment recipes for the exact 25 exercises
assigned to `PENDING_STAGE_D` in `exercise_3d_manifest.json`:
   Triceps (4):
     1. close_grip_push_up          2. db_skullcrusher
     3. band_triceps_pushdown       4. bench_triceps_dip
   Glutes (8):
     5. bodyweight_glute_bridge     6. single_leg_glute_bridge
     7. db_hip_thrust               8. cable_glute_kickback
     9. band_glute_kickback        10. band_lateral_walk
    11. machine_hip_abduction      12. step_up_glute_bias
   Quads (8):
    13. bodyweight_squat           14. goblet_squat
    15. barbell_back_squat         16. barbell_front_squat
    17. bulgarian_split_squat      18. walking_lunge
    19. reverse_lunge              20. band_squat
   Hamstrings (5):
    21. db_romanian_deadlift       22. single_leg_db_rdl
    23. lying_leg_curl             24. back_extension_45
    25. slider_hamstring_curl

Every recipe uses the shared 21-joint smooth-skinned anatomical rig, analytic 2-bone IK,
exact cyclic loop continuity (`pose(0.0) == pose(1.0)`), and zero animation reuse.
"""

from __future__ import annotations

import math
from typing import Dict, List, Tuple

from anatomical_rig import (
    JOINT_BY_NAME,
    solve_two_bone_ik_world,
)
from build_pilot_assets import FramePose, PilotExerciseRecipe, lerp, lerp3, rep_phase
from equipment_library import (
    MAT_EQ_BAND,
    MAT_EQ_CABLE,
    align_segment_transform,
    build_abduction_thigh_pad,
    build_ankle_cable_cuff,
    build_band_anchor_post,
    build_elastic_band_segment,
    build_flat_bench,
    build_floor_exercise_mat,
    build_floor_slider_disc,
    build_hex_dumbbell,
    build_hip_abduction_machine_frame,
    build_hip_thrust_bench,
    build_hyperextension_bench_45,
    build_leg_curl_roller_arm,
    build_lying_leg_curl_machine_frame,
    build_olympic_barbell,
    build_single_cable_tower,
    build_squat_power_rack,
    build_step_up_box,
    build_studio_plinth,
)
from gltf_builder import (
    GltfBuilder,
    GltfNodeSpec,
    Quat,
    Vec3,
    quat_from_euler_xyz,
)

J = JOINT_BY_NAME


def _solve_both_arms(
    pelvis_t: Vec3,
    rots: Dict[int, Quat],
    hand_l: Vec3,
    pole_l: Vec3,
    hand_r: Vec3,
    pole_r: Vec3,
) -> None:
    sh_l, el_l = solve_two_bone_ik_world(
        J["shoulder_l"], J["elbow_l"], J["wrist_l"], hand_l, pole_l, pelvis_t, rots
    )
    sh_r, el_r = solve_two_bone_ik_world(
        J["shoulder_r"], J["elbow_r"], J["wrist_r"], hand_r, pole_r, pelvis_t, rots
    )
    rots[J["shoulder_l"]] = sh_l
    rots[J["elbow_l"]] = el_l
    rots[J["shoulder_r"]] = sh_r
    rots[J["elbow_r"]] = el_r


def _solve_both_legs(
    pelvis_t: Vec3,
    rots: Dict[int, Quat],
    ankle_l: Vec3,
    pole_l: Vec3,
    ankle_r: Vec3,
    pole_r: Vec3,
) -> None:
    hp_l, kn_l = solve_two_bone_ik_world(
        J["hip_l"], J["knee_l"], J["ankle_l"], ankle_l, pole_l, pelvis_t, rots
    )
    hp_r, kn_r = solve_two_bone_ik_world(
        J["hip_r"], J["knee_r"], J["ankle_r"], ankle_r, pole_r, pelvis_t, rots
    )
    rots[J["hip_l"]] = hp_l
    rots[J["knee_l"]] = kn_l
    rots[J["hip_r"]] = hp_r
    rots[J["knee_r"]] = kn_r


def _standing_legs(
    pelvis_t: Vec3,
    rots: Dict[int, Quat],
    stance_x: float = 0.15,
    z_l: float = 0.0,
    z_r: float = 0.0,
    foot_y: float = 0.075,
) -> None:
    _solve_both_legs(
        pelvis_t,
        rots,
        ankle_l=(-stance_x, foot_y, z_l),
        pole_l=(-stance_x - 0.03, 0.50, z_l + 0.42),
        ankle_r=(stance_x, foot_y, z_r),
        pole_r=(stance_x + 0.03, 0.50, z_r + 0.42),
    )


def _add_segment_to_pose(
    name: str,
    p_start: Vec3,
    p_end: Vec3,
    extra_t: Dict[str, Vec3],
    extra_r: Dict[str, Quat],
    extra_s: Dict[str, Vec3],
    cross_scale: float = 1.0,
) -> None:
    t, q, s = align_segment_transform(p_start, p_end, cross_scale=cross_scale)
    extra_t[name] = t
    extra_r[name] = q
    extra_s[name] = s


def _smoothstep01(x: float) -> float:
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def _sub_rep(u: float, start: float, end: float) -> float:
    """Smooth 0 -> 1 -> 0 bell inside [start, end], 0 outside."""
    if u <= start or u >= end:
        return 0.0
    t = (u - start) / (end - start)
    return 0.5 - 0.5 * math.cos(2.0 * math.pi * t)


# ---------------------------------------------------------------------------
# 1. Close-Grip (Diamond) Push-Up (close_grip_push_up)
# ---------------------------------------------------------------------------

def _setup_close_grip_push_up(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    mat_m, mat_p = build_floor_exercise_mat()
    for m in plinth_m + mat_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorExerciseMat", mat_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", mat_p, None)]


def _pose_close_grip_push_up(u: float) -> FramePose:
    p = rep_phase(u)
    # Rigid plank hinging around planted toes; narrow diamond hand grip with tucked elbows
    tilt_deg = lerp(70.5, 84.8, p)
    tilt_rad = math.radians(tilt_deg)
    toe_z = -0.76
    toe_y = 0.085
    leg_len = 0.87
    pelvis_y = toe_y + leg_len * math.cos(tilt_rad)
    pelvis_z = toe_z + leg_len * math.sin(tilt_rad)
    pelvis_t = (0.0, pelvis_y, pelvis_z)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(tilt_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(1.5, 3.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(1.0, 2.5, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-28.0, -36.0, p), 0.0, 0.0),
        J["foot_l"]: quat_from_euler_xyz(lerp(-20.0, -8.0, p), 0.0, 0.0),
        J["foot_r"]: quat_from_euler_xyz(lerp(-20.0, -8.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.085, toe_z), pole_l=(-0.12, 0.16, -0.35),
        ankle_r=(0.12, 0.085, toe_z), pole_r=(0.12, 0.16, -0.35),
    )
    # Close diamond hand position under sternum, elbows tucked tightly near ribs
    hand_z = lerp(0.50, 0.54, p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.085, 0.055, hand_z), pole_l=(-0.22, 0.42, hand_z - 0.34),
        hand_r=(0.085, 0.055, hand_z), pole_r=(0.22, 0.42, hand_z - 0.34),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 2. Dumbbell Lying Triceps Extension / Skullcrusher (db_skullcrusher)
# ---------------------------------------------------------------------------

def _setup_db_skullcrusher(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    bench_m, bench_p = build_flat_bench(z_offset=-0.04, length=1.24, top_y=0.45)
    db_m, db_p = build_hex_dumbbell(radius=0.068, width=0.28)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("FlatBench", bench_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("flat_bench", mesh_index=b_mesh), is_root=True)
    db_l = builder.add_node(GltfNodeSpec("db_left", mesh_index=db_mesh), is_root=True)
    db_r = builder.add_node(GltfNodeSpec("db_right", mesh_index=db_mesh), is_root=True)
    return {"db_l": db_l, "db_r": db_r}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("extra:db_l", db_p, None),
        ("extra:db_r", db_p, None),
    ]


def _pose_db_skullcrusher(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.545, 0.12)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-90.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.08, 0.74), pole_l=(-0.22, 0.58, 0.56),
        ankle_r=(0.18, 0.08, 0.74), pole_r=(0.22, 0.58, 0.56),
    )
    # Upper arms stay fixed angled slightly past vertical (elbow near z=-0.38, y=0.86)
    # Forearms arc smoothly from top lockout (p=0) down beside temples (p=1)
    arc_deg = lerp(8.0, 122.0, p)
    arc_rad = math.radians(arc_deg)
    el_y = 0.86
    el_z = -0.36
    forearm_len = 0.28
    hand_y = el_y + forearm_len * math.cos(arc_rad)
    hand_z = el_z - forearm_len * math.sin(arc_rad)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.21, hand_y, hand_z), pole_l=(-0.22, 0.96, -0.22),
        hand_r=(0.21, hand_y, hand_z), pole_r=(0.22, 0.96, -0.22),
    )
    # Neutral hammer grip dumbbells oriented along Z
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t,
        rots,
        extra_node_translations={"db_l": (-0.21, hand_y, hand_z), "db_r": (0.21, hand_y, hand_z)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 3. Resistance Band Triceps Pushdown (band_triceps_pushdown)
# ---------------------------------------------------------------------------

def _setup_band_triceps_pushdown(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    post_m, post_p = build_band_anchor_post(z_pos=0.72, ring_y=1.82)
    band_m, band_p = build_elastic_band_segment(radius=0.011, material=MAT_EQ_BAND)
    for m in plinth_m + post_m + band_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    post_mesh = builder.add_mesh("BandAnchorPost", post_p)
    band_mesh = builder.add_mesh("ElasticBandSegment", band_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("band_post", mesh_index=post_mesh), is_root=True)
    b_l = builder.add_node(GltfNodeSpec("band_l", mesh_index=band_mesh), is_root=True)
    b_r = builder.add_node(GltfNodeSpec("band_r", mesh_index=band_mesh), is_root=True)
    return {"band_l": b_l, "band_r": b_r}, [
        ("static", plinth_p, None),
        ("static", post_p, None),
        ("extra:band_l", band_p, None),
        ("extra:band_r", band_p, None),
    ]


def _pose_band_triceps_pushdown(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.92, -0.06)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(5.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.16, z_l=-0.04, z_r=-0.10)
    # Elbows pinned to ribs; forearms drive from flexed (p=0) down to lockout (p=1)
    hx = lerp(0.15, 0.21, p)
    hy = lerp(1.24, 0.78, p)
    hz = lerp(0.32, 0.16, p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-hx, hy, hz), pole_l=(-0.24, 1.06, -0.18),
        hand_r=(hx, hy, hz), pole_r=(0.24, 1.06, -0.18),
    )
    anchor = (0.0, 1.82, 0.65)
    et: Dict[str, Vec3] = {}
    er: Dict[str, Quat] = {}
    es: Dict[str, Vec3] = {}
    _add_segment_to_pose("band_l", anchor, (-hx, hy, hz), et, er, es, cross_scale=lerp(1.05, 0.85, p))
    _add_segment_to_pose("band_r", anchor, (hx, hy, hz), et, er, es, cross_scale=lerp(1.05, 0.85, p))
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 4. Bench Triceps Dip (bench_triceps_dip)
# ---------------------------------------------------------------------------

def _setup_bench_triceps_dip(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    bench_m, bench_p = build_flat_bench(z_offset=-0.42, length=0.72, top_y=0.45)
    for m in plinth_m + bench_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("FlatBench", bench_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("flat_bench", mesh_index=b_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", bench_p, None)]


def _pose_bench_triceps_dip(u: float) -> FramePose:
    p = rep_phase(u)
    # Hands anchored on front bench edge (z=-0.10, y=0.46), heels grounded forward (z=+0.76)
    pelvis_y = lerp(0.45, 0.21, p)
    pelvis_z = lerp(0.06, 0.08, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(4.0, 10.0, p), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(2.0, 5.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, 4.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-6.0, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, 0.08, 0.78), pole_l=(-0.14, 0.42, 0.44),
        ankle_r=(0.13, 0.08, 0.78), pole_r=(0.14, 0.42, 0.44),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.22, 0.455, -0.09), pole_l=(-0.26, lerp(0.72, 0.68, p), -0.58),
        hand_r=(0.22, 0.455, -0.09), pole_r=(0.26, lerp(0.72, 0.68, p), -0.58),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 5. Bodyweight Glute Bridge (bodyweight_glute_bridge)
# ---------------------------------------------------------------------------

def _setup_bodyweight_glute_bridge(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    mat_m, mat_p = build_floor_exercise_mat()
    for m in plinth_m + mat_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorExerciseMat", mat_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", mat_p, None)]


def _pose_bodyweight_glute_bridge(u: float) -> FramePose:
    p = rep_phase(u)
    # Upper shoulders stay grounded at z=-0.42, y=0.14; hips drive up to neutral bridge
    shoulder_z = -0.42
    shoulder_y = 0.145
    torso_len = 0.48
    # Angle of pelvis-to-shoulder line above horizontal: 0° at floor -> 34° at bridge peak
    elev_deg = lerp(1.0, 34.0, p)
    elev_rad = math.radians(elev_deg)
    pelvis_y = shoulder_y + torso_len * math.sin(elev_rad)
    pelvis_z = shoulder_z + torso_len * math.cos(elev_rad)
    pelvis_t = (0.0, pelvis_y, pelvis_z)

    # Supine pelvis pitch is -90° at flat floor, rotates toward -56° as hips rise
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-90.0 + elev_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(2.0, -4.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, -6.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(4.0, -14.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.16, 0.075, 0.44), pole_l=(-0.18, lerp(0.56, 0.66, p), 0.36),
        ankle_r=(0.16, 0.075, 0.44), pole_r=(0.18, lerp(0.56, 0.66, p), 0.36),
    )
    # Arms resting flat on floor beside hips for stability
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.29, 0.06, 0.10), pole_l=(-0.34, 0.09, -0.18),
        hand_r=(0.29, 0.06, 0.10), pole_r=(0.34, 0.09, -0.18),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 6. Single-Leg Glute Bridge (single_leg_glute_bridge)
# ---------------------------------------------------------------------------

def _setup_single_leg_glute_bridge(builder: GltfBuilder, joint_nodes: List[int]):
    return _setup_bodyweight_glute_bridge(builder, joint_nodes)


def _pose_single_leg_glute_bridge(u: float) -> FramePose:
    p = rep_phase(u)
    shoulder_z = -0.42
    shoulder_y = 0.145
    torso_len = 0.48
    elev_deg = lerp(1.0, 33.0, p)
    elev_rad = math.radians(elev_deg)
    pelvis_y = shoulder_y + torso_len * math.sin(elev_rad)
    pelvis_z = shoulder_z + torso_len * math.cos(elev_rad)
    pelvis_t = (0.0, pelvis_y, pelvis_z)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-90.0 + elev_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(2.0, -4.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, -6.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(4.0, -14.0, p), 0.0, 0.0),
    }
    # Left foot firmly planted; right leg extended straight upward in line with torso
    ext_ankle_y = pelvis_y + lerp(0.46, 0.62, p)
    ext_ankle_z = pelvis_z + lerp(0.68, 0.56, p)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.44), pole_l=(-0.16, lerp(0.56, 0.66, p), 0.36),
        ankle_r=(0.14, ext_ankle_y, ext_ankle_z), pole_r=(0.14, ext_ankle_y + 0.15, ext_ankle_z - 0.12),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.29, 0.06, 0.10), pole_l=(-0.34, 0.09, -0.18),
        hand_r=(0.29, 0.06, 0.10), pole_r=(0.34, 0.09, -0.18),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 7. Dumbbell Hip Thrust (db_hip_thrust)
# ---------------------------------------------------------------------------

def _setup_db_hip_thrust(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    bench_m, bench_p = build_hip_thrust_bench()
    db_m, db_p = build_hex_dumbbell(radius=0.088, width=0.36)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("HipThrustBench", bench_p)
    db_mesh = builder.add_mesh("HipDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("hip_thrust_bench", mesh_index=b_mesh), is_root=True)
    db_node = builder.add_node(GltfNodeSpec("hip_db", mesh_index=db_mesh), is_root=True)
    return {"hip_db": db_node}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("extra:hip_db", db_p, None),
    ]


def _pose_db_hip_thrust(u: float) -> FramePose:
    p = rep_phase(u)
    # Upper back pivots across bench front edge (z=-0.34, y=0.47)
    pivot_z = -0.34
    pivot_y = 0.47
    torso_len = 0.46
    # Bottom hinge: pelvis dropped (angle -36° below horizontal) -> Top lockout: horizontal (0°)
    ang_deg = lerp(-36.0, 2.0, p)
    ang_rad = math.radians(ang_deg)
    pelvis_y = pivot_y + torso_len * math.sin(ang_rad)
    pelvis_z = pivot_z + torso_len * math.cos(ang_rad)
    pelvis_t = (0.0, pelvis_y, pelvis_z)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-90.0 + ang_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(4.0, 0.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(6.0, -2.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(28.0, 18.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.075, 0.56), pole_l=(-0.20, lerp(0.54, 0.62, p), 0.52),
        ankle_r=(0.18, 0.075, 0.56), pole_r=(0.20, lerp(0.54, 0.62, p), 0.52),
    )
    db_pos = (0.0, pelvis_y + 0.12, pelvis_z + 0.08)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18, db_pos[1], db_pos[2]), pole_l=(-0.34, pivot_y - 0.04, -0.14),
        hand_r=(0.18, db_pos[1], db_pos[2]), pole_r=(0.34, pivot_y - 0.04, -0.14),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"hip_db": db_pos},
        extra_node_rotations={"hip_db": (0.0, 0.0, 0.0, 1.0)},
    )


# ---------------------------------------------------------------------------
# 8. Cable Glute Kickback (cable_glute_kickback)
# ---------------------------------------------------------------------------

def _setup_cable_glute_kickback(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    tower_m, tower_p = build_single_cable_tower(z_offset=0.86, pulley_y=0.16)
    cuff_m, cuff_p = build_ankle_cable_cuff()
    cable_m, cable_p = build_elastic_band_segment(radius=0.006, material=MAT_EQ_CABLE)
    for m in plinth_m + tower_m + cuff_m + cable_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("CableTower", tower_p)
    cf_mesh = builder.add_mesh("AnkleCuff", cuff_p)
    cb_mesh = builder.add_mesh("CableLine", cable_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    cuff_node = builder.add_node(GltfNodeSpec("ankle_cuff", mesh_index=cf_mesh), is_root=True)
    cable_node = builder.add_node(GltfNodeSpec("cable_line", mesh_index=cb_mesh), is_root=True)
    return {"ankle_cuff": cuff_node, "cable_line": cable_node}, [
        ("static", plinth_p, None),
        ("static", tower_p, None),
        ("extra:ankle_cuff", cuff_p, None),
        ("extra:cable_line", cable_p, None),
    ]


def _pose_cable_glute_kickback(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (-0.04, 0.91, 0.02)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(18.0, 22.0, p), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
    }
    # Left leg planted firmly; right leg sweeps cleanly backward into hip extension
    r_ankle_y = lerp(0.11, 0.48, p)
    r_ankle_z = lerp(0.10, -0.66, p)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.075, 0.02), pole_l=(-0.12, 0.50, 0.36),
        ankle_r=(0.13, r_ankle_y, r_ankle_z), pole_r=(0.14, lerp(0.52, 0.62, p), lerp(0.24, -0.16, p)),
    )
    # Hands bracing calmly against cable tower upright
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.16, 1.18, 0.62), pole_l=(-0.28, 1.06, 0.28),
        hand_r=(0.16, 1.18, 0.62), pole_r=(0.28, 1.06, 0.28),
    )
    cuff_pos = (0.13, r_ankle_y + 0.02, r_ankle_z)
    pulley = (0.0, 0.16, 0.72)
    et: Dict[str, Vec3] = {"ankle_cuff": cuff_pos}
    er: Dict[str, Quat] = {"ankle_cuff": quat_from_euler_xyz(lerp(0.0, 35.0, p), 0.0, 0.0)}
    es: Dict[str, Vec3] = {"ankle_cuff": (1.0, 1.0, 1.0)}
    _add_segment_to_pose("cable_line", pulley, cuff_pos, et, er, es, cross_scale=1.0)
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 9. Resistance Band Glute Kickback (band_glute_kickback)
# ---------------------------------------------------------------------------

def _setup_band_glute_kickback(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    post_m, post_p = build_band_anchor_post(z_pos=0.78, ring_y=0.18)
    band_m, band_p = build_elastic_band_segment(radius=0.012, material=MAT_EQ_BAND)
    for m in plinth_m + post_m + band_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    post_mesh = builder.add_mesh("BandAnchorPost", post_p)
    band_mesh = builder.add_mesh("ElasticBandSegment", band_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("band_post", mesh_index=post_mesh), is_root=True)
    b_node = builder.add_node(GltfNodeSpec("band_kick", mesh_index=band_mesh), is_root=True)
    return {"band_kick": b_node}, [
        ("static", plinth_p, None),
        ("static", post_p, None),
        ("extra:band_kick", band_p, None),
    ]


def _pose_band_glute_kickback(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (-0.04, 0.90, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(16.0, 20.0, p), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(5.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-14.0, 0.0, 0.0),
    }
    r_ankle_y = lerp(0.11, 0.45, p)
    r_ankle_z = lerp(0.08, -0.62, p)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.075, 0.0), pole_l=(-0.12, 0.50, 0.36),
        ankle_r=(0.14, r_ankle_y, r_ankle_z), pole_r=(0.15, lerp(0.50, 0.60, p), lerp(0.24, -0.14, p)),
    )
    # Hands holding upper post lightly for balance (distinct from cable tower grip)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.09, 1.24, 0.72), pole_l=(-0.26, 1.08, 0.30),
        hand_r=(0.09, 1.24, 0.72), pole_r=(0.26, 1.08, 0.30),
    )
    anchor = (0.0, 0.18, 0.71)
    ankle_pt = (0.14, r_ankle_y + 0.02, r_ankle_z)
    et: Dict[str, Vec3] = {}
    er: Dict[str, Quat] = {}
    es: Dict[str, Vec3] = {}
    _add_segment_to_pose("band_kick", anchor, ankle_pt, et, er, es, cross_scale=lerp(1.08, 0.84, p))
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 10. Resistance Band Lateral Monster Walk (band_lateral_walk)
# ---------------------------------------------------------------------------

def _setup_band_lateral_walk(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    band_m, band_p = build_elastic_band_segment(radius=0.014, material=MAT_EQ_BAND)
    for m in plinth_m + band_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("MiniLoopBand", band_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    b_front = builder.add_node(GltfNodeSpec("band_front", mesh_index=b_mesh), is_root=True)
    b_back = builder.add_node(GltfNodeSpec("band_back", mesh_index=b_mesh), is_root=True)
    return {"band_front": b_front, "band_back": b_back}, [
        ("static", plinth_p, None),
        ("extra:band_front", band_p, None),
        ("extra:band_back", band_p, None),
    ]


def _pose_band_lateral_walk(u: float) -> FramePose:
    # Smooth athletic quarter-squat lateral step out right (0->0.5) and step back left (0.5->1.0)
    # Maintains continuous band tension between shins/ankles with zero teleportation
    step_right = _sub_rep(u, 0.0, 0.5)
    step_left = _sub_rep(u, 0.5, 1.0)
    # Center of mass glides subtly left-right
    pelvis_x = 0.14 * step_right - 0.14 * step_left
    pelvis_y = 0.77 - 0.03 * (step_right + step_left)
    pelvis_t = (pelvis_x, pelvis_y, -0.08)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(16.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-14.0, 0.0, 0.0),
    }

    # Right foot abducts wider during first half; left foot abducts wider during second half
    lx = -0.17 - 0.24 * step_left + 0.06 * step_right
    rx = 0.17 + 0.24 * step_right - 0.06 * step_left
    ly = 0.075 + 0.045 * math.sin(math.pi * _smoothstep01((u - 0.5) / 0.25 if 0.5 <= u <= 0.75 else 0.0))
    ry = 0.075 + 0.045 * math.sin(math.pi * _smoothstep01(u / 0.25 if 0.0 <= u <= 0.25 else 0.0))

    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(lx, ly, 0.02), pole_l=(lx - 0.04, 0.46, 0.42),
        ankle_r=(rx, ry, 0.02), pole_r=(rx + 0.04, 0.46, 0.42),
    )
    # Hands clasped athletically in front of chest
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(pelvis_x - 0.10, pelvis_y + 0.34, 0.22), pole_l=(pelvis_x - 0.30, pelvis_y + 0.24, 0.04),
        hand_r=(pelvis_x + 0.10, pelvis_y + 0.34, 0.22), pole_r=(pelvis_x + 0.30, pelvis_y + 0.24, 0.04),
    )
    # Dual front/back elastic mini-band strands wrapped around ankles/lower shins
    by_l = ly + 0.10
    by_r = ry + 0.10
    et: Dict[str, Vec3] = {}
    er: Dict[str, Quat] = {}
    es: Dict[str, Vec3] = {}
    stretch = max(step_right, step_left)
    _add_segment_to_pose("band_front", (lx, by_l, 0.06), (rx, by_r, 0.06), et, er, es, cross_scale=lerp(1.05, 0.85, stretch))
    _add_segment_to_pose("band_back", (lx, by_l, -0.02), (rx, by_r, -0.02), et, er, es, cross_scale=lerp(1.05, 0.85, stretch))
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 11. Seated Machine Hip Abduction (machine_hip_abduction)
# ---------------------------------------------------------------------------

def _setup_machine_hip_abduction(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.14)
    mach_m, mach_p = build_hip_abduction_machine_frame()
    pad_l_m, pad_l_p = build_abduction_thigh_pad(side=-1.0)
    pad_r_m, pad_r_p = build_abduction_thigh_pad(side=1.0)
    for m in plinth_m + mach_m + pad_l_m + pad_r_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("HipAbductionFrame", mach_p)
    pl_mesh = builder.add_mesh("AbductionPadL", pad_l_p)
    pr_mesh = builder.add_mesh("AbductionPadR", pad_r_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("machine_frame", mesh_index=m_mesh), is_root=True)
    node_l = builder.add_node(GltfNodeSpec("pad_l", mesh_index=pl_mesh), is_root=True)
    node_r = builder.add_node(GltfNodeSpec("pad_r", mesh_index=pr_mesh), is_root=True)
    return {"pad_l": node_l, "pad_r": node_r}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:pad_l", pad_l_p, None),
        ("extra:pad_r", pad_r_p, None),
    ]


def _pose_machine_hip_abduction(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
    }
    # Knees abduct smoothly outward from 10° to 38° while feet stay on forward foot pegs
    abd_deg = lerp(8.0, 36.0, p)
    abd_rad = math.radians(abd_deg)
    knee_x = 0.11 + 0.36 * math.sin(abd_rad)
    knee_z = 0.04 + 0.38 * math.cos(abd_rad)
    foot_x = 0.14 + 0.24 * math.sin(abd_rad)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-foot_x, 0.22, 0.44), pole_l=(-knee_x - 0.08, 0.62, knee_z + 0.10),
        ankle_r=(foot_x, 0.22, 0.44), pole_r=(knee_x + 0.08, 0.62, knee_z + 0.10),
    )
    # Hands gripping machine side handles
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.31, 0.49, 0.12), pole_l=(-0.36, 0.74, -0.06),
        hand_r=(0.31, 0.49, 0.12), pole_r=(0.36, 0.74, -0.06),
    )
    # Rotate pivoting outer-thigh pads in exact sync with femur abduction
    return FramePose(
        pelvis_t,
        rots,
        extra_node_translations={"pad_l": (-0.15, 0.49, 0.06), "pad_r": (0.15, 0.49, 0.06)},
        extra_node_rotations={
            "pad_l": quat_from_euler_xyz(0.0, -abd_deg, 0.0),
            "pad_r": quat_from_euler_xyz(0.0, abd_deg, 0.0),
        },
    )


# ---------------------------------------------------------------------------
# 12. Glute-Biased Step-Up (step_up_glute_bias)
# ---------------------------------------------------------------------------

def _setup_step_up_glute_bias(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    box_m, box_p = build_step_up_box(z_center=0.24, top_y=0.40, width=0.58, depth=0.46)
    db_m, db_p = build_hex_dumbbell(radius=0.068, width=0.28)
    for m in plinth_m + box_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("StepUpBox", box_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("step_up_box", mesh_index=b_mesh), is_root=True)
    db_l = builder.add_node(GltfNodeSpec("db_l", mesh_index=db_mesh), is_root=True)
    db_r = builder.add_node(GltfNodeSpec("db_r", mesh_index=db_mesh), is_root=True)
    return {"db_l": db_l, "db_r": db_r}, [
        ("static", plinth_p, None),
        ("static", box_p, None),
        ("extra:db_l", db_p, None),
        ("extra:db_r", db_p, None),
    ]


def _pose_step_up_glute_bias(u: float) -> FramePose:
    p = rep_phase(u)
    # Right foot stays planted on top of step box (y=0.475, z=0.22); athlete drives smoothly up
    pelvis_y = lerp(0.88, 1.32, p)
    pelvis_z = lerp(-0.18, 0.18, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(22.0, 8.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.6, 0.0, 0.0),
    }
    # Left trailing foot lifts off floor cleanly as athlete reaches top of box
    l_ankle_y = lerp(0.075, 0.52, p)
    l_ankle_z = lerp(-0.26, 0.18, p)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, l_ankle_y, l_ankle_z), pole_l=(-0.15, lerp(0.50, 0.96, p), lerp(0.12, 0.56, p)),
        ankle_r=(0.14, 0.475, 0.22), pole_r=(0.15, lerp(0.76, 0.92, p), lerp(0.54, 0.46, p)),
    )
    hy = pelvis_y - 0.12
    hz = pelvis_z + 0.06
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.27, hy, hz), pole_l=(-0.31, hy + 0.28, hz - 0.08),
        hand_r=(0.27, hy, hz), pole_r=(0.31, hy + 0.28, hz - 0.08),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.27, hy, hz), "db_r": (0.27, hy, hz)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 13. Bodyweight Squat (bodyweight_squat)
# ---------------------------------------------------------------------------

def _setup_bodyweight_squat(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    for m in plinth_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    return {}, [("static", plinth_p, None)]


def _pose_bodyweight_squat(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(0.94, 0.50, p)
    pelvis_z = lerp(0.0, -0.22, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(2.0, 24.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(0.0, 4.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, 2.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.7, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.075, 0.02), pole_l=(-0.25, lerp(0.50, 0.54, p), lerp(0.42, 0.58, p)),
        ankle_r=(0.18, 0.075, 0.02), pole_r=(0.25, lerp(0.50, 0.54, p), lerp(0.42, 0.58, p)),
    )
    # Arms extend forward naturally as squat counterbalance
    hx = lerp(0.24, 0.16, p)
    hy = lerp(0.84, 0.96, p)
    hz = lerp(0.06, 0.44, p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-hx, hy, hz), pole_l=(-0.28, hy - 0.10, hz - 0.22),
        hand_r=(hx, hy, hz), pole_r=(0.28, hy - 0.10, hz - 0.22),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 14. Dumbbell Goblet Squat (goblet_squat)
# ---------------------------------------------------------------------------

def _setup_goblet_squat(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    db_m, db_p = build_hex_dumbbell(radius=0.082, width=0.32)
    for m in plinth_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    db_mesh = builder.add_mesh("GobletDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    db_node = builder.add_node(GltfNodeSpec("goblet_db", mesh_index=db_mesh), is_root=True)
    return {"goblet_db": db_node}, [
        ("static", plinth_p, None),
        ("extra:goblet_db", db_p, None),
    ]


def _pose_goblet_squat(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(0.94, 0.48, p)
    pelvis_z = lerp(0.0, -0.20, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(2.0, 18.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(0.0, 3.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, 2.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.7, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.20, 0.075, 0.02), pole_l=(-0.29, lerp(0.50, 0.54, p), lerp(0.42, 0.58, p)),
        ankle_r=(0.20, 0.075, 0.02), pole_r=(0.29, lerp(0.50, 0.54, p), lerp(0.42, 0.58, p)),
    )
    # Dumbbell cupped vertically at upper chest; elbows tucked cleanly inside thighs at depth
    db_y = pelvis_y + 0.36
    db_z = pelvis_z + 0.25
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.09, db_y + 0.04, db_z), pole_l=(-0.18, db_y - 0.24, db_z - 0.04),
        hand_r=(0.09, db_y + 0.04, db_z), pole_r=(0.18, db_y - 0.24, db_z - 0.04),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"goblet_db": (0.0, db_y, db_z)},
        extra_node_rotations={"goblet_db": quat_from_euler_xyz(0.0, 0.0, 90.0)},
    )


# ---------------------------------------------------------------------------
# 15. Barbell Back Squat (barbell_back_squat)
# ---------------------------------------------------------------------------

def _setup_barbell_back_squat(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    rack_m, rack_p = build_squat_power_rack(z_post=-0.38)
    bar_m, bar_p = build_olympic_barbell()
    for m in plinth_m + rack_m + bar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    r_mesh = builder.add_mesh("SquatRack", rack_p)
    b_mesh = builder.add_mesh("OlympicBarbell", bar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("squat_rack", mesh_index=r_mesh), is_root=True)
    bar_node = builder.add_node(GltfNodeSpec("squat_bar", mesh_index=b_mesh), is_root=True)
    return {"squat_bar": bar_node}, [
        ("static", plinth_p, None),
        ("static", rack_p, None),
        ("extra:squat_bar", bar_p, None),
    ]


def _pose_barbell_back_squat(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(0.94, 0.51, p)
    pelvis_z = lerp(0.04, -0.18, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(4.0, 26.0, p)
    lean_rad = math.radians(lean)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.75, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.19, 0.075, 0.04), pole_l=(-0.27, lerp(0.50, 0.54, p), lerp(0.44, 0.60, p)),
        ankle_r=(0.19, 0.075, 0.04), pole_r=(0.27, lerp(0.50, 0.54, p), lerp(0.44, 0.60, p)),
    )
    # Barbell rests on upper traps/rear delts, tracking straight vertically over midfoot
    bar_y = pelvis_y + 0.52 * math.cos(lean_rad)
    bar_z = pelvis_z + 0.52 * math.sin(lean_rad) - 0.075
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.38, bar_y, bar_z), pole_l=(-0.36, bar_y - 0.28, bar_z - 0.14),
        hand_r=(0.38, bar_y, bar_z), pole_r=(0.36, bar_y - 0.28, bar_z - 0.14),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"squat_bar": (0.0, bar_y, bar_z)},
        extra_node_rotations={"squat_bar": (0.0, 0.0, 0.0, 1.0)},
    )


# ---------------------------------------------------------------------------
# 16. Barbell Front Squat (barbell_front_squat)
# ---------------------------------------------------------------------------

def _setup_barbell_front_squat(builder: GltfBuilder, joint_nodes: List[int]):
    return _setup_barbell_back_squat(builder, joint_nodes)


def _pose_barbell_front_squat(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(0.94, 0.48, p)
    pelvis_z = lerp(0.04, -0.14, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    # Front rack requires markedly more upright torso than back squat
    lean = lerp(2.0, 13.0, p)
    lean_rad = math.radians(lean)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-1.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.65, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.075, 0.04), pole_l=(-0.26, lerp(0.50, 0.54, p), lerp(0.44, 0.62, p)),
        ankle_r=(0.18, 0.075, 0.04), pole_r=(0.26, lerp(0.50, 0.54, p), lerp(0.44, 0.62, p)),
    )
    # Bar seated across anterior deltoids with HIGH forward elbows
    bar_y = pelvis_y + 0.49 * math.cos(lean_rad)
    bar_z = pelvis_z + 0.49 * math.sin(lean_rad) + 0.095
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, bar_y + 0.02, bar_z), pole_l=(-0.22, bar_y + 0.02, bar_z + 0.36),
        hand_r=(0.24, bar_y + 0.02, bar_z), pole_r=(0.22, bar_y + 0.02, bar_z + 0.36),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"squat_bar": (0.0, bar_y, bar_z)},
        extra_node_rotations={"squat_bar": (0.0, 0.0, 0.0, 1.0)},
    )


# ---------------------------------------------------------------------------
# 17. Bulgarian Split Squat (bulgarian_split_squat)
# ---------------------------------------------------------------------------

def _setup_bulgarian_split_squat(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    bench_m, bench_p = build_flat_bench(z_offset=-0.62, length=0.66, top_y=0.45)
    db_m, db_p = build_hex_dumbbell(radius=0.068, width=0.28)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("SplitSquatBench", bench_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("rear_bench", mesh_index=b_mesh), is_root=True)
    db_l = builder.add_node(GltfNodeSpec("db_l", mesh_index=db_mesh), is_root=True)
    db_r = builder.add_node(GltfNodeSpec("db_r", mesh_index=db_mesh), is_root=True)
    return {"db_l": db_l, "db_r": db_r}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("extra:db_l", db_p, None),
        ("extra:db_r", db_p, None),
    ]


def _pose_bulgarian_split_squat(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(0.90, 0.52, p)
    pelvis_z = lerp(0.06, -0.02, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(6.0, 16.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.7, 0.0, 0.0),
    }
    # Left front foot planted forward; right rear instep elevated on bench top (y=0.47, z=-0.42)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.36), pole_l=(-0.16, lerp(0.52, 0.50, p), lerp(0.60, 0.72, p)),
        ankle_r=(0.15, 0.47, -0.44), pole_r=(0.16, lerp(0.50, 0.14, p), lerp(-0.08, -0.14, p)),
    )
    hy = pelvis_y - 0.12
    hz = pelvis_z + 0.04
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.27, hy, hz), pole_l=(-0.31, hy + 0.28, hz - 0.06),
        hand_r=(0.27, hy, hz), pole_r=(0.31, hy + 0.28, hz - 0.06),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.27, hy, hz), "db_r": (0.27, hy, hz)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 18. Dumbbell Walking Lunge (walking_lunge)
# ---------------------------------------------------------------------------

def _setup_walking_lunge(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    db_m, db_p = build_hex_dumbbell(radius=0.068, width=0.28)
    for m in plinth_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    db_l = builder.add_node(GltfNodeSpec("db_l", mesh_index=db_mesh), is_root=True)
    db_r = builder.add_node(GltfNodeSpec("db_r", mesh_index=db_mesh), is_root=True)
    return {"db_l": db_l, "db_r": db_r}, [
        ("static", plinth_p, None),
        ("extra:db_l", db_p, None),
        ("extra:db_r", db_p, None),
    ]


def _pose_walking_lunge(u: float) -> FramePose:
    # Continuous alternating left-lead (0..0.5) & right-lead (0.5..1.0) walking lunge cycle
    # Stays cleanly centered over plinth with smooth foot lift & stride transition (no teleporting)
    l_lead = _sub_rep(u, 0.0, 0.5)
    r_lead = _sub_rep(u, 0.5, 1.0)
    depth = max(l_lead, r_lead)

    pelvis_y = lerp(0.94, 0.54, depth)
    pelvis_t = (0.0, pelvis_y, 0.0)
    lean = lerp(3.0, 12.0, depth)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.7, 0.0, 0.0),
    }

    # Left foot steps forward during first half, swings smoothly back during second half
    l_z = 0.40 * l_lead - 0.40 * r_lead
    r_z = 0.40 * r_lead - 0.40 * l_lead
    # Brief foot clearance lift during pass-through near u=0.0, 0.5
    pass_lift_l = 0.055 * math.sin(math.pi * _smoothstep01(u / 0.14 if u < 0.14 else 0.0))
    pass_lift_r = 0.055 * math.sin(math.pi * _smoothstep01((u - 0.5) / 0.14 if 0.5 <= u < 0.64 else 0.0))
    l_y = 0.075 + pass_lift_l
    r_y = 0.075 + pass_lift_r

    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, l_y, l_z), pole_l=(-0.16, lerp(0.50, 0.48 if l_z >= 0 else 0.20, depth), l_z + 0.36),
        ankle_r=(0.15, r_y, r_z), pole_r=(0.16, lerp(0.50, 0.48 if r_z >= 0 else 0.20, depth), r_z + 0.36),
    )
    hy = pelvis_y - 0.12
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.27, hy, 0.04), pole_l=(-0.31, hy + 0.28, -0.06),
        hand_r=(0.27, hy, 0.04), pole_r=(0.31, hy + 0.28, -0.06),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.27, hy, 0.04), "db_r": (0.27, hy, 0.04)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 19. Reverse Lunge (reverse_lunge)
# ---------------------------------------------------------------------------

def _setup_reverse_lunge(builder: GltfBuilder, joint_nodes: List[int]):
    return _setup_walking_lunge(builder, joint_nodes)


def _pose_reverse_lunge(u: float) -> FramePose:
    p = rep_phase(u)
    # Left foot stays anchored forward (z=+0.18); right leg steps rearward to z=-0.52 and drops knee
    pelvis_y = lerp(0.94, 0.53, p)
    pelvis_z = lerp(0.18, -0.08, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(2.0, 14.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.7, 0.0, 0.0),
    }
    r_z = lerp(0.18, -0.52, p)
    # Subtle rear heel clearance on step-back
    step_arc = math.sin(math.pi * min(1.0, p * 2.0)) * 0.05 if p < 0.5 else 0.0
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.18), pole_l=(-0.16, 0.50, 0.56),
        ankle_r=(0.15, 0.075 + step_arc, r_z), pole_r=(0.16, lerp(0.50, 0.18, p), lerp(0.52, -0.14, p)),
    )
    hy = pelvis_y - 0.12
    hz = pelvis_z + 0.04
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.27, hy, hz), pole_l=(-0.31, hy + 0.28, hz - 0.06),
        hand_r=(0.27, hy, hz), pole_r=(0.31, hy + 0.28, hz - 0.06),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.27, hy, hz), "db_r": (0.27, hy, hz)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 20. Resistance Band Squat (band_squat)
# ---------------------------------------------------------------------------

def _setup_band_squat(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    band_m, band_p = build_elastic_band_segment(radius=0.013, material=MAT_EQ_BAND)
    for m in plinth_m + band_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("SquatLoopBand", band_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    b_l = builder.add_node(GltfNodeSpec("band_l", mesh_index=b_mesh), is_root=True)
    b_r = builder.add_node(GltfNodeSpec("band_r", mesh_index=b_mesh), is_root=True)
    b_top = builder.add_node(GltfNodeSpec("band_top", mesh_index=b_mesh), is_root=True)
    return {"band_l": b_l, "band_r": b_r, "band_top": b_top}, [
        ("static", plinth_p, None),
        ("extra:band_l", band_p, None),
        ("extra:band_r", band_p, None),
        ("extra:band_top", band_p, None),
    ]


def _pose_band_squat(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(0.94, 0.50, p)
    pelvis_z = lerp(0.0, -0.20, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(3.0, 22.0, p)
    lean_rad = math.radians(lean)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.7, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.19, 0.075, 0.02), pole_l=(-0.27, lerp(0.50, 0.54, p), lerp(0.44, 0.60, p)),
        ankle_r=(0.19, 0.075, 0.02), pole_r=(0.27, lerp(0.50, 0.54, p), lerp(0.44, 0.60, p)),
    )
    # Hands hold band loop at front of shoulders
    sh_y = pelvis_y + 0.48 * math.cos(lean_rad)
    sh_z = pelvis_z + 0.48 * math.sin(lean_rad) + 0.09
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.21, sh_y, sh_z), pole_l=(-0.28, sh_y - 0.24, sh_z + 0.06),
        hand_r=(0.21, sh_y, sh_z), pole_r=(0.28, sh_y - 0.24, sh_z + 0.06),
    )
    # Loop band anchored underfoot at (±0.19, 0.04, 0.02) stretching dynamically up to shoulders
    et: Dict[str, Vec3] = {}
    er: Dict[str, Quat] = {}
    es: Dict[str, Vec3] = {}
    cs = lerp(0.86, 1.12, p)  # Stretched taut at top (p=0), relaxed slightly at bottom (p=1)
    _add_segment_to_pose("band_l", (-0.19, 0.04, 0.02), (-0.21, sh_y, sh_z), et, er, es, cross_scale=cs)
    _add_segment_to_pose("band_r", (0.19, 0.04, 0.02), (0.21, sh_y, sh_z), et, er, es, cross_scale=cs)
    _add_segment_to_pose("band_top", (-0.21, sh_y, sh_z), (0.21, sh_y, sh_z), et, er, es, cross_scale=cs)
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 21. Dumbbell Romanian Deadlift (db_romanian_deadlift)
# ---------------------------------------------------------------------------

def _setup_db_romanian_deadlift(builder: GltfBuilder, joint_nodes: List[int]):
    return _setup_walking_lunge(builder, joint_nodes)


def _pose_db_romanian_deadlift(u: float) -> FramePose:
    p = rep_phase(u)
    # Crisp posterior hip hinge with soft-knee lock and twin dumbbells gliding close along shins
    pelvis_y = lerp(0.94, 0.85, p)
    pelvis_z = lerp(0.0, -0.24, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    hinge = lerp(3.0, 62.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(hinge, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-hinge * 0.55, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.04), pole_l=(-0.16, 0.49, lerp(0.40, 0.30, p)),
        ankle_r=(0.15, 0.075, 0.04), pole_r=(0.16, 0.49, lerp(0.40, 0.30, p)),
    )
    # Dumbbells hang vertically beneath shoulders, staying tight against front of thighs/shins
    hinge_rad = math.radians(hinge)
    sh_y = pelvis_y + 0.50 * math.cos(hinge_rad)
    sh_z = pelvis_z + 0.50 * math.sin(hinge_rad)
    hand_y = max(0.32, sh_y - 0.54)
    hand_z = sh_z + 0.03
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.19, hand_y, hand_z), pole_l=(-0.25, (sh_y + hand_y) * 0.5, hand_z - 0.12),
        hand_r=(0.19, hand_y, hand_z), pole_r=(0.25, (sh_y + hand_y) * 0.5, hand_z - 0.12),
    )
    db_q = quat_from_euler_xyz(0.0, 14.0, 0.0)
    db_q_r = quat_from_euler_xyz(0.0, -14.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.19, hand_y, hand_z), "db_r": (0.19, hand_y, hand_z)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q_r},
    )


# ---------------------------------------------------------------------------
# 22. Single-Leg Dumbbell RDL (single_leg_db_rdl)
# ---------------------------------------------------------------------------

def _setup_single_leg_db_rdl(builder: GltfBuilder, joint_nodes: List[int]):
    return _setup_walking_lunge(builder, joint_nodes)


def _pose_single_leg_db_rdl(u: float) -> FramePose:
    p = rep_phase(u)
    # Left stance leg planted; torso and extended right leg pivot together as a single rigid seesaw
    pelvis_y = lerp(0.94, 0.87, p)
    pelvis_z = lerp(0.0, -0.08, p)
    pelvis_t = (-0.04, pelvis_y, pelvis_z)
    hinge = lerp(3.0, 68.0, p)
    hinge_rad = math.radians(hinge)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(hinge, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-hinge * 0.55, 0.0, 0.0),
    }
    # Extended right trail leg sweeps smoothly behind hip to near horizontal
    r_leg_len = 0.85
    r_ankle_y = pelvis_y - r_leg_len * math.cos(hinge_rad)
    r_ankle_z = pelvis_z - r_leg_len * math.sin(hinge_rad)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.09, 0.075, 0.02), pole_l=(-0.09, 0.49, lerp(0.40, 0.32, p)),
        ankle_r=(0.11, max(0.09, r_ankle_y), r_ankle_z),
        pole_r=(0.11, max(0.32, r_ankle_y + 0.14), r_ankle_z + 0.24),
    )
    sh_y = pelvis_y + 0.50 * math.cos(hinge_rad)
    sh_z = pelvis_z + 0.50 * math.sin(hinge_rad)
    hand_y = max(0.34, sh_y - 0.54)
    hand_z = sh_z + 0.02
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.22, hand_y, hand_z), pole_l=(-0.27, (sh_y + hand_y) * 0.5, hand_z - 0.10),
        hand_r=(0.14, hand_y, hand_z), pole_r=(0.20, (sh_y + hand_y) * 0.5, hand_z - 0.10),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.22, hand_y, hand_z), "db_r": (0.14, hand_y, hand_z)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 23. Lying Leg Curl (lying_leg_curl)
# ---------------------------------------------------------------------------

def _setup_lying_leg_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    mach_m, mach_p = build_lying_leg_curl_machine_frame()
    arm_m, arm_p = build_leg_curl_roller_arm()
    for m in plinth_m + mach_m + arm_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("LyingLegCurlFrame", mach_p)
    a_mesh = builder.add_mesh("LegCurlRollerArm", arm_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("machine_frame", mesh_index=m_mesh), is_root=True)
    arm_node = builder.add_node(GltfNodeSpec("roller_arm", mesh_index=a_mesh), is_root=True)
    return {"roller_arm": arm_node}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:roller_arm", arm_p, None),
    ]


def _pose_lying_leg_curl(u: float) -> FramePose:
    p = rep_phase(u)
    # Prone athlete facing +Z on leg curl bench; hips pressed firmly on bench (y=0.64, z=0.0)
    pelvis_t = (0.0, 0.645, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(90.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-6.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
    }
    # Knee pivot sits right at machine cam axis (y=0.56, z=-0.44)
    # Roller arm & ankles sweep from extended (10° above horizontal) to curled (115°)
    curl_deg = lerp(8.0, 112.0, p)
    curl_rad = math.radians(curl_deg)
    pivot_y = 0.56
    pivot_z = -0.44
    shin_len = 0.40
    ankle_y = pivot_y + shin_len * math.sin(curl_rad)
    ankle_z = pivot_z - shin_len * math.cos(curl_rad)

    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, ankle_y, ankle_z), pole_l=(-0.14, 0.34, -0.44),
        ankle_r=(0.14, ankle_y, ankle_z), pole_r=(0.14, 0.34, -0.44),
    )
    # Hands gripping front under-bench handles
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.25, 0.48, 0.66), pole_l=(-0.34, 0.56, 0.42),
        hand_r=(0.25, 0.48, 0.66), pole_r=(0.34, 0.56, 0.42),
    )
    # Roller arm local -Z sweeps upward around +X axis (+curl_deg moves -Z toward +Y)
    return FramePose(
        pelvis_t,
        rots,
        extra_node_translations={"roller_arm": (0.0, 0.52, -0.44)},
        extra_node_rotations={"roller_arm": quat_from_euler_xyz(curl_deg, 0.0, 0.0)},
    )


# ---------------------------------------------------------------------------
# 24. 45-Degree Glute-Ham Back Extension (back_extension_45)
# ---------------------------------------------------------------------------

def _setup_back_extension_45(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.14)
    bench_m, bench_p = build_hyperextension_bench_45()
    for m in plinth_m + bench_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("HyperextensionBench45", bench_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("hyper_bench", mesh_index=b_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", bench_p, None)]


def _pose_back_extension_45(u: float) -> FramePose:
    p = rep_phase(u)
    # Pelvis braced cleanly atop 45° split hip pad; legs locked straight along 45° diagonal to footplate
    pelvis_t = (0.0, 0.84, 0.14)
    # p=0: neutral aligned 45° extension (pelvis X=+45°); p=1: controlled hip-hinge flexion down (+108°)
    torso_pitch = lerp(45.0, 108.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(torso_pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(0.0, 8.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, 6.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-12.0, 0.0, 0.0),
    }
    # Ankles stay anchored cleanly against rear footplate & calf roller at (z=-0.42, y=0.22)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, 0.23, -0.41), pole_l=(-0.14, 0.48, -0.10),
        ankle_r=(0.13, 0.23, -0.41), pole_r=(0.14, 0.48, -0.10),
    )
    # Arms crossed cleanly over chest following torso angle
    tp_rad = math.radians(torso_pitch)
    chest_y = pelvis_t[1] + 0.36 * math.cos(tp_rad) - 0.12 * math.sin(tp_rad)
    chest_z = pelvis_t[2] + 0.36 * math.sin(tp_rad) + 0.12 * math.cos(tp_rad)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(0.08, chest_y, chest_z), pole_l=(-0.28, chest_y - 0.06, chest_z + 0.04),
        hand_r=(-0.08, chest_y, chest_z), pole_r=(0.28, chest_y - 0.06, chest_z + 0.04),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 25. Bodyweight Slider Hamstring Curl (slider_hamstring_curl)
# ---------------------------------------------------------------------------

def _setup_slider_hamstring_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    mat_m, mat_p = build_floor_exercise_mat()
    sl_m, sl_p = build_floor_slider_disc()
    for m in plinth_m + mat_m + sl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorExerciseMat", mat_p)
    sl_mesh = builder.add_mesh("FloorSliderDisc", sl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    sl_l = builder.add_node(GltfNodeSpec("slider_l", mesh_index=sl_mesh), is_root=True)
    sl_r = builder.add_node(GltfNodeSpec("slider_r", mesh_index=sl_mesh), is_root=True)
    return {"slider_l": sl_l, "slider_r": sl_r}, [
        ("static", plinth_p, None),
        ("static", mat_p, None),
        ("extra:slider_l", sl_p, None),
        ("extra:slider_r", sl_p, None),
    ]


def _pose_slider_hamstring_curl(u: float) -> FramePose:
    p = rep_phase(u)
    # Supine bridge with heels gliding smoothly on twin floor sliders:
    # p=0: legs extended forward on sliders (z=+0.84), hips hovering off mat (y=0.28)
    # p=1: heels curled back under knees (z=+0.44), hips elevated to full hamstring-bridge peak (y=0.42)
    shoulder_z = -0.46
    shoulder_y = 0.145
    torso_len = 0.48
    elev_deg = lerp(16.0, 34.0, p)
    elev_rad = math.radians(elev_deg)
    pelvis_y = shoulder_y + torso_len * math.sin(elev_rad)
    pelvis_z = shoulder_z + torso_len * math.cos(elev_rad)
    pelvis_t = (0.0, pelvis_y, pelvis_z)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-90.0 + elev_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(0.0, -3.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-2.0, -6.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-6.0, -14.0, p), 0.0, 0.0),
    }
    heel_z = lerp(0.84, 0.44, p)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, heel_z), pole_l=(-0.16, lerp(0.32, 0.66, p), lerp(0.46, 0.36, p)),
        ankle_r=(0.15, 0.075, heel_z), pole_r=(0.16, lerp(0.32, 0.66, p), lerp(0.46, 0.36, p)),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.29, 0.06, 0.08), pole_l=(-0.34, 0.09, -0.20),
        hand_r=(0.29, 0.06, 0.08), pole_r=(0.34, 0.09, -0.20),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"slider_l": (-0.15, 0.032, heel_z), "slider_r": (0.15, 0.032, heel_z)},
        extra_node_rotations={},
    )


# ---------------------------------------------------------------------------
# Master Registry of Exact 25 Stage D Recipes (Matches PENDING_STAGE_D 1-to-1)
# ---------------------------------------------------------------------------

STAGE_D_RECIPES: List[PilotExerciseRecipe] = [
    # Triceps (4)
    PilotExerciseRecipe(
        exercise_id="close_grip_push_up",
        display_name="Close-Grip (Diamond) Push-Up",
        glb_filename="close_grip_push_up.glb",
        thumbnail_filename="thumb_ex_close_grip_push_up.png",
        clip_name="CloseGripPushUp_Rep",
        duration_sec=2.6,
        major_group="Triceps",
        primary_materials={"triceps": "mat_muscle_primary_triceps"},
        secondary_materials={
            "chest": "mat_muscle_secondary_chest",
            "front_delts": "mat_muscle_secondary_front_delts",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.22,
        thumb_u=0.45,
        thumb_yaw=62.0,
        thumb_pitch=18.0,
        thumb_dist=2.35,
        thumb_target_y=0.30,
        setup_equipment=_setup_close_grip_push_up,
        pose_at=_pose_close_grip_push_up,
    ),
    PilotExerciseRecipe(
        exercise_id="db_skullcrusher",
        display_name="Dumbbell Lying Triceps Extension",
        glb_filename="db_skullcrusher.glb",
        thumbnail_filename="thumb_ex_db_skullcrusher.png",
        clip_name="DbSkullcrusher_Rep",
        duration_sec=2.8,
        major_group="Triceps",
        primary_materials={"triceps": "mat_muscle_primary_triceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        camera_target_y=-0.06,
        thumb_u=0.46,
        thumb_yaw=58.0,
        thumb_pitch=18.0,
        thumb_dist=2.35,
        thumb_target_y=0.64,
        setup_equipment=_setup_db_skullcrusher,
        pose_at=_pose_db_skullcrusher,
    ),
    PilotExerciseRecipe(
        exercise_id="band_triceps_pushdown",
        display_name="Resistance Band Triceps Pushdown",
        glb_filename="band_triceps_pushdown.glb",
        thumbnail_filename="thumb_ex_band_triceps_pushdown.png",
        clip_name="BandTricepsPushdown_Rep",
        duration_sec=2.6,
        major_group="Triceps",
        primary_materials={"triceps": "mat_muscle_primary_triceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        camera_target_y=0.04,
        thumb_u=0.48,
        thumb_yaw=68.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.98,
        setup_equipment=_setup_band_triceps_pushdown,
        pose_at=_pose_band_triceps_pushdown,
    ),
    PilotExerciseRecipe(
        exercise_id="bench_triceps_dip",
        display_name="Bench Triceps Dip",
        glb_filename="bench_triceps_dip.glb",
        thumbnail_filename="thumb_ex_bench_triceps_dip.png",
        clip_name="BenchTricepsDip_Rep",
        duration_sec=2.7,
        major_group="Triceps",
        primary_materials={"triceps": "mat_muscle_primary_triceps"},
        secondary_materials={
            "front_delts": "mat_muscle_secondary_front_delts",
            "chest": "mat_muscle_secondary_chest",
        },
        camera_target_y=-0.12,
        thumb_u=0.48,
        thumb_yaw=62.0,
        thumb_pitch=18.0,
        thumb_dist=2.35,
        thumb_target_y=0.46,
        setup_equipment=_setup_bench_triceps_dip,
        pose_at=_pose_bench_triceps_dip,
    ),
    # Glutes (8)
    PilotExerciseRecipe(
        exercise_id="bodyweight_glute_bridge",
        display_name="Bodyweight Glute Bridge",
        glb_filename="bodyweight_glute_bridge.glb",
        thumbnail_filename="thumb_ex_bodyweight_glute_bridge.png",
        clip_name="BodyweightGluteBridge_Rep",
        duration_sec=2.8,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.20,
        thumb_u=0.48,
        thumb_yaw=72.0,
        thumb_pitch=18.0,
        thumb_dist=2.25,
        thumb_target_y=0.34,
        setup_equipment=_setup_bodyweight_glute_bridge,
        pose_at=_pose_bodyweight_glute_bridge,
    ),
    PilotExerciseRecipe(
        exercise_id="single_leg_glute_bridge",
        display_name="Single-Leg Glute Bridge",
        glb_filename="single_leg_glute_bridge.glb",
        thumbnail_filename="thumb_ex_single_leg_glute_bridge.png",
        clip_name="SingleLegGluteBridge_Rep",
        duration_sec=2.9,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.14,
        thumb_u=0.48,
        thumb_yaw=66.0,
        thumb_pitch=18.0,
        thumb_dist=2.35,
        thumb_target_y=0.42,
        setup_equipment=_setup_single_leg_glute_bridge,
        pose_at=_pose_single_leg_glute_bridge,
    ),
    PilotExerciseRecipe(
        exercise_id="db_hip_thrust",
        display_name="Dumbbell Hip Thrust",
        glb_filename="db_hip_thrust.glb",
        thumbnail_filename="thumb_ex_db_hip_thrust.png",
        clip_name="DbHipThrust_Rep",
        duration_sec=3.0,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "quads": "mat_muscle_secondary_quads",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.12,
        thumb_u=0.48,
        thumb_yaw=68.0,
        thumb_pitch=16.0,
        thumb_dist=2.40,
        thumb_target_y=0.44,
        setup_equipment=_setup_db_hip_thrust,
        pose_at=_pose_db_hip_thrust,
    ),
    PilotExerciseRecipe(
        exercise_id="cable_glute_kickback",
        display_name="Cable Glute Kickback",
        glb_filename="cable_glute_kickback.glb",
        thumbnail_filename="thumb_ex_cable_glute_kickback.png",
        clip_name="CableGluteKickback_Rep",
        duration_sec=2.8,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.02,
        thumb_u=0.48,
        thumb_yaw=78.0,
        thumb_pitch=14.0,
        thumb_dist=2.75,
        thumb_target_y=0.92,
        setup_equipment=_setup_cable_glute_kickback,
        pose_at=_pose_cable_glute_kickback,
    ),
    PilotExerciseRecipe(
        exercise_id="band_glute_kickback",
        display_name="Resistance Band Glute Kickback",
        glb_filename="band_glute_kickback.glb",
        thumbnail_filename="thumb_ex_band_glute_kickback.png",
        clip_name="BandGluteKickback_Rep",
        duration_sec=2.7,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.02,
        thumb_u=0.48,
        thumb_yaw=76.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.92,
        setup_equipment=_setup_band_glute_kickback,
        pose_at=_pose_band_glute_kickback,
    ),
    PilotExerciseRecipe(
        exercise_id="band_lateral_walk",
        display_name="Resistance Band Lateral Monster Walk",
        glb_filename="band_lateral_walk.glb",
        thumbnail_filename="thumb_ex_band_lateral_walk.png",
        clip_name="BandLateralWalk_Cycle",
        duration_sec=3.0,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "quads": "mat_muscle_secondary_quads",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.02,
        thumb_u=0.25,
        thumb_yaw=22.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.84,
        setup_equipment=_setup_band_lateral_walk,
        pose_at=_pose_band_lateral_walk,
    ),
    PilotExerciseRecipe(
        exercise_id="machine_hip_abduction",
        display_name="Seated Machine Hip Abduction",
        glb_filename="machine_hip_abduction.glb",
        thumbnail_filename="thumb_ex_machine_hip_abduction.png",
        clip_name="MachineHipAbduction_Rep",
        duration_sec=2.8,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={"quads": "mat_muscle_secondary_quads"},
        camera_target_y=-0.04,
        thumb_u=0.48,
        thumb_yaw=28.0,
        thumb_pitch=20.0,
        thumb_dist=2.50,
        thumb_target_y=0.72,
        setup_equipment=_setup_machine_hip_abduction,
        pose_at=_pose_machine_hip_abduction,
    ),
    PilotExerciseRecipe(
        exercise_id="step_up_glute_bias",
        display_name="Glute-Biased Step-Up",
        glb_filename="step_up_glute_bias.glb",
        thumbnail_filename="thumb_ex_step_up_glute_bias.png",
        clip_name="StepUpGluteBias_Rep",
        duration_sec=3.0,
        major_group="Glutes",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "quads": "mat_muscle_secondary_quads",
            "hamstrings": "mat_muscle_secondary_hamstrings",
        },
        camera_target_y=0.06,
        thumb_u=0.38,
        thumb_yaw=62.0,
        thumb_pitch=14.0,
        thumb_dist=2.70,
        thumb_target_y=1.02,
        setup_equipment=_setup_step_up_glute_bias,
        pose_at=_pose_step_up_glute_bias,
    ),
    # Quads (8)
    PilotExerciseRecipe(
        exercise_id="bodyweight_squat",
        display_name="Bodyweight Squat",
        glb_filename="bodyweight_squat.glb",
        thumbnail_filename="thumb_ex_bodyweight_squat.png",
        clip_name="BodyweightSquat_Rep",
        duration_sec=2.8,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.02,
        thumb_u=0.48,
        thumb_yaw=54.0,
        thumb_pitch=14.0,
        thumb_dist=2.50,
        thumb_target_y=0.80,
        setup_equipment=_setup_bodyweight_squat,
        pose_at=_pose_bodyweight_squat,
    ),
    PilotExerciseRecipe(
        exercise_id="goblet_squat",
        display_name="Dumbbell Goblet Squat",
        glb_filename="goblet_squat.glb",
        thumbnail_filename="thumb_ex_goblet_squat.png",
        clip_name="GobletSquat_Rep",
        duration_sec=2.9,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "abs": "mat_muscle_secondary_abs",
            "upper_back": "mat_muscle_secondary_upper_back",
        },
        camera_target_y=-0.02,
        thumb_u=0.48,
        thumb_yaw=42.0,
        thumb_pitch=14.0,
        thumb_dist=2.50,
        thumb_target_y=0.80,
        setup_equipment=_setup_goblet_squat,
        pose_at=_pose_goblet_squat,
    ),
    PilotExerciseRecipe(
        exercise_id="barbell_back_squat",
        display_name="Barbell Back Squat",
        glb_filename="barbell_back_squat.glb",
        thumbnail_filename="thumb_ex_barbell_back_squat.png",
        clip_name="BarbellBackSquat_Rep",
        duration_sec=3.2,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "lower_back": "mat_muscle_secondary_lower_back",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.04,
        thumb_u=0.48,
        thumb_yaw=48.0,
        thumb_pitch=14.0,
        thumb_dist=2.85,
        thumb_target_y=0.92,
        setup_equipment=_setup_barbell_back_squat,
        pose_at=_pose_barbell_back_squat,
    ),
    PilotExerciseRecipe(
        exercise_id="barbell_front_squat",
        display_name="Barbell Front Squat",
        glb_filename="barbell_front_squat.glb",
        thumbnail_filename="thumb_ex_barbell_front_squat.png",
        clip_name="BarbellFrontSquat_Rep",
        duration_sec=3.2,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "upper_back": "mat_muscle_secondary_upper_back",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.04,
        thumb_u=0.48,
        thumb_yaw=46.0,
        thumb_pitch=14.0,
        thumb_dist=2.85,
        thumb_target_y=0.92,
        setup_equipment=_setup_barbell_front_squat,
        pose_at=_pose_barbell_front_squat,
    ),
    PilotExerciseRecipe(
        exercise_id="bulgarian_split_squat",
        display_name="Bulgarian Split Squat",
        glb_filename="bulgarian_split_squat.glb",
        thumbnail_filename="thumb_ex_bulgarian_split_squat.png",
        clip_name="BulgarianSplitSquat_Rep",
        duration_sec=3.0,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.02,
        thumb_u=0.48,
        thumb_yaw=66.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.80,
        setup_equipment=_setup_bulgarian_split_squat,
        pose_at=_pose_bulgarian_split_squat,
    ),
    PilotExerciseRecipe(
        exercise_id="walking_lunge",
        display_name="Dumbbell Walking Lunge",
        glb_filename="walking_lunge.glb",
        thumbnail_filename="thumb_ex_walking_lunge.png",
        clip_name="WalkingLunge_Alternating",
        duration_sec=3.6,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "calves": "mat_muscle_secondary_calves",
        },
        camera_target_y=-0.02,
        thumb_u=0.25,
        thumb_yaw=62.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.80,
        setup_equipment=_setup_walking_lunge,
        pose_at=_pose_walking_lunge,
    ),
    PilotExerciseRecipe(
        exercise_id="reverse_lunge",
        display_name="Reverse Lunge",
        glb_filename="reverse_lunge.glb",
        thumbnail_filename="thumb_ex_reverse_lunge.png",
        clip_name="ReverseLunge_Rep",
        duration_sec=2.9,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "hamstrings": "mat_muscle_secondary_hamstrings",
        },
        camera_target_y=-0.02,
        thumb_u=0.48,
        thumb_yaw=66.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.80,
        setup_equipment=_setup_reverse_lunge,
        pose_at=_pose_reverse_lunge,
    ),
    PilotExerciseRecipe(
        exercise_id="band_squat",
        display_name="Resistance Band Squat",
        glb_filename="band_squat.glb",
        thumbnail_filename="thumb_ex_band_squat.png",
        clip_name="BandSquat_Rep",
        duration_sec=2.9,
        major_group="Quads",
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.02,
        thumb_u=0.46,
        thumb_yaw=42.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.82,
        setup_equipment=_setup_band_squat,
        pose_at=_pose_band_squat,
    ),
    # Hamstrings (5)
    PilotExerciseRecipe(
        exercise_id="db_romanian_deadlift",
        display_name="Dumbbell Romanian Deadlift",
        glb_filename="db_romanian_deadlift.glb",
        thumbnail_filename="thumb_ex_db_romanian_deadlift.png",
        clip_name="DbRomanianDeadlift_Rep",
        duration_sec=3.0,
        major_group="Hamstrings",
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "upper_back": "mat_muscle_secondary_upper_back",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.0,
        thumb_u=0.48,
        thumb_yaw=66.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.84,
        setup_equipment=_setup_db_romanian_deadlift,
        pose_at=_pose_db_romanian_deadlift,
    ),
    PilotExerciseRecipe(
        exercise_id="single_leg_db_rdl",
        display_name="Single-Leg Dumbbell RDL",
        glb_filename="single_leg_db_rdl.glb",
        thumbnail_filename="thumb_ex_single_leg_db_rdl.png",
        clip_name="SingleLegDbRdl_Rep",
        duration_sec=3.2,
        major_group="Hamstrings",
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "calves": "mat_muscle_secondary_calves",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.0,
        thumb_u=0.48,
        thumb_yaw=72.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.82,
        setup_equipment=_setup_single_leg_db_rdl,
        pose_at=_pose_single_leg_db_rdl,
    ),
    PilotExerciseRecipe(
        exercise_id="lying_leg_curl",
        display_name="Lying Leg Curl",
        glb_filename="lying_leg_curl.glb",
        thumbnail_filename="thumb_ex_lying_leg_curl.png",
        clip_name="LyingLegCurl_Rep",
        duration_sec=2.8,
        major_group="Hamstrings",
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={"calves": "mat_muscle_secondary_calves"},
        camera_target_y=-0.06,
        thumb_u=0.48,
        thumb_yaw=72.0,
        thumb_pitch=16.0,
        thumb_dist=2.65,
        thumb_target_y=0.58,
        setup_equipment=_setup_lying_leg_curl,
        pose_at=_pose_lying_leg_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="back_extension_45",
        display_name="45-Deg Glute-Ham Back Extension",
        glb_filename="back_extension_45.glb",
        thumbnail_filename="thumb_ex_back_extension_45.png",
        clip_name="BackExtension45_Rep",
        duration_sec=3.0,
        major_group="Hamstrings",
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "lower_back": "mat_muscle_secondary_lower_back",
        },
        camera_target_y=-0.02,
        thumb_u=0.42,
        thumb_yaw=72.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.72,
        setup_equipment=_setup_back_extension_45,
        pose_at=_pose_back_extension_45,
    ),
    PilotExerciseRecipe(
        exercise_id="slider_hamstring_curl",
        display_name="Bodyweight Slider Hamstring Curl",
        glb_filename="slider_hamstring_curl.glb",
        thumbnail_filename="thumb_ex_slider_hamstring_curl.png",
        clip_name="SliderHamstringCurl_Rep",
        duration_sec=3.0,
        major_group="Hamstrings",
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.20,
        thumb_u=0.48,
        thumb_yaw=70.0,
        thumb_pitch=18.0,
        thumb_dist=2.45,
        thumb_target_y=0.34,
        setup_equipment=_setup_slider_hamstring_curl,
        pose_at=_pose_slider_hamstring_curl,
    ),
]
