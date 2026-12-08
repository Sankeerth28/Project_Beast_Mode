"""
Phase 5.8 Stage C — 23 Priority 3D Exercise Recipes (Expanding Coverage from 27/96 to 50/96).

Defines unique, biomechanically grounded pose and equipment recipes for the exact 23 exercises
assigned to `PENDING_STAGE_C` in `exercise_3d_manifest.json`:
   1. push_up                    9. inverted_row               17. pike_push_up
   2. incline_push_up           10. single_arm_db_row          18. cable_face_pull
   3. flat_db_bench_press       11. barbell_bent_over_row      19. band_pull_apart
   4. barbell_bench_press       12. band_seated_row            20. bent_over_db_rear_delt_fly
   5. band_chest_press          13. band_lat_pulldown          21. ez_bar_bicep_curl
   6. chest_dips                14. straight_arm_cable_pulldown 22. cable_bicep_curl
   7. pull_up                   15. standing_barbell_ohp       23. band_bicep_curl
   8. assisted_pull_up          16. arnold_db_press

Every recipe uses the shared 21-joint smooth-skinned anatomical rig, analytic 2-bone IK so
hands/feet remain locked onto floor/benches/bars/handles, dynamic elastic band & steel cable
segments that stretch mathematically between anchor and grip points, smooth cyclic rep timing
with exact start/end loop continuity (`pose(0.0) == pose(1.0)`), and zero unrelated animation reuse.
"""

from __future__ import annotations

import math
from typing import Dict, List, Optional, Tuple

from anatomical_rig import (
    JOINT_BY_NAME,
    solve_two_bone_ik_world,
)
from build_pilot_assets import FramePose, PilotExerciseRecipe, lerp, lerp3, rep_phase
from equipment_library import (
    MAT_EQ_BAND,
    MAT_EQ_CABLE,
    align_segment_transform,
    build_assisted_knee_pad_sled,
    build_assisted_pull_up_frame,
    build_band_anchor_post,
    build_bench_press_rack_with_bench,
    build_cable_d_handle,
    build_elastic_band_segment,
    build_ez_curl_bar,
    build_flat_bench,
    build_floor_exercise_mat,
    build_hex_dumbbell,
    build_incline_bench,
    build_inverted_row_rack,
    build_olympic_barbell,
    build_parallel_dip_station,
    build_pull_up_rig,
    build_single_cable_tower,
    build_straight_cable_bar,
    build_studio_plinth,
    build_triceps_rope_handle,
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


def _standing_legs(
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


# ---------------------------------------------------------------------------
# 1. Standard Push-Up (push_up)
# ---------------------------------------------------------------------------

def _setup_push_up(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    mat_m, mat_p = build_floor_exercise_mat()
    for m in plinth_m + mat_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorExerciseMat", mat_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", mat_p, None)]


def _pose_push_up(u: float) -> FramePose:
    # p=0: high plank lockout -> p=1: bottom chest hover above mat -> returns smoothly to high plank
    p = rep_phase(u)
    # Hinge rigid plank smoothly about planted toes at z = -0.76, y = 0.09
    tilt_deg = lerp(70.0, 84.5, p)  # 20° above floor -> 5.5° above floor
    rad = math.radians(tilt_deg)
    ankle_z = -0.76
    ankle_y = 0.10
    pelvis = (0.0, ankle_y + 0.84 * math.cos(rad), ankle_z + 0.84 * math.sin(rad))

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(tilt_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-12.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(4.0, -8.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-4.0, 8.0, p), 0.0),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.12, ankle_y, ankle_z),
        pole_l=(-0.12, 0.02, -0.35),
        ankle_r=(0.12, ankle_y, ankle_z),
        pole_r=(0.12, 0.02, -0.35),
    )
    rots[J["ankle_l"]] = quat_from_euler_xyz(-68.0, 0.0, 0.0)
    rots[J["ankle_r"]] = quat_from_euler_xyz(-68.0, 0.0, 0.0)

    # Hands stay planted firmly on mat; elbows tuck 45° back/out during descent
    hand_l = (-0.28, 0.065, 0.45)
    hand_r = (0.28, 0.065, 0.45)
    pole_l = lerp3((-0.44, 0.28, 0.22), (-0.52, 0.34, 0.14), p)
    pole_r = lerp3((0.44, 0.28, 0.22), (0.52, 0.34, 0.14), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    rots[J["wrist_l"]] = quat_from_euler_xyz(-55.0, 0.0, 0.0)
    rots[J["wrist_r"]] = quat_from_euler_xyz(-55.0, 0.0, 0.0)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 2. Incline Push-Up (incline_push_up)
# ---------------------------------------------------------------------------

def _setup_incline_push_up(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    bench_m, bench_p = build_flat_bench(z_offset=0.0, length=0.92, top_y=0.45)
    for m in plinth_m + bench_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("InclinePushUpBench", bench_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    # Place bench transversely in front of athlete at z = +0.52 (rotated 90° around Y)
    bench_node = builder.add_node(
        GltfNodeSpec(
            "elevated_bench",
            translation=(0.0, 0.0, 0.54),
            rotation=quat_from_euler_xyz(0.0, 90.0, 0.0),
            mesh_index=b_mesh,
        ),
        is_root=True,
    )
    return {"elevated_bench": bench_node}, [
        ("static", plinth_p, None),
        ("extra:elevated_bench", bench_p, None),
    ]


def _pose_incline_push_up(u: float) -> FramePose:
    p = rep_phase(u)
    tilt_deg = lerp(49.0, 65.5, p)  # Steep incline plank (41° -> 24.5° above floor)
    rad = math.radians(tilt_deg)
    ankle_z = -0.68
    ankle_y = 0.09
    pelvis = (0.0, ankle_y + 0.84 * math.cos(rad), ankle_z + 0.84 * math.sin(rad))

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(tilt_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(1.5, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(1.5, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-12.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(3.0, -7.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-3.0, 7.0, p), 0.0),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.13, ankle_y, ankle_z),
        pole_l=(-0.13, 0.20, -0.22),
        ankle_r=(0.13, ankle_y, ankle_z),
        pole_r=(0.13, 0.20, -0.22),
    )
    rots[J["ankle_l"]] = quat_from_euler_xyz(-48.0, 0.0, 0.0)
    rots[J["ankle_r"]] = quat_from_euler_xyz(-48.0, 0.0, 0.0)

    # Hands planted firmly on top surface of elevated bench (y=0.45, z=0.46)
    hand_l = (-0.28, 0.465, 0.46)
    hand_r = (0.28, 0.465, 0.46)
    pole_l = lerp3((-0.44, 0.68, 0.20), (-0.52, 0.64, 0.08), p)
    pole_r = lerp3((0.44, 0.68, 0.20), (0.52, 0.64, 0.08), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    rots[J["wrist_l"]] = quat_from_euler_xyz(-42.0, 0.0, 0.0)
    rots[J["wrist_r"]] = quat_from_euler_xyz(-42.0, 0.0, 0.0)

    return FramePose(
        pelvis,
        rots,
        {"elevated_bench": (0.0, 0.0, 0.54)},
        {"elevated_bench": quat_from_euler_xyz(0.0, 90.0, 0.0)},
    )


# ---------------------------------------------------------------------------
# 3. Flat Dumbbell Bench Press (flat_db_bench_press)
# ---------------------------------------------------------------------------

def _setup_flat_db_bench_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.08)
    bench_m, bench_p = build_flat_bench(z_offset=-0.06, length=1.22, top_y=0.45)
    db_m, db_p = build_hex_dumbbell(0.070, 0.27)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("FlatBench", bench_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("flat_bench", mesh_index=b_mesh), is_root=True)

    db_l = builder.add_node(GltfNodeSpec("db_l", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh))
    db_r = builder.add_node(GltfNodeSpec("db_r", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh))
    builder.nodes[joint_nodes[J["wrist_l"]]].children.append(db_l)
    builder.nodes[joint_nodes[J["wrist_r"]]].children.append(db_r)
    return {}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("joint_8", db_p, J["wrist_l"]),
        ("joint_12", db_p, J["wrist_r"]),
    ]


def _pose_flat_db_bench_press(u: float) -> FramePose:
    p = rep_phase(u)
    # Supine on horizontal flat bench (top y = 0.45); head at -Z, planted feet at +Z
    pelvis = (0.0, 0.56, 0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-88.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-4.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, -6.0, 4.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 6.0, -4.0),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.22, 0.08, 0.60),
        pole_l=(-0.24, 0.56, 0.62),
        ankle_r=(0.22, 0.08, 0.60),
        pole_r=(0.24, 0.56, 0.62),
    )

    # Bottom stretch outside chest -> top converging press over mid-sternum
    hand_l = lerp3((-0.34, 0.72, -0.22), (-0.17, 1.15, -0.24), p)
    hand_r = lerp3((0.34, 0.72, -0.22), (0.17, 1.15, -0.24), p)
    pole_l = lerp3((-0.56, 0.46, -0.10), (-0.42, 0.80, -0.14), p)
    pole_r = lerp3((0.56, 0.46, -0.10), (0.42, 0.80, -0.14), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    rots[J["wrist_l"]] = quat_from_euler_xyz(0.0, 12.0, -8.0)
    rots[J["wrist_r"]] = quat_from_euler_xyz(0.0, -12.0, 8.0)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 4. Barbell Bench Press (barbell_bench_press)
# ---------------------------------------------------------------------------

def _setup_barbell_bench_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.14)
    rack_m, rack_p = build_bench_press_rack_with_bench()
    bar_m, bar_p = build_olympic_barbell()
    for m in plinth_m + rack_m + bar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    r_mesh = builder.add_mesh("BenchPressRack", rack_p)
    b_mesh = builder.add_mesh("OlympicBarbell", bar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("bench_rack", mesh_index=r_mesh), is_root=True)
    bar_node = builder.add_node(
        GltfNodeSpec("barbell", translation=(0.0, 0.74, -0.18), mesh_index=b_mesh),
        is_root=True,
    )
    return {"barbell": bar_node}, [
        ("static", plinth_p, None),
        ("static", rack_p, None),
        ("extra:barbell", bar_p, None),
    ]


