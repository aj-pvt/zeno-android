# Zeno architecture and roadmap

## Repository audit

- The connected checkout contains only `README.md` and `.gitignore` at base `4f427d8b3302f06adaa000e431063f29ad66b21d`.
- No legacy application, package identifier, enrollment data, keystore, native dependencies, overlay, or `svgZENO_[DESIGN.md]` reference was present. The greenfield decision removes all legacy migration obligations.
- The initial application ID is `com.zeno.assistant`; it is configurable with `-PzenoApplicationId=...`. Debug and release use the same ID by default. No previous installation is touched.
- The target is Samsung Galaxy A52s 5G / Snapdragon 778G / arm64-v8a / Android 13 / One UI 5.0. `compileSdk` and `targetSdk` are 34; `minSdk` is 26 for safe fallbacks. The APK defaults to ARM64; `-PzenoAbi=x86_64` is an explicit emulator-only override.

## Modules and package boundaries

| Module/package | Responsibility |
| --- | --- |
| `:core` `com.zeno.assistant.core.organism` | Pure Kotlin state profiles, spring controller, reusable procedural geometry, no Android dependency. |
| `:core` `com.zeno.assistant.core.audio` | Real PCM FFT, adaptive floors, three-band energies, playback RMS envelope. |
| `:core` `com.zeno.assistant.core.contracts` | Small interfaces for STT, TTS, LLM, wake word, intent, app resolver, tools, planner, memory, audio arbitration, power and diagnostics. They are boundaries, not implementations. |
| `:app` `com.zeno.assistant.app` | Activity, lifecycle, insets, fonts and state-lab UI. |
| `:app` `com.zeno.assistant.organism` | Hardware-accelerated Canvas renderer and demand-driven Choreographer scheduling. |
| `:app` `com.zeno.assistant.audio` | Foreground-only microphone diagnostic capture; no recording, storage or service. |
| `:app` `com.zeno.assistant.haptics` | Feature-detected composition primitives and one-shot fallback. |
| Future `audio/{wakeword,preroll,stt,tts,playback,arbitration}` | One coordinated capture pipeline, wake enrollment, handoff, STT and TTS ownership. |
| Future `intelligence/{llm,streaming,intent,planner,context,normalizer}` | Groq SSE, cancellation, clause chunking, routing and speech/display separation. |
| Future `capabilities/{registry,appresolver,systemtools,search,calendar,messaging}` | Typed schemas, risk gating, explicit high-risk confirmation and verification. |
| Future `memory/{database,encryption,repository,retrieval}` | Encrypted SQLite, relevance/recency and user controls. |
| Future `overlay/{window,components,gestures,expanded,accessibility}` | System overlay, compact/expanded surfaces, accessibility and safe insets. |
| Future `notifications`, `power`, `settings`, `diagnostics` | Real operational state, STOP/START, lifecycle and battery diagnostics. |

The current renderer has no native libraries, cloud calls, model assets, background service, wake-word enrollment, or system overlay. The state lab is a manual diagnostic, not a claim that those systems are running.

## Dependency plan

- Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24, JDK 17, Android SDK 34, build-tools 34.0.0.
- JUnit 4.13.2 only for tests. No Compose, OpenGL, AndroidX or networking dependency is needed for the first milestone.
- Instrument Sans and Azeret Mono are bundled under SIL OFL 1.1; the actual licenses are in `app/src/main/assets/licenses/`.
- Future native runtimes will be evaluated separately: sherpa-onnx/Zipformer, Moonshine v2 Tiny and KittenTTS/Hugo. No model is silently substituted. Model files must be verified for ABI, format, licensing, token/config paths and compression before packaging.

## Data and signing

- No legacy data is read or migrated. The new ID coexists with the old installation; do not uninstall it.
- Debug uses Android's debug signer unless a dedicated key is explicitly configured. Release signing requires `ZENO_KEYSTORE_FILE`, `ZENO_KEYSTORE_PASSWORD`, `ZENO_KEY_ALIAS` and `ZENO_KEY_PASSWORD`; no key is committed.
- A persistent dedicated key must be used for all subsequent release updates. Debug and release APKs with different signers cannot update one another at the same ID; use `-PzenoDebugSuffix=.debug` for a parallel debug install or configure the same signer deliberately.
- App backup is disabled until an explicit privacy-safe backup design exists. No personal data is currently stored.

## Milestone checklist

| Milestone | Scope | Status | Verification |
| --- | --- | --- | --- |
| 0 | Repository audit, architecture, dependency and preservation plan | IMPLEMENTED | Checkout inspection; no legacy assets found. |
| 1 | Procedural void, membranes, filaments, fragments, materials, dormant/waking/ready | BUILD VERIFIED | Pure Kotlin tests, Android lint and debug APK passed in CI; device pending. |
| 2 | Twelve physical states, interruption, demand rendering, haptics, real PCM analysis | BUILD VERIFIED | Pure Kotlin tests, Android lint and debug APK passed in CI; device pending. |
| 3 | System overlay, compact/expanded surfaces, gestures, accessibility | NOT STARTED | Instrumentation and physical overlay tests. |
| 4 | Wake word, enrollment, DSP, pre-roll and formal microphone arbitration | NOT STARTED | Whisper/rapid speech, preemption and zero-drop handoff tests. |
| 5 | Moonshine v2 Tiny evaluation and STT integration | NOT STARTED | Verify actual model/runtime/license, latency and native RAM. |
| 6 | Groq SSE, concurrent KittenTTS/Hugo, speech normalizer | NOT STARTED | Streaming/cancellation tests and real TTFA/RTF measurements. |
| 7 | App resolution, typed tools, risk, planner and verification | NOT STARTED | Installed-app and confirmation tests. |
| 8 | Context and encrypted SQLite memory | NOT STARTED | Persistence, encryption and memory-control tests. |
| 9 | Opt-in encrypted 15-minute audio memo buffer | NOT STARTED | Consent, segmentation, expiry and preemption tests. |
| 10 | Notifications, STOP/START, lockscreen, power and diagnostics | NOT STARTED | One UI, lifecycle and battery tests on A52s. |
| 11 | Integration, APK/native/model audit and physical verification | NOT STARTED | Clean build, APK inspection, installation and A52s performance/audio/battery tests. |

Status vocabulary: `NOT STARTED`, `IN PROGRESS`, `IMPLEMENTED`, `BUILD VERIFIED`, `DEVICE VERIFIED`, `BLOCKED`. `IMPLEMENTED` means source exists, not that a device or CI run verified it.
