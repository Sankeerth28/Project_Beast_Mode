"""
Phase 5.8 Stage D — 25 Strength 3D Exercise Expansion Builder & 96-Exercise Manifest Generator.

What this script does:
  1. Preserves all 50 verified Stage A/B/C GLB binaries & thumbnails BYTE-FOR-BYTE
     (verified against `stage_c_manifest_metrics.json` SHA-256 & byte-length checksums).
  2. Generates all 25 Stage D animated GLB models (expanding coverage from 50/96 -> 75/96)
     and writes their 240x150 model-derived PNG thumbnails to `app/src/main/res/drawable-nodpi/`.
  3. Runs deep automated structural, skinning, material, loop-continuity, AND cross-75
     duplicate-animation-signature validation across ALL 75 GLBs.
  4. Writes the updated machine-readable 96-exercise asset manifest to:
       `app/src/main/assets/models/exercise_3d_manifest.json`
     and engineering telemetry to:
       `scripts/ascension_3d_pipeline/stage_d_manifest_metrics.json`
     preserving the 4 strictly separated verification flags:
       - `structurallyValidated`
       - `visualPreviewReviewed` (only true when `--mark-visual-reviewed` is passed AFTER visual inspection)
       - `deviceRenderedVerified` (strictly False without physical-device verification)
       - `techniqueValidated` (strictly False without qualified human review)
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import sys
from typing import Dict, List, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

from anatomical_rig import (
    ANATOMICAL_BUILD_PROFILES,
    SKELETON_JOINTS,
    build_anatomical_character_primitives,
    compute_inverse_bind_matrices,
    evaluate_skeleton_world_matrices,
    joint_local_offset,
)
from build_pilot_assets import PilotExerciseRecipe
from build_stage_ab_library import parse_all_96_catalog_exercises
from gltf_builder import (
    AnimTrackSpec,
    GltfBuilder,
    GltfNodeSpec,
    MeshPrimitiveData,
    Quat,
    Vec3,
    mat4_from_trs,
    mat4_identity,
    mat4_mul,
    quat_from_euler_xyz,
    quat_norm,
)
from stage_d_recipes import STAGE_D_RECIPES
from thumbnail_renderer import render_model_thumbnail_png
from validate_3d_assets import detect_duplicate_animations, validate_glb_asset

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
MODELS_OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "models")
DRAWABLE_NODPI_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "drawable-nodpi")
STAGE_C_METRICS_PATH = os.path.join(SCRIPT_DIR, "stage_c_manifest_metrics.json")
MANIFEST_JSON_PATH = os.path.join(MODELS_OUT_DIR, "exercise_3d_manifest.json")
STAGE_D_METRICS_PATH = os.path.join(SCRIPT_DIR, "stage_d_manifest_metrics.json")

STAGE_D_CAMERA_PRESETS: Dict[str, str] = {
    "close_grip_push_up": "SIDE",
    "db_skullcrusher": "THREE_QUARTER",
    "band_triceps_pushdown": "SIDE",
    "bench_triceps_dip": "SIDE",
    "bodyweight_glute_bridge": "SIDE",
    "single_leg_glute_bridge": "SIDE",
    "db_hip_thrust": "SIDE",
    "cable_glute_kickback": "SIDE",
    "band_glute_kickback": "SIDE",
    "band_lateral_walk": "FRONT",
    "machine_hip_abduction": "FRONT",
    "step_up_glute_bias": "THREE_QUARTER",
    "bodyweight_squat": "THREE_QUARTER",
    "goblet_squat": "THREE_QUARTER",
    "barbell_back_squat": "THREE_QUARTER",
    "barbell_front_squat": "THREE_QUARTER",
    "bulgarian_split_squat": "SIDE",
    "walking_lunge": "SIDE",
    "reverse_lunge": "SIDE",
    "band_squat": "THREE_QUARTER",
    "db_romanian_deadlift": "SIDE",
    "single_leg_db_rdl": "SIDE",
    "lying_leg_curl": "SIDE",
    "back_extension_45": "SIDE",
    "slider_hamstring_curl": "SIDE",
}

STAGE_D_MOTION_TYPES: Dict[str, str] = {
    "walking_lunge": "ALTERNATING",
    "band_lateral_walk": "LOCOMOTION",
}


def _sha256_file(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def build_stage_d_recipe(
    recipe: PilotExerciseRecipe,
    visual_preview_reviewed: bool,
    num_keyframes: int = 33,
) -> Dict:
    """Builds a single Stage D GLB + 240x150 drawable-nodpi thumbnail with TRS animation tracks."""
    builder = GltfBuilder(generator="Project Beast Mode Ascension 3.0 Skinned Pipeline v2.2-StageD")

    char_mats, char_prims = build_anatomical_character_primitives(
        primary_materials=recipe.primary_materials,
        secondary_materials=recipe.secondary_materials,
        build_profile="neutral",
    )
    for m in char_mats:
        builder.add_material(m)
    char_mesh_idx = builder.add_mesh(f"Athlete_{recipe.exercise_id}", char_prims)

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

    extra_nodes, thumb_rigid_specs = recipe.setup_equipment(builder, joint_node_indices)

    for name, node_idx in extra_nodes.items():
        if name in initial_pose.extra_node_translations:
            builder.nodes[node_idx].translation = initial_pose.extra_node_translations[name]
        if name in initial_pose.extra_node_rotations:
            builder.nodes[node_idx].rotation = quat_norm(initial_pose.extra_node_rotations[name])
        if name in initial_pose.extra_node_scales:
            builder.nodes[node_idx].scale = initial_pose.extra_node_scales[name]

    times = [recipe.duration_sec * (k / (num_keyframes - 1)) for k in range(num_keyframes)]
    pelvis_translations: List[Vec3] = []
    joint_rot_tracks: Dict[int, List[Quat]] = {j.index: [] for j in SKELETON_JOINTS}
    extra_trans_tracks: Dict[str, List[Vec3]] = {name: [] for name in extra_nodes}
    extra_rot_tracks: Dict[str, List[Quat]] = {name: [] for name in extra_nodes}
    extra_scale_tracks: Dict[str, List[Vec3]] = {name: [] for name in extra_nodes}

    for k in range(num_keyframes):
        u = k / (num_keyframes - 1)
        pose = recipe.pose_at(u)
        pelvis_translations.append(pose.pelvis_translation)
        for j in SKELETON_JOINTS:
            q = quat_norm(pose.joint_rotations.get(j.index, (0.0, 0.0, 0.0, 1.0)))
            if joint_rot_tracks[j.index]:
                prev = joint_rot_tracks[j.index][-1]
                if prev[0] * q[0] + prev[1] * q[1] + prev[2] * q[2] + prev[3] * q[3] < 0.0:
                    q = (-q[0], -q[1], -q[2], -q[3])
            joint_rot_tracks[j.index].append(q)
        for name in extra_nodes:
            extra_trans_tracks[name].append(pose.extra_node_translations.get(name, (0.0, 0.0, 0.0)))
            eq = quat_norm(pose.extra_node_rotations.get(name, (0.0, 0.0, 0.0, 1.0)))
            if extra_rot_tracks[name]:
                prev_e = extra_rot_tracks[name][-1]
                if prev_e[0] * eq[0] + prev_e[1] * eq[1] + prev_e[2] * eq[2] + prev_e[3] * eq[3] < 0.0:
                    eq = (-eq[0], -eq[1], -eq[2], -eq[3])
            extra_rot_tracks[name].append(eq)
            extra_scale_tracks[name].append(pose.extra_node_scales.get(name, (1.0, 1.0, 1.0)))

    tracks: List[AnimTrackSpec] = [
        AnimTrackSpec(joint_node_indices[0], "translation", times, pelvis_translations)
    ]
    for j in SKELETON_JOINTS:
        rots_seq = joint_rot_tracks[j.index]
        is_non_identity = any(
            abs(q[3] - 1.0) > 1e-4 or abs(q[0]) + abs(q[1]) + abs(q[2]) > 1e-4
            for q in rots_seq
        )
        if is_non_identity:
            tracks.append(AnimTrackSpec(joint_node_indices[j.index], "rotation", times, rots_seq))

    for name, node_idx in extra_nodes.items():
        e_trans = extra_trans_tracks[name]
        if any(
            abs(v[0] - e_trans[0][0]) + abs(v[1] - e_trans[0][1]) + abs(v[2] - e_trans[0][2]) > 1e-5
            for v in e_trans
        ):
            tracks.append(AnimTrackSpec(node_idx, "translation", times, e_trans))
        e_rots = extra_rot_tracks[name]
        if any(
            abs(q[3] - 1.0) > 1e-4 or abs(q[0]) + abs(q[1]) + abs(q[2]) > 1e-4
            for q in e_rots
        ):
            tracks.append(AnimTrackSpec(node_idx, "rotation", times, e_rots))
        e_scales = extra_scale_tracks[name]
        if any(
            abs(s[0] - 1.0) > 1e-4 or abs(s[1] - 1.0) > 1e-4 or abs(s[2] - 1.0) > 1e-4
            for s in e_scales
        ):
            tracks.append(AnimTrackSpec(node_idx, "scale", times, e_scales))

    builder.add_animation(recipe.clip_name, tracks)

    os.makedirs(MODELS_OUT_DIR, exist_ok=True)
    glb_path = os.path.join(MODELS_OUT_DIR, recipe.glb_filename)
    glb_bytes = builder.build_glb()
    with open(glb_path, "wb") as f:
        f.write(glb_bytes)

    os.makedirs(DRAWABLE_NODPI_DIR, exist_ok=True)
    thumb_path = os.path.join(DRAWABLE_NODPI_DIR, recipe.thumbnail_filename)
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
            ex_r = thumb_pose.extra_node_rotations.get(ex_name, (0.0, 0.0, 0.0, 1.0))
            ex_s = thumb_pose.extra_node_scales.get(ex_name, (1.0, 1.0, 1.0))
            rigid_instances.append((prim_list, mat4_from_trs(ex_t, ex_r, ex_s)))

    materials_map = {m.name: m for m in builder.materials}
    render_model_thumbnail_png(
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

    m_type = STAGE_D_MOTION_TYPES.get(recipe.exercise_id, "REPETITION")
    validation = validate_glb_asset(
        glb_path=glb_path,
        expected_clip_name=recipe.clip_name,
        expected_primary_mats=list(recipe.primary_materials.values()),
        expected_secondary_mats=list(recipe.secondary_materials.values()),
        thumbnail_path=thumb_path,
        motion_type=m_type,
    )
    if not validation["ok"]:
        raise RuntimeError(f"Validation failed for {recipe.exercise_id}: {validation['errors']}")

    return {
        "exerciseId": recipe.exercise_id,
        "displayName": recipe.display_name,
        "majorGroup": recipe.major_group,
        "stage": "STAGE_D",
        "status": "COMPLETED_STAGE_D",
        "assetPath": f"models/{recipe.glb_filename}",
        "thumbnailDrawableName": recipe.thumbnail_filename.replace(".png", ""),
        "clipName": recipe.clip_name,
        "durationSec": recipe.duration_sec,
        "defaultCameraPreset": STAGE_D_CAMERA_PRESETS[recipe.exercise_id],
        "cameraTargetY": recipe.camera_target_y,
        "primaryMuscleMaterials": list(recipe.primary_materials.values()),
        "secondaryMuscleMaterials": list(recipe.secondary_materials.values()),
        "sharedAnimationFrom": None,
        "structurallyValidated": True,
        "visualPreviewReviewed": visual_preview_reviewed,
        "deviceRenderedVerified": False,
        "techniqueValidated": False,
        "sha256": _sha256_file(glb_path),
        **validation,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Build Phase 5.8 Stage D 3D Exercise Library (75/96)")
    parser.add_argument(
        "--mark-visual-reviewed",
        action="store_true",
        help="Set visualPreviewReviewed=true for Stage D models ONLY after actual inspection of contact sheets & trajectory strips.",
    )
    args = parser.parse_args()

    print("=== Phase 5.8 Stage D — Strength 3D Exercise Expansion Builder (50 -> 75 / 96) ===")

    # 1. Verify all 50 preserved Stage A/B/C assets BYTE-FOR-BYTE via SHA-256 & byte length
    with open(STAGE_C_METRICS_PATH, "r", encoding="utf-8") as f:
        stage_c_doc = json.load(f)

    completed_by_id: Dict[str, Dict] = {}
    stage_d_planned_ids: List[str] = []
    pending_status_by_id: Dict[str, str] = {}
    glb_paths_by_id: Dict[str, str] = {}

    for ex in stage_c_doc["exercises"]:
        ex_id = ex["exerciseId"]
        status = ex["status"]
        if status in ("COMPLETED_PILOT", "COMPLETED_STAGE_B", "COMPLETED_STAGE_C"):
            glb_path = os.path.join(REPO_ROOT, "app", "src", "main", "assets", ex["assetPath"])
            thumb_path = os.path.join(DRAWABLE_NODPI_DIR, f"{ex['thumbnailDrawableName']}.png")
            val = validate_glb_asset(
                glb_path=glb_path,
                expected_clip_name=ex["clipName"],
                expected_primary_mats=ex["primaryMuscleMaterials"],
                expected_secondary_mats=ex["secondaryMuscleMaterials"],
                thumbnail_path=thumb_path,
            )
            if not val["ok"]:
                raise RuntimeError(f"Preserved Stage A/B/C validation failed for {ex_id}: {val['errors']}")
            actual_sha = _sha256_file(glb_path)
            if actual_sha != ex["sha256"]:
                raise RuntimeError(
                    f"Preserved asset SHA-256 drift for {ex_id}: expected {ex['sha256']}, got {actual_sha}"
                )
            if val["fileSizeBytes"] != ex["fileSizeBytes"]:
                raise RuntimeError(
                    f"Preserved asset byte drift for {ex_id}: expected {ex['fileSizeBytes']}, got {val['fileSizeBytes']}"
                )
            completed_by_id[ex_id] = {
                "exerciseId": ex_id,
                "displayName": ex["displayName"],
                "stage": ex["stage"],
                "status": status,
                "assetPath": ex["assetPath"],
                "thumbnailDrawableName": ex["thumbnailDrawableName"],
                "clipName": ex["clipName"],
                "durationSec": ex["durationSec"],
                "defaultCameraPreset": ex["defaultCameraPreset"],
                "cameraTargetY": ex["cameraTargetY"],
                "primaryMuscleMaterials": ex["primaryMuscleMaterials"],
                "secondaryMuscleMaterials": ex["secondaryMuscleMaterials"],
                "sharedAnimationFrom": None,
                "structurallyValidated": True,
                "visualPreviewReviewed": True,
                "deviceRenderedVerified": False,
                "techniqueValidated": False,
                "sha256": actual_sha,
                **val,
            }
            glb_paths_by_id[ex_id] = glb_path
        elif status == "PENDING_STAGE_D":
            stage_d_planned_ids.append(ex_id)
        else:
            pending_status_by_id[ex_id] = status

    print(f"  [PRESERVED 50   ] Verified 50/50 Stage A/B/C GLBs & thumbnails byte-for-byte (SHA-256 exact)")

    recipe_ids = [r.exercise_id for r in STAGE_D_RECIPES]
    assert recipe_ids == stage_d_planned_ids, (
        f"Stage D recipe list mismatch!\nExpected: {stage_d_planned_ids}\nActual:   {recipe_ids}"
    )
    assert len(STAGE_D_RECIPES) == 25

    # 2. Build & structurally validate all 25 Stage D exercises
    stage_d_glb_bytes = 0
    stage_d_thumb_bytes = 0
    for recipe in STAGE_D_RECIPES:
        entry = build_stage_d_recipe(recipe, visual_preview_reviewed=args.mark_visual_reviewed)
        completed_by_id[recipe.exercise_id] = entry
        glb_paths_by_id[recipe.exercise_id] = os.path.join(MODELS_OUT_DIR, recipe.glb_filename)
        stage_d_glb_bytes += entry["fileSizeBytes"]
        stage_d_thumb_bytes += entry["thumbnailSizeBytes"]
        print(
            f"  [STAGE D BUILT  ] {recipe.exercise_id:28s} | {entry['fileSizeBytes']:7d} B | "
            f"{entry['triangleCount']:4d} tris | {entry['animationChannelCount']:2d} ch | OK"
        )

    assert len(completed_by_id) == 75

    # 3. Cross-75 Duplicate Animation Signature Verification
    sigs, duplicates = detect_duplicate_animations(glb_paths_by_id)
    if duplicates:
        raise RuntimeError(f"Duplicate animations detected across 75 models: {duplicates}")
    print(f"  [UNIQUE MOTION  ] 75/75 distinct motion trajectory signatures (0 duplicates)")

    # 4. Assemble 96-exercise manifest
    catalog_96 = parse_all_96_catalog_exercises()
    manifest_entries: List[Dict] = []
    total_glb_bytes = 0
    total_thumb_bytes = 0

    for item in catalog_96:
        ex_id = item["exerciseId"]
        if ex_id in completed_by_id:
            comp = completed_by_id[ex_id]
            total_glb_bytes += comp["fileSizeBytes"]
            total_thumb_bytes += comp["thumbnailSizeBytes"]
            manifest_entries.append({
                "exerciseId": ex_id,
                "displayName": item["displayName"],
                "primaryMuscle": item["primaryMuscle"],
                "secondaryMuscles": item["secondaryMuscles"],
                "equipment": item["equipment"],
                "catalogOrigin": item["catalogOrigin"],
                "status": comp["status"],
                "stage": comp["stage"],
                "motionType": comp.get("motionType", "REPETITION"),
                "hasAnimated3DModel": True,
                "assetPath": comp["assetPath"],
                "thumbnailDrawableName": comp["thumbnailDrawableName"],
                "clipName": comp["clipName"],
                "durationSec": comp["durationSec"],
                "defaultCameraPreset": comp["defaultCameraPreset"],
                "cameraTargetY": comp["cameraTargetY"],
                "fileSizeBytes": comp["fileSizeBytes"],
                "thumbnailSizeBytes": comp["thumbnailSizeBytes"],
                "triangleCount": comp["triangleCount"],
                "nodeCount": comp["nodeCount"],
                "skinnedJointCount": comp["skinnedJointCount"],
                "animationChannelCount": comp["animationChannelCount"],
                "primaryMuscleMaterials": comp["primaryMuscleMaterials"],
                "secondaryMuscleMaterials": comp["secondaryMuscleMaterials"],
                "sharedAnimationFrom": None,
                "motionSignatureSha256": sigs[ex_id],
                "structurallyValidated": comp["structurallyValidated"],
                "visualPreviewReviewed": comp["visualPreviewReviewed"],
                "deviceRenderedVerified": False,
                "techniqueValidated": False,
                "sha256": comp["sha256"],
            })
        else:
            planned_status = pending_status_by_id[ex_id]
            manifest_entries.append({
                "exerciseId": ex_id,
                "displayName": item["displayName"],
                "primaryMuscle": item["primaryMuscle"],
                "secondaryMuscles": item["secondaryMuscles"],
                "equipment": item["equipment"],
                "catalogOrigin": item["catalogOrigin"],
                "status": planned_status,
                "stage": planned_status.replace("PENDING_", ""),
                "motionType": None,
                "hasAnimated3DModel": False,
                "assetPath": None,
                "thumbnailDrawableName": None,
                "clipName": None,
                "durationSec": None,
                "defaultCameraPreset": None,
                "cameraTargetY": None,
                "fileSizeBytes": 0,
                "thumbnailSizeBytes": 0,
                "triangleCount": 0,
                "nodeCount": 0,
                "skinnedJointCount": 0,
                "animationChannelCount": 0,
                "primaryMuscleMaterials": [],
                "secondaryMuscleMaterials": [],
                "sharedAnimationFrom": None,
                "motionSignatureSha256": None,
                "structurallyValidated": False,
                "visualPreviewReviewed": False,
                "deviceRenderedVerified": False,
                "techniqueValidated": False,
                "sha256": None,
            })

    pending_stage_e = sum(1 for e in manifest_entries if e["status"] == "PENDING_STAGE_E")
    assert pending_stage_e == 21

    manifest_doc = {
        "schemaVersion": "5.8-stage-d",
        "checkpoint": "Phase 5.8 Stage D (75/96 Animated Exercises Complete; 21 Pending Stage E)",
        "totalCatalogExercises": 96,
        "completedAnimatedCount": 75,
        "preservedPilotCount": 6,
        "stageBAddedCount": 21,
        "stageCAddedCount": 23,
        "stageDAddedCount": 25,
        "pendingCount": 21,
        "pendingBreakdown": {
            "PENDING_STAGE_E": pending_stage_e,
        },
        "anatomicalBuildProfilesSupported": list(ANATOMICAL_BUILD_PROFILES.keys()),
        "totalGlbBytes": total_glb_bytes,
        "stageDAddedGlbBytes": stage_d_glb_bytes,
        "totalThumbnailBytes": total_thumb_bytes,
        "stageDAddedThumbnailBytes": stage_d_thumb_bytes,
        "uniqueMotionSignaturesCount": len(set(sigs.values())),
        "duplicateAnimationPairs": [],
        "validationDisclosure": {
            "structurallyValidatedCount": 75,
            "visualPreviewReviewedCount": sum(1 for e in manifest_entries if e["visualPreviewReviewed"]),
            "deviceRenderedVerifiedCount": 0,
            "techniqueValidatedCount": 0,
            "structuralValidationCompleted": True,
            "visualPreviewReviewCompleted": bool(args.mark_visual_reviewed),
            "clinicalOrBiomechanicalValidationCompleted": False,
            "physicalDeviceGpuVerificationCompleted": False,
            "muscleHighlightSemantics": "Intended anatomical involvement (not EMG-measured activation)",
        },
        "exercises": manifest_entries,
    }

    with open(MANIFEST_JSON_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest_doc, f, indent=2)
    with open(STAGE_D_METRICS_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest_doc, f, indent=2)

    print(
        f"\nSUCCESS: 75/96 animated exercises structurally validated "
        f"(6 pilots + 21 Stage B + 23 Stage C + 25 Stage D; 21 explicitly pending Stage E)."
    )
    print(f"Stage D added 25 GLB footprint: {stage_d_glb_bytes:,} bytes ({stage_d_glb_bytes / (1024 * 1024):.2f} MiB)")
    print(f"Total 75 GLB footprint:         {total_glb_bytes:,} bytes ({total_glb_bytes / (1024 * 1024):.2f} MiB)")
    print(f"Stage D added 25 PNG thumbs:    {stage_d_thumb_bytes:,} bytes ({stage_d_thumb_bytes / 1024:.1f} KiB)")
    print(f"Total 75 PNG thumbnails:        {total_thumb_bytes:,} bytes ({total_thumb_bytes / 1024:.1f} KiB)")
    print(f"Visual preview reviewed count:  {manifest_doc['validationDisclosure']['visualPreviewReviewedCount']}/75")


if __name__ == "__main__":
    main()
