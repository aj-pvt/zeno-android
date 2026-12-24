# Technical risk register

These are unresolved compatibility questions, not claims that the requested integrations already work.

| Risk | Current position | Gate before implementation |
| --- | --- | --- |
| Wake-word model and enrollment | No wake engine or enrollment is bundled. The new app starts from zero. | Verify sherpa-onnx/Zipformer model, tokens/BPE, phonetic variants and custom enrollment behavior on A52s. Preserve new enrollment with backups and safe schema evolution. |
| Moonshine v2 Tiny | No STT runtime or model is bundled. | Verify actual available ONNX files, input format/rate, licensing, native ABI, memory and recognition latency. Do not assume an arbitrary `.ort` is compatible. |
| KittenTTS Micro v0.8 / Hugo | No TTS runtime or model is bundled. | Verify actual model/runtime support, int8 paths, licensing and voice availability; benchmark 2 vs 4 threads, chunk size, TTFA, RTF and cancellation. |
| Native ABI/JNI | Current APK is pure Kotlin/Canvas and packages no native libraries. | Inspect final APK for arm64-v8a only, duplicate/incompatible `.so`, dependencies and JNI initialization; verify uncompressed model assets. |
| Android microphone restrictions | Foreground diagnostic capture only; permission-controlled and stopped on pause. | Formal audio arbitration, foreground service type, privacy indicator, phone-call/other-app preemption and recovery; no promise of continuous capture. |
| Samsung One UI overlay/lockscreen | No system overlay exists yet. | Test showWhenLocked, keyguard, wallpaper flags, scrim/dim and lockscreen privacy on the actual A52s; avoid indiscriminate grey dimming. |
| Background execution | No wake service, wake lock or background capture is active. | Lifecycle-aware service and notification state; respect OEM power management and Android 13 restrictions. |
| Battery/thermal/RAM | Dormant/settled rendering stops; no models are loaded. | Measure CPU, native and heap RAM, wake locks, frame pacing, thermal and battery on Snapdragon 778G; 60 FPS is a target. |
| Signing and data | Fresh ID `com.zeno.assistant`; no legacy data touched. | Use one persistent dedicated release key; debug/release signer mismatch cannot update in place. Never commit keys or credentials. |
| Cloud/local boundary | No cloud integration or credentials are present. | Groq must be explicitly configurable and labeled cloud; credentials in encrypted storage. Local models must be verified, never silently substituted. |
