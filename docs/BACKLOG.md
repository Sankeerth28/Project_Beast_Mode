# BACKLOG & ROADMAP — PROJECT BEAST MODE

## BEAST PRIME — Personalized Training Preparation and Calculator Suite

**Deferred.** Implementation may begin only after Phase 8.0.2 stabilization is complete **and** the owner has reviewed and approved the detailed calculator methodology. This entry records requirements only. No formula, training prescription or release phase has been approved.

Prioritize exercise science, teaching quality, individual needs, safety and fatigue management over feature count. Serve beginners, intermediate users and advanced athletes offline without paid services or mandatory cloud AI.

### Experience and integration

- Add a dedicated BEAST PRIME navigation entry. Offer personalized warm-up and ramp-up, working weight, estimated strength and repetition capacity, plate loading, rest guidance and an exercise learning centre. All calculators must work without a session.
- Let users import preparation sets into an active workout as plans. Never automatically log unperformed sets. Keep preparation separate from working-set PRs and training volume. Record only measured or entered exercise time as actual duration.
- Reuse PRIME, RAMP-UP, TRAIN, RESET, RECOVER, existing exercise identities, workout history, tracking, recovery and Beast Guardian. Avoid parallel workout engines.

### Preparation and feedback

- Consider exercise, equipment, available increments, intended working load, repetitions and sets, demonstrated performance, experience, familiarity, RPE, RIR, recovery, readiness, completed exercises and Guardian restrictions.
- Explain each preparation set's purpose, load, repetitions and rest. Reduce repetitions as load rises and avoid redundant work, including when the same muscles have already been prepared. Never require a maximum strength test or infer safe capacity solely from body weight, gender, appearance or InBody measurements.
- Cover general warm-up, relevant dynamic mobility, movement rehearsal, progressive resistance preparation, working sets and optional cooldown and recovery. Distinguish barbell, dumbbell, machine, cable, bodyweight, assisted, unilateral, timed, mobility and conditioning work. Barbell percentages cannot serve as a universal rule.
- After preparation sets, accept easy and controlled, appropriate effort, unexpectedly heavy, excessive fatigue, technique difficulty, and pain or concerning symptoms. Adapt conservatively. Guardian restrictions and safety warnings always take priority over progression.

### Education and Beast Anatomy

- Teach purpose, equipment identification and adjustment, starting position, grip, stance, joint positioning, movement phases, breathing, bracing, controlled range of motion, common mistakes, precautions, easier alternatives and progression criteria.
- Explain RPE, RIR, tempo, working sets, warm-up sets and progressive overload. Offer guidance by experience level while keeping all details accessible.
- Connect existing and future validated assets to Beast Anatomy. Where supported, include playback, orbit, slow motion, posture inspection, phase explanations and anatomical views. Clearly identify any demonstration awaiting professional review.

### Evidence and acceptance

- Prepare a versioned source register covering relevant NSCA, ACSM, anatomy, biomechanics and peer-reviewed resistance-training literature. Separate evidence-supported principles from configurable programming heuristics. Document population applicability, uncertainty and limitations. Verify references, use original instruction and respect illustration rights.
- Require independent professional review before claiming clinical or biomechanical validation.
- Test beginners and experienced lifters, low and heavy loads, limited equipment, bodyweight and timed work, fatigue, repeated muscle groups and Guardian restrictions. Verify that recommendations are realistic, understandable, conservative and reproducible. Check import, PR and volume isolation, duration integrity and absence of automatic completion.

### Proposed development sequence · owner approval required

1. Finish stabilization and physical acceptance. Document the methodology, evidence register, applicable populations, uncertainty, contraindications and test examples for approval before implementation.
2. After approval, establish the separate offline BEAST PRIME navigation option and independent calculator inputs. Review history quality by modality. Exclude ambiguous legacy values from capacity estimates and request confirmation of unknowns.
3. Verify working weight, estimated strength and rep capacity, plate loading and rest guidance against the approved examples. Add exercise-specific preparation and fatigue logic with Guardian vetoes.
4. Integrate graded instruction, terminology and validated Beast Anatomy references. Keep detailed guidance accessible at every level. Identify experimental demonstrations explicitly.
5. Validate feedback and planned-set import through the existing workout flow. Run the full scenario matrix, professional review and physical usability checks before release. No other development phase is implied.

