package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

public final class LightSpots {
    private static final int SLOTS = 1 << 13;
    private static final int FULL_SKY = 15 << 20;
    private static final long[] PLACES = new long[SLOTS];
    private static final int[] COORDS = new int[SLOTS];
    private static final int[] STAMPS = new int[SLOTS];
    // counts the moments at which blocks or light may have changed
    private static int stamp = 1;

    private LightSpots() {}

    public static void changed() { stamp++; }

    public static int stamp() { return stamp; }

    public static int at(ClientLevel level, double x, double y, double z) {
        int blockX = Mth.floor(x), blockY = Mth.floor(y), blockZ = Mth.floor(z);
        if (!RenderSystem.isOnRenderThread()) return read(level, new BlockPos(blockX, blockY, blockZ));
        long place = BlockPos.asLong(blockX, blockY, blockZ);
        int slot = (blockX * 31 + blockZ) * 31 + blockY & SLOTS - 1;
        if (STAMPS[slot] == stamp && PLACES[slot] == place) return COORDS[slot];
        int coords = read(level, new BlockPos(blockX, blockY, blockZ));
        PLACES[slot] = place;
        COORDS[slot] = coords;
        STAMPS[slot] = stamp;
        return coords;
    }

    private static int read(ClientLevel level, BlockPos place) {
        return level.hasChunkAt(place) ? LightCoordsUtil.getLightCoords(level, place) : FULL_SKY;
    }
}
