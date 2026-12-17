"""
Phase 5.8 Stage A & B — Front, Side, and Rear Preview Contact Sheet Generator (Pure Python).

Generates studio inspection contact sheets in `docs/previews/` for human visual and exercise-form review:
  - `docs/previews/stage_ab_contact_sheet_1.png` (Exercises 1–9: Front 0°, Side 90°, Rear 180°)
  - `docs/previews/stage_ab_contact_sheet_2.png` (Exercises 10–18: Front 0°, Side 90°, Rear 180°)
  - `docs/previews/stage_ab_contact_sheet_3.png` (Exercises 19–27: Front 0°, Side 90°, Rear 180°)
  - `docs/previews/anatomy_proportions_comparison.png` (Neutral / Masculine / Feminine shared-rig comparison)
"""

from __future__ import annotations

import os
import sys
from typing import Dict, List, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

from anatomical_rig import (
    SKELETON_JOINTS,
    build_anatomical_character_primitives,
    compute_inverse_bind_matrices,
    evaluate_skeleton_world_matrices,
    joint_local_offset,
)
from build_pilot_assets import PILOT_RECIPES, PilotExerciseRecipe
from equipment_library import build_studio_plinth
from gltf_builder import (
    GltfBuilder,
    GltfNodeSpec,
    MeshPrimitiveData,
    mat4_from_trs,
    mat4_identity,
    mat4_mul,
    quat_from_euler_xyz,
)
from stage_b_recipes import STAGE_B_RECIPES
from stage_c_recipes import STAGE_C_RECIPES
from thumbnail_renderer import render_model_thumbnail_png, write_png_rgb_file

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
PREVIEWS_DIR = os.path.join(REPO_ROOT, "docs", "previews")

