package honeydusk.visuals;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;

// how high running water stands at any point: over every block its surface is two triangles that meet along the diagonal
final class Slope {
    private static final int FRESH = 5;
    private static final Long2FloatOpenHashMap CORNERS = new Long2FloatOpenHashMap();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    // the corners of the piece of water last taken, row by row
    private static final int SIDE = 12;
    private static final float[] PIECE = new float[SIDE * SIDE];
    private static int pieceX, pieceY, pieceZ;
    private static long read;

    static {
        CORNERS.defaultReturnValue(Float.NaN);
    }

    private Slope() {}

    private static void refresh(ClientLevel level) {
        long now = level.getGameTime();
        if (now - read < FRESH && now >= read) return;
        CORNERS.clear();
        read = now;
    }

    // takes the water under a square, and says whether it lies level there
    static boolean take(ClientLevel level, double px, int y, double pz, float half) {
        refresh(level);
        pieceX = Mth.floor(px - half);
        pieceY = y;
        pieceZ = Mth.floor(pz - half);
        int wide = Math.min(SIDE, Mth.floor(px + half) - pieceX + 2), deep = Math.min(SIDE, Mth.floor(pz + half) - pieceZ + 2);
        boolean even = true;
        for (int z = 0; z < deep; z++) {
            for (int x = 0; x < wide; x++) {
                float height = corner(level, pieceX + x, y, pieceZ + z);
                PIECE[z * SIDE + x] = height;
                even &= Math.abs(height - PIECE[0]) < 0.001f;
            }
        }
        return even;
    }

    // the height at a point of the piece last taken
    static double taken(double px, double pz) {
        int x = Math.clamp(Mth.floor(px) - pieceX, 0, SIDE - 2), z = Math.clamp(Mth.floor(pz) - pieceZ, 0, SIDE - 2), at = z * SIDE + x;
        float across = (float) (px - pieceX - x), along = (float) (pz - pieceZ - z);
        return pieceY + between(PIECE[at], PIECE[at + SIDE], PIECE[at + 1], PIECE[at + SIDE + 1], across, along);
    }

    static double at(ClientLevel level, double px, int y, double pz) {
        refresh(level);
        int x = Mth.floor(px), z = Mth.floor(pz);
        float across = (float) (px - x), along = (float) (pz - z);
        return y + between(corner(level, x, y, z), corner(level, x, y, z + 1), corner(level, x + 1, y, z), corner(level, x + 1, y, z + 1), across, along);
    }

    private static float between(float first, float south, float east, float last, float across, float along) {
        return across <= along ? first + (south - first) * along + (last - south) * across : first + (east - first) * across + (last - east) * along;
    }

    private static float corner(ClientLevel level, int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        float known = CORNERS.get(key);
        if (!Float.isNaN(known)) return known;
        float sum = 0.0f, shares = 0.0f;
        for (int cell = 0; cell < 4; cell++) {
            int cx = x - (cell & 1), cz = z - (cell >> 1);
            var state = level.getBlockState(POS.set(cx, y, cz));
            var fluid = state.getFluidState();
            if (!fluid.is(FluidTags.WATER)) {
                if (!state.isSolid()) shares += 1.0f;
                continue;
            }
            // a falling column stands to the full height and lifts all that touches it
            float height = level.getFluidState(POS.set(cx, y + 1, cz)).is(FluidTags.WATER) ? 1.0f : fluid.getOwnHeight();
            if (height >= 1.0f) {
                sum = shares = 1.0f;
                break;
            }
            float share = height >= 0.8f ? 10.0f : 1.0f;
            sum += height * share;
            shares += share;
        }
        float height = shares == 0.0f ? 0.0f : sum / shares;
        CORNERS.put(key, height);
        return height;
    }
}
