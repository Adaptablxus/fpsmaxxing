# FPSMaxx (Minecraft 26.3 / Fabric + NeoForge)

FPSMaxx is a **client-side Fabric and NeoForge optimization mod for Minecraft
26.3**, built for **smooth gameplay on low-end PCs** as well as high-end
machines. It raises
the render-distance slider from 32 to **64 chunks**, adds an adaptive
visibility governor, and cuts the work that usually causes stutter: distant
entities, block entities, particles, unnecessary chunk sections, oversized
graphics settings and bursty chunk-mesh rebuilds. It also adds a hidden
**FpsMaxx** graphics-preset position that applies every optimization at once,
plus a visual-safe profile for the **Fresh & Smooth** modpack. Install it on
the client, not on the server.

### What's new in 1.6.0

- **Projected-screen entity culling** - entities are culled by their size in
  screen pixels (bounding radius, distance, FOV and window height) instead of a
  fixed block radius. Default **2.5 px**, **3.5 px** low-end, **5.0 px** potato.
  A default **20% hysteresis** band stops edge-of-threshold flicker; leashed,
  ridden, vehicle, glowing and passenger entities are exempt.
- **`/fpsmaxx entitypixels <0-64>`** and **`/fpsmaxx entityhysteresis <0-100>`** -
  tune the pixel threshold and hysteresis. The old `/fpsmaxx entity <blocks>`
  command is gone; an existing `entityCullDistance` config is migrated to the
  equivalent pixel threshold on first load.
- **Bounded top-k section budget** - when more than the configured number of
  sections are dirty, an allocation-free max-heap keeps the nearest *k* and
  re-marks the rest dirty for the next frame. The renderer receives a bounded,
  nearest-first list instead of sorting the whole dirty set.
- **Startup mixin audit** - the log lists all 26 hooks and whether each one
  applied, so a conflict with another mod can be identified without guesswork.
- **Measurement-only mode** - `-Dfpsmaxx.measurementOnly=true` (or
  `FPSMAXX_MEASUREMENT_ONLY=1`) disables every optimization hook except the
  frame-time sampler. That makes a legitimate "mod off" baseline from the same
  jar, loader and Sodium build.
- **1%-low governor fix** - the governor now grows the visible radius only when
  the rolling 1% low is at/near target **and** average FPS has headroom, and it
  waits 5 seconds after a shrink. This fixes the earlier collapse to 4-6 chunks
  while the average was already well above target. Dynamic resolution and
  adaptive culling use the same growth rule.

Also in 1.5.7: dynamic render resolution (50-100%, HUD kept native), the
`/fpsmaxx dynamicresolution` and `/fpsmaxx resolution` commands, a renderer
safety guard for Iris shaders/VulkanMod/Nvidium, and the governor timer fix.

### Also in 1.5.6

- **Adaptive entity and block-entity culling** - when FPS stays below target,
  the governor raises the entity pixel threshold and shrinks block-entity cull
  distance by up to 50%, then restores them when the frame rate recovers. The
  configured values remain the ceiling, so it never renders more than you asked
  for.
- **`/fpsmaxx performance`** - one command that disables the Fresh & Smooth
  visual-safe mode and applies the potato profile, including adaptive culling,
  a 24-section update budget and a 60 FPS target.
- **`/fpsmaxx adaptiveculling <true/false>`** - turn the cull governor on or
  off without changing the other profiles.
- **Integrated-GPU first run** - integrated graphics with 8 GB or less of RAM,
  a 4 GB-or-smaller heap, or four CPU threads now start with the potato profile
  instead of the low-end profile. Existing configs are never changed.
- **Potato profile persistence** - selecting potato or `/fpsmaxx performance`
  now restores potato after a restart instead of falling back to low-end.
- **Adaptive section budget** - the chunk-section budget scales with the cull
  governor, so low FPS also reduces mesh-rebuild work.

Also in 1.5.5: adaptive simulation distance, `/fpsmaxx benchmark`, GPU-aware
first-run detection, richer status output and the alt-tab frame fix.

### Choose your build

| Loader | Minecraft | Jar |
|---|---|---|
| Fabric | 26.3 | `FPSMaxx-1.6.0-fabric-mc26.3.jar` |
| NeoForge | 26.3 | `FPSMaxx-1.6.0-neoforge-mc26.3.jar` |
| Fabric | 26.2 | `FPSMaxx-1.4.2-mc26.2.jar` (governor timer fix; 26.3-only 1%-low work is not backported) |

Fabric users also need **Fabric API 0.165.0+26.3**. NeoForge users need
**NeoForge 26.3.0.97+**. Both builds require **Java 25**. The Fabric jar also
runs on Quilt; the NeoForge jar is for NeoForge.

On a weak PC, run **`/fpsmaxx lowend`** once. It applies a complete low-end
profile: Fast graphics, clouds off, fewer particles, no entity shadows or
smooth lighting, 16-chunk render distance, 8-chunk simulation distance, a
60 FPS target, tighter cull distances and a chunk-update budget. New installs
on detected low-end hardware start with the mod-side low-end defaults
automatically. If that is still not enough, **`/fpsmaxx potato`** goes further:
render 8, simulation 5, tiny particle distance, a 5.0 px entity threshold, and
a 24-section update budget. On **Fresh & Smooth**, `/fpsmaxx lowend` uses the visual-safe
profile; run **`/fpsmaxx performance`** to disable that safe mode and apply the
potato profile in one step.

