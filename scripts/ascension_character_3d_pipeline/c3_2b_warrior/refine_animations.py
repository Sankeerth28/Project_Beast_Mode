#!/usr/bin/env python3
"""
Stage C3.2B — Skeletal Animation & Natural Posing Refinement (53-Bone Rig):
Re-authors all 9 GLB actions with:
  - True heroic weight distribution, natural contrapposto pelvis shift, athletic knee/ankle grounding
  - Relaxed shoulders & natural breathing spine/neck/head cadence
  - Natural finger & thumb curl tailored per animation (relaxed curve vs guarded grip vs victory fist)
  - Exact world-space-to-bone-local matrix conversion so every joint & foot contact is grounded
"""

import math
import bpy
from mathutils import Euler, Matrix, Vector


def _set_world_rot_euler(rig_obj, bone_name: str, world_euler_deg: tuple):
    """Apply an incremental world-space XYZ Euler rotation cleanly in `bone_name`'s local XYZ channels."""
    pb = rig_obj.pose.bones.get(bone_name)
    if pb is None:
        return
    rx, ry, rz = (math.radians(a) for a in world_euler_deg)
    r_world = Euler((rx, ry, rz), "XYZ").to_matrix()
    m_rest = pb.bone.matrix_local.to_3x3()
    r_local = m_rest.inverted() @ r_world @ m_rest
    pb.rotation_mode = "XYZ"
    pb.rotation_euler = r_local.to_euler("XYZ")


def _curl_hand(rig_obj, side: str, curl_amount: float = 0.55):
    """
    Set natural anatomical finger curl (`curl_amount` in [0.0..1.0]) and thumb opposition
    using verified MakeHuman bone local X flexion.
    """
    fingers = [
        ("index", 0.85, 0.90, 0.70),
        ("middle", 0.95, 1.00, 0.75),
        ("ring", 1.05, 1.05, 0.80),
        ("pinky", 1.15, 1.10, 0.85),
    ]
    for fname, s1, s2, s3 in fingers:
        for seg, sc in (("01", s1), ("02", s2), ("03", s3)):
            pb = rig_obj.pose.bones.get(f"{fname}_{seg}_{side}")
            if pb:
                pb.rotation_mode = "XYZ"
                base = 42.0 if seg == "01" else (48.0 if seg == "02" else 34.0)
                pb.rotation_euler = (math.radians(base * curl_amount * sc), 0.0, 0.0)

    sgn = 1.0 if side == "l" else -1.0
    t1 = rig_obj.pose.bones.get(f"thumb_01_{side}")
    t2 = rig_obj.pose.bones.get(f"thumb_02_{side}")
    t3 = rig_obj.pose.bones.get(f"thumb_03_{side}")
    if t1:
        t1.rotation_mode = "XYZ"
        t1.rotation_euler = (
            math.radians(16.0 * curl_amount),
            math.radians(20.0 * curl_amount * sgn),
            math.radians(-14.0 * curl_amount * sgn),
        )
    if t2:
        t2.rotation_mode = "XYZ"
        t2.rotation_euler = (math.radians(24.0 * curl_amount), 0.0, 0.0)
    if t3:
        t3.rotation_mode = "XYZ"
        t3.rotation_euler = (math.radians(20.0 * curl_amount), 0.0, 0.0)


def _clear_pose(rig_obj):
    for pb in rig_obj.pose.bones:
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_mode = "XYZ"
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)


