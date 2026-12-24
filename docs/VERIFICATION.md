# Verification record

## Status definitions

- **Source implemented:** code exists; not proof of runtime correctness.
- **Unit tested:** automated tests executed and passing in the named environment.
- **CI build verified:** a GitHub Actions run completed successfully; link to the run when available.
- **Emulator verified:** a real Android emulator test ran; not a physical-device claim.
- **Physical A52s verified:** only after tests on the named Samsung device; never inferred from CI or emulator results.

## Current milestone

- Milestone 0: repository inspection complete; no legacy files or design reference found.
- Milestones 1–2: renderer, state controller, haptics and foreground microphone diagnostic are **BUILD VERIFIED** in GitHub Actions.
- 21 JUnit tests (19 pure Kotlin core tests and 2 manifest contract tests) and 4 Python APK-validator tests passed in CI and standalone. Kotlin app sources also compiled against Android API 34 with a temporary R stub in the sandbox.
- No physical Galaxy A52s, emulator, native model, wake-word, STT, TTS, cloud, overlay or battery verification is claimed.
- The APK validator checks ZIP integrity, duplicate entries, ABI, model compression and font licenses; it reports when no native libraries/models are packaged. It does not prove JNI or model compatibility.

## GitHub Actions

- Successful Android workflow: <https://github.com/aj-pvt/zeno-android/actions/runs/51638895348>
- Downloadable debug APK artifact: <https://github.com/aj-pvt/zeno-android/actions/runs/51638895348/artifacts/17790540489> (14-day retention).
- The run passed wrapper validation, 21 JUnit tests, 4 APK-validator tests, Android lint, debug APK assembly and APK packaging validation. The APK is pure Kotlin/Canvas: no native libraries or models are packaged yet.
- The release workflow is prepared but was not run; signing requires dedicated GitHub Actions secrets and a persistent key.

## Commands

```bash
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:lintDebug :app:assembleDebug
python3 scripts/verify_apk.py app/build/outputs/apk/debug/app-debug.apk
```

## Device checklist (not yet run)

1. Install debug APK on the A52s; record Android/One UI version, density and display metrics.
2. Verify all 12 states, Waking→Ready and Dismissal→Dormant; inspect frame pacing and dormant render suspension.
3. Enable microphone only in the foreground; test silence, whisper, normal and rapid speech and permission denial.
4. Verify haptics support and fallback, accessibility focus and touch targets.
5. Verify pause/resume, screen-off behavior and no capture while suspended.
6. Inspect APK ABI and native libraries when models are added; benchmark CPU, RAM, native RAM, thermal and battery behavior.
7. Test `adb install -r` only with the same signer and record package/signing identity; never uninstall the previous app.

## Known limitations

- The sandbox initially had no JDK, Android SDK or Gradle. The wrapper download from `services.gradle.org` was blocked by the sandbox network, so full Gradle/lint/APK generation is delegated to CI; standalone Kotlin 1.9.24 tests and Android API 34 source compilation were run separately.
- The current microphone feature is a foreground diagnostic, not a wake-word service or formal arbitration system.
- No STT, TTS, LLM, enrollment, overlay, memory, notification or model runtime is implemented in this milestone.
- 60 FPS, battery consumption, native compatibility and One UI behavior are targets, not measured results.
