#!/usr/bin/env python3
"""
Stage C3.1B — Encode Turntable Animation (MP4 + GIF), Build Turntable Strip & Warrior Fit Composite,
and Assemble the 14-Item Stage C3.1B Visual Acceptance Board via ImageMagick.
"""

import argparse
import os
import shutil
import subprocess
import tempfile

WORK_ROOT = os.environ.get("BEAST_WORK_DIR", os.path.join(tempfile.gettempdir(), "beast_mode_3d_work"))
TEMP_DIR = os.path.join(WORK_ROOT, "c3_1b_board_tmp")
ROOT = os.path.abspath(".")
RENDER_DIR = os.path.join(ROOT, "assets_src/characters/stage_c3_1b_helmet/renders")
DOCS_OUT_DIR = os.path.join(ROOT, "docs/concepts/phase_7_1c/stage_c3_1b_helmet")
FRAMES_DIR = os.environ.get("C3_1B_FRAMES_DIR", os.path.join(WORK_ROOT, "c3_1b_turntable"))


def _resolve_magick() -> list[str]:
    magick = shutil.which("magick")
    if magick:
        return [magick]
    if os.name != "nt":
        conv = shutil.which("convert")
        if conv:
            return [conv]
    raise FileNotFoundError("ImageMagick ('magick' on Windows or 'convert' on Linux) was not found on PATH.")


def _resolve_font(bold: bool = False) -> str:
    candidates = (
        [
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "C:\\Windows\\Fonts\\arialbd.ttf",
            "C:\\Windows\\Fonts\\segoeuib.ttf",
        ]
        if bold
        else [
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "C:\\Windows\\Fonts\\arial.ttf",
            "C:\\Windows\\Fonts\\segoeui.ttf",
        ]
    )
    for c in candidates:
        if os.path.isfile(c):
            return c
    return "DejaVu-Sans-Bold" if bold else "DejaVu-Sans"


FONT_BOLD = _resolve_font(bold=True)
FONT_REG = _resolve_font(bold=False)

MP4_OUT = os.path.join(DOCS_OUT_DIR, "warrior_rank3_helmet_c3_1b_turntable.mp4")
GIF_OUT = os.path.join(DOCS_OUT_DIR, "warrior_rank3_helmet_c3_1b_turntable.gif")
STRIP_OUT = os.path.join(RENDER_DIR, "12_turntable_strip.png")
FIT_COMP_OUT = os.path.join(RENDER_DIR, "11_fitted_warrior_composite.png")
BOARD_OUT = os.path.join(DOCS_OUT_DIR, "stage_c3_1b_helmet_acceptance_board.png")


def _run(cmd):
    subprocess.run(cmd, check=True)


def _im(args):
    _run(_resolve_magick() + args)


def encode_turntable():
    os.makedirs(DOCS_OUT_DIR, exist_ok=True)
    os.makedirs(TEMP_DIR, exist_ok=True)
    frame_pat = os.path.join(FRAMES_DIR, "frame_%04d.png")

    _run([
        "ffmpeg", "-y", "-framerate", "18", "-i", frame_pat,
        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", "-preset", "medium",
        MP4_OUT,
    ])
    print(f"  [VIDEO] {os.path.relpath(MP4_OUT)}", flush=True)

    palette_png = os.path.join(TEMP_DIR, "c3_1b_palette.png")
    _run([
        "ffmpeg", "-y", "-framerate", "18", "-i", frame_pat,
        "-vf", "fps=18,scale=480:480:flags=lanczos,palettegen=stats_mode=diff",
        palette_png,
    ])
    _run([
        "ffmpeg", "-y", "-framerate", "18", "-i", frame_pat, "-i", palette_png,
        "-lavfi", "fps=18,scale=480:480:flags=lanczos[x];[x][1:v]paletteuse=dither=bayer:bayer_scale=5",
        "-loop", "0",
        GIF_OUT,
    ])
    print(f"  [GIF] {os.path.relpath(GIF_OUT)}", flush=True)


