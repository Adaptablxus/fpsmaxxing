package dev.rishit.fpsmaxx.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Diagnostic switch for controlled comparisons.
 *
 * <p>When {@code -Dfpsmaxx.measurementOnly=true} (or the
 * {@code FPSMAXX_MEASUREMENT_ONLY=1} environment variable) is set, every
 * optimization mixin is skipped and only the frame-time sampler is applied.
 * The client still starts, Sodium still renders, and {@code /fpsmaxx benchmark}
 * still records results, but no gameplay/render behaviour is changed by
 * FPSMaxx. This makes an "optimizations disabled" baseline possible without a
 * second build.</p>
 */
public final class FPSMaxxMixinPlugin implements IMixinConfigPlugin {
	private static final boolean MEASUREMENT_ONLY = resolveMeasurementOnly();

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		if (!MEASUREMENT_ONLY) {
			return true;
		}
		return mixinClassName.endsWith(".MinecraftMixin");
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(
		String targetClassName,
		ClassNode targetClass,
		String mixinClassName,
		IMixinInfo mixinInfo
	) {
	}

	@Override
	public void postApply(
		String targetClassName,
		ClassNode targetClass,
		String mixinClassName,
		IMixinInfo mixinInfo
	) {
	}

	public static boolean isMeasurementOnly() {
		return MEASUREMENT_ONLY;
	}

	private static boolean resolveMeasurementOnly() {
		if (Boolean.getBoolean("fpsmaxx.measurementOnly")) {
			return true;
		}
		String environment = System.getenv("FPSMAXX_MEASUREMENT_ONLY");
		return environment != null && !environment.isBlank()
			&& !"0".equals(environment)
			&& !"false".equalsIgnoreCase(environment);
	}
}
