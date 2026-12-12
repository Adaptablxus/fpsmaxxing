package dev.rishit.fpsmaxx.mixin;

import dev.rishit.fpsmaxx.FPSMaxxEntityCulling;
import dev.rishit.fpsmaxx.FPSMaxxGovernor;
import dev.rishit.fpsmaxx.FPSMaxxSectionBudget;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The extractor is where entities and dirty chunk sections are turned into
 * render state. Entity culling uses projected screen size, and section updates
 * are capped with a bounded top-k selection. Both are rendering-only.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@Shadow
	private SectionUpdateTracker sectionUpdateTracker;

	@Shadow
	private LevelRenderState levelRenderState;

	@Inject(method = "extract", at = @At("HEAD"))
	private void fpsmaxx$beginEntityCull(
		DeltaTracker deltaTracker,
		Camera camera,
		float partialTick,
		CallbackInfo ci
	) {
		FPSMaxxEntityCulling.beginFrame(camera, Minecraft.getInstance().getWindow().getHeight());
	}

	@Inject(method = "extract", at = @At("TAIL"), require = 1)
	private void fpsmaxx$budgetSectionUpdates(
		DeltaTracker deltaTracker,
		Camera camera,
		float partialTick,
		CallbackInfo ci
	) {
		int budget = FPSMaxxGovernor.sectionUpdateBudget();
		if (budget <= 0 || this.sectionUpdateTracker == null || this.levelRenderState == null) {
			return;
		}

		FPSMaxxSectionBudget.apply(
			this.levelRenderState.sectionUpdateRenderStates,
			this.sectionUpdateTracker,
			camera.position(),
			budget
		);
	}

	@Inject(method = "isEntityVisible", at = @At("RETURN"), cancellable = true)
	private void fpsmaxx$cullEntities(
		Entity entity,
		Frustum frustum,
		double camX,
		double camY,
		double camZ,
		float partialTick,
		long entityId,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!cir.getReturnValue()) {
			return;
		}

		if (FPSMaxxEntityCulling.shouldCull(entity, entityId, camX, camY, camZ)) {
			cir.setReturnValue(false);
		}
	}
}
