package dev.rishit.fpsmaxx;

import java.lang.reflect.Method;

/**
 * Runtime audit of the mod's mixin hooks.
 *
 * <p>Mixin does not expose a stable per-injection status API. When an injection
 * is applied, however, Mixin adds a synthetic handler method to the target
 * class whose name contains the mixin method name (for accessors the generated
 * method keeps the accessor name). Scanning the target's declared methods is a
 * reliable, version-independent way to see whether each hook is present.</p>
 *
 * <p>This is especially useful for the many hooks that inherit
 * {@code defaultRequire: 0}: a failed optional hook would otherwise be silent
 * unless debug logging is enabled.</p>
 */
public final class FPSMaxxMixinAudit {
	private record Hook(
		String feature,
		String kind,
		String targetClass,
		String handler,
		boolean required,
		String requiredMod
	) {
	}

	private static final Hook[] HOOKS = {
		new Hook("64-chunk render slider", "@ModifyArg", "net.minecraft.client.Options", "fpsmaxx$widenRenderDistanceLimit", false, null),
		new Hook("32-chunk simulation slider", "@ModifyArg", "net.minecraft.client.Options", "fpsmaxx$widenSimulationDistanceLimit", false, null),
		new Hook("64-chunk integrated server view", "@ModifyArg", "net.minecraft.server.level.ChunkMap", "fpsmaxx$raiseServerViewDistanceClamp", false, null),
		new Hook("widened player ticket tracker", "@ModifyArg", "net.minecraft.server.level.DistanceManager", "fpsmaxx$capPlayerTicketTracker", false, null),
		new Hook("memory-safe broadcast view", "@ModifyVariable", "net.minecraft.server.players.PlayerList", "fpsmaxx$capBroadcastViewDistance", false, null),
		new Hook("memory-safe integrated view", "@ModifyArg", "net.minecraft.client.server.IntegratedServer", "fpsmaxx$capIntegratedViewDistance", false, null),
		new Hook("64-chunk task priority", "@ModifyVariable", "net.minecraft.server.level.ChunkTaskPriorityQueue", "fpsmaxx$clampSubmittedPriority", false, null),
		new Hook("64-chunk task resort priority", "@ModifyVariable", "net.minecraft.server.level.ChunkTaskPriorityQueue", "fpsmaxx$clampResortedPriority", false, null),
		new Hook("vanilla visible radius", "@Inject", "net.minecraft.client.renderer.SectionOcclusionGraph", "fpsmaxx$limitVisibleDistance", false, null),
		new Hook("vanilla fog cap", "@ModifyArg", "net.minecraft.client.renderer.GameRenderer", "fpsmaxx$fogMatchesVisibleDistance", false, null),
		new Hook("dynamic resolution begin", "@Inject", "net.minecraft.client.renderer.GameRenderer", "fpsmaxx$beginDynamicResolution", false, null),
		new Hook("dynamic resolution end", "@Inject", "net.minecraft.client.renderer.GameRenderer", "fpsmaxx$endDynamicResolution", false, null),
		new Hook("entity cull frame setup", "@Inject", "net.minecraft.client.renderer.extract.LevelExtractor", "fpsmaxx$beginEntityCull", false, null),
		new Hook("section update budget", "@Inject", "net.minecraft.client.renderer.extract.LevelExtractor", "fpsmaxx$budgetSectionUpdates", true, null),
		new Hook("projected-screen entity cull", "@Inject", "net.minecraft.client.renderer.extract.LevelExtractor", "fpsmaxx$cullEntities", false, null),
		new Hook("block-entity distance cull", "@Inject", "net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher", "fpsmaxx$cullDistantBlockEntities", false, null),
		new Hook("particle distance/cap", "@Inject", "net.minecraft.client.particle.ParticleEngine", "fpsmaxx$limitParticles", false, null),
		new Hook("far particle removal", "@Inject", "net.minecraft.client.particle.ParticleGroup", "fpsmaxx$removeFarParticle", true, null),
		new Hook("frame-time sampler", "@Inject", "net.minecraft.client.Minecraft", "fpsmaxx$recordFrame", true, null),
		new Hook("hidden FpsMaxx preset slider", "@Inject", "net.minecraft.client.gui.components.OptionsList", "fpsmaxx$replaceGraphicsPreset", false, null),
		new Hook("main render target accessor", "@Accessor", "net.minecraft.client.renderer.GameRenderer", "fpsmaxx$getMainRenderTarget", false, null),
		new Hook("main render target setter", "@Accessor", "net.minecraft.client.renderer.GameRenderer", "fpsmaxx$setMainRenderTarget", false, null),
		new Hook("sky render target accessor", "@Accessor", "net.minecraft.client.renderer.SkyRenderer", "fpsmaxx$getRenderTarget", false, null),
		new Hook("sky render target setter", "@Accessor", "net.minecraft.client.renderer.SkyRenderer", "fpsmaxx$setRenderTarget", false, null),
		new Hook("Sodium visible radius", "@Inject", "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", "fpsmaxx$capSodiumVisibleDistance", false, "sodium"),
		new Hook("Sodium fog cap", "@ModifyVariable", "net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer", "fpsmaxx$capSodiumFog", false, "sodium")
	};

	private FPSMaxxMixinAudit() {
	}

	public static void log() {
		FPSMaxxBootstrap.LOGGER.info(
			"FPSMaxx mixin audit: checking {} hooks (require=1 and require=0)",
			HOOKS.length
		);
		if (dev.rishit.fpsmaxx.mixin.FPSMaxxMixinPlugin.isMeasurementOnly()) {
			FPSMaxxBootstrap.LOGGER.info(
				"FPSMaxx mixin audit: MEASUREMENT-ONLY MODE - optimization hooks are disabled; "
					+ "only the frame-time sampler is expected to be applied"
			);
		}

		for (Hook hook : HOOKS) {
			if (hook.requiredMod() != null && !FPSMaxxPlatform.isModLoaded(hook.requiredMod())) {
				FPSMaxxBootstrap.LOGGER.info(
					"FPSMaxx hook [{}] {} :: {} -> {} (skipped: {} not installed)",
					hook.required() ? "REQUIRED" : "optional",
					hook.feature(),
					hook.kind(),
					hook.targetClass(),
					hook.requiredMod()
				);
				continue;
			}

			String status;
			try {
				Class<?> target = Class.forName(
					hook.targetClass(),
					false,
					FPSMaxxMixinAudit.class.getClassLoader()
				);
				boolean applied = false;
				for (Method method : target.getDeclaredMethods()) {
					if (method.getName().contains(hook.handler())) {
						applied = true;
						break;
					}
				}
				status = applied ? "applied" : "MISSING";
			} catch (ClassNotFoundException exception) {
				status = "target missing";
			} catch (Throwable throwable) {
				status = "error " + throwable.getClass().getSimpleName();
			}

			FPSMaxxBootstrap.LOGGER.info(
				"FPSMaxx hook [{}] {} :: {} -> {} ({})",
				hook.required() ? "REQUIRED" : "optional",
				hook.feature(),
				hook.kind(),
				hook.targetClass(),
				status
			);
		}
	}
}