FPSMaxx also detects Sodium, Iris, VulkanMod and common optimization mods. The
vanilla renderer and Sodium get the smooth visible-radius governor; VulkanMod
uses a real-render-distance fallback. See
[Compatibility](#compatibility-with-optimization-mods-and-resource-packs).

### Hidden FpsMaxx graphics preset

Open **Options -> Video Settings** and drag the **Graphics Preset** slider all
the way to the left. The label changes to **FpsMaxx** and applies the hidden
profile: the adaptive governor, entity/block-entity/particle culling and the
chunk-update budget, together with the low-end graphics reductions. The normal
presets (Fast, Fancy, Fabulous, Custom) still work to the right of it.

Sodium replaces vanilla's Video Settings screen. With Sodium installed, open
**Video Settings**, select **FPSMaxx** in the left sidebar, then click
**Open FPSMaxx preset screen**. You can also run `/fpsmaxx preset` from chat.

If the **Fresh & Smooth** modpack is detected, the FpsMaxx position
automatically uses a visual-safe profile: the pack's shaders, particles,
animations and resource packs are left alone while the expensive distances,
culling and chunk scheduling are optimized. Run `/fpsmaxx aggressive` to force
the full low-end profile anyway.

Latest release: <https://github.com/Adaptablxus/fpsmaxxing/releases>  
Modrinth: <https://modrinth.com/mod/fpsmaxx>

> **Read this first - the honest part**
>
> No mod can render 64 chunks at 65+ FPS on every device. That is a hardware
> limit, not a code limit. 64 chunks means roughly **16,600 loaded chunks** and
> up to **400,000 chunk sections**. A phone cannot hold that in RAM or draw it at
> 65 FPS, and a 60 Hz phone screen physically cannot display more than 60 FPS.
>
> FPSMaxx does the next best thing:
> - it lets you **select 64 chunks** and actually loads them in singleplayer;
> - it **holds your target FPS** by shrinking only the *visible* radius when the
>   frame rate falls, while chunks stay loaded (so moving never causes loading
>   stutter);
> - it grows the visible radius back automatically when you have headroom;
> - it keeps simulation distance configurable: **32 on a normal PC** and
>   **8 in the low-end preset**, so mob AI and ticking can be reduced when the
>   CPU is the bottleneck. The low-end and potato profiles can also lower it
>   adaptively when FPS stays below target; balanced mode leaves it fixed.
>
> On a strong gaming PC you will sit at 64 chunks. On integrated graphics or a
> phone it will settle at a lower visible distance and stay playable. If a device
> cannot hit 60-65 FPS at the minimum distance (4-8 chunks), nothing can fix
> that.

## Requirements

| Thing | Version |
|---|---|
| Minecraft Java Edition | **26.3** |
| Fabric Loader (Fabric build) | **0.20.1 or newer** |
| Fabric API (Fabric build) | **0.165.0+26.3** (any 26.3 build works) |
| NeoForge (NeoForge build) | **26.3.0.97 or newer** |
| Java | **25** (required by 26.3) |
| RAM | **4 GB+ allocated** for 64 chunks (6 GB recommended) |
| CPU | 32 simulation distance is CPU-heavy; use `/fpsmaxx lowend` on weak PCs |
| Sodium (optional, Fabric) | **0.9.2+ for 26.3** (recommended) |
| Sodium (optional, NeoForge) | **0.9.3-beta.1+ for 26.3** (0.9.2 has a broken 26.3 mixin) |
| Fabric jar | `FPSMaxx-1.6.0-fabric-mc26.3.jar` |
| NeoForge jar | `FPSMaxx-1.6.0-neoforge-mc26.3.jar` |

## Low-end PC quick start

After installing, launch the game, join a world and run:

```text
/fpsmaxx lowend
```

This applies the full low-end profile immediately:

- Fast graphics preset, clouds off, cloud distance 2, particles minimal
- Weather radius 3, no vignette, improved transparency off, chunk fade 0
- Entity shadows and smooth lighting off, biome blend 0
- Mipmaps 0 and minimum anisotropic filtering
- Render distance 16, simulation distance 8, target 60 FPS
- Entity culling 3.5 screen pixels (20% hysteresis), block-entity culling 32 blocks
- Particle culling 24 blocks, particle cap 1200
- Entity distance scaling 0.5 and a 60 FPS framerate cap
- Chunk-update budget 64 sections per frame (vanilla renderer only)

If the result is still not smooth, try the potato preset:

```text
/fpsmaxx potato
```

It sets render 8, simulation 5, target 60, entity culling 5.0 screen pixels,
block-entity culling 16, particle culling 8, particle cap 400 and a 24-section
update budget. It also applies the same Fast graphics reductions as
`/fpsmaxx lowend`.
If you only need a little more, use the individual commands instead:

```text
/fpsmaxx render 8
/fpsmaxx simulation 6
/fpsmaxx min 2
```

`/fpsmaxx balanced` restores the normal mod-side defaults (target 65, 32
simulation, wider culls, no section budget). It does **not** restore the vanilla
graphics or framerate options that `/fpsmaxx lowend` or `/fpsmaxx potato`
changed; set those back in Video Settings if you want them. New installs on
integrated graphics with 8 GB or less of RAM, a 4 GB-or-smaller heap, or four
CPU threads start with the potato mod-side defaults; other low-end systems start
with the low-end defaults. The command is what applies the vanilla graphics
reductions. You can force the first-run choice with
`-Dfpsmaxx.forceLowEnd=true` or `-Dfpsmaxx.forceBalanced=true`.

## Install - Fabric (PC: official launcher / Prism / MultiMC)

1. Install Fabric Loader 0.20.1+ for Minecraft 26.3.
2. Put these two files in the instance's `mods` folder:
   - `FPSMaxx-1.6.0-fabric-mc26.3.jar`
   - `fabric-api-0.165.0+26.3.jar`
3. If you use **Sodium**, install **Sodium 0.9.2+ for 26.3** as well. FPSMaxx
   detects it automatically, applies the same adaptive radius to Sodium's
   terrain and fog, and extends Sodium's render-distance slider to 64.
4. Allocate **4 GB or more** to the instance for 64 chunks (6 GB recommended).
   A low-end PC with 2 GB can still play; it just loads fewer chunks.
5. Launch the game, go to **Options -> Video Settings**, and set **Render Distance**
   to 64. The slider now goes past 32. On a low-end PC, leave it at 16 or lower
   and run `/fpsmaxx lowend` instead.
6. Simulation distance is pinned when you enter a world: **32 on a normal PC**,
   or **8 after `/fpsmaxx lowend`** (the memory guard may cap it lower). Change
   it with `/fpsmaxx simulation <5-32>` or the `simulationDistance` setting in
   `config/fpsmaxx.json`.
7. (Optional) In-game, run `/fpsmaxx status` to see the current visible distance,
   simulation distance and measured FPS.
8. Press **F6** to toggle the adaptive governor on/off.

## Install - NeoForge (PC)

1. Install **NeoForge 26.3.0.97+** for Minecraft 26.3.
2. Put `FPSMaxx-1.6.0-neoforge-mc26.3.jar` in the instance's `mods` folder.
   You do **not** need Fabric API on NeoForge.
3. If you use **Sodium**, install **Sodium NeoForge 0.9.3-beta.1+ for 26.3**.
   Sodium NeoForge 0.9.2 has a broken `LevelExtractor` mixin on 26.3 and will
   crash before the main menu.
4. The in-game commands, keybind, presets and configuration are the same as the
   Fabric build. The config lives at `config/fpsmaxx.json`.

## Install - PojavLauncher / MojoLauncher (Android)

Use the **Fabric** jar; most mobile launchers do not support NeoForge yet.

1. Your launcher profile **must use Java 25**. Minecraft 26.3 will not start on
   Java 8/17/21. If the launcher does not offer Java 25 yet, the game itself
   cannot run 26.3 on that device - this is not a mod issue.
2. Install **Fabric Loader 0.20.1+** for **26.3** inside the launcher.
3. Copy `FPSMaxx-1.6.0-fabric-mc26.3.jar` **and**
   `fabric-api-0.165.0+26.3.jar` into `.minecraft/mods`. If your launcher/GPU
   supports Sodium 0.9.2+ for 26.3, install it too; FPSMaxx will detect it.
4. Allocate as much RAM as the device allows. 64 chunks is extremely heavy;
   start with the settings below. **Simulation 32 is too heavy for most phones**;
   the phone-safe config below sets it to 8.

### Phone-safe defaults

Edit `config/fpsmaxx.json` (created after the first launch) or use commands:

```json
{
  "lowEndMode": true,
  "graphicsPresetFpsMaxx": false,
  "freshSmoothCompatibility": false,
  "targetFps": 60,
  "adaptiveEnabled": true,
  "initialVisibleDistance": 8,
  "minVisibleDistance": 4,
  "simulationDistance": 8,
  "forceSimulationDistance": true,
  "adaptiveSimulation": true,
  "minSimulationDistance": 5,
  "adaptiveMode": "auto",
  "sodiumIntegration": true,
  "sodiumConfigOverlay": true,
  "matchFogToVisibleDistance": true,
  "entityCullScreenPixels": 3.5,
  "entityCullHysteresis": 0.2,
  "blockEntityCullDistance": 32,
  "particleCullDistance": 24,
  "maxParticles": 1200,
  "adaptiveParticles": true,
  "adaptiveCulling": true,
  "dynamicResolution": true,
  "dynamicResolutionMinPercent": 50,
  "sectionUpdateBudget": 64
}
```

Then set the render-distance slider to **16 or lower**. The slider can go to 64,
but on a phone that mostly wastes RAM and battery. The governor will keep the
frame rate playable either way. The normal-PC default is `simulationDistance:
32`; 6-12 is the sensible phone/low-end range because 32 chunks of mob AI and
block ticking will eat the CPU headroom the renderer needs. On a phone, try
`/fpsmaxx potato` first; it uses render 8, simulation 5 and a 24-section update
budget.

## Commands

| Command | What it does |
|---|---|
| `/fpsmaxx` or `/fpsmaxx status` | Show adaptive state, visible/simulation distance, culls, particles, section budget, GPU, frame-time stats, FPS and benchmark progress |
| `/fpsmaxx preset` | Open the five-position FpsMaxx graphics-preset screen (works with any renderer) |
| `/fpsmaxx lowend` | Apply the complete low-end PC profile (Fresh & Smooth safe when that pack is detected) |
| `/fpsmaxx potato` | Apply the extreme low-end profile (render 8, simulation 5) |
| `/fpsmaxx freshsmooth` | Apply the visual-safe Fresh & Smooth profile explicitly |
| `/fpsmaxx aggressive` | Force the full low-end profile even when Fresh & Smooth is detected |
| `/fpsmaxx visual <true/false>` | Enable/disable the automatic Fresh & Smooth visual-safe profile |
| `/fpsmaxx balanced` | Restore normal mod-side defaults (vanilla graphics unchanged) |
| `/fpsmaxx adaptive <true/false>` | Turn the governor on/off |
| `/fpsmaxx target <fps>` | Target FPS (30-1000; default **65**, **60** in low-end/potato mode) |
| `/fpsmaxx render <chunks>` | Set the requested render distance (2-64) |
| `/fpsmaxx mode <auto/visible/render>` | Choose the adaptive strategy (default **auto**) |
| `/fpsmaxx simulation <chunks>` | Pin simulation distance (5-32; default **32**, **8** low-end, **5** potato) |
| `/fpsmaxx simulationadaptive <true/false>` | Let the low-end/potato profile lower simulation distance when FPS is low (default off in balanced) |
| `/fpsmaxx minsimulation <chunks>` | Lowest adaptive simulation distance (5-32; default **5**) |
| `/fpsmaxx benchmark [seconds]` | Measure average FPS, 1% low, frame times and distance ranges for 5-120 seconds (default **15**) |
| `/fpsmaxx benchmark stop` | Finish the current benchmark early |
| `/fpsmaxx hardware` | Show the detected GPU, tier, RAM, heap and CPU threads |
| `/fpsmaxx min <chunks>` | Lowest visible distance (default **8**, **4** low-end, **2** potato) |
| `/fpsmaxx entitypixels <0-64>` | Cull entities smaller than this many screen pixels, 0 = off (default **2.5**, **3.5** low-end, **5.0** potato) |
| `/fpsmaxx entityhysteresis <0-100>` | Extra size an already-culled entity must reach before it is shown again, in percent (default **20**) |
| `/fpsmaxx blockentity <blocks>` | Block-entity cull distance, 0 = off (default **96**, **32** low-end, **16** potato) |
| `/fpsmaxx particles <blocks>` | Particle cull distance, 0 = off (default **64**, **24** low-end, **8** potato) |
| `/fpsmaxx maxparticles <count>` | Particle cap, 0 = vanilla limits only (default **4000**, **1200** low-end, **400** potato) |
| `/fpsmaxx sectionbudget <sections>` | Max dirty chunk-section updates per frame, 0 = vanilla (low-end **64**, potato **24**; vanilla renderer only - Sodium schedules its own builds) |
| `/fpsmaxx performance` | Disable the Fresh & Smooth safe mode and apply the full potato profile in one command |
| `/fpsmaxx adaptiveculling <true/false>` | Enable/disable adaptive entity and block-entity culling |
| `/fpsmaxx dynamicresolution <true/false>` | Enable/disable dynamic world resolution (auto-disabled with Iris shaders, VulkanMod or Nvidium) |
| `/fpsmaxx resolution <percent>` | Lowest dynamic resolution, 50-100%, and enable the governor |
| `/fpsmaxx reload` | Reload `config/fpsmaxx.json` and re-apply simulation distance |

`/fpsmaxx simulation <chunks>` also sets `forceSimulationDistance` to `true`, so
the value is re-applied on every world join. To let the vanilla video settings
control simulation distance instead, set `"forceSimulationDistance": false` in
`config/fpsmaxx.json` and run `/fpsmaxx reload`.

`adaptiveMode` controls how the governor reduces work:

- `auto` - visible-radius mode on vanilla and Sodium; render-distance fallback
  on VulkanMod (and when Sodium integration is disabled).
- `visible` - chunks stay loaded; only the rendered radius changes. This is the
  smoothest mode and the one used by default on vanilla/Sodium.
- `render` - changes the real render distance. Works with any renderer, but
  chunks load/unload as it moves, so expect some stutter. Useful as a fallback.

## How FPSMaxx optimizes

FPSMaxx is a **client-side rendering and scene optimization mod**, not a
server/AI optimizer. Its main win is refusing to submit chunk sections,
entities, block entities and particles that are outside the radius the GPU can
currently afford.

- **Adaptive chunk-section culling** - the largest saving. The client still
  loads chunks at the selected distance, but `SectionOcclusionGraph` only feeds
  sections inside the current visible radius to the renderer. Fewer visible
  sections means fewer terrain draw calls, less GPU work and less chunk-mesh
  submission work. Because chunks stay loaded, shrinking the radius does not
  cause chunk-loading stutter.
- **Sodium integration** - Sodium does not use vanilla's occlusion graph, so
  FPSMaxx caps Sodium's terrain search distance and fog parameters directly.
  This gives Sodium the same adaptive radius without unloading chunks.
- **Projected-screen entity culling** - instead of a fixed block radius, FPSMaxx
  projects each entity's bounding sphere to screen pixels from its distance, the
  current FOV and the window height. Anything smaller than the configured
  threshold (2.5 px by default) is skipped before extraction. This keeps large
  nearby bosses and villagers visible while dropping chickens, item frames and
  armor stands that would cover less than a pixel. A hysteresis band and
  exemptions for leashed, ridden, vehicle, glowing and passenger entities stop
  flicker and gameplay surprises.
- **Block-entity culling** - distant chests, signs, bells, campfires and other
  block entities are skipped before extraction/submission. This matters at 64
  chunks and in villages/storage rooms, where the server keeps far more block
  entities loaded than the player can see.
- **Particle culling and budgeting** - particles beyond the cull distance are
  rejected before they enter the tick/render queues, and particles that drift
  outside the radius are removed instead of ticking forever. A live-particle cap
  stops rain, fires, explosions and large farms from flooding the client. When
  FPS drops, the governor reduces the particle budget down to 50% (75% on Fresh
  & Smooth); when FPS recovers, it grows back.
- **Bounded top-k chunk-update budgeting** - chunk mesh rebuilds are bursty.
  When a large batch of sections becomes dirty, FPSMaxx runs an allocation-free
  max-heap over the dirty list, keeps the nearest *k* (64 in low-end mode, 24 in
  potato mode) and re-marks the rest dirty for the next frame. The list handed
  to the renderer is bounded and nearest-first without sorting the whole set or
  allocating a sub-list every frame. This smooths stutter without leaving chunks
  permanently unbuilt. The budget applies to the vanilla chunk renderer; Sodium
  schedules its own time/upload-budgeted builds, so the vanilla budget is
  inactive when Sodium is installed.
- **Adaptive simulation distance** - in singleplayer, simulation distance is a
  second, slower lever. If FPS stays below target for two 4-second checks, the
  low-end/potato profile drops simulation distance by one chunk (two when the
  frame rate is less than half the target). After a sustained surplus it climbs
  back one chunk at a time, never above the requested value. It is off in
  balanced mode because it changes mob AI and ticking.
- **Measured, not guessed** - `/fpsmaxx benchmark [seconds]` records real frame
  intervals, not the smoothed FPS counter. It reports average FPS, 1% low FPS,
  p99 frame time, worst frame, worst 1-second window, the percentage of frames
  over 33.3/50 ms, and the visible-radius/simulation-distance/resolution ranges.
  The report also records the governor state, effective cull threshold and mixin
  mode, so an A/B run cannot silently use the wrong settings. See
  [BENCHMARK.md](BENCHMARK.md) for the full protocol and results.
- **Startup mixin audit** - every hook is checked after mixins apply and logged
  with `[REQUIRED]`/`[optional]`, its injection type and target class. The same
  audit reports measurement-only mode. If another mod conflicts, the log says
  exactly which hook is missing instead of leaving you to guess.
- **Hidden FpsMaxx preset** - the graphics-preset slider gains a fifth position
  on the far left. It applies the governor, projected entity culling, block-entity
  and particle culling, and the chunk-update budget together with the low-end
  graphics reductions, so one drag enables optimizations that vanilla presets
  cannot reach.
- **Fresh & Smooth safe profile** - the modpack is auto-detected. The FpsMaxx
  position keeps the pack's shaders, particles, animations and resource packs,
  while still reducing render/simulation distance, cull distances and chunk
  scheduling. `/fpsmaxx aggressive` forces the full low-end profile instead.
- **Low-end preset** - one command applies Fast graphics, clouds off, cloud
  distance 2, minimal particles, weather radius 3, no vignette, no improved
  transparency, zero chunk fade, no entity shadows or smooth lighting, no biome
  blend, mipmaps 0, minimum anisotropic filtering, entity distance scaling 0.5,
  render 16, simulation 8 and a 60 FPS cap. These are the settings that usually
  make the biggest difference on integrated graphics and old laptops.
- **Potato preset** - the same reductions plus render 8, simulation 5, entity
  culling 5.0 screen pixels, block-entity culling 16, particle culling 8,
  particle cap 400 and a 24-section update budget for phones and very old
  integrated GPUs.
- **Fog matching** - fog is moved to the same radius as the visible terrain. This
  is a visual fix (it hides the edge); it is not itself a large FPS gain.
- **Memory guard** - on small heaps the mod caps loaded chunks and simulation
  distance before they cause out-of-memory crashes or GC thrashing.
- **Chunk retention** - the governor changes only the visible radius in
  `visible` mode, so moving around does not repeatedly load/unload chunks. The
  `render` fallback is for renderers without a visible-radius hook and does
  trade smoothness for compatibility.

What it does **not** do: it does not speed up mob AI, block ticking, world
generation or the server. Simulation distance 32 is expensive; the low-end
preset lowers it to 8 and the potato preset to 5. Unlocking 64 chunks also
increases load. The governor is the trade-off: it keeps the requested distance
loaded and reduces what is drawn. If the FPS target still cannot be met, lower
simulation distance and the minimum visible distance.

## How the governor works

- Chunks are loaded at the distance you choose (up to 64) and stay loaded.
- `SectionOcclusionGraph` is told to only feed sections inside the current
  visible radius, so the GPU never draws the hidden ring.
- With Sodium, the same cap is applied to Sodium's terrain search distance and
  its fog parameters. Chunks still stay loaded; Sodium just stops submitting
  the ring outside the governed radius.
- Fog is moved to that same radius, so the world edge is never visible.
- Entities smaller than the projected pixel threshold, block entities beyond
  their cull distance and particles outside their radius are not submitted, and
  far particles are removed from the tick list.
- Simulation distance starts at `simulationDistance` when a world is entered:
  **32 on a normal PC**, **8 in low-end mode**, **5 in potato mode** (or the
  memory-safe cap). In the low-end and potato profiles it is also adaptive: the
  governor lowers it after a sustained FPS deficit and raises it back after a
  sustained surplus, within `minSimulationDistance` and the requested value.
  Balanced mode keeps it fixed because changing it alters mob AI and ticking.
- Each second the mod reads the rolling **1% low** frame rate (falling back to
  the smoothed FPS when the window is too small). Below target it drops the
  visible radius quickly, raises the projected entity-cull threshold, shrinks
  the particle budget and, if enabled, lowers dynamic resolution. Growth needs
  both a healthy 1% low (`>= target - 2`) **and** average FPS headroom
  (`> target + 10`), plus two consecutive good samples and a 5-second settle
  after a shrink. Without the headroom check a brief stutter could leave the
  view permanently small even while the average was above target.
- Dynamic resolution is a separate lever with a 50-100% floor. It is disabled
  automatically when Iris shaders, VulkanMod or Nvidium own the render pipeline.
- The starting radius is `initialVisibleDistance` (**32** on a normal PC,
  **8** in low-end mode, **4** in potato mode), then it ramps up to your slider
  value when the FPS headroom allows it. That is why the first few seconds after
  joining are conservative.
- The governor intentionally pauses while a menu is open and for a couple of
  seconds after every change, because chunk-mesh compilation itself causes a
  short FPS dip. Without that, the mod would shrink the world every time it
  grew it.

### Measured example

On the development machine (i3-12100, Intel UHD 730, 8 GB RAM, 3 GB dev heap),
the fixed `FPSMaxxBench` village scene at **24 chunks / simulation 8** measured:

| Phase | Avg FPS | 1% low | p99 frame |
|---|---:|---:|---:|
| Mod off (measurement-only) | 73.5 | 46.3 | 21.6 ms |
| Mod on, governor off | 101.6 | 79.8 | 12.5 ms |
| Mod on, governor on (target 90) | 108.4 | 85.9 | 11.6 ms |

The governor-off phase is the like-for-like comparison: **+38% average FPS and
+72% 1% low at the same 24-chunk radius and 100% resolution**. The governor-on
phase trades some visible radius/resolution for a higher frame rate. See
[BENCHMARK.md](BENCHMARK.md) for the full protocol, per-run numbers and the
Spark top-15 CPU profile.

A normal world with terrain, mobs and block entities will settle differently. A
CPU-limited machine with simulation 32 may settle lower; use `/fpsmaxx lowend`
or `/fpsmaxx simulation 12` / `8` if the visible radius keeps dropping. Use
`/fpsmaxx benchmark` on your own hardware instead of relying on this example.

## Benchmark

Use the benchmark when you want evidence instead of a feel:

```text
/fpsmaxx benchmark        # 15 seconds after a 3-second warm-up
/fpsmaxx benchmark 30     # 5-120 seconds
/fpsmaxx benchmark stop   # finish early
```

Keep playing normally while it runs; do not open the pause menu or alt-tab.
The benchmark ignores frames while the window is inactive, then reports:

- average FPS (from real frame intervals, not the smoothed counter)
- 1% low FPS and the p99 frame time
- worst frame and worst 1-second window
- percentage of frames over 33.3 ms and 50 ms
- visible-radius, simulation-distance and dynamic-resolution ranges
- the full hardware/loader/target context, governor state, effective cull
  threshold, section budget and mixin mode

The chat summary is short; the complete report is written to
`config/fpsmaxx-benchmark-YYYYMMDD-HHMMSS.txt`. For a useful A/B, run **3 x 60 s
per phase** on the same world, camera and video settings: mod off
(measurement-only), mod on with the governor off, then mod on with the governor
on. `-Dfpsmaxx.measurementOnly=true` disables every optimization hook except
the frame sampler, so the baseline comes from the same jar. A single run in a
new world is dominated by chunk generation; wait until it has settled. See
[BENCHMARK.md](BENCHMARK.md) for the exact protocol, results and a Spark
profiling walkthrough.

## Settings for the "65 FPS" goal on PC

- Set the slider to 64. If you just changed the graphics preset, apply the
  preset **first**, then set the render distance (or run `/fpsmaxx render 64`).
  Vanilla presets overwrite the slider: Fancy resets it to 16, Fabulous to 32.
- Set the game's max framerate to **unlimited** or at least **120**, and turn
  **VSync off**. A 60 Hz monitor with VSync physically cannot show 65 FPS.
  While VSync is on, FPSMaxx automatically uses the monitor refresh rate as the
  target (e.g. 60) instead of shrinking the world forever chasing an impossible
  number. `/fpsmaxx status` shows this as "VSync cap".
- Use the **Vulkan** graphics backend if your GPU supports it (26.3 feature);
  the OpenGL backend is much slower on some systems.
- Leave the governor on. `target 65` is the normal default; `/fpsmaxx lowend`
  sets a more realistic **60 FPS** target for weak hardware.
- Simulation distance is **32** on a normal PC, **8** in low-end mode and **5**
  in potato mode. It drives mob AI and block ticking, not rendering, but 32
  chunks of simulation is still expensive. If the visible radius keeps dropping,
  lower it with `/fpsmaxx simulation 12` or `8`.
- On a low-end PC, use `/fpsmaxx lowend` first, then `/fpsmaxx potato`, then
  tune `/fpsmaxx render 8`, `/fpsmaxx simulation 6` and `/fpsmaxx min 2` only if
  needed.
- If chunk loading causes stutter on the vanilla renderer, lower
  `/fpsmaxx sectionbudget` (for example to 32). A lower budget smooths frame time
  but makes newly loaded areas take longer to appear. Set it to 0 to use
  vanilla's unlimited behavior. With Sodium installed the vanilla section list
  is not the terrain path; Sodium uses its own time/upload budget, so this
  setting is inactive.
- Install **Sodium 0.9.2+ for 26.3** when possible; FPSMaxx has a tested
  integration for it. Leave `sodiumIntegration` enabled. If `/fpsmaxx status`
  reports no Sodium hook, use `/fpsmaxx mode render` instead.
- If a resource pack or shader pack supplies custom fog, set
  `"matchFogToVisibleDistance": false` and `/fpsmaxx reload`.

## If you need even more performance

These are the remaining high-impact levers, in order:

1. `/fpsmaxx potato` - render 8, simulation 5, tiny cull distances.
2. Lower the **window resolution** or play in a smaller window. Fill rate is
   usually the biggest GPU cost on integrated graphics, and no mod can beat a
   lower pixel count.
3. Disable shader packs. Iris shaders can cost more than the vanilla renderer
   saves, especially at high shadow resolution.
4. Use **Sodium 0.9.2+** (Fabric) or **Sodium NeoForge 0.9.3-beta.1+**
   (NeoForge) and the **Vulkan** backend when your GPU supports it.
5. `/fpsmaxx simulation 5` or `6` and `/fpsmaxx render 8` if CPU time is the
   bottleneck. Simulation distance changes mob AI and ticking; render distance
   changes what is loaded.
6. `/fpsmaxx sectionbudget 32` if chunk loading still stutters on the vanilla
   renderer. This trades faster terrain appearance for smoother frame times;
   Sodium uses its own build scheduler instead.
7. Close background applications, browsers and overlays. On a 2-4 GB machine
   they compete for the same RAM and CPU as Minecraft.

## Compatibility with optimization mods and resource packs

FPSMaxx does not bundle or hard-depend on any optimization mod. Its optional
hooks are non-fatal: if another mod changes a target class, that hook disables
itself instead of crashing the game. `/fpsmaxx status` shows whether the Sodium
hooks are active.

| Mod / content | What to expect |
|---|---|
| **Sodium** | Fabric: **0.9.2+ for 26.3**. NeoForge: **0.9.3-beta.1+ for 26.3** (0.9.2 NeoForge has a broken 26.3 mixin). Adaptive terrain radius, a 64-chunk Sodium slider, and an **FPSMaxx** page in Sodium's Video Settings that opens the five-position preset slider. Chunks stay loaded. |
| **Iris** | Tested with Iris 1.11.2. FPSMaxx leaves shader fog alone when Iris is present, so the pack's atmosphere is preserved. |
| **VulkanMod** | `adaptiveMode: auto` selects the real-render-distance fallback because VulkanMod does not expose Sodium's culling hook. The fallback is tested in vanilla/Sodium, not individually on VulkanMod. Expect chunk load/unload stutter. |
| **Lithium / C2ME / ServerCore / VMP** | Server-side mixins are best-effort. C2ME's own render-distance uncap takes priority and FPSMaxx skips its Sodium slider overlay when C2ME is present. The client-side governor, culling and chunk budget still apply. |
| **Fresh & Smooth** | Tested with the 26.3 release. Auto-detected; the FpsMaxx preset uses a visual-safe profile that keeps shaders, particles and animations. Use `/fpsmaxx aggressive` to force the full profile. |
| **AsyncParticles / Particle Core** | When either particle optimizer is present, FPSMaxx defers all particle culling to it. This avoids duplicate culling and keeps async particle ticking thread-safe. |
| **MoreCulling / EntityCulling / BadOptimizations / ImmediatelyFast** | Complementary. FPSMaxx's distance culling and chunk budget overlap harmlessly with their occlusion/visibility optimizations. |
| **FerriteCore / ModernFix / Bobby / Nvidium** | No hard dependencies; optional hooks apply only if their target methods still exist. |
| **Distant Horizons** | Sodium's terrain cap still applies. Distant Horizons LODs are rendered by its own system and are not controlled by FPSMaxx's visible-radius cap. |
| **Resource packs** | Textures, models, UI, sounds and language files are untouched. Resource packs that define custom fog can win by setting `matchFogToVisibleDistance` to `false`. |
| **Shader packs** | Same fog setting as resource packs. Shader performance still depends on the pack and the 64-chunk request. |

If Sodium integration reports `no-hook` in `/fpsmaxx status`, your Sodium build
is not exposing the expected method. Use `/fpsmaxx mode render`; that path works
with any renderer. If another render-distance mod already raises Sodium's
slider, set `sodiumConfigOverlay` to `false` to avoid two overlays fighting over
the same option.

### Mixin audit and measurement-only mode

At startup FPSMaxx logs an audit of all 26 hooks. Each line is marked
`[REQUIRED]` or `[optional]`, names the injection type and target class, and
ends in `applied` or `MISSING`. If another mod changes a target method, the log
identifies the exact hook instead of leaving you with a silent no-op. Sodium
hooks are listed separately and are expected to be missing when Sodium is not
installed.

For benchmarking you can disable every optimization hook except the frame-time
sampler with:

```text
-Dfpsmaxx.measurementOnly=true
```

or the environment variable `FPSMAXX_MEASUREMENT_ONLY=1`. The audit then
reports `MEASUREMENT-ONLY MODE`, and only the frame sampler should show as
applied. This lets the "mod off" baseline use the exact same jar, loader and
Sodium build. Do not ship this switch in a normal launcher profile.

## Memory guard

Loading 64 chunks can easily use several gigabytes. FPSMaxx checks the JVM's
maximum heap and lowers the *loaded* distance automatically:

| Allocated heap | Maximum loaded render distance | Simulation cap |
|---|---|---|
| 4 GB or more | 64 chunks | 32 chunks |
| 3 GB | 48 chunks | 32 chunks |
| 2 GB | 32 chunks | 32 chunks |
| 1.5 GB | 24 chunks | 24 chunks |
| below 1.5 GB | 16 chunks | 16 chunks |

The server and the client are told the same capped render distance, so you never
get holes in the world. The simulation cap is `min(32, loaded cap)`. This is a
**memory** guard, not a performance guarantee: 32 simulation chunks can still
overload a weak CPU, so use `/fpsmaxx lowend` or `/fpsmaxx simulation` if needed.
`/fpsmaxx status` and the log show both caps. Allocate 6 GB for comfortable
64-chunk play. If you accept the crash risk, advanced users can add
`-Dfpsmaxx.ignoreMemoryLimit=true` to the JVM arguments to force 64 render and
32 simulation.

## Hardware detection

On a fresh install only, FPSMaxx reads the renderer name/type, CPU threads,
physical RAM and JVM heap after the window opens. It applies the **mod-side**
low-end defaults for integrated/virtual GPUs or weak CPU/RAM, and the potato
defaults for software renderers and very weak Android devices. It never changes
vanilla graphics, and it never touches an existing `config/fpsmaxx.json`.

`/fpsmaxx hardware` shows what was detected. Set `"autoDetectHardware": false`
in the config before the first launch, or run `/fpsmaxx balanced`, to keep the
normal defaults. Detection is advisory: `/fpsmaxx lowend`, `/fpsmaxx potato`
and `/fpsmaxx balanced` always override it.

## Why singleplayer needs server-side mixins

Minecraft's integrated server clamps its view distance to 32 chunks and its
player ticket tracker to a 32-chunk radius. FPSMaxx raises both clamps from the
client side, so 64 chunks can actually be generated and sent in singleplayer.
Simulation distance already maxes out at 32 in vanilla; FPSMaxx raises the
low-memory slider cap from 16 to 32 and applies the configured value when a
world is entered. The integrated server reads the client option every tick, so
`/fpsmaxx simulation` and the adaptive simulation governor take effect
immediately in singleplayer.

On a real multiplayer server the server's own view distance and simulation
distance still apply; the mod cannot force a server to send chunks or tick
entities it does not have.

## Build from source

```bash
# Fabric
./gradlew build

# NeoForge
./gradlew -p neoforge-probe build
```

Fabric output: `build/libs/fpsmaxx-1.6.0.jar`  
NeoForge output: `neoforge-probe/build/libs/fpsmaxx-neoforge-1.6.0.jar`

Toolchain: Gradle 9.7.1, Fabric Loom 1.18.4 / NeoForge ModDevGradle 2.0.148,
Java 25, Minecraft 26.3 (unobfuscated, Mojang names).

## License

CC0-1.0. Do whatever you want with it.
