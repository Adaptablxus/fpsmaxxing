# FPSMaxx

FPSMaxx is a **client-side Fabric and NeoForge optimization mod for Minecraft
26.3** built for **smooth gameplay on low-end PCs**. It combines a hidden
**FpsMaxx** graphics preset, a 64-chunk render-distance unlock, an adaptive FPS
governor, low-end and potato profiles, chunk-update budgeting,
entity/block-entity/particle culling, Fresh & Smooth support, and Sodium/Iris
integration.

It is not a cheat and does not need to be installed on the server.

## What's new in 1.6.0

- **Projected-screen entity culling** - entities are culled by their size in
  screen pixels (bounding radius, distance, FOV, window height) instead of a
  fixed block radius. Default 2.5 px; 3.5 px low-end, 5.0 px potato. A 20%
  hysteresis band prevents flicker, and leashed, ridden, vehicle, glowing and
  passenger entities are exempt.
- **`/fpsmaxx entitypixels <0-64>`** and **`/fpsmaxx entityhysteresis <0-100>`** -
  tune the threshold and hysteresis. Existing `entityCullDistance` configs are
  migrated automatically; the old `/fpsmaxx entity` command is removed.
- **Bounded top-k section budget** - an allocation-free max-heap keeps the
  nearest dirty sections and re-queues the rest, so a large dirty set no longer
  means sorting the whole list every frame.
- **Startup mixin audit** - the log reports all 26 hooks, required/optional and
  applied/missing, so conflicts are diagnosable.
- **Measurement-only mode** - `-Dfpsmaxx.measurementOnly=true` disables every
  optimization hook except the frame sampler for an honest same-jar baseline.
- **1%-low governor fix** - growth now requires a healthy 1% low and average FPS
  headroom, with a 5-second post-shrink settle. This fixes the radius collapse
  to 4-6 chunks seen while the average was already above target.
- **Measured results** - on the fixed 24-chunk benchmark scene: mod off
  73.5 avg / 46.3 1% low, governor off 101.6 / 79.8, governor on 108.4 / 85.9.
  Full protocol and Spark profile in `BENCHMARK.md`.

Also in 1.5.7: dynamic render resolution, `/fpsmaxx dynamicresolution`,
`/fpsmaxx resolution`, the Iris/VulkanMod/Nvidium safety guard and the governor
timer fix.

## Also in 1.5.6

- **Adaptive entity and block-entity culling** - below-target FPS shrinks entity
  and block-entity cull distances by up to 50%; they recover when the frame rate
  does. The configured values remain the ceiling.
- **`/fpsmaxx performance`** - disables the Fresh & Smooth visual-safe mode and
  applies the potato profile in one command.
- **`/fpsmaxx adaptiveculling <true/false>`** - toggle the cull governor.
- **Integrated-GPU first run** - integrated graphics with 8 GB or less of RAM, a
  4 GB-or-smaller heap, or four CPU threads now start with potato defaults.
- **Potato persistence** - potato and `/fpsmaxx performance` survive a restart.
- **Adaptive section budget** - the section budget scales with the cull governor.

Also in 1.5.5: adaptive simulation distance, `/fpsmaxx benchmark`, GPU-aware
first-run detection, richer status output and the alt-tab frame fix.

## Choose your build

| Loader | Minecraft | Jar |
|---|---|---|
| Fabric | 26.3 | `FPSMaxx-1.6.0-fabric-mc26.3.jar` |
| NeoForge | 26.3 | `FPSMaxx-1.6.0-neoforge-mc26.3.jar` |
| Fabric | 26.2 | `FPSMaxx-1.4.2-mc26.2.jar` (governor timer fix; 26.3-only 1%-low work is not backported) |

Fabric users also need **Fabric API 0.165.0+26.3**. NeoForge users need
**NeoForge 26.3.0.97+**. Both require **Java 25**. The Fabric jar also runs on
Quilt.

## Hidden FpsMaxx graphics preset

