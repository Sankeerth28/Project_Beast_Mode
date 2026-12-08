"""
Phase 5.8 Stage B — 21 Remaining Original Exercise Library Recipes (27 of 96 Total Animated).

Preserves the 6 existing Stage A/B pilots untouched and defines unique, biomechanically grounded
pose/equipment recipes for all 21 remaining exercises from the original 27-exercise catalog:
  1. flat_machine_chest_press     8. chest_supported_row         15. leg_press_hack_squat
  2. seated_shoulder_press        9. single_arm_cable_pulldown   16. leg_extension
  3. cable_chest_fly             10. reverse_pec_deck            17. seated_leg_curl
  4. triceps_rope_pushdown       11. hammer_curl                 18. standing_calf_raise
  5. overhead_triceps_ext        12. seated_cable_row            19. cable_crunch
  6. incline_machine_press       13. preacher_curl               20. hip_thrust
  7. pec_deck_fly                14. cable_lateral_raise         21. seated_calf_raise

Every recipe uses the shared 21-joint smooth-skinned anatomical rig, analytic 2-bone IK so
hands/feet lock cleanly onto equipment without floating or clipping, smooth cyclic rep timing
with exact start/end loop continuity (`pose(0.0) == pose(1.0)`), and distinct equipment geometry.
"""

from __future__ import annotations

import math
from typing import Dict, List, Optional, Tuple

from anatomical_rig import (
    JOINT_BY_NAME,
    SKELETON_JOINTS,
    solve_two_bone_ik_world,
)
from build_pilot_assets import FramePose, PilotExerciseRecipe, lerp, lerp3, rep_phase
from equipment_library import (
    build_cable_d_handle,
    build_chest_press_machine_frame,
    build_chest_supported_row_machine,
    build_dual_cable_crossover_tower,
    build_ez_curl_bar,
    build_floor_exercise_mat,
    build_hex_dumbbell,
    build_hip_thrust_bench,
    build_incline_bench,
    build_leg_extension_frame,
    build_leg_press_frame,
    build_leg_press_sled,
    build_leg_roller_arm,
    build_machine_press_handle,
    build_padded_hip_thrust_barbell,
    build_pec_deck_handle_bar,
    build_pec_deck_machine,
    build_preacher_curl_bench,
    build_row_lever_handle,
    build_seated_cable_row_station,
    build_seated_calf_machine_frame,
    build_seated_calf_yoke,
    build_seated_leg_curl_frame,
    build_single_cable_tower,
    build_standing_calf_machine_frame,
    build_standing_calf_yoke,
    build_studio_plinth,
    build_triceps_rope_handle,
    build_v_bar_handle,
)
from gltf_builder import (
    GltfBuilder,
    GltfNodeSpec,
    MeshPrimitiveData,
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


def _seated_base_legs(
    pelvis_t: Vec3,
    rots: Dict[int, Quat],
    foot_x: float = 0.16,
    foot_y: float = 0.085,
    foot_z: float = 0.42,
) -> None:
    _solve_both_legs(
        pelvis_t,
        rots,
        ankle_l=(-foot_x, foot_y, foot_z),
        pole_l=(-foot_x - 0.03, 0.56, foot_z + 0.35),
        ankle_r=(foot_x, foot_y, foot_z),
        pole_r=(foot_x + 0.03, 0.56, foot_z + 0.35),
    )


def _standing_base_legs(
    pelvis_t: Vec3,
    rots: Dict[int, Quat],
    stance_x: float = 0.145,
    z_l: float = 0.0,
    z_r: float = 0.0,
    foot_y: float = 0.075,
) -> None:
    _solve_both_legs(
        pelvis_t,
        rots,
        ankle_l=(-stance_x, foot_y, z_l),
        pole_l=(-stance_x - 0.02, 0.52, z_l + 0.40),
        ankle_r=(stance_x, foot_y, z_r),
        pole_r=(stance_x + 0.02, 0.52, z_r + 0.40),
    )


# ---------------------------------------------------------------------------
# 1. Flat Machine Chest Press
# ---------------------------------------------------------------------------

def _setup_flat_machine_chest_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.05)
    mach_m, mach_p = build_chest_press_machine_frame(recline_deg=4.0)
    hdl_m, hdl_p = build_machine_press_handle()
    for m in plinth_m + mach_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FlatChestPressFrame", mach_p)
    h_mesh = builder.add_mesh("PressHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("chest_press_frame", mesh_index=m_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_flat_machine_chest_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, 0.02)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-3.0 + 3.0 * p, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, -5.0 + 7.0 * p, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 5.0 - 7.0 * p, 0.0),
    }
    _seated_base_legs(pelvis_t, rots, foot_x=0.16, foot_z=0.40)
    # Hands press horizontally forward & slightly converging at chest height
    hx = lerp(0.32, 0.21, p)
    hy = lerp(0.95, 0.99, p)
    hz = lerp(0.14, 0.56, p)
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.48, 0.80, -0.05 + 0.16 * p),
        hand_r=hand_r, pole_r=(0.48, 0.80, -0.05 + 0.16 * p),
    )
    return FramePose(pelvis_t, rots, {"handle_l": hand_l, "handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 2. Seated Shoulder Press
# ---------------------------------------------------------------------------

def _setup_seated_shoulder_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(0.96)
    bench_m, bench_p = build_incline_bench(78.0)
    db_m, db_p = build_hex_dumbbell(0.068, 0.26)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("UtilityBench78", bench_p)
    d_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("utility_bench", mesh_index=b_mesh), is_root=True)
    db_l = builder.add_node(GltfNodeSpec("dumbbell_l", mesh_index=d_mesh, translation=(0.0, -0.045, 0.015)), is_root=False)
    db_r = builder.add_node(GltfNodeSpec("dumbbell_r", mesh_index=d_mesh, translation=(0.0, -0.045, 0.015)), is_root=False)
    builder.nodes[joint_nodes[J["wrist_l"]]].children.append(db_l)
    builder.nodes[joint_nodes[J["wrist_r"]]].children.append(db_r)
    return {}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("joint_wrist_l", db_p, J["wrist_l"]),
        ("joint_wrist_r", db_p, J["wrist_r"]),
    ]


def _pose_seated_shoulder_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, 0.05)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, -8.0 * p),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, 8.0 * p),
    }
    _seated_base_legs(pelvis_t, rots, foot_x=0.17, foot_z=0.43)
    hx = lerp(0.34, 0.18, p)
    hy = lerp(1.16, 1.56, p)
    hz = lerp(0.07, 0.02, p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-hx, hy, hz), pole_l=(-0.44, 0.92 + 0.32 * p, 0.18),
        hand_r=(hx, hy, hz), pole_r=(0.44, 0.92 + 0.32 * p, 0.18),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 3. Cable Chest Fly
# ---------------------------------------------------------------------------

