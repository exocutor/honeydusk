package honeydusk.packs.iris.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The draws behind the command lists the game has written in this frame.
 */
public final class LandDraws {
	private static final Map<GpuBufferSlice, List<IndexedDraw>> LISTS = new HashMap<>();

	private LandDraws() {
	}

	public static void written(List<List<IndexedDraw>> draws, GpuBufferSlice[] slices) {
		for (int i = 0; i < slices.length; i++) {
			LISTS.put(slices[i], draws.get(i));
		}
	}

	static List<IndexedDraw> of(GpuBufferSlice slice, int count) {
		var draws = LISTS.get(slice);
		return draws != null && draws.size() == count ? draws : null;
	}

	public static void clear() {
		LISTS.clear();
	}
}
