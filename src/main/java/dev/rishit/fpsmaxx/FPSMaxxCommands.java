package dev.rishit.fpsmaxx;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.rishit.fpsmaxx.compat.FPSMaxxCompat;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * In-game tuning without editing the JSON file by hand.
 * Everything is client-side, so these commands never reach the server.
 */
public final class FPSMaxxCommands {
	private FPSMaxxCommands() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
			ClientCommands.literal("fpsmaxx")
				.executes(ctx -> {
					sendStatus(ctx.getSource());
					return 1;
				})
				.then(ClientCommands.literal("status").executes(ctx -> {
					sendStatus(ctx.getSource());
					return 1;
				}))
				.then(ClientCommands.literal("preset").executes(ctx -> {
					Minecraft client = ctx.getSource().getClient();
					client.setScreenAndShow(new FPSMaxxPresetScreen(null));
					return 1;
				}))
				.then(ClientCommands.literal("adaptive")
					.then(ClientCommands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.adaptiveEnabled = BoolArgumentType.getBool(ctx, "enabled");
						config.save();
						FPSMaxxGovernor.onAdaptiveToggled();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx adaptive mode " + (config.adaptiveEnabled ? "enabled" : "disabled")
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("target")
					.then(ClientCommands.argument("fps", IntegerArgumentType.integer(30, 1000)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.targetFps = IntegerArgumentType.getInteger(ctx, "fps");
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx target set to " + config.targetFps + " FPS"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("min")
					.then(ClientCommands.argument("chunks", IntegerArgumentType.integer(2, FPSMaxxConstants.MAX_RENDER_DISTANCE)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.minVisibleDistance = IntegerArgumentType.getInteger(ctx, "chunks");
						config.sanitize();
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx minimum visible distance set to " + config.minVisibleDistance + " chunks"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("render")
					.then(ClientCommands.argument("chunks", IntegerArgumentType.integer(2, FPSMaxxConstants.MAX_RENDER_DISTANCE)).executes(ctx -> {
						Minecraft client = ctx.getSource().getClient();
						int chunks = IntegerArgumentType.getInteger(ctx, "chunks");
						client.options.renderDistance().set(chunks);
						client.options.save();
						FPSMaxxGovernor.setMaxRenderDistance(chunks);
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx render distance requested: " + chunks + " chunks (effective "
								+ client.options.getEffectiveRenderDistance() + ")"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("mode")
					.then(ClientCommands.literal("auto").executes(ctx -> setMode(ctx.getSource(), "auto")))
					.then(ClientCommands.literal("visible").executes(ctx -> setMode(ctx.getSource(), "visible")))
					.then(ClientCommands.literal("render").executes(ctx -> setMode(ctx.getSource(), "render"))))
				.then(ClientCommands.literal("simulation")
					.then(ClientCommands.argument(
						"chunks",
						IntegerArgumentType.integer(
							FPSMaxxConstants.MIN_SIMULATION_DISTANCE,
							FPSMaxxConstants.MAX_SIMULATION_DISTANCE
						)
					).executes(ctx -> {
						Minecraft client = ctx.getSource().getClient();
						FPSMaxxConfig config = FPSMaxxConfig.get();
						int requested = IntegerArgumentType.getInteger(ctx, "chunks");
						config.simulationDistance = requested;
						config.forceSimulationDistance = true;
						config.sanitize();
						config.save();
						FPSMaxxGovernor.onSimulationConfigured(client, config);
						client.options.save();
						int applied = client.options.simulationDistance().get();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx simulation distance requested: " + requested
								+ " chunks (effective " + applied
								+ ", memory-safe max " + FPSMaxxConstants.maxSafeSimulationDistance() + ")"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("simulationadaptive")
					.then(ClientCommands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
						Minecraft client = ctx.getSource().getClient();
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.adaptiveSimulation = BoolArgumentType.getBool(ctx, "enabled");
						config.save();
						FPSMaxxGovernor.onSimulationConfigured(client, config);
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx adaptive simulation " + (config.adaptiveSimulation ? "enabled" : "disabled")
								+ " (floor " + config.minSimulationDistance
								+ ", request " + config.simulationDistance + ")"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("minsimulation")
					.then(ClientCommands.argument(
						"chunks",
						IntegerArgumentType.integer(
							FPSMaxxConstants.MIN_SIMULATION_DISTANCE,
							FPSMaxxConstants.MAX_SIMULATION_DISTANCE
						)
					).executes(ctx -> {
						Minecraft client = ctx.getSource().getClient();
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.minSimulationDistance = IntegerArgumentType.getInteger(ctx, "chunks");
						config.sanitize();
						config.save();
						FPSMaxxGovernor.onSimulationConfigured(client, config);
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx adaptive simulation floor set to "
								+ config.minSimulationDistance + " chunks"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("benchmark")
					.executes(ctx -> {
						FPSMaxxMetrics.startBenchmark(ctx.getSource().getClient(), 15);
						return 1;
					})
					.then(ClientCommands.literal("stop").executes(ctx -> {
						FPSMaxxMetrics.stopBenchmark(ctx.getSource().getClient());
						return 1;
					}))
					.then(ClientCommands.argument("seconds", IntegerArgumentType.integer(5, 120)).executes(ctx -> {
						FPSMaxxMetrics.startBenchmark(
							ctx.getSource().getClient(),
							IntegerArgumentType.getInteger(ctx, "seconds")
						);
						return 1;
					})))
				.then(ClientCommands.literal("hardware").executes(ctx -> {
					for (String line : FPSMaxxStatus.hardwareLines(ctx.getSource().getClient())) {
						ctx.getSource().sendFeedback(Component.literal(line).withStyle(ChatFormatting.GRAY));
					}
					return 1;
				}))
				.then(ClientCommands.literal("entitypixels")
					.then(ClientCommands.argument("pixels", DoubleArgumentType.doubleArg(0.0D, 64.0D)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.entityCullScreenPixels = DoubleArgumentType.getDouble(ctx, "pixels");
						config.sanitize();
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx entity cull threshold set to "
								+ String.format(Locale.ROOT, "%.1f", config.entityCullScreenPixels)
								+ " px (0 = off)"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("entityhysteresis")
					.then(ClientCommands.argument("percent", DoubleArgumentType.doubleArg(0.0D, 100.0D)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.entityCullHysteresis = DoubleArgumentType.getDouble(ctx, "percent") / 100.0D;
						config.sanitize();
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx entity cull hysteresis set to "
								+ Math.round(config.entityCullHysteresis * 100.0D) + "%"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("entity").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						"Entity culling is screen-size based now. Use /fpsmaxx entitypixels <0-64> "
							+ "(default 2.5 px) or /fpsmaxx entityhysteresis <0-100>."
					).withStyle(ChatFormatting.YELLOW));
					return 1;
				}))
				.then(ClientCommands.literal("blockentity")
					.then(ClientCommands.argument("blocks", IntegerArgumentType.integer(0, 512)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.blockEntityCullDistance = IntegerArgumentType.getInteger(ctx, "blocks");
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx block entity cull distance set to " + config.blockEntityCullDistance + " blocks (0 = off)"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("particles")
					.then(ClientCommands.argument("blocks", IntegerArgumentType.integer(0, 512)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.particleCullDistance = IntegerArgumentType.getInteger(ctx, "blocks");
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx particle cull distance set to " + config.particleCullDistance + " blocks (0 = off)"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("maxparticles")
					.then(ClientCommands.argument("count", IntegerArgumentType.integer(0, 20000)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.maxParticles = IntegerArgumentType.getInteger(ctx, "count");
						config.sanitize();
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx particle cap set to " + config.maxParticles + " (0 = vanilla limits only)"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("lowend").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						FPSMaxxPresets.applyLowEnd(ctx.getSource().getClient())
					).withStyle(ChatFormatting.GREEN));
					return 1;
				}))
				.then(ClientCommands.literal("potato").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						FPSMaxxPresets.applyPotato(ctx.getSource().getClient())
					).withStyle(ChatFormatting.GREEN));
					return 1;
				}))
				.then(ClientCommands.literal("performance").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						FPSMaxxPresets.applyPerformance(ctx.getSource().getClient())
					).withStyle(ChatFormatting.GREEN));
					return 1;
				}))
				.then(ClientCommands.literal("freshsmooth").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						FPSMaxxPresets.applyFreshSmooth(ctx.getSource().getClient(), null)
					).withStyle(ChatFormatting.GREEN));
					return 1;
				}))
				.then(ClientCommands.literal("aggressive").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						FPSMaxxPresets.applyAggressiveLowEnd(ctx.getSource().getClient())
					).withStyle(ChatFormatting.GREEN));
					return 1;
				}))
				.then(ClientCommands.literal("visual")
					.then(ClientCommands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.freshSmoothCompatibility = BoolArgumentType.getBool(ctx, "enabled");
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx Fresh & Smooth compatibility "
								+ (config.freshSmoothCompatibility ? "enabled" : "disabled")
								+ " (detected: " + (FPSMaxxCompat.FRESH_AND_SMOOTH ? "yes" : "no") + ")"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("adaptiveculling")
					.then(ClientCommands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.adaptiveCulling = BoolArgumentType.getBool(ctx, "enabled");
						config.save();
						FPSMaxxGovernor.onCullingToggled();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx adaptive culling " + (config.adaptiveCulling ? "enabled" : "disabled")
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("dynamicresolution")
					.then(ClientCommands.argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.dynamicResolution = BoolArgumentType.getBool(ctx, "enabled");
						config.save();
						FPSMaxxGovernor.onResolutionToggled();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx dynamic resolution " + (config.dynamicResolution ? "enabled" : "disabled")
								+ (config.dynamicResolution && !FPSMaxxDynamicResolution.supported()
									? " (unavailable with the current renderer/shader setup)"
									: "")
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("resolution")
					.then(ClientCommands.argument("percent", IntegerArgumentType.integer(50, 100)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.dynamicResolutionMinPercent = IntegerArgumentType.getInteger(ctx, "percent");
						config.dynamicResolution = true;
						config.sanitize();
						config.save();
						FPSMaxxGovernor.onResolutionToggled();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx dynamic resolution floor set to "
								+ config.dynamicResolutionMinPercent + "% and enabled"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("sectionbudget")
					.then(ClientCommands.argument("sections", IntegerArgumentType.integer(0, 512)).executes(ctx -> {
						FPSMaxxConfig config = FPSMaxxConfig.get();
						config.sectionUpdateBudget = IntegerArgumentType.getInteger(ctx, "sections");
						config.save();
						ctx.getSource().sendFeedback(Component.literal(
							"FPSMaxx section update budget set to " + config.sectionUpdateBudget
								+ " per frame (0 = vanilla/unlimited)"
						).withStyle(ChatFormatting.GREEN));
						return 1;
					})))
				.then(ClientCommands.literal("balanced").executes(ctx -> {
					ctx.getSource().sendFeedback(Component.literal(
						FPSMaxxPresets.applyBalanced(ctx.getSource().getClient())
					).withStyle(ChatFormatting.GREEN));
					return 1;
				}))
				.then(ClientCommands.literal("reload").executes(ctx -> {
					FPSMaxxConfig.load();
					FPSMaxxGovernor.onAdaptiveToggled();
					FPSMaxxGovernor.onResolutionToggled();
					FPSMaxxGovernor.onSimulationConfigured(ctx.getSource().getClient(), FPSMaxxConfig.get());
					ctx.getSource().sendFeedback(Component.literal("FPSMaxx config reloaded").withStyle(ChatFormatting.GREEN));
					return 1;
				}))
		));
	}

	private static int setMode(
		net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,
		String mode
	) {
		FPSMaxxConfig config = FPSMaxxConfig.get();
		config.adaptiveMode = mode;
		config.save();
		FPSMaxxGovernor.onAdaptiveToggled();
		source.sendFeedback(Component.literal(
			"FPSMaxx adaptive mode set to " + mode
				+ " (effective " + FPSMaxxGovernor.effectiveMode() + ")"
		).withStyle(ChatFormatting.GREEN));
		return 1;
	}

	private static void sendStatus(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
		List<String> lines = FPSMaxxStatus.lines(source.getClient());
		for (int i = 0; i < lines.size(); i++) {
			source.sendFeedback(Component.literal(lines.get(i)).withStyle(
				i == 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY
			));
		}
	}
}