# Minimal crisp 5x7 uppercase bitmap font for contact sheet headers & exercise labels
FONT_5X7: Dict[str, List[str]] = {
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "B": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "C": ["01111", "10000", "10000", "10000", "10000", "10000", "01111"],
    "D": ["11110", "10001", "10001", "10001", "10001", "10001", "11110"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "F": ["11111", "10000", "10000", "11110", "10000", "10000", "10000"],
    "G": ["01111", "10000", "10000", "10111", "10001", "10001", "01110"],
    "H": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "I": ["11111", "00100", "00100", "00100", "00100", "00100", "11111"],
    "J": ["00111", "00010", "00010", "00010", "10010", "10010", "01100"],
    "K": ["10001", "10010", "10100", "11000", "10100", "10010", "10001"],
    "L": ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    "M": ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
    "N": ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "P": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    "Q": ["01110", "10001", "10001", "10001", "10101", "10010", "01101"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    "S": ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "U": ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
    "V": ["10001", "10001", "10001", "10001", "01010", "01010", "00100"],
    "W": ["10001", "10001", "10001", "10101", "10101", "11011", "10001"],
    "X": ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
    "Y": ["10001", "10001", "01010", "00100", "00100", "00100", "00100"],
    "Z": ["11111", "00001", "00010", "00100", "01000", "10000", "11111"],
    "0": ["01110", "10011", "10101", "10101", "11001", "10001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "2": ["01110", "10001", "00001", "00110", "01000", "10000", "11111"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    "4": ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    "5": ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    "6": ["01110", "10000", "11110", "10001", "10001", "10001", "01110"],
    "7": ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    "8": ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    "9": ["01110", "10001", "10001", "01111", "00001", "00001", "01110"],
    "-": ["00000", "00000", "00000", "11111", "00000", "00000", "00000"],
    "/": ["00001", "00010", "00100", "00100", "01000", "10000", "00000"],
    ":": ["00000", "00100", "00100", "00000", "00100", "00100", "00000"],
    "(": ["00010", "00100", "01000", "01000", "01000", "00100", "00010"],
    ")": ["01000", "00100", "00010", "00010", "00010", "00100", "01000"],
    ".": ["00000", "00000", "00000", "00000", "00000", "01100", "01100"],
    "_": ["00000", "00000", "00000", "00000", "00000", "00000", "11111"],
    "%": ["11001", "11010", "00100", "00100", "01011", "10011", "00000"],
    " ": ["00000", "00000", "00000", "00000", "00000", "00000", "00000"],
}


def draw_text(
    canvas: bytearray,
    cw: int,
    ch: int,
    x: int,
    y: int,
    text: str,
    color: Tuple[int, int, int],
    scale: int = 1,
) -> None:
    r, g, b = color
    cx = x
    for ch_char in text.upper():
        glyph = FONT_5X7.get(ch_char, FONT_5X7[" "])
        for row_i, row in enumerate(glyph):
            for col_i, bit in enumerate(row):
                if bit == "1":
                    for sy in range(scale):
                        py = y + row_i * scale + sy
                        if py < 0 or py >= ch:
                            continue
                        for sx in range(scale):
                            px = cx + col_i * scale + sx
                            if 0 <= px < cw:
                                idx = (py * cw + px) * 3
                                canvas[idx] = r
                                canvas[idx + 1] = g
                                canvas[idx + 2] = b
        cx += 6 * scale


def fill_rect(
    canvas: bytearray,
    cw: int,
    ch: int,
    x: int,
    y: int,
    w: int,
    h: int,
    color: Tuple[int, int, int],
) -> None:
    r, g, b = color
    for py in range(max(0, y), min(ch, y + h)):
        row_off = py * cw
        for px in range(max(0, x), min(cw, x + w)):
            idx = (row_off + px) * 3
            canvas[idx] = r
            canvas[idx + 1] = g
            canvas[idx + 2] = b


def blit_rgb(
    canvas: bytearray,
    cw: int,
    ch: int,
    dx: int,
    dy: int,
    src: bytearray,
    sw: int,
    sh: int,
) -> None:
    for sy in range(sh):
        py = dy + sy
        if py < 0 or py >= ch:
            continue
        dst_off = (py * cw + dx) * 3
        src_off = (sy * sw) * 3
        canvas[dst_off : dst_off + sw * 3] = src[src_off : src_off + sw * 3]


def _prepare_recipe_scene(recipe: PilotExerciseRecipe):
    builder = GltfBuilder()
    char_mats, char_prims = build_anatomical_character_primitives(
        primary_materials=recipe.primary_materials,
        secondary_materials=recipe.secondary_materials,
    )
    for m in char_mats:
        builder.add_material(m)
    joint_nodes: List[int] = []
    for j in SKELETON_JOINTS:
        idx = builder.add_node(GltfNodeSpec(name=f"joint_{j.name}"), is_root=(j.parent is None))
        joint_nodes.append(idx)
    _, thumb_rigid_specs = recipe.setup_equipment(builder, joint_nodes)
    ibms = compute_inverse_bind_matrices()
    materials_map = {m.name: m for m in builder.materials}
    return char_prims, thumb_rigid_specs, ibms, materials_map


def _build_rigid_instances(pose, world_mats, thumb_rigid_specs) -> List[Tuple[List[MeshPrimitiveData], List[float]]]:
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
            ex_t = pose.extra_node_translations.get(ex_name, (0.0, 0.0, 0.0))
            ex_r = pose.extra_node_rotations.get(ex_name, (0.0, 0.0, 0.0, 1.0))
            ex_s = pose.extra_node_scales.get(ex_name, (1.0, 1.0, 1.0))
            rigid_instances.append((prim_list, mat4_from_trs(ex_t, ex_r, ex_s)))
    return rigid_instances


def render_recipe_tri_view(recipe: PilotExerciseRecipe, tile_w: int = 180, tile_h: int = 135) -> List[bytearray]:
    """Renders Front (0°), Side (90°), and Rear (180°) studio buffers for one exercise recipe."""
    char_prims, thumb_rigid_specs, ibms, materials_map = _prepare_recipe_scene(recipe)
    pose = recipe.pose_at(recipe.thumb_u)
    world_mats = evaluate_skeleton_world_matrices(pose.pelvis_translation, pose.joint_rotations)
    rigid_instances = _build_rigid_instances(pose, world_mats, thumb_rigid_specs)

    views: List[bytearray] = []
    for yaw in (0.0, 90.0, 180.0):
        buf = render_model_thumbnail_png(
            output_path=None,
            skinned_prims=char_prims,
            joint_world_mats=world_mats,
            inverse_bind_mats=ibms,
            rigid_instances=rigid_instances,
            materials_by_name=materials_map,
            camera_yaw_deg=yaw,
            camera_pitch_deg=14.0,
            camera_distance=recipe.thumb_dist + 0.12,
            target_y=recipe.thumb_target_y,
            width=tile_w,
            height=tile_h,
            supersample=1,
        )
        views.append(buf)
    return views


def render_recipe_trajectory_strip(
    recipe: PilotExerciseRecipe,
    phase_samples: Tuple[float, ...] = (0.0, 0.22, 0.48, 0.72, 0.96),
    tile_w: int = 148,
    tile_h: int = 112,
) -> List[bytearray]:
    """Renders 5 sequential animation frames across one full repetition cycle from optimal camera angle."""
    char_prims, thumb_rigid_specs, ibms, materials_map = _prepare_recipe_scene(recipe)
    frames: List[bytearray] = []
    for u in phase_samples:
        pose = recipe.pose_at(u)
        world_mats = evaluate_skeleton_world_matrices(pose.pelvis_translation, pose.joint_rotations)
        rigid_instances = _build_rigid_instances(pose, world_mats, thumb_rigid_specs)
        buf = render_model_thumbnail_png(
            output_path=None,
            skinned_prims=char_prims,
            joint_world_mats=world_mats,
            inverse_bind_mats=ibms,
            rigid_instances=rigid_instances,
            materials_by_name=materials_map,
            camera_yaw_deg=recipe.thumb_yaw,
            camera_pitch_deg=recipe.thumb_pitch,
            camera_distance=recipe.thumb_dist + 0.10,
            target_y=recipe.thumb_target_y,
            width=tile_w,
            height=tile_h,
            supersample=1,
        )
        frames.append(buf)
    return frames


def build_contact_sheet(
    sheet_num: int,
    total_sheets: int,
    stage_banner: str,
    recipes: List[PilotExerciseRecipe],
    output_path: str,
    stage_tag_fn=None,
) -> int:
    tile_w, tile_h = 180, 135
    pad = 10
    label_h = 22
    header_h = 46
    cols = 3
    rows = len(recipes)
    cw = pad + cols * (tile_w + pad)
    ch = header_h + rows * (label_h + tile_h + pad) + pad

    canvas = bytearray(cw * ch * 3)
    fill_rect(canvas, cw, ch, 0, 0, cw, ch, (14, 16, 22))
    fill_rect(canvas, cw, ch, 0, 0, cw, header_h - 4, (22, 26, 35))
    draw_text(
        canvas, cw, ch, 12, 10,
        f"{stage_banner} - SHEET {sheet_num}/{total_sheets} (FRONT / SIDE / REAR)",
        (244, 185, 66), scale=1,
    )
    draw_text(
        canvas, cw, ch, 12, 26,
        "PROCEDURAL 3D PREVIEWS - HUMAN VISUAL AND TECHNIQUE REVIEW REQUIRED",
        (165, 175, 195), scale=1,
    )

    view_labels = ["FRONT (0)", "SIDE (90)", "REAR (180)"]
    for r_idx, recipe in enumerate(recipes):
        y_top = header_h + r_idx * (label_h + tile_h + pad)
        if stage_tag_fn is not None:
            tag = stage_tag_fn(recipe)
        else:
            tag = "PILOT" if recipe in PILOT_RECIPES else "STAGE B"
        fill_rect(canvas, cw, ch, pad, y_top, cw - 2 * pad, label_h - 2, (28, 33, 44))
        draw_text(
            canvas, cw, ch, pad + 6, y_top + 7,
            f"{recipe.display_name} [{tag} - {recipe.major_group}]",
            (238, 242, 248), scale=1,
        )
        views = render_recipe_tri_view(recipe, tile_w=tile_w, tile_h=tile_h)
        for c_idx, vbuf in enumerate(views):
            tx = pad + c_idx * (tile_w + pad)
            ty = y_top + label_h
            blit_rgb(canvas, cw, ch, tx, ty, vbuf, tile_w, tile_h)
            fill_rect(canvas, cw, ch, tx + 4, ty + 4, 68, 12, (12, 14, 20))
            draw_text(canvas, cw, ch, tx + 7, ty + 6, view_labels[c_idx], (244, 185, 66), scale=1)

    return write_png_rgb_file(output_path, cw, ch, canvas)


def build_trajectory_sheet(
    sheet_num: int,
    total_sheets: int,
    recipes: List[PilotExerciseRecipe],
    output_path: str,
    stage_banner: str = "BEAST MODE STAGE C ANIMATION TRAJECTORY",
) -> int:
    """Generates a 5-frame animation trajectory review strip (Start -> Mid -> Peak -> Return -> End)."""
    tile_w, tile_h = 148, 112
    pad = 8
    label_h = 20
    header_h = 46
    phase_samples = (0.0, 0.22, 0.48, 0.72, 0.96)
    phase_labels = ["START 0%", "DRIVE 22%", "PEAK 48%", "LOWER 72%", "LOOP 96%"]
    cols = len(phase_samples)
    rows = len(recipes)
    cw = pad + cols * (tile_w + pad)
    ch = header_h + rows * (label_h + tile_h + pad) + pad

    canvas = bytearray(cw * ch * 3)
    fill_rect(canvas, cw, ch, 0, 0, cw, ch, (14, 16, 22))
    fill_rect(canvas, cw, ch, 0, 0, cw, header_h - 4, (22, 26, 35))
    draw_text(
        canvas, cw, ch, 12, 10,
        f"{stage_banner} - STRIP {sheet_num}/{total_sheets}",
        (244, 185, 66), scale=1,
    )
    draw_text(
        canvas, cw, ch, 12, 26,
        "5-FRAME REP PROGRESSION (START / CONCENTRIC / PEAK / ECCENTRIC / LOOP CLOSURE)",
        (165, 175, 195), scale=1,
    )

    for r_idx, recipe in enumerate(recipes):
        y_top = header_h + r_idx * (label_h + tile_h + pad)
        fill_rect(canvas, cw, ch, pad, y_top, cw - 2 * pad, label_h - 2, (28, 33, 44))
        draw_text(
            canvas, cw, ch, pad + 6, y_top + 6,
            f"{recipe.display_name} [{recipe.clip_name} - {recipe.duration_sec:.1f}S]",
            (238, 242, 248), scale=1,
        )
        frames = render_recipe_trajectory_strip(recipe, phase_samples=phase_samples, tile_w=tile_w, tile_h=tile_h)
        for c_idx, fbuf in enumerate(frames):
            tx = pad + c_idx * (tile_w + pad)
            ty = y_top + label_h
            blit_rgb(canvas, cw, ch, tx, ty, fbuf, tile_w, tile_h)
            fill_rect(canvas, cw, ch, tx + 3, ty + 3, 62, 11, (12, 14, 20))
            draw_text(canvas, cw, ch, tx + 6, ty + 5, phase_labels[c_idx], (244, 185, 66), scale=1)

    return write_png_rgb_file(output_path, cw, ch, canvas)


def build_anatomy_comparison_sheet(output_path: str) -> int:
    """Renders Front & Side views of Neutral, Masculine, and Feminine build profiles sharing the 21-joint rig."""
    tile_w, tile_h = 200, 170
    pad = 12
    header_h = 46
    label_h = 22
    profiles = [
        ("neutral", "NEUTRAL ATHLETIC (SHARED 21-JOINT RIG)"),
        ("masculine", "MASCULINE FRAME (SHARED 21-JOINT RIG)"),
        ("feminine", "FEMININE FRAME (SHARED 21-JOINT RIG)"),
    ]
    cw = pad + 2 * (tile_w + pad)
    ch = header_h + len(profiles) * (label_h + tile_h + pad) + pad
    canvas = bytearray(cw * ch * 3)
    fill_rect(canvas, cw, ch, 0, 0, cw, ch, (14, 16, 22))
    fill_rect(canvas, cw, ch, 0, 0, cw, header_h - 4, (22, 26, 35))
    draw_text(canvas, cw, ch, 12, 10, "PHASE 5.8 ANATOMICAL PROPORTION PROFILES", (244, 185, 66), scale=1)
    draw_text(canvas, cw, ch, 12, 26, "SELECTABLE INDEPENDENTLY FROM GENDER IDENTITY", (165, 175, 195), scale=1)

    ibms = compute_inverse_bind_matrices()
    plinth_mats, plinth_prims = build_studio_plinth(0.84)
    world_mats = evaluate_skeleton_world_matrices((0.0, 0.94, 0.0), {})

    for r_idx, (prof_key, title) in enumerate(profiles):
        y_top = header_h + r_idx * (label_h + tile_h + pad)
        fill_rect(canvas, cw, ch, pad, y_top, cw - 2 * pad, label_h - 2, (28, 33, 44))
        draw_text(canvas, cw, ch, pad + 6, y_top + 7, title, (238, 242, 248), scale=1)
        char_mats, char_prims = build_anatomical_character_primitives(
            primary_materials={"chest": "mat_muscle_primary_chest"},
            secondary_materials={"quads": "mat_muscle_secondary_quads"},
            build_profile=prof_key,
        )
        materials_map = {m.name: m for m in char_mats + plinth_mats}
        for c_idx, (yaw, vlabel) in enumerate([(0.0, "FRONT (0)"), (90.0, "SIDE (90)")]):
            buf = render_model_thumbnail_png(
                output_path=None,
                skinned_prims=char_prims,
                joint_world_mats=world_mats,
                inverse_bind_mats=ibms,
                rigid_instances=[(plinth_prims, mat4_identity())],
                materials_by_name=materials_map,
                camera_yaw_deg=yaw,
                camera_pitch_deg=10.0,
                camera_distance=2.45,
                target_y=0.92,
                width=tile_w,
                height=tile_h,
                supersample=1,
            )
            tx = pad + c_idx * (tile_w + pad)
            ty = y_top + label_h
            blit_rgb(canvas, cw, ch, tx, ty, buf, tile_w, tile_h)
            fill_rect(canvas, cw, ch, tx + 4, ty + 4, 68, 12, (12, 14, 20))
            draw_text(canvas, cw, ch, tx + 7, ty + 6, vlabel, (244, 185, 66), scale=1)

    return write_png_rgb_file(output_path, cw, ch, canvas)


def render_stage_pack(
    stage_label: str,
    prefix: str,
    recipes: List[PilotExerciseRecipe],
    contact_chunk_size: int = 9,
    traj_chunk_size: int = 9,
) -> None:
    contact_chunks = [recipes[i : i + contact_chunk_size] for i in range(0, len(recipes), contact_chunk_size)]
    for idx, chunk in enumerate(contact_chunks, start=1):
        out_path = os.path.join(PREVIEWS_DIR, f"{prefix}_contact_sheet_{idx}.png")
        size_b = build_contact_sheet(
            idx, len(contact_chunks), f"BEAST MODE PHASE 5.8 {stage_label}", chunk, out_path,
            stage_tag_fn=lambda _r: stage_label,
        )
        print(f"  [{stage_label:7s} SHEET {idx}/{len(contact_chunks)}] {out_path} ({size_b:,} bytes)")

    traj_chunks = [recipes[i : i + traj_chunk_size] for i in range(0, len(recipes), traj_chunk_size)]
    for idx, chunk in enumerate(traj_chunks, start=1):
        out_path = os.path.join(PREVIEWS_DIR, f"{prefix}_trajectory_preview_{idx}.png")
        size_b = build_trajectory_sheet(
            idx, len(traj_chunks), chunk, out_path,
            stage_banner=f"BEAST MODE {stage_label} ANIMATION TRAJECTORY",
        )
        print(f"  [{stage_label:7s} TRAJ  {idx}/{len(traj_chunks)}] {out_path} ({size_b:,} bytes)")


def main() -> None:
    os.makedirs(PREVIEWS_DIR, exist_ok=True)
    args = set(sys.argv[1:])

    if "--stage-d-only" in args:
        from stage_d_recipes import STAGE_D_RECIPES
        assert len(STAGE_D_RECIPES) == 25
        render_stage_pack("STAGE D", "stage_d", STAGE_D_RECIPES, contact_chunk_size=9, traj_chunk_size=9)
        print("SUCCESS: Stage D Front/Side/Rear contact sheets (3) + 5-frame trajectory strips (3) generated.")
        return

    if "--stage-e-only" in args:
        from stage_e_recipes import STAGE_E_RECIPES
        assert len(STAGE_E_RECIPES) == 21
        render_stage_pack("STAGE E", "stage_e", STAGE_E_RECIPES, contact_chunk_size=7, traj_chunk_size=11)
        print("SUCCESS: Stage E Front/Side/Rear contact sheets (3) + 5-frame trajectory strips (2) generated.")
        return

    if "--stage-f-only" in args:
        from stage_f_recipes import STAGE_F_RECIPES
        render_stage_pack("STAGE F", "stage_f", STAGE_F_RECIPES, contact_chunk_size=8, traj_chunk_size=10)
        print(f"SUCCESS: Stage F contact sheets + trajectory strips generated for {len(STAGE_F_RECIPES)} new movements.")
        return

    stage_c_only = "--stage-c-only" in args
    if not stage_c_only:
        all_27 = list(PILOT_RECIPES) + list(STAGE_B_RECIPES)
        assert len(all_27) == 27
        chunks_ab = [all_27[0:9], all_27[9:18], all_27[18:27]]
        for idx, chunk in enumerate(chunks_ab, start=1):
            out_path = os.path.join(PREVIEWS_DIR, f"stage_ab_contact_sheet_{idx}.png")
            size_b = build_contact_sheet(idx, 3, "BEAST MODE PHASE 5.8 STAGE AB", chunk, out_path)
            print(f"  [STAGE AB SHEET {idx}/3] {out_path} ({size_b:,} bytes)")

        anat_path = os.path.join(PREVIEWS_DIR, "anatomy_proportions_comparison.png")
        anat_b = build_anatomy_comparison_sheet(anat_path)
        print(f"  [ANATOMY SHEET       ] {anat_path} ({anat_b:,} bytes)")

    assert len(STAGE_C_RECIPES) == 23
    render_stage_pack("STAGE C", "stage_c", STAGE_C_RECIPES, contact_chunk_size=8, traj_chunk_size=12)
    print("SUCCESS: Stage C Front/Side/Rear contact sheets (3) + 5-frame trajectory strips (2) generated.")


if __name__ == "__main__":
    main()


