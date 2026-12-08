"""
Phase 5.8 Stage A & Stage B — Scalable 3D Exercise Library Builder & 96-Exercise Manifest Generator.

What this script does:
  1. Preserves the 6 verified Phase 4 pilot GLB models and their 6 drawable-nodpi thumbnails untouched.
  2. Generates all 21 remaining Stage B animated GLB models (completing 27/27 of the original library)
     and writes their 240x150 model-derived PNG thumbnails to `app/src/main/res/drawable-nodpi/`.
  3. Runs deep automated structural, skinning, material, and loop-continuity validation across ALL 27 GLBs.
  4. Extracts all 96 stable exercise IDs from `BeastSeedData.kt` + `UniversalExerciseCatalog.kt` and writes
     the machine-readable 96-exercise asset manifest to:
       `app/src/main/assets/models/exercise_3d_manifest.json`
     plus detailed engineering telemetry to:
       `scripts/ascension_3d_pipeline/stage_ab_manifest_metrics.json`.

STRICT SCOPE: Stops at Stage B (27 animated / 69 explicitly pending for Stages C, D, E).
"""

from __future__ import annotations

import json
import os
import re
import sys
from typing import Dict, List, Optional, Tuple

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
from stage_b_recipes import STAGE_B_RECIPES
from thumbnail_renderer import render_model_thumbnail_png
from validate_3d_assets import validate_glb_asset

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
MODELS_OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "models")
DRAWABLE_NODPI_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "drawable-nodpi")
PILOT_METRICS_PATH = os.path.join(SCRIPT_DIR, "pilot_manifest_metrics.json")
MANIFEST_JSON_PATH = os.path.join(MODELS_OUT_DIR, "exercise_3d_manifest.json")
STAGE_AB_METRICS_PATH = os.path.join(SCRIPT_DIR, "stage_ab_manifest_metrics.json")

# Default camera preset per exercise for optimal anatomical readability
STAGE_B_CAMERA_PRESETS: Dict[str, str] = {
    "flat_machine_chest_press": "THREE_QUARTER",
    "seated_shoulder_press": "THREE_QUARTER",
    "cable_chest_fly": "FRONT",
    "triceps_rope_pushdown": "SIDE",
    "overhead_triceps_ext": "SIDE",
    "incline_machine_press": "THREE_QUARTER",
    "pec_deck_fly": "FRONT",
    "cable_lateral_raise": "FRONT",
    "chest_supported_row": "THREE_QUARTER",
    "single_arm_cable_pulldown": "THREE_QUARTER",
    "reverse_pec_deck": "REAR",
    "hammer_curl": "THREE_QUARTER",
    "seated_cable_row": "SIDE",
    "preacher_curl": "THREE_QUARTER",
    "leg_press_hack_squat": "SIDE",
    "leg_extension": "SIDE",
    "seated_leg_curl": "SIDE",
    "standing_calf_raise": "SIDE",
    "cable_crunch": "SIDE",
    "hip_thrust": "SIDE",
    "seated_calf_raise": "SIDE",
}

PILOT_CAMERA_PRESETS: Dict[str, str] = {
    "incline_db_press": "THREE_QUARTER",
    "lat_pulldown": "THREE_QUARTER",
    "db_lateral_raise": "FRONT",
    "incline_db_curl": "THREE_QUARTER",
    "romanian_deadlift": "SIDE",
    "reverse_crunch": "SIDE",
}


def build_stage_b_recipe(recipe: PilotExerciseRecipe, num_keyframes: int = 33) -> Dict:
    """Builds a single Stage B GLB + 240x150 drawable-nodpi thumbnail, supporting extra node rotations."""
    builder = GltfBuilder()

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

    times = [recipe.duration_sec * (k / (num_keyframes - 1)) for k in range(num_keyframes)]
    pelvis_translations: List[Vec3] = []
    joint_rot_tracks: Dict[int, List[Quat]] = {j.index: [] for j in SKELETON_JOINTS}
    extra_trans_tracks: Dict[str, List[Vec3]] = {name: [] for name in extra_nodes}
    extra_rot_tracks: Dict[str, List[Quat]] = {name: [] for name in extra_nodes}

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

    tracks: List[AnimTrackSpec] = [
        AnimTrackSpec(joint_node_indices[0], "translation", times, pelvis_translations)
    ]
    for j in SKELETON_JOINTS:
        rots_seq = joint_rot_tracks[j.index]
        is_non_identity = any(abs(q[3] - 1.0) > 1e-4 or abs(q[0]) + abs(q[1]) + abs(q[2]) > 1e-4 for q in rots_seq)
        if is_non_identity:
            tracks.append(AnimTrackSpec(joint_node_indices[j.index], "rotation", times, rots_seq))
    for name, node_idx in extra_nodes.items():
        tracks.append(AnimTrackSpec(node_idx, "translation", times, extra_trans_tracks[name]))
        e_rots = extra_rot_tracks[name]
        if any(abs(q[3] - 1.0) > 1e-4 or abs(q[0]) + abs(q[1]) + abs(q[2]) > 1e-4 for q in e_rots):
            tracks.append(AnimTrackSpec(node_idx, "rotation", times, e_rots))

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
            rigid_instances.append((prim_list, mat4_from_trs(ex_t, ex_r)))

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

    validation = validate_glb_asset(
        glb_path=glb_path,
        expected_clip_name=recipe.clip_name,
        expected_primary_mats=list(recipe.primary_materials.values()),
        expected_secondary_mats=list(recipe.secondary_materials.values()),
        thumbnail_path=thumb_path,
    )
    if not validation["ok"]:
        raise RuntimeError(f"Validation failed for {recipe.exercise_id}: {validation['errors']}")

    return {
        "exerciseId": recipe.exercise_id,
        "displayName": recipe.display_name,
        "majorGroup": recipe.major_group,
        "stage": "STAGE_B",
        "status": "COMPLETED_STAGE_B",
        "assetPath": f"models/{recipe.glb_filename}",
        "thumbnailDrawableName": recipe.thumbnail_filename.replace(".png", ""),
        "clipName": recipe.clip_name,
        "durationSec": recipe.duration_sec,
        "defaultCameraPreset": STAGE_B_CAMERA_PRESETS[recipe.exercise_id],
        "cameraTargetY": recipe.camera_target_y,
        "primaryMuscleMaterials": list(recipe.primary_materials.values()),
        "secondaryMuscleMaterials": list(recipe.secondary_materials.values()),
        "sharedAnimationFrom": None,
        "techniqueValidated": False,
        "deviceRenderedVerified": False,
        **validation,
    }


