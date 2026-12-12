package dev.rishit.fpsmaxx;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Projected-screen-size entity culling.
 *
 * <p>A fixed block radius is a poor proxy for whether an entity matters: a
 * chicken at 40 blocks can be smaller than a pixel while a boss at 80 blocks is
 * still large. This class computes the entity's angular size from its bounding
 * sphere and compares it with a configurable pixel threshold.</p>
 *
 * <p>The state map only exists for hysteresis: once an entity is culled it must
 * grow past {@code threshold * (1 + hysteresis)} before it is shown again. That
 * stops entities at the edge of the threshold from flickering every frame.</p>
 */
public final class FPSMaxxEntityCulling {
	private static final int MAX_TRACKED = 16_384;
	private static final double MIN_RADIUS = 1.0E-6D;

	private static final Long2ByteOpenHashMap CULLED = new Long2ByteOpenHashMap();
	private static ClientLevel lastLevel;
	private static double fovRadians = Math.toRadians(70.0D);
	private static int screenHeight = 480;
	private static boolean frameReady;

	private FPSMaxxEntityCulling() {
	}

	/**
	 * Called once at the head of {@code LevelExtractor.extract}. The camera FOV
	 * and window height are frame-wide values, so they are read once instead of
	 * once per entity.
	 */
	public static void beginFrame(Camera camera, int windowHeight) {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		if (level != lastLevel) {
			lastLevel = level;
			CULLED.clear();
		}

		float fov = camera == null ? 0.0F : camera.getFov();
		if (!Float.isFinite(fov) || fov <= 1.0F) {
			fov = client.options.fov().get();
		}
		if (!Float.isFinite(fov) || fov <= 1.0F) {
			fov = 70.0F;
		}

		fovRadians = Math.toRadians(fov);
		screenHeight = Math.max(1, windowHeight);
		frameReady = true;
	}

	public static void reset() {
		CULLED.clear();
		lastLevel = null;
		frameReady = false;
	}

	/**
	 * @return true when the entity should be skipped for this frame.
	 */
	public static boolean shouldCull(
		Entity entity,
		long entityId,
		double camX,
		double camY,
		double camZ
	) {
		if (!frameReady || entity == null) {
			return false;
		}

		Minecraft client = Minecraft.getInstance();
		if (entity == client.getCameraEntity()
			|| entity instanceof Player
			|| entity.isPassenger()
			|| entity.isVehicle()
			|| entity.hasControllingPassenger()
			|| entity.isCurrentlyGlowing()) {
			CULLED.remove(entityId);
			return false;
		}

		if (entity instanceof Leashable leashable && leashable.isLeashed()) {
			CULLED.remove(entityId);
			return false;
		}

		double threshold = FPSMaxxGovernor.effectiveEntityCullPixels();
		if (threshold <= 0.0D) {
			if (!CULLED.isEmpty()) {
				CULLED.clear();
			}
			return false;
		}

		double pixels = projectedPixels(entity, camX, camY, camZ);
		double hysteresis = Math.max(0.0D, FPSMaxxConfig.get().entityCullHysteresis);
		double restoreThreshold = threshold * (1.0D + hysteresis);

		if (CULLED.get(entityId) != 0) {
			if (pixels <= restoreThreshold) {
				return true;
			}
			CULLED.remove(entityId);
			return false;
		}

		if (pixels < threshold) {
			if (CULLED.size() >= MAX_TRACKED) {
				CULLED.clear();
			}
			CULLED.put(entityId, (byte) 1);
			return true;
		}
		return false;
	}

	private static double projectedPixels(Entity entity, double camX, double camY, double camZ) {
		AABB box = entity.getBoundingBox();
		double sizeX = box.getXsize();
		double sizeY = box.getYsize();
		double sizeZ = box.getZsize();
		double radius = 0.5D * Math.sqrt(sizeX * sizeX + sizeY * sizeY + sizeZ * sizeZ);
		if (radius <= MIN_RADIUS) {
			return 0.0D;
		}

		double centerX = (box.minX + box.maxX) * 0.5D;
		double centerY = (box.minY + box.maxY) * 0.5D;
		double centerZ = (box.minZ + box.maxZ) * 0.5D;
		double dx = centerX - camX;
		double dy = centerY - camY;
		double dz = centerZ - camZ;
		double distanceSq = dx * dx + dy * dy + dz * dz;
		if (distanceSq <= radius * radius) {
			return Double.POSITIVE_INFINITY;
		}

		double distance = Math.sqrt(distanceSq);
		double angularSize = 2.0D * Math.atan2(radius, distance);
		return angularSize / fovRadians * screenHeight;
	}
}
