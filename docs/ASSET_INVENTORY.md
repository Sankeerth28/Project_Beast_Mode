# ASSET INVENTORY — PROJECT BEAST MODE (ASCENSION 3.0)

## 1. Density-Independent Artwork (`app/src/main/res/drawable-nodpi/`)

All high-resolution character, trophy, emblem, and 3D thumbnail bitmaps live in `drawable-nodpi/` to prevent redundant Android density scaling.

### A. Approved 10-Rank God Ascension Illustrations (10 Assets — Preserved Unmodified)
Rendered when `CharacterAppearanceStyle.GOD_ASCENSION` is selected (Phase 5 Stage B approved contact sheet: `docs/phase5_stageb_ten_rank_contact_sheet.jpg`):
1. Rank 0 — Initiate (`img_warrior_initiate_1796556954491.jpg`)
2. Rank 1 — Recruit (`img_warrior_recruit_1796558786006.jpg`)
3. Rank 2 — Warrior (`img_warrior_warrior_1796558811456.jpg`)
4. Rank 3 — Spartan (`img_warrior_spartan_1796558786690.jpg`)
5. Rank 4 — Titan (`img_warrior_titan_1796558813885.jpg`)
6. Rank 5 — Olympian (`img_warrior_olympian_1796558816630.jpg`)
7. Rank 6 — Ascendant (`img_warrior_ascendant_1796558817590.jpg`)
8. Rank 7 — Demigod (`img_warrior_demigod_1796558850014.jpg`)
9. Rank 8 — Greek God (`img_warrior_greekgod_1796558850512.jpg`)
10. Rank 9 — Living Legacy (`img_warrior_legacy_1796558849334.jpg`)

### B. Phase 5.9 Complete 10-Rank Goddess Ascension Illustrations (10 Assets — `1,045,922` B)
Rendered when `CharacterAppearanceStyle.GODDESS_ASCENSION` is selected (contact sheet: `docs/phase59_goddess_ten_rank_contact_sheet.jpg`, `896×1200` progressive JPEGs):
1. Rank 0 — Initiate (`img_goddess_rank_0_initiate.jpg`, `68,017` B)
2. Rank 1 — Recruit (`img_goddess_rank_1_recruit.jpg`, `73,348` B)
3. Rank 2 — Warrior (`img_goddess_rank_2_warrior.jpg`, `82,999` B)
4. Rank 3 — Valkyrie (`img_goddess_rank_3_valkyrie.jpg`, `96,512` B)
5. Rank 4 — Titaness (`img_goddess_rank_4_titaness.jpg`, `96,821` B)
6. Rank 5 — Olympian (`img_goddess_rank_5_olympian.jpg`, `112,854` B)
7. Rank 6 — Ascendant (`img_goddess_rank_6_ascendant.jpg`, `111,763` B)
8. Rank 7 — Demigoddess (`img_goddess_rank_7_demigoddess.jpg`, `137,197` B)
9. Rank 8 — Greek Goddess (`img_goddess_rank_8_greek_goddess.jpg`, `122,979` B)
10. Rank 9 — Eternal Legacy (`img_goddess_rank_9_legacy.jpg`, `143,432` B)

### B2. Phase 5.9 Complete 10-Rank Neutral Warrior Illustrations (10 Assets — `1,119,145` B)
Rendered when `CharacterAppearanceStyle.NEUTRAL_WARRIOR` is selected (unisex flat-plated silhouettes; contact sheet: `docs/phase59_neutral_ten_rank_contact_sheet.jpg`, `896×1200` progressive JPEGs):
1. Rank 0 — Initiate (`img_neutral_rank_0_initiate.jpg`, `66,296` B)
2. Rank 1 — Recruit (`img_neutral_rank_1_recruit.jpg`, `78,356` B)
3. Rank 2 — Warrior (`img_neutral_rank_2_warrior.jpg`, `88,635` B)
4. Rank 3 — Vanguard (`img_neutral_rank_3_vanguard.jpg`, `104,944` B)
5. Rank 4 — Titan (`img_neutral_rank_4_titan.jpg`, `97,441` B)
6. Rank 5 — Olympian (`img_neutral_rank_5_olympian.jpg`, `115,493` B)
7. Rank 6 — Ascendant (`img_neutral_rank_6_ascendant.jpg`, `115,092` B)
8. Rank 7 — Paragon (`img_neutral_rank_7_paragon.jpg`, `148,830` B)
9. Rank 8 — Sovereign (`img_neutral_rank_8_sovereign.jpg`, `146,907` B)
10. Rank 9 — Eternal Legacy (`img_neutral_rank_9_legacy.jpg`, `157,151` B)

- **Preserved Style Hero Portraits (2 Assets)**: `img_goddess_ascension_hero.jpg` (`709,764` B) and `img_neutral_warrior_hero.jpg` (`711,843` B) remain wired via `CharacterEvolutionAssetManifest.styleHeroPortraitRes(...)`.
- **Total Character Progression Art**: **30 unique rank artworks** (`10` God `5,789,554` B + `10` Goddess `1,045,922` B + `10` Neutral `1,119,145` B) with equal 10-rank XP progression and localized titles/ceremonies. Master 30-artwork showcase: `docs/phase59_master_30_artwork_showcase.jpg` (`307,796` B).

### C. Approved Trophy Rarity Medallions (5 Assets)
Verified in Phase 5 Stage C contact sheet (`docs/phase5_stagec_trophy_contact_sheet.jpg`):
- Common / Bronze, Uncommon / Silver, Rare / Gold, Epic / Obsidian, Legendary / Mythic medallions.