def parse_all_96_catalog_exercises() -> List[Dict[str, str]]:
    """Parses all 96 exercises verbatim from BeastSeedData.kt (27) and UniversalExerciseCatalog.kt (69)."""
    seed_path = os.path.join(REPO_ROOT, "app", "src", "main", "java", "com", "example", "data", "db", "BeastSeedData.kt")
    univ_path = os.path.join(REPO_ROOT, "app", "src", "main", "java", "com", "example", "data", "db", "UniversalExerciseCatalog.kt")

    block_re = re.compile(
        r'(?:ExerciseEntity|ex)\(\s*'
        r'id\s*=\s*"([^"]+)",\s*'
        r'name\s*=\s*"([^"]+)",\s*'
        r'primaryMuscle\s*=\s*"([^"]+)",\s*'
        r'secondaryMuscles\s*=\s*"([^"]*)",\s*'
        r'equipment\s*=\s*"([^"]+)"',
        re.MULTILINE,
    )

    exercises: List[Dict[str, str]] = []
    with open(seed_path, "r", encoding="utf-8") as f:
        seed_text = f.read()
    # Restrict to fun exercises() block
    ex_start = seed_text.index("fun exercises()")
    ex_end = seed_text.index("fun programs()")
    for m in block_re.finditer(seed_text[ex_start:ex_end]):
        exercises.append({
            "exerciseId": m.group(1),
            "displayName": m.group(2),
            "primaryMuscle": m.group(3),
            "secondaryMuscles": m.group(4),
            "equipment": m.group(5),
            "catalogOrigin": "ORIGINAL_27",
        })

    with open(univ_path, "r", encoding="utf-8") as f:
        univ_text = f.read()
    u_start = univ_text.index("fun additional69Exercises()")
    u_end = univ_text.index("private val richMetadataById")
    for m in block_re.finditer(univ_text[u_start:u_end]):
        exercises.append({
            "exerciseId": m.group(1),
            "displayName": m.group(2),
            "primaryMuscle": m.group(3),
            "secondaryMuscles": m.group(4),
            "equipment": m.group(5),
            "catalogOrigin": "UNIVERSAL_69",
        })

    assert len(exercises) == 96, f"Expected 96 exercises in catalog, parsed {len(exercises)}"
    return exercises


def assign_planned_stage_for_pending(index_among_69: int) -> str:
    """Assigns the 69 remaining universal exercises across Stages C (23), D (25), and E (21)."""
    if index_among_69 < 23:
        return "PENDING_STAGE_C"
    if index_among_69 < 48:
        return "PENDING_STAGE_D"
    return "PENDING_STAGE_E"


