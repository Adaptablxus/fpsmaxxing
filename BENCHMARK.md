# FPSMaxx benchmark protocol and results

This is the repeatable A/B protocol used to check whether FPSMaxx actually
raises frame rate, and the results from the 1.6.0 development build. The same
world, camera, route and video settings are used for every phase.

## Test machine and build

| Item | Value |
|---|---|
| CPU | Intel Core i3-12100 (8 threads) |
| GPU | Intel UHD Graphics 730 (integrated) |
| RAM / heap | 8 GB / 3072 MB |
| OS | Windows, OpenGL backend |
| Minecraft | 26.3 |
| Loader | Fabric Loader 0.20.1 |
| FPSMaxx | 1.6.0 development build |
| Sodium | 0.9.4+mc26.3 |
| Spark | 1.10.199 (built-in Java engine; async-profiler is unavailable on this Windows/AMD64 setup) |
| Display | 1920x1080 window, V-Sync off, 260 FPS cap |
| World | `FPSMaxxBench` fixed superflat scene |
| Render / simulation | 24 chunks / 8 chunks |
| FOV | 70 degrees |
| Particles | All (`particles: 0`) |
| Graphics | Custom, clouds off, entity shadows on, smooth lighting on |

The benchmark world contains a dense village and farm: **64 villagers, 12 iron
golems, 192 chickens, 152 armor stands**, campfires, chests, bells, 32 trees,
grass ground, distant block entities and a command-driven particle storm. The
camera is fixed by `/function fpsmaxx_bench:camera` for every run, so the same
sections, entities and particles are on screen each time.

## Phases

Each phase runs **3 x 60 s** after an automatic 3 s warm-up. The camera is reset
before each run. The benchmark records every frame interval, so the numbers are
not the smoothed F3 counter.

1. **Mod off (measurement-only build).** The 1.6.0 jar is launched with
   `-Dfpsmaxx.measurementOnly=true` (or `FPSMAXX_MEASUREMENT_ONLY=1`). The mixin
   plugin applies only the frame-time sampler; every optimization hook is
   skipped, including entity/particle culling, the section budget, dynamic
   resolution and the governor. This is the honest "mod disabled" baseline from
   the same jar.
2. **Mod on, governor off.** Full mixins, target 90 FPS, adaptive governor off.
   Dynamic resolution is enabled but stays at 100% because the governor is not
   moving it; adaptive culling is enabled but the cull scale stays at 1.0. This
   is the visual-equivalent A/B against the baseline: 24 visible chunks and
   100% resolution in both.
3. **Mod on, governor on.** Full mixins, target 90 FPS, adaptive governor on.
   The governor may trade visible radius and internal resolution for frame
   time. This is the mode a player actually uses when they ask the mod to hold a
   target.

## Results

Mean of three 60 s runs:

| Phase | Avg FPS | 1% low FPS | p99 frame | Worst frame | Visible chunks | Render scale |
|---|---:|---:|---:|---:|---:|---:|
| Mod off (measurement-only) | 73.5 | 46.3 | 21.6 ms | 38.1 ms | 24-24 | 100% |
| Mod on, governor off | 101.6 | 79.8 | 12.5 ms | 20.3 ms | 24-24 | 100% |
| Mod on, governor on | 108.4 | 85.9 | 11.6 ms | 22.8 ms | 6-24 (varies) | 83-97% |

Change against the mod-off baseline:

| Phase | Avg FPS | 1% low | p99 frame time |
|---|---:|---:|---:|
| Mod on, governor off | **+38.3%** | **+72.4%** | **-42.1%** |
| Mod on, governor on | **+47.5%** | **+85.6%** | **-46.2%** |

Per-run details:

| Run | Phase | Avg FPS | 1% low | p99 frame | Visible | Render scale |
|---|---|---|---:|---:|---:|---:|
| 1 | Mod off | 72.9 | 44.5 | 22.5 ms | 24 | 100% |
| 2 | Mod off | 73.9 | 47.5 | 21.1 ms | 24 | 100% |
| 3 | Mod off | 73.7 | 46.9 | 21.3 ms | 24 | 100% |
| 1 | Governor off | 100.8 | 76.4 | 13.1 ms | 24 | 100% |
| 2 | Governor off | 101.7 | 79.8 | 12.5 ms | 24 | 100% |
| 3 | Governor off | 102.4 | 83.2 | 12.0 ms | 24 | 100% |
| 1 | Governor on | 105.6 | 85.1 | 11.8 ms | 15-18 | 80-90% |
| 2 | Governor on | 110.8 | 87.6 | 11.4 ms | 8-24 | 90-100% |
| 3 | Governor on | 108.8 | 85.1 | 11.7 ms | 6-18 | 80-100% |

