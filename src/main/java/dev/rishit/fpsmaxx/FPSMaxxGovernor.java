package dev.rishit.fpsmaxx;

import dev.rishit.fpsmaxx.compat.FPSMaxxCompat;
import dev.rishit.fpsmaxx.compat.FPSMaxxSodiumCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Util;

/**
 * Measures FPS once per second and shrinks/grows the visible chunk radius to
 * keep the frame rate at the configured target.
 *
 * In the default visible mode, chunks stay loaded at the distance chosen in the
 * video settings and only the rendered radius changes, so the governor never
 * causes chunk loading hits when it moves up or down. The optional render
 * fallback for unsupported renderers changes the real render distance instead.
 */
public final class FPSMaxxGovernor {
	private static final long EVAL_INTERVAL_MS = 1000L;
	private static final long RAMP_COOLDOWN_MS = 7000L;
	private static final long SIM_EVAL_INTERVAL_MS = 4000L;
	private static final long SIM_COOLDOWN_MS = 10000L;

	private static int visibleDistance = -1;
	private static int maxRenderDistance = -1;
	private static long lastEval;
	private static long rampCooldownUntil;
	private static long settleUntil;
	private static int goodStreak;
	private static ClientLevel lastLevel;
	private static String lastEffectiveMode;
	private static float particleScale = 1.0F;
	private static volatile float cullScale = 1.0F;
	private static int cullLowStreak;
	private static int cullHighStreak;
	private static float resolutionScale = 1.0F;
	private static int resolutionLowStreak;
	private static int resolutionHighStreak;
	private static long resolutionCooldownUntil;

	private static int simulationDistance = -1;
	private static int requestedSimulationDistance = -1;
	private static long lastSimEval;
	private static long simCooldownUntil;
	private static int simLowStreak;
	private static int simHighStreak;
	private static boolean applyingSimulation;

	private FPSMaxxGovernor() {
	}

