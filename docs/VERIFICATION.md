# Verification record

## Status definitions

- **VERIFIED (how):** an explicitly named test/build/check actually ran successfully.
- **UNVERIFIED (needs phone):** source exists but device behavior, signing match, data preservation or performance has not been observed.
- **NOT DONE:** not implemented in M0–M1; no claim is made.

## Milestone 0

- **VERIFIED (repository/CI configuration):** default/enforced application ID `com.heygemini.wakeword`; version override and downgrade guard; APK validator default/package/version checks; CI package assertion; backup script and owner instructions. The reference was copied byte-for-byte to `docs/zeno-reference.html`.
- **UNVERIFIED (needs owner/device):** installed versionCode, signer SHA-256, backup contents, 100-clip preservation, clip format and voice-lock implementation. No legacy source/backup/APK or private key is present.
- **NOT DONE:** legacy data audit/migration. No clips, keys or API secrets are committed.

## Milestone 1

- **VERIFIED (standalone Kotlin/JUnit):** 32 core tests plus 3 manifest/package tests passed with Kotlin 1.9.24/JUnit 4.13.2; Android API 34 app sources compiled with a temporary R stub. Five Python APK-validator tests passed.
- **VERIFIED (Skia CPU, not Android):** CanvasKit 0.42.0 compiled the exact AGSL source with 17 uniforms and rendered a 440×440 transparent sample. This caught and fixed SkSL's constant uniform-array indexing restriction; Android device rendering remains UNVERIFIED.
- **VERIFIED (Python/XML):** APK validator tests and Android XML parsing; CI also runs Android lint and APK assembly/inspection.
- **UNVERIFIED (needs phone):** AGSL compilation/render output and transparency, 60 FPS target, drag/fling, word motion, full-reply sheet, haptics, microphone behavior, reduced motion, adaptive quality and One UI interaction. No emulator or physical A52s has been used in this turn.
- **NOT DONE:** overlay/lockscreen, wake-word/voice lock, STT/TTS/LLM, tools, memory and recorder.

## GitHub Actions

- Milestone 0 commit: `a4d4527` — <https://github.com/aj-pvt/zeno-android/actions/runs/51697053022> — **VERIFIED green** (tests, lint, APK assembly/validation). Debug APK artifact: <https://github.com/aj-pvt/zeno-android/actions/runs/51697053022/artifacts/17814070098> (14-day retention; old Canvas UI, not M1).
- Historical baseline before the AGSL port: <https://github.com/aj-pvt/zeno-android/actions/runs/51639471977> (green for the old Canvas implementation only; not evidence for M1).
- Milestone 1 authoritative commit `cfc8330`: <https://github.com/aj-pvt/zeno-android/actions/runs/51699093146> — **VERIFIED green** (Skia shader compile, 35 Kotlin/JUnit tests, 5 Python tests, lint, APK assembly/validation). Debug APK artifact: <https://github.com/aj-pvt/zeno-android/actions/runs/51699093146/artifacts/17814121870> (1,071,253 bytes; 14-day retention; debug signer not assumed to match owner).
- Initial M1 commit `4e1f082`: <https://github.com/aj-pvt/zeno-android/actions/runs/51698117608> — green for Kotlin/lint/APK before the SkSL uniform-index fix; superseded by `cfc8330`.

## Commands

```bash
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:lintDebug :app:assembleDebug
python3 -m unittest discover -s scripts -p 'test_*.py'
python3 scripts/verify_apk.py app/build/outputs/apk/debug/app-debug.apk
```

## Short owner phone checklist (after backup/signing approval)

1. Run `scripts/legacy_preinstall.ps1 -NewApk <candidate.apk>` in PowerShell; stop on backup, signer or version mismatch. Do not uninstall or clear.
2. Open the app; confirm the liquid-metal body is visible, transparent outside the body, and no fake host bars/background appear. Check Brass default and the three other palettes.
3. Tap/drag the body; confirm nearby lean, stretch/fling, and no position reset when switching states. Confirm Understanding crystal, Processing orbit, Executing ring, Error split/red.
4. Use `Run demo conversation` (explicitly labeled), then `Say it` with a long reply; tap the body and verify the full obsidian scrollable sheet and TalkBack reading. Tap a word to pop it.
5. Enable mic only in foreground; test silence/whisper/speech and permission denial. Confirm low/mid/high response; no transcription is shown unless explicitly previewed.
6. Check haptic toggle and device primitive/fallback diagnostics; test Waking, Listening, tool demo, Completed, Interrupted and Error patterns.
7. Observe frame interval/quality diagnostics, automatic lowering under load, manual scale/steps, reduced-motion setting, pause/resume and Dormant frame suspension.
8. Record Android/One UI version, density, frame interval, shader status and any errors; do not infer 60 FPS or enrollment preservation from CI.
