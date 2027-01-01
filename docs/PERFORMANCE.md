# Performance

Measured numbers only. Everything not measured yet is listed as such.

| Budget (brief §18) | Measured | Status |
|---|---|---|
| Cold start to interactive Home < 1.5 s | Release build (R8) on the x86_64 emulator, `am start -W` TotalTime to first frame: 2.78, 2.22, 2.36, 2.44, 2.33 s (median 2.36 s). This is to the first frame (splash/loading), not yet to Home. | ❌ Over budget on the emulator. Not yet measured on a phone or with Macrobenchmark. No Baseline Profile yet. |
| Battle frame time p95 < 16.6 ms, < 1% janky | Not measured. `gfxinfo` does not cover the battle's SurfaceView thread; a Macrobenchmark `FrameTimingMetric` run is needed. | ⏳ |
| Headless engine > 1,000× real time | ~12,000× (201,766 ticks in 0.28 s, `EngineTest`) | ✅ |
| Economy simulator, 2,000 stages | 11 s | ✅ |
| APK / AAB size | Release AAB 7.6 MB; universal release APK 4.5 MB (debug APK 17 MB, not minified) | ✅ |
| Monkey, 30,000 events, 0 crashes/ANRs | 24,987 touch/gesture events, 0 game crashes, 0 game ANRs (run ended when the emulator's launcher crashed) | ✅ for the game, see QA_CHECKLIST.md |
| Battery/thermal 10-min battle on High | Not measured | ⏳ |

## Fixes made from measurements

- **Battle ANR (monkey run 2).** The backdrop was pre-rendered as four full-resolution layers,
  about 50 MB of textures per frame at 2,400 px wide. That could overflow the GPU texture cache,
  so textures were re-uploaded every frame, and the render thread spent minutes in uploads until
  input timed out. Layers now render at half resolution and are scaled up (about 12 MB, visually
  the same).
- The render thread is paced by its own `Choreographer` on a `HandlerThread` (vsync-aligned), and
  the simulation runs at a fixed 60 Hz with interpolation.
- Battle bitmaps are released to the garbage collector instead of being recycled while the
  render thread might still draw them.

## Next

- Add a `:benchmark` module with Macrobenchmark (startup, battle frame timing) and generate a
  Baseline Profile covering startup, Home, campaign → battle and the Collection grid.
- Measure on a mid-range phone.
- Look at startup: the loading screen waits for the save load plus a minimum display time by design.