### D. Model-Derived 3D Exercise Thumbnails & UI Artwork
- **50** model-derived `240×150` PNG exercise thumbnails (`thumb_ex_*.png`, total `748,385` bytes / **`730.8 KiB`**) in `drawable-nodpi/` (**6** preserved Phase 4 pilots + **21** Stage B + **23** new Stage C thumbnails adding `350,028` bytes / `341.8 KiB`), alongside supporting Ascension artwork and vector XML icons in `res/drawable/`.

## 2. 3D Exercise Assets (`app/src/main/assets/models/` — `8.41 MiB` Raw GLBs + JSON Manifest)

Powered by **Filament 1.56.0** with single-owner lifecycle, single-flight GLB loader, bounded `8.0 MiB` lazy LRU cache, and non-destructive runtime `Neutral` / `Masculine` / `Feminine` anatomical proportion scaling:
- **Machine-Readable Manifest**: `app/src/main/assets/models/exercise_3d_manifest.json` (`108,952` bytes, schema `5.8-stage-c`, tracking all 96 exercises with 4 strictly separated verification flags).
- **50 Active Animated GLB Models (`8,819,352` bytes / `8.41 MiB` total raw; `142.6 KiB – 206.2 KiB` per model; `3,732 – 5,604` tris; `21` joints each)**:
  - **6 Preserved Phase 4 Pilots (Byte-Exact, `1,042,736` B)**: `incline_db_press`, `lat_pulldown`, `db_lateral_raise`, `incline_db_curl`, `romanian_deadlift`, `reverse_crunch`.
  - **21 Preserved Stage B Models (`3,677,060` B)**: `flat_machine_chest_press`, `seated_shoulder_press`, `cable_chest_fly`, `triceps_rope_pushdown`, `overhead_triceps_ext`, `chest_supported_row`, `single_arm_cable_pulldown`, `reverse_pec_deck`, `hammer_curl`, `leg_press_hack_squat`, `leg_extension`, `seated_leg_curl`, `standing_calf_raise`, `cable_crunch`, `incline_machine_press`, `seated_cable_row`, `pec_deck_fly`, `cable_lateral_raise`, `preacher_curl`, `hip_thrust`, `seated_calf_raise`.
  - **23 New Phase 5.8 Stage C Models (`4,099,556` B / `3.91 MiB`)**: `push_up`, `incline_push_up`, `flat_db_bench_press`, `barbell_bench_press`, `band_chest_press`, `chest_dips`, `pull_up`, `assisted_pull_up`, `inverted_row`, `single_arm_db_row`, `barbell_bent_over_row`, `band_seated_row`, `band_lat_pulldown`, `straight_arm_cable_pulldown`, `standing_barbell_ohp`, `arnold_db_press`, `pike_push_up`, `cable_face_pull`, `band_pull_apart`, `bent_over_db_rear_delt_fly`, `ez_bar_bicep_curl`, `cable_bicep_curl`, `band_bicep_curl`.
- **Pending Instructional Guides (`46` of `96` catalog exercises)**: Explicitly tracked as `PENDING_STAGE_D` (`25`) and `PENDING_STAGE_E` (`21`) and labeled *"Instructional Guide (No 3D Model Yet)"* in `TrainExerciseDetailSheet`. See `docs/3D_ASSET_MANIFEST.md` for full per-exercise metrics.

## 3. Bundled Fonts (`app/src/main/res/font/`)
- Local `.ttf` font files (including `JetBrainsMono`) ensuring 100% offline typography rendering with zero network font requests.

## 4. App Launcher Icons & Visual Verification Contact Sheets
- Adaptive launcher icons in `res/mipmap-anydpi-v26/` and density buckets.
- Reference visual approval, contact sheets, and 5-frame rep trajectory strips stored in `docs/`:
  - `docs/phase5_stageb_ten_rank_contact_sheet.jpg`
  - `docs/phase5_stagec_trophy_contact_sheet.jpg`
  - `docs/phase59_goddess_ten_rank_contact_sheet.jpg` (245,236 B — 10-rank Goddess Ascension sheet)
  - `docs/phase59_neutral_ten_rank_contact_sheet.jpg` (261,827 B — 10-rank Neutral Warrior unisex sheet)
  - `docs/phase59_master_30_artwork_showcase.jpg` (307,796 B — all 30 character rank artworks side-by-side)
  - `docs/previews/stage_ab_contact_sheet_{1,2,3}.png` (Exercises #1–#27: Front `0°` / Side `90°` / Rear `180°`)
  - `docs/previews/anatomy_proportions_comparison.png` (Neutral / Masculine / Feminine shared-rig comparison)
  - `docs/previews/stage_c_contact_sheet_{1,2,3}.png` (Stage C Exercises #28–#50: Front `0°` / Side `90°` / Rear `180°`)
  - `docs/previews/stage_c_trajectory_preview_{1,2}.png` (Stage C Exercises #28–#50: 5-frame rep trajectories `u = 0.00..0.96`)
  - `docs/previews/phase591_3d_three_frame_verification.png` (`133,171` B, `956×1338` — Phase 5.9.1 off-device 3-frame verification across `Neutral` / `Masculine` / `Feminine` for 5 showcase exercises using the exact fixed pre-multiplied inverse row-0 math; all 50 GLBs verified byte-exact and all 30 character portraits verified `896×1200` with 30 distinct SHA-256 hashes and clean Android `BitmapFactory` decode)
