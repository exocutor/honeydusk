package honeydusk.visuals;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import honeydusk.HoneyduskOptions;
import honeydusk.light.PostLights;

public final class Halos {
    public static boolean on() { return HoneyduskOptions.bloom() && !HoneyduskOptions.shaders(); }

    // how far from the viewer lamps are looked for, in blocks, and how many carry a halo at once
    private static final int REACH = 28, MOST = 32;
    private static final float COVER = 3.0f;
    // a halo fainter than this is not worth drawing: in daylight under the open sky lamps carry none
    private static final float FAINTEST = 0.08f;
    // the weakest light a block must give to carry a halo
    private static final int DIMMEST = 7;
    // how many lamps are weighed before the nearest are chosen
    private static final int WEIGHED = 1024;
    // lamps closer together than this share one halo, so a lit ceiling does not turn into a cloud
    private static final float APART = 1.6f;
    // ticks between two looks at the lamps around
    private static final int EVERY = 10;

    private static final long[] nearest = new long[WEIGHED];
    private static final int[] foundX = new int[WEIGHED], foundY = new int[WEIGHED], foundZ = new int[WEIGHED], foundLight = new int[WEIGHED];
    // whether the lamp is a whole block, its light coming off its faces
    private static final boolean[] foundWhole = new boolean[WEIGHED];
    private static final float[][] foundHue = new float[WEIGHED][];
    private static final int[] chosen = new int[MOST];
    // the halo each lamp carries, by the lamp's packed place
    private static Long2IntOpenHashMap lit = new Long2IntOpenHashMap(), next = new Long2IntOpenHashMap();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static int wait;

    private Halos() {}

    public static void tick(ClientLevel level, Entity viewer) {
        if (!on()) {
            if (!lit.isEmpty()) {
                for (int slot : lit.values()) Decals.release(slot);
                lit.clear();
            }
            return;
        }
        if (--wait > 0) return;
        wait = EVERY;
        int found = find(level, viewer);
        int count = choose(found);
        float daylight = level.dimensionType().hasSkyLight() ? Math.clamp(Atmosphere.sunHeight() * 2.0f + 0.5f, 0.0f, 1.0f) : 0.0f;
        next.clear();
        for (int at = 0; at < count; at++) {
            int lamp = chosen[at];
            int bx = foundX[lamp], by = foundY[lamp], bz = foundZ[lamp];
            long key = BlockPos.asLong(bx, by, bz);
            double px = bx + 0.5, py = by + 0.5, pz = bz + 0.5;
            float open = daylight > 0.0f ? open(level, bx, by, bz) : 0.0f;
            float bright = foundLight[lamp] / 15.0f;
            float strength = 0.7f * bright * (1.0f - 0.92f * daylight * open);
            if (strength < FAINTEST) continue;
            int slot = lit.containsKey(key) ? lit.remove(key) : -1;
            if (Decals.halo(slot, px, py, pz)) {
                Decals.strength(slot, strength);
            } else {
                float[] hue = foundHue[lamp];
                boolean whole = foundWhole[lamp];
                slot = Decals.halo(px, py, pz, width(lamp), whole ? 0.9f : 0.4f, hue[0], hue[1], hue[2], strength);
            }
            if (slot >= 0) {
                // a lamp that is a whole block stands out of its wall, and its halo hangs before it
                Decals.walls(slot, foundWhole[lamp] ? 0 : walls(level, bx, by, bz));
                next.put(key, slot);
            }
        }
        for (int slot : lit.values()) Decals.release(slot);
        var spent = lit;
        lit = next;
        next = spent;
    }

    private static float width(int lamp) { return (foundWhole[lamp] ? 2.6f : 1.9f) + 1.35f * foundLight[lamp] / 15.0f; }

    private static int walls(ClientLevel level, int bx, int by, int bz) {
        return (solid(level, bx - 1, by, bz) ? Decals.WEST : 0) | (solid(level, bx + 1, by, bz) ? Decals.EAST : 0)
                | (solid(level, bx, by - 1, bz) ? Decals.BELOW : 0) | (solid(level, bx, by + 1, bz) ? Decals.ABOVE : 0)
                | (solid(level, bx, by, bz - 1) ? Decals.NORTH : 0) | (solid(level, bx, by, bz + 1) ? Decals.SOUTH : 0);
    }