def main() -> None:
    print("=== Phase 5.8 Stage A & Stage B — 3D Exercise Library Builder ===")

    # 1. Load & deeply validate the 6 preserved Phase 4 pilots (WITHOUT modifying their binary files!)
    with open(PILOT_METRICS_PATH, "r", encoding="utf-8") as f:
        pilot_data = json.load(f)

    completed_by_id: Dict[str, Dict] = {}
    for p in pilot_data["pilots"]:
        ex_id = p["exerciseId"]
        glb_path = os.path.join(REPO_ROOT, "app", "src", "main", "assets", p["assetPath"])
        thumb_path = os.path.join(DRAWABLE_NODPI_DIR, f"{p['thumbnailDrawableName']}.png")
        val = validate_glb_asset(
            glb_path=glb_path,
            expected_clip_name=p["clipName"],
            expected_primary_mats=p["primaryMuscleMaterials"],
            expected_secondary_mats=p["secondaryMuscleMaterials"],
            thumbnail_path=thumb_path,
        )
        if not val["ok"]:
            raise RuntimeError(f"Preserved pilot validation failed for {ex_id}: {val['errors']}")
        entry = {
            "exerciseId": ex_id,
            "displayName": p["displayName"],
            "majorGroup": p["majorGroup"],
            "stage": "PILOT",
            "status": "COMPLETED_PILOT",
            "assetPath": p["assetPath"],
            "thumbnailDrawableName": p["thumbnailDrawableName"],
            "clipName": p["clipName"],
            "durationSec": p["durationSec"],
            "defaultCameraPreset": PILOT_CAMERA_PRESETS[ex_id],
            "cameraTargetY": p["cameraTargetY"],
            "primaryMuscleMaterials": p["primaryMuscleMaterials"],
            "secondaryMuscleMaterials": p["secondaryMuscleMaterials"],
            "sharedAnimationFrom": None,
            "techniqueValidated": False,
            "deviceRenderedVerified": False,
            **val,
        }
        completed_by_id[ex_id] = entry
        print(f"  [PRESERVED PILOT] {ex_id:28s} | {val['fileSizeBytes']:7d} B | {val['triangleCount']:4d} tris | OK")

    # 2. Build & validate all 21 Stage B exercises
    for recipe in STAGE_B_RECIPES:
        entry = build_stage_b_recipe(recipe)
        completed_by_id[recipe.exercise_id] = entry
        print(
            f"  [STAGE B BUILT ] {recipe.exercise_id:28s} | {entry['fileSizeBytes']:7d} B | "
            f"{entry['triangleCount']:4d} tris | {entry['animationChannelCount']:2d} ch | OK"
        )

    assert len(completed_by_id) == 27, f"Expected 27 completed exercises, got {len(completed_by_id)}"

    # 3. Build complete 96-exercise machine-readable manifest
    catalog_96 = parse_all_96_catalog_exercises()
    manifest_entries: List[Dict] = []
    pending_idx = 0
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
                "sharedAnimationFrom": comp["sharedAnimationFrom"],
                "structuralValidated": True,
                "techniqueValidated": False,
                "deviceRenderedVerified": False,
            })
        else:
            planned_status = assign_planned_stage_for_pending(pending_idx)
            pending_idx += 1
            manifest_entries.append({
                "exerciseId": ex_id,
                "displayName": item["displayName"],
                "primaryMuscle": item["primaryMuscle"],
                "secondaryMuscles": item["secondaryMuscles"],
                "equipment": item["equipment"],
                "catalogOrigin": item["catalogOrigin"],
                "status": planned_status,
                "stage": planned_status.replace("PENDING_", ""),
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
                "structuralValidated": False,
                "techniqueValidated": False,
                "deviceRenderedVerified": False,
            })

    assert pending_idx == 69, f"Expected 69 pending exercises, got {pending_idx}"

    manifest_doc = {
        "schemaVersion": "5.8-stage-ab",
        "checkpoint": "Phase 5.8 Stage A & Stage B (Original 27-Exercise Library Complete; 69 Pending Stages C-E)",
        "totalCatalogExercises": 96,
        "completedAnimatedCount": 27,
        "preservedPilotCount": 6,
        "stageBAddedCount": 21,
        "pendingCount": 69,
        "pendingBreakdown": {
            "PENDING_STAGE_C": sum(1 for e in manifest_entries if e["status"] == "PENDING_STAGE_C"),
            "PENDING_STAGE_D": sum(1 for e in manifest_entries if e["status"] == "PENDING_STAGE_D"),
            "PENDING_STAGE_E": sum(1 for e in manifest_entries if e["status"] == "PENDING_STAGE_E"),
        },
        "anatomicalBuildProfilesSupported": list(ANATOMICAL_BUILD_PROFILES.keys()),
        "totalGlbBytes": total_glb_bytes,
        "totalThumbnailBytes": total_thumb_bytes,
        "validationDisclosure": {
            "structuralValidationCompleted": True,
            "clinicalOrBiomechanicalValidationCompleted": False,
            "physicalDeviceGpuVerificationCompleted": False,
            "muscleHighlightSemantics": "Intended anatomical involvement (not EMG-measured activation)",
        },
        "exercises": manifest_entries,
    }

    with open(MANIFEST_JSON_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest_doc, f, indent=2)
    with open(STAGE_AB_METRICS_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest_doc, f, indent=2)

    print(
        f"\nSUCCESS: 27/96 animated exercises structurally validated "
        f"(6 preserved pilots + 21 Stage B; 69 explicitly pending)."
    )
    print(f"Total 27 GLB footprint: {total_glb_bytes:,} bytes ({total_glb_bytes / (1024 * 1024):.2f} MiB)")
    print(f"Total 27 PNG thumbnails: {total_thumb_bytes:,} bytes ({total_thumb_bytes / 1024:.1f} KiB)")
    print(f"Manifest written to: {MANIFEST_JSON_PATH}")


if __name__ == "__main__":
    main()