def _apply_pose_spec(rig_obj, spec: dict):
    """Apply full body pose dictionary (direct local eulers for arms + exact world-delta eulers for legs/pelvis/spine/head)."""
    _clear_pose(rig_obj)

    # 1. Pelvis, Spine, Neck, Head (world-aligned intuitive angles: +X=pitch back/chest up, +Y=tilt right, +Z=yaw left)
    for bname in ("pelvis", "spine_01", "spine_02", "spine_03", "neck_01", "head"):
        if bname in spec:
            _set_world_rot_euler(rig_obj, bname, spec[bname])

    # 2. Legs (world-aligned deltas: +X=flex forward/knee forward, +Y=abduct/adduct, +Z=turnout)
    for bname in ("thigh_l", "thigh_r", "calf_l", "calf_r", "foot_l", "foot_r", "ball_l", "ball_r"):
        if bname in spec:
            _set_world_rot_euler(rig_obj, bname, spec[bname])

    # 3. Clavicles, Upperarms, Lowerarms, Hands (direct verified local MakeHuman Euler convention)
    for bname in ("clavicle_l", "clavicle_r", "upperarm_l", "upperarm_r", "lowerarm_l", "lowerarm_r", "hand_l", "hand_r"):
        if bname in spec:
            pb = rig_obj.pose.bones.get(bname)
            if pb:
                pb.rotation_mode = "XYZ"
                pb.rotation_euler = tuple(math.radians(a) for a in spec[bname])

    # 4. Fingers
    _curl_hand(rig_obj, "l", spec.get("curl_l", 0.55))
    _curl_hand(rig_obj, "r", spec.get("curl_r", 0.55))

    # 5. Pelvis location (ground lowest foot vertex to exact z = 0.0 or offset!)
    if "pelvis_loc" in spec:
        rig_obj.pose.bones["pelvis"].location = Vector(spec["pelvis_loc"])
    bpy.context.view_layer.update()


def _ground_pelvis_to_floor(rig_obj, boot_objs: list):
    """Auto-adjust pelvis Z offset in world space so the lowest boot sole touches z = 0.000 cleanly."""
    if not boot_objs:
        return
    deps = bpy.context.evaluated_depsgraph_get()
    deps.update()
    min_z = 999.0
    for bo in boot_objs:
        if bo is None:
            continue
        eo = bo.evaluated_get(deps)
        me = eo.to_mesh()
        for v in me.vertices:
            wz = (eo.matrix_world @ v.co).z
            if wz < min_z:
                min_z = wz
        eo.to_mesh_clear()
    if min_z < 500.0:
        pb = rig_obj.pose.bones["pelvis"]
        # Pelvis local Z runs ~+Z in armature space; shift pelvis along world Z via bone-local vector
        m_inv = pb.bone.matrix_local.to_3x3().inverted()
        pb.location += m_inv @ Vector((0.0, 0.0, -min_z))
        bpy.context.view_layer.update()


def _bake_action_from_keyframes(rig_obj, action_name: str, frame_end: int, keyframes: list, boot_objs: list):
    """
    Create/replace `action_name` cleanly with smooth BEZIER looping interpolation across all 53 bones.
    `keyframes` = list of `(frame_int, pose_dict)` tuples.
    """
    if action_name in bpy.data.actions:
        bpy.data.actions.remove(bpy.data.actions[action_name])
    act = bpy.data.actions.new(action_name)
    act.use_fake_user = True
    if rig_obj.animation_data is None:
        rig_obj.animation_data_create()
    rig_obj.animation_data.action = act

    scene = bpy.context.scene
    scene.frame_start = 1
    scene.frame_end = frame_end

    # Track active bones
    all_bones = [pb.name for pb in rig_obj.pose.bones if pb.name != "Root"]
    for fr, spec in keyframes:
        scene.frame_set(fr)
        _apply_pose_spec(rig_obj, spec)
        _ground_pelvis_to_floor(rig_obj, boot_objs)
        for bname in all_bones:
            pb = rig_obj.pose.bones[bname]
            pb.keyframe_insert(data_path="rotation_euler", frame=fr)
            if bname == "pelvis":
                pb.keyframe_insert(data_path="location", frame=fr)

    for fc in act.fcurves:
        for kp in fc.keyframe_points:
            kp.interpolation = "BEZIER"
            kp.handle_left_type = "AUTO_CLAMPED"
            kp.handle_right_type = "AUTO_CLAMPED"

    act.frame_range = (1, frame_end)
    return act