def _setup_cable_chest_fly(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    twr_m, twr_p = build_dual_cable_crossover_tower()
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + twr_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("DualCableTower", twr_p)
    h_mesh = builder.add_mesh("CableDHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_crossover_tower", mesh_index=t_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", twr_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_cable_chest_fly(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.92, 0.08)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(5.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, -8.0 + 14.0 * p, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 8.0 - 14.0 * p, 0.0),
    }
    # Staggered athletic stance
    _standing_base_legs(pelvis_t, rots, stance_x=0.15, z_l=0.22, z_r=-0.16)
    # Semicircular hugging arc from wide chest stretch to mid-chest convergence
    ang = lerp(math.radians(82.0), math.radians(10.0), p)
    radius = 0.56
    hx = 0.14 + math.sin(ang) * radius
    hz = 0.18 + math.cos(ang) * radius
    hy = lerp(1.30, 1.24, p)
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.62, 1.18, 0.12 + 0.18 * p),
        hand_r=hand_r, pole_r=(0.62, 1.18, 0.12 + 0.18 * p),
    )
    return FramePose(pelvis_t, rots, {"handle_l": hand_l, "handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 4. Triceps Rope Pushdown
# ---------------------------------------------------------------------------

def _setup_triceps_rope_pushdown(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.00)
    twr_m, twr_p = build_single_cable_tower(x_offset=0.0, z_offset=0.68, pulley_y=1.92)
    rp_m, rp_p = build_triceps_rope_handle()
    for m in plinth_m + twr_m + rp_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("HighCableTower", twr_p)
    r_mesh = builder.add_mesh("TricepsRope", rp_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    rl = builder.add_node(GltfNodeSpec("rope_l", mesh_index=r_mesh), is_root=True)
    rr = builder.add_node(GltfNodeSpec("rope_r", mesh_index=r_mesh), is_root=True)
    return {"rope_l": rl, "rope_r": rr}, [
        ("static", plinth_p, None),
        ("static", twr_p, None),
        ("extra:rope_l", rp_p, None),
        ("extra:rope_r", rp_p, None),
    ]


def _pose_triceps_rope_pushdown(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.93, -0.05)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(5.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
    }
    _standing_base_legs(pelvis_t, rots, stance_x=0.145, z_l=-0.04, z_r=-0.08)
    # Elbows pinned tightly to ribs; forearms extend down and flare slightly outward at bottom
    hx = lerp(0.11, 0.24, p)
    hy = lerp(1.24, 0.80, p)
    hz = lerp(0.32, 0.14, p)
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.22, 1.04, -0.18),
        hand_r=hand_r, pole_r=(0.22, 1.04, -0.18),
    )
    return FramePose(pelvis_t, rots, {"rope_l": hand_l, "rope_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 5. Overhead Triceps Extension
# ---------------------------------------------------------------------------

def _setup_overhead_triceps_ext(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.00)
    twr_m, twr_p = build_single_cable_tower(x_offset=0.0, z_offset=-0.68, pulley_y=1.18)
    rp_m, rp_p = build_triceps_rope_handle()
    for m in plinth_m + twr_m + rp_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("RearCableTower", twr_p)
    r_mesh = builder.add_mesh("TricepsRope", rp_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    rl = builder.add_node(GltfNodeSpec("rope_l", mesh_index=r_mesh), is_root=True)
    rr = builder.add_node(GltfNodeSpec("rope_r", mesh_index=r_mesh), is_root=True)
    return {"rope_l": rl, "rope_r": rr}, [
        ("static", plinth_p, None),
        ("static", twr_p, None),
        ("extra:rope_l", rp_p, None),
        ("extra:rope_r", rp_p, None),
    ]


def _pose_overhead_triceps_ext(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.92, 0.05)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(14.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
    }
    _standing_base_legs(pelvis_t, rots, stance_x=0.145, z_l=0.22, z_r=-0.16)
    # Upper arms angled overhead; hands move from behind head (deep long-head stretch) to forward-overhead lockout
    hx = lerp(0.11, 0.16, p)
    hy = lerp(1.48, 1.76, p)
    hz = lerp(0.02, 0.44, p)
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.18, 1.66, 0.46),
        hand_r=hand_r, pole_r=(0.18, 1.66, 0.46),
    )
    return FramePose(pelvis_t, rots, {"rope_l": hand_l, "rope_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 6. Incline Machine Press
# ---------------------------------------------------------------------------

def _setup_incline_machine_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.05)
    mach_m, mach_p = build_chest_press_machine_frame(recline_deg=26.0)
    hdl_m, hdl_p = build_machine_press_handle()
    for m in plinth_m + mach_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("InclineChestPressFrame", mach_p)
    h_mesh = builder.add_mesh("PressHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("incline_press_frame", mesh_index=m_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_incline_machine_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, 0.04)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-20.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(16.0, 0.0, 0.0),
    }
    _seated_base_legs(pelvis_t, rots, foot_x=0.16, foot_z=0.42)
    # Converging 30-degree upward incline press path
    hx = lerp(0.32, 0.19, p)
    hy = lerp(1.00, 1.32, p)
    hz = lerp(0.06, 0.42, p)
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.48, 0.80 + 0.14 * p, -0.10 + 0.16 * p),
        hand_r=hand_r, pole_r=(0.48, 0.80 + 0.14 * p, -0.10 + 0.16 * p),
    )
    return FramePose(pelvis_t, rots, {"handle_l": hand_l, "handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 7. Pec Deck Fly
# ---------------------------------------------------------------------------

def _setup_pec_deck_fly(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.02)
    mach_m, mach_p = build_pec_deck_machine(reverse_facing=False)
    hdl_m, hdl_p = build_pec_deck_handle_bar()
    for m in plinth_m + mach_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("PecDeckFrame", mach_p)
    h_mesh = builder.add_mesh("PecDeckHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("pec_deck_frame", mesh_index=m_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_pec_deck_fly(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
    }
    _seated_base_legs(pelvis_t, rots, foot_x=0.16, foot_z=0.38)
    ang = lerp(math.radians(82.0), math.radians(11.0), p)
    r = 0.50
    hx = 0.14 + math.sin(ang) * r
    hz = 0.04 + math.cos(ang) * r
    hy = 0.98
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.56, 0.90, -0.02 + 0.16 * p),
        hand_r=hand_r, pole_r=(0.56, 0.90, -0.02 + 0.16 * p),
    )
    return FramePose(pelvis_t, rots, {"handle_l": hand_l, "handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 8. Cable Lateral Raise (Unilateral Constant-Tension Scapular Plane Arc)
# ---------------------------------------------------------------------------

def _setup_cable_lateral_raise(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.02)
    twr_m, twr_p = build_single_cable_tower(x_offset=-0.62, z_offset=0.0, pulley_y=0.78)
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + twr_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("SideCableTower", twr_p)
    h_mesh = builder.add_mesh("CableDHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", twr_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_cable_lateral_raise(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.04, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(3.0, 0.0, -3.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, -2.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, -2.0),
        J["neck"]: quat_from_euler_xyz(-4.0, 0.0, 4.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, 10.0 * p),
    }
    _standing_base_legs(pelvis_t, rots, stance_x=0.145)
    # Left hand stabilizes lightly against cable upright; right arm sweeps out from hip to shoulder height
    hand_l = (-0.42, 1.10, 0.06)
    ang = lerp(math.radians(-12.0), math.radians(82.0), p)
    arm_r = 0.56
    hand_r = (
        0.24 + math.sin(ang) * arm_r * 0.95,
        1.37 - math.cos(ang) * arm_r,
        0.10 + math.sin(ang) * 0.14,
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.38, 1.02, -0.12),
        hand_r=hand_r, pole_r=(0.56, 1.38, -0.14),
    )
    return FramePose(pelvis_t, rots, {"handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 9. Chest-Supported Row
# ---------------------------------------------------------------------------

def _setup_chest_supported_row(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.08)
    mach_m, mach_p = build_chest_supported_row_machine()
    hdl_m, hdl_p = build_row_lever_handle()
    for m in plinth_m + mach_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("ChestSupportedRowFrame", mach_p)
    h_mesh = builder.add_mesh("RowLeverHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("chest_row_frame", mesh_index=m_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_chest_supported_row(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.72, -0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(42.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0 - 4.0 * p, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-28.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 8.0 - 16.0 * p, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, -8.0 + 16.0 * p, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.18, 0.18, -0.34), pole_l=(-0.20, 0.56, 0.08),
        ankle_r=(0.18, 0.18, -0.34), pole_r=(0.20, 0.56, 0.08),
    )
    # Arms reach down/forward to full stretch, then pull elbows cleanly back past torso
    hx = lerp(0.24, 0.34, p)
    hy = lerp(0.58, 0.88, p)
    hz = lerp(0.52, 0.12, p)
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.44, 0.96 + 0.18 * p, -0.18),
        hand_r=hand_r, pole_r=(0.44, 0.96 + 0.18 * p, -0.18),
    )
    return FramePose(pelvis_t, rots, {"handle_l": hand_l, "handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 10. Single-Arm Cable Pulldown (Half-Kneeling Unilateral Lat Arc)
# ---------------------------------------------------------------------------

def _setup_single_arm_cable_pulldown(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.02)
    twr_m, twr_p = build_single_cable_tower(x_offset=0.18, z_offset=0.62, pulley_y=1.96)
    mat_m, mat_p = build_floor_exercise_mat()
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + twr_m + mat_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("HighCableTower", twr_p)
    m_mesh = builder.add_mesh("KneelingMat", mat_p)
    h_mesh = builder.add_mesh("CableDHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("kneeling_mat", mesh_index=m_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", twr_p, None),
        ("static", mat_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_single_arm_cable_pulldown(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.58, -0.10)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, -3.0 * p),
        J["spine_upper"]: quat_from_euler_xyz(-4.0 * p, 4.0 * p, -4.0 * p),
        J["neck"]: quat_from_euler_xyz(-6.0 + 4.0 * p, 0.0, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, 12.0 * (1.0 - p)),
    }
    # Half-kneeling stance: left foot planted in front, right knee kneeling on mat
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.09, 0.30), pole_l=(-0.16, 0.56, 0.52),
        ankle_r=(0.14, 0.12, -0.52), pole_r=(0.14, 0.10, -0.06),
    )
    # Left stabilizing arm on left thigh/hip; right working arm sweeps from high stretch to flank
    hand_l = (-0.22, 0.62, 0.14)
    hand_r = lerp3((0.24, 1.56, 0.24), (0.24, 0.88, 0.06), p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.34, 0.84, -0.10),
        hand_r=hand_r, pole_r=(0.34, 1.06 - 0.36 * p, -0.18),
    )
    return FramePose(pelvis_t, rots, {"handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 11. Reverse Pec Deck (Rear Delt Sweep)
# ---------------------------------------------------------------------------

def _setup_reverse_pec_deck(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.02)
    mach_m, mach_p = build_pec_deck_machine(reverse_facing=True)
    hdl_m, hdl_p = build_pec_deck_handle_bar()
    for m in plinth_m + mach_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("ReversePecDeckFrame", mach_p)
    h_mesh = builder.add_mesh("PecDeckHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("rev_pec_deck_frame", mesh_index=m_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_reverse_pec_deck(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, -0.02)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(5.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-6.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 8.0 - 18.0 * p, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, -8.0 + 18.0 * p, 0.0),
    }
    _seated_base_legs(pelvis_t, rots, foot_x=0.22, foot_z=0.32)
    # Neutral-grip arms sweep from straight forward (+Z) wide to lateral/posterior plane
    ang = lerp(math.radians(14.0), math.radians(98.0), p)
    r = 0.52
    hx = 0.12 + math.sin(ang) * r
    hz = 0.06 + math.cos(ang) * r
    hy = 0.99
    hand_l = (-hx, hy, hz)
    hand_r = (hx, hy, hz)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.54, 0.96, -0.24),
        hand_r=hand_r, pole_r=(0.54, 0.96, -0.24),
    )
    return FramePose(pelvis_t, rots, {"handle_l": hand_l, "handle_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 12. Hammer Curl (Standing Neutral-Grip Dumbbell Curl)
# ---------------------------------------------------------------------------

def _setup_hammer_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(0.84)
    db_m, db_p = build_hex_dumbbell(0.066, 0.25)
    for m in plinth_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    d_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    # Neutral hammer grip: dumbbell axis rotated 90 deg around Y (runs forward-back)
    q_hammer = quat_from_euler_xyz(0.0, 90.0, 0.0)
    db_l = builder.add_node(
        GltfNodeSpec("dumbbell_l", mesh_index=d_mesh, translation=(0.0, -0.045, 0.015), rotation=q_hammer),
        is_root=False,
    )
    db_r = builder.add_node(
        GltfNodeSpec("dumbbell_r", mesh_index=d_mesh, translation=(0.0, -0.045, 0.015), rotation=q_hammer),
        is_root=False,
    )
    builder.nodes[joint_nodes[J["wrist_l"]]].children.append(db_l)
    builder.nodes[joint_nodes[J["wrist_r"]]].children.append(db_r)
    return {}, [
        ("static", plinth_p, None),
        ("joint_wrist_l_rotY90", db_p, J["wrist_l"]),
        ("joint_wrist_r_rotY90", db_p, J["wrist_r"]),
    ]


def _pose_hammer_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
    }
    _standing_base_legs(pelvis_t, rots, stance_x=0.14)
    # Elbows pinned strictly at flanks; neutral grip sweeps smooth semicircular curl arc
    ang = lerp(math.radians(-78.0), math.radians(52.0), p)
    forearm_len = 0.275
    el_y, el_z = 1.11, -0.01
    hy = el_y + math.sin(ang) * forearm_len
    hz = el_z + math.cos(ang) * forearm_len
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, hy, hz), pole_l=(-0.26, 1.05, -0.26),
        hand_r=(0.24, hy, hz), pole_r=(0.26, 1.05, -0.26),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ---------------------------------------------------------------------------
# 13. Seated Cable Row
# ---------------------------------------------------------------------------

def _setup_seated_cable_row(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    mach_m, mach_p = build_seated_cable_row_station()
    vbar_m, vbar_p = build_v_bar_handle()
    for m in plinth_m + mach_m + vbar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("SeatedCableRowFrame", mach_p)
    v_mesh = builder.add_mesh("VBarHandle", vbar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("seated_row_frame", mesh_index=m_mesh), is_root=True)
    vnode = builder.add_node(GltfNodeSpec("vbar_handle", mesh_index=v_mesh), is_root=True)
    return {"vbar_handle": vnode}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:vbar_handle", vbar_p, None),
    ]


def _pose_seated_cable_row(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.50, -0.18)
    # Controlled tall torso: slight 8 deg protraction lean at stretch, upright tall chest at contraction
    lean = lerp(8.0, -3.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean * 0.5, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lean * 0.5, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, -4.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.4, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 10.0 - 20.0 * p, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, -10.0 + 20.0 * p, 0.0),
    }
    # Feet braced on angled footplates with soft 20-deg knee bend
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.16, 0.36, 0.56), pole_l=(-0.18, 0.80, 0.22),
        ankle_r=(0.16, 0.36, 0.56), pole_r=(0.18, 0.80, 0.22),
    )
    # V-bar tracks cleanly from extended forward reach into lower ribs/navel
    v_pos = (0.0, lerp(0.74, 0.70, p), lerp(0.46, 0.02, p))
    hand_l = (-0.075, v_pos[1], v_pos[2])
    hand_r = (0.075, v_pos[1], v_pos[2])
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.34, 0.68, -0.32),
        hand_r=hand_r, pole_r=(0.34, 0.68, -0.32),
    )
    return FramePose(pelvis_t, rots, {"vbar_handle": v_pos}, {})


