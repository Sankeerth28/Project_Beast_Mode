# Phase 8.0.2 device acceptance

**Pending.** No device or emulator was used in Step 3. Use only invented profiles, drawings and reports. Keep all boxes open until observed.

## Isolation and evidence

- [ ] After approval, create a fresh disposable Android emulator with no personal account, backups, shared storage, wearable or phone pairing. Start offline. Capture a clean snapshot and verify the serial identifies the emulator. Disconnect other devices. Stop on any package collision. Never uninstall, clear or replace the owner's app. This development APK has the personal app's ID and a different signer.
- [ ] Compare the APK hash and certificate with the [report](PHASE_8_0_2_FINAL_REGRESSION_REPORT.md). Use the existing build without changing IDs or variants. Install only on that isolated target after authorization. Never use an unqualified device command. Keep outbound AI traffic blocked. A separate clean physical test device requires separate approval.
- [ ] Record tester, date, build digest, target model, API, RAM, GPU mode, launcher, orientation, permission state and test ID. For each case record pass, fail or blocked, steps, expected versus observed and redacted evidence path. Keep recordings and logs outside Git. A simulated camera or GPU cannot certify physical behavior.

## Run in order

| ID | Action | Expected evidence |
|---|---|---|
| 01 | Cold launch offline, deny optional permissions, complete synthetic onboarding, force stop and reopen | No crash or mandatory cloud setup. Profile persists. AI grants off |
| 02 | Create a workout. Check PRIME items with and without timers. Generate RAMP-UP, then add and duplicate TRAIN sets | Plans remain separate. No prior results, PR flags or rewards in new sets. Warm-ups excluded from working totals |
| 03 | Set 60 s plank. Run 12 s, pause through a wait, resume for 30 s. Confirm twice. Correct to 41 s | Paused time excluded. Displayed 42 s persists once, then 41. Target remains 60. Rest starts once |
| 04 | Cancel a timer, reach a countdown cue without confirmation, then time 17 s left and 23 s right in count-up | No automatic completion. Independent sides, 40 s total, best side 23 s |
| 05 | Rotate running and paused timers. Background, lock and return across target. Kill background process and reopen draft | Same-boot elapsed time accounts for running intervals only. No phantom completion or second rest. Flag discrepancies |
| 06 | Reboot with one paused and one running timer. Inspect before confirmation | No automatic credit. Treat running elapsed value as untrusted across reboot. Record anomalies, reset or correct manually. Do not pass if stale time is credited |
| 07 | Log dumbbells, assisted reps, band, carry with partial distance, conditioning with separate work/rest and actual time | Correct units and totals. No band kg, inferred distance or rest credit. Check RESET, active RECOVER and a protected rest day |
| 08 | Exercise Guardian stop, restriction and Undo through editor, Quick Log, widget and notification | No safety bypass. Test read-only widgets, locked screen, permission denial, stale actions and rapid double taps. Verify counts and rest before and after Undo |
| 09 | Finish once and reopen history, progress, XP, missions and achievements. Retry finish | Only confirmed work contributes. No duplicate XP or PR. Empty and warm-up-only finish blocked |
| 10 | Test camera permission denial, retry, gallery and PDF with invented identifiers and ambiguous metrics. Cancel, review and correct OCR | Local operation. No unapproved retention or sync. Check segmental review, history, sharing and redacted logs. Inspect using synthetic data only |
| 11 | Toggle image retention and local sync separately. Open coach and meal consent dialogs, decline, grant independently then revoke with screen still open | No implicit consent. Revocation survives restart. No dispatch after revocation. Use a blocked network or fake transport only. Mark unobservable boundaries blocked |
| 12 | Export JSON and encrypted fixtures. Restore into a second disposable profile with existing data and active grants. Try wrong password, corruption and cancellation first | Failure leaves prior data and settings intact. Success preserves prior history, mapped paused timers and actuals, resets sharing. Check OS backup and transfer separately with synthetic profiles on isolated targets |
| 13 | Open all 123 exercise references, play, pause, orbit, rotate and resume. Repeatedly switch models | Record each ID and clip, loading failures, missing textures and crashes. No experimental candidates. Playback does not establish technique quality |
| 14 | Inspect Ascension and sanctuary, character selection, Warrior rankIndex 2 and fallback art for all other ranks | Correct isolation of experimental Warrior rendering, lighting, controls and fallbacks. No missing portrait |
| 15 | Record cold-start time and memory before, during and after repeated OCR, workout and 3D navigation. Repeat after idle | Record peak and settled PSS, frame stalls, crashes, ANRs, sustained memory growth and thermal behavior. Compare like hardware. Review TalkBack, large text and widget layouts |

## Exit criteria

Stop on data loss, privacy leakage, unearned credit, safety bypass or a package/signature conflict. Preserve synthetic evidence, reproduce from a clean snapshot and retest fixes. Mark emulated, physical and professional review separately. Any blocked critical case remains open. No publication or personal-device update follows from this checklist.