def build_composites():
    os.makedirs(TEMP_DIR, exist_ok=True)
    fit_imgs = [
        (os.path.join(RENDER_DIR, "fit_01_helmet_on_3q.png"), "HELMET ON (3/4)"),
        (os.path.join(RENDER_DIR, "fit_02_helmet_on_front.png"), "EYE & NASAL FIT"),
        (os.path.join(RENDER_DIR, "fit_03_helmet_off_face.png"), "HELMET OFF TOGGLE"),
        (os.path.join(RENDER_DIR, "fit_04_helmet_on_animated.png"), "POSE YAW+22 PITCH-12"),
    ]
    tiles = []
    for idx, (p, lbl) in enumerate(fit_imgs):
        out_t = os.path.join(TEMP_DIR, f"fit_tile_{idx}.png")
        _im([
            p, "-resize", "294x294^", "-gravity", "center", "-extent", "294x294",
            "-background", "#0F131A", "-gravity", "south", "-splice", "0x30",
            "-font", FONT_BOLD, "-pointsize", "14", "-fill", "#E6D3B3",
            "-annotate", "+0+8", lbl,
            out_t,
        ])
        tiles.append(out_t)

    _im([
        tiles[0], tiles[1], tiles[2], tiles[3],
        "-background", "#10141B", "+smush", "10",
        "-gravity", "center", "-background", "#10141B", "-extent", "1220x396",
        FIT_COMP_OUT,
    ])
    print(f"  [COMPOSITE] {os.path.relpath(FIT_COMP_OUT)}", flush=True)

    angles = [(1, "0 deg"), (7, "60 deg"), (13, "120 deg"), (19, "180 deg"), (25, "240 deg"), (31, "300 deg")]
    tt_tiles = []
    for fnum, ang_lbl in angles:
        fp = os.path.join(FRAMES_DIR, f"frame_{fnum:04d}.png")
        out_t = os.path.join(TEMP_DIR, f"tt_tile_{fnum}.png")
        _im([
            fp, "-resize", "194x194^", "-gravity", "center", "-extent", "194x194",
            "-background", "#0F131A", "-gravity", "south", "-splice", "0x24",
            "-font", FONT_BOLD, "-pointsize", "13", "-fill", "#C79A52",
            "-annotate", "+0+6", ang_lbl,
            out_t,
        ])
        tt_tiles.append(out_t)

    _im([
        tt_tiles[0], tt_tiles[1], tt_tiles[2], tt_tiles[3], tt_tiles[4], tt_tiles[5],
        "-background", "#10141B", "+smush", "8",
        "-gravity", "center", "-background", "#10141B", "-extent", "1220x396",
        STRIP_OUT,
    ])
    print(f"  [STRIP] {os.path.relpath(STRIP_OUT)}", flush=True)


def _make_panel(img_path: str, badge: str, title: str, subtitle: str, w: int, h: int, out_path: str, light_bg: bool = False, crop_fill: bool = False):
    img_h = h - 64
    bg_hex = "#FFFFFF" if light_bg else "#10141B"
    resize_spec = f"{w-8}x{img_h}^" if crop_fill else f"{w-8}x{img_h}"
    _im([
        img_path,
        "-resize", resize_spec,
        "-gravity", "center", "-background", bg_hex, "-extent", f"{w-8}x{img_h}",
        "-background", "#161B24", "-gravity", "north", "-splice", "0x58",
        "-fill", "#C79A52", "-draw", "roundrectangle 10,10 62,44 6,6",
        "-font", FONT_BOLD, "-pointsize", "17", "-fill", "#0B0E13",
        "-gravity", "northwest", "-annotate", "+18+19", badge,
        "-font", FONT_BOLD, "-pointsize", "17", "-fill", "#F4EFE6",
        "-annotate", "+74+12", title,
        "-font", FONT_REG, "-pointsize", "13", "-fill", "#AEB7C4",
        "-annotate", "+74+34", subtitle,
        "-bordercolor", "#2C3442", "-border", "4",
        out_path,
    ])