# ---------------------------------------------------------------------------
# 14. Preacher Curl (EZ-Bar on 45-Degree Preacher Pad)
# ---------------------------------------------------------------------------

def _setup_preacher_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.00)
    bench_m, bench_p = build_preacher_curl_bench()
    ez_m, ez_p = build_ez_curl_bar()
    for m in plinth_m + bench_m + ez_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("PreacherBench", bench_p)
    e_mesh = builder.add_mesh("EZCurlBar", ez_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("preacher_bench", mesh_index=b_mesh), is_root=True)
    ez_node = builder.add_node(GltfNodeSpec("ez_bar", mesh_index=e_mesh), is_root=True)
    return {"ez_bar": ez_node}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("extra:ez_bar", ez_p, None),
    ]


def _pose_preacher_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, -0.22)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(12.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(10.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
    }
    _seated_base_legs(pelvis_t, rots, foot_x=0.22, foot_z=0.14)
    # Upper arms immobilized on 45-deg preacher pad; EZ-bar pivots smoothly around elbow axis on pad
    el_y, el_z = 0.86, 0.28
    ang = lerp(math.radians(-38.0), math.radians(68.0), p)
    r = 0.275
    bar_pos = (0.0, el_y + math.sin(ang) * r, el_z + math.cos(ang) * r)
    hand_l = (-0.19, bar_pos[1], bar_pos[2])
    hand_r = (0.19, bar_pos[1], bar_pos[2])
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.22, 0.72, 0.36),
        hand_r=hand_r, pole_r=(0.22, 0.72, 0.36),
    )
    return FramePose(pelvis_t, rots, {"ez_bar": bar_pos}, {})


