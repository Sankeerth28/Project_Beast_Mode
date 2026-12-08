# PROJECT BEAST MODE — Beta Release Notes (`v2.1.1-beta`)

**Release Checkpoint:** Phase 5.7 — Beta Release Checkpoint & Device Acceptance  
**Version Name:** `2.1.1-beta`  
**Version Code:** `4` (in-place upgrade compatible over `versionCode = 1..3`)  
**Application ID:** `com.aistudio.beastmode.gkpxqv`  
**Minimum Android:** Android 7.0 (API 24) | **Target Android:** Android 16 (API 36)  
**Distribution Status:** **INTERNAL DEVICE ACCEPTANCE ONLY — NOT YET CLEARED FOR FRIENDS DISTRIBUTION**

---

## 1. What Is New in This Beta Release (`v2.1.1-beta` / Phase 5.5 – 5.7)

### Universal Personalization (Male, Female & Non-Binary / Unspecified)
- **Clean Neutral Fresh Installs**: Zero hardcoded owner metrics (`190 cm`, `97.0 kg`, `110/105/100/97`, `2500 kcal`, `110–150g` protein), zero pre-seeded workouts/food/XP/photos, AI Coach OFF, and Women's Health OFF on clean installs.
- **Evidence-Informed Calculations**: Mifflin–St Jeor BMR with clear separation between gender identity and physiological equation (`Male`, `Female`, or `Unspecified` with explicit disclosure of the unvalidated `-78` midpoint and wider uncertainty ranges).
- **Manual Target Protection**: Enabling *"Preserve my existing manual calorie & macro targets"* prevents recalculations from overwriting custom goals.
- **Clinical & Youth Safety Guardrails**: Automatic calorie deficits are blocked with clinician-clearance banners for users under 18 or with Pregnancy, Breastfeeding, Postpartum, Eating Disorder Support, or Medical Supervision flags enabled.

### Universal 96-Exercise Library & Stable 3D Pilots
- Expanded from 27 to **96 unique exercises** covering Gym, Home (Bodyweight / Dumbbells), Cables, Machines, Barbell, and Resistance Bands while preserving all 27 original IDs.
- All **6 animated 3D GLB pilots** run on the single-owner Filament 1.56.0 renderer with single-flight loading.
- The remaining **90 exercises** honestly display **"Instructional Guide (No 3D Model Yet)"** with form cues, common mistakes, and safety notes.

### Inclusive Character Evolution
- Three character visual paths sharing identical 10-rank XP progression:
  - **God Ascension**: All 10 approved Stage B rank artworks preserved.
  - **Goddess Ascension**: Bespoke `img_goddess_ascension_hero.jpg` hero portrait.
  - **Neutral Warrior**: Bespoke `img_neutral_warrior_hero.jpg` hero portrait.

### Opt-In Goddess Health (Women's Health Module)
- Strictly **OFF by default** and never auto-enabled.
- Includes mandatory non-contraception / non-ovulation / non-diagnostic disclaimer, cycle & daily symptom logging, **in-place editing** of historical entries, irregular-cycle wider uncertainty windows, symptom-driven (never phase-restricted) training readiness, **concerning-symptom red-flag clinical alerts**, private cycle reminders toggle, and one-tap deletion.

### Security, Encrypted Backups & Privacy Hardening
- **AES-256-GCM + PBKDF2-HMAC-SHA256 (210,000 iterations)** password-protected encrypted backups (`.beastenc.json`) with unique random salt/IV, AAD header binding, in-memory compression, zero plaintext temp files, and atomic Room restore/rollback on wrong password or file tampering.
- **Default-Excluded Sensitive Health Exports**: Ordinary JSON/ZIP and encrypted backups default to `includeSensitiveWomensHealth = false`.
- **Hardened Android Auto-Backup Rules**: `backup_rules.xml` and `data_extraction_rules.xml` exclude SQLite databases, SharedPreferences, progress photos, vision board, and InBody scans from unintended cloud Auto-Backup restoration.
- **Local Beta Feedback Builder**: Share plain-text bug reports and sanitized device/app diagnostics via Android's native Share Sheet with zero automatic upload and zero personal health data.

---

## 2. Upgrade & Installation Instructions

- **Upgrading an existing installation (Owner's device)**:
  1. Export a backup inside your current app first.
  2. Install `app-debug.apk` (`v2.1.1-beta`, `versionCode = 4`) **directly over** your existing install. **Do NOT uninstall first.**
  3. Room schema v4 -> v5 migration (`MIGRATION_4_5`) runs non-destructively, preserving XP, workouts, nutrition, photos, and settings while expanding the exercise library to 96 movements.
- **Fresh installation (Test device)**:
  - Install cleanly on a secondary test device or separate Android user profile before testing destructive restore flows.

---

## 3. Known Limitations & Honest Disclosures

1. **Physical-Device Testing Not Yet Executed**: All checks to date are automated JVM & Robolectric tests (`179 / 179 passing` across `30 suites`) plus Android Lint (`0 errors`, `153 warnings`). Manual hardware validation via `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md` is required before any wider beta sharing.
2. **No Independent Security or Clinical Audit**: Cryptographic routines and health disclaimers follow standard best practices and automated verification, but have **not** undergone an external penetration test or clinical certification.
3. **Local Database Encryption**: On-device Room SQLite relies on Android app-private storage and OS File-Based Encryption (FBE), not SQLCipher. Optional **Biometric Lock** gates UI access only; use **AES-256-GCM Encrypted Backups** for portable file confidentiality.
4. **3D & Character Artwork Scope**: 6 of 96 exercises include animated 3D models (the remaining 21 deferred models await a higher-fidelity anatomical pipeline). Goddess and Neutral styles currently use bespoke single hero portraits while God Ascension has all 10 stage illustrations.
5. **Debug Keystore Continuity**: This beta APK is signed with the preserved development signing certificate (`debug.keystore`) to guarantee seamless in-place upgrades on existing test devices. A separate Play release keystore would be required for any future Google Play Store release.
