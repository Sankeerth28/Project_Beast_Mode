"""
Phase 5.8 Stage E — Final 21 Original 3D Exercise Recipes (Expanding Coverage from 75/96 to 96/96).

Defines unique, biomechanically grounded pose and equipment recipes for the exact 21 exercises
assigned to `PENDING_STAGE_E` in `exercise_3d_manifest.json`:
   Calves (2):
     1. single_leg_bw_calf_raise    2. db_standing_calf_raise
   Core (6):
     3. forearm_plank (ISOMETRIC_STATIC_HOLD)
     4. side_plank    (ISOMETRIC_STATIC_HOLD)
     5. dead_bug      (ALTERNATING)
     6. bird_dog      (ALTERNATING)
     7. pallof_press
     8. hanging_knee_raise
   Full Body (5):
     9. conventional_deadlift      10. trap_bar_deadlift
    11. kettlebell_db_swing        12. db_thruster
    13. farmer_carry (LOCOMOTION)
   Mobility (4):
    14. thoracic_open_book         15. worlds_greatest_stretch
    16. cat_cow_mobility           17. hip_90_90_switches
   Conditioning (4):
    18. incline_treadmill_walk     19. jump_rope_conditioning
    20. mountain_climber_controlled 21. rowing_ergometer_intervals

Isometric holds (`forearm_plank`, `side_plank`) use subtle physiological breathing & core-brace
micro-stabilization (<= 3° excursion) rather than artificial rep bobbing.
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
    build_band_anchor_post,
    build_cable_d_handle,
    build_calf_raise_step,
    build_elastic_band_segment,
    build_floor_exercise_mat,
    build_hex_dumbbell,
    build_incline_treadmill,
    build_jump_rope_handle,
    build_kettlebell,
    build_olympic_barbell,
    build_pull_up_rig,
    build_rowing_ergometer_frame,
    build_rowing_handle_bar,
    build_rowing_sliding_seat,
    build_single_cable_tower,
    build_studio_plinth,
    build_trap_bar,
    build_treadmill_belt_marker,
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


def _sub_rep(u: float, start: float, end: float) -> float:
    if u <= start or u >= end:
        return 0.0
    t = (u - start) / (end - start)
    return 0.5 - 0.5 * math.cos(2.0 * math.pi * t)


# ---------------------------------------------------------------------------
# 1. Single-Leg Bodyweight Calf Raise (single_leg_bw_calf_raise)
# ---------------------------------------------------------------------------

def _setup_single_leg_bw_calf_raise(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    step_m, step_p = build_calf_raise_step(z_center=0.04, top_y=0.14)
    post_m, post_p = build_band_anchor_post(z_pos=0.60, ring_y=1.18)
    for m in plinth_m + step_m + post_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    s_mesh = builder.add_mesh("CalfRaiseStep", step_p)
    r_mesh = builder.add_mesh("BalancePost", post_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("calf_step", mesh_index=s_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("balance_post", mesh_index=r_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", step_p, None), ("static", post_p, None)]


def _pose_single_leg_bw_calf_raise(u: float) -> FramePose:
    p = rep_phase(u)
    # Full dorsiflexion drop below step edge (-0.04m) to peak plantarflexion rise (+0.11m)
    lift = lerp(-0.035, 0.105, p)
    pelvis_y = 1.06 + lift
    pelvis_t = (-0.04, pelvis_y, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["foot_l"]: quat_from_euler_xyz(lerp(-22.0, 38.0, p), 0.0, 0.0),
        J["foot_r"]: quat_from_euler_xyz(24.0, 0.0, 0.0),
    }
    # Left ball of foot on step edge; right foot tucked neatly behind left ankle
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.09, 0.195 + lift, -0.02), pole_l=(-0.09, 0.62 + lift, 0.36),
        ankle_r=(0.12, 0.36 + lift, -0.22), pole_r=(0.13, 0.62 + lift, 0.24),
    )
    # Right hand lightly resting on forward support post; left arm relaxed at hip
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.27, pelvis_y - 0.08, 0.04), pole_l=(-0.31, pelvis_y + 0.16, -0.08),
        hand_r=(0.06, 1.24, 0.52), pole_r=(0.24, 1.20, 0.16),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 2. Dumbbell Standing Calf Raise (db_standing_calf_raise)
# ---------------------------------------------------------------------------

def _setup_db_standing_calf_raise(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    step_m, step_p = build_calf_raise_step(z_center=0.04, top_y=0.14)
    db_m, db_p = build_hex_dumbbell(radius=0.068, width=0.28)
    for m in plinth_m + step_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    s_mesh = builder.add_mesh("CalfRaiseStep", step_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("calf_step", mesh_index=s_mesh), is_root=True)
    db_l = builder.add_node(GltfNodeSpec("db_l", mesh_index=db_mesh), is_root=True)
    db_r = builder.add_node(GltfNodeSpec("db_r", mesh_index=db_mesh), is_root=True)
    return {"db_l": db_l, "db_r": db_r}, [
        ("static", plinth_p, None),
        ("static", step_p, None),
        ("extra:db_l", db_p, None),
        ("extra:db_r", db_p, None),
    ]


def _pose_db_standing_calf_raise(u: float) -> FramePose:
    p = rep_phase(u)
    lift = lerp(-0.035, 0.105, p)
    pelvis_y = 1.06 + lift
    pelvis_t = (0.0, pelvis_y, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["foot_l"]: quat_from_euler_xyz(lerp(-22.0, 38.0, p), 0.0, 0.0),
        J["foot_r"]: quat_from_euler_xyz(lerp(-22.0, 38.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, 0.195 + lift, -0.02), pole_l=(-0.14, 0.62 + lift, 0.36),
        ankle_r=(0.13, 0.195 + lift, -0.02), pole_r=(0.14, 0.62 + lift, 0.36),
    )
    hy = pelvis_y - 0.14
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.27, hy, 0.02), pole_l=(-0.30, hy + 0.28, -0.06),
        hand_r=(0.27, hy, 0.02), pole_r=(0.30, hy + 0.28, -0.06),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.27, hy, 0.02), "db_r": (0.27, hy, 0.02)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 3. Forearm Plank — TRUE ISOMETRIC STATIC HOLD (forearm_plank)
# ---------------------------------------------------------------------------

def _setup_floor_mat_scene(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    mat_m, mat_p = build_floor_exercise_mat()
    for m in plinth_m + mat_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorExerciseMat", mat_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", mat_p, None)]


def _pose_forearm_plank(u: float) -> FramePose:
    # True static isometric hold: straight neutral head-to-heel alignment,
    # subtle physiological diaphragmatic breath micro-motion (<= 2° excursion, NO rep bobbing!)
    breath = 0.5 - 0.5 * math.cos(2.0 * math.pi * u)
    pelvis_y = 0.345 + 0.004 * breath
    pelvis_t = (0.0, pelvis_y, -0.02)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(86.0 + 0.5 * breath, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0 - 0.5 * breath, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(1.5 + 1.0 * breath, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
        J["foot_l"]: quat_from_euler_xyz(-12.0, 0.0, 0.0),
        J["foot_r"]: quat_from_euler_xyz(-12.0, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.09, -0.84), pole_l=(-0.12, 0.28, -0.44),
        ankle_r=(0.12, 0.09, -0.84), pole_r=(0.12, 0.28, -0.44),
    )
    # Elbows directly under shoulders on mat (y=0.075, z=+0.44), forearms parallel forward to hands (z=+0.70)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.14, 0.06, 0.70), pole_l=(-0.19, 0.05, 0.38),
        hand_r=(0.14, 0.06, 0.70), pole_r=(0.19, 0.05, 0.38),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 4. Side Plank — TRUE ISOMETRIC STATIC HOLD (side_plank)
# ---------------------------------------------------------------------------

def _pose_side_plank(u: float) -> FramePose:
    # True static isometric hold on left forearm & lateral left foot edge, right arm extended skyward
    breath = 0.5 - 0.5 * math.cos(2.0 * math.pi * u)
    pelvis_y = 0.405 + 0.004 * breath
    pelvis_t = (0.0, pelvis_y, -0.02)

    # Rotate body laterally (roll +76° so left side faces floor and torso forms crisp diagonal line)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(0.0, 0.0, 76.0 - 0.6 * breath),
        J["spine_lower"]: quat_from_euler_xyz(0.0, 0.0, 1.0 + 0.4 * breath),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, 1.0 + 0.6 * breath),
        J["neck"]: quat_from_euler_xyz(0.0, 0.0, -4.0),
    }
    # Stacked feet anchored to the right (+X = +0.76m, y=0.09)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(0.76, 0.085, -0.01), pole_l=(0.38, 0.24, 0.22),
        ankle_r=(0.74, 0.165, 0.02), pole_r=(0.38, 0.30, 0.22),
    )
    # Left forearm supporting weight on mat under shoulder (-0.46, 0.06); right arm straight vertical up
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.44, 0.06, 0.28), pole_l=(-0.50, 0.06, -0.10),
        hand_r=(-0.44, 1.18 + 0.006 * breath, 0.0), pole_r=(-0.44, 0.90, -0.14),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 5. Dead Bug — ALTERNATING CONTRALATERAL (dead_bug)
# ---------------------------------------------------------------------------

def _pose_dead_bug(u: float) -> FramePose:
    # Supine neutral spine on mat:
    # First half (0..0.5): right arm overhead + left leg extends low
    # Second half (0.5..1.0): left arm overhead + right leg extends low
    phase_a = _sub_rep(u, 0.0, 0.5)
    phase_b = _sub_rep(u, 0.5, 1.0)

    pelvis_t = (0.0, 0.15, 0.02)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-90.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(10.0, 0.0, 0.0),
    }

    # Neutral tabletop legs: knee over hip (z=+0.06, y=0.52), shins horizontal (ankle z=+0.44, y=0.50)
    # Extended leg straightens low above floor (ankle z=+0.84, y=0.16)
    l_ankle = lerp3((-0.14, 0.50, 0.44), (-0.14, 0.16, 0.84), phase_a)
    l_pole = lerp3((-0.15, 0.62, 0.06), (-0.15, 0.34, 0.46), phase_a)
    r_ankle = lerp3((0.14, 0.50, 0.44), (0.14, 0.16, 0.84), phase_b)
    r_pole = lerp3((0.15, 0.62, 0.06), (0.15, 0.34, 0.46), phase_b)
    _solve_both_legs(pelvis_t, rots, l_ankle, l_pole, r_ankle, r_pole)

    # Arms start vertical over shoulders (z=-0.42, y=0.72), reach smoothly overhead (z=-0.94, y=0.16)
    l_hand = lerp3((-0.19, 0.72, -0.42), (-0.19, 0.16, -0.94), phase_b)
    r_hand = lerp3((0.19, 0.72, -0.42), (0.19, 0.16, -0.94), phase_a)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=l_hand, pole_l=(-0.22, 0.48, -0.58),
        hand_r=r_hand, pole_r=(0.22, 0.48, -0.58),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 6. Bird Dog — ALTERNATING CONTRALATERAL (bird_dog)
# ---------------------------------------------------------------------------

def _pose_bird_dog(u: float) -> FramePose:
    # Quadruped tabletop on hands & knees:
    # First half (0..0.5): right arm reaches forward + left leg extends straight back
    # Second half (0.5..1.0): left arm reaches forward + right leg extends straight back
    phase_a = _sub_rep(u, 0.0, 0.5)
    phase_b = _sub_rep(u, 0.5, 1.0)

    pelvis_t = (0.0, 0.50, -0.18)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(88.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-24.0, 0.0, 0.0),
    }
    # Quadruped grounded ankle rests behind knee at (z=-0.52, y=0.07); extended leg reaches (z=-0.98, y=0.52)
    l_ankle = lerp3((-0.14, 0.075, -0.54), (-0.14, 0.52, -0.98), phase_a)
    l_pole = lerp3((-0.14, 0.05, -0.18), (-0.14, 0.44, -0.60), phase_a)
    r_ankle = lerp3((0.14, 0.075, -0.54), (0.14, 0.52, -0.98), phase_b)
    r_pole = lerp3((0.14, 0.05, -0.18), (0.14, 0.44, -0.60), phase_b)
    _solve_both_legs(pelvis_t, rots, l_ankle, l_pole, r_ankle, r_pole)

    # Grounded hand at (z=+0.34, y=0.055); reaching arm extends straight forward (z=+0.86, y=0.54)
    l_hand = lerp3((-0.18, 0.055, 0.34), (-0.18, 0.54, 0.86), phase_b)
    r_hand = lerp3((0.18, 0.055, 0.34), (0.18, 0.54, 0.86), phase_a)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=l_hand, pole_l=(-0.22, 0.30, 0.24),
        hand_r=r_hand, pole_r=(0.22, 0.30, 0.24),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 7. Anti-Rotation Pallof Press (pallof_press)
# ---------------------------------------------------------------------------

def _setup_pallof_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.14)
    tower_m, tower_p = build_single_cable_tower(x_offset=-0.88, z_offset=0.14, pulley_y=1.18)
    handle_m, handle_p = build_cable_d_handle()
    cable_m, cable_p = build_elastic_band_segment(radius=0.006, material=MAT_EQ_CABLE)
    for m in plinth_m + tower_m + handle_m + cable_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("CableTower", tower_p)
    h_mesh = builder.add_mesh("CableHandle", handle_p)
    c_mesh = builder.add_mesh("CableLine", cable_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    h_node = builder.add_node(GltfNodeSpec("d_handle", mesh_index=h_mesh), is_root=True)
    c_node = builder.add_node(GltfNodeSpec("cable_line", mesh_index=c_mesh), is_root=True)
    return {"d_handle": h_node, "cable_line": c_node}, [
        ("static", plinth_p, None),
        ("static", tower_p, None),
        ("extra:d_handle", handle_p, None),
        ("extra:cable_line", cable_p, None),
    ]


def _pose_pallof_press(u: float) -> FramePose:
    p = rep_phase(u)
    # Athletic half-kneeling/athletic-stance perpendicular to lateral cable pull: torso stays rock-solid square!
    pelvis_t = (0.10, 0.88, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.10, 0.075, 0.02), pole_l=(-0.12, 0.48, 0.40),
        ankle_r=(0.30, 0.075, 0.02), pole_r=(0.32, 0.48, 0.40),
    )
    # Both hands clasped together pressing handle straight forward from sternum (z=0.22) to full arm extension (z=0.62)
    hz = lerp(0.22, 0.62, p)
    hy = 1.18
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(0.06, hy, hz), pole_l=(-0.18, hy - 0.08, hz - 0.22),
        hand_r=(0.14, hy, hz), pole_r=(0.38, hy - 0.08, hz - 0.22),
    )
    handle_pos = (0.10, hy, hz)
    pulley = (-0.73, 1.18, 0.14)
    et: Dict[str, Vec3] = {"d_handle": handle_pos}
    er: Dict[str, Quat] = {"d_handle": quat_from_euler_xyz(0.0, 90.0, 0.0)}
    es: Dict[str, Vec3] = {"d_handle": (1.0, 1.0, 1.0)}
    _add_segment_to_pose("cable_line", pulley, handle_pos, et, er, es, cross_scale=1.0)
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 8. Hanging Knee Raise (hanging_knee_raise)
# ---------------------------------------------------------------------------

def _setup_hanging_knee_raise(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    rig_m, rig_p = build_pull_up_rig(bar_y=2.24)
    for m in plinth_m + rig_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    r_mesh = builder.add_mesh("PullUpRig", rig_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("pull_up_rig", mesh_index=r_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", rig_p, None)]


def _pose_hanging_knee_raise(u: float) -> FramePose:
    p = rep_phase(u)
    # Dead hang beneath overhead pull-up bar (y=2.24, z=0.04); pelvis curls posteriorly as knees tuck above hips
    pelvis_y = lerp(1.16, 1.19, p)
    pelvis_z = lerp(0.04, 0.00, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(0.0, -34.0, p), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(0.0, 16.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, 14.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
    }
    # Hands remain firmly locked onto overhead pull-up bar
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.28, 2.24, 0.04), pole_l=(-0.34, 1.94, 0.16),
        hand_r=(0.28, 2.24, 0.04), pole_r=(0.34, 1.94, 0.16),
    )
    # Knees tuck cleanly upward toward chest with flexed shins
    ankle_y = lerp(0.32, 0.96, p)
    ankle_z = lerp(0.02, 0.34, p)
    knee_y = lerp(0.74, 1.36, p)
    knee_z = lerp(0.24, 0.62, p)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, ankle_y, ankle_z), pole_l=(-0.14, knee_y, knee_z),
        ankle_r=(0.12, ankle_y, ankle_z), pole_r=(0.14, knee_y, knee_z),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 9. Conventional Barbell Deadlift (conventional_deadlift)
# ---------------------------------------------------------------------------

def _setup_conventional_deadlift(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    bar_m, bar_p = build_olympic_barbell()
    for m in plinth_m + bar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("OlympicBarbell", bar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    bar_node = builder.add_node(GltfNodeSpec("deadlift_bar", mesh_index=b_mesh), is_root=True)
    return {"deadlift_bar": bar_node}, [
        ("static", plinth_p, None),
        ("extra:deadlift_bar", bar_p, None),
    ]


def _pose_conventional_deadlift(u: float) -> FramePose:
    # Distinct from RDL: starts from floor plate height (bar_y=0.225m, deeper knee flexion & hip wedge)
    # and drives vertically to full standing lockout (bar_y=0.77m)
    p = rep_phase(u)  # 0 = floor setup, 1 = standing lockout
    pelvis_y = lerp(0.68, 0.94, p)
    pelvis_z = lerp(-0.28, 0.0, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    pitch = lerp(56.0, 2.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-pitch * 0.55, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.075, 0.04), pole_l=(-0.15, 0.48, lerp(0.42, 0.36, p)),
        ankle_r=(0.14, 0.075, 0.04), pole_r=(0.15, 0.48, lerp(0.42, 0.36, p)),
    )
    bar_y = lerp(0.24, 0.77, p)
    bar_z = lerp(0.14, 0.14, p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.29, bar_y, bar_z), pole_l=(-0.32, bar_y + 0.28, bar_z - 0.10),
        hand_r=(0.29, bar_y, bar_z), pole_r=(0.32, bar_y + 0.28, bar_z - 0.10),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"deadlift_bar": (0.0, bar_y, bar_z)},
        extra_node_rotations={"deadlift_bar": (0.0, 0.0, 0.0, 1.0)},
    )


# ---------------------------------------------------------------------------
# 10. Trap Bar (Hex) Deadlift (trap_bar_deadlift)
# ---------------------------------------------------------------------------

def _setup_trap_bar_deadlift(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    tb_m, tb_p = build_trap_bar()
    for m in plinth_m + tb_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    tb_mesh = builder.add_mesh("TrapBar", tb_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    tb_node = builder.add_node(GltfNodeSpec("trap_bar", mesh_index=tb_mesh), is_root=True)
    return {"trap_bar": tb_node}, [
        ("static", plinth_p, None),
        ("extra:trap_bar", tb_p, None),
    ]


def _pose_trap_bar_deadlift(u: float) -> FramePose:
    # Standing centered INSIDE hexagonal trap bar with neutral side handles (more upright torso & quad drive)
    p = rep_phase(u)  # 0 = bottom setup, 1 = standing lockout
    pelvis_y = lerp(0.62, 0.94, p)
    pelvis_z = lerp(-0.18, 0.0, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    pitch = lerp(34.0, 2.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-pitch * 0.6, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.16, 0.075, 0.0), pole_l=(-0.19, 0.48, lerp(0.46, 0.36, p)),
        ankle_r=(0.16, 0.075, 0.0), pole_r=(0.19, 0.48, lerp(0.46, 0.36, p)),
    )
    bar_center_y = lerp(0.24, 0.72, p)
    handle_y = bar_center_y + 0.055
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.31, handle_y, 0.0), pole_l=(-0.35, handle_y + 0.28, -0.08),
        hand_r=(0.31, handle_y, 0.0), pole_r=(0.35, handle_y + 0.28, -0.08),
    )
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"trap_bar": (0.0, bar_center_y, 0.0)},
        extra_node_rotations={"trap_bar": (0.0, 0.0, 0.0, 1.0)},
    )


# ---------------------------------------------------------------------------
# 11. Kettlebell / Dumbbell Hinge Swing (kettlebell_db_swing)
# ---------------------------------------------------------------------------

def _setup_kettlebell_db_swing(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    kb_m, kb_p = build_kettlebell()
    for m in plinth_m + kb_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    kb_mesh = builder.add_mesh("Kettlebell", kb_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    kb_node = builder.add_node(GltfNodeSpec("kettlebell", mesh_index=kb_mesh), is_root=True)
    return {"kettlebell": kb_node}, [
        ("static", plinth_p, None),
        ("extra:kettlebell", kb_p, None),
    ]


def _pose_kettlebell_db_swing(u: float) -> FramePose:
    # Explosive hip hinge hike (p=0) -> crisp standing glute snap floating kettlebell to chest height (p=1)
    p = rep_phase(u)
    pelvis_y = lerp(0.82, 0.94, p)
    pelvis_z = lerp(-0.24, 0.02, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    pitch = lerp(52.0, 0.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-pitch * 0.5, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.21, 0.075, 0.02), pole_l=(-0.23, 0.49, lerp(0.36, 0.38, p)),
        ankle_r=(0.21, 0.075, 0.02), pole_r=(0.23, 0.49, lerp(0.36, 0.38, p)),
    )
    # Straight-arm pendulum arc from between upper thighs (-0.10z, 0.56y) to chest height (+0.62z, 1.24y)
    swing_deg = lerp(-24.0, 82.0, p)
    swing_rad = math.radians(swing_deg)
    sh_y = pelvis_y + 0.48 * math.cos(math.radians(pitch))
    sh_z = pelvis_z + 0.48 * math.sin(math.radians(pitch))
    arm_len = 0.58
    kb_y = sh_y - arm_len * math.cos(swing_rad)
    kb_z = sh_z + arm_len * math.sin(swing_rad)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.06, kb_y, kb_z), pole_l=(-0.14, (sh_y + kb_y) * 0.5 - 0.04, (sh_z + kb_z) * 0.5),
        hand_r=(0.06, kb_y, kb_z), pole_r=(0.14, (sh_y + kb_y) * 0.5 - 0.04, (sh_z + kb_z) * 0.5),
    )
    # Kettlebell body aligns outward along pendulum vector
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"kettlebell": (0.0, kb_y, kb_z)},
        extra_node_rotations={"kettlebell": quat_from_euler_xyz(-swing_deg, 0.0, 0.0)},
    )


# ---------------------------------------------------------------------------
# 12. Dumbbell Squat-to-Press Thruster (db_thruster)
# ---------------------------------------------------------------------------

def _setup_db_thruster(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.14)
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


def _pose_db_thruster(u: float) -> FramePose:
    # 2-phase compound cycle:
    # u ∈ [0..0.45]: front-rack squat descent -> deep bottom
    # u ∈ [0.45..0.75]: explosive stand + seamless overhead press lockout
    # u ∈ [0.75..1.0]: controlled return to front-rack standing
    squat_p = _sub_rep(u, 0.0, 0.55)
    press_p = _sub_rep(u, 0.45, 1.0)

    pelvis_y = lerp(0.94, 0.51, squat_p)
    pelvis_z = lerp(0.0, -0.18, squat_p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    lean = lerp(2.0, 18.0, squat_p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0 * squat_p, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(1.0 * squat_p, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.65, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.075, 0.02), pole_l=(-0.25, lerp(0.50, 0.54, squat_p), lerp(0.42, 0.58, squat_p)),
        ankle_r=(0.18, 0.075, 0.02), pole_r=(0.25, lerp(0.50, 0.54, squat_p), lerp(0.42, 0.58, squat_p)),
    )
    # Dumbbells stay cleanly front-racked in front of shoulders during squat, then press smoothly overhead (y=1.96)
    sh_y = pelvis_y + 0.46 * math.cos(math.radians(lean))
    sh_z = pelvis_z + 0.46 * math.sin(math.radians(lean))
    rack_y = sh_y + 0.03
    rack_z = sh_z + 0.22
    hy = lerp(rack_y, 1.96, press_p)
    hz = lerp(rack_z, 0.04, press_p)
    hx = lerp(0.24, 0.21, press_p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-hx, hy, hz), pole_l=(-0.26, lerp(rack_y - 0.24, 1.62, press_p), lerp(rack_z + 0.24, 0.14, press_p)),
        hand_r=(hx, hy, hz), pole_r=(0.26, lerp(rack_y - 0.24, 1.62, press_p), lerp(rack_z + 0.24, 0.14, press_p)),
    )
    db_q = quat_from_euler_xyz(0.0, lerp(72.0, 15.0, press_p), 0.0)
    db_q_r = quat_from_euler_xyz(0.0, lerp(-72.0, -15.0, press_p), 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-hx, hy, hz), "db_r": (hx, hy, hz)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q_r},
    )


# ---------------------------------------------------------------------------
# 13. Dumbbell Farmer's Carry — LOCOMOTION GAIT (farmer_carry)
# ---------------------------------------------------------------------------

def _pose_farmer_carry(u: float) -> FramePose:
    # Tall braced athletic loaded march cycle (centered on plinth, zero foot-skating/teleporting)
    theta = 2.0 * math.pi * u
    stride = 0.24
    # Smooth vertical gait bob (2 beats per full L+R cycle)
    bob = 0.022 * abs(math.sin(theta))
    pelvis_y = 0.92 + bob
    pelvis_t = (0.0, pelvis_y, 0.0)
    sway_roll = 1.6 * math.sin(theta)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(3.0, 3.0 * math.sin(theta), sway_roll),
        J["spine_lower"]: quat_from_euler_xyz(1.0, -2.0 * math.sin(theta), -sway_roll * 0.6),
        J["spine_upper"]: quat_from_euler_xyz(1.0, -2.0 * math.sin(theta), -sway_roll * 0.4),
    }
    l_z = stride * math.sin(theta)
    r_z = -stride * math.sin(theta)
    # Lift swing foot cleanly off ground only when moving forward (cos > 0 for left, cos < 0 for right)
    l_y = 0.075 + 0.065 * max(0.0, math.cos(theta))
    r_y = 0.075 + 0.065 * max(0.0, -math.cos(theta))
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, l_y, l_z), pole_l=(-0.15, 0.50 + l_y * 0.5, l_z + 0.36),
        ankle_r=(0.14, r_y, r_z), pole_r=(0.15, 0.50 + r_y * 0.5, r_z + 0.36),
    )
    # Heavy dumbbells carried steady at sides with minimal swing
    hy = pelvis_y - 0.14
    l_hz = -0.04 * math.sin(theta)
    r_hz = 0.04 * math.sin(theta)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.29, hy, l_hz), pole_l=(-0.33, hy + 0.28, l_hz - 0.05),
        hand_r=(0.29, hy, r_hz), pole_r=(0.33, hy + 0.28, r_hz - 0.05),
    )
    db_q = quat_from_euler_xyz(0.0, 90.0, 0.0)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"db_l": (-0.29, hy, l_hz), "db_r": (0.29, hy, r_hz)},
        extra_node_rotations={"db_l": db_q, "db_r": db_q},
    )


# ---------------------------------------------------------------------------
# 14. Thoracic Open-Book Rotation — MOBILITY FLOW (thoracic_open_book)
# ---------------------------------------------------------------------------

def _pose_thoracic_open_book(u: float) -> FramePose:
    p = rep_phase(u)
    # Side-lying on left hip with knees stacked forward (+Z=+0.34) for lumbar stability;
    # upper thoracic spine & right arm sweep open 150° across chest to opposite floor side
    pelvis_t = (0.0, 0.16, -0.06)
    open_deg = lerp(0.0, 82.0, p)
    rots: Dict[int, Quat] = {
        # Side-lying on left side facing +Z
        J["pelvis"]: quat_from_euler_xyz(-90.0, 0.0, 78.0),
        J["spine_lower"]: quat_from_euler_xyz(0.0, -open_deg * 0.35, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, -open_deg * 0.65, 0.0),
        J["neck"]: quat_from_euler_xyz(0.0, -open_deg * 0.45, 0.0),
    }
    # Stacked knees stay firmly anchored on floor forward-left (z=+0.36, x=-0.20)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.26, 0.08, 0.16), pole_l=(-0.34, 0.10, 0.44),
        ankle_r=(-0.24, 0.17, 0.16), pole_r=(-0.32, 0.20, 0.44),
    )
    # Bottom (left) arm extended straight forward on floor (-0.52, 0.07, -0.36)
    # Top (right) arm sweeps wide arc from stacked atop left hand -> sky -> open opposite side (+0.52)
    arc_rad = math.radians(lerp(5.0, 165.0, p))
    r_hand_x = -0.52 * math.cos(arc_rad)
    r_hand_y = 0.14 + 0.56 * math.sin(arc_rad)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.50, 0.08, -0.36), pole_l=(-0.26, 0.08, -0.34),
        hand_r=(r_hand_x, r_hand_y, -0.36), pole_r=(r_hand_x * 0.5, r_hand_y + 0.08, -0.44),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 15. World's Greatest Mobility Flow (worlds_greatest_stretch)
# ---------------------------------------------------------------------------

def _pose_worlds_greatest_stretch(u: float) -> FramePose:
    # Deep runner's lunge (left foot planted forward, right leg extended long behind);
    # right hand grounded inside left foot; left elbow drops to instep (p=0) then opens skyward in thoracic twist (p=1)
    p = rep_phase(u)
    pelvis_t = (0.0, 0.40, -0.06)
    twist = lerp(-12.0, 62.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(58.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(8.0, twist * 0.35, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(6.0, twist * 0.65, 0.0),
        J["neck"]: quat_from_euler_xyz(-24.0, twist * 0.4, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.075, 0.44), pole_l=(-0.22, 0.48, 0.52),
        ankle_r=(0.14, 0.085, -0.82), pole_r=(0.14, 0.28, -0.42),
    )
    # Right hand stays planted on floor mat; left arm reaches from instep low (y=0.14) to skyward open reach (y=1.16)
    l_hand = lerp3((-0.14, 0.14, 0.42), (-0.42, 1.16, 0.30), p)
    l_pole = lerp3((-0.24, 0.16, 0.24), (-0.36, 0.86, 0.22), p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=l_hand, pole_l=l_pole,
        hand_r=(0.12, 0.06, 0.42), pole_r=(0.24, 0.34, 0.34),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 16. Cat-Cow Spinal Mobility (cat_cow_mobility)
# ---------------------------------------------------------------------------

def _pose_cat_cow_mobility(u: float) -> FramePose:
    # Quadruped straight arms & knees stay anchored; spine cycles smoothly between Cow arch (p=0) and Cat dome (p=1)
    p = rep_phase(u)
    pelvis_y = lerp(0.51, 0.55, p)
    pelvis_t = (0.0, pelvis_y, -0.18)
    rots: Dict[int, Quat] = {
        # Cow (p=0): anterior tilt (+106° drops lumbar gently) -> thoracic extends up (-18°, -18° -> net 70°) + upward gaze
        # Cat (p=1): posterior tilt (+68° lifts lumbar upward) -> thoracic domes over (+22°, +20° -> net 110°) + chin tuck
        J["pelvis"]: quat_from_euler_xyz(lerp(106.0, 68.0, p), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(-18.0, 22.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-18.0, 20.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-28.0, 24.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.075, -0.56), pole_l=(-0.14, 0.05, -0.18),
        ankle_r=(0.14, 0.075, -0.56), pole_r=(0.14, 0.05, -0.18),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18, 0.055, 0.34), pole_l=(-0.20, 0.34, 0.26),
        hand_r=(0.18, 0.055, 0.34), pole_r=(0.20, 0.34, 0.26),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 17. Seated 90/90 Hip Mobility Switches (hip_90_90_switches)
# ---------------------------------------------------------------------------

def _pose_hip_90_90_switches(u: float) -> FramePose:
    # Seated tall on floor mat, heels wide apart; both knees smoothly windshield-wiper from
    # left-facing 90/90 (u=0) through open center (u=0.25) to right-facing 90/90 (u=0.5) and back (u=1.0)
    p = rep_phase(u)  # 0 = left 90/90, 0.5 = center transition, 1 = right 90/90
    pelvis_t = (0.0, 0.14, -0.12)
    yaw_torso = lerp(-18.0, 18.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-6.0, yaw_torso * 0.4, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(6.0, yaw_torso * 0.3, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, yaw_torso * 0.3, 0.0),
    }
    # Left & right knees arc smoothly over center hump (high knee pole at p=0.5)
    mid_lift = math.sin(math.pi * p)
    # At p=0 (left 90/90): left knee external-rot out left, right knee internal-rot across left
    l_ankle = lerp3((-0.14, 0.075, 0.42), (-0.54, 0.075, 0.04), p)
    l_pole = lerp3((-0.44, 0.10, 0.22), (-0.18, 0.14, 0.34), p)
    l_pole = (l_pole[0], l_pole[1] + 0.34 * mid_lift, l_pole[2])

    r_ankle = lerp3((0.54, 0.075, 0.04), (0.14, 0.075, 0.42), p)
    r_pole = lerp3((0.18, 0.14, 0.34), (0.44, 0.10, 0.22), p)
    r_pole = (r_pole[0], r_pole[1] + 0.34 * mid_lift, r_pole[2])

    _solve_both_legs(pelvis_t, rots, l_ankle, l_pole, r_ankle, r_pole)
    # Hands lightly propped behind hips for tall spinal posture
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.28, 0.06, -0.34), pole_l=(-0.34, 0.34, -0.36),
        hand_r=(0.28, 0.06, -0.34), pole_r=(0.34, 0.34, -0.36),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 18. Brisk Incline Treadmill Walk — CONDITIONING (incline_treadmill_walk)
# ---------------------------------------------------------------------------

def _setup_incline_treadmill_walk(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.22)
    tm_m, tm_p = build_incline_treadmill()
    mk_m, mk_p = build_treadmill_belt_marker()
    for m in plinth_m + tm_m + mk_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("InclineTreadmill", tm_p)
    m_mesh = builder.add_mesh("BeltMarker", mk_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("treadmill", mesh_index=t_mesh), is_root=True)
    s1 = builder.add_node(GltfNodeSpec("belt_slat_1", mesh_index=m_mesh), is_root=True)
    s2 = builder.add_node(GltfNodeSpec("belt_slat_2", mesh_index=m_mesh), is_root=True)
    return {"belt_slat_1": s1, "belt_slat_2": s2}, [
        ("static", plinth_p, None),
        ("static", tm_p, None),
        ("extra:belt_slat_1", mk_p, None),
        ("extra:belt_slat_2", mk_p, None),
    ]


def _pose_incline_treadmill_walk(u: float) -> FramePose:
    # Brisk uphill walking gait on 8° inclined treadmill deck (deck height at z: y = 0.21 + z * tan(8°))
    theta = 2.0 * math.pi * u
    slope = math.tan(math.radians(8.0))
    stride = 0.28
    bob = 0.025 * abs(math.sin(theta))
    pelvis_y = 1.12 + bob
    pelvis_t = (0.0, pelvis_y, -0.06)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(8.0, 5.0 * math.sin(theta), 0.0),
        J["spine_lower"]: quat_from_euler_xyz(3.0, -3.0 * math.sin(theta), 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, -4.0 * math.sin(theta), 0.0),
        J["neck"]: quat_from_euler_xyz(-8.0, 0.0, 0.0),
    }
    l_z = -0.06 + stride * math.sin(theta)
    r_z = -0.06 - stride * math.sin(theta)
    l_deck_y = 0.215 + l_z * slope
    r_deck_y = 0.215 + r_z * slope
    l_y = l_deck_y + 0.075 + 0.075 * max(0.0, math.cos(theta))
    r_y = r_deck_y + 0.075 + 0.075 * max(0.0, -math.cos(theta))
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, l_y, l_z), pole_l=(-0.14, l_y + 0.44, l_z + 0.36),
        ankle_r=(0.13, r_y, r_z), pole_r=(0.14, r_y + 0.44, r_z + 0.36),
    )
    # Contralateral athletic arm swing (left arm forward when right leg is forward)
    l_arm_z = -0.06 - 0.24 * math.sin(theta)
    r_arm_z = -0.06 + 0.24 * math.sin(theta)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.25, pelvis_y + 0.14 + 0.06 * max(0.0, -math.sin(theta)), l_arm_z + 0.16),
        pole_l=(-0.28, pelvis_y + 0.08, l_arm_z - 0.14),
        hand_r=(0.25, pelvis_y + 0.14 + 0.06 * max(0.0, math.sin(theta)), r_arm_z + 0.16),
        pole_r=(0.28, pelvis_y + 0.08, r_arm_z - 0.14),
    )
    # Two smooth sinusoidal visual speed slats gliding backward along inclined deck (loop-continuous!)
    # Use phase-offset oscillating markers inside deck bounds (or ping-pong smooth visual cue)
    # Actually: 2 markers with seamless cyclic wrap only jump if reset; to preserve strict loop continuity
    # (`pos(0) == pos(1)`), drive belt slats smoothly via 2-marker alternating wave with slight Y dip under deck!
    def _belt_slat(phase_offset: float) -> Vec3:
        t = (u + phase_offset) % 1.0
        # Top travel: t in [0..0.8] moves +0.52 -> -0.52 on top of belt; t in [0.8..1.0] dips cleanly underneath belt
        if t <= 0.8:
            s = t / 0.8
            z = lerp(0.50, -0.50, s)
            y = 0.208 + z * slope
        else:
            s = (t - 0.8) / 0.2
            z = lerp(-0.50, 0.50, s)
            y = 0.12 + z * slope
        return (0.0, y, z)

    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"belt_slat_1": _belt_slat(0.0), "belt_slat_2": _belt_slat(0.5)},
        extra_node_rotations={},
    )


# ---------------------------------------------------------------------------
# 19. Jump Rope Conditioning Intervals — ROPE ARC + HOP (jump_rope_conditioning)
# ---------------------------------------------------------------------------

def _setup_jump_rope_conditioning(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    hdl_m, hdl_p = build_jump_rope_handle()
    rope_m, rope_p = build_elastic_band_segment(radius=0.007, material=MAT_EQ_BAND)
    for m in plinth_m + hdl_m + rope_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    h_mesh = builder.add_mesh("JumpRopeHandle", hdl_p)
    r_mesh = builder.add_mesh("JumpRopeSeg", rope_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    extra_nodes = {"handle_l": hl, "handle_r": hr}
    rigid_specs = [("static", plinth_p, None), ("extra:handle_l", hdl_p, None), ("extra:handle_r", hdl_p, None)]
    for i in range(6):
        rn = f"rope_{i}"
        extra_nodes[rn] = builder.add_node(GltfNodeSpec(rn, mesh_index=r_mesh), is_root=True)
        rigid_specs.append((f"extra:{rn}", rope_p, None))
    return extra_nodes, rigid_specs


def _pose_jump_rope_conditioning(u: float) -> FramePose:
    # Full 360° rope revolution synchronized with elastic bounce hop:
    # At u=0.0 & 1.0: rope passes cleanly UNDER feet while athlete is airborne (+0.11m hop clearance)
    # At u=0.5: rope arcs high OVERHEAD while athlete absorbs soft landing on balls of feet
    theta = 2.0 * math.pi * u
    hop = 0.11 * (0.5 + 0.5 * math.cos(theta))  # Peak hop at u=0.0/1.0 when rope passes underneath
    knee_absorb = 0.04 * (0.5 - 0.5 * math.cos(theta))
    pelvis_y = 0.93 + hop - knee_absorb
    pelvis_t = (0.0, pelvis_y, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["foot_l"]: quat_from_euler_xyz(lerp(6.0, 26.0, hop / 0.11), 0.0, 0.0),
        J["foot_r"]: quat_from_euler_xyz(lerp(6.0, 26.0, hop / 0.11), 0.0, 0.0),
    }
    foot_y = 0.075 + hop
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.11, foot_y, 0.0), pole_l=(-0.12, foot_y + 0.42, 0.36 + 0.08 * (1.0 - hop / 0.11)),
        ankle_r=(0.11, foot_y, 0.0), pole_r=(0.12, foot_y + 0.42, 0.36 + 0.08 * (1.0 - hop / 0.11)),
    )
    # Compact wrist circles at hip height turning the rope
    wrist_y = pelvis_y + 0.06 + 0.03 * math.sin(theta)
    wrist_z = 0.14 + 0.03 * math.cos(theta)
    hl_pos = (-0.34, wrist_y, wrist_z)
    hr_pos = (0.34, wrist_y, wrist_z)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hl_pos, pole_l=(-0.29, pelvis_y + 0.16, -0.06),
        hand_r=hr_pos, pole_r=(0.29, pelvis_y + 0.16, -0.06),
    )

    # 6-segment parabolic rope catenary revolving cleanly around wrist axis (y=wrist_y, z=wrist_z)
    # At theta=0 -> bottom under feet (dir_y=-1, dir_z=0); theta=pi/2 -> front (+Z); theta=pi -> overhead (+Y)
    radius_max = 0.94
    dir_y = -math.cos(theta)
    dir_z = math.sin(theta)
    pts: List[Vec3] = []
    for i in range(7):
        s = i / 6.0  # 0 at left handle -> 1 at right handle
        arch = math.sin(math.pi * s)
        px = lerp(hl_pos[0] - 0.05, hr_pos[0] + 0.05, s)
        py = max(0.02, wrist_y + dir_y * radius_max * arch)
        pz = wrist_z + dir_z * radius_max * arch
        pts.append((px, py, pz))

    et: Dict[str, Vec3] = {"handle_l": hl_pos, "handle_r": hr_pos}
    er: Dict[str, Quat] = {
        "handle_l": quat_from_euler_xyz(0.0, 0.0, -18.0),
        "handle_r": quat_from_euler_xyz(0.0, 0.0, 18.0),
    }
    es: Dict[str, Vec3] = {"handle_l": (1.0, 1.0, 1.0), "handle_r": (1.0, 1.0, 1.0)}
    for i in range(6):
        _add_segment_to_pose(f"rope_{i}", pts[i], pts[i + 1], et, er, es, cross_scale=1.0)
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# 20. Controlled Mountain Climber — ALTERNATING DRIVE (mountain_climber_controlled)
# ---------------------------------------------------------------------------

def _pose_mountain_climber_controlled(u: float) -> FramePose:
    # High plank shoulders locked steady over wrists; alternating controlled knee drives toward chest
    drive_l = _sub_rep(u, 0.0, 0.5)
    drive_r = _sub_rep(u, 0.5, 1.0)

    pelvis_y = 0.49 - 0.02 * max(drive_l, drive_r)
    pelvis_t = (0.0, pelvis_y, -0.02)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(72.0 - 4.0 * max(drive_l, drive_r), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0 + 4.0 * max(drive_l, drive_r), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-24.0, 0.0, 0.0),
    }
    # Left & right legs alternate smoothly between extended plank toe-anchor and flexed knee drive under chest
    l_ankle = lerp3((-0.14, 0.085, -0.80), (-0.14, 0.16, 0.02), drive_l)
    l_pole = lerp3((-0.14, 0.24, -0.38), (-0.14, 0.42, 0.34), drive_l)
    r_ankle = lerp3((0.14, 0.085, -0.80), (0.14, 0.16, 0.02), drive_r)
    r_pole = lerp3((0.14, 0.24, -0.38), (0.14, 0.42, 0.34), drive_r)
    _solve_both_legs(pelvis_t, rots, l_ankle, l_pole, r_ankle, r_pole)

    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.21, 0.055, 0.52), pole_l=(-0.24, 0.34, 0.46),
        hand_r=(0.21, 0.055, 0.52), pole_r=(0.24, 0.34, 0.46),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 21. Rowing Ergometer Conditioning — SYNCHRONIZED ERG STROKE (rowing_ergometer_intervals)
# ---------------------------------------------------------------------------

def _setup_rowing_ergometer_intervals(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.26)
    erg_m, erg_p = build_rowing_ergometer_frame()
    seat_m, seat_p = build_rowing_sliding_seat()
    hdl_m, hdl_p = build_rowing_handle_bar()
    chain_m, chain_p = build_elastic_band_segment(radius=0.006, material=MAT_EQ_CABLE)
    for m in plinth_m + erg_m + seat_m + hdl_m + chain_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    e_mesh = builder.add_mesh("RowingErgometer", erg_p)
    s_mesh = builder.add_mesh("RowingSeat", seat_p)
    h_mesh = builder.add_mesh("RowingHandle", hdl_p)
    c_mesh = builder.add_mesh("RowingChain", chain_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("erg_frame", mesh_index=e_mesh), is_root=True)
    seat_n = builder.add_node(GltfNodeSpec("sliding_seat", mesh_index=s_mesh), is_root=True)
    hdl_n = builder.add_node(GltfNodeSpec("row_handle", mesh_index=h_mesh), is_root=True)
    ch_n = builder.add_node(GltfNodeSpec("row_chain", mesh_index=c_mesh), is_root=True)
    return {"sliding_seat": seat_n, "row_handle": hdl_n, "row_chain": ch_n}, [
        ("static", plinth_p, None),
        ("static", erg_p, None),
        ("extra:sliding_seat", seat_p, None),
        ("extra:row_handle", hdl_p, None),
        ("extra:row_chain", chain_p, None),
    ]


def _pose_rowing_ergometer_intervals(u: float) -> FramePose:
    # Authentic 4-phase coordinated rowing stroke:
    # Catch (p=0): seat forward (z=+0.08), shins compressed, torso hinged +28° forward, arms straight forward
    # Finish (p=1): legs driven straight (seat slides back to z=-0.42), torso leaned back -20°, handle pulled to lower ribs
    p = rep_phase(u)
    # Slight sequencing offset: legs drive early, trunk & arm pull finish cleanly!
    leg_p = min(1.0, max(0.0, p * 1.15))
    arm_p = min(1.0, max(0.0, (p - 0.15) / 0.85))
    # Ensure exact symmetric smoothness at u=0 and u=1 (already satisfied because p(0)=p(1)=0!)

    seat_z = lerp(0.08, -0.40, leg_p)
    pelvis_y = 0.42
    pelvis_t = (0.0, pelvis_y, seat_z)
    trunk_pitch = lerp(28.0, -20.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(trunk_pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(4.0, -2.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, -2.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-trunk_pitch * 0.4, 0.0, 0.0),
    }
    # Feet stay strapped into angled foot stretchers at (z=+0.44, y=0.30)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.30, 0.44), pole_l=(-0.16, lerp(0.76, 0.48, leg_p), lerp(0.42, 0.06, leg_p)),
        ankle_r=(0.14, 0.30, 0.44), pole_r=(0.16, lerp(0.76, 0.48, leg_p), lerp(0.42, 0.06, leg_p)),
    )
    # Rowing handle tracks smoothly from catch near flywheel (z=+0.56, y=0.68) to lower ribs (z=-0.26, y=0.78)
    handle_z = lerp(0.56, -0.26, arm_p)
    handle_y = lerp(0.68, 0.78, arm_p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18, handle_y, handle_z), pole_l=(-0.28, lerp(0.74, 0.68, arm_p), lerp(0.30, -0.52, arm_p)),
        hand_r=(0.18, handle_y, handle_z), pole_r=(0.28, lerp(0.74, 0.68, arm_p), lerp(0.30, -0.52, arm_p)),
    )
    handle_pos = (0.0, handle_y, handle_z)
    flywheel_port = (0.0, 0.60, 0.74)
    et: Dict[str, Vec3] = {
        "sliding_seat": (0.0, 0.355, seat_z),
        "row_handle": handle_pos,
    }
    er: Dict[str, Quat] = {
        "sliding_seat": (0.0, 0.0, 0.0, 1.0),
        "row_handle": (0.0, 0.0, 0.0, 1.0),
    }
    es: Dict[str, Vec3] = {
        "sliding_seat": (1.0, 1.0, 1.0),
        "row_handle": (1.0, 1.0, 1.0),
    }
    _add_segment_to_pose("row_chain", flywheel_port, handle_pos, et, er, es, cross_scale=1.0)
    return FramePose(pelvis_t, rots, et, er, es)


# ---------------------------------------------------------------------------
# Master Registry of Exact 21 Stage E Recipes (Matches PENDING_STAGE_E 1-to-1)
# ---------------------------------------------------------------------------

STAGE_E_RECIPES: List[PilotExerciseRecipe] = [
    # Calves (2)
    PilotExerciseRecipe(
        exercise_id="single_leg_bw_calf_raise",
        display_name="Single-Leg Bodyweight Calf Raise",
        glb_filename="single_leg_bw_calf_raise.glb",
        thumbnail_filename="thumb_ex_single_leg_bw_calf_raise.png",
        clip_name="SingleLegCalfRaise_Rep",
        duration_sec=2.6,
        major_group="Calves",
        primary_materials={"calves": "mat_muscle_primary_calves"},
        secondary_materials={"quads": "mat_muscle_secondary_quads"},
        camera_target_y=0.02,
        thumb_u=0.48,
        thumb_yaw=68.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.92,
        setup_equipment=_setup_single_leg_bw_calf_raise,
        pose_at=_pose_single_leg_bw_calf_raise,
    ),
    PilotExerciseRecipe(
        exercise_id="db_standing_calf_raise",
        display_name="Dumbbell Standing Calf Raise",
        glb_filename="db_standing_calf_raise.glb",
        thumbnail_filename="thumb_ex_db_standing_calf_raise.png",
        clip_name="DbStandingCalfRaise_Rep",
        duration_sec=2.6,
        major_group="Calves",
        primary_materials={"calves": "mat_muscle_primary_calves"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        camera_target_y=0.02,
        thumb_u=0.48,
        thumb_yaw=58.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.94,
        setup_equipment=_setup_db_standing_calf_raise,
        pose_at=_pose_db_standing_calf_raise,
    ),
    # Core (6)
    PilotExerciseRecipe(
        exercise_id="forearm_plank",
        display_name="Forearm Plank",
        glb_filename="forearm_plank.glb",
        thumbnail_filename="thumb_ex_forearm_plank.png",
        clip_name="ForearmPlank_IsometricHold",
        duration_sec=4.0,
        major_group="Core",
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "front_delts": "mat_muscle_secondary_front_delts",
        },
        camera_target_y=-0.22,
        thumb_u=0.50,
        thumb_yaw=68.0,
        thumb_pitch=16.0,
        thumb_dist=2.35,
        thumb_target_y=0.30,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_forearm_plank,
    ),
    PilotExerciseRecipe(
        exercise_id="side_plank",
        display_name="Side Plank",
        glb_filename="side_plank.glb",
        thumbnail_filename="thumb_ex_side_plank.png",
        clip_name="SidePlank_IsometricHold",
        duration_sec=4.0,
        major_group="Core",
        primary_materials={"obliques": "mat_muscle_primary_obliques"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "lateral_delts": "mat_muscle_secondary_lateral_delts",
        },
        camera_target_y=-0.16,
        thumb_u=0.50,
        thumb_yaw=16.0,
        thumb_pitch=14.0,
        thumb_dist=2.45,
        thumb_target_y=0.52,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_side_plank,
    ),
    PilotExerciseRecipe(
        exercise_id="dead_bug",
        display_name="Dead Bug",
        glb_filename="dead_bug.glb",
        thumbnail_filename="thumb_ex_dead_bug.png",
        clip_name="DeadBug_Alternating",
        duration_sec=3.6,
        major_group="Core",
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={"hip_flexors": "mat_muscle_secondary_hip_flexors"},
        camera_target_y=-0.18,
        thumb_u=0.25,
        thumb_yaw=64.0,
        thumb_pitch=18.0,
        thumb_dist=2.40,
        thumb_target_y=0.38,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_dead_bug,
    ),
    PilotExerciseRecipe(
        exercise_id="bird_dog",
        display_name="Bird Dog",
        glb_filename="bird_dog.glb",
        thumbnail_filename="thumb_ex_bird_dog.png",
        clip_name="BirdDog_Alternating",
        duration_sec=3.6,
        major_group="Core",
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "lower_back": "mat_muscle_secondary_lower_back",
            "upper_back": "mat_muscle_secondary_upper_back",
        },
        camera_target_y=-0.16,
        thumb_u=0.25,
        thumb_yaw=68.0,
        thumb_pitch=16.0,
        thumb_dist=2.55,
        thumb_target_y=0.40,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_bird_dog,
    ),
    PilotExerciseRecipe(
        exercise_id="pallof_press",
        display_name="Anti-Rotation Pallof Press",
        glb_filename="pallof_press.glb",
        thumbnail_filename="thumb_ex_pallof_press.png",
        clip_name="PallofPress_Rep",
        duration_sec=3.0,
        major_group="Core",
        primary_materials={"obliques": "mat_muscle_primary_obliques"},
        secondary_materials={
            "abs": "mat_muscle_secondary_abs",
            "glutes": "mat_muscle_secondary_glutes",
            "front_delts": "mat_muscle_secondary_front_delts",
        },
        camera_target_y=0.02,
        thumb_u=0.48,
        thumb_yaw=32.0,
        thumb_pitch=14.0,
        thumb_dist=2.80,
        thumb_target_y=0.94,
        setup_equipment=_setup_pallof_press,
        pose_at=_pose_pallof_press,
    ),
    PilotExerciseRecipe(
        exercise_id="hanging_knee_raise",
        display_name="Hanging Knee Raise",
        glb_filename="hanging_knee_raise.glb",
        thumbnail_filename="thumb_ex_hanging_knee_raise.png",
        clip_name="HangingKneeRaise_Rep",
        duration_sec=2.8,
        major_group="Abs",
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={
            "hip_flexors": "mat_muscle_secondary_hip_flexors",
            "forearms": "mat_muscle_secondary_forearms",
        },
        camera_target_y=0.14,
        thumb_u=0.48,
        thumb_yaw=58.0,
        thumb_pitch=12.0,
        thumb_dist=2.95,
        thumb_target_y=1.24,
        setup_equipment=_setup_hanging_knee_raise,
        pose_at=_pose_hanging_knee_raise,
    ),
    # Full Body (5)
    PilotExerciseRecipe(
        exercise_id="conventional_deadlift",
        display_name="Conventional Barbell Deadlift",
        glb_filename="conventional_deadlift.glb",
        thumbnail_filename="thumb_ex_conventional_deadlift.png",
        clip_name="ConventionalDeadlift_Rep",
        duration_sec=3.2,
        major_group="Full Body",
        primary_materials={
            "hamstrings": "mat_muscle_primary_hamstrings",
            "glutes": "mat_muscle_primary_glutes",
        },
        secondary_materials={
            "lower_back": "mat_muscle_secondary_lower_back",
            "upper_traps": "mat_muscle_secondary_upper_traps",
            "quads": "mat_muscle_secondary_quads",
        },
        camera_target_y=0.0,
        thumb_u=0.20,
        thumb_yaw=54.0,
        thumb_pitch=14.0,
        thumb_dist=2.75,
        thumb_target_y=0.84,
        setup_equipment=_setup_conventional_deadlift,
        pose_at=_pose_conventional_deadlift,
    ),
    PilotExerciseRecipe(
        exercise_id="trap_bar_deadlift",
        display_name="Trap Bar (Hex) Deadlift",
        glb_filename="trap_bar_deadlift.glb",
        thumbnail_filename="thumb_ex_trap_bar_deadlift.png",
        clip_name="TrapBarDeadlift_Rep",
        duration_sec=3.2,
        major_group="Full Body",
        primary_materials={
            "quads": "mat_muscle_primary_quads",
            "glutes": "mat_muscle_primary_glutes",
        },
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "upper_traps": "mat_muscle_secondary_upper_traps",
        },
        camera_target_y=0.0,
        thumb_u=0.22,
        thumb_yaw=44.0,
        thumb_pitch=16.0,
        thumb_dist=2.70,
        thumb_target_y=0.84,
        setup_equipment=_setup_trap_bar_deadlift,
        pose_at=_pose_trap_bar_deadlift,
    ),
    PilotExerciseRecipe(
        exercise_id="kettlebell_db_swing",
        display_name="Kettlebell / Dumbbell Hinge Swing",
        glb_filename="kettlebell_db_swing.glb",
        thumbnail_filename="thumb_ex_kettlebell_db_swing.png",
        clip_name="KettlebellSwing_Rep",
        duration_sec=2.4,
        major_group="Full Body",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
            "front_delts": "mat_muscle_secondary_front_delts",
        },
        camera_target_y=0.0,
        thumb_u=0.48,
        thumb_yaw=66.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=0.88,
        setup_equipment=_setup_kettlebell_db_swing,
        pose_at=_pose_kettlebell_db_swing,
    ),
    PilotExerciseRecipe(
        exercise_id="db_thruster",
        display_name="Dumbbell Squat-to-Press Thruster",
        glb_filename="db_thruster.glb",
        thumbnail_filename="thumb_ex_db_thruster.png",
        clip_name="DbThruster_Compound",
        duration_sec=3.4,
        major_group="Full Body",
        primary_materials={
            "quads": "mat_muscle_primary_quads",
            "front_delts": "mat_muscle_primary_front_delts",
        },
        secondary_materials={
            "glutes": "mat_muscle_secondary_glutes",
            "triceps": "mat_muscle_secondary_triceps",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=0.08,
        thumb_u=0.72,
        thumb_yaw=42.0,
        thumb_pitch=14.0,
        thumb_dist=2.85,
        thumb_target_y=1.02,
        setup_equipment=_setup_db_thruster,
        pose_at=_pose_db_thruster,
    ),
    PilotExerciseRecipe(
        exercise_id="farmer_carry",
        display_name="Dumbbell Farmer's Carry",
        glb_filename="farmer_carry.glb",
        thumbnail_filename="thumb_ex_farmer_carry.png",
        clip_name="FarmerCarry_Gait",
        duration_sec=2.0,
        major_group="Full Body",
        primary_materials={"upper_traps": "mat_muscle_primary_upper_traps"},
        secondary_materials={
            "forearms": "mat_muscle_secondary_forearms",
            "abs": "mat_muscle_secondary_abs",
            "glutes": "mat_muscle_secondary_glutes",
        },
        camera_target_y=0.02,
        thumb_u=0.25,
        thumb_yaw=46.0,
        thumb_pitch=14.0,
        thumb_dist=2.55,
        thumb_target_y=0.90,
        setup_equipment=_setup_db_thruster,
        pose_at=_pose_farmer_carry,
    ),
    # Mobility (4)
    PilotExerciseRecipe(
        exercise_id="thoracic_open_book",
        display_name="Thoracic Open-Book Rotation",
        glb_filename="thoracic_open_book.glb",
        thumbnail_filename="thumb_ex_thoracic_open_book.png",
        clip_name="ThoracicOpenBook_Mobility",
        duration_sec=3.6,
        major_group="Mobility",
        primary_materials={"upper_back": "mat_muscle_primary_upper_back"},
        secondary_materials={
            "chest": "mat_muscle_secondary_chest",
            "front_delts": "mat_muscle_secondary_front_delts",
        },
        camera_target_y=-0.22,
        thumb_u=0.45,
        thumb_yaw=32.0,
        thumb_pitch=34.0,
        thumb_dist=2.35,
        thumb_target_y=0.28,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_thoracic_open_book,
    ),
    PilotExerciseRecipe(
        exercise_id="worlds_greatest_stretch",
        display_name="World's Greatest Mobility Flow",
        glb_filename="worlds_greatest_stretch.glb",
        thumbnail_filename="thumb_ex_worlds_greatest_stretch.png",
        clip_name="WorldsGreatestStretch_Flow",
        duration_sec=3.8,
        major_group="Mobility",
        primary_materials={"hip_flexors": "mat_muscle_primary_hip_flexors"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "upper_back": "mat_muscle_secondary_upper_back",
            "glutes": "mat_muscle_secondary_glutes",
        },
        camera_target_y=-0.12,
        thumb_u=0.48,
        thumb_yaw=54.0,
        thumb_pitch=16.0,
        thumb_dist=2.55,
        thumb_target_y=0.52,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_worlds_greatest_stretch,
    ),
    PilotExerciseRecipe(
        exercise_id="cat_cow_mobility",
        display_name="Cat-Cow Spinal Mobility",
        glb_filename="cat_cow_mobility.glb",
        thumbnail_filename="thumb_ex_cat_cow_mobility.png",
        clip_name="CatCow_MobilityFlow",
        duration_sec=3.4,
        major_group="Mobility",
        primary_materials={"lower_back": "mat_muscle_primary_lower_back"},
        secondary_materials={
            "upper_back": "mat_muscle_secondary_upper_back",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.16,
        thumb_u=0.48,
        thumb_yaw=76.0,
        thumb_pitch=16.0,
        thumb_dist=2.30,
        thumb_target_y=0.38,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_cat_cow_mobility,
    ),
    PilotExerciseRecipe(
        exercise_id="hip_90_90_switches",
        display_name="Seated 90/90 Hip Mobility Switches",
        glb_filename="hip_90_90_switches.glb",
        thumbnail_filename="thumb_ex_hip_90_90_switches.png",
        clip_name="Hip9090_MobilitySwitch",
        duration_sec=3.6,
        major_group="Mobility",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={"hip_flexors": "mat_muscle_secondary_hip_flexors"},
        camera_target_y=-0.18,
        thumb_u=0.25,
        thumb_yaw=24.0,
        thumb_pitch=28.0,
        thumb_dist=2.35,
        thumb_target_y=0.36,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_hip_90_90_switches,
    ),
    # Conditioning (4)
    PilotExerciseRecipe(
        exercise_id="incline_treadmill_walk",
        display_name="Brisk Incline Treadmill Walk",
        glb_filename="incline_treadmill_walk.glb",
        thumbnail_filename="thumb_ex_incline_treadmill_walk.png",
        clip_name="InclineTreadmillWalk_Gait",
        duration_sec=1.6,
        major_group="Conditioning",
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "calves": "mat_muscle_secondary_calves",
            "quads": "mat_muscle_secondary_quads",
        },
        camera_target_y=0.06,
        thumb_u=0.25,
        thumb_yaw=62.0,
        thumb_pitch=14.0,
        thumb_dist=2.90,
        thumb_target_y=0.98,
        setup_equipment=_setup_incline_treadmill_walk,
        pose_at=_pose_incline_treadmill_walk,
    ),
    PilotExerciseRecipe(
        exercise_id="jump_rope_conditioning",
        display_name="Jump Rope Conditioning Intervals",
        glb_filename="jump_rope_conditioning.glb",
        thumbnail_filename="thumb_ex_jump_rope_conditioning.png",
        clip_name="JumpRope_Cycle",
        duration_sec=1.1,
        major_group="Conditioning",
        primary_materials={"calves": "mat_muscle_primary_calves"},
        secondary_materials={
            "quads": "mat_muscle_secondary_quads",
            "forearms": "mat_muscle_secondary_forearms",
        },
        camera_target_y=0.04,
        thumb_u=0.18,
        thumb_yaw=38.0,
        thumb_pitch=14.0,
        thumb_dist=2.85,
        thumb_target_y=0.96,
        setup_equipment=_setup_jump_rope_conditioning,
        pose_at=_pose_jump_rope_conditioning,
    ),
    PilotExerciseRecipe(
        exercise_id="mountain_climber_controlled",
        display_name="Controlled Mountain Climber",
        glb_filename="mountain_climber_controlled.glb",
        thumbnail_filename="thumb_ex_mountain_climber_controlled.png",
        clip_name="MountainClimber_Alternating",
        duration_sec=2.0,
        major_group="Conditioning",
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={
            "hip_flexors": "mat_muscle_secondary_hip_flexors",
            "front_delts": "mat_muscle_secondary_front_delts",
        },
        camera_target_y=-0.18,
        thumb_u=0.25,
        thumb_yaw=68.0,
        thumb_pitch=16.0,
        thumb_dist=2.40,
        thumb_target_y=0.38,
        setup_equipment=_setup_floor_mat_scene,
        pose_at=_pose_mountain_climber_controlled,
    ),
    PilotExerciseRecipe(
        exercise_id="rowing_ergometer_intervals",
        display_name="Rowing Ergometer Conditioning",
        glb_filename="rowing_ergometer_intervals.glb",
        thumbnail_filename="thumb_ex_rowing_ergometer_intervals.png",
        clip_name="RowingErgometer_Stroke",
        duration_sec=2.4,
        major_group="Conditioning",
        primary_materials={
            "lats": "mat_muscle_primary_lats",
            "quads": "mat_muscle_primary_quads",
        },
        secondary_materials={
            "upper_back": "mat_muscle_secondary_upper_back",
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
        },
        camera_target_y=-0.04,
        thumb_u=0.45,
        thumb_yaw=68.0,
        thumb_pitch=16.0,
        thumb_dist=2.95,
        thumb_target_y=0.68,
        setup_equipment=_setup_rowing_ergometer_intervals,
        pose_at=_pose_rowing_ergometer_intervals,
    ),
]