# ---------------------------------------------------------------------------
# 15. Leg Press / Hack Squat (45-Degree Sled Leg Press)
# ---------------------------------------------------------------------------

def _setup_leg_press_hack_squat(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.24)
    frm_m, frm_p = build_leg_press_frame()
    sld_m, sld_p = build_leg_press_sled()
    for m in plinth_m + frm_m + sld_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    f_mesh = builder.add_mesh("LegPressFrame", frm_p)
    s_mesh = builder.add_mesh("LegPressSled", sld_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("leg_press_frame", mesh_index=f_mesh), is_root=True)
    s_node = builder.add_node(GltfNodeSpec("leg_press_sled", mesh_index=s_mesh), is_root=True)
    return {"leg_press_sled": s_node}, [
        ("static", plinth_p, None),
        ("static", frm_p, None),
        ("extra:leg_press_sled", sld_p, None),
    ]


def _pose_leg_press_hack_squat(u: float) -> FramePose:
    # u=0: deep controlled bottom flexion -> u=0.5: smooth extension (soft knees, NEVER violent hyperextension!)
    p = rep_phase(u)
    pelvis_t = (0.0, 0.50, -0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-42.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(22.0, 0.0, 0.0),
    }
    # Hands gripping side stability handles firmly
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.30, 0.48, -0.16), pole_l=(-0.34, 0.58, -0.46),
        hand_r=(0.30, 0.48, -0.16), pole_r=(0.34, 0.58, -0.46),
    )
    # Feet slide along 45-degree guide rail vector (0, +0.707, +0.707)
    travel = lerp(0.0, 0.38, p)
    sled_pos = (0.0, 0.78 + travel * 0.707, 0.34 + travel * 0.707)
    ank_l = (-0.16, sled_pos[1] - 0.05, sled_pos[2] - 0.05)
    ank_r = (0.16, sled_pos[1] - 0.05, sled_pos[2] - 0.05)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=ank_l, pole_l=(-0.22, 1.24, 0.02),
        ankle_r=ank_r, pole_r=(0.22, 1.24, 0.02),
    )
    rots[J["ankle_l"]] = quat_from_euler_xyz(-35.0, 0.0, 0.0)
    rots[J["ankle_r"]] = quat_from_euler_xyz(-35.0, 0.0, 0.0)
    return FramePose(pelvis_t, rots, {"leg_press_sled": sled_pos}, {})


# ---------------------------------------------------------------------------
# 16. Leg Extension
# ---------------------------------------------------------------------------

def _setup_leg_extension(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.06)
    frm_m, frm_p = build_leg_extension_frame()
    arm_m, arm_p = build_leg_roller_arm(arm_length=0.40, pad_z_offset=0.058)
    for m in plinth_m + frm_m + arm_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    f_mesh = builder.add_mesh("LegExtFrame", frm_p)
    a_mesh = builder.add_mesh("LegExtRollerArm", arm_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("leg_ext_frame", mesh_index=f_mesh), is_root=True)
    a_node = builder.add_node(GltfNodeSpec("roller_arm", mesh_index=a_mesh, translation=(0.0, 0.52, 0.30)), is_root=True)
    return {"roller_arm": a_node}, [
        ("static", plinth_p, None),
        ("static", frm_p, None),
        ("extra:roller_arm", arm_p, None),
    ]


def _pose_leg_extension(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.61, -0.08)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
    }
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, 0.58, 0.04), pole_l=(-0.30, 0.72, -0.22),
        hand_r=(0.24, 0.58, 0.04), pole_r=(0.30, 0.72, -0.22),
    )
    # Knees aligned cleanly with pivot (0, 0.52, 0.30); shins swing from vertical (-90 deg) to horizontal (0 deg)
    swing_deg = lerp(0.0, 84.0, p)
    rad = math.radians(swing_deg)
    shin_len = 0.42
    ank_y = 0.56 - math.cos(rad) * shin_len
    ank_z = 0.31 + math.sin(rad) * shin_len
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, ank_y, ank_z), pole_l=(-0.13, 0.76, 0.45),
        ankle_r=(0.13, ank_y, ank_z), pole_r=(0.13, 0.76, 0.45),
    )
    roller_q = quat_from_euler_xyz(-swing_deg, 0.0, 0.0)
    return FramePose(pelvis_t, rots, {"roller_arm": (0.0, 0.52, 0.30)}, {"roller_arm": roller_q})