	public static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null || client.player == null) {
			visibleDistance = -1;
			lastLevel = null;
			simulationDistance = -1;
			requestedSimulationDistance = -1;
			simLowStreak = 0;
			simHighStreak = 0;
			cullScale = 1.0F;
			cullLowStreak = 0;
			cullHighStreak = 0;
			resetResolution();
			return;
		}

		FPSMaxxConfig config = FPSMaxxConfig.get();
		lastEffectiveMode = effectiveMode();

		long now = Util.getMillis();

		if (level != lastLevel) {
			lastLevel = level;
			FPSMaxxMetrics.resetWindow();
			requestedSimulationDistance = config.simulationDistance;
			simulationDistance = applySimulationDistance(client, config);
			lastSimEval = now;
			simCooldownUntil = now + 6000L;
			simLowStreak = 0;
			simHighStreak = 0;

			if (renderDistanceMode()) {
				maxRenderDistance = Math.max(
					2,
					Math.min(client.options.renderDistance().get(), FPSMaxxConstants.maxSafeRenderDistance())
				);
			} else {
				maxRenderDistance = -1;
			}

			visibleDistance = config.adaptiveEnabled
				? Math.min(renderDistanceMode() ? maxRenderDistance : currentMaxVisible(client), config.initialVisibleDistance)
				: -1;
			if (renderDistanceMode() && visibleDistance > 0) {
				applyRenderDistance(client, visibleDistance);
			}
			lastEval = now;
			rampCooldownUntil = 0L;
			settleUntil = now + 4000L;
			goodStreak = 0;
			particleScale = 1.0F;
			cullScale = 1.0F;
			cullLowStreak = 0;
			cullHighStreak = 0;
			resetResolution();
			invalidateSectionGraph();
			return;
		}

		if (!config.adaptiveEnabled) {
			visibleDistance = -1;
			particleScale = 1.0F;
			cullScale = 1.0F;
			cullLowStreak = 0;
			cullHighStreak = 0;
			resetResolution();
			return;
		}

		// Opening a menu or alt-tabbing makes the vanilla FPS counter collapse.
		// Never let that shrink the world.
		if (client.isPaused()) {
			lastEval = now;
			settleUntil = now + 1000L;
			return;
		}

		// Wait for the settle window without moving lastEval: moving it here
		// would restart the interval every tick and the governor would never
		// evaluate.
		if (now < settleUntil) {
			return;
		}

		if (now - lastEval < EVAL_INTERVAL_MS) {
			return;
		}
		lastEval = now;

		int max = renderDistanceMode() && maxRenderDistance > 0
			? maxRenderDistance
			: currentMaxVisible(client);
		if (visibleDistance < 0 || visibleDistance > max) {
			visibleDistance = max;
		}

		int min = Math.min(config.minVisibleDistance, max);
		int fps = governorFps(client);
		if (fps <= 0) {
			return;
		}

		int target = effectiveTargetFps(client, config);
		int next = visibleDistance;

		// Particle work is a smaller lever than terrain, but it reacts faster
		// and helps when the CPU is saturated by weather or large farms.
		// Visual-first packs keep at least 75% of their particles so their
		// signature effects do not disappear when the FPS dips.
		if (config.adaptiveParticles) {
			float floor = config.freshSmoothCompatibility ? 0.75F : 0.5F;
			if (fps < target - 10) {
				particleScale = Math.max(floor, particleScale - 0.1F);
			} else if (fps > target + 10) {
				particleScale = Math.min(1.0F, particleScale + 0.05F);
			}
		} else {
			particleScale = 1.0F;
		}

		tickAdaptiveCulling(client, config, fps, target);
		tickDynamicResolution(client, config, fps, target, now);

		if (fps < target - 5) {
			// Drop fast when below target. Compiling newly visible chunk meshes
			// causes a short FPS dip, so wait before trusting FPS again.
			int drop = Math.max(3, visibleDistance / 10);
			if (fps < target / 2) {
				drop = Math.max(drop, visibleDistance / 3);
			}
			next = Math.max(min, visibleDistance - drop);
			rampCooldownUntil = now + RAMP_COOLDOWN_MS;
			settleUntil = now + 5000L;
			goodStreak = 0;
		} else if (now >= rampCooldownUntil && visibleDistance < max) {
			// The 1% low is the shrink signal, but it is a tail metric: a
			// scene can have healthy lows and a much higher average. Grow back
			// when the lows are at target and the average has real headroom,
			// otherwise a brief stutter can leave the view permanently small.
			int averageFps = Math.max(client.getFps(), fps);
			if (fps >= target - 2 && averageFps > target + 10) {
				goodStreak++;
			} else {
				goodStreak = 0;
			}

			// Require two consecutive good measurements. This stops the
			// distance from flapping around a single lucky frame-rate sample.
			if (goodStreak >= 2) {
				int step = averageFps > target + 25 ? 3 : (averageFps > target + 15 ? 2 : 1);
				next = Math.min(max, visibleDistance + step);
				settleUntil = now + 2500L;
				goodStreak = 0;
			}
		}

		if (next != visibleDistance) {
			FPSMaxxBootstrap.LOGGER.debug(
				"{} distance {} -> {} chunks (FPS {}, target {})",
				renderDistanceMode() ? "Render" : "Visible",
				visibleDistance,
				next,
				fps,
				target
			);
			if (renderDistanceMode()) {
				applyRenderDistance(client, next);
			}
			visibleDistance = next;
			invalidateSectionGraph();
		}

		tickSimulationDistance(client, config, now, target);
	}

	/**
	 * Simulation distance is a separate, slower lever from the visible radius.
	 * It changes mob AI and ticking, so it only moves after a sustained FPS
	 * deficit/surplus and only in singleplayer, where the integrated server
	 * reads the client option every tick.
	 */
	private static void tickSimulationDistance(Minecraft client, FPSMaxxConfig config, long now, int target) {
		if (!config.adaptiveSimulation || !config.forceSimulationDistance || !client.hasSingleplayerServer()) {
			return;
		}
		if (client.isPaused() || !client.isWindowActive()) {
			return;
		}

		int max = Math.max(
			FPSMaxxConstants.MIN_SIMULATION_DISTANCE,
			Math.min(config.simulationDistance, FPSMaxxConstants.maxSafeSimulationDistance())
		);
		int min = Math.max(
			FPSMaxxConstants.MIN_SIMULATION_DISTANCE,
			Math.min(config.minSimulationDistance, max)
		);

		if (requestedSimulationDistance <= 0) {
			requestedSimulationDistance = max;
			simulationDistance = client.options.simulationDistance().get();
			lastSimEval = now;
			simCooldownUntil = now + 6000L;
			return;
		}

		int current = client.options.simulationDistance().get();
		if (!applyingSimulation && current != simulationDistance) {
			if (current > max) {
				// Another screen, mod or vanilla pause restore raised the option
				// above the requested ceiling. Pin it back instead of silently
				// accepting a much heavier simulation distance.
				setSimulationDistance(client, max, "restore requested ceiling", target);
				simLowStreak = 0;
				simHighStreak = 0;
				return;
			}
			// A manual reduction is respected as the current value, but the
			// configured value stays the ceiling so the governor can climb back.
			simulationDistance = current;
			simLowStreak = 0;
			simHighStreak = 0;
			return;
		}

		if (now < simCooldownUntil || now - lastSimEval < SIM_EVAL_INTERVAL_MS) {
			return;
		}
		lastSimEval = now;

		int fps = governorFps(client);
		if (fps <= 0) {
			return;
		}

		if (simulationDistance > max) {
			setSimulationDistance(client, max, "clamp to requested ceiling", target);
			simulationDistance = max;
		}

		if (fps < target - 8) {
			simHighStreak = 0;
			simLowStreak++;
			if (simLowStreak >= 2 && simulationDistance > min) {
				int step = fps < target / 2 ? 2 : 1;
				int next = Math.max(min, simulationDistance - step);
				setSimulationDistance(client, next, "FPS below target", target);
				simCooldownUntil = now + SIM_COOLDOWN_MS;
				simLowStreak = 0;
			}
		} else if (fps > target + 12) {
			simLowStreak = 0;
			simHighStreak++;
			if (simHighStreak >= 3 && simulationDistance < max) {
				int next = Math.min(max, simulationDistance + 1);
				setSimulationDistance(client, next, "FPS above target", target);
				simCooldownUntil = now + SIM_COOLDOWN_MS;
				simHighStreak = 0;
			}
		} else {
			simLowStreak = 0;
			simHighStreak = 0;
		}
	}

	/**
	 * Entity and block-entity rendering is the second-largest lever after the
	 * visible radius. Shrink the configured cull distances after a sustained
	 * deficit and restore them when the frame rate recovers. The configured
	 * values remain the ceiling, so this never exceeds the player's settings.
	 */
	private static void tickAdaptiveCulling(
		Minecraft client,
		FPSMaxxConfig config,
		int fps,
		int target
	) {
		if (!config.adaptiveCulling) {
			cullScale = 1.0F;
			cullLowStreak = 0;
			cullHighStreak = 0;
			return;
		}

		float floor = config.freshSmoothCompatibility ? 0.75F : 0.5F;
		if (fps < target - 8) {
			cullHighStreak = 0;
			cullLowStreak++;
			if (cullLowStreak >= 2 && cullScale > floor) {
				cullScale = Math.max(floor, cullScale - 0.1F);
				cullLowStreak = 0;
				FPSMaxxBootstrap.LOGGER.debug(
					"Adaptive culling scale -> {} (FPS {}, target {})",
					cullScale,
					fps,
					target
				);
			}
		} else if (fps >= target - 2 && Math.max(client.getFps(), fps) > target + 10) {
			cullLowStreak = 0;
			cullHighStreak++;
			if (cullHighStreak >= 4 && cullScale < 1.0F) {
				cullScale = Math.min(1.0F, cullScale + 0.05F);
				cullHighStreak = 0;
			}
		} else {
			cullLowStreak = 0;
			cullHighStreak = 0;
		}
	}

	/**
	 * Dynamic resolution is the GPU-side counterpart to the distance governor.
	 * It steps the internal resolution down while the frame rate is short and
	 * back up when there is headroom. The cooldown stops it from chasing a
	 * single slow frame, and the floor keeps text readable.
	 */
	private static void tickDynamicResolution(
		Minecraft client,
		FPSMaxxConfig config,
		int fps,
		int target,
		long now
	) {
		if (!config.dynamicResolution || !FPSMaxxDynamicResolution.supported()) {
			resetResolution();
			return;
		}

		float floor = Math.max(0.5F, config.dynamicResolutionMinPercent / 100.0F);
		if (now < resolutionCooldownUntil) {
			return;
		}

		if (fps < target - 8) {
			resolutionHighStreak = 0;
			resolutionLowStreak++;
			if (resolutionLowStreak >= 2 && resolutionScale > floor) {
				// Drop faster when the frame rate is far below target; a 10%
				// step is too slow to rescue a 20 FPS scene.
				float step = fps < target / 2 ? 0.2F : 0.1F;
				resolutionScale = Math.max(floor, resolutionScale - step);
				resolutionLowStreak = 0;
				resolutionCooldownUntil = now + 3000L;
				FPSMaxxDynamicResolution.setScale(resolutionScale);
				FPSMaxxBootstrap.LOGGER.debug(
					"Dynamic resolution scale -> {} (FPS {}, target {})",
					resolutionScale,
					fps,
					target
				);
			}
		} else if (fps >= target - 2 && Math.max(client.getFps(), fps) > target + 10) {
			resolutionLowStreak = 0;
			resolutionHighStreak++;
			if (resolutionHighStreak >= 4 && resolutionScale < 1.0F) {
				resolutionScale = Math.min(1.0F, resolutionScale + 0.05F);
				resolutionHighStreak = 0;
				resolutionCooldownUntil = now + 5000L;
				FPSMaxxDynamicResolution.setScale(resolutionScale);
			}
		} else {
			resolutionLowStreak = 0;
			resolutionHighStreak = 0;
		}
	}

	private static void setSimulationDistance(Minecraft client, int distance, String reason, int target) {
		int previous = client.options.simulationDistance().get();
		if (previous == distance) {
			simulationDistance = distance;
			return;
		}

		applyingSimulation = true;
		try {
			client.options.simulationDistance().set(distance);
			client.options.save();
		} finally {
			applyingSimulation = false;
		}
		simulationDistance = distance;
		FPSMaxxBootstrap.LOGGER.info(
			"Adaptive simulation distance {} -> {} chunks ({}; 1% low {}, target {})",
			previous,
			distance,
			reason,
			governorFps(client),
			target
		);
	}

	/**
	 * Pins simulation distance to the configured value on world join.
	 * Simulation distance changes mob AI and ticking, so the adaptive governor
	 * only moves it after a sustained FPS deficit/surplus.
	 *
	 * @return the distance that was applied (or the current distance when
	 *         forcing is disabled)
	 */
	public static int applySimulationDistance(Minecraft client, FPSMaxxConfig config) {
		if (!config.forceSimulationDistance) {
			return client.options.simulationDistance().get();
		}

		int target = Math.min(config.simulationDistance, FPSMaxxConstants.maxSafeSimulationDistance());
		target = Math.max(FPSMaxxConstants.MIN_SIMULATION_DISTANCE, target);
		if (client.options.simulationDistance().get() != target) {
			client.options.simulationDistance().set(target);
			client.options.save();
			FPSMaxxBootstrap.LOGGER.info("Simulation distance set to {} chunks", target);
		}
		return target;
	}

	/**
	 * Re-reads the configured simulation distance and restarts the adaptive
	 * simulation cooldown. Used by commands and presets so a manual change does
	 * not get overwritten by a stale ceiling.
	 */
	public static void onSimulationConfigured(Minecraft client, FPSMaxxConfig config) {
		requestedSimulationDistance = config.simulationDistance;
		simulationDistance = applySimulationDistance(client, config);
		lastSimEval = Util.getMillis();
		simCooldownUntil = lastSimEval + 6000L;
		simLowStreak = 0;
		simHighStreak = 0;
	}

	private static int currentMaxVisible(Minecraft client) {
		int max = client.options.getEffectiveRenderDistance();
		max = Math.min(max, FPSMaxxConstants.MAX_RENDER_DISTANCE);
		return Math.max(2, max);
	}

	private static void applyRenderDistance(Minecraft client, int distance) {
		int clamped = Math.max(2, Math.min(distance, FPSMaxxConstants.MAX_RENDER_DISTANCE));
		if (client.options.renderDistance().get() != clamped) {
			client.options.renderDistance().set(clamped);
			client.options.save();
		}
	}

	/** Called by /fpsmaxx render so render-mode fallback grows back to the request. */
	public static void setMaxRenderDistance(int distance) {
		maxRenderDistance = Math.max(
			2,
			Math.min(distance, FPSMaxxConstants.maxSafeRenderDistance())
		);
	}

	public static String effectiveMode() {
		FPSMaxxConfig config = FPSMaxxConfig.get();
		String configured = config.adaptiveMode == null ? "auto" : config.adaptiveMode;
		if ("render".equalsIgnoreCase(configured)) {
			return "render";
		}
		if ("visible".equalsIgnoreCase(configured)) {
			return "visible";
		}
		if (FPSMaxxCompat.VULKANMOD && !FPSMaxxCompat.SODIUM) {
			return "render";
		}
		if (FPSMaxxCompat.SODIUM && !config.sodiumIntegration) {
			return "render";
		}
		return "visible";
	}

	public static boolean renderDistanceMode() {
		return "render".equals(effectiveMode());
	}

	/**
	 * VSync and the framerate limit are hard caps. With either one below the
	 * requested target, aiming at the requested value would make the governor
	 * shrink the world forever while the FPS counter never moves.
	 */
	public static int effectiveTargetFps(Minecraft client, FPSMaxxConfig config) {
		int target = config.targetFps;
		if (client.options.enableVsync().get()) {
			int refresh = (int) client.getWindow().getActiveVideoMode().getRefreshRate();
			if (refresh <= 0) {
				refresh = 60;
			}
			if (refresh < target) {
				target = refresh;
			}
		}

		int limit = client.options.framerateLimit().get();
		if (limit > 0 && limit < target) {
			target = limit;
		}
		return Math.max(30, target);
	}

	private static void invalidateSectionGraph() {
		Minecraft client = Minecraft.getInstance();
		if (client.levelRenderer != null && client.levelRenderer.sectionOcclusionGraph() != null) {
			client.levelRenderer.sectionOcclusionGraph().invalidate();
		}

		if (FPSMaxxCompat.SODIUM) {
			try {
				FPSMaxxSodiumCompat.invalidateTerrainGraph();
			} catch (Throwable throwable) {
				FPSMaxxCompat.reportSodiumError(throwable);
			}
		}
	}

	/**
	 * @return visible radius in chunks, or -1 when the governor is off or when
	 *         the render-distance fallback is in use.
	 */
	public static int visibleDistanceChunks() {
		if (!FPSMaxxConfig.get().adaptiveEnabled || renderDistanceMode()) {
			return -1;
		}
		return visibleDistance;
	}

	/** 1.0 = full particle budget, 0.5 = the low-end floor. */
	public static float particleScale() {
		return particleScale;
	}

	/** 1.0 = configured cull distances, 0.5 = the low-end floor. */
	public static float cullScale() {
		return cullScale;
	}

	/**
	 * Projected-size threshold in screen pixels. Adaptive culling makes the
	 * threshold more aggressive by dividing by the cull scale (0.5 gives a
	 * 2x threshold), rather than shrinking a block distance.
	 */
	public static double effectiveEntityCullPixels() {
		FPSMaxxConfig config = FPSMaxxConfig.get();
		if (config.entityCullScreenPixels <= 0.0D) {
			return 0.0D;
		}
		float scale = config.adaptiveCulling ? cullScale : 1.0F;
		return Math.min(64.0D, config.entityCullScreenPixels / Math.max(0.1F, scale));
	}

	public static int effectiveBlockEntityCullDistance() {
		FPSMaxxConfig config = FPSMaxxConfig.get();
		if (config.blockEntityCullDistance <= 0) {
			return 0;
		}
		float scale = config.adaptiveCulling ? cullScale : 1.0F;
		return Math.max(8, Math.round(config.blockEntityCullDistance * scale));
	}

	/**
	 * Section mesh rebuilds are bursty: a single frame can otherwise schedule
	 * hundreds of compiles and cause a visible stutter. When the FPS is already
	 * below target, halve the budget so the frame rate recovers faster.
	 */
	public static int sectionUpdateBudget() {
		FPSMaxxConfig config = FPSMaxxConfig.get();
		int budget = config.sectionUpdateBudget;
		if (budget <= 0) {
			return 0;
		}

		if (config.adaptiveCulling) {
			budget = Math.max(1, Math.round(budget * cullScale));
		}

		Minecraft client = Minecraft.getInstance();
		int fps = governorFps(client);
		if (client.level == null || client.player == null || fps <= 0) {
			return budget;
		}

		if (fps < effectiveTargetFps(client, config) - 10) {
			return Math.max(1, budget / 2);
		}
		return budget;
	}

	/**
	 * The governor reacts to the 1% low rather than the smoothed average. A
	 * good average with regular 100 ms spikes is what the player actually feels,
	 * and the average hides those spikes.
	 *
	 * @return 1% low FPS, or the vanilla smoothed FPS while the metric is warming
	 *         up or no world is loaded.
	 */
	public static int governorFps(Minecraft client) {
		int low = FPSMaxxMetrics.onePercentLowFps();
		return low > 0 ? low : client.getFps();
	}

	/**
	 * Fog must match the reduced visible radius or the world edge becomes visible.
	 */
	public static int fogDistanceChunks(int vanillaEffectiveDistance) {
		int visible = visibleDistanceChunks();
		return visible > 0 ? Math.min(vanillaEffectiveDistance, visible) : vanillaEffectiveDistance;
	}

	public static void onCullingToggled() {
		cullScale = 1.0F;
		cullLowStreak = 0;
		cullHighStreak = 0;
	}

	public static void onResolutionToggled() {
		resetResolution();
	}

	private static void resetResolution() {
		resolutionScale = 1.0F;
		resolutionLowStreak = 0;
		resolutionHighStreak = 0;
		resolutionCooldownUntil = 0L;
		FPSMaxxDynamicResolution.resetScale();
	}

	public static void onAdaptiveToggled() {
		Minecraft client = Minecraft.getInstance();
		FPSMaxxConfig config = FPSMaxxConfig.get();
		if ("render".equals(lastEffectiveMode) && maxRenderDistance > 0) {
			applyRenderDistance(client, maxRenderDistance);
		}

		// If the adaptive simulation lever was switched off (or the whole
		// governor was), put the requested simulation distance back.
		if (client.level != null
			&& client.hasSingleplayerServer()
			&& config.forceSimulationDistance
			&& (!config.adaptiveEnabled || !config.adaptiveSimulation)) {
			int target = Math.min(config.simulationDistance, FPSMaxxConstants.maxSafeSimulationDistance());
			target = Math.max(FPSMaxxConstants.MIN_SIMULATION_DISTANCE, target);
			if (client.options.simulationDistance().get() != target) {
				setSimulationDistance(
					client,
					target,
					"adaptive simulation disabled",
					effectiveTargetFps(client, config)
				);
			}
		}

		visibleDistance = -1;
		maxRenderDistance = -1;
		lastEffectiveMode = null;
		lastLevel = null;
		lastEval = 0L;
		rampCooldownUntil = 0L;
		settleUntil = 0L;
		goodStreak = 0;
		particleScale = 1.0F;
		cullScale = 1.0F;
		cullLowStreak = 0;
		cullHighStreak = 0;
		resetResolution();
		requestedSimulationDistance = -1;
		simulationDistance = -1;
		simLowStreak = 0;
		simHighStreak = 0;
		invalidateSectionGraph();
	}

	public static String statusLine(Minecraft client) {
		FPSMaxxConfig config = FPSMaxxConfig.get();
		int shown = config.adaptiveEnabled ? Math.max(visibleDistance, 0) : -1;
		String mode = effectiveMode();
		boolean renderMode = "render".equals(mode);
		String distanceText = renderMode
			? "render " + client.options.renderDistance().get() + " chunks"
			: "visible " + (shown > 0 ? shown + " chunks" : "vanilla");
		int target = effectiveTargetFps(client, config);
		String targetText = target == config.targetFps
			? target + " FPS"
			: target + " FPS (FPS/VSync cap; requested " + config.targetFps + ")";
		int sim = client.options.simulationDistance().get();
		String simText = config.forceSimulationDistance
			? "sim " + sim + "/" + config.simulationDistance + " chunks"
				+ (config.adaptiveSimulation && client.hasSingleplayerServer() ? " adaptive" : " pinned")
			: "sim " + sim + " chunks (manual)";
		String benchmark = FPSMaxxMetrics.benchmarkStatus();
		return "FPSMaxx: adaptive " + (config.adaptiveEnabled ? "ON" : "OFF")
			+ " | mode " + mode
			+ " | " + distanceText
			+ " | " + simText
			+ " | target " + targetText
			+ (config.dynamicResolution
				? " | res " + Math.round(FPSMaxxDynamicResolution.scale() * 100.0F) + "%"
					+ (FPSMaxxDynamicResolution.supported() ? "" : " (unavailable)")
				: "")
			+ (config.adaptiveCulling ? " | cull " + Math.round(cullScale * 100.0F) + "%" : "")
			+ " | current " + client.getFps() + " FPS"
			+ " | 1% low " + (FPSMaxxMetrics.onePercentLowFps() > 0
				? FPSMaxxMetrics.onePercentLowFps() + " FPS"
				: "--")
			+ (benchmark != null ? " | " + benchmark : "");
	}
}
