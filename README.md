# Zeno — liquid-metal organism

Android/Kotlin implementation of the owner's approved UI for Samsung Galaxy A52s 5G / Snapdragon 778G / Android 13. This checkout targets the installed `com.heygemini.wakeword` application and must preserve its 100 enrolled clips. It does not coexist under a different ID.

## Current scope

- **Milestone 0:** package ID enforced; backup/signing/version gates and legacy audit instructions added. Legacy source, backup/APK, installed version and signer are still required from the owner; clip format and voice lock are not invented.
- **Milestone 1:** eight-droplet AGSL `RuntimeShader` port, fixed 120 Hz physics, spring words/sparks, four palettes, touch/drag, full-reply sheet, explicit demo, diagnostics and adaptive shader quality. The old Canvas organism is removed.
- Existing sound state controller, FFT, haptics, tests and CI are retained. The microphone is a foreground diagnostic only; no STT, TTS, wake-word, Groq, overlay, memory or recorder is implemented.

## Build

Requirements: JDK 17, Android SDK 34, build-tools 34.0.0, Gradle wrapper 8.7. The wrapper is committed.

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

The application ID is enforced as `com.heygemini.wakeword`; debug suffixes and other IDs are rejected. Default ABI is `arm64-v8a`; `-PzenoAbi=x86_64` is available only for emulator diagnostics. The checkout default `versionCode` is `2`; the installed value is unknown. Use `-PzenoVersionCode=<installed or higher>` when supplied. See [legacy preservation](docs/LEGACY_PRESERVATION.md) for backup, `apksigner verify --print-certs`, mismatch handling and owner inputs. Never uninstall or clear the installed app.

## CI and APK

- `Android` runs on pushes, pull requests and manual dispatch: wrapper validation, Kotlin/Python tests, Skia RuntimeEffect compilation of the exact AGSL source, lint, debug APK build and packaging validation. The artifact is `zeno-debug-apk`.
- `Release` is prepared for a persistent original signing key via GitHub secrets. It does not assume that the CI debug signer matches the owner installation.
- CI/build success is not physical-device verification. 60 FPS, AGSL output, haptics, microphone behavior and enrollment preservation remain UNVERIFIED on the A52s until owner testing.

## Documentation

- [Approved reference (exact copy)](docs/zeno-reference.html)
- [Legacy preservation and PowerShell preinstall checks](docs/LEGACY_PRESERVATION.md)
- [Visual engineering specification](docs/DESIGN.md)
- [Architecture and milestone roadmap](docs/ARCHITECTURE.md)
- [Verification and phone checklist](docs/VERIFICATION.md)
- [Technical risks](docs/RISKS.md)
- [Font provenance and licenses](docs/FONTS.md)

Instrument Sans and Azeret Mono are bundled under SIL OFL 1.1; licenses are in `app/src/main/assets/licenses/`.
