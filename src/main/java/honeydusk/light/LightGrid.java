package honeydusk.light;

import it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;

// what is known of the light around the section being built, kept by place in flat arrays: a section and its rim fit in 32 blocks each way
public final class LightGrid {
    private static final int SIZE = 1 << 15;
    // spreads the number of the section over the key, a key from another section never matches
    private static final long SPREAD = 0x9E3779B97F4A7C15L;

    private LightGrid() {}

    private static int slot(long place) {
        return (int) (place & 31) << 10 | (int) (place >>> 12 & 31) << 5 | (int) (place >>> 38 & 31);
    }

    public static final class Coords extends Long2IntLinkedOpenHashMap {
        private final int unknown;
        private long[] keys;
        private int[] values;
        private long salt = SPREAD;

        public Coords(int unknown) {
            super(1);
            this.unknown = unknown;
        }

        @Override public int get(long place) {
            if (keys == null) return unknown;
            int slot = slot(place);
            return keys[slot] == (place ^ salt) ? values[slot] : unknown;
        }

        @Override public int put(long place, int value) {
            if (keys == null) {
                keys = new long[SIZE];
                values = new int[SIZE];
            }
            int slot = slot(place);
            keys[slot] = place ^ salt;
            values[slot] = value;
            return unknown;
        }

        @Override public int size() { return 0; }

        @Override public void clear() { salt += SPREAD; }
    }

    public static final class Shades extends Long2FloatLinkedOpenHashMap {
        private long[] keys;
        private float[] values;
        private long salt = SPREAD;

        public Shades() { super(1); }

        @Override public float get(long place) {
            if (keys == null) return Float.NaN;
            int slot = slot(place);
            return keys[slot] == (place ^ salt) ? values[slot] : Float.NaN;
        }

        @Override public float put(long place, float value) {
            if (keys == null) {
                keys = new long[SIZE];
                values = new float[SIZE];
            }
            int slot = slot(place);
            keys[slot] = place ^ salt;
            values[slot] = value;
            return Float.NaN;
        }

        @Override public int size() { return 0; }

        @Override public void clear() { salt += SPREAD; }
    }
}