# ---------------------------------------------------------------------------
# 17. Seated Leg Curl
# ---------------------------------------------------------------------------

def _setup_seated_leg_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.06)
    frm_m, frm_p = build_seated_leg_curl_frame()
    arm_m, arm_p = build_leg_roller_arm(arm_length=0.40, pad_z_offset=-0.058)
    for m in plinth_m + frm_m + arm_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    f_mesh = builder.add_mesh("SeatedLegCurlFrame", frm_p)
    a_mesh = builder.add_mesh("LegCurlRollerArm", arm_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("leg_curl_frame", mesh_index=f_mesh), is_root=True)
    a_node = builder.add_node(GltfNodeSpec("roller_arm", mesh_index=a_mesh, translation=(0.0, 0.52, 0.30)), is_root=True)
    return {"roller_arm": a_node}, [
        ("static", plinth_p, None),
        ("static", frm_p, None),
        ("extra:roller_arm", arm_p, None),
    ]


def _pose_seated_leg_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.61, -0.08)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-6.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(5.0, 0.0, 0.0),
    }
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, 0.58, 0.04), pole_l=(-0.30, 0.72, -0.22),
        hand_r=(0.24, 0.58, 0.04), pole_r=(0.30, 0.72, -0.22),
    )
    # Start stretched forward (~78 deg forward from vertical), curl deeply back underneath seat (-24 deg)
    swing_deg = lerp(78.0, -24.0, p)
    rad = math.radians(swing_deg)
    shin_len = 0.42
    ank_y = 0.56 - math.cos(rad) * shin_len
    ank_z = 0.31 + math.sin(rad) * shin_len
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, ank_y, ank_z), pole_l=(-0.13, 0.78, 0.48),
        ankle_r=(0.13, ank_y, ank_z), pole_r=(0.13, 0.78, 0.48),
    )
    roller_q = quat_from_euler_xyz(-swing_deg, 0.0, 0.0)
    return FramePose(pelvis_t, rots, {"roller_arm": (0.0, 0.52, 0.30)}, {"roller_arm": roller_q})


# ---------------------------------------------------------------------------
# 18. Standing Calf Raise
# ---------------------------------------------------------------------------

def _setup_standing_calf_raise(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.00)
    frm_m, frm_p = build_standing_calf_machine_frame()
    yk_m, yk_p = build_standing_calf_yoke()
    for m in plinth_m + frm_m + yk_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    f_mesh = builder.add_mesh("StandingCalfFrame", frm_p)
    y_mesh = builder.add_mesh("StandingCalfYoke", yk_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("standing_calf_frame", mesh_index=f_mesh), is_root=True)
    y_node = builder.add_node(GltfNodeSpec("calf_yoke", mesh_index=y_mesh), is_root=True)
    return {"calf_yoke": y_node}, [
        ("static", plinth_p, None),
        ("static", frm_p, None),
        ("extra:calf_yoke", yk_p, None),
    ]


def _pose_standing_calf_raise(u: float) -> FramePose:
    # Emphasized bottom stretch pause + crisp plantarflexion rise onto balls of feet
    p = rep_phase(u)
    lift = lerp(-0.045, 0.085, p)  # Deep heel drop below 14cm block -> tall tiptoe peak
    pelvis_t = (0.0, 1.07 + lift, -0.02)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
    }
    # Straight knees, ankles dorsiflexed at bottom -> plantarflexed at peak
    ank_pitch = lerp(-20.0, 34.0, p)
    rots[J["ankle_l"]] = quat_from_euler_xyz(ank_pitch, 0.0, 0.0)
    rots[J["ankle_r"]] = quat_from_euler_xyz(ank_pitch, 0.0, 0.0)
    # Hands hold yoke handles cleanly at shoulder height
    yoke_y = 1.54 + lift
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, yoke_y - 0.02, 0.20), pole_l=(-0.28, yoke_y - 0.28, 0.02),
        hand_r=(0.24, yoke_y - 0.02, 0.20), pole_r=(0.28, yoke_y - 0.28, 0.02),
    )
    return FramePose(pelvis_t, rots, {"calf_yoke": (0.0, yoke_y, -0.02)}, {})


# ---------------------------------------------------------------------------
# 19. Cable Crunch (Tall-Kneeling Thoracic/Spinal Flexion Crunch)
# ---------------------------------------------------------------------------

def _setup_cable_crunch(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.06)
    twr_m, twr_p = build_single_cable_tower(x_offset=0.0, z_offset=0.86, pulley_y=1.92)
    mat_m, mat_p = build_floor_exercise_mat()
    rp_m, rp_p = build_triceps_rope_handle()
    for m in plinth_m + twr_m + mat_m + rp_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("CableTower", twr_p)
    m_mesh = builder.add_mesh("KneelingMat", mat_p)
    r_mesh = builder.add_mesh("CrunchRope", rp_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("kneeling_mat", mesh_index=m_mesh), is_root=True)
    rl = builder.add_node(GltfNodeSpec("rope_l", mesh_index=r_mesh), is_root=True)
    rr = builder.add_node(GltfNodeSpec("rope_r", mesh_index=r_mesh), is_root=True)
    return {"rope_l": rl, "rope_r": rr}, [
        ("static", plinth_p, None),
        ("static", twr_p, None),
        ("static", mat_p, None),
        ("extra:rope_l", rp_p, None),
        ("extra:rope_r", rp_p, None),
    ]


def _pose_cable_crunch(u: float) -> FramePose:
    p = rep_phase(u)
    # Hips stay stacked tall above knees (NO sitting back onto heels!)
    pelvis_t = (0.0, 0.56, -0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(8.0, 24.0, p), 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(4.0, 32.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, 34.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-4.0, 12.0, p), 0.0, 0.0),
    }
    # Kneeling symmetrically on mat
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.12, -0.58), pole_l=(-0.14, 0.10, -0.10),
        ankle_r=(0.14, 0.12, -0.58), pole_r=(0.14, 0.10, -0.10),
    )
    # Rope hands stay anchored cleanly beside temples as torso curls ribs down toward pelvis
    hand_l = (-0.13, lerp(1.16, 0.72, p), lerp(0.06, 0.36, p))
    hand_r = (0.13, lerp(1.16, 0.72, p), lerp(0.06, 0.36, p))
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.22, lerp(0.96, 0.46, p), lerp(0.24, 0.44, p)),
        hand_r=hand_r, pole_r=(0.22, lerp(0.96, 0.46, p), lerp(0.24, 0.44, p)),
    )
    return FramePose(pelvis_t, rots, {"rope_l": hand_l, "rope_r": hand_r}, {})


# ---------------------------------------------------------------------------
# 20. Hip Thrust (Barbell Glute Bridge Off Bench)
# ---------------------------------------------------------------------------

