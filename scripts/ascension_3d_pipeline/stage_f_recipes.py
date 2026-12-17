"""
Phase 5.8F Stage F4 — Deduplicated Preparation, Cooldown Stretch & Active Recovery 3D Recipes.

Contains ALL 27 genuinely NEW unique movements not present in the original 96-exercise catalog:
- 10 Dynamic Warm-Up movements
-  2 Muscle Activation movements (6 others reuse original 96 GLBs directly!)
- 12 Cooldown Static Stretch holds (calm breathing envelope, bilateral cue metadata)
-  3 Active Recovery / Breathing / Foam-Rolling movements (4 others reuse original 96 GLBs!)

Zero duplicate exercise IDs. Zero duplicate GLB files. Original 96/96 catalog untouched.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Callable, Dict, List, Tuple

from equipment_library import (
    align_segment_transform,
    build_elastic_band_segment as build_resistance_band_segment,
    build_floor_exercise_mat as build_exercise_mat,
    build_foam_roller,
    build_studio_plinth,
    build_wall_support_panel,
)
from gltf_builder import GltfBuilder, GltfNodeSpec, Quat, Vec3, quat_from_euler_xyz, quat_from_to
from anatomical_rig import SKELETON_JOINTS
J: Dict[str, int] = {j.name: j.index for j in SKELETON_JOINTS}
from stage_d_recipes import _solve_both_arms, _solve_both_legs, lerp, lerp3, rep_phase, FramePose


def _materials_to_dict(mats, prefix: str) -> Dict[str, str]:
    if isinstance(mats, dict):
        return mats
    out: Dict[str, str] = {}
    for m in mats:
        zone = m[len(prefix):] if m.startswith(prefix) else m
        out[zone] = m
    return out


@dataclass
class StageFRecipe:
    exercise_id: str
    display_name: str
    stage_group: str
    primary_muscle: str
    secondary_muscles: str
    equipment: str
    motion_type: str  # DYNAMIC_WARMUP, ACTIVATION, STATIC_STRETCH_HOLD, ISOMETRIC_STATIC_HOLD, ACTIVE_RECOVERY
    clip_name: str
    duration_sec: float
    primary_materials: object
    secondary_materials: object
    default_camera_preset: str
    camera_target_y: float
    thumb_u: float
    thumb_yaw: float
    thumb_pitch: float
    thumb_dist: float
    thumb_target_y: float
    setup_equipment: Callable[[GltfBuilder, List[int]], Tuple[Dict[str, int], list]]
    pose_at: Callable[[float], FramePose]
    sample_count: int = 24

    def __post_init__(self) -> None:
        self.primary_materials = _materials_to_dict(self.primary_materials, "mat_muscle_primary_")
        self.secondary_materials = _materials_to_dict(self.secondary_materials, "mat_muscle_secondary_")

    @property
    def major_group(self) -> str:
        return self.stage_group

    @property
    def glb_filename(self) -> str:
        return f"{self.exercise_id}.glb"

    @property
    def thumbnail_filename(self) -> str:
        return f"thumb_ex_{self.exercise_id}.png"


def _breath(u: float) -> float:
    """Gentle 0..1..0 calm breathing wave for static stretch holds and box breathing."""
    return 0.5 - 0.5 * math.cos(2.0 * math.pi * u)


def _setup_plinth_only(builder: GltfBuilder, joint_nodes: List[int]):
    pm, pp = build_studio_plinth(1.12)
    for m in pm:
        builder.add_material(m)
    m_idx = builder.add_mesh("StudioPlinth", pp)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=m_idx), is_root=True)
    return {}, [("static", pp, None)]


def _setup_mat_only(builder: GltfBuilder, joint_nodes: List[int]):
    pm, pp = build_studio_plinth(1.15)
    mm, mp = build_exercise_mat()
    for m in pm + mm:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", pp)
    m_mesh = builder.add_mesh("ExerciseMat", mp)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("exercise_mat", mesh_index=m_mesh), is_root=True)
    return {}, [("static", pp, None), ("static", mp, None)]


def _setup_front_wall(builder: GltfBuilder, joint_nodes: List[int]):
    pm, pp = build_studio_plinth(1.15)
    wm, wp = build_wall_support_panel(x_pos=0.0, z_pos=0.58, width=0.84, height=2.05, is_side_wall=False)
    for m in pm + wm:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", pp)
    w_mesh = builder.add_mesh("StudioWall", wp)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("studio_wall", mesh_index=w_mesh), is_root=True)
    return {}, [("static", pp, None), ("static", wp, None)]


def _setup_side_wall(builder: GltfBuilder, joint_nodes: List[int]):
    pm, pp = build_studio_plinth(1.15)
    wm, wp = build_wall_support_panel(x_pos=0.48, z_pos=0.08, width=0.72, height=2.05, is_side_wall=True)
    for m in pm + wm:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", pp)
    w_mesh = builder.add_mesh("StudioSideWall", wp)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("studio_side_wall", mesh_index=w_mesh), is_root=True)
    return {}, [("static", pp, None), ("static", wp, None)]


def _setup_band_ext_rot(builder: GltfBuilder, joint_nodes: List[int]):
    pm, pp = build_studio_plinth(1.14)
    wm, wp = build_wall_support_panel(x_pos=-0.62, z_pos=0.10, width=0.30, height=1.85, is_side_wall=True)
    bm, bp = build_resistance_band_segment(radius=0.011)
    for m in pm + wm + bm:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", pp)
    w_mesh = builder.add_mesh("BandAnchorPost", wp)
    b_mesh = builder.add_mesh("ResistanceBand", bp)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("band_anchor", mesh_index=w_mesh), is_root=True)
    b_node = builder.add_node(GltfNodeSpec("band_seg", mesh_index=b_mesh), is_root=True)
    return {"band_seg": b_node}, [("static", pp, None), ("static", wp, None), ("extra:band_seg", bp, None)]


def _setup_foam_roller(builder: GltfBuilder, joint_nodes: List[int]):
    pm, pp = build_studio_plinth(1.18)
    mm, mp = build_exercise_mat()
    fm, fp = build_foam_roller(radius=0.075, length=0.46)
    for m in pm + mm + fm:
        builder.add_material(m)
    p_mesh = builder.add_mesh("StudioPlinth", pp)
    m_mesh = builder.add_mesh("ExerciseMat", mp)
    f_mesh = builder.add_mesh("FoamRoller", fp)
    builder.add_node(GltfNodeSpec("studio_plinth", mesh_index=p_mesh), is_root=True)
    builder.add_node(GltfNodeSpec("exercise_mat", mesh_index=m_mesh), is_root=True)
    f_node = builder.add_node(GltfNodeSpec("foam_roller", mesh_index=f_mesh), is_root=True)
    return {"foam_roller": f_node}, [("static", pp, None), ("static", mp, None), ("extra:foam_roller", fp, None)]


def _standing_legs(pelvis_t: Vec3, rots: Dict[int, Quat], stance_x: float = 0.14):
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-stance_x, 0.075, 0.0), pole_l=(-stance_x - 0.02, 0.50, 0.34),
        ankle_r=(stance_x, 0.075, 0.0), pole_r=(stance_x + 0.02, 0.50, 0.34),
    )


# ===========================================================================
# A. 10 DYNAMIC WARM-UP MOVEMENTS
# ===========================================================================

def _pose_warmup_gentle_march_flow(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    pelvis_t = (0.0, 0.93 + 0.025 * abs(math.sin(th)), 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 4.0 * math.sin(th), 1.5 * math.sin(th)),
        J["spine_upper"]: quat_from_euler_xyz(-2.0, -3.0 * math.sin(th), 0.0),
    }
    l_lift = max(0.0, math.sin(th))
    r_lift = max(0.0, -math.sin(th))
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.075 + 0.24 * l_lift, 0.10 * l_lift),
        pole_l=(-0.15, 0.52 + 0.18 * l_lift, 0.42 + 0.14 * l_lift),
        ankle_r=(0.14, 0.075 + 0.24 * r_lift, 0.10 * r_lift),
        pole_r=(0.15, 0.52 + 0.18 * r_lift, 0.42 + 0.14 * r_lift),
    )
    # Gentle synchronized overhead reach sweep
    sweep = 0.5 - 0.5 * math.cos(th)
    hy = lerp(1.10, 1.88, sweep)
    hz = lerp(0.32, 0.08, sweep)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.34, hy, hz), pole_l=(-0.44, hy - 0.14, hz - 0.06),
        hand_r=(0.34, hy, hz), pole_r=(0.44, hy - 0.14, hz - 0.06),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_arm_circles(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(0.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-2.0 + 2.0 * math.sin(th), 0.0, 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.15)
    # Arms outstretched laterally tracing smooth vertical circles in YZ plane
    r_circ = 0.26
    cy = 1.40 + r_circ * math.sin(th)
    cz = r_circ * math.cos(th)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.74, cy, cz), pole_l=(-0.48, cy - 0.04, cz - 0.04),
        hand_r=(0.74, cy, cz), pole_r=(0.48, cy - 0.04, cz - 0.04),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_shoulder_cars(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, -3.0 * math.sin(th), 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.16)
    # Right arm performs slow full 360° sagittal/overhead CAR circle; left arm stays braced
    rad = 0.56
    ry = 1.40 + rad * math.sin(th - math.pi * 0.5)
    rz = rad * math.cos(th - math.pi * 0.5)
    rx = 0.26 + 0.14 * max(0.0, -math.cos(th))
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.28, 0.88, 0.04), pole_l=(-0.32, 1.14, -0.04),
        hand_r=(rx, ry, rz), pole_r=(rx + 0.08, (1.40 + ry) * 0.5, (rz) * 0.5),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_scapular_slides(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.93, 0.20)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, -5.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.20), pole_l=(-0.16, 0.50, 0.52),
        ankle_r=(0.15, 0.075, 0.20), pole_r=(0.16, 0.50, 0.52),
    )
    # Forearms slide smoothly from W-position (y=1.36) up to Y-overhead (y=1.88) along front wall (z=0.50)
    hy = lerp(1.38, 1.88, p)
    hx = lerp(0.32, 0.42, p)
    ep_y = lerp(1.12, 1.56, p)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-hx, hy, 0.50), pole_l=(-0.36, ep_y, 0.46),
        hand_r=(hx, hy, 0.50), pole_r=(0.36, ep_y, 0.46),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_wrist_mobility(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["wrist_l"]: quat_from_euler_xyz(36.0 * math.sin(th), 0.0, 26.0 * math.cos(th)),
        J["wrist_r"]: quat_from_euler_xyz(36.0 * math.sin(th), 0.0, -26.0 * math.cos(th)),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.14)
    # Hands held out comfortably at chest height performing smooth wrist circles
    dy = 0.04 * math.sin(th)
    dx = 0.03 * math.cos(th)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18 - dx, 1.20 + dy, 0.42), pole_l=(-0.28, 1.06, 0.14),
        hand_r=(0.18 + dx, 1.20 + dy, 0.42), pole_r=(0.28, 1.06, 0.14),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_ankle_mobility(u: float) -> FramePose:
    p = rep_phase(u)
    # Half-kneeling: right knee down on mat, left foot planted forward; left knee glides smoothly past toes
    pelvis_z = lerp(-0.08, 0.14, p)
    pelvis_y = lerp(0.56, 0.51, p)
    pelvis_t = (0.0, pelvis_y, pelvis_z)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(8.0, 18.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, 10.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.36), pole_l=(-0.15, 0.44, lerp(0.42, 0.66, p)),
        ankle_r=(0.14, 0.075, -0.58), pole_r=(0.14, 0.07, -0.18),
    )
    # Hands rest lightly on front knee/thigh to guide controlled dorsiflexion rock
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.19, lerp(0.52, 0.48, p), lerp(0.32, 0.52, p)), pole_l=(-0.28, 0.72, lerp(0.16, 0.32, p)),
        hand_r=(0.06, lerp(0.54, 0.50, p), lerp(0.30, 0.50, p)), pole_r=(0.24, 0.74, lerp(0.14, 0.30, p)),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_hip_circles(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    px = 0.14 * math.cos(th)
    pz = 0.12 * math.sin(th)
    pelvis_t = (px, 0.91, pz)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-8.0 * math.sin(th), 0.0, 8.0 * math.cos(th)),
        J["spine_lower"]: quat_from_euler_xyz(6.0 * math.sin(th), 0.0, -6.0 * math.cos(th)),
        J["spine_upper"]: quat_from_euler_xyz(3.0 * math.sin(th), 0.0, -3.0 * math.cos(th)),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.22, 0.075, 0.0), pole_l=(-0.22 + px * 0.5, 0.50, 0.36 + pz * 0.4),
        ankle_r=(0.22, 0.075, 0.0), pole_r=(0.22 + px * 0.5, 0.50, 0.36 + pz * 0.4),
    )
    # Hands on hips
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(px - 0.18, 0.96, pz + 0.05), pole_l=(px - 0.38, 1.12, pz - 0.04),
        hand_r=(px + 0.18, 0.96, pz + 0.05), pole_r=(px + 0.38, 1.12, pz - 0.04),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_leg_swings_fb(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    swing = math.sin(th)  # -1 back to +1 forward
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(4.0 * swing, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-3.0 * swing, 0.0, 0.0),
    }
    # Left leg planted; right leg swings cleanly front-to-back while right hand braces on side wall
    r_z = 0.62 * swing
    r_y = 0.14 + 0.34 * (swing * swing)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.075, 0.0), pole_l=(-0.13, 0.50, 0.34),
        ankle_r=(0.14, r_y, r_z), pole_r=(0.15, (0.94 + r_y) * 0.5, r_z * 0.55 + 0.16),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.26, 0.92, -0.14 * swing), pole_l=(-0.34, 1.14, -0.06),
        hand_r=(0.43, 1.24, 0.14), pole_r=(0.34, 1.18, 0.04),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_leg_swings_lat(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    swing = math.sin(th)  # -1 across midline to +1 abducted out
    pelvis_t = (0.0, 0.94, 0.08)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(3.0, 0.0, -5.0 * swing),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, 4.0 * swing),
    }
    # Facing front wall (hands braced on wall); right leg sweeps laterally across & out
    r_x = 0.12 + 0.46 * swing
    r_y = 0.14 + 0.24 * (swing * swing)
    r_z = 0.06 + (0.14 if swing < 0 else 0.0)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.075, 0.06), pole_l=(-0.12, 0.50, 0.40),
        ankle_r=(r_x, r_y, r_z), pole_r=(r_x * 0.7, (0.94 + r_y) * 0.5, r_z + 0.18),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, 1.32, 0.52), pole_l=(-0.28, 1.22, 0.28),
        hand_r=(0.24, 1.32, 0.52), pole_r=(0.28, 1.22, 0.28),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_warmup_marching_knee_lifts(u: float) -> FramePose:
    th = 2.0 * math.pi * u
    l_up = max(0.0, math.sin(th))
    r_up = max(0.0, -math.sin(th))
    pelvis_t = (0.0, 0.94 + 0.02 * abs(math.sin(th)), 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 5.0 * math.sin(th), 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, -5.0 * math.sin(th), 0.0),
    }
    # Distinct high-knee marching (knees drive up to hip height with opposite runner arm drive)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.075 + 0.44 * l_up, 0.24 * l_up),
        pole_l=(-0.15, 0.50 + 0.44 * l_up, 0.36 + 0.34 * l_up),
        ankle_r=(0.14, 0.075 + 0.44 * r_up, 0.24 * r_up),
        pole_r=(0.15, 0.50 + 0.44 * r_up, 0.36 + 0.34 * r_up),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, 1.06 + 0.24 * r_up, 0.10 + 0.24 * r_up - 0.16 * l_up),
        pole_l=(-0.30, 1.04, -0.14 * l_up + 0.04 * r_up),
        hand_r=(0.24, 1.06 + 0.24 * l_up, 0.10 + 0.24 * l_up - 0.16 * r_up),
        pole_r=(0.30, 1.04, -0.14 * r_up + 0.04 * l_up),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ===========================================================================
# B. 2 NEW MUSCLE ACTIVATION MOVEMENTS
# ===========================================================================

def _pose_activation_scapular_pushup(u: float) -> FramePose:
    p = rep_phase(u)
    # High plank with strictly straight elbows; torso glides up (protraction p=1) and down (retraction p=0) 0.06m
    pelvis_y = lerp(0.36, 0.41, p)
    pelvis_t = (0.0, pelvis_y, -0.12)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(76.0, 72.0, p), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-6.0, 12.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(-42.0, -52.0, p), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.08, -0.92), pole_l=(-0.14, 0.26, -0.52),
        ankle_r=(0.14, 0.08, -0.92), pole_r=(0.14, 0.26, -0.52),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.22, 0.055, 0.36), pole_l=(-0.24, 0.34, 0.30),
        hand_r=(0.22, 0.055, 0.36), pole_r=(0.24, 0.34, 0.30),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_activation_band_ext_rotation(u: float) -> FramePose:
    p = rep_phase(u)
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(0.0, lerp(0.0, 4.0, p), 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.14)
    # Right elbow stays tucked at right ribs (0.24, 1.12, 0.02); forearm sweeps externally from across navel -> out right
    ang = math.radians(lerp(-30.0, 58.0, p))
    r_hand = (0.24 + 0.30 * math.sin(ang), 1.12, 0.02 + 0.30 * math.cos(ang))
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.24, 0.88, 0.04), pole_l=(-0.28, 1.14, -0.04),
        hand_r=r_hand, pole_r=(0.26, 1.10, -0.06),
    )
    # Band stretches precisely from anchor (-0.58, 1.12, 0.10) to right hand
    anchor = (-0.58, 1.12, 0.10)
    b_t, b_q, b_s = align_segment_transform(anchor, r_hand)
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"band_seg": b_t},
        extra_node_rotations={"band_seg": b_q},
        extra_node_scales={"band_seg": b_s},
    )


# ===========================================================================
# C. 12 COOLDOWN STATIC STRETCH HOLDS (Calm breathing envelope <= 16 deg!)
# ===========================================================================

def _pose_stretch_doorway_chest(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.93, lerp(0.07, 0.085, b))
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(4.0, 5.2, b), -16.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-3.0, -4.2, b), -8.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.075, 0.24), pole_l=(-0.15, 0.50, 0.50),
        ankle_r=(0.14, 0.075, -0.18), pole_r=(0.15, 0.50, 0.16),
    )
    # Right forearm braced at 90° on side wall (x=0.43, z=0.06) while chest gently leans forward
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.26, 0.90, 0.08), pole_l=(-0.32, 1.14, 0.02),
        hand_r=(0.43, 1.56, 0.06), pole_r=(0.43, 1.32, 0.02),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_cross_body_shoulder(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, -2.5, b), lerp(0.0, 2.0, b), 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.14)
    # Right arm drawn smoothly across chest; left forearm hooks gently near right upper arm
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.02, 1.46, 0.30), pole_l=(-0.18, 1.16, 0.26),
        hand_r=(-0.34, 1.38, 0.24), pole_r=(-0.06, 1.34, 0.32),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_overhead_triceps(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-1.0, -2.2, b), 0.0, lerp(0.0, -1.5, b)),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.14)
    # Right elbow bent high behind head; left hand supports right elbow softly
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(0.16, 1.72, 0.02), pole_l=(-0.22, 1.60, 0.18),
        hand_r=(0.06, 1.34, -0.14), pole_r=(0.24, 1.84, 0.02),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_gentle_lat(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.94, 0.0)
    bend = lerp(12.0, 13.8, b)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, 0.0, -3.0),
        J["spine_lower"]: quat_from_euler_xyz(0.0, 0.0, bend * 0.45),
        J["spine_upper"]: quat_from_euler_xyz(0.0, 0.0, bend * 0.55),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.18)
    # Right arm arcs gently overhead to left side; left hand rests gently on left hip
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.22, 0.96, 0.04), pole_l=(-0.38, 1.12, 0.0),
        hand_r=(lerp(-0.06, -0.09, b), 1.70, 0.10), pole_r=(0.28, 1.60, 0.12),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_upper_back(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.93, -0.04)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(3.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(14.0, 16.5, b), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(10.0, 12.0, b), 0.0, 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.15)
    # Both hands clasped reaching gently forward at chest height to separate scapulae
    reach_z = lerp(0.53, 0.555, b)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.05, 1.28, reach_z), pole_l=(-0.26, 1.24, 0.30),
        hand_r=(0.05, 1.28, reach_z), pole_r=(0.26, 1.24, 0.30),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_biceps_wall(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.94, 0.04)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(1.0, lerp(-22.0, -24.5, b), 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-1.0, lerp(-8.0, -9.5, b), 0.0),
    }
    _standing_legs(pelvis_t, rots, stance_x=0.15)
    # Right arm extended straight behind at shoulder height resting palm on side wall (x=0.43)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.28, 0.90, 0.14), pole_l=(-0.34, 1.14, 0.06),
        hand_r=(0.43, 1.34, -0.22), pole_r=(0.34, 1.36, -0.06),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_hip_flexor_kneel(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.54, lerp(0.06, 0.078, b))
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(-6.0, -7.5, b), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-2.0, -3.2, b), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.44), pole_l=(-0.15, 0.48, 0.46),
        ankle_r=(0.14, 0.075, -0.66), pole_r=(0.14, 0.07, -0.26),
    )
    # Hands rest lightly on hips/front thigh in tall half-kneeling stance
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18, 0.62, 0.14), pole_l=(-0.32, 0.78, 0.04),
        hand_r=(0.18, 0.62, 0.10), pole_r=(0.32, 0.78, 0.02),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_standing_quad(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.94, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(-2.0, -3.5, b), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-1.0, -2.2, b), 0.0, 0.0),
    }
    # Left leg planted; right knee flexed pointing straight down with right heel held near glute; left hand on wall
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.12, 0.075, 0.0), pole_l=(-0.13, 0.50, 0.34),
        ankle_r=(0.14, 0.78, -0.24), pole_r=(0.14, 0.46, 0.12),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.22, 1.24, 0.52), pole_l=(-0.26, 1.16, 0.28),
        hand_r=(0.16, 0.79, -0.22), pole_r=(0.28, 1.06, -0.14),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_supine_hamstring(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.15, -0.06)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-88.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, 2.0, b), 0.0, 0.0),
    }
    # Supine on mat: left leg bent comfortably on floor, right leg raised gently (~78°) supported behind thigh
    r_z = lerp(0.10, 0.065, b)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.15, 0.075, 0.58), pole_l=(-0.16, 0.44, 0.36),
        ankle_r=(0.14, 0.94, r_z), pole_r=(0.15, 0.54, r_z + 0.12),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(0.04, 0.46, 0.06), pole_l=(-0.24, 0.24, -0.18),
        hand_r=(0.24, 0.46, 0.06), pole_r=(0.30, 0.24, -0.18),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_figure_four_glute(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.15, -0.08)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-86.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(0.0, 2.0, b), 0.0, 0.0),
    }
    # Supine figure-4: left thigh lifted to tabletop, right ankle crossed gently over left knee
    pull = lerp(0.0, -0.025, b)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.44, 0.42 + pull), pole_l=(-0.14, 0.52, 0.14 + pull),
        ankle_r=(-0.12, 0.54, 0.18 + pull), pole_r=(0.34, 0.42, 0.08 + pull),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.20, 0.40, 0.14 + pull), pole_l=(-0.30, 0.22, -0.14),
        hand_r=(0.02, 0.40, 0.14 + pull), pole_r=(0.26, 0.22, -0.14),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_standing_calf(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.88, lerp(0.06, 0.078, b))
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(18.0, 20.0, b), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(2.0, 3.2, b), 0.0, 0.0),
    }
    # Split wall lean: front left knee bent, back right leg straight with heel flat
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.075, 0.28), pole_l=(-0.15, 0.48, 0.50),
        ankle_r=(0.14, 0.075, -0.44), pole_r=(0.15, 0.46, -0.08),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.22, 1.32, 0.52), pole_l=(-0.26, 1.20, 0.30),
        hand_r=(0.22, 1.32, 0.52), pole_r=(0.26, 1.20, 0.30),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_stretch_gentle_adductor(u: float) -> FramePose:
    b = _breath(u)
    pelvis_t = (0.0, 0.16, -0.08)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(lerp(6.0, 8.5, b), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(4.0, 6.0, b), 0.0, 0.0),
    }
    # Seated butterfly: soles together forward, knees relaxed outward
    ky = lerp(0.24, 0.22, b)
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.05, 0.08, 0.34), pole_l=(-0.44, ky, 0.22),
        ankle_r=(0.05, 0.08, 0.34), pole_r=(0.44, ky, 0.22),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.08, 0.14, 0.32), pole_l=(-0.28, 0.34, 0.14),
        hand_r=(0.08, 0.14, 0.32), pole_r=(0.28, 0.34, 0.14),
    )
    return FramePose(pelvis_t, rots, {}, {})


# ===========================================================================
# D. 3 NEW ACTIVE RECOVERY / BREATHING / FOAM-ROLLING MOVEMENTS
# ===========================================================================

def _pose_recovery_box_breathing(u: float) -> FramePose:
    # 4-4-4-4 relaxed diaphragmatic breathing seated tall cross-legged on mat
    b = _breath(u)
    pelvis_t = (0.0, 0.16, 0.0)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(2.0, 0.0, 0.0),
        J["spine_lower"]: quat_from_euler_xyz(lerp(1.0, -2.5, b), 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(1.0, -3.5, b), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(lerp(2.0, -1.0, b), 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(0.12, 0.08, 0.30), pole_l=(-0.42, 0.22, 0.26),
        ankle_r=(-0.12, 0.08, 0.26), pole_r=(0.42, 0.22, 0.26),
    )
    # Hands resting relaxed on knees / rising softly 1.5 cm with inhale
    hy = lerp(0.28, 0.30, b)
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.34, hy, 0.24), pole_l=(-0.34, 0.44, 0.06),
        hand_r=(0.34, hy, 0.24), pole_r=(0.34, 0.44, 0.06),
    )
    return FramePose(pelvis_t, rots, {}, {})


def _pose_recovery_foam_roll_upper_back(u: float) -> FramePose:
    p = rep_phase(u)
    # Supine on mat with foam roller under mid-to-upper thoracic back (NEVER lumbar/neck);
    # hips lifted lightly and body glides smoothly 0.18m along roller with arms crossed over chest
    glide = lerp(-0.10, 0.10, p)
    pelvis_t = (0.0, 0.26, 0.20 + glide)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(-78.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(lerp(-4.0, -10.0, p), 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(14.0, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.16, 0.075, 0.68), pole_l=(-0.16, 0.46, 0.50 + glide * 0.4),
        ankle_r=(0.16, 0.075, 0.68), pole_r=(0.16, 0.46, 0.50 + glide * 0.4),
    )
    # Arms crossed gently over opposite shoulders
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(0.12, 0.36, -0.14 + glide), pole_l=(-0.22, 0.44, -0.02 + glide),
        hand_r=(-0.12, 0.38, -0.14 + glide), pole_r=(0.22, 0.44, -0.02 + glide),
    )
    roller_z = -0.18 - glide * 0.35
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"foam_roller": (0.0, 0.095, roller_z)},
        extra_node_rotations={"foam_roller": quat_from_euler_xyz(lerp(0.0, 120.0, p), 0.0, 0.0)},
    )


def _pose_recovery_foam_roll_glutes_quads(u: float) -> FramePose:
    p = rep_phase(u)
    # Prone forearm-supported quad roll gliding smoothly along mid-thighs (strictly avoiding knee & hip joints)
    glide = lerp(-0.10, 0.10, p)
    pelvis_t = (0.0, 0.26, -0.16 + glide)
    rots: Dict[int, Quat] = {
        J["pelvis"]: quat_from_euler_xyz(86.0, 0.0, 0.0),
        J["spine_upper"]: quat_from_euler_xyz(-10.0, 0.0, 0.0),
        J["neck"]: quat_from_euler_xyz(-26.0, 0.0, 0.0),
    }
    _solve_both_legs(
        pelvis_t, rots,
        ankle_l=(-0.14, 0.16, -0.96 + glide), pole_l=(-0.14, 0.17, -0.54 + glide),
        ankle_r=(0.14, 0.16, -0.96 + glide), pole_r=(0.14, 0.17, -0.54 + glide),
    )
    _solve_both_arms(
        pelvis_t, rots,
        hand_l=(-0.18, 0.06, 0.56), pole_l=(-0.20, 0.08, 0.30 + glide * 0.2),
        hand_r=(0.18, 0.06, 0.56), pole_r=(0.20, 0.08, 0.30 + glide * 0.2),
    )
    roller_z = -0.38 - glide * 0.35
    return FramePose(
        pelvis_t, rots,
        extra_node_translations={"foam_roller": (0.0, 0.095, roller_z)},
        extra_node_rotations={"foam_roller": quat_from_euler_xyz(lerp(0.0, -120.0, p), 0.0, 0.0)},
    )


# ===========================================================================
# COMPLETE STAGE F4 CATALOG (27 GENUINELY NEW UNIQUE MOVEMENTS)
# ===========================================================================

STAGE_F_RECIPES: List[StageFRecipe] = [
    # --- 10 Dynamic Warm-Up ---
    StageFRecipe(
        "warmup_gentle_march_flow", "Gentle Whole-Body March & Arm Reach", "STAGE F - WARMUP",
        "Full Body", "Shoulders, Hips, Calves", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupGentleMarch_Flow", 2.4,
        ["mat_muscle_primary_quads"], ["mat_muscle_secondary_front_delts", "mat_muscle_secondary_calves"],
        "THREE_QUARTER", 0.04, 0.25, 30.0, 14.0, 2.35, 0.96,
        _setup_plinth_only, _pose_warmup_gentle_march_flow,
    ),
    StageFRecipe(
        "warmup_arm_circles", "Controlled Arm Circles", "STAGE F - WARMUP",
        "Shoulders", "Upper Back, Chest", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupArmCircles_Flow", 2.6,
        ["mat_muscle_primary_lateral_delts"], ["mat_muscle_secondary_front_delts", "mat_muscle_secondary_upper_back"],
        "FRONT", 0.06, 0.25, 18.0, 14.0, 2.38, 1.00,
        _setup_plinth_only, _pose_warmup_arm_circles,
    ),
    StageFRecipe(
        "warmup_shoulder_cars", "Controlled Shoulder Mobility Circles (CARs)", "STAGE F - WARMUP",
        "Shoulders", "Upper Back, Chest", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupShoulderCars_Flow", 3.4,
        ["mat_muscle_primary_front_delts"], ["mat_muscle_secondary_rear_delts", "mat_muscle_secondary_upper_back"],
        "THREE_QUARTER", 0.06, 0.45, 36.0, 14.0, 2.38, 1.00,
        _setup_plinth_only, _pose_warmup_shoulder_cars,
    ),
    StageFRecipe(
        "warmup_scapular_slides", "Wall / Standing Scapular Slides", "STAGE F - WARMUP",
        "Upper Back", "Shoulders, Mid Back", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupScapularSlides_Flow", 3.0,
        ["mat_muscle_primary_upper_back"], ["mat_muscle_secondary_rear_delts", "mat_muscle_secondary_front_delts"],
        "BACK", 0.08, 0.48, 148.0, 14.0, 2.42, 1.04,
        _setup_front_wall, _pose_warmup_scapular_slides,
    ),
    StageFRecipe(
        "warmup_wrist_mobility", "Gentle Wrist Circles & Flexor Prep", "STAGE F - WARMUP",
        "Arms", "Forearms", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupWristMobility_Flow", 2.4,
        ["mat_muscle_primary_forearms"], ["mat_muscle_secondary_biceps"],
        "THREE_QUARTER", 0.06, 0.25, 28.0, 14.0, 2.28, 1.02,
        _setup_plinth_only, _pose_warmup_wrist_mobility,
    ),
    StageFRecipe(
        "warmup_ankle_mobility", "Half-Kneeling Ankle Mobility Rocks", "STAGE F - WARMUP",
        "Calves", "Quads, Tibialis", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupAnkleMobility_Flow", 3.0,
        ["mat_muscle_primary_calves"], ["mat_muscle_secondary_quads"],
        "SIDE", -0.10, 0.48, 72.0, 15.0, 2.18, 0.56,
        _setup_mat_only, _pose_warmup_ankle_mobility,
    ),
    StageFRecipe(
        "warmup_hip_circles", "Standing Hip Mobility Circles", "STAGE F - WARMUP",
        "Glutes", "Hip Flexors, Lower Back", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupHipCircles_Flow", 2.8,
        ["mat_muscle_primary_glutes"], ["mat_muscle_secondary_hip_flexors", "mat_muscle_secondary_lower_back"],
        "THREE_QUARTER", 0.02, 0.25, 28.0, 14.0, 2.32, 0.92,
        _setup_plinth_only, _pose_warmup_hip_circles,
    ),
    StageFRecipe(
        "warmup_leg_swings_fb", "Controlled Front-to-Back Leg Swings", "STAGE F - WARMUP",
        "Hamstrings", "Glutes, Hip Flexors", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupLegSwingsFB_Flow", 2.4,
        ["mat_muscle_primary_hamstrings"], ["mat_muscle_secondary_glutes", "mat_muscle_secondary_hip_flexors"],
        "SIDE", 0.02, 0.25, -76.0, 14.0, 2.45, 0.92,
        _setup_side_wall, _pose_warmup_leg_swings_fb,
    ),
    StageFRecipe(
        "warmup_leg_swings_lat", "Controlled Lateral Leg Swings", "STAGE F - WARMUP",
        "Glutes", "Hips, Adductors", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupLegSwingsLat_Flow", 2.4,
        ["mat_muscle_primary_glutes"], ["mat_muscle_secondary_quads", "mat_muscle_secondary_hip_flexors"],
        "BACK", 0.02, 0.25, 160.0, 14.0, 2.42, 0.92,
        _setup_front_wall, _pose_warmup_leg_swings_lat,
    ),
    StageFRecipe(
        "warmup_marching_knee_lifts", "Marching High-Knee Lifts", "STAGE F - WARMUP",
        "Quads", "Core, Hip Flexors", "Bodyweight", "DYNAMIC_WARMUP",
        "WarmupMarchingKnees_Flow", 2.0,
        ["mat_muscle_primary_hip_flexors"], ["mat_muscle_secondary_quads", "mat_muscle_secondary_abs"],
        "THREE_QUARTER", 0.04, 0.25, 36.0, 14.0, 2.35, 0.94,
        _setup_plinth_only, _pose_warmup_marching_knee_lifts,
    ),

    # --- 2 New Muscle Activation ---
    StageFRecipe(
        "activation_scapular_pushup", "Scapular Push-Ups (Serratus Activation)", "STAGE F - ACTIVATION",
        "Chest", "Shoulders, Upper Back, Core", "Bodyweight", "ACTIVATION",
        "ActivationScapPushup_Rep", 2.8,
        ["mat_muscle_primary_upper_back"], ["mat_muscle_secondary_chest", "mat_muscle_secondary_front_delts", "mat_muscle_secondary_abs"],
        "SIDE", -0.20, 0.48, 70.0, 18.0, 2.25, 0.36,
        _setup_mat_only, _pose_activation_scapular_pushup,
    ),
    StageFRecipe(
        "activation_band_ext_rotation", "Light Band Shoulder External Rotation", "STAGE F - ACTIVATION",
        "Shoulders", "Rear Delts, Upper Back", "Resistance Band", "ACTIVATION",
        "ActivationBandExtRot_Rep", 2.8,
        ["mat_muscle_primary_rear_delts"], ["mat_muscle_secondary_upper_back", "mat_muscle_secondary_forearms"],
        "THREE_QUARTER", 0.04, 0.48, 24.0, 14.0, 2.38, 0.96,
        _setup_band_ext_rot, _pose_activation_band_ext_rotation,
    ),

    # --- 12 Cooldown Static Stretches (calm breathing envelope <= 16 deg) ---
    StageFRecipe(
        "stretch_doorway_chest", "Doorway / Wall Chest Stretch", "STAGE F - STRETCH",
        "Chest", "Front Delts", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchDoorwayChest_Hold", 4.0,
        ["mat_muscle_primary_chest"], ["mat_muscle_secondary_front_delts"],
        "THREE_QUARTER", 0.04, 0.50, 26.0, 14.0, 2.40, 1.00,
        _setup_side_wall, _pose_stretch_doorway_chest,
    ),
    StageFRecipe(
        "stretch_cross_body_shoulder", "Cross-Body Posterior Shoulder Stretch", "STAGE F - STRETCH",
        "Shoulders", "Rear Delts, Upper Back", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchCrossBodyShoulder_Hold", 4.0,
        ["mat_muscle_primary_rear_delts"], ["mat_muscle_secondary_lateral_delts", "mat_muscle_secondary_upper_back"],
        "FRONT", 0.06, 0.50, 14.0, 14.0, 2.32, 1.02,
        _setup_plinth_only, _pose_stretch_cross_body_shoulder,
    ),
    StageFRecipe(
        "stretch_overhead_triceps", "Overhead Triceps Stretch", "STAGE F - STRETCH",
        "Arms", "Triceps, Lats", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchOverheadTriceps_Hold", 4.0,
        ["mat_muscle_primary_triceps"], ["mat_muscle_secondary_lats"],
        "THREE_QUARTER", 0.08, 0.50, 32.0, 14.0, 2.38, 1.06,
        _setup_plinth_only, _pose_stretch_overhead_triceps,
    ),
    StageFRecipe(
        "stretch_gentle_lat", "Gentle Standing / Kneeling Lat Stretch", "STAGE F - STRETCH",
        "Back", "Lats, Obliques", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchGentleLat_Hold", 4.0,
        ["mat_muscle_primary_lats"], ["mat_muscle_secondary_obliques"],
        "FRONT", 0.08, 0.50, 12.0, 14.0, 2.40, 1.04,
        _setup_plinth_only, _pose_stretch_gentle_lat,
    ),
    StageFRecipe(
        "stretch_upper_back", "Upper-Back Protraction Reach Stretch", "STAGE F - STRETCH",
        "Back", "Upper Back, Mid Back", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchUpperBack_Hold", 4.0,
        ["mat_muscle_primary_upper_back"], ["mat_muscle_secondary_mid_back"],
        "THREE_QUARTER", 0.04, 0.50, 48.0, 14.0, 2.32, 0.98,
        _setup_plinth_only, _pose_stretch_upper_back,
    ),
    StageFRecipe(
        "stretch_biceps_wall", "Wall / Extended-Arm Biceps Stretch", "STAGE F - STRETCH",
        "Arms", "Biceps, Chest, Forearms", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchBicepsWall_Hold", 4.0,
        ["mat_muscle_primary_biceps"], ["mat_muscle_secondary_forearms", "mat_muscle_secondary_chest"],
        "THREE_QUARTER", 0.04, 0.50, 30.0, 14.0, 2.42, 0.98,
        _setup_side_wall, _pose_stretch_biceps_wall,
    ),
    StageFRecipe(
        "stretch_hip_flexor_kneel", "Half-Kneeling Hip Flexor Stretch", "STAGE F - STRETCH",
        "Legs", "Hip Flexors, Quads", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchHipFlexorKneel_Hold", 4.0,
        ["mat_muscle_primary_hip_flexors"], ["mat_muscle_secondary_quads", "mat_muscle_secondary_glutes"],
        "SIDE", -0.10, 0.50, 74.0, 15.0, 2.22, 0.56,
        _setup_mat_only, _pose_stretch_hip_flexor_kneel,
    ),
    StageFRecipe(
        "stretch_standing_quad", "Supported Standing Quadriceps Stretch", "STAGE F - STRETCH",
        "Quads", "Hip Flexors", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchStandingQuad_Hold", 4.0,
        ["mat_muscle_primary_quads"], ["mat_muscle_secondary_hip_flexors"],
        "SIDE", 0.02, 0.50, 78.0, 14.0, 2.40, 0.92,
        _setup_front_wall, _pose_stretch_standing_quad,
    ),
    StageFRecipe(
        "stretch_supine_hamstring", "Gentle Supine / Seated Hamstring Stretch", "STAGE F - STRETCH",
        "Hamstrings", "Calves, Glutes", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchSupineHamstring_Hold", 4.0,
        ["mat_muscle_primary_hamstrings"], ["mat_muscle_secondary_calves", "mat_muscle_secondary_glutes"],
        "SIDE", -0.14, 0.50, 72.0, 18.0, 2.26, 0.44,
        _setup_mat_only, _pose_stretch_supine_hamstring,
    ),
    StageFRecipe(
        "stretch_figure_four_glute", "Supine / Seated Figure-Four Glute Stretch", "STAGE F - STRETCH",
        "Glutes", "Hips, Hamstrings", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchFigureFourGlute_Hold", 4.0,
        ["mat_muscle_primary_glutes"], ["mat_muscle_secondary_hamstrings"],
        "THREE_QUARTER", -0.16, 0.50, 42.0, 24.0, 2.22, 0.36,
        _setup_mat_only, _pose_stretch_figure_four_glute,
    ),
    StageFRecipe(
        "stretch_standing_calf", "Wall Standing Calf Stretch", "STAGE F - STRETCH",
        "Calves", "Achilles, Ankles", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchStandingCalf_Hold", 4.0,
        ["mat_muscle_primary_calves"], ["mat_muscle_secondary_hamstrings"],
        "SIDE", 0.02, 0.50, 78.0, 14.0, 2.40, 0.90,
        _setup_front_wall, _pose_stretch_standing_calf,
    ),
    StageFRecipe(
        "stretch_gentle_adductor", "Gentle Seated Butterfly Adductor Stretch", "STAGE F - STRETCH",
        "Legs", "Hips, Glutes", "Bodyweight", "STATIC_STRETCH_HOLD",
        "StretchGentleAdductor_Hold", 4.0,
        ["mat_muscle_primary_glutes"], ["mat_muscle_secondary_hip_flexors"],
        "FRONT", -0.18, 0.50, 16.0, 22.0, 2.18, 0.34,
        _setup_mat_only, _pose_stretch_gentle_adductor,
    ),

    # --- 3 New Active Recovery / Breathing / Foam-Rolling ---
    StageFRecipe(
        "recovery_box_breathing", "Relaxed Breathing Down-Regulation (4-4-4-4)", "STAGE F - RECOVERY",
        "Core", "Diaphragm, Posture", "Bodyweight", "ISOMETRIC_STATIC_HOLD",
        "RecoveryBoxBreathing_Calm", 4.0,
        ["mat_muscle_primary_abs"], ["mat_muscle_secondary_upper_back"],
        "THREE_QUARTER", -0.16, 0.50, 24.0, 20.0, 2.16, 0.38,
        _setup_mat_only, _pose_recovery_box_breathing,
    ),
    StageFRecipe(
        "recovery_foam_roll_upper_back", "Optional Gentle Foam Roll — Upper Back", "STAGE F - RECOVERY",
        "Upper Back", "Mid Back, Lats", "Foam Roller", "ACTIVE_RECOVERY",
        "RecoveryFoamRollUpperBack_Flow", 3.2,
        ["mat_muscle_primary_upper_back"], ["mat_muscle_secondary_mid_back", "mat_muscle_secondary_lats"],
        "SIDE", -0.18, 0.48, 70.0, 18.0, 2.26, 0.32,
        _setup_foam_roller, _pose_recovery_foam_roll_upper_back,
    ),
    StageFRecipe(
        "recovery_foam_roll_glutes_quads", "Optional Gentle Foam Roll — Glutes & Quads", "STAGE F - RECOVERY",
        "Quads", "Glutes, Core", "Foam Roller", "ACTIVE_RECOVERY",
        "RecoveryFoamRollQuads_Flow", 3.2,
        ["mat_muscle_primary_quads"], ["mat_muscle_secondary_glutes", "mat_muscle_secondary_abs"],
        "SIDE", -0.20, 0.48, 72.0, 18.0, 2.28, 0.28,
        _setup_foam_roller, _pose_recovery_foam_roll_glutes_quads,
    ),
]

assert len(STAGE_F_RECIPES) == 27, f"Expected 27 genuinely new Stage F4 recipes, got {len(STAGE_F_RECIPES)}"
