# Resume after DEV pilot packaging

Branch `feature/phase-8-1-gpu-exercise-dev`. Last source `68c34afe5c7eaec6088a557762ebe214b88606fd`. The next commit adds only this handoff and the [master report](PHASE_8_1_GPU_INTEGRATION_MASTER_REPORT.md). Read its exact ID with `git log -1 --format=%H -- docs/PHASE_8_1_RESUME_HANDOFF.md`. No push. Local changes deliberately excluded are .gitignore, AGENTS.md, .agents/skills/caveman, gradlew and gradle/wrapper/gradle-wrapper.properties.

Last completed work was offline regression, APK verification and local reporting. 356/356, lint 0 errors and 197 warnings, GPU 187/187. The current DEV APK corresponds to the final source checkpoint. Logs remain local in %LOCALAPPDATA%/Beast81.

Next command from the repository root before owner-controlled [device acceptance](PHASE_8_1_GPU_DEVICE_ACCEPTANCE.md)

```powershell
Get-FileHash -Algorithm SHA256 .\app\build\outputs\apk\dev\app-dev.apk
```

Expected `6483bf630b512eff77a88d54f963091bbdea803601407009ac1caa88dd5dd18b`. Check `git diff 68c34af -- app` remains empty. Begin with coexistence, then expanded forearm plank on normal graphics. Compare original and human, verify a 60 s actual hold independently. Stop on identity mismatch or privacy regression.

Viewer files under app/src/main/java/com/example/ui/three_d are ExercisePilot.kt, FullscreenExercise3DDialog.kt and FilamentExerciseViewport.kt. Copies live under app/src/dev/assets/exercise_pilot. Regression class com.example.GpuPilotTest. See PHASE_8_1_READINESS.csv and PHASE_8_2_8_3_FOUNDATION_STATUS.md for the 115 missing candidates and blocked anatomy. Physical rendering, performance, recovery from native failures, stabilization acceptance and qualified technique review remain open. No promotion, generation or overlay activation authorized.