## 1. Immediate Blocking Gates (Before Public Beta / Play Distribution or Beast Squad)
- **Gate A — Physical-Device Field Test (`docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md` & `docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md`)**:
  - Follow [Step 3 isolated testing](PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md). The current development certificate differs from the personal installation. In-place update testing is blocked until a compatible signer and an isolated upgrade fixture are available.
  - Verify CameraX 1.5.0 live barcode scanning, torch/tap-to-focus, FSSAI label OCR, Capture Review, and EXIF-safe meal photo capture on physical camera hardware.
  - Verify Filament 1.56.0 GPU rendering, touch orbit, live cosmetic tinting, single-owner lifecycle resume, and frame stability across the **3 rigged 3D characters** and **123 animated 3D exercises**.
  - Verify all **15 native widgets**, Read-Only Mode, Biometric App-Lock, Beast Guardian Safe Stop, OEM WorkManager/Doze behavior, and corrupted backup rollback on real Android launchers.
- **Gate B — Qualified Clinical & Strength-Coach Review (`docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md`)**:
  - Independent professional review of 3D movement technique (`techniqueValidated = 0/123`) and Beast Guardian's 10 red flags, 15 body-region load mappings, and non-medical safety copy.
- **Gate C — Safe Local GitHub Sync**:
  - Review the [checkpoint plan](PHASE_8_0_2_GIT_CHECKPOINT_PLAN.md) and scan the proposed files. Await owner approval for any checkpoint or publication.

## 2. Completed Phases (Preserved & Verified Through `v2.4.0-beta`)
- **Phases 1–5.9.1, 6 & 6.1**: Core Fitness OS, Filament 1.56.0 3D engine, 30 unique character evolution artworks, Universal Personalization, Opt-In Goddess Health, AES-256-GCM backups, authoritative XP progression (`0..100,000`), offline EN/HI/TE AI Nutrition NLP, 15 interactive widgets, and Universal Quick Log + Undo.
- **Phase 5.8D/E, 5.8F & 5.8G (`v2.3.1-beta`)**: Complete **123 / 123** animated 3D exercise library, unified `READINESS -> PRIME -> RAMP-UP -> TRAIN -> RESET -> RECOVER` lifecycle, offline **Beast Guardian** safety system, zero-bypass widget/app-lock hardening, and 7-day field test guide.
- **Phase 6.2 (`v2.3.2-beta` -> `v2.4.0-beta`)**: Reliable GS1 barcode validation & lookup, real fullscreen CameraX 1.5.0 + ML Kit live Fuel Scanner (barcode + FSSAI OCR + Capture Review + EXIF-safe meal photos), and exact `activeDate` logging propagation.
- **Phase 7 — Ascension 4.0 (`v2.4.0-beta`, `versionCode = 17`)**: 3 rigged & animated 3D character GLBs + interactive 3D Ascension Chamber & Fullscreen Studio, Room/Backup **v8** (`66` tables, `MIGRATION_7_8`), 7 rest-protected Virtual RPG Attributes, 6-branch / 18-node cosmetic-only Skill Tree, 24 progression-earned cosmetics, swappable Quests, 6 pausable Boss Campaigns, idempotent Reward Coordinator + Undo, `BeastAutomationEngine` + `AutomationControlCentreScreen` (32nd route), Beast Guardian non-override Coach grounding, and read-only RPG Quest widget summary (**292 / 292** passing tests across **47** suites, **0** lint errors).

## 3. Planned Future Work (Strictly Deferred Until Gates A & B Pass)
- **Release AAB + R8 Hardening**: Validate Play App Bundle per-ABI native `.so` splitting and R8 minification keep rules on physical hardware to cut user download size from `140.67 MiB` debug APK to `~45–55 MiB` AAB delivery.
- **Stage F5 Optional 3D Polish**: Address `warmup_leg_swings_lat` `8.76°` loop-wrap seam and any coach-flagged FK grip/posture adjustments from Gate B.
- **Beast Squad (Separate Future Social Phase)**: Strictly opt-in social accountability with zero-trust Firestore rules, Google Sign-In via Jetpack Credential Manager, and hard architectural exclusion of Women's Health & private Beast Guardian discomfort tables.
- **Technical Hygiene**: Migrate remaining `101` static XML widget preview placeholders to `@string/` resources; expand regional Indian/global food packs; optionally evaluate SQLCipher at-rest DB encryption.