Open **Options -> Video Settings** and drag the **Graphics Preset** slider all
the way to the left. The label changes to **FpsMaxx** and applies the hidden
profile: the adaptive governor, entity/block-entity/particle culling and the
chunk-update budget, together with the low-end graphics reductions. The normal
presets (Fast, Fancy, Fabulous, Custom) still work to the right of it.

Sodium replaces vanilla's Video Settings screen. With Sodium installed, open
**Video Settings**, select **FPSMaxx** in the left sidebar, then click
**Open FPSMaxx preset screen**. You can also run `/fpsmaxx preset` from chat.

## Fresh & Smooth

FPSMaxx detects the **Fresh & Smooth** modpack and automatically uses a
visual-safe FpsMaxx profile: the pack's shaders, particles, animations and
resource packs are preserved while distances, culling and chunk scheduling are
optimized. Use `/fpsmaxx aggressive` to force the full low-end profile.

## Features

- **Hidden FpsMaxx preset** - the graphics-preset slider gets a fifth position
  on the far left that applies every FPSMaxx optimization, including culling,
  particle limits and chunk-update budgeting that vanilla presets cannot reach.
- **Low-end PC preset** - `/fpsmaxx lowend` applies Fast graphics, clouds off,
  cloud distance 2, minimal particles, weather radius 3, no vignette or improved
  transparency, zero chunk fade, smaller cull distances, render 16, simulation 8,
  a 60 FPS target, a 60 FPS cap and a 64-section update budget.
- **Potato preset** - `/fpsmaxx potato` goes further: render 8, simulation 5,
  entity culling 5.0 screen pixels, block-entity culling 16, particle culling 8,
  particle cap 400 and a 24-section update budget.
- **64-chunk render distance** - raises the vanilla slider maximum from 32 to 64.
- **Configurable simulation distance** - 32 on normal PCs, 8 in low-end mode,
  5 in potato mode, memory-capped on small heaps.
- **Adaptive simulation distance** - in singleplayer, the low-end/potato
  governor lowers simulation distance when FPS stays below target and raises it
  back when there is headroom. Off in balanced mode; controlled by
  `/fpsmaxx simulationadaptive` and `/fpsmaxx minsimulation`.
- **Adaptive visible radius** - chunks stay loaded, but only the radius your GPU
  can afford is drawn. Fog follows the same radius.
- **Benchmark mode** - `/fpsmaxx benchmark [seconds]` measures real frame
  intervals and reports average FPS, 1% low, worst frame, worst 1-second window,
  frames over 33/50 ms, and the visible/simulation ranges. Full report written
  to `config/fpsmaxx-benchmark-*.txt`.
- **GPU-aware first-run profiles** - detects integrated/virtual/software
  renderers, CPU threads, physical RAM and heap, and applies mod-side low-end or
  potato defaults only on a fresh install.
- **Adaptive particle budget** - distant particles are rejected and removed, and
  the live particle cap shrinks automatically when FPS falls.
- **Bounded top-k chunk-update budgeting** - keeps the nearest dirty sections
  with an allocation-free max-heap and re-queues the rest, smoothing stutter
  when many sections become dirty at once. Applies to the vanilla renderer;
  Sodium uses its own build scheduler.
- **Startup mixin audit** - reports every hook as required/optional and
  applied/missing, making mod conflicts visible in the log.
- **Measurement-only switch** - `-Dfpsmaxx.measurementOnly=true` disables all
  optimization hooks except the frame sampler for honest A/B benchmarks.
- **Sodium integration** - the same adaptive radius is applied to Sodium's
  terrain search distance and fog. Sodium's render-distance slider is extended to 64,
  and Sodium's Video Settings gets a searchable **FPSMaxx** page with an
  **Open FPSMaxx preset screen** button. Fabric uses Sodium 0.9.2+ for 26.3;
  NeoForge needs Sodium NeoForge 0.9.3-beta.1+ for 26.3.
- **Iris-friendly** - works on top of Sodium and leaves shader fog alone.
- **Fresh & Smooth aware** - auto-detected visual-safe profile.
- **VulkanMod fallback** - switches to a real-render-distance fallback when Sodium's
  culling hook is not available.
