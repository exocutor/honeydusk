package honeydusk.render;

import java.util.Arrays;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;

// the solid blocks of a section as a few flat rectangles one block thick, nothing behind them can be seen.
// they are found with the mesh and live as long as it does, so they never stand for blocks that are not drawn
public final class Slabs {
    public interface Access {
        int[] honeydusk$slabs();

        void honeydusk$slabs(int[] slabs);
    }

    // blocks copied for a mesh, with the count of changes up to then
    public interface Taken { int honeydusk$taken(); }

    // counts the changes of blocks, on the game's thread
    private static volatile int changes;

    // a section and the blocks right about it: a rectangle reaches one block into its neighbours, so that two of them overlap
    private static final int WIDE = 18, LAYERS = 16;
    // a rectangle narrower than this hides next to nothing
    private static final int NARROW = 3;
    // layers taken of each axis, and the least number of blocks a further one has to add
    private static final int TAKEN = 3, WORTH = 32;
    private static final int[] NONE = new int[0];
    // the bits of a row that lie in the section itself
    private static final int INNER = 0x1FFFE;
    private static final ThreadLocal<int[]> SOLID = ThreadLocal.withInitial(() -> new int[WIDE * WIDE]);

    private Slabs() {}

    static int changed() { return ++changes; }

    public static int now() { return changes; }

    // whether rectangles were found after a section's last change. until then one could reach over a block of its neighbour that is gone
    static boolean hold(int[] slabs, int changed) { return slabs.length > 1 && slabs[0] - changed >= 0; }

    // a rectangle of an axis' layer. its sides are the two axes that follow, counted from one block before the section
    static int pack(int axis, int layer, int lowB, int highB, int lowC, int highC) {
        return axis | layer << 2 | lowB << 6 | highB << 11 | lowC << 16 | highC << 21;
    }

    static int axis(int slab) { return slab & 3; }

    static int layer(int slab) { return slab >> 2 & 15; }

    // sides in blocks of the section, the high ones lie past the last block
    static int lowB(int slab) { return (slab >> 6 & 31) - 1; }

    static int highB(int slab) { return (slab >> 11 & 31) - 1; }

    static int lowC(int slab) { return (slab >> 16 & 31) - 1; }

    static int highC(int slab) { return (slab >> 21 & 31) - 1; }

    // the count of changes they were found at, then the rectangles
    public static int[] of(RenderSectionRegion region) {
        if (!Cover.on()) return NONE;
        int[] solid = SOLID.get();
        int count = 0;
        for (int y = 0; y < WIDE; y++) {
            for (int z = 0; z < WIDE; z++) {
                boolean outY = y == 0 || y == WIDE - 1, outZ = z == 0 || z == WIDE - 1;
                int row = outY && outZ ? 0 : ((BuriedBlocks) region).honeydusk$solid(y - 1, z - 1);
                if (outY || outZ) row &= INNER;
                else count += Integer.bitCount(row & INNER);
                solid[y * WIDE + z] = row;
            }
        }
        return count < NARROW * NARROW ? NONE : find(solid, ((Taken) region).honeydusk$taken());
    }

    // from the solid blocks of each row along x, by y and z
    static int[] find(int[] solid, int taken) {
        int[] found = new int[1 + 3 * TAKEN], rows = new int[WIDE];
        var largest = new long[LAYERS];
        found[0] = taken;
        int count = 1;
        for (int x = 0; x < LAYERS; x++) {
            Arrays.fill(rows, 0);
            for (int y = 0; y < WIDE; y++) for (int z = 0; z < WIDE; z++) rows[z] |= (solid[y * WIDE + z] >> x + 1 & 1) << y;
            largest[x] = largest(rows);
        }
        count = choose(largest, 0, found, count);
        for (int y = 0; y < LAYERS; y++) {
            System.arraycopy(solid, (y + 1) * WIDE, rows, 0, WIDE);
            long across = largest(rows);
            // its rows lie along the first side here
            largest[y] = across & 0xFFFFFFFFL | across >>> 48 << 32 | across >>> 32 << 48;
        }
        count = choose(largest, 1, found, count);
        for (int z = 0; z < LAYERS; z++) {
            for (int y = 0; y < WIDE; y++) rows[y] = solid[y * WIDE + z + 1];
            largest[z] = largest(rows);
        }
        count = choose(largest, 2, found, count);
        return count == 1 ? NONE : Arrays.copyOf(found, count);
    }

    private static int choose(long[] largest, int axis, int[] into, int count) {
        int first = count;
        for (int taken = 0; taken < TAKEN; taken++) {
            int best = -1, most = 0;
            for (int layer = 0; layer < LAYERS; layer++) {
                int area = area(largest[layer]);
                if (area == 0) continue;
                int adds = area;
                for (int before = first; before < count; before++) adds = Math.min(adds, area - shared(largest[layer], into[before]));
                // the middle layer is taken where it is about as good, so that those of neighbours lie in one plane
                adds = adds * 8 - Math.abs(layer - 8) * (taken == 0 ? 24 : 1);
                if (adds > most) {
                    most = adds;
                    best = layer;
                }
            }
            if (best < 0 || taken > 0 && most < WORTH * 8) break;
            long of = largest[best];
            into[count++] = pack(axis, best, (int) (of >> 32 & 31), (int) (of >> 40 & 31), (int) (of >> 48 & 31), (int) (of >> 56 & 31));
        }
        return count;
    }

    private static int area(long rectangle) { return (int) rectangle; }

    private static int shared(long rectangle, int slab) {
        int b = Math.min((int) (rectangle >> 40 & 31), slab >> 11 & 31) - Math.max((int) (rectangle >> 32 & 31), slab >> 6 & 31);
        int c = Math.min((int) (rectangle >> 56 & 31), slab >> 21 & 31) - Math.max((int) (rectangle >> 48 & 31), slab >> 16 & 31);
        return b <= 0 || c <= 0 ? 0 : b * c;
    }

    // the largest rectangle of set bits: its area, then low and high bit, low and high row
    private static long largest(int[] rows) {
        long found = 0L;
        int most = 0;
        for (int from = 0; from <= WIDE - NARROW; from++) {
            int both = -1, run = WIDE;
            for (int to = from; to < WIDE; to++) {
                int left = both & rows[to];
                if (left != both) {
                    both = left;
                    for (run = 0; left != 0; left &= left << 1) run++;
                }
                // further rows only make it narrower
                if (run < NARROW || run * (WIDE - from) <= most) break;
                int tall = to - from + 1;
                if (tall < NARROW || run * tall <= most) continue;
                most = run * tall;
                int bits = both;
                for (int each = 1; each < run; each++) bits &= bits << 1;
                int high = Integer.numberOfTrailingZeros(bits) + 1;
                found = most | (long) (high - run) << 32 | (long) high << 40 | (long) from << 48 | (long) (to + 1) << 56;
            }
        }
        return found;
    }
}
