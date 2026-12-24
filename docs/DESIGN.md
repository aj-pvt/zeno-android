# The Null Organism — visual engineering

The approved direction is retained: an unfamiliar computational life-form, discovered rather than designed. No reference file was present in the checkout; this document records the implementation's visual contract.

## Anatomy and hierarchy

- **Void:** irregular, asymmetric aperture, offset slightly left/up; a torn notch and unequal harmonics prevent a circle. Its dark radial depth remains visible in every state, mostly sealed in Dormant.
- **Membrane:** four overlapping, tapered annular sheets, each a reusable 6×28 parametric mesh. They are not a ring: each is an incomplete, irregular sector with independent offsets and deformation. Only outer/inner boundaries and two internal contours are drawn; mesh vertices still deform physically.
- **Filaments:** nine restrained Bézier tendons linking inner anchors to fragments. Partial reach is controlled by state; no decorative particles. Error leaves a discontinuity; tools have separate branches that only activate for supplied lifecycle progress.
- **Exoskeleton:** nine authored irregular mineral shards, not symmetric armor. Pale calcite and ceramic alternate with obsidian, oxidized stone and copper. Facet lines are sparse and structural.
- **Internal signal:** sulfur phosphor is drawn under fragments on short inner membrane contours and filament paths. No bloom, rainbow gradients, orb, ring, waveform or glass panel.
- **Hierarchy:** the organism is central; editorial typography and readable state controls sit below it on flat mineral surfaces. The current UI is an in-app state lab, not a system overlay.

## Materials and typography

Abyssal ink `#080B0A`, obsidian `#111614`, dark mineral `#202722`, calcite `#D8D5C9`, ceramic `#BEBFB2`, oxidized mineral `#718078`, sulfur `#C5DF74`, copper `#B46F42`. Instrument Sans supplies display/body/labels; Azeret Mono supplies telemetry. Both are SIL OFL 1.1; licenses are packaged. No default Roboto is selected by the app UI.

## Motion and state profiles

| State | Physical difference | Signal / motion |
| --- | --- | --- |
| Dormant | Aperture mostly sealed; fragments converge; membranes fold inward | No continuous rendering; haptics off. |
| Waking | Fragments separate, void opens, membranes unfold, filaments establish | Fast spring; propagation tied to the transition; auto Ready. |
| Ready | Stable aperture and open membranes | Static by default; no fake breathing. |
| Listening | Outer spread and tension increase | Low/mid/high real microphone energy deform separate geometry. |
| Understanding | Membranes contract; fragments align; void narrows | Ordered pathway reconfiguration; activity only if supplied. |
| Processing | More intricate tension and alignment | Activity-driven filament pulses; zero activity means no fake progress. |
| Executing tools | Branch reach available for real operations | Individual branches only appear for nonzero tool lifecycle progress. |
| Speaking | Tension and membrane detail increase | Real playback amplitude drives traveling waves; no TTS is bundled yet. |
| Interrupted | Immediate signal cancellation; geometry settles from current position | No explosion; preserves the last meaningful spring state. |
| Completed | Ordered alignment; restrained unified pulse | One bounded pulse, then static. |
| Error | Fragment 5 shifts/rotates; filament 5 is discontinuous | Copper/oxidized material, no flashing red. |
| Dismissal | Filaments retract, membranes contract, fragments converge | Spring-damped fold; auto Dormant and render suspension. |

## Graphics and performance choices

- Native `Canvas` plus a hardware-accelerated `View`: no OpenGL context, shader compiler, full-screen effect or unnecessary dependency. The object is bounded to a compact viewport; no continuous full-screen rendering.
- Geometry uses fixed `FloatArray` buffers and reusable `Path`, `Paint`, `Matrix` and shader objects. Trigonometric lookup tables are precomputed; only a few global phase and rotation trig calls occur per frame.
- A critically damped/controlled spring interpolates ten physical properties; transitions are interruptible. `Choreographer` is demand-driven and removed on detach, hidden window or Activity pause. Dormant and settled Ready stop scheduling.
- Real microphone diagnostic: 16 kHz mono PCM16, 512-point Hann-window FFT, low 80–400 Hz, mid 400–2 kHz, high 2–7 kHz, adaptive floor, attack/release smoothing. It is foreground-only and permission-controlled; no audio is stored.
- Real TTS amplitude interface exists as an RMS envelope, but no TTS runtime is bundled. The manual state lab does not invent microphone, model or tool activity.
- Target 60 FPS is not a measured claim. The view exposes actual frame interval diagnostics; physical A52s frame pacing, thermal, RAM and battery measurements remain pending.