def _heroic_base_spec() -> dict:
    """Confident grounded Spartan heroic stance (weight subtly over left hip, relaxed natural shoulders & arms)."""
    return {
        "pelvis": (0.0, 1.8, -5.0),
        "spine_01": (1.5, -1.2, 2.0),
        "spine_02": (1.2, -0.8, 2.0),
        "spine_03": (-2.0, -0.5, 2.5),
        "neck_01": (1.0, 0.5, -1.0),
        "head": (1.5, 0.5, 2.5),
        # Grounded slightly athletic leg stance (tiny turnout + slight knee softness)
        "thigh_l": (3.0, -2.0, 4.0),
        "calf_l": (-5.0, 0.0, 0.0),
        "foot_l": (2.0, 1.0, 0.0),
        "thigh_r": (-3.5, 2.5, -5.0),
        "calf_r": (-4.0, 0.0, 0.0),
        "foot_r": (7.5, -1.5, 0.0),
        # Relaxed Spartan arms hanging naturally at sides
        "clavicle_l": (0.0, 0.0, -2.5),
        "clavicle_r": (0.0, 0.0, 2.5),
        "upperarm_l": (2.5, 0.0, -47.0),
        "upperarm_r": (3.2, 0.0, 47.5),
        "lowerarm_l": (0.0, -10.5, 5.0),
        "lowerarm_r": (0.0, 12.5, -5.0),
        "hand_l": (0.0, 0.0, -4.0),
        "hand_r": (0.0, 0.0, 4.0),
        "curl_l": 0.44,
        "curl_r": 0.46,
    }