- **Projected-screen entity culling** - entities smaller than the pixel threshold are skipped, with hysteresis and gameplay exemptions; block entities beyond their distance are skipped too.
- **Particle optimizer aware** - defers particle culling to AsyncParticles or
  Particle Core when either is installed.
- **Memory guard** - 2 GB gets 32 chunks, 3 GB gets 48, 4 GB+ gets 64.
- **F6 toggle** and `/fpsmaxx` commands for live tuning.

## How it optimizes

FPSMaxx is a **client-side rendering and scene optimization mod**, not a server
or mob-AI optimizer.

- **Adaptive chunk-section culling** - chunks stay loaded, but only sections
  inside the affordable visible radius are submitted to the renderer.
- **Adaptive culling** - below-target FPS raises the projected entity pixel
  threshold and shrinks block-entity distance by up to 50%; both recover when
  the frame rate does. This targets villages, farms and storage rooms without
  unloading chunks or changing gameplay.
- **Sodium integration** - caps Sodium's terrain search distance and fog to the
  same radius, without unloading chunks.
- **Projected-screen entity culling** - computes each entity's size in pixels
  from bounding radius, distance, FOV and window height, then skips entities
  below the threshold before extraction. Hysteresis prevents flicker; leashed,
  ridden, vehicle, glowing and passenger entities are exempt.
- **Block-entity culling** - skips distant chests, signs, bells and campfires
  before block-entity extraction.
- **Particle culling and budgeting** - rejects distant particles before they enter
  the tick/render queues, removes particles that drift outside the radius, and
  caps live particles. The cap falls to 50% when FPS drops (75% on Fresh &
  Smooth), then recovers.
- **Bounded top-k chunk-update budgeting** - keeps the nearest dirty sections
  with an allocation-free max-heap and re-queues the rest, smoothing the stutter
  caused by large mesh-rebuild bursts. This applies to the vanilla chunk
  renderer; Sodium manages its own time/upload-budgeted chunk builds, so the
  vanilla budget is inactive with Sodium.
- **Adaptive simulation distance** - a second, slower lever for CPU-bound
  machines. In singleplayer, sustained low FPS lowers simulation distance within
  the configured floor; sustained headroom raises it back toward the requested
  value. It changes mob AI and ticking, so it is off in balanced mode.
- **Benchmark mode** - samples every rendered frame and reports the average,
  1% low, p99 frame time, worst frame, worst 1-second window and spike
  percentages, plus the radius/resolution range the governor actually used and
  the mixin mode. The report is saved next to the config for before/after
  comparisons. `BENCHMARK.md` documents the 3 x 60 s mod-off/governor-off/
  governor-on protocol and the measured results.
- **Hidden FpsMaxx preset** - combines the adaptive governor, all three cull
  distances, the particle budget and the chunk-update budget with the low-end
  graphics reductions, all from one graphics-preset position.
- **Fresh & Smooth safe profile** - keeps the pack's shaders, particles,
  animations and resource packs, but still reduces render/simulation distance,
  cull distances and chunk scheduling. Particles never drop below 75% of the
  pack's original budget.
- **Low-end preset** - applies the vanilla Fast graphics profile plus clouds off,
  cloud distance 2, minimal particles, weather radius 3, no vignette or improved
  transparency, zero chunk fade, no entity shadows/smooth lighting, biome blend 0,
  mipmaps 0, minimum anisotropic filtering, entity distance 0.5, render 16,
  simulation 8 and a 60 FPS cap.
- **Potato preset** - adds render 8, simulation 5, entity culling 5.0 screen
  pixels, block-entity culling 16, particle culling 8, particle cap 400 and a
  24-section update budget.
- **Fog matching** - hides the edge of the reduced radius; this is visual, not a
  large FPS gain by itself.
- **Memory guard** - prevents small heaps from loading more chunks than they can
  safely hold.
- **Chunk retention** - visible mode avoids repeated chunk load/unload stutter.