def assemble_14_item_board():
    os.makedirs(TEMP_DIR, exist_ok=True)
    W_SINGLE = 600
    W_DOUBLE = 1228
    H_PANEL = 464

    panels = [
        ("#1", "APPROVED CONCEPT", "Stage C2/C3 Authoritative Target", os.path.join(ROOT, "docs/concepts/phase_7_1c/stage_c3_1_helmet/helmet_approved_studio_3q.jpg"), W_SINGLE, True, False),
        ("#2", "STAGE C3.1 (BEFORE)", "Raw TripoSR Baseline (Rejected)", os.path.join(ROOT, "assets_src/characters/stage_c3_1_helmet/refined/renders/pbr_02_3q_hero.png"), W_SINGLE, False, False),
        ("#3", "C3.1B HELMET — FRONT", "Symmetrical Cutout & Nose Guard", os.path.join(RENDER_DIR, "01_front.png"), W_SINGLE, False, False),
        ("#4", "C3.1B HELMET — 3/4 VIEW", "Corinthian Silhouette & Crest", os.path.join(RENDER_DIR, "02_three_quarter.png"), W_SINGLE, False, False),
        ("#5", "C3.1B HELMET — SIDE", "Ear Arch & Flared Nape Skirt", os.path.join(RENDER_DIR, "03_side.png"), W_SINGLE, False, False),
        ("#6", "C3.1B HELMET — REAR", "Crown Ribs Welded to Girdle", os.path.join(RENDER_DIR, "04_rear.png"), W_SINGLE, False, False),
        ("#7", "FOREHEAD DOUBLE-CHEVRON", "Beveled Rank 3 Insignia", os.path.join(RENDER_DIR, "05_closeup_chevron.png"), W_SINGLE, False, True),
        ("#8", "TEMPLE LAUREL ENGRAVING", "26 Cupped 3D Olive Leaves", os.path.join(RENDER_DIR, "06_closeup_laurel.png"), W_SINGLE, False, True),
        ("#9", "BRONZE EDGE & FILIGREE", "Scrollwork, Volutes & Cheek Spur", os.path.join(RENDER_DIR, "07_closeup_bronze_edge.png"), W_SINGLE, False, True),
        ("#10", "HORSEHAIR CREST CLOSE-UP", "Alpha-Masked Cards & Prow Holder", os.path.join(RENDER_DIR, "08_closeup_crest.png"), W_SINGLE, False, True),
        ("#11", "FITTED ON WARRIOR HEAD (ON / OFF / ANIMATED)", "Bone-Parented Rig | 0mm Skull Clipping | Yaw +/-22, Pitch +/-14", FIT_COMP_OUT, W_DOUBLE, False, False),
        ("#12", "ACTUAL WIREFRAME RENDER", "40,416 Tris | All-Quad Flow + Hair Grid", os.path.join(RENDER_DIR, "09_wireframe_actual.png"), W_SINGLE, False, False),
        ("#13", "ACTUAL FULL PBR HERO", "5 Filament-Verified Materials (PNG)", os.path.join(RENDER_DIR, "10_pbr_material_hero.png"), W_SINGLE, False, False),
        ("#14", "360-DEGREE TURNTABLE ANIMATION", "36-Frame Cycles Loop (Saved as .mp4 & .gif alongside Board)", STRIP_OUT, W_DOUBLE, False, False),
    ]

    rendered_panels = []
    for idx, (badge, title, sub, path, pw, lbg, cfill) in enumerate(panels):
        out_p = os.path.join(TEMP_DIR, f"board_panel_{idx+1:02d}.png")
        _make_panel(path, badge, title, sub, pw, H_PANEL, out_p, light_bg=lbg, crop_fill=cfill)
        rendered_panels.append(out_p)

    row1 = os.path.join(TEMP_DIR, "board_row1.png")
    row2 = os.path.join(TEMP_DIR, "board_row2.png")
    row3 = os.path.join(TEMP_DIR, "board_row3.png")
    row4 = os.path.join(TEMP_DIR, "board_row4.png")
    body = os.path.join(TEMP_DIR, "board_body.png")

    _im([rendered_panels[0], rendered_panels[1], rendered_panels[2], rendered_panels[3], "-background", "#0C0F14", "+smush", "28", row1])
    _im([rendered_panels[4], rendered_panels[5], rendered_panels[6], rendered_panels[7], "-background", "#0C0F14", "+smush", "28", row2])
    _im([rendered_panels[8], rendered_panels[9], rendered_panels[10], "-background", "#0C0F14", "+smush", "28", row3])
    _im([rendered_panels[11], rendered_panels[12], rendered_panels[13], "-background", "#0C0F14", "+smush", "28", row4])
    _im([row1, row2, row3, row4, "-background", "#0C0F14", "-smush", "26", body])
    _im([
        body,
        "-bordercolor", "#0C0F14", "-border", "40x32",
        "-background", "#0C0F14", "-gravity", "north", "-splice", "0x110",
        "-font", FONT_BOLD, "-pointsize", "34", "-fill", "#F4EFE6",
        "-gravity", "northwest", "-annotate", "+40+24",
        "PROJECT BEAST MODE — STAGE C3.1B PRECISION HELMET ACCEPTANCE BOARD (14 ITEMS)",
        "-font", FONT_REG, "-pointsize", "19", "-fill", "#C79A52",
        "-annotate", "+40+72",
        "Hybrid Track 1: TripoSR/Approved Concept Blueprint + Blender 4.2.9 Precision Sculpture  |  40,416 Tris  |  Filament 1.56.0 glTF 2.0 Ready  |  Zero App Code Changes",
        BOARD_OUT,
    ])
    print(f"  [ACCEPTANCE BOARD] {os.path.relpath(BOARD_OUT)}", flush=True)


def main():
    global FRAMES_DIR, RENDER_DIR, DOCS_OUT_DIR, MP4_OUT, GIF_OUT, STRIP_OUT, FIT_COMP_OUT, BOARD_OUT
    ap = argparse.ArgumentParser(description="Assemble Stage C3.1B acceptance board cleanly across Windows/Linux.")
    ap.add_argument("--frames-dir", default=FRAMES_DIR)
    ap.add_argument("--render-dir", default=RENDER_DIR)
    ap.add_argument("--docs-out-dir", default=DOCS_OUT_DIR)
    args = ap.parse_args()

    FRAMES_DIR = args.frames_dir
    RENDER_DIR = args.render_dir
    DOCS_OUT_DIR = args.docs_out_dir
    MP4_OUT = os.path.join(DOCS_OUT_DIR, "warrior_rank3_helmet_c3_1b_turntable.mp4")
    GIF_OUT = os.path.join(DOCS_OUT_DIR, "warrior_rank3_helmet_c3_1b_turntable.gif")
    STRIP_OUT = os.path.join(RENDER_DIR, "12_turntable_strip.png")
    FIT_COMP_OUT = os.path.join(RENDER_DIR, "11_fitted_warrior_composite.png")
    BOARD_OUT = os.path.join(DOCS_OUT_DIR, "stage_c3_1b_helmet_acceptance_board.png")

    encode_turntable()
    build_composites()
    assemble_14_item_board()
    print("[DONE] Turntable MP4/GIF & 14-Item Stage C3.1B Acceptance Board Complete!", flush=True)


if __name__ == "__main__":
    main()