def build_refined_warrior_animations(rig_obj, boot_objs: list):
    print("[ANIM C3.2B] Re-authoring all 9 53-bone skeletal animations with grounded stances & natural hands...", flush=True)

    def _merge(base, patch):
        out = dict(base)
        out.update(patch)
        return out

    base = _heroic_base_spec()

    # 1. idle_breathing (70f seamless loop: natural breath cadence + micro head/arm sway + grounded weight)
    idle_a = _merge(base, {})
    idle_b = _merge(base, {
        "spine_03": (-5.5, -0.5, 2.5),
        "head": (3.2, 0.8, 3.8),
        "clavicle_l": (0.0, 0.0, -1.2),
        "clavicle_r": (0.0, 0.0, 1.2),
        "upperarm_l": (1.8, 0.0, -45.2),
        "upperarm_r": (2.5, 0.0, 45.8),
        "lowerarm_l": (0.0, -12.5, 5.5),
        "lowerarm_r": (0.0, 14.5, -5.5),
        "curl_l": 0.48,
        "curl_r": 0.50,
    })
    _bake_action_from_keyframes(rig_obj, "idle_breathing", 70, [(1, idle_a), (35, idle_b), (70, idle_a)], boot_objs)

    # 2. idle_heroic_shift (80f loop: weight shift left -> right -> center with subtle look around)
    shift_r = _merge(base, {
        "pelvis": (0.5, -2.4, 6.0),
        "spine_01": (1.5, 1.8, -2.5),
        "spine_03": (-3.0, 0.8, -3.0),
        "head": (2.0, -1.5, -5.5),
        "thigh_l": (-4.0, -2.5, 5.0),
        "calf_l": (-4.0, 0.0, 0.0),
        "foot_l": (8.0, 1.5, 0.0),
        "thigh_r": (3.5, 2.0, -4.0),
        "calf_r": (-6.0, 0.0, 0.0),
        "foot_r": (2.5, -1.0, 0.0),
        "upperarm_l": (6.0, 0.0, -47.0),
        "upperarm_r": (2.5, 0.0, 43.0),
        "lowerarm_r": (0.0, 28.0, -8.0),
    })
    _bake_action_from_keyframes(rig_obj, "idle_heroic_shift", 80, [(1, idle_a), (28, idle_b), (54, shift_r), (80, idle_a)], boot_objs)

    # 3. protective_stance (64f loop: braced combat guard, knees bent, torso angled, forearms raised)
    guard_mid = _merge(base, {
        "pelvis": (4.0, 0.0, -18.0),
        "spine_01": (4.0, 0.0, 6.0),
        "spine_02": (3.0, 0.0, 4.0),
        "spine_03": (3.5, 0.0, 4.0),
        "neck_01": (-4.0, 0.0, 3.0),
        "head": (-5.0, 0.0, 6.0),
        "thigh_l": (16.0, -4.0, 10.0),
        "calf_l": (-26.0, 0.0, 0.0),
        "foot_l": (10.0, 2.0, 0.0),
        "thigh_r": (-12.0, 5.0, -12.0),
        "calf_r": (-18.0, 0.0, 0.0),
        "foot_r": (30.0, -2.0, 0.0),
        "clavicle_l": (0.0, 0.0, -4.0),
        "clavicle_r": (0.0, 0.0, 4.0),
        "upperarm_l": (-28.0, 12.0, -28.0),
        "upperarm_r": (-22.0, -10.0, 30.0),
        "lowerarm_l": (0.0, -78.0, 14.0),
        "lowerarm_r": (0.0, 66.0, -12.0),
        "hand_l": (0.0, 0.0, -6.0),
        "hand_r": (0.0, 0.0, 6.0),
        "curl_l": 0.92,
        "curl_r": 0.92,
    })
    guard_b = _merge(guard_mid, {
        "spine_03": (1.0, 0.0, 4.0),
        "upperarm_l": (-26.0, 12.0, -26.5),
        "upperarm_r": (-20.0, -10.0, 28.5),
    })
    _bake_action_from_keyframes(rig_obj, "protective_stance", 64, [(1, guard_mid), (32, guard_b), (64, guard_mid)], boot_objs)

    # 4. victory_celebration (56f: confident grounded Spartan victory salute — chest proud, right/both arms raised cleanly!)
    vic_peak = _merge(base, {
        "pelvis": (-2.0, 0.0, -6.0),
        "spine_01": (-2.5, 0.0, 2.0),
        "spine_03": (-7.5, 0.0, 2.0),
        "neck_01": (-3.0, 0.0, 0.0),
        "head": (-6.0, 0.0, 2.0),
        "thigh_l": (6.0, -3.5, 6.0),
        "calf_l": (-8.0, 0.0, 0.0),
        "foot_l": (2.0, 1.5, 0.0),
        "thigh_r": (-6.0, 4.0, -7.0),
        "calf_r": (-6.0, 0.0, 0.0),
        "foot_r": (12.0, -2.0, 0.0),
        "clavicle_l": (0.0, 0.0, 8.0),
        "clavicle_r": (0.0, 0.0, -8.0),
        "upperarm_l": (-18.0, -12.0, 42.0),
        "upperarm_r": (-18.0, 12.0, -42.0),
        "lowerarm_l": (0.0, -58.0, 8.0),
        "lowerarm_r": (0.0, 58.0, -8.0),
        "hand_l": (0.0, 0.0, -5.0),
        "hand_r": (0.0, 0.0, 5.0),
        "curl_l": 0.96,
        "curl_r": 0.96,
    })
    _bake_action_from_keyframes(rig_obj, "victory_celebration", 56, [(1, idle_a), (22, vic_peak), (36, vic_peak), (56, idle_a)], boot_objs)

    # 5. entry_intro (48f: warrior steps into confident heroic stance)
    intro_start = _merge(base, {
        "pelvis": (3.0, 0.0, -12.0),
        "spine_03": (4.0, 0.0, 5.0),
        "head": (6.0, 0.0, -8.0),
        "upperarm_l": (-8.0, 0.0, -40.0),
        "upperarm_r": (12.0, 0.0, 40.0),
        "lowerarm_l": (0.0, -36.0, 8.0),
        "lowerarm_r": (0.0, 26.0, -8.0),
        "curl_l": 0.65,
        "curl_r": 0.65,
    })
    _bake_action_from_keyframes(rig_obj, "entry_intro", 48, [(1, intro_start), (26, idle_b), (48, idle_a)], boot_objs)

    # 6. training_prep (60f: ready braced athletic warm-up prep)
    prep_peak = _merge(guard_mid, {
        "upperarm_l": (-32.0, 14.0, -22.0),
        "upperarm_r": (-32.0, -14.0, 22.0),
        "lowerarm_l": (0.0, -84.0, 12.0),
        "lowerarm_r": (0.0, 84.0, -12.0),
        "curl_l": 0.94,
        "curl_r": 0.94,
    })
    _bake_action_from_keyframes(rig_obj, "training_prep", 60, [(1, idle_a), (26, prep_peak), (40, prep_peak), (60, idle_a)], boot_objs)

    # 7. pr_achievement (60f: strong double-fist victory punch upward)
    pr_peak = _merge(vic_peak, {
        "upperarm_l": (-22.0, -10.0, 54.0),
        "upperarm_r": (-22.0, 10.0, -54.0),
        "lowerarm_l": (0.0, -46.0, 6.0),
        "lowerarm_r": (0.0, 46.0, -6.0),
        "curl_l": 0.98,
        "curl_r": 0.98,
    })
    _bake_action_from_keyframes(rig_obj, "pr_achievement", 60, [(1, idle_a), (24, pr_peak), (38, pr_peak), (60, idle_a)], boot_objs)

    # 8. meditation_recovery (84f: calm grounded centered breathing with gentle closed eyes/head bow)
    med_mid = _merge(base, {
        "pelvis": (0.0, 0.0, 0.0),
        "spine_01": (0.0, 0.0, 0.0),
        "spine_03": (-1.5, 0.0, 0.0),
        "head": (5.5, 0.0, 0.0),
        "thigh_l": (2.0, -2.0, 4.0),
        "calf_l": (-3.5, 0.0, 0.0),
        "foot_l": (1.5, 1.0, 0.0),
        "thigh_r": (2.0, 2.0, -4.0),
        "calf_r": (-3.5, 0.0, 0.0),
        "foot_r": (1.5, -1.0, 0.0),
        "upperarm_l": (-6.0, 0.0, -36.0),
        "upperarm_r": (-6.0, 0.0, 36.0),
        "lowerarm_l": (0.0, -38.0, 8.0),
        "lowerarm_r": (0.0, 38.0, -8.0),
        "curl_l": 0.42,
        "curl_r": 0.42,
    })
    _bake_action_from_keyframes(rig_obj, "meditation_recovery", 84, [(1, idle_a), (42, med_mid), (84, idle_a)], boot_objs)

    # 9. rank_evolution (70f: power-up surge -> chest expansion -> confident settle)
    evo_peak = _merge(base, {
        "spine_03": (-9.0, 0.0, 0.0),
        "head": (-7.0, 0.0, 0.0),
        "clavicle_l": (0.0, 0.0, 4.0),
        "clavicle_r": (0.0, 0.0, -4.0),
        "upperarm_l": (14.0, -10.0, -18.0),
        "upperarm_r": (14.0, 10.0, 18.0),
        "lowerarm_l": (0.0, -42.0, 8.0),
        "lowerarm_r": (0.0, 42.0, -8.0),
        "curl_l": 0.95,
        "curl_r": 0.95,
    })
    _bake_action_from_keyframes(rig_obj, "rank_evolution", 70, [(1, idle_a), (28, evo_peak), (44, evo_peak), (70, idle_a)], boot_objs)

    # Rebuild clean NLA tracks matching all 9 actions so GLB exports all 9 clips cleanly
    while len(rig_obj.animation_data.nla_tracks) > 0:
        rig_obj.animation_data.nla_tracks.remove(rig_obj.animation_data.nla_tracks[0])
    for act in sorted(bpy.data.actions, key=lambda a: a.name):
        trk = rig_obj.animation_data.nla_tracks.new()
        trk.name = act.name
        strip = trk.strips.new(act.name, int(act.frame_range[0]), act)
        strip.name = act.name

    _clear_pose(rig_obj)
    rig_obj.animation_data.action = None
    bpy.context.view_layer.update()