It does **not** speed up mob AI, block ticking, world generation or the server.
Simulation distance 32 is CPU-heavy; `/fpsmaxx lowend` lowers it to 8 and
`/fpsmaxx potato` to 5. The governor trades visible draw distance for frame rate
while keeping the requested chunks loaded.

## Install - Fabric

1. Install **Fabric Loader 0.20.1+** for **Minecraft 26.3** with **Java 25**.
2. Install **Fabric API 0.165.0+26.3**.
3. Optional but recommended: install **Sodium 0.9.2+ for 26.3**.
4. Put `FPSMaxx-1.6.0-fabric-mc26.3.jar` in your `mods` folder. Delete any older
   FPSMaxx jar first.
5. Allocate **4 GB or more** of RAM for 64 chunks (6 GB recommended). A 2 GB
   low-end PC can still play with fewer chunks.
6. On a low-end PC, run `/fpsmaxx lowend`; if that is still not smooth, run
   `/fpsmaxx potato`. Otherwise set **Render Distance** to 64; simulation
   distance is applied automatically.

## Install - NeoForge

1. Install **NeoForge 26.3.0.97+** for **Minecraft 26.3** with **Java 25**.
2. Put `FPSMaxx-1.6.0-neoforge-mc26.3.jar` in your `mods` folder. Fabric API is
   not needed on NeoForge.
3. Optional but recommended: install **Sodium NeoForge 0.9.3-beta.1+ for 26.3**.
   Sodium NeoForge 0.9.2 has a broken `LevelExtractor` mixin on 26.3.
4. The commands, keybind, presets and `config/fpsmaxx.json` are the same as the
   Fabric build.

## Commands

| Command | Purpose |
|---|---|
| `/fpsmaxx status` | Show visible/simulation distance, culls, particle budget, section budget, target FPS, GPU, frame-time stats and Sodium hook status |
| `/fpsmaxx preset` | Open the five-position FpsMaxx graphics-preset screen (works with any renderer) |
| `/fpsmaxx lowend` | Apply the complete low-end PC profile (Fresh & Smooth safe when detected) |
| `/fpsmaxx potato` | Apply the extreme low-end profile |
| `/fpsmaxx performance` | Disable the Fresh & Smooth safe mode and apply the full potato profile |
| `/fpsmaxx adaptiveculling <true/false>` | Enable/disable adaptive entity and block-entity culling |
| `/fpsmaxx freshsmooth` | Apply the visual-safe Fresh & Smooth profile explicitly |
| `/fpsmaxx aggressive` | Force the full low-end profile even when Fresh & Smooth is detected |
| `/fpsmaxx visual <true/false>` | Enable/disable the automatic Fresh & Smooth visual-safe profile |
| `/fpsmaxx balanced` | Restore normal mod-side defaults (vanilla graphics unchanged) |
| `/fpsmaxx render <2-64>` | Set the requested render distance |
| `/fpsmaxx mode auto/visible/render` | Choose the adaptive strategy |
| `/fpsmaxx simulation <5-32>` | Pin simulation distance |
| `/fpsmaxx simulationadaptive <true/false>` | Enable/disable adaptive simulation distance (low-end/potato default on) |
| `/fpsmaxx minsimulation <5-32>` | Lowest adaptive simulation distance |
| `/fpsmaxx benchmark [seconds]` | Measure average FPS, 1% low, frame times and distance ranges |
| `/fpsmaxx benchmark stop` | Finish the current benchmark early |
| `/fpsmaxx hardware` | Show detected GPU, tier, RAM, heap and CPU threads |
| `/fpsmaxx target <30-1000>` | Set the FPS target |
| `/fpsmaxx min <2-64>` | Set the minimum visible distance |
| `/fpsmaxx entitypixels <0-64>` | Cull entities smaller than this many screen pixels (0 = off) |
| `/fpsmaxx entityhysteresis <0-100>` | Hysteresis band for re-showing a culled entity, in percent |
| `/fpsmaxx blockentity <0-512>` | Block-entity cull distance |
| `/fpsmaxx particles <0-512>` | Particle cull distance |
| `/fpsmaxx maxparticles <0-20000>` | Live particle cap |
| `/fpsmaxx sectionbudget <0-512>` | Max dirty vanilla chunk-section updates per frame (0 = vanilla; Sodium self-schedules) |
| `/fpsmaxx dynamicresolution <true/false>` | Enable/disable dynamic world resolution |
| `/fpsmaxx resolution <50-100>` | Set the lowest dynamic resolution and enable it |
| `/fpsmaxx adaptive <true/false>` | Toggle the adaptive governor |
| `/fpsmaxx reload` | Reload `config/fpsmaxx.json` |