def _setup_hip_thrust(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.18)
    bch_m, bch_p = build_hip_thrust_bench()
    bar_m, bar_p = build_padded_hip_thrust_barbell()
    for m in plinth_m + bch_m + bar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("HipThrustBench", bch_p)
    r_mesh = builder.add_mesh("PaddedBarbell", bar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("hip_thrust_bench", mesh_index=b_mesh), is_root=True)
    bar_node = builder.add_node(GltfNodeSpec("barbell", mesh_index=r_mesh), is_root=True)
    return {"barbell": bar_node}, [
        ("static", plinth_p, None),
        ("static", bch_p, None),
        ("extra:barbell", bar_p, None),
    ]


def _pose_hip_thrust(u: float) -> FramePose:
    p = rep_phase(u)
    # Upper back pivots smoothly around bench edge at (0, 0.48, -0.34)
    # At u=0 (bottom): hips drop low (y=0.22); at u=0.5 (peak): hips extend into horizontal tabletop (y=0.46)
    pelvis_t = (0.0, lerp(0.21, 0.46, p), lerp(0.08, 0.14, p))
    torso_pitch = lerp(-56.0, -88.0, p)  # Rigid rib-to-pelvis alignment, zero lumbar hyperextension
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(torso_pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, 6.0, p), 0.0, 0.0),
        # Chin stays tucked looking forward throughout lift
        J["neck"]: quat_from_euler_xyz(lerp(36.0, 52.0, p), 0.0, 0.0),
    }
    # Feet planted firmly shoulder-width so shins are vertical at top lockout
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.17, 0.08, 0.56), pole_l=(-0.19, 0.78, 0.54),
        ankle_r=(0.17, 0.08, 0.56), pole_r=(0.19, 0.78, 0.54),
    )
    # Padded barbell rests securely across hip crease, stabilized by both hands
    bar_pos = (0.0, pelvis_t[1] + 0.125, pelvis_t[2] + 0.04)
    hand_l = (-0.28, bar_pos[1], bar_pos[2])
    hand_r = (0.28, bar_pos[1], bar_pos[2])
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=hand_l, pole_l=(-0.34, 0.36, -0.14),
        hand_r=hand_r, pole_r=(0.34, 0.36, -0.14),
    )
    return FramePose(pelvis_t, rots, {"barbell": bar_pos}, {})


# ---------------------------------------------------------------------------
# 21. Seated Calf Raise (Bent-Knee Soleus Isolation)
# ---------------------------------------------------------------------------

def _setup_seated_calf_raise(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.00)
    frm_m, frm_p = build_seated_calf_machine_frame()
    yk_m, yk_p = build_seated_calf_yoke()
    for m in plinth_m + frm_m + yk_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    f_mesh = builder.add_mesh("SeatedCalfFrame", frm_p)
    y_mesh = builder.add_mesh("SeatedCalfYoke", yk_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("seated_calf_frame", mesh_index=f_mesh), is_root=True)
    y_node = builder.add_node(GltfNodeSpec("calf_yoke", mesh_index=y_mesh), is_root=True)
    return {"calf_yoke": y_node}, [
        ("static", plinth_p, None),
        ("static", frm_p, None),
        ("extra:calf_yoke", yk_p, None),
    ]


def _pose_seated_calf_raise(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.54, -0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-6.0, 0.0, 0.0),
    }
    # Knees rise smoothly ~7.5cm as heels drive from deep dorsiflexion stretch to high peak plantarflexion
    heel_lift = lerp(-0.04, 0.075, p)
    ank_y = 0.165 + heel_lift
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.13, ank_y, 0.34), pole_l=(-0.14, 0.62 + heel_lift, 0.44),
        ankle_r=(0.13, ank_y, 0.34), pole_r=(0.14, 0.62 + heel_lift, 0.44),
    )
    rots[J["ankle_l"]] = quat_from_euler_xyz(lerp(-22.0, 32.0, p), 0.0, 0.0)
    rots[J["ankle_r"]] = quat_from_euler_xyz(lerp(-22.0, 32.0, p), 0.0, 0.0)
    yoke_pos = (0.0, 0.59 + heel_lift, 0.28)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18, yoke_pos[1] + 0.06, yoke_pos[2] + 0.08), pole_l=(-0.28, 0.72, 0.02),
        hand_r=(0.18, yoke_pos[1] + 0.06, yoke_pos[2] + 0.08), pole_r=(0.28, 0.72, 0.02),
    )
    return FramePose(pelvis_t, rots, {"calf_yoke": yoke_pos}, {})


# ---------------------------------------------------------------------------
# Complete Stage B Recipe Registry (21 Exercises)
# ---------------------------------------------------------------------------

