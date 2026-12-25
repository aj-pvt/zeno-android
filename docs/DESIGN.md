# Zeno — approved liquid-metal UI

The approved source is [`zeno-reference.html`](zeno-reference.html), copied byte-for-byte from the owner attachment (SHA-256 `c8d8158fd6f7e6117026d34bbf6d2e110e3c29c7ac30731ab9f6a04ac7b24297`). The old Canvas void/membrane/fragment organism is removed; the current body is an AGSL ray-marched liquid-metal field.

## Anatomy and rendering

- Eight droplets, core index 0; smooth minimum `k=.24`. The shader preserves the reference `map()`, lighting/highlight, Fresnel, under-glow, crystal, surface wobble and needles. The `80`-step march, `t=1.4`, hit threshold `.0025`, march multiplier `.6`, and `t>5` cutoff are unchanged at default quality.
- AGSL uses top-left coordinates: `R.y-fragCoord.y`. The fake host background and bars are removed. Outside the body the shader returns premultiplied `vec4(AC*halo,halo)` with `halo=.3*gw*exp(-m*11.)`; hit pixels remain opaque.
- SkSL/AGSL requires constant uniform-array indexing. The reference's `vec4 B[8]` is therefore represented by separate `vec4 B0…B7` uniforms and a `droplet(i)` selector inside the same eight-iteration loop; the math and core ordering are unchanged.
- The stage is `440dp`. One world unit is `440/2/(1.154*1.2)=158.865dp`; narrow widths uniformly scale the body by `min(1,widthDp/440)`. Words remain `17sp` for readability.
- `TextureView` plus `HardwareRenderer` renders to a real scaled buffer (`1.00`, `.75`, `.50`). The word overlay is a separate transparent Canvas; it does not render the organism. Android 13/API 33 is required for AGSL; older supported builds show an explicit diagnostics message rather than a fake Canvas replacement.

## Physics and state

- Pure Kotlin `target()` and `step()` are in `LiquidPhysics.kt`. `Choreographer` drives a clamped `.05s` frame delta and a `1/120s` accumulator. State changes alter targets and impulses only; positions and velocities are never reset.
- Reference stiffness/damping/cohesion: base `38/6`, dormant `26/6`, understanding `120/12`, processing `55/7`, executing `70/8`; cohesion `9`, drag `260/20`, other droplets `22`; radius spring `90/9`. Kicks: Waking `2.6`, Interrupted `3.2`, Error `1.4`; Completed adds `1.4` to wobble velocity.
- Processing sheds shrinking orbiting droplets. Executing forms a turning ring. Understanding enables the crystal. Error splits the droplets and uses red. Dormant stops continuous scheduling; a direct entry has at most a bounded `.72s` settle, while Dismissal's existing controller transition stops immediately on Dormant.
- Drag retains velocity on release (fling); nearby touch leans by `.12`. Reduced-motion settings suppress idle motion, kicks, sparks and word travel, while still allowing explicit state changes to settle.

## Words and tools

- Words are born at core index 0, spring upward with `-220` initial velocity, `90/11` position spring and `220/13` scale spring; rotation is clamped to `±.15` radians from velocity; float is `2/3dp`. Birth rings and nine sparks per evicted/tapped word are preserved.
- Chips: obsidian `#0E0F11`, `9dp` corners, Instrument Sans `500` at `17sp`; user/tool accent text, reply `#F1EEE6`. Four-line maximum; evicted words burst and are pulled back to the core, adding `.012` wobble velocity when consumed.
- Streaming tokens are buffered to whole words. Normal gap is `90–210ms`; backlog uses a fixed shortened gap targeting `240ms` (within the requested approximately `300ms` maximum). Offline STT results use `35–55ms` quick stagger; no live transcription is simulated. The manual transcript button explicitly labels typed text as a demo.
- One chip per tool step ID; a tick is added only on `SUCCESS`. The explicit demo script labels its simulated tool successes; manual state selection does not invent tool or Groq results.
- A long reply opens a plain, full-screen, scrollable obsidian sheet when the body is tapped. The full text is TalkBack-readable and remains separate from the four-line visual buffer.

## Colour and signals

| Theme | Primary | Listening | Processing/tools |
| --- | --- | --- | --- |
| Brass (default) | `216,170,88` | `244,214,150` | `190,128,60` |
| Ember | `232,128,72` | `246,184,128` | `196,84,52` |
| Verdigris | `88,176,152` | `158,216,194` | `52,128,116` |
| Pearl | `214,210,200` | `244,240,230` | `160,164,168` |

Colour eases at `3/s`. `232,70,56` is reserved for Error or an explicit recording signal. Listening low-band energy controls spread/radius; mid controls wobble; high controls needles. Speaking uses current playback PCM amplitude, not synthesis timing. The reference's synthetic `voice()` is intentionally not used in production; the demo does not fake audio amplitude.

## Diagnostics

The UI reports actual Choreographer frame interval, AGSL status, resolution scale and march steps. Automatic quality lowers after 60 sustained intervals over `22ms`: `1.00/80 → .75/80 → .75/64 → .50/64 → .50/48`, with a cooldown. Manual controls disable automatic changes. Frame interval is not a GPU-time or 60 FPS claim; physical A52s verification is pending.