`visible` mode is the smoothest: chunks stay loaded and only the drawn radius
changes. `render` mode changes the real render distance and works with any
renderer, but chunks load/unload as it moves.

## Compatibility

- **Sodium** - Fabric 0.9.2+ for 26.3 and NeoForge 0.9.3-beta.1+ for 26.3;
  adaptive terrain radius, a 64-chunk slider, and an **FPSMaxx** page in
  Sodium's Video Settings. Sodium uses its own chunk-build scheduler, so the
  vanilla section budget is inactive; FPSMaxx says so in the log and status.
- **Iris** - tested with Iris 1.11.2. FPSMaxx leaves shader fog alone, so the
  pack's atmosphere is preserved.
- **Fresh & Smooth** - tested with the 26.3 release. Auto-detected; the FpsMaxx
  preset uses a visual-safe profile. Use `/fpsmaxx aggressive` to override it.
- **AsyncParticles / Particle Core** - FPSMaxx defers particle culling to these
  mods to avoid duplicate work and thread-safety issues.
- **Lithium / C2ME / ServerCore / VMP / FerriteCore / ModernFix /
  ImmediatelyFast / EntityCulling / MoreCulling / BadOptimizations / Bobby /
  Nvidium** - optional hooks only; mixins fail safely if another mod changes a
  target. C2ME's own render-distance uncap takes priority.
- **Resource packs** - textures, models, UI, sounds and language files are not
  touched. Resource packs with custom fog can win with
  `matchFogToVisibleDistance: false`.
- **Distant Horizons** - Sodium's terrain cap still applies; DH LODs are separate.

If Sodium integration reports `no-hook` in `/fpsmaxx status`, use
`/fpsmaxx mode render`.

## Important limits

- A **60 Hz display cannot show 65 FPS**. VSync caps the governor target to the
  refresh rate.
- **Multiplayer servers control their own view and simulation distance.** FPSMaxx
  cannot force a server to send more chunks.
- **Simulation distance 32 is CPU-heavy.** Use `/fpsmaxx lowend` (simulation 8)
  or `/fpsmaxx potato` (simulation 5) on weak hardware. In singleplayer those
  profiles can lower it further when FPS stays below target.
- **Benchmark results are only comparable on the same route and settings.**
  Use 3 x 60 s per phase on the same world/camera/resolution; a fresh world is
  dominated by chunk generation. See `BENCHMARK.md` for the mod-off/governor-off/
  governor-on protocol.
- **The FpsMaxx, low-end and potato presets change vanilla graphics options.**
  They do not restore them; use Video Settings or `/fpsmaxx balanced` (which only
  resets FPSMaxx settings) if you want a different balance. The FpsMaxx preset
  leaves vanilla reporting `Custom` because the enum has no FpsMaxx value.
- **A section budget can delay newly loaded chunks on the vanilla renderer.**
  Lower it for smoother frame times or set it to 0 for vanilla behavior. With
  Sodium installed the vanilla budget is bypassed and Sodium's scheduler applies.
- 64 chunks is roughly 18,000 loaded chunks on both client and integrated server;
  low-memory devices are capped by the memory guard.

## Links

- Source: <https://github.com/Adaptablxus/fpsmaxxing>
- Issues: <https://github.com/Adaptablxus/fpsmaxxing/issues>
- Releases: <https://github.com/Adaptablxus/fpsmaxxing/releases>
- License: CC0-1.0