def _pose_barbell_bench_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.56, 0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-88.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-5.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, -7.0, 4.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 7.0, -4.0),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.22, 0.08, 0.58),
        pole_l=(-0.24, 0.56, 0.60),
        ankle_r=(0.22, 0.08, 0.58),
        pole_r=(0.24, 0.56, 0.60),
    )

    # Slight J-curve bar path: lower sternum touch -> vertical lockout over shoulders
    bar_pos = lerp3((0.0, 0.72, -0.16), (0.0, 1.15, -0.26), p)
    grip_x = 0.34
    hand_l = (-grip_x, bar_pos[1] - 0.015, bar_pos[2])
    hand_r = (grip_x, bar_pos[1] - 0.015, bar_pos[2])
    pole_l = lerp3((-0.52, 0.45, -0.05), (-0.48, 0.80, -0.16), p)
    pole_r = lerp3((0.52, 0.45, -0.05), (0.48, 0.80, -0.16), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {"barbell": bar_pos}, {})


# ---------------------------------------------------------------------------
# 5. Resistance Band Chest Press (band_chest_press)
# ---------------------------------------------------------------------------

def _setup_band_chest_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    post_m, post_p = build_band_anchor_post(z_pos=-0.82, ring_y=1.24)
    band_m, band_p = build_elastic_band_segment(radius=0.011, material=MAT_EQ_BAND)
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + post_m + band_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    post_mesh = builder.add_mesh("BandAnchorPost", post_p)
    band_mesh = builder.add_mesh("ElasticBandSegment", band_p)
    h_mesh = builder.add_mesh("BandHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("anchor_post", mesh_index=post_mesh), is_root=True)
    bl = builder.add_node(GltfNodeSpec("band_l", mesh_index=band_mesh), is_root=True)
    br = builder.add_node(GltfNodeSpec("band_r", mesh_index=band_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"band_l": bl, "band_r": br, "handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", post_p, None),
        ("extra:band_l", band_p, None),
        ("extra:band_r", band_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_band_chest_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.90, 0.04)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-5.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(-6.0, 6.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(6.0, -6.0, p), 0.0),
    }
    # Athletic split stance bracing against rear band tension
    _standing_legs(pelvis, rots, stance_x=0.16, z_l=0.22, z_r=-0.22)

    hand_l = lerp3((-0.28, 1.24, 0.14), (-0.14, 1.27, 0.56), p)
    hand_r = lerp3((0.28, 1.24, 0.14), (0.14, 1.27, 0.56), p)
    pole_l = lerp3((-0.52, 1.10, -0.10), (-0.42, 1.14, 0.24), p)
    pole_r = lerp3((0.52, 1.10, -0.10), (0.42, 1.14, 0.24), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    anchor = (0.0, 1.24, -0.75)
    ex_t: Dict[str, Vec3] = {"handle_l": hand_l, "handle_r": hand_r}
    ex_r: Dict[str, Quat] = {
        "handle_l": quat_from_euler_xyz(90.0, 0.0, 0.0),
        "handle_r": quat_from_euler_xyz(90.0, 0.0, 0.0),
    }
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("band_l", anchor, hand_l, ex_t, ex_r, ex_s)
    _add_segment_to_pose("band_r", anchor, hand_r, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 6. Parallel Bar Chest Dip (chest_dips)
# ---------------------------------------------------------------------------

def _setup_chest_dips(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.06)
    dip_m, dip_p = build_parallel_dip_station()
    for m in plinth_m + dip_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    d_mesh = builder.add_mesh("ParallelDipStation", dip_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("dip_station", mesh_index=d_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", dip_p, None)]


def _pose_chest_dips(u: float) -> FramePose:
    # p=0: locked top support -> p=1: deep chest-lean dip -> back to top
    p = rep_phase(u)
    pelvis_y = lerp(1.16, 0.84, p)
    pelvis_z = lerp(0.00, -0.05, p)
    pelvis = (0.0, pelvis_y, pelvis_z)
    lean = lerp(18.0, 28.0, p)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean * 0.55, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lean * 0.35, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lean * 0.15, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-12.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(10.0, -6.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(-10.0, 6.0, p)),
    }
    # Knees bent cleanly behind torso so feet stay well above floor
    ankle_y = pelvis_y - 0.50
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.09, ankle_y, pelvis_z - 0.30),
        pole_l=(-0.12, pelvis_y - 0.28, pelvis_z + 0.30),
        ankle_r=(0.09, ankle_y, pelvis_z - 0.30),
        pole_r=(0.12, pelvis_y - 0.28, pelvis_z + 0.30),
    )

    # Hands locked solidly onto parallel bars at x = ±0.29, y = 1.21, z = +0.05
    hand_l = (-0.29, 1.215, 0.05)
    hand_r = (0.29, 1.215, 0.05)
    pole_l = lerp3((-0.36, 1.44, -0.18), (-0.42, 1.42, -0.32), p)
    pole_r = lerp3((0.36, 1.44, -0.18), (0.42, 1.42, -0.32), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 7. Pull-Up (pull_up)
# ---------------------------------------------------------------------------

def _setup_pull_up(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.06)
    rig_m, rig_p = build_pull_up_rig(bar_y=2.18)
    for m in plinth_m + rig_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    r_mesh = builder.add_mesh("PullUpRig", rig_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("pull_up_rig", mesh_index=r_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", rig_p, None)]


def _pose_pull_up(u: float) -> FramePose:
    # p=0: active dead hang -> p=1: chin clearly above bar with chest lifted
    p = rep_phase(u)
    pelvis_y = lerp(1.18, 1.56, p)
    pelvis_z = lerp(0.02, -0.04, p)
    pelvis = (0.0, pelvis_y, pelvis_z)
    chest_lean = lerp(-4.0, -14.0, p)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(chest_lean * 0.4, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(chest_lean * 0.4, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(chest_lean * 0.2, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-4.0, 6.0, p), 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(lerp(-4.0, 6.0, p), 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(-14.0, 8.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(14.0, -8.0, p)),
    }
    # Slight controlled knee tuck so feet hang comfortably clear of the floor
    ankle_y = pelvis_y - 0.62
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.08, ankle_y, pelvis_z - 0.24),
        pole_l=(-0.10, pelvis_y - 0.32, pelvis_z + 0.34),
        ankle_r=(0.08, ankle_y, pelvis_z - 0.24),
        pole_r=(0.10, pelvis_y - 0.32, pelvis_z + 0.34),
    )

    # Hands locked overhand onto overhead pull-up bar at y = 2.16, z = 0.04
    hand_l = (-0.33, 2.16, 0.04)
    hand_r = (0.33, 2.16, 0.04)
    pole_l = lerp3((-0.44, 1.88, 0.16), (-0.46, 1.72, 0.02), p)
    pole_r = lerp3((0.44, 1.88, 0.16), (0.46, 1.72, 0.02), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 8. Assisted Pull-Up (assisted_pull_up)
# ---------------------------------------------------------------------------

def _setup_assisted_pull_up(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.10)
    mach_m, mach_p = build_assisted_pull_up_frame(bar_y=2.18)
    pad_m, pad_p = build_assisted_knee_pad_sled()
    for m in plinth_m + mach_m + pad_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("AssistedPullUpMachine", mach_p)
    k_mesh = builder.add_mesh("CounterweightKneePad", pad_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("assisted_machine", mesh_index=m_mesh), is_root=True)
    pad_node = builder.add_node(
        GltfNodeSpec("knee_pad", translation=(0.0, 0.78, -0.02), mesh_index=k_mesh),
        is_root=True,
    )
    return {"knee_pad": pad_node}, [
        ("static", plinth_p, None),
        ("static", mach_p, None),
        ("extra:knee_pad", pad_p, None),
    ]


def _pose_assisted_pull_up(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_y = lerp(1.18, 1.56, p)
    pelvis_z = lerp(0.02, -0.02, p)
    pelvis = (0.0, pelvis_y, pelvis_z)
    lean = lerp(-3.0, -10.0, p)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lean * 0.2, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-4.0, 4.0, p), 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(lerp(-2.0, 4.0, p), 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(-12.0, 8.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(12.0, -8.0, p)),
    }
    # Kneeling symmetrically on the rising counterweight platform pad
    knee_y = pelvis_y - 0.42
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.11, knee_y + 0.04, pelvis_z - 0.36),
        pole_l=(-0.11, knee_y, pelvis_z + 0.30),
        ankle_r=(0.11, knee_y + 0.04, pelvis_z - 0.36),
        pole_r=(0.11, knee_y, pelvis_z + 0.30),
    )

    hand_l = (-0.31, 2.16, 0.04)
    hand_r = (0.31, 2.16, 0.04)
    pole_l = lerp3((-0.42, 1.88, 0.16), (-0.45, 1.72, 0.04), p)
    pole_r = lerp3((0.42, 1.88, 0.16), (0.45, 1.72, 0.04), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    pad_pos = (0.0, knee_y - 0.02, -0.02)
    return FramePose(pelvis, rots, {"knee_pad": pad_pos}, {})


# ---------------------------------------------------------------------------
# 9. Inverted Bodyweight Row (inverted_row)
# ---------------------------------------------------------------------------

def _setup_inverted_row(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    rack_m, rack_p = build_inverted_row_rack(bar_y=0.98, bar_z=-0.08)
    for m in plinth_m + rack_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    r_mesh = builder.add_mesh("InvertedRowRack", rack_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("row_rack", mesh_index=r_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", rack_p, None)]


def _pose_inverted_row(u: float) -> FramePose:
    # Supine rigid plank beneath bar, hinged about planted heels at z = +0.86, y = 0.08
    p = rep_phase(u)
    tilt_deg = lerp(-72.0, -54.0, p)  # 18° -> 36° above floor as chest pulls up to bar
    rad = math.radians(-tilt_deg)
    heel_z = 0.84
    heel_y = 0.09
    pelvis = (0.0, heel_y + 0.84 * math.cos(rad), heel_z - 0.84 * math.sin(rad))

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(tilt_deg, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(12.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(6.0, -10.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-6.0, 10.0, p), 0.0),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.12, heel_y, heel_z),
        pole_l=(-0.12, 0.45, 0.45),
        ankle_r=(0.12, heel_y, heel_z),
        pole_r=(0.12, 0.45, 0.45),
    )

    # Hands stay locked on horizontal bar at y=0.965, z=-0.08
    hand_l = (-0.29, 0.965, -0.08)
    hand_r = (0.29, 0.965, -0.08)
    pole_l = lerp3((-0.38, 0.66, -0.14), (-0.48, 0.56, -0.22), p)
    pole_r = lerp3((0.38, 0.66, -0.14), (0.48, 0.56, -0.22), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 10. Single-Arm Dumbbell Row (single_arm_db_row)
# ---------------------------------------------------------------------------

def _setup_single_arm_db_row(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    bench_m, bench_p = build_flat_bench(z_offset=0.04, length=1.18, top_y=0.45)
    db_m, db_p = build_hex_dumbbell(0.072, 0.28)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("RowFlatBench", bench_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    # Offset flat bench to -X so left knee + left hand rest centrally on pad while right arm rows freely
    bench_node = builder.add_node(
        GltfNodeSpec("row_bench", translation=(-0.17, 0.0, 0.0), mesh_index=b_mesh),
        is_root=True,
    )
    db_r = builder.add_node(
        GltfNodeSpec(
            "dumbbell_right",
            translation=(0.0, -0.045, 0.015),
            rotation=quat_from_euler_xyz(0.0, 90.0, 0.0),
            mesh_index=db_mesh,
        )
    )
    builder.nodes[joint_nodes[J["wrist_r"]]].children.append(db_r)
    return {"row_bench": bench_node}, [
        ("static", plinth_p, None),
        ("extra:row_bench", bench_p, None),
        ("joint_12_rotY90", db_p, J["wrist_r"]),
    ]


def _pose_single_arm_db_row(u: float) -> FramePose:
    p = rep_phase(u)
    # Three-point braced row: left knee & left hand on bench (x=-0.17, y=0.45); right foot braced on floor
    pelvis = (0.04, 0.78, -0.26)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(76.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(4.0, lerp(0.0, -4.0, p), 0.0),
        J["spine_upper"]: quat_from_euler_xyz(4.0, lerp(2.0, -6.0, p), 0.0),
        J["neck"]: quat_from_euler_xyz(-34.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-18.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(6.0, -10.0, p), lerp(-6.0, 8.0, p)),
    }
    # Left leg kneeling on bench (knee at -0.17, 0.48, -0.16; ankle behind on bench pad)
    # Right leg planted firmly on studio floor to the right
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.17, 0.48, -0.52),
        pole_l=(-0.17, 0.46, 0.25),
        ankle_r=(0.28, 0.08, -0.34),
        pole_r=(0.30, 0.50, 0.12),
    )

    # Left support hand planted solidly on bench pad; right hand rows dumbbell back toward right hip
    hand_l = (-0.17, 0.465, 0.34)
    pole_l = (-0.24, 0.68, 0.16)
    hand_r = lerp3((0.26, 0.39, 0.26), (0.26, 0.74, -0.02), p)
    pole_r = lerp3((0.32, 0.66, 0.18), (0.36, 1.00, -0.14), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    rots[J["wrist_l"]] = quat_from_euler_xyz(-55.0, 0.0, 0.0)
    return FramePose(pelvis, rots, {"row_bench": (-0.17, 0.0, 0.0)}, {})


# ---------------------------------------------------------------------------
# 11. Barbell Bent-Over Row (barbell_bent_over_row)
# ---------------------------------------------------------------------------

def _setup_barbell_bent_over_row(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.10)
    bar_m, bar_p = build_olympic_barbell()
    for m in plinth_m + bar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("OlympicBarbell", bar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    bar_node = builder.add_node(
        GltfNodeSpec("barbell", translation=(0.0, 0.56, 0.29), mesh_index=b_mesh),
        is_root=True,
    )
    return {"barbell": bar_node}, [
        ("static", plinth_p, None),
        ("extra:barbell", bar_p, None),
    ]


def _pose_barbell_bent_over_row(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.85, -0.12)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(48.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, -2.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-24.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(6.0, -10.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-6.0, 10.0, p), 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.155, z_l=0.04, z_r=0.04)

    # Pull barbell from below knees straight back into lower ribcage / upper abdomen
    bar_pos = lerp3((0.0, 0.56, 0.30), (0.0, 0.86, 0.14), p)
    grip_x = 0.28
    hand_l = (-grip_x, bar_pos[1] + 0.015, bar_pos[2])
    hand_r = (grip_x, bar_pos[1] + 0.015, bar_pos[2])
    pole_l = lerp3((-0.34, 0.88, 0.14), (-0.38, 1.18, -0.08), p)
    pole_r = lerp3((0.34, 0.88, 0.14), (0.38, 1.18, -0.08), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {"barbell": bar_pos}, {})


# ---------------------------------------------------------------------------
# 12. Resistance Band Seated Row (band_seated_row)
# ---------------------------------------------------------------------------

def _setup_band_seated_row(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    mat_m, mat_p = build_floor_exercise_mat()
    post_m, post_p = build_band_anchor_post(z_pos=0.86, ring_y=0.46)
    band_m, band_p = build_elastic_band_segment(radius=0.011, material=MAT_EQ_BAND)
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + mat_m + post_m + band_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorMat", mat_p)
    post_mesh = builder.add_mesh("BandAnchorPost", post_p)
    band_mesh = builder.add_mesh("ElasticBandSegment", band_p)
    h_mesh = builder.add_mesh("BandHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("anchor_post", mesh_index=post_mesh), is_root=True)
    bl = builder.add_node(GltfNodeSpec("band_l", mesh_index=band_mesh), is_root=True)
    br = builder.add_node(GltfNodeSpec("band_r", mesh_index=band_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"band_l": bl, "band_r": br, "handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", mat_p, None),
        ("static", post_p, None),
        ("extra:band_l", band_p, None),
        ("extra:band_r", band_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_band_seated_row(u: float) -> FramePose:
    p = rep_phase(u)
    # Seated on floor mat facing front anchor post with knees softly bent
    pelvis = (0.0, 0.16, -0.22)
    lean = lerp(8.0, -5.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lean * 0.2, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-lean * 0.5, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(8.0, -10.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-8.0, 10.0, p), 0.0),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.13, 0.10, 0.56),
        pole_l=(-0.14, 0.50, 0.22),
        ankle_r=(0.13, 0.10, 0.56),
        pole_r=(0.14, 0.50, 0.22),
    )

    hand_l = lerp3((-0.14, 0.52, 0.34), (-0.22, 0.48, -0.08), p)
    hand_r = lerp3((0.14, 0.52, 0.34), (0.22, 0.48, -0.08), p)
    pole_l = lerp3((-0.26, 0.44, 0.10), (-0.34, 0.42, -0.44), p)
    pole_r = lerp3((0.26, 0.44, 0.10), (0.34, 0.42, -0.44), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    anchor = (0.0, 0.46, 0.79)
    ex_t: Dict[str, Vec3] = {"handle_l": hand_l, "handle_r": hand_r}
    ex_r: Dict[str, Quat] = {
        "handle_l": quat_from_euler_xyz(90.0, 0.0, 0.0),
        "handle_r": quat_from_euler_xyz(90.0, 0.0, 0.0),
    }
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("band_l", anchor, hand_l, ex_t, ex_r, ex_s)
    _add_segment_to_pose("band_r", anchor, hand_r, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 13. Resistance Band Lat Pulldown (band_lat_pulldown)
# ---------------------------------------------------------------------------

def _setup_band_lat_pulldown(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.10)
    rig_m, rig_p = build_pull_up_rig(bar_y=2.12)
    mat_m, mat_p = build_floor_exercise_mat()
    band_m, band_p = build_elastic_band_segment(radius=0.011, material=MAT_EQ_BAND)
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + rig_m + mat_m + band_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    r_mesh = builder.add_mesh("PullUpAnchorRig", rig_p)
    m_mesh = builder.add_mesh("FloorMat", mat_p)
    band_mesh = builder.add_mesh("ElasticBandSegment", band_p)
    h_mesh = builder.add_mesh("BandHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("pull_up_anchor", mesh_index=r_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    bl = builder.add_node(GltfNodeSpec("band_l", mesh_index=band_mesh), is_root=True)
    br = builder.add_node(GltfNodeSpec("band_r", mesh_index=band_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {"band_l": bl, "band_r": br, "handle_l": hl, "handle_r": hr}, [
        ("static", plinth_p, None),
        ("static", rig_p, None),
        ("static", mat_p, None),
        ("extra:band_l", band_p, None),
        ("extra:band_r", band_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_band_lat_pulldown(u: float) -> FramePose:
    p = rep_phase(u)
    # Tall kneeling on floor mat directly beneath overhead pull-up bar anchor
    pelvis = (0.0, 0.54, 0.02)
    lean = lerp(-4.0, -13.0, p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lean * 0.4, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lean * 0.2, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-6.0, 6.0, p), 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(-12.0, 8.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(12.0, -8.0, p)),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.14, 0.08, -0.34),
        pole_l=(-0.14, 0.14, 0.32),
        ankle_r=(0.14, 0.08, -0.34),
        pole_r=(0.14, 0.14, 0.32),
    )

    hand_l = lerp3((-0.24, 1.50, 0.12), (-0.34, 0.96, 0.10), p)
    hand_r = lerp3((0.24, 1.50, 0.12), (0.34, 0.96, 0.10), p)
    pole_l = lerp3((-0.40, 1.24, 0.18), (-0.42, 0.68, -0.02), p)
    pole_r = lerp3((0.40, 1.24, 0.18), (0.42, 0.68, -0.02), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    anchor_l = (-0.18, 2.11, 0.04)
    anchor_r = (0.18, 2.11, 0.04)
    ex_t: Dict[str, Vec3] = {"handle_l": hand_l, "handle_r": hand_r}
    ex_r: Dict[str, Quat] = {
        "handle_l": quat_from_euler_xyz(0.0, 0.0, 0.0),
        "handle_r": quat_from_euler_xyz(0.0, 0.0, 0.0),
    }
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("band_l", anchor_l, hand_l, ex_t, ex_r, ex_s)
    _add_segment_to_pose("band_r", anchor_r, hand_r, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 14. Straight-Arm Cable Pulldown (straight_arm_cable_pulldown)
# ---------------------------------------------------------------------------

def _setup_straight_arm_cable_pulldown(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    tower_m, tower_p = build_single_cable_tower(z_offset=0.76, pulley_y=1.94)
    bar_m, bar_p = build_straight_cable_bar(width=0.52)
    cab_m, cab_p = build_elastic_band_segment(radius=0.006, material=MAT_EQ_CABLE)
    for m in plinth_m + tower_m + bar_m + cab_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("SingleCableTower", tower_p)
    b_mesh = builder.add_mesh("StraightCableBar", bar_p)
    c_mesh = builder.add_mesh("SteelCable", cab_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    bar_node = builder.add_node(GltfNodeSpec("cable_bar", translation=(0.0, 1.54, 0.44), mesh_index=b_mesh), is_root=True)
    cab_node = builder.add_node(GltfNodeSpec("cable_line", mesh_index=c_mesh), is_root=True)
    return {"cable_bar": bar_node, "cable_line": cab_node}, [
        ("static", plinth_p, None),
        ("static", tower_p, None),
        ("extra:cable_bar", bar_p, None),
        ("extra:cable_line", cab_p, None),
    ]


def _pose_straight_arm_cable_pulldown(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.90, -0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(24.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, -4.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(-8.0, 8.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(8.0, -8.0, p)),
    }
    _standing_legs(pelvis, rots, stance_x=0.145, z_l=-0.06, z_r=-0.06)

    # Long straight-arm arc sweeping from eye height down to front of thighs
    arc_ang = lerp(math.radians(26.0), math.radians(-64.0), p)
    sh_y = 1.36
    sh_z = 0.08
    arm_r = 0.50
    bar_y = sh_y + arm_r * math.sin(arc_ang)
    bar_z = sh_z + arm_r * math.cos(arc_ang)
    bar_pos = (0.0, bar_y, bar_z)

    hand_l = (-0.23, bar_y, bar_z)
    hand_r = (0.23, bar_y, bar_z)
    pole_l = (-0.30, bar_y - 0.08, bar_z - 0.14)
    pole_r = (0.30, bar_y - 0.08, bar_z - 0.14)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    ex_t: Dict[str, Vec3] = {"cable_bar": bar_pos}
    ex_r: Dict[str, Quat] = {}
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("cable_line", (0.0, 1.94, 0.58), (0.0, bar_y + 0.025, bar_z), ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 15. Standing Barbell Overhead Press (standing_barbell_ohp)
# ---------------------------------------------------------------------------

def _setup_standing_barbell_ohp(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.02)
    bar_m, bar_p = build_olympic_barbell()
    for m in plinth_m + bar_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("OlympicBarbell", bar_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    bar_node = builder.add_node(
        GltfNodeSpec("barbell", translation=(0.0, 1.39, 0.14), mesh_index=b_mesh),
        is_root=True,
    )
    return {"barbell": bar_node}, [
        ("static", plinth_p, None),
        ("extra:barbell", bar_p, None),
    ]


def _pose_standing_barbell_ohp(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.93, 0.0)
    # Subtle head-clear-and-push-through window as barbell passes brow
    clear_bump = math.sin(math.pi * p)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-3.0 * clear_bump, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-4.0 * clear_bump, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-10.0 * clear_bump, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-6.0 * clear_bump, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(4.0, -12.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(-4.0, 12.0, p)),
    }
    _standing_legs(pelvis, rots, stance_x=0.145)

    bar_pos = lerp3((0.0, 1.38, 0.15), (0.0, 1.89, 0.02), p)
    grip_x = 0.27
    hand_l = (-grip_x, bar_pos[1] - 0.015, bar_pos[2])
    hand_r = (grip_x, bar_pos[1] - 0.015, bar_pos[2])
    # Elbows stacked slightly in front of bar at rack, tracking vertically overhead
    pole_l = lerp3((-0.34, 1.10, 0.26), (-0.36, 1.62, 0.04), p)
    pole_r = lerp3((0.34, 1.10, 0.26), (0.36, 1.62, 0.04), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {"barbell": bar_pos}, {})


# ---------------------------------------------------------------------------
# 16. Arnold Dumbbell Press (arnold_db_press)
# ---------------------------------------------------------------------------

def _setup_arnold_db_press(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.02)
    bench_m, bench_p = build_incline_bench(78.0)
    db_m, db_p = build_hex_dumbbell(0.066, 0.25)
    for m in plinth_m + bench_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("SeatedPressBench", bench_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("seated_bench", mesh_index=b_mesh), is_root=True)

    db_l = builder.add_node(GltfNodeSpec("db_l", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh))
    db_r = builder.add_node(GltfNodeSpec("db_r", translation=(0.0, -0.045, 0.015), mesh_index=db_mesh))
    builder.nodes[joint_nodes[J["wrist_l"]]].children.append(db_l)
    builder.nodes[joint_nodes[J["wrist_r"]]].children.append(db_r)
    return {}, [
        ("static", plinth_p, None),
        ("static", bench_p, None),
        ("joint_8", db_p, J["wrist_l"]),
        ("joint_12", db_p, J["wrist_r"]),
    ]


def _pose_arnold_db_press(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.56, 0.06)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(6.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(6.0, -4.0, p), lerp(2.0, -10.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-6.0, 4.0, p), lerp(-2.0, 10.0, p)),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.18, 0.085, 0.46),
        pole_l=(-0.22, 0.56, 0.78),
        ankle_r=(0.18, 0.085, 0.46),
        pole_r=(0.22, 0.56, 0.78),
    )

    # Signature Arnold trajectory: supinated front-of-face start -> sweep wide open -> overhead press!
    open_arc = math.sin(math.pi * p)
    hand_l = (
        lerp(-0.15, -0.20, p) - 0.16 * open_arc,
        lerp(1.08, 1.54, p),
        lerp(0.24, -0.02, p) + 0.04 * (1.0 - p),
    )
    hand_r = (
        lerp(0.15, 0.20, p) + 0.16 * open_arc,
        lerp(1.08, 1.54, p),
        lerp(0.24, -0.02, p) + 0.04 * (1.0 - p),
    )
    pole_l = (
        lerp(-0.22, -0.36, p) - 0.24 * open_arc,
        lerp(0.84, 1.28, p),
        lerp(0.32, -0.04, p),
    )
    pole_r = (
        lerp(0.22, 0.36, p) + 0.24 * open_arc,
        lerp(0.84, 1.28, p),
        lerp(0.32, -0.04, p),
    )
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    # 160° progressive pronation twist on wrists during Arnold press
    twist = lerp(155.0, 0.0, p)
    rots[J["wrist_l"]] = quat_from_euler_xyz(0.0, twist, 0.0)
    rots[J["wrist_r"]] = quat_from_euler_xyz(0.0, -twist, 0.0)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 17. Pike Push-Up (pike_push_up)
# ---------------------------------------------------------------------------

def _setup_pike_push_up(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.12)
    mat_m, mat_p = build_floor_exercise_mat()
    for m in plinth_m + mat_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    m_mesh = builder.add_mesh("FloorExerciseMat", mat_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("floor_mat", mesh_index=m_mesh), is_root=True)
    return {}, [("static", plinth_p, None), ("static", mat_p, None)]


def _pose_pike_push_up(u: float) -> FramePose:
    # Inverted-V pike posture: hips high, torso angled steeply down toward hands,
    # head dips forward ahead of hands in a vertical-pressing shoulder arc!
    p = rep_phase(u)
    pelvis = lerp3((0.0, 0.84, -0.18), (0.0, 0.72, -0.04), p)
    torso_pitch = lerp(132.0, 144.0, p)

    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(torso_pitch, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-8.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, 0.0, lerp(-8.0, 6.0, p)),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, 0.0, lerp(8.0, -6.0, p)),
    }
    _solve_both_legs(
        pelvis,
        rots,
        ankle_l=(-0.14, 0.085, -0.58),
        pole_l=(-0.15, 0.44, -0.18),
        ankle_r=(0.14, 0.085, -0.58),
        pole_r=(0.15, 0.44, -0.18),
    )
    rots[J["ankle_l"]] = quat_from_euler_xyz(-44.0, 0.0, 0.0)
    rots[J["ankle_r"]] = quat_from_euler_xyz(-44.0, 0.0, 0.0)

    # Hands planted firmly on mat; elbows bend back/out at 45° while head moves forward
    hand_l = (-0.27, 0.065, 0.34)
    hand_r = (0.27, 0.065, 0.34)
    pole_l = lerp3((-0.44, 0.38, 0.14), (-0.50, 0.34, 0.04), p)
    pole_r = lerp3((0.44, 0.38, 0.14), (0.50, 0.34, 0.04), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    rots[J["wrist_l"]] = quat_from_euler_xyz(-55.0, 0.0, 0.0)
    rots[J["wrist_r"]] = quat_from_euler_xyz(-55.0, 0.0, 0.0)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 18. Cable Face Pull (cable_face_pull)
# ---------------------------------------------------------------------------

def _setup_cable_face_pull(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    tower_m, tower_p = build_single_cable_tower(z_offset=0.78, pulley_y=1.52)
    rope_m, rope_p = build_triceps_rope_handle()
    cab_m, cab_p = build_elastic_band_segment(radius=0.006, material=MAT_EQ_CABLE)
    for m in plinth_m + tower_m + rope_m + cab_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("SingleCableTower", tower_p)
    r_mesh = builder.add_mesh("FacePullRope", rope_p)
    c_mesh = builder.add_mesh("SteelCable", cab_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    rope_node = builder.add_node(
        GltfNodeSpec("rope_handle", translation=(0.0, 1.50, 0.44), mesh_index=r_mesh),
        is_root=True,
    )
    cab_node = builder.add_node(GltfNodeSpec("cable_line", mesh_index=c_mesh), is_root=True)
    return {"rope_handle": rope_node, "cable_line": cab_node}, [
        ("static", plinth_p, None),
        ("static", tower_p, None),
        ("extra:rope_handle", rope_p, None),
        ("extra:cable_line", cab_p, None),
    ]


def _pose_cable_face_pull(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.91, -0.10)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-5.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, -6.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(4.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(6.0, -10.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-6.0, 10.0, p), 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.15, z_l=0.14, z_r=-0.22)

    # Pull rope cleanly to brow/temple height with crisp external rotation outside ears
    rope_pos = lerp3((0.0, 1.48, 0.44), (0.0, 1.49, 0.26), p)
    spread_x = lerp(0.11, 0.27, p)
    hand_l = (-spread_x, lerp(1.44, 1.50, p), lerp(0.42, 0.14, p))
    hand_r = (spread_x, lerp(1.44, 1.50, p), lerp(0.42, 0.14, p))
    # Elbows stay high and pull straight back at shoulder level
    pole_l = lerp3((-0.34, 1.36, 0.16), (-0.54, 1.38, -0.20), p)
    pole_r = lerp3((0.34, 1.36, 0.16), (0.54, 1.38, -0.20), p)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    ex_t: Dict[str, Vec3] = {"rope_handle": rope_pos}
    ex_r: Dict[str, Quat] = {"rope_handle": quat_from_euler_xyz(90.0, 0.0, 0.0)}
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("cable_line", (0.0, 1.52, 0.60), rope_pos, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 19. Resistance Band Pull-Apart (band_pull_apart)
# ---------------------------------------------------------------------------

def _setup_band_pull_apart(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(0.98)
    band_m, band_p = build_elastic_band_segment(radius=0.012, material=MAT_EQ_BAND)
    for m in plinth_m + band_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    b_mesh = builder.add_mesh("HorizontalBand", band_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    b_node = builder.add_node(GltfNodeSpec("band_span", mesh_index=b_mesh), is_root=True)
    return {"band_span": b_node}, [
        ("static", plinth_p, None),
        ("extra:band_span", band_p, None),
    ]


def _pose_band_pull_apart(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.93, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-1.5, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, -5.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(8.0, -12.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-8.0, 12.0, p), 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.14)

    # Horizontal abduction sweep from straight ahead to full chest-touch spread (z >= 0.18 clears sternum cleanly)
    ang = lerp(math.radians(8.0), math.radians(66.0), p)
    reach = 0.51
    sh_x = 0.215
    hand_y = 1.37
    hand_z = max(0.185, reach * math.cos(ang))
    hand_l = (-sh_x - reach * math.sin(ang), hand_y, hand_z)
    hand_r = (sh_x + reach * math.sin(ang), hand_y, hand_z)
    pole_l = (-sh_x - 0.30 * math.sin(ang) - 0.14, hand_y - 0.06, 0.22 * math.cos(ang) - 0.08)
    pole_r = (sh_x + 0.30 * math.sin(ang) + 0.14, hand_y - 0.06, 0.22 * math.cos(ang) - 0.08)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    ex_t: Dict[str, Vec3] = {}
    ex_r: Dict[str, Quat] = {}
    ex_s: Dict[str, Vec3] = {}
    # Stretch band directly hand-to-hand cleanly across the front of the chest
    _add_segment_to_pose("band_span", hand_l, hand_r, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 20. Bent-Over Dumbbell Rear Delt Fly (bent_over_db_rear_delt_fly)
# ---------------------------------------------------------------------------

def _setup_bent_over_db_rear_delt_fly(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.04)
    db_m, db_p = build_hex_dumbbell(0.058, 0.23)
    for m in plinth_m + db_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    db_mesh = builder.add_mesh("HexDumbbell", db_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    db_l = builder.add_node(
        GltfNodeSpec("db_l", translation=(0.0, -0.045, 0.015), rotation=quat_from_euler_xyz(0.0, 90.0, 0.0), mesh_index=db_mesh)
    )
    db_r = builder.add_node(
        GltfNodeSpec("db_r", translation=(0.0, -0.045, 0.015), rotation=quat_from_euler_xyz(0.0, 90.0, 0.0), mesh_index=db_mesh)
    )
    builder.nodes[joint_nodes[J["wrist_l"]]].children.append(db_l)
    builder.nodes[joint_nodes[J["wrist_r"]]].children.append(db_r)
    return {}, [
        ("static", plinth_p, None),
        ("joint_8_rotY90", db_p, J["wrist_l"]),
        ("joint_12_rotY90", db_p, J["wrist_r"]),
    ]


def _pose_bent_over_db_rear_delt_fly(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.84, -0.14)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(58.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(8.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, -3.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-26.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(-16.0, 0.0, 0.0),
        J["clavicle_l"]: quat_from_euler_xyz(0.0, lerp(6.0, -10.0, p), 0.0),
        J["clavicle_r"]: quat_from_euler_xyz(0.0, lerp(-6.0, 10.0, p), 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.15, z_l=0.04, z_r=0.04)

    # Wide lateral reverse-fly arc with soft elbow bend
    ang = lerp(math.radians(-78.0), math.radians(-4.0), p)
    sh_x = 0.215
    sh_y = 1.07
    sh_z = 0.28
    arm_r = 0.49
    hand_l = (-sh_x - arm_r * math.cos(ang), sh_y + arm_r * math.sin(ang), sh_z + lerp(0.04, -0.02, p))
    hand_r = (sh_x + arm_r * math.cos(ang), sh_y + arm_r * math.sin(ang), sh_z + lerp(0.04, -0.02, p))
    pole_l = (hand_l[0] * 0.65 - 0.14, hand_l[1] + 0.12, sh_z - 0.14)
    pole_r = (hand_r[0] * 0.65 + 0.14, hand_r[1] + 0.12, sh_z - 0.14)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {}, {})


# ---------------------------------------------------------------------------
# 21. EZ-Bar Bicep Curl (ez_bar_bicep_curl)
# ---------------------------------------------------------------------------

def _setup_ez_bar_bicep_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(0.98)
    ez_m, ez_p = build_ez_curl_bar()
    for m in plinth_m + ez_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    e_mesh = builder.add_mesh("EzCurlBar", ez_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    bar_node = builder.add_node(
        GltfNodeSpec("ez_bar", translation=(0.0, 0.87, 0.11), mesh_index=e_mesh),
        is_root=True,
    )
    return {"ez_bar": bar_node}, [
        ("static", plinth_p, None),
        ("extra:ez_bar", ez_p, None),
    ]


def _pose_ez_bar_bicep_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.93, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-1.5, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-1.5, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.14)

    # Strict circular curl arc about pinned elbows (y=1.11, z=0.02)
    ang = lerp(math.radians(-76.0), math.radians(58.0), p)
    forearm_r = 0.255
    el_y = 1.11
    el_z = 0.02
    bar_y = el_y + forearm_r * math.sin(ang)
    bar_z = el_z + forearm_r * math.cos(ang)
    bar_pos = (0.0, bar_y, bar_z)

    hand_l = (-0.22, bar_y, bar_z)
    hand_r = (0.22, bar_y, bar_z)
    pole_l = (-0.25, 1.04, -0.26)
    pole_r = (0.25, 1.04, -0.26)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)
    return FramePose(pelvis, rots, {"ez_bar": bar_pos}, {})


# ---------------------------------------------------------------------------
# 22. Cable Bicep Curl (cable_bicep_curl)
# ---------------------------------------------------------------------------

def _setup_cable_bicep_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(1.16)
    tower_m, tower_p = build_single_cable_tower(z_offset=0.78, pulley_y=0.16)
    bar_m, bar_p = build_straight_cable_bar(width=0.48)
    cab_m, cab_p = build_elastic_band_segment(radius=0.006, material=MAT_EQ_CABLE)
    for m in plinth_m + tower_m + bar_m + cab_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    t_mesh = builder.add_mesh("SingleCableTower", tower_p)
    b_mesh = builder.add_mesh("StraightCableBar", bar_p)
    c_mesh = builder.add_mesh("SteelCable", cab_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("cable_tower", mesh_index=t_mesh), is_root=True)
    bar_node = builder.add_node(GltfNodeSpec("cable_bar", translation=(0.0, 0.88, 0.14), mesh_index=b_mesh), is_root=True)
    cab_node = builder.add_node(GltfNodeSpec("cable_line", mesh_index=c_mesh), is_root=True)
    return {"cable_bar": bar_node, "cable_line": cab_node}, [
        ("static", plinth_p, None),
        ("static", tower_p, None),
        ("extra:cable_bar", bar_p, None),
        ("extra:cable_line", cab_p, None),
    ]


def _pose_cable_bicep_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.93, -0.10)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-2.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-1.5, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-1.5, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.145, z_l=-0.06, z_r=-0.12)

    ang = lerp(math.radians(-68.0), math.radians(60.0), p)
    forearm_r = 0.255
    el_y = 1.11
    el_z = -0.06
    bar_y = el_y + forearm_r * math.sin(ang)
    bar_z = el_z + forearm_r * math.cos(ang)
    bar_pos = (0.0, bar_y, bar_z)

    hand_l = (-0.21, bar_y, bar_z)
    hand_r = (0.21, bar_y, bar_z)
    pole_l = (-0.25, 1.04, -0.34)
    pole_r = (0.25, 1.04, -0.34)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    ex_t: Dict[str, Vec3] = {"cable_bar": bar_pos}
    ex_r: Dict[str, Quat] = {}
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("cable_line", (0.0, 0.16, 0.60), bar_pos, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# 23. Resistance Band Bicep Curl (band_bicep_curl)
# ---------------------------------------------------------------------------

def _setup_band_bicep_curl(builder: GltfBuilder, joint_nodes: List[int]):
    plinth_m, plinth_p = build_studio_plinth(0.98)
    band_m, band_p = build_elastic_band_segment(radius=0.011, material=MAT_EQ_BAND)
    hdl_m, hdl_p = build_cable_d_handle()
    for m in plinth_m + band_m + hdl_m:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", plinth_p)
    band_mesh = builder.add_mesh("ElasticBandSegment", band_p)
    h_mesh = builder.add_mesh("BandHandle", hdl_p)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    bl = builder.add_node(GltfNodeSpec("band_l", mesh_index=band_mesh), is_root=True)
    br = builder.add_node(GltfNodeSpec("band_r", mesh_index=band_mesh), is_root=True)
    bb = builder.add_node(GltfNodeSpec("band_base", mesh_index=band_mesh), is_root=True)
    hl = builder.add_node(GltfNodeSpec("handle_l", mesh_index=h_mesh), is_root=True)
    hr = builder.add_node(GltfNodeSpec("handle_r", mesh_index=h_mesh), is_root=True)
    return {
        "band_l": bl,
        "band_r": br,
        "band_base": bb,
        "handle_l": hl,
        "handle_r": hr,
    }, [
        ("static", plinth_p, None),
        ("extra:band_l", band_p, None),
        ("extra:band_r", band_p, None),
        ("extra:band_base", band_p, None),
        ("extra:handle_l", hdl_p, None),
        ("extra:handle_r", hdl_p, None),
    ]


def _pose_band_bicep_curl(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis = (0.0, 0.93, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(-1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-1.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["head"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
    }
    _standing_legs(pelvis, rots, stance_x=0.15)

    ang = lerp(math.radians(-76.0), math.radians(60.0), p)
    forearm_r = 0.255
    el_y = 1.11
    el_z = 0.02
    hand_y = el_y + forearm_r * math.sin(ang)
    hand_z = el_z + forearm_r * math.cos(ang)
    hand_l = (-0.25, hand_y, hand_z)
    hand_r = (0.25, hand_y, hand_z)
    pole_l = (-0.27, 1.04, -0.26)
    pole_r = (0.27, 1.04, -0.26)
    _solve_both_arms(pelvis, rots, hand_l, pole_l, hand_r, pole_r)

    foot_l = (-0.16, 0.045, 0.04)
    foot_r = (0.16, 0.045, 0.04)
    grip_l = (hand_l[0], hand_l[1] - 0.025, hand_l[2])
    grip_r = (hand_r[0], hand_r[1] - 0.025, hand_r[2])
    ex_t: Dict[str, Vec3] = {"handle_l": grip_l, "handle_r": grip_r}
    ex_r: Dict[str, Quat] = {
        "handle_l": quat_from_euler_xyz(180.0, 90.0, 0.0),
        "handle_r": quat_from_euler_xyz(180.0, 90.0, 0.0),
    }
    ex_s: Dict[str, Vec3] = {}
    _add_segment_to_pose("band_l", foot_l, grip_l, ex_t, ex_r, ex_s)
    _add_segment_to_pose("band_r", foot_r, grip_r, ex_t, ex_r, ex_s)
    _add_segment_to_pose("band_base", foot_l, foot_r, ex_t, ex_r, ex_s)
    return FramePose(pelvis, rots, ex_t, ex_r, ex_s)


# ---------------------------------------------------------------------------
# Stage C Master Recipe Registry (All 23 Priority Stage C Exercises)
# ---------------------------------------------------------------------------

STAGE_C_RECIPES: List[PilotExerciseRecipe] = [
    PilotExerciseRecipe(
        exercise_id="push_up",
        display_name="Standard Push-Up",
        major_group="Chest",
        glb_filename="push_up.glb",
        thumbnail_filename="thumb_ex_push_up.png",
        clip_name="PushUp_Loop",
        duration_sec=2.6,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=44.0, thumb_pitch=18.0, thumb_dist=2.30, thumb_target_y=0.30, thumb_u=0.45,
        camera_target_y=0.34,
        setup_equipment=_setup_push_up,
        pose_at=_pose_push_up,
    ),
    PilotExerciseRecipe(
        exercise_id="incline_push_up",
        display_name="Incline Push-Up",
        major_group="Chest",
        glb_filename="incline_push_up.glb",
        thumbnail_filename="thumb_ex_incline_push_up.png",
        clip_name="InclinePushUp_Loop",
        duration_sec=2.6,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=48.0, thumb_pitch=16.0, thumb_dist=2.35, thumb_target_y=0.52, thumb_u=0.45,
        camera_target_y=0.56,
        setup_equipment=_setup_incline_push_up,
        pose_at=_pose_incline_push_up,
    ),
    PilotExerciseRecipe(
        exercise_id="flat_db_bench_press",
        display_name="Flat Dumbbell Bench Press",
        major_group="Chest",
        glb_filename="flat_db_bench_press.glb",
        thumbnail_filename="thumb_ex_flat_db_bench_press.png",
        clip_name="FlatDbBenchPress_Loop",
        duration_sec=3.0,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=42.0, thumb_pitch=18.0, thumb_dist=2.35, thumb_target_y=0.68, thumb_u=0.46,
        camera_target_y=0.68,
        setup_equipment=_setup_flat_db_bench_press,
        pose_at=_pose_flat_db_bench_press,
    ),
    PilotExerciseRecipe(
        exercise_id="barbell_bench_press",
        display_name="Barbell Bench Press",
        major_group="Chest",
        glb_filename="barbell_bench_press.glb",
        thumbnail_filename="thumb_ex_barbell_bench_press.png",
        clip_name="BarbellBenchPress_Loop",
        duration_sec=3.1,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=42.0, thumb_pitch=18.0, thumb_dist=2.48, thumb_target_y=0.72, thumb_u=0.46,
        camera_target_y=0.72,
        setup_equipment=_setup_barbell_bench_press,
        pose_at=_pose_barbell_bench_press,
    ),
    PilotExerciseRecipe(
        exercise_id="band_chest_press",
        display_name="Resistance Band Chest Press",
        major_group="Chest",
        glb_filename="band_chest_press.glb",
        thumbnail_filename="thumb_ex_band_chest_press.png",
        clip_name="BandChestPress_Loop",
        duration_sec=2.8,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=44.0, thumb_pitch=12.0, thumb_dist=2.55, thumb_target_y=0.96, thumb_u=0.46,
        camera_target_y=0.96,
        setup_equipment=_setup_band_chest_press,
        pose_at=_pose_band_chest_press,
    ),
    PilotExerciseRecipe(
        exercise_id="chest_dips",
        display_name="Parallel Bar Chest Dip",
        major_group="Chest",
        glb_filename="chest_dips.glb",
        thumbnail_filename="thumb_ex_chest_dips.png",
        clip_name="ChestDips_Loop",
        duration_sec=2.9,
        primary_materials={"chest": "mat_muscle_primary_chest"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "front_delts": "mat_muscle_secondary_front_delts"},
        thumb_yaw=40.0, thumb_pitch=14.0, thumb_dist=2.45, thumb_target_y=0.98, thumb_u=0.46,
        camera_target_y=0.98,
        setup_equipment=_setup_chest_dips,
        pose_at=_pose_chest_dips,
    ),
    PilotExerciseRecipe(
        exercise_id="pull_up",
        display_name="Pull-Up",
        major_group="Back",
        glb_filename="pull_up.glb",
        thumbnail_filename="thumb_ex_pull_up.png",
        clip_name="PullUp_Loop",
        duration_sec=3.0,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={"biceps": "mat_muscle_secondary_biceps", "mid_back": "mat_muscle_secondary_upper_back"},
        thumb_yaw=34.0, thumb_pitch=10.0, thumb_dist=2.75, thumb_target_y=1.28, thumb_u=0.46,
        camera_target_y=1.26,
        setup_equipment=_setup_pull_up,
        pose_at=_pose_pull_up,
    ),
    PilotExerciseRecipe(
        exercise_id="assisted_pull_up",
        display_name="Assisted Pull-Up",
        major_group="Back",
        glb_filename="assisted_pull_up.glb",
        thumbnail_filename="thumb_ex_assisted_pull_up.png",
        clip_name="AssistedPullUp_Loop",
        duration_sec=3.0,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={"biceps": "mat_muscle_secondary_biceps", "mid_back": "mat_muscle_secondary_upper_back"},
        thumb_yaw=38.0, thumb_pitch=10.0, thumb_dist=2.78, thumb_target_y=1.24, thumb_u=0.46,
        camera_target_y=1.24,
        setup_equipment=_setup_assisted_pull_up,
        pose_at=_pose_assisted_pull_up,
    ),
    PilotExerciseRecipe(
        exercise_id="inverted_row",
        display_name="Inverted Bodyweight Row",
        major_group="Back",
        glb_filename="inverted_row.glb",
        thumbnail_filename="thumb_ex_inverted_row.png",
        clip_name="InvertedRow_Loop",
        duration_sec=2.8,
        primary_materials={"mid_back": "mat_muscle_primary_upper_back"},
        secondary_materials={"lats": "mat_muscle_secondary_lats", "biceps": "mat_muscle_secondary_biceps"},
        thumb_yaw=52.0, thumb_pitch=16.0, thumb_dist=2.38, thumb_target_y=0.52, thumb_u=0.46,
        camera_target_y=0.54,
        setup_equipment=_setup_inverted_row,
        pose_at=_pose_inverted_row,
    ),
    PilotExerciseRecipe(
        exercise_id="single_arm_db_row",
        display_name="Single-Arm Dumbbell Row",
        major_group="Back",
        glb_filename="single_arm_db_row.glb",
        thumbnail_filename="thumb_ex_single_arm_db_row.png",
        clip_name="SingleArmDbRow_Loop",
        duration_sec=2.9,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={"mid_back": "mat_muscle_secondary_upper_back", "biceps": "mat_muscle_secondary_biceps"},
        thumb_yaw=56.0, thumb_pitch=16.0, thumb_dist=2.25, thumb_target_y=0.64, thumb_u=0.46,
        camera_target_y=0.66,
        setup_equipment=_setup_single_arm_db_row,
        pose_at=_pose_single_arm_db_row,
    ),
    PilotExerciseRecipe(
        exercise_id="barbell_bent_over_row",
        display_name="Barbell Bent-Over Row",
        major_group="Back",
        glb_filename="barbell_bent_over_row.glb",
        thumbnail_filename="thumb_ex_barbell_bent_over_row.png",
        clip_name="BarbellBentOverRow_Loop",
        duration_sec=3.0,
        primary_materials={"mid_back": "mat_muscle_primary_upper_back"},
        secondary_materials={"lats": "mat_muscle_secondary_lats", "biceps": "mat_muscle_secondary_biceps"},
        thumb_yaw=48.0, thumb_pitch=14.0, thumb_dist=2.45, thumb_target_y=0.82, thumb_u=0.46,
        camera_target_y=0.82,
        setup_equipment=_setup_barbell_bent_over_row,
        pose_at=_pose_barbell_bent_over_row,
    ),
    PilotExerciseRecipe(
        exercise_id="band_seated_row",
        display_name="Resistance Band Seated Row",
        major_group="Back",
        glb_filename="band_seated_row.glb",
        thumbnail_filename="thumb_ex_band_seated_row.png",
        clip_name="BandSeatedRow_Loop",
        duration_sec=2.8,
        primary_materials={"mid_back": "mat_muscle_primary_mid_back"},
        secondary_materials={"lats": "mat_muscle_secondary_lats", "biceps": "mat_muscle_secondary_biceps"},
        thumb_yaw=50.0, thumb_pitch=16.0, thumb_dist=2.40, thumb_target_y=0.46, thumb_u=0.46,
        camera_target_y=0.48,
        setup_equipment=_setup_band_seated_row,
        pose_at=_pose_band_seated_row,
    ),
    PilotExerciseRecipe(
        exercise_id="band_lat_pulldown",
        display_name="Resistance Band Lat Pulldown",
        major_group="Back",
        glb_filename="band_lat_pulldown.glb",
        thumbnail_filename="thumb_ex_band_lat_pulldown.png",
        clip_name="BandLatPulldown_Loop",
        duration_sec=2.9,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={"biceps": "mat_muscle_secondary_biceps", "mid_back": "mat_muscle_secondary_mid_back"},
        thumb_yaw=34.0, thumb_pitch=10.0, thumb_dist=2.68, thumb_target_y=1.02, thumb_u=0.46,
        camera_target_y=1.00,
        setup_equipment=_setup_band_lat_pulldown,
        pose_at=_pose_band_lat_pulldown,
    ),
    PilotExerciseRecipe(
        exercise_id="straight_arm_cable_pulldown",
        display_name="Straight-Arm Cable Pulldown",
        major_group="Back",
        glb_filename="straight_arm_cable_pulldown.glb",
        thumbnail_filename="thumb_ex_straight_arm_cable_pulldown.png",
        clip_name="StraightArmPulldown_Loop",
        duration_sec=2.9,
        primary_materials={"lats": "mat_muscle_primary_lats"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "abs": "mat_muscle_secondary_abs"},
        thumb_yaw=54.0, thumb_pitch=12.0, thumb_dist=2.65, thumb_target_y=1.04, thumb_u=0.46,
        camera_target_y=1.04,
        setup_equipment=_setup_straight_arm_cable_pulldown,
        pose_at=_pose_straight_arm_cable_pulldown,
    ),
    PilotExerciseRecipe(
        exercise_id="standing_barbell_ohp",
        display_name="Standing Barbell Overhead Press",
        major_group="Shoulders",
        glb_filename="standing_barbell_ohp.glb",
        thumbnail_filename="thumb_ex_standing_barbell_ohp.png",
        clip_name="StandingBarbellOHP_Loop",
        duration_sec=3.0,
        primary_materials={"front_delts": "mat_muscle_primary_front_delts"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "upper_traps": "mat_muscle_secondary_upper_traps"},
        thumb_yaw=34.0, thumb_pitch=10.0, thumb_dist=2.95, thumb_target_y=1.18, thumb_u=0.46,
        camera_target_y=1.14,
        setup_equipment=_setup_standing_barbell_ohp,
        pose_at=_pose_standing_barbell_ohp,
    ),
    PilotExerciseRecipe(
        exercise_id="arnold_db_press",
        display_name="Arnold Dumbbell Press",
        major_group="Shoulders",
        glb_filename="arnold_db_press.glb",
        thumbnail_filename="thumb_ex_arnold_db_press.png",
        clip_name="ArnoldDbPress_Loop",
        duration_sec=3.0,
        primary_materials={"front_delts": "mat_muscle_primary_front_delts"},
        secondary_materials={"lateral_delts": "mat_muscle_secondary_lateral_delts", "triceps": "mat_muscle_secondary_triceps"},
        thumb_yaw=30.0, thumb_pitch=14.0, thumb_dist=2.35, thumb_target_y=0.96, thumb_u=0.35,
        camera_target_y=0.96,
        setup_equipment=_setup_arnold_db_press,
        pose_at=_pose_arnold_db_press,
    ),
    PilotExerciseRecipe(
        exercise_id="pike_push_up",
        display_name="Pike Push-Up",
        major_group="Shoulders",
        glb_filename="pike_push_up.glb",
        thumbnail_filename="thumb_ex_pike_push_up.png",
        clip_name="PikePushUp_Loop",
        duration_sec=2.7,
        primary_materials={"front_delts": "mat_muscle_primary_front_delts"},
        secondary_materials={"triceps": "mat_muscle_secondary_triceps", "upper_chest": "mat_muscle_secondary_upper_chest"},
        thumb_yaw=50.0, thumb_pitch=16.0, thumb_dist=2.25, thumb_target_y=0.46, thumb_u=0.46,
        camera_target_y=0.48,
        setup_equipment=_setup_pike_push_up,
        pose_at=_pose_pike_push_up,
    ),
    PilotExerciseRecipe(
        exercise_id="cable_face_pull",
        display_name="Cable Face Pull",
        major_group="Shoulders",
        glb_filename="cable_face_pull.glb",
        thumbnail_filename="thumb_ex_cable_face_pull.png",
        clip_name="CableFacePull_Loop",
        duration_sec=2.8,
        primary_materials={"rear_delts": "mat_muscle_primary_rear_delts"},
        secondary_materials={"upper_traps": "mat_muscle_secondary_upper_traps", "mid_back": "mat_muscle_secondary_mid_back"},
        thumb_yaw=62.0, thumb_pitch=12.0, thumb_dist=2.62, thumb_target_y=1.08, thumb_u=0.46,
        camera_target_y=1.08,
        setup_equipment=_setup_cable_face_pull,
        pose_at=_pose_cable_face_pull,
    ),
    PilotExerciseRecipe(
        exercise_id="band_pull_apart",
        display_name="Resistance Band Pull-Apart",
        major_group="Shoulders",
        glb_filename="band_pull_apart.glb",
        thumbnail_filename="thumb_ex_band_pull_apart.png",
        clip_name="BandPullApart_Loop",
        duration_sec=2.6,
        primary_materials={"rear_delts": "mat_muscle_primary_rear_delts"},
        secondary_materials={"mid_back": "mat_muscle_secondary_mid_back", "upper_traps": "mat_muscle_secondary_upper_traps"},
        thumb_yaw=24.0, thumb_pitch=12.0, thumb_dist=2.45, thumb_target_y=1.02, thumb_u=0.46,
        camera_target_y=1.02,
        setup_equipment=_setup_band_pull_apart,
        pose_at=_pose_band_pull_apart,
    ),
    PilotExerciseRecipe(
        exercise_id="bent_over_db_rear_delt_fly",
        display_name="Bent-Over Dumbbell Rear Delt Fly",
        major_group="Shoulders",
        glb_filename="bent_over_db_rear_delt_fly.glb",
        thumbnail_filename="thumb_ex_bent_over_db_rear_delt_fly.png",
        clip_name="BentOverRearDeltFly_Loop",
        duration_sec=2.8,
        primary_materials={"rear_delts": "mat_muscle_primary_rear_delts"},
        secondary_materials={"mid_back": "mat_muscle_secondary_upper_back", "upper_traps": "mat_muscle_secondary_upper_traps"},
        thumb_yaw=42.0, thumb_pitch=16.0, thumb_dist=2.35, thumb_target_y=0.84, thumb_u=0.46,
        camera_target_y=0.84,
        setup_equipment=_setup_bent_over_db_rear_delt_fly,
        pose_at=_pose_bent_over_db_rear_delt_fly,
    ),
    PilotExerciseRecipe(
        exercise_id="ez_bar_bicep_curl",
        display_name="EZ-Bar Bicep Curl",
        major_group="Arms",
        glb_filename="ez_bar_bicep_curl.glb",
        thumbnail_filename="thumb_ex_ez_bar_bicep_curl.png",
        clip_name="EzBarBicepCurl_Loop",
        duration_sec=2.8,
        primary_materials={"biceps": "mat_muscle_primary_biceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=34.0, thumb_pitch=12.0, thumb_dist=2.35, thumb_target_y=1.00, thumb_u=0.46,
        camera_target_y=1.00,
        setup_equipment=_setup_ez_bar_bicep_curl,
        pose_at=_pose_ez_bar_bicep_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="cable_bicep_curl",
        display_name="Cable Bicep Curl",
        major_group="Arms",
        glb_filename="cable_bicep_curl.glb",
        thumbnail_filename="thumb_ex_cable_bicep_curl.png",
        clip_name="CableBicepCurl_Loop",
        duration_sec=2.8,
        primary_materials={"biceps": "mat_muscle_primary_biceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=50.0, thumb_pitch=12.0, thumb_dist=2.55, thumb_target_y=0.98, thumb_u=0.46,
        camera_target_y=0.98,
        setup_equipment=_setup_cable_bicep_curl,
        pose_at=_pose_cable_bicep_curl,
    ),
    PilotExerciseRecipe(
        exercise_id="band_bicep_curl",
        display_name="Resistance Band Bicep Curl",
        major_group="Arms",
        glb_filename="band_bicep_curl.glb",
        thumbnail_filename="thumb_ex_band_bicep_curl.png",
        clip_name="BandBicepCurl_Loop",
        duration_sec=2.8,
        primary_materials={"biceps": "mat_muscle_primary_biceps"},
        secondary_materials={"forearms": "mat_muscle_secondary_forearms"},
        thumb_yaw=34.0, thumb_pitch=12.0, thumb_dist=2.35, thumb_target_y=0.98, thumb_u=0.46,
        camera_target_y=0.98,
        setup_equipment=_setup_band_bicep_curl,
        pose_at=_pose_band_bicep_curl,
    ),
]
