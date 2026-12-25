# Zeno architecture and milestone boundaries

## Repository and preservation

- The checkout targets `com.heygemini.wakeword`; a different application ID or debug suffix is rejected. Kotlin's existing `com.zeno.assistant` namespace remains for source/R compatibility; it is not the APK application ID.
- The owner reports 100 enrolled clips in the installed app. Legacy source, backup, installed version and signing certificate are absent. No clip format or voice-lock behavior is invented. See [legacy preservation](LEGACY_PRESERVATION.md) before any install.
- The default versionCode is `2` (the checkout baseline was `1`); the installed value is unknown. `-PzenoVersionCode=<installed or higher>` and `ZENO_INSTALLED_VERSION_CODE` provide a downgrade guard. Signing must match the installed app; CI debug signing is not assumed to match.
- Target: Samsung Galaxy A52s 5G / Snapdragon 778G / arm64-v8a / Android 13 / One UI. Compile/target SDK 34; min SDK 26 with an explicit AGSL-unavailable diagnostic below API 33.

## Modules

| Module/package | Responsibility |
| --- | --- |
| `:core` `com.zeno.assistant.core.organism` | Existing interruptible state controller and profiles; pure Kotlin eight-droplet physics, word/token engine, palettes and shader-quality controller. |
| `:core` `com.zeno.assistant.core.audio` | Real PCM FFT, adaptive floors, three-band energies and playback RMS envelope. |
| `:core` `com.zeno.assistant.core.contracts` | Interfaces for future STT/TTS/LLM/wake/intent/tools/memory/arbitration; not implementations. |
| `:app` `com.zeno.assistant.organism` | `RuntimeShader` AGSL body, `TextureView`/`HardwareRenderer` scaled buffer, separate word Canvas, touch and Choreographer scheduling. |
| `:app` `com.zeno.assistant.app` | Reference-style manual UI, explicit demo, diagnostics, fonts and full-reply sheet. |
| `:app` `com.zeno.assistant.audio` | Foreground-only microphone diagnostic; no recording, storage or service. |
| `:app` `com.zeno.assistant.haptics` | Feature-detected primitives and waveform fallback; persisted Settings toggle. |

No native model, wake-word service, STT, TTS, Groq, overlay, memory, recorder or system tool is implemented in M0–M1. The explicit demo conversation is not a live service or transcription claim.

## Milestones

| Milestone | Scope | Status |
| --- | --- | --- |
| 0 | Owner package, backup/signing/version gates, legacy clip-format audit | Package gates implemented; legacy audit UNVERIFIED until owner source/backup/APK and signer/version are supplied. |
| 1 | Exact approved AGSL UI, physics, words, palettes, diagnostics and manual preview | Source implemented; CI/build and physical A52s verification recorded separately in [verification](VERIFICATION.md). |
| 2 | Overlay/lockscreen/haptics integration | NOT DONE; stop for owner phone approval after M1. |
| 3 | Mic arbitration/notification/DSP/wake-word/voice lock | NOT DONE. |
| 4 | Pre-roll and offline STT | NOT DONE. |
| 5 | Groq SSE | NOT DONE. |
| 6 | TTS/normalizer | NOT DONE. |
| 7 | Tools/app resolution | NOT DONE. |
| 8 | Memory | NOT DONE. |
| 9 | Recorder/battery/hardening | NOT DONE. |

Future model names, APIs and licenses must be checked against current upstream documentation before adoption. No model is silently substituted.
