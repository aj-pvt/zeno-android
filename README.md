# Zeno — The Null Organism

A living, alien, local-first Android intelligence, engineered for Samsung Galaxy A52s 5G / Snapdragon 778G / Android 13. This is a greenfield application; it does not read or modify the previous installation.

## What exists now

- A real, procedural Android Canvas organism: irregular void, four deforming membranes, nine mineral fragments and nine filaments.
- Twelve interruptible physical states, demand-driven rendering, haptic capability detection and an explicit manual state lab.
- Optional foreground microphone diagnostics: real 16 kHz PCM FFT, three-band reactivity, adaptive floor and silence settling. No audio is stored.
- Pure Kotlin geometry/state/audio tests, Android lint/build configuration, APK packaging validation and GitHub Actions debug/release workflows.
- No wake-word service, STT, TTS, LLM, system overlay, memory or model runtime is implemented yet. The manual state lab is not a claim that those systems are running.

## Build

Requirements: JDK 17, Android SDK 34, build-tools 34.0.0, Gradle wrapper 8.7. The wrapper is committed; no global Gradle installation is required.

```bash
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:lintDebug :app:assembleDebug
python3 scripts/verify_apk.py app/build/outputs/apk/debug/app-debug.apk
```

Windows PowerShell:

```powershell
.\gradlew.bat :core:test :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug :app:assembleDebug
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

The application ID defaults to `com.zeno.assistant`. Override with `-PzenoApplicationId=com.example.zeno`; optional parallel debug installs can use `-PzenoDebugSuffix=.debug`. The default ABI is `arm64-v8a`; an explicit `-PzenoAbi=x86_64` override is available for emulator diagnostics only.

## GitHub Actions and APKs

- `Android` runs on pushes, pull requests and manual dispatch: wrapper validation, unit tests, lint, debug APK build and APK inspection. Successful runs upload `zeno-debug-apk` from Actions artifacts.
- `Release` runs on `v*` tags or manual dispatch. It requires GitHub Actions secrets `ZENO_KEYSTORE_BASE64`, `ZENO_KEYSTORE_PASSWORD`, `ZENO_KEY_ALIAS`, `ZENO_KEY_PASSWORD`. It verifies signing and packaging, uploads `zeno-release-apk`, and attaches the APK to a tagged GitHub release.
- Use one dedicated persistent signing key for all release updates. Never commit a keystore or credentials. Debug and release APKs signed with different keys cannot update one another at the same application ID; configure the same signer deliberately or use a separate debug ID.
- CI success is not physical-device verification. No Galaxy A52s, emulator, model-runtime, performance or battery result is claimed without an actual run.

## Documentation

- [Architecture and milestone roadmap](docs/ARCHITECTURE.md)
- [Visual engineering specification](docs/DESIGN.md)
- [Verification record and device checklist](docs/VERIFICATION.md)
- [Technical risk register](docs/RISKS.md)
- [Font provenance and licenses](docs/FONTS.md)

Fonts: Instrument Sans and Azeret Mono, SIL Open Font License 1.1. Licenses are bundled under `app/src/main/assets/licenses/`.
