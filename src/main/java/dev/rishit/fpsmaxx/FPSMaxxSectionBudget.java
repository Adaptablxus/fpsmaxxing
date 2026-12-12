package dev.rishit.fpsmaxx;

import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.state.level.SectionUpdateRenderState;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

/**
 * Bounded top-k selection for dirty chunk-section updates.
 *
 * <p>The vanilla extractor hands the renderer a list of every dirty section for
 * the frame. On a large view distance a single block change can dirty hundreds
 * of sections at once. Sorting the whole list allocates a comparator and a
 * sub-list view every frame, so this class uses a reusable max-heap of size
 * {@code budget}: it keeps the nearest k sections and re-marks the rest dirty.</p>
 *
 * <p>All scratch arrays are static and grow only when the section list or the
 * budget grows. After warm-up, a frame with a full list does not allocate.</p>
 */
public final class FPSMaxxSectionBudget {
	private static double[] distances = new double[0];
	private static int[] heap = new int[0];
	private static double[] heapKeys = new double[0];
	private static byte[] selected = new byte[0];
	private static double[] selectedKeys = new double[0];
	private static boolean loggedFirstApply;

	private FPSMaxxSectionBudget() {
	}

	public static void apply(
		List<SectionUpdateRenderState> states,
		SectionUpdateTracker tracker,
		Vec3 cameraPos,
		int budget
	) {
		int size = states.size();
		if (budget <= 0 || size <= budget) {
			return;
		}

		ensureCapacity(size, budget);

		for (int i = 0; i < size; i++) {
			distances[i] = distanceSq(states.get(i).sectionNode(), cameraPos);
		}

		// Max-heap of the k smallest distances. The root is the farthest
		// section currently kept, so a closer candidate can replace it in
		// O(log k) without sorting the full list.
		int heapSize = 0;
		for (int i = 0; i < size; i++) {
			double distance = distances[i];
			if (heapSize < budget) {
				heap[heapSize] = i;
				heapKeys[heapSize] = distance;
				siftUp(heapSize);
				heapSize++;
			} else if (distance < heapKeys[0]) {
				heap[0] = i;
				heapKeys[0] = distance;
				siftDown(0, heapSize);
			}
		}

		Arrays.fill(selected, 0, size, (byte) 0);
		for (int i = 0; i < heapSize; i++) {
			selected[heap[i]] = 1;
		}

		int write = 0;
		for (int i = 0; i < size; i++) {
			SectionUpdateRenderState state = states.get(i);
			if (selected[i] == 0) {
				markDirty(state, tracker);
			} else {
				states.set(write, state);
				selectedKeys[write] = distances[i];
				write++;
			}
		}

		// Remove the tail without allocating a sub-list view. Removing the
		// last element is O(1) for ArrayList.
		while (states.size() > write) {
			states.remove(states.size() - 1);
		}

		if (!loggedFirstApply) {
			loggedFirstApply = true;
			FPSMaxxBootstrap.LOGGER.info(
				"Section budget active: {} dirty states, kept {} nearest (budget {}); "
					+ "renderer integration determines whether this list is consumed",
				size,
				write,
				budget
			);
		}

		// Restore nearest-first order for the renderer. k is bounded by the
		// configured budget, so insertion sort is cheap and allocation-free.
		for (int i = 1; i < write; i++) {
			double key = selectedKeys[i];
			SectionUpdateRenderState value = states.get(i);
			int j = i - 1;
			while (j >= 0 && selectedKeys[j] > key) {
				selectedKeys[j + 1] = selectedKeys[j];
				states.set(j + 1, states.get(j));
				j--;
			}
			selectedKeys[j + 1] = key;
			states.set(j + 1, value);
		}
	}

	private static void ensureCapacity(int size, int budget) {
		if (distances.length < size) {
			int capacity = Math.max(size, Math.max(64, distances.length * 2));
			distances = new double[capacity];
			selected = new byte[capacity];
			selectedKeys = new double[capacity];
		}
		if (heap.length < budget) {
			int capacity = Math.max(budget, Math.max(32, heap.length * 2));
			heap = new int[capacity];
			heapKeys = new double[capacity];
		}
	}

	private static void markDirty(SectionUpdateRenderState state, SectionUpdateTracker tracker) {
		long node = state.sectionNode();
		tracker.setDirty(
			SectionPos.x(node),
			SectionPos.y(node),
			SectionPos.z(node),
			state.playerChanged()
		);
	}

	private static double distanceSq(long node, Vec3 cameraPos) {
		double dx = SectionPos.x(node) * 16.0D + 8.0D - cameraPos.x;
		double dy = SectionPos.y(node) * 16.0D + 8.0D - cameraPos.y;
		double dz = SectionPos.z(node) * 16.0D + 8.0D - cameraPos.z;
		return dx * dx + dy * dy + dz * dz;
	}

	private static void siftUp(int index) {
		int item = heap[index];
		double key = heapKeys[index];
		while (index > 0) {
			int parent = (index - 1) >>> 1;
			if (heapKeys[parent] >= key) {
				break;
			}
			heap[index] = heap[parent];
			heapKeys[index] = heapKeys[parent];
			index = parent;
		}
		heap[index] = item;
		heapKeys[index] = key;
	}

	private static void siftDown(int index, int size) {
		int item = heap[index];
		double key = heapKeys[index];
		int half = size >>> 1;
		while (index < half) {
			int child = (index << 1) + 1;
			int right = child + 1;
			if (right < size && heapKeys[right] > heapKeys[child]) {
				child = right;
			}
			if (heapKeys[child] <= key) {
				break;
			}
			heap[index] = heap[child];
			heapKeys[index] = heapKeys[child];
			index = child;
		}
		heap[index] = item;
		heapKeys[index] = key;
	}
}
