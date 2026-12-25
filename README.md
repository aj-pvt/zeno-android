# Zeno — The Null Organism

A living, alien, local-first Android intelligence, engineered for Samsung Galaxy A52s 5G / Snapdragon 778G / Android 13. This checkout targets the owner's installed `com.heygemini.wakeword` application; it must not coexist under a different ID or modify enrollment data without an audited migration.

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
# Do not install until backup, signer and installed version are verified.
.\scripts\legacy_preinstall.ps1 -NewApk .\app\build\outputs\apk\debug\app-debug.apk
```

The application ID defaults to and enforces `com.heygemini.wakeword`; debug suffixes and other IDs are rejected. The default ABI is `arm64-v8a`; an explicit `-PzenoAbi=x86_64` override is available for emulator diagnostics only. The checkout default versionCode is `2`; the installed version is unknown, so pass `-PzenoVersionCode=<installed or higher>` when supplied. See [legacy preservation](docs/LEGACY_PRESERVATION.md) before any install.

## GitHub Actions and APKs

- `Android` runs on pushes, pull requests and manual dispatch: wrapper validation, unit tests, lint, debug APK build and APK inspection. Successful runs upload `zeno-debug-apk` from Actions artifacts.
- `Release` runs on `v*` tags or manual dispatch. It requires GitHub Actions secrets `ZENO_KEYSTORE_BASE64`, `ZENO_KEYSTORE_PASSWORD`, `ZENO_KEY_ALIAS`, `ZENO_KEY_PASSWORD`. It verifies signing and packaging, uploads `zeno-release-apk`, and attaches the APK to a tagged GitHub release.
- The original installed signing key must match. Never commit a keystore or credentials. Debug and release APKs signed with different keys cannot update one another at the same application ID; do not create a parallel debug ID to bypass this.
- CI success is not physical-device verification. No Galaxy A52s, emulator, model-runtime, performance or battery result is claimed without an actual run.

## Documentation

- [Legacy preservation and PowerShell preinstall checks](docs/LEGACY_PRESERVATION.md)
- [Architecture and milestone roadmap](docs/ARCHITECTURE.md)
- [Visual engineering specification](docs/DESIGN.md)
- [Verification record and device checklist](docs/VERIFICATION.md)
- [Technical risk register](docs/RISKS.md)
- [Font provenance and licenses](docs/FONTS.md)

Fonts: Instrument Sans and Azeret Mono, SIL Open Font License 1.1. Licenses are bundled under `app/src/main/assets/licenses/`.