STAGE_B_RECIPES: List[PilotExerciseRecipe] = [
    PilotExerciseRecipe(
        exercise_id="flat_machine_chest_press",
        display_name="Flat Machine Chest Press",
        major_group="Chest",
        glb_filename="flat_machine_chest_press.glb",
        thumbnail_filename="thumb_ex_flat_machine_chest_press.png",
        clip_name="flat_machine_chest_press_cycle",
        duration_sec=3.0,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={
            "front_delts": "mat_muscle_secondary_front_delts",
            "triceps": "mat_muscle_secondary_triceps",
        },
        thumb_yaw=42.0,
        thumb_pitch=16.0,
        thumb_dist=2.55,
        thumb_target_y=0.82,
        thumb_u=0.45,
        camera_target_y=0.04,
        setup_equipment=_setup_flat_machine_chest_press,
        pose_at=_pose_flat_machine_chest_press,
    ),
    PilotExerciseRecipe(
        exercise_id="seated_shoulder_press",
        display_name="Seated Shoulder Press",
        major_group="Shoulders",
        glb_filename="seated_shoulder_press.glb",
        thumbnail_filename="thumb_ex_seated_shoulder_press.png",
        clip_name="seated_shoulder_press_cycle",
        duration_sec=3.0,
        primary_materials={
            "front_delts": "mat_muscle_primary_front_delts",
            "lateral_delts": "mat_muscle_primary_lateral_delts",
        },
        secondary_materials={
            "triceps": "mat_muscle_secondary_triceps",
            "upper_chest": "mat_muscle_secondary_upper_chest",
        },
        thumb_yaw=34.0,
        thumb_pitch=14.0,
        thumb_dist=2.45,
        thumb_target_y=0.92,
        thumb_u=0.46,
        camera_target_y=0.06,
        setup_equipment=_setup_seated_shoulder_press,
        pose_at=_pose_seated_shoulder_press,
    ),
    PilotExerciseRecipe(
        exercise_id="cable_chest_fly",
        display_name="Cable Chest Fly",
        major_group="Chest",
        glb_filename="cable_chest_fly.glb",
        thumbnail_filename="thumb_ex_cable_chest_fly.png",
        clip_name="cable_chest_fly_cycle",
        duration_sec=3.0,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=24.0,
        thumb_pitch=12.0,
        thumb_dist=2.95,
        thumb_target_y=1.06,
        thumb_u=0.44,
        camera_target_y=0.06,
        setup_equipment=_setup_cable_chest_fly,
        pose_at=_pose_cable_chest_fly,
    ),
    PilotExerciseRecipe(
        exercise_id="triceps_rope_pushdown",
        display_name="Triceps Rope Pushdown",
        major_group="Arms",
        glb_filename="triceps_rope_pushdown.glb",
        thumbnail_filename="thumb_ex_triceps_rope_pushdown.png",
        clip_name="triceps_rope_pushdown_cycle",
        duration_sec=2.8,
        primary_materials={"triceps": "mat_muscle_primary_triceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=62.0,
        thumb_pitch=14.0,
        thumb_dist=2.65,
        thumb_target_y=1.02,
        thumb_u=0.46,
        camera_target_y=0.06,
        setup_equipment=_setup_triceps_rope_pushdown,
        pose_at=_pose_triceps_rope_pushdown,
    ),
    PilotExerciseRecipe(
        exercise_id="overhead_triceps_ext",
        display_name="Overhead Triceps Extension",
        major_group="Arms",
        glb_filename="overhead_triceps_ext.glb",
        thumbnail_filename="thumb_ex_overhead_triceps_ext.png",
        clip_name="overhead_triceps_ext_cycle",
        duration_sec=2.8,
        primary_materials={"triceps": "mat_muscle_primary_triceps"},
        secondary_materials={"abs": "mat_muscle_secondary_abs"},
        thumb_yaw=68.0,
        thumb_pitch=14.0,
        thumb_dist=2.70,
        thumb_target_y=1.08,
        thumb_u=0.45,
        camera_target_y=0.08,
        setup_equipment=_setup_overhead_triceps_ext,
        pose_at=_pose_overhead_triceps_ext,
    ),
    PilotExerciseRecipe(
        exercise_id="incline_machine_press",
        display_name="Incline Machine Press",
        major_group="Chest",
        glb_filename="incline_machine_press.glb",
        thumbnail_filename="thumb_ex_incline_machine_press.png",
        clip_name="incline_machine_press_cycle",
        duration_sec=3.0,
        primary_materials={"upper_chest": "mat_muscle_primary_upper_chest"},
        secondary_materials={
            "front_delts": "mat_muscle_secondary_front_delts",
            "triceps": "mat_muscle_secondary_triceps",
        },
        thumb_yaw=42.0,
        thumb_pitch=16.0,
        thumb_dist=2.55,
        thumb_target_y=0.84,
        thumb_u=0.45,
        camera_target_y=0.05,
        setup_equipment=_setup_incline_machine_press,
        pose_at=_pose_incline_machine_press,
    ),
    PilotExerciseRecipe(
        exercise_id="pec_deck_fly",
        display_name="Pec Deck Fly",
        major_group="Chest",
        glb_filename="pec_deck_fly.glb",
        thumbnail_filename="thumb_ex_pec_deck_fly.png",
        clip_name="pec_deck_fly_cycle",
        duration_sec=3.0,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=28.0,
        thumb_pitch=15.0,
        thumb_dist=2.65,
        thumb_target_y=0.90,
        thumb_u=0.45,
        camera_target_y=0.05,
        setup_equipment=_setup_pec_deck_fly,
        pose_at=_pose_pec_deck_fly,
    ),
    PilotExerciseRecipe(
        exercise_id="cable_lateral_raise",
        display_name="Cable Lateral Raise",
        major_group="Shoulders",
        glb_filename="cable_lateral_raise.glb",
        thumbnail_filename="thumb_ex_cable_lateral_raise.png",
        clip_name="cable_lateral_raise_cycle",
        duration_sec=2.8,
        primary_materials={"lateral_delts": "mat_muscle_primary_lateral_delts"},
        secondary_materials={"upper_traps": "mat_muscle_secondary_upper_traps"},
        thumb_yaw=18.0,
        thumb_pitch=12.0,
        thumb_dist=2.75,
        thumb_target_y=1.02,
        thumb_u=0.46,
        camera_target_y=0.06,
        setup_equipment=_setup_cable_lateral_raise,
        pose_at=_pose_cable_lateral_raise,
    ),
    PilotExerciseRecipe(
        exercise_id="chest_supported_row",
        display_name="Chest-Supported Row",
        major_group="Back",
        glb_filename="chest_supported_row.glb",
        thumbnail_filename="thumb_ex_chest_supported_row.png",
        clip_name="chest_supported_row_cycle",
        duration_sec=3.0,
        primary_materials={"upper_back": "mat_muscle_primary_upper_back"},
        secondary_materials={
            "lats": "mat_muscle_secondary_lats",
            "rear_delts": "mat_muscle_secondary_rear_delts",
            "biceps": "mat_muscle_secondary_biceps",
        },
        thumb_yaw=124.0,
        thumb_pitch=18.0,
        thumb_dist=2.65,
        thumb_target_y=0.76,
        thumb_u=0.46,
        camera_target_y=0.03,
        setup_equipment=_setup_chest_supported_row,
        pose_at=_pose_chest_supported_row,
    ),
    PilotExerciseRecipe(
        exercise_id="single_arm_cable_pulldown",
        display_name="Single-Arm Cable Pulldown",
        major_group="Back",
        glb_filename="single_arm_cable_pulldown.glb",
        thumbnail_filename="thumb_ex_single_arm_cable_pulldown.png",
        clip_name="single_arm_cable_pulldown_cycle",
        duration_sec=3.0,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={
            "biceps": "mat_muscle_secondary_biceps",
            "abs": "mat_muscle_secondary_abs",
        },
        thumb_yaw=132.0,
        thumb_pitch=16.0,
        thumb_dist=2.65,
        thumb_target_y=0.92,
        thumb_u=0.45,
        camera_target_y=0.05,
        setup_equipment=_setup_single_arm_cable_pulldown,
        pose_at=_pose_single_arm_cable_pulldown,
    ),
    PilotExerciseRecipe(
        exercise_id="reverse_pec_deck",
        display_name="Reverse Pec Deck",
        major_group="Shoulders",
        glb_filename="reverse_pec_deck.glb",
        thumbnail_filename="thumb_ex_reverse_pec_deck.png",
        clip_name="reverse_pec_deck_cycle",
        duration_sec=2.8,
        primary_materials={"rear_delts": "mat_muscle_primary_rear_delts"},
        secondary_materials={
            "upper_back": "mat_muscle_secondary_upper_back",
            "mid_back": "mat_muscle_secondary_mid_back",
        },
        thumb_yaw=152.0,
        thumb_pitch=15.0,
        thumb_dist=2.65,
        thumb_target_y=0.90,
        thumb_u=0.46,
        camera_target_y=0.05,
        setup_equipment=_setup_reverse_pec_deck,
        pose_at=_pose_reverse_pec_deck,
    ),
    PilotExerciseRecipe(
        exercise_id="hammer_curl",
        display_name="Hammer Curl",
        major_group="Arms",
        glb_filename="hammer_curl.glb",
        thumbnail_filename="thumb_ex_hammer_curl.png",
        clip_name="hammer_curl_cycle",
        duration_sec=2.8,
        primary_materials={"biceps": "mat_muscle_primary_biceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=36.0,
        thumb_pitch=12.0,
        thumb_dist=2.35,
        thumb_target_y=0.98,
        thumb_u=0.45,
        camera_target_y=0.06,
        setup_equipment=_setup_hammer_curl,
        pose_at=_pose_hammer_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="seated_cable_row",
        display_name="Seated Cable Row",
        major_group="Back",
        glb_filename="seated_cable_row.glb",
        thumbnail_filename="thumb_ex_seated_cable_row.png",
        clip_name="seated_cable_row_cycle",
        duration_sec=3.0,
        primary_materials={"mid_back": "mat_muscle_primary_mid_back"},
        secondary_materials={
            "lats": "mat_muscle_secondary_lats",
            "rear_delts": "mat_muscle_secondary_rear_delts",
            "biceps": "mat_muscle_secondary_biceps",
        },
        thumb_yaw=114.0,
        thumb_pitch=16.0,
        thumb_dist=2.85,
        thumb_target_y=0.76,
        thumb_u=0.45,
        camera_target_y=0.03,
        setup_equipment=_setup_seated_cable_row,
        pose_at=_pose_seated_cable_row,
    ),
    PilotExerciseRecipe(
        exercise_id="preacher_curl",
        display_name="Preacher Curl",
        major_group="Arms",
        glb_filename="preacher_curl.glb",
        thumbnail_filename="thumb_ex_preacher_curl.png",
        clip_name="preacher_curl_cycle",
        duration_sec=3.0,
        primary_materials={"biceps": "mat_muscle_primary_biceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=46.0,
        thumb_pitch=15.0,
        thumb_dist=2.35,
        thumb_target_y=0.80,
        thumb_u=0.46,
        camera_target_y=0.03,
        setup_equipment=_setup_preacher_curl,
        pose_at=_pose_preacher_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="leg_press_hack_squat",
        display_name="Leg Press / Hack Squat",
        major_group="Legs",
        glb_filename="leg_press_hack_squat.glb",
        thumbnail_filename="thumb_ex_leg_press_hack_squat.png",
        clip_name="leg_press_hack_squat_cycle",
        duration_sec=3.2,
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={"glutes": "mat_muscle_secondary_glutes"},
        thumb_yaw=66.0,
        thumb_pitch=16.0,
        thumb_dist=2.95,
        thumb_target_y=0.76,
        thumb_u=0.44,
        camera_target_y=0.02,
        setup_equipment=_setup_leg_press_hack_squat,
        pose_at=_pose_leg_press_hack_squat,
    ),
    PilotExerciseRecipe(
        exercise_id="leg_extension",
        display_name="Leg Extension",
        major_group="Legs",
        glb_filename="leg_extension.glb",
        thumbnail_filename="thumb_ex_leg_extension.png",
        clip_name="leg_extension_cycle",
        duration_sec=2.8,
        primary_materials={"quads": "mat_muscle_primary_quads"},
        secondary_materials={},
        thumb_yaw=62.0,
        thumb_pitch=15.0,
        thumb_dist=2.45,
        thumb_target_y=0.72,
        thumb_u=0.46,
        camera_target_y=0.02,
        setup_equipment=_setup_leg_extension,
        pose_at=_pose_leg_extension,
    ),
    PilotExerciseRecipe(
        exercise_id="seated_leg_curl",
        display_name="Seated Leg Curl",
        major_group="Legs",
        glb_filename="seated_leg_curl.glb",
        thumbnail_filename="thumb_ex_seated_leg_curl.png",
        clip_name="seated_leg_curl_cycle",
        duration_sec=2.8,
        primary_materials={"hamstrings": "mat_muscle_primary_hamstrings"},
        secondary_materials={"calves": "mat_muscle_secondary_calves"},
        thumb_yaw=66.0,
        thumb_pitch=15.0,
        thumb_dist=2.45,
        thumb_target_y=0.72,
        thumb_u=0.46,
        camera_target_y=0.02,
        setup_equipment=_setup_seated_leg_curl,
        pose_at=_pose_seated_leg_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="standing_calf_raise",
        display_name="Standing Calf Raise",
        major_group="Legs",
        glb_filename="standing_calf_raise.glb",
        thumbnail_filename="thumb_ex_standing_calf_raise.png",
        clip_name="standing_calf_raise_cycle",
        duration_sec=3.0,
        primary_materials={"calves": "mat_muscle_primary_calves"},
        secondary_materials={},
        thumb_yaw=116.0,
        thumb_pitch=14.0,
        thumb_dist=2.75,
        thumb_target_y=0.98,
        thumb_u=0.48,
        camera_target_y=0.05,
        setup_equipment=_setup_standing_calf_raise,
        pose_at=_pose_standing_calf_raise,
    ),
    PilotExerciseRecipe(
        exercise_id="cable_crunch",
        display_name="Cable Crunch",
        major_group="Core",
        glb_filename="cable_crunch.glb",
        thumbnail_filename="thumb_ex_cable_crunch.png",
        clip_name="cable_crunch_cycle",
        duration_sec=2.8,
        primary_materials={"abs": "mat_muscle_primary_abs"},
        secondary_materials={"obliques": "mat_muscle_secondary_obliques"},
        thumb_yaw=64.0,
        thumb_pitch=16.0,
        thumb_dist=2.55,
        thumb_target_y=0.78,
        thumb_u=0.46,
        camera_target_y=0.01,
        setup_equipment=_setup_cable_crunch,
        pose_at=_pose_cable_crunch,
    ),
    PilotExerciseRecipe(
        exercise_id="hip_thrust",
        display_name="Hip Thrust",
        major_group="Legs",
        glb_filename="hip_thrust.glb",
        thumbnail_filename="thumb_ex_hip_thrust.png",
        clip_name="hip_thrust_cycle",
        duration_sec=3.0,
        primary_materials={"glutes": "mat_muscle_primary_glutes"},
        secondary_materials={
            "hamstrings": "mat_muscle_secondary_hamstrings",
            "abs": "mat_muscle_secondary_abs",
        },
        thumb_yaw=68.0,
        thumb_pitch=16.0,
        thumb_dist=2.60,
        thumb_target_y=0.48,
        thumb_u=0.46,
        camera_target_y=-0.06,
        setup_equipment=_setup_hip_thrust,
        pose_at=_pose_hip_thrust,
    ),
    PilotExerciseRecipe(
        exercise_id="seated_calf_raise",
        display_name="Seated Calf Raise",
        major_group="Legs",
        glb_filename="seated_calf_raise.glb",
        thumbnail_filename="thumb_ex_seated_calf_raise.png",
        clip_name="seated_calf_raise_cycle",
        duration_sec=3.0,
        primary_materials={"calves": "mat_muscle_primary_calves"},
        secondary_materials={},
        thumb_yaw=114.0,
        thumb_pitch=15.0,
        thumb_dist=2.35,
        thumb_target_y=0.66,
        thumb_u=0.48,
        camera_target_y=0.01,
        setup_equipment=_setup_seated_calf_raise,
        pose_at=_pose_seated_calf_raise,
    ),
]