The governor-on phase is deliberately not a pure visual comparison: it holds
the 1% low near the 90 FPS target by shrinking the visible radius and, when
needed, the internal resolution. The governor-off phase is the like-for-like
comparison and still gains **+38% average FPS and +72% 1% low** at full
24-chunk radius and 100% resolution.

## Spark CPU profile

A 75 s Spark client profile (`/sparkc profiler start --timeout 75 --save-to-file`)
was captured during a 60 s governor-off benchmark run at 24 chunks. It sampled
the **Render thread** only (Spark's default client dumper), producing 3,163
stack nodes and 75.00 s of sampled self time. The benchmark running under the
profiler measured 99.4 avg / 70.0 1% low, lower than the clean 101.6 / 79.8
because the sampler itself costs CPU time; use the clean table above for the
headline results.

Top 15 methods by **self time**:

| # | Self % | Self time | Method |
|---:|---:|---:|---|
| 1 | 49.10% | 36,820 ms | `org.lwjgl.opengl.GL32C.nglClientWaitSync` |
| 2 | 5.07% | 3,804 ms | `java.lang.invoke.LambdaForm$MH.invoke` |
| 3 | 3.70% | 2,772 ms | `net.minecraft.client.renderer.StagedVertexBuffer.uploadDrawsToBuffers` |
| 4 | 3.58% | 2,688 ms | `net.caffeinemc.mods.sodium.client.render.immediate.model.EntityRenderer.renderCuboid` |
| 5 | 2.43% | 1,824 ms | `net.minecraft.world.level.BlockCollisions.computeNext` |
| 6 | 1.82% | 1,368 ms | `org.lwjgl.opengl.GL45C.glCopyNamedBufferSubData` |
| 7 | 1.32% | 988 ms | `org.lwjgl.opengl.GL32C.glDeleteSync` |
| 8 | 1.27% | 956 ms | `java.util.ImmutableCollections$ListItr.next` |
| 9 | 1.25% | 940 ms | `net.minecraft.client.Minecraft.shouldEntityAppearGlowing` |
| 10 | 1.10% | 824 ms | `net.minecraft.world.entity.Entity.getTeam` |
| 11 | 1.01% | 760 ms | `net.minecraft.client.particle.SingleQuadParticle.extractRotatedQuad` |
| 12 | 1.00% | 752 ms | `org.lwjgl.opengl.GL32C.nglMultiDrawElementsBaseVertex` |
| 13 | 0.89% | 668 ms | `net.minecraft.util.LightCoordsUtil.getLightCoords` |
| 14 | 0.86% | 648 ms | `org.joml.Matrix4f.rotateZYX` |
| 15 | 0.81% | 604 ms | `net.minecraft.client.renderer.entity.EntityRenderDispatcher.getRenderer` |

Interpretation:

- **The render thread is GPU-bound, not mod-bound.** Half of its self time is
  parked in `glClientWaitSync` waiting for the driver/GPU. Cutting more CPU-side
  entity checks alone will not move FPS much on this machine.
- The next largest costs are buffer staging/upload (`StagedVertexBuffer`,
  `glCopyNamedBufferSubData`, `glDeleteSync`) and Sodium's immediate entity
  cuboid path. These are renderer/driver work, not FPSMaxx bookkeeping.
- FPSMaxx's own code does not appear in the top 15. The biggest vanilla checks
  that remain visible are the per-entity glow/team lookups
  (`shouldEntityAppearGlowing` + `getTeam` = **2.35%** combined), which are a
  possible future micro-optimization but are not worth risking render-state
  bugs for this release.
- `BlockCollisions.computeNext` (2.43%) and particle extraction (~1%) are the
  other vanilla costs the mod already reduces indirectly by culling distant
  entities and particles before they reach these paths.

## How the optimizations produce these numbers

- **Projected-screen entity culling (default 2.5 px).** Each entity's bounding
  sphere is projected to screen pixels using distance, FOV and window height.
  Entities smaller than the threshold are skipped before extraction. A 20%
  hysteresis band stops edge-of-threshold entities from flickering. Leashed,
  ridden, vehicle, glowing and passenger entities are exempt. This replaces the
  old fixed block radius, which over-culled large nearby entities and
  under-culled tiny distant ones.
- **Adaptive culling** divides the pixel threshold by the cull scale (down to
  0.5, so 2.5 px becomes 5.0 px) when the governor is below target, instead of
  shrinking a block radius. The configured value remains the ceiling.
- **Particle distance culling and a live-particle cap.** Far particles are
  rejected before entering the tick/render queues, particles that drift outside
  the radius are removed, and the live cap stops farms, rain and explosions from
  flooding the client. The cap shrinks to 50% below target (75% on Fresh &
  Smooth).
- **Block-entity distance culling.** Distant chests, signs, bells and campfires
  are skipped before block-entity extraction, which matters in villages and
  storage rooms.
- **Bounded top-k section budget.** When more than the configured number of
  sections are dirty, an allocation-free max-heap keeps the nearest *k* and
  re-marks the rest dirty for the next frame. The renderer gets a bounded,
  nearest-first list instead of sorting the whole dirty set every frame. This is
  a vanilla-renderer lever; see the Sodium note below.
- **1%-low governor.** Shrinking is driven by the rolling 1% low
  (`FPSMaxxMetrics.onePercentLowFps()`), with the smoothed FPS as a fallback.
  Growth needs both a healthy 1% low (`>= target - 2`) and average FPS headroom
  (`> target + 10`), plus two consecutive good samples and a 5 s post-shrink
  settle. This is the fix for the earlier bug where the radius collapsed to 4-6
  chunks while the average was already above target.
- **Dynamic resolution.** When the governor is below target it renders the 3D
  world at 50-100% of the window size and upscales before the HUD, so text and
  menus stay native. It is disabled automatically with Iris shaders, VulkanMod
  and Nvidium.
- **Measurement-only mode.** The mixin plugin can disable every optimization
  hook except the frame sampler, which makes the "mod off" baseline come from
  the exact same jar, loader and Sodium build. This avoids comparing different
  builds or accidentally leaving culling active in the baseline.

## Sodium and the section budget

Sodium 0.9.4 for 26.3 replaces vanilla's terrain setup: its `LevelExtractor`
mixin redirects `setupTerrain` to `RenderSectionManager` and cancels vanilla's
`applyFrustum`. Sodium schedules chunk builds with its own time/upload budgets
(`RenderSectionManager.updateChunks`). FPSMaxx's budget operates on the vanilla
dirty-section list, so **with Sodium installed it is inactive by design**; the
startup log and `/fpsmaxx status` say so. The budget still applies when Sodium is
not present. The benchmark above uses Sodium, so its section-budget setting
(64) did not contribute to the measured gain. The gain comes from entity,
block-entity and particle culling plus the governor.

## Reproduce it

```text
/function fpsmaxx_bench:camera
/fpsmaxx benchmark 60
```

For the mod-off baseline, launch the same jar with:

```text
-Dfpsmaxx.measurementOnly=true
```

For Spark:

```text
/sparkc profiler start --timeout 75 --save-to-file --comment fpsmaxx-bench
```

The benchmark report is written to `config/fpsmaxx-benchmark-YYYYMMDD-HHMMSS.txt`.
Compare only runs on the same world, camera, resolution, render distance,
simulation distance, FOV, particle setting and V-Sync/FPS cap. A fresh world is
dominated by chunk generation; wait for it to settle first.

## Limitations

- This is one machine (integrated Intel GPU). A discrete GPU may be less
  GPU-bound and show a different ratio, especially at higher resolution.
- The benchmark world is intentionally heavy and static. It does not measure
  chunk-loading stutter while flying, server latency, mob AI or worldgen.
- Governor-on changes visible radius and resolution by design, so it is not a
  pure image-quality comparison. Use the governor-off row for that.
- Spark's Java sampler adds overhead; profile percentages are for finding
  hotspots, not for headline FPS.