    private static boolean solid(ClientLevel level, int bx, int by, int bz) {
        var state = level.getBlockState(POS.set(bx, by, bz));
        return state.canOcclude() && state.isCollisionShapeFullBlock(level, POS);
    }

    private static float open(ClientLevel level, int bx, int by, int bz) {
        int most = level.getBrightness(LightLayer.SKY, POS.set(bx, by, bz));
        most = Math.max(most, level.getBrightness(LightLayer.SKY, POS.set(bx, by + 1, bz)));
        most = Math.max(most, level.getBrightness(LightLayer.SKY, POS.set(bx, by - 1, bz)));
        most = Math.max(most, level.getBrightness(LightLayer.SKY, POS.set(bx + 1, by, bz)));
        most = Math.max(most, level.getBrightness(LightLayer.SKY, POS.set(bx - 1, by, bz)));
        most = Math.max(most, level.getBrightness(LightLayer.SKY, POS.set(bx, by, bz + 1)));
        most = Math.max(most, level.getBrightness(LightLayer.SKY, POS.set(bx, by, bz - 1)));
        return most / 15.0f;
    }

    private static int find(ClientLevel level, Entity viewer) {
        int found = 0;
        double eyeX = viewer.getX(), eyeY = viewer.getEyeY(), eyeZ = viewer.getZ();
        int midX = Mth.floor(eyeX) >> 4, midY = Mth.floor(eyeY) >> 4, midZ = Mth.floor(eyeZ) >> 4;
        for (int chunkX = midX - 2; chunkX <= midX + 2; chunkX++) {
            for (int chunkZ = midZ - 2; chunkZ <= midZ + 2; chunkZ++) {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;
                for (int sectionY = midY - 2; sectionY <= midY + 2; sectionY++) {
                    int index = chunk.getSectionIndexFromSectionY(sectionY);
                    if (index < 0 || index >= chunk.getSectionsCount()) continue;
                    double offX = Math.max(0.0, Math.max(chunkX * 16 - eyeX, eyeX - chunkX * 16 - 16)), offY = Math.max(0.0, Math.max(sectionY * 16 - eyeY, eyeY - sectionY * 16 - 16)),
                            offZ = Math.max(0.0, Math.max(chunkZ * 16 - eyeZ, eyeZ - chunkZ * 16 - 16));
                    if (offX * offX + offY * offY + offZ * offZ > REACH * REACH) continue;
                    var blocks = chunk.getSection(index);
                    if (blocks.hasOnlyAir() || !blocks.getStates().maybeHas(state -> state.getLightEmission() >= DIMMEST && state.getFluidState().isEmpty())) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        var state = blocks.getBlockState(x, y, z);
                        int light = state.getLightEmission();
                        // a pool of lava or a lit sea is a surface, not a lamp
                        if (light < DIMMEST || !state.getFluidState().isEmpty()) continue;
                        int bx = chunkX * 16 + x, by = sectionY * 16 + y, bz = chunkZ * 16 + z;
                        double dx = bx + 0.5 - eyeX, dy = by + 0.5 - eyeY, dz = bz + 0.5 - eyeZ;
                        double apart = dx * dx + dy * dy + dz * dz;
                        if (apart > REACH * REACH || found == WEIGHED) continue;
                        foundX[found] = bx;
                        foundY[found] = by;
                        foundZ[found] = bz;
                        foundLight[found] = light;
                        foundWhole[found] = state.canOcclude();
                        foundHue[found] = PostLights.hue(state.getBlock());
                        nearest[found] = (long) (apart * 16.0) << 16 | found;
                        found++;
                    }
                }
            }
        }
        return found;
    }

    private static int choose(int found) {
        java.util.Arrays.sort(nearest, 0, found);
        int count = 0;
        float cover = COVER;
        for (int at = 0; at < found && count < MOST; at++) {
            int lamp = (int) (nearest[at] & 0xFFFF);
            float wide = width(lamp), costs = wide * wide / Math.max(4.0f, (nearest[at] >> 16) / 16.0f);
            if (costs > cover) continue;
            boolean crowded = false;
            for (int other = 0; other < count && !crowded; other++) {
                int taken = chosen[other];
                float dx = foundX[lamp] - foundX[taken], dy = foundY[lamp] - foundY[taken], dz = foundZ[lamp] - foundZ[taken];
                crowded = dx * dx + dy * dy + dz * dz < APART * APART;
            }
            if (!crowded) {
                chosen[count++] = lamp;
                cover -= costs;
            }
        }
        return count;
    }
}
