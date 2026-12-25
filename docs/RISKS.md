# Technical risk register

| Risk | Current position | Gate before implementation or install |
| --- | --- | --- |
| Installed package and 100 clips | Owner reports `com.heygemini.wakeword`; legacy source/backup/APK, clip format and voice-lock behavior are absent. | Obtain owner source or backup/APK; audit storage and voice lock without inventing a format; never modify enrollment data before approval. |
| Signing and version | Default ID enforced; default versionCode `2`, installed value unknown; debug signer is not assumed to match. | Backup app data; compare `apksigner verify --print-certs` SHA-256 sets; stop on mismatch or downgrade. Never uninstall or clear. |
| AGSL runtime | Source uses `RuntimeShader`, eight explicit `vec4` uniforms and `HardwareRenderer` to a scaled `TextureView` buffer. | Compile/run on Android 13 A52s; inspect transparency, y orientation, shader errors, frame interval and adaptive quality. CI compilation is not physical verification. |
| Wake-word/enrollment | No wake engine or enrollment is bundled. | Verify sherpa-onnx/Zipformer model, tokens/BPE, phonetic variants and custom enrollment; preserve existing 100 clips. |
| Moonshine v2 Tiny | No STT runtime/model is bundled. | Verify actual ONNX paths, input rate/format, licensing, native ABI, memory and recognition latency. |
| KittenTTS Micro v0.8 / Hugo | No TTS runtime/model is bundled. | Verify runtime/precision/voice/license; benchmark 2 vs 4 threads, chunk size, TTFA, RTF and cancellation. |
| Native ABI/JNI | Current APK is Kotlin/AGSL and packages no native model libraries. | Inspect final APK for arm64-v8a, duplicate/incompatible `.so`, dependencies and JNI initialization; verify uncompressed models. |
| Microphone restrictions | Foreground diagnostic capture only; permission-controlled and stopped on pause. | Formal arbitration, foreground service, privacy indicator, phone-call/other-app preemption and recovery. |
| Samsung One UI overlay/lockscreen | No overlay exists in M1. | Test TYPE_APPLICATION_OVERLAY, tight windows, showWhenLocked, keyguard, wallpaper, scrim/dim and lockscreen privacy on A52s. |
| Battery/thermal/RAM | Dormant scheduling stops; no models are loaded. | Measure CPU, native/heap RAM, wake locks, frame pacing, thermal and battery; 60 FPS is a target. |
| Cloud/local boundary | No cloud integration or credentials are present. | Groq must be explicitly configurable and labeled cloud; credentials in encrypted storage. Local models must be verified. |
