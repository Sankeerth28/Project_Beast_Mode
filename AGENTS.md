# Project Beast Mode

- Work from the repository root. Inspect the current branch and local changes before editing. Preserve workstation changes and Git ancestry. Keep synchronization work on the review branch until the owner approves publishing.
- Read versionName and versionCode from app/build.gradle.kts. Check BeastDatabase.kt for the current Room schema. Keep migrations additive, register them, and test upgrades and backup round trips with synthetic fixtures.
- Preserve offline operation, opt-in cloud features, Guardian checks and sensitive health export defaults. Never log real profiles or include device databases, photos, exports, credentials, google-services.json or signing material in Git.
- Use JDK 21, Android SDK 36.1 and the checked-in Gradle wrapper. For a fresh workspace, follow README.md to generate a local debug.keystore. Run `./gradlew :app:assembleDebug`, `./gradlew :app:testDebugUnitTest` and `./gradlew :app:lintDebug` as appropriate. Report which checks ran. Device, clinical and visual sign-off require separate evidence.
- Keep the 123 exercise GLBs, thumbnails, manifest and fallback portraits in sync. Stage C4 Warrior Mastercraft targets GOD_ASCENSION rankIndex 2 only. Verify animation clips, texture references and fallback behavior when changing models.
- Keep Blender sources and textures under assets_src, runtime assets under app/src/main/assets and the RTX 5070 Ti tools under tools/local_gpu_pipeline. Review docs/LOCAL_GPU_WORKSTATION_SETUP.md, docs/3D_ASSET_LICENSES.md and docs/HUMAN_ANATOMICAL_ASSET_LICENSES.md before importing assets. Preserve attribution and keep temporary frames, model weights and virtual environments local.
- Review `git diff --cached --no-renames --stat` and inspect new binary sizes before committing. Do not enable paid storage or push without approval.

- Keep InBody OCR and document review local. Never restore active external processing consent from backups. Never use a target or rest interval as actual completed exercise time.

## GPU handoff review

- Keep gpu_handoff separate from app/src/main. Verify its SHA256SUMS and run python3 gpu_handoff/verify.py with NumPy and Pillow. Preserve the original 123 exercise IDs, model filenames, thumbnails and rank art.
- Read gpu_handoff/licenses/README.md and KNOWN_DEFECTS.md before reuse. Atlas attribution must travel with derivatives. Treat the job records as unapproved data. Never execute unreviewed queue steps or publish the private recovery set.
- InBody privacy, restored cloud permissions and actual duration integrity remain release blockers. Do not infer sign-off from historical commit names or passing automated tests.
