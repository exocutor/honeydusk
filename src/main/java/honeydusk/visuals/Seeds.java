package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

// downy seeds that the wind lifts out of the grass of open lands on a dry day
public final class Seeds {
    private static final int ASKED = 600;
    private static final Random RANDOM = new Random();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static long asked = Long.MIN_VALUE / 2;
    private static long brushed = Long.MIN_VALUE;

    private Seeds() {}

    public static void test(Level level) { asked = level.getGameTime(); }

    private static boolean grows(ClientLevel level, int x, int y, int z) {
        var plant = level.getBlockState(POS.set(x, y, z));
        return plant.is(Blocks.SHORT_GRASS) || plant.is(Blocks.TALL_GRASS) || plant.is(BlockTags.FLOWERS);
    }

    private static boolean open(String biome) {
        return biome.contains("plains") && !biome.contains("snowy") || biome.contains("meadow") || biome.contains("flower") || biome.contains("savanna") || biome.contains("birch");
    }

    static void tick(ClientLevel level, Entity viewer, float rain) {
        if (!HoneyduskOptions.driftingSeeds()) return;
        long since = level.getGameTime() - asked;
        boolean trial = since >= 0 && since < ASKED;
        if (!trial && (rain > 0.1f || Atmosphere.sunHeight() < 0.02f || Atmosphere.underground() > 0.4f)) return;
        if (!trial && !level.getBiome(viewer.blockPosition()).unwrapKey().map(key -> open(key.identifier().getPath())).orElse(false)) return;
        float windX = Wind.x(level), windZ = Wind.z(level);
        double time = level.getGameTime();
        // the wind takes them in breaths, with stillness between
        float breath = trial ? 1.4f : (float) Math.max(0.0, Math.sin(time * 0.021) * 0.7 + Math.sin(time * 0.0083 + 1.0) * 0.5);
        for (int attempt = 1 + (int) (breath * 7.0f); attempt > 0; attempt--) {
            int x = Mth.floor(viewer.getX() - windX * 8.0) + RANDOM.nextInt(37) - 18, z = Mth.floor(viewer.getZ() - windZ * 8.0) + RANDOM.nextInt(37) - 18;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - viewer.getY()) > 12.0 || !grows(level, x, y, z)) continue;
            release(x + RANDOM.nextDouble(), y + 0.6, z + RANDOM.nextDouble(), windX, windZ, 0.0f, 0.0f);
        }
        // whoever walks through the grass shakes a few loose
        if (viewer.isSpectator()) return;
        double stepX = viewer.getX() - viewer.xo, stepZ = viewer.getZ() - viewer.zo;
        long under = BlockPos.asLong(Mth.floor(viewer.getX()), Mth.floor(viewer.getY() + 0.1), Mth.floor(viewer.getZ()));
        if (under == brushed || stepX * stepX + stepZ * stepZ < 0.0025) return;
        brushed = under;
        if (!grows(level, BlockPos.getX(under), BlockPos.getY(under), BlockPos.getZ(under))) return;
        for (int seed = 2 + RANDOM.nextInt(4); seed > 0; seed--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI;
            release(viewer.getX() + stepX * 3.0 + Mth.cos(angle) * 0.6, viewer.getY() + 0.4 + RANDOM.nextDouble() * 0.4, viewer.getZ() + stepZ * 3.0 + Mth.sin(angle) * 0.6, windX, windZ,
                    Mth.cos(angle) * 0.012f + (float) stepX * 0.15f, Mth.sin(angle) * 0.012f + (float) stepZ * 0.15f);
        }
    }

    private static void release(double x, double y, double z, float windX, float windZ, float dx, float dz) {
        if (!Decals.room(Decals.MOTE)) return;
        float warm = Atmosphere.golden() * 0.35f, carried = 0.045f + RANDOM.nextFloat() * 0.04f;
        Decals.mote(Decals.CELL_SEED, x, y, z, windX * carried + dx, 0.007f + RANDOM.nextFloat() * 0.013f, windZ * carried + dz, 0.17f + RANDOM.nextFloat() * 0.12f, 170 + RANDOM.nextInt(130),
                1.0f, 1.0f - warm * 0.35f, 0.97f - warm, 0.95f, false, 0.0f);
    }
}
