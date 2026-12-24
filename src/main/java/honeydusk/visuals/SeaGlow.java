package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

// plankton that lights up at night in the warmer seas wherever the water is stirred
public final class SeaGlow {
    static final float RED = 0.24f, GREEN = 0.74f, BLUE = 1.0f;
    private static final int ASKED = 1200;
    private static final Random RANDOM = new Random();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static long asked = Long.MIN_VALUE / 2;
    // how strongly the water around the viewer glows, 0 to 1
    private static float strength;

    private SeaGlow() {}

    public static void test(Level level) { asked = level.getGameTime(); }

    static float strength() { return strength; }

    // a light as bright as the glow, or brighter where something else lights the place
    static int light(int here, float glow) {
        int block = Math.max(here & 0xFFFF, Math.round((LightCoordsUtil.FULL_BRIGHT & 0xFFFF) * glow)), sky = Math.max(here >>> 16, Math.round((LightCoordsUtil.FULL_BRIGHT >>> 16) * glow));
        return sky << 16 | block;
    }

    private static boolean alive(String biome) {
        if (biome.contains("cold") || biome.contains("frozen") || biome.contains("snowy")) return false;
        return biome.contains("ocean") || biome.contains("beach") || biome.contains("mangrove");
    }

    static void forget() { strength = 0.0f; }

    static void tick(ClientLevel level, Entity viewer, float rain) {
        float goal = 0.0f;
        if (HoneyduskOptions.seaGlow() && Atmosphere.outdoors(level)) {
            long since = level.getGameTime() - asked;
            float dark = Math.clamp((-Atmosphere.sunHeight() - 0.05f) * 5.0f, 0.0f, 1.0f);
            if (since >= 0 && since < ASKED) goal = 1.0f;
            else if (dark > 0.0f && level.getBiome(viewer.blockPosition()).unwrapKey().map(key -> alive(key.identifier().getPath())).orElse(false)) goal = dark * (1.0f - rain * 0.5f);
        }
        strength += Math.clamp(goal - strength, -0.01f, 0.02f);
        if (strength < 0.02f) return;
        // long bands of light travel over the water and brighten where they meet the shore
        double time = level.getGameTime();
        for (int attempt = Math.round(26.0f * strength); attempt > 0 && Decals.room(Decals.FOAM); attempt--) {
            double away = 3.0 + RANDOM.nextDouble() * 25.0, round = RANDOM.nextDouble() * Math.PI * 2.0;
            double px = viewer.getX() + Math.cos(round) * away, pz = viewer.getZ() + Math.sin(round) * away;
            int x = Mth.floor(px), z = Mth.floor(pz), y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            if (Math.abs(y - viewer.getY()) > 14.0 || !level.getFluidState(POS.set(x, y, z)).is(FluidTags.WATER)) continue;
            boolean shore = land(level, x + 1, y, z) || land(level, x - 1, y, z) || land(level, x, y, z + 1) || land(level, x, y, z - 1);
            double wave = Math.sin(px * 0.31 + pz * 0.17 - time * 0.045 + 1.8 * Math.sin(px * 0.05 - pz * 0.09 + time * 0.004));
            if (wave < (shore ? 0.2 : 0.72) && RANDOM.nextInt(24) != 0) continue;
            double surface = y + level.getFluidState(POS.set(x, y, z)).getHeight(level, POS) + 0.013;
            if (RANDOM.nextInt(3) == 0) spark(px, surface, pz, 0.0f, 0.0f);
            else Decals.glimmer(px, surface, pz, (shore ? 1.1f : 0.8f) + RANDOM.nextFloat() * 0.4f, 44 + RANDOM.nextInt(40), (shore ? 0.8f : 0.5f) * strength);
        }
    }

    private static boolean land(ClientLevel level, int x, int y, int z) { return !level.getFluidState(POS.set(x, y, z)).is(FluidTags.WATER); }

    // a body moving through the water leaves a trail of sparks that dies away behind it
    static void stir(Entity entity, double surface, double step, float width) {
        if (strength < 0.05f) return;
        for (int spark = 1 + (int) Math.min(4.0, step * 14.0); spark > 0; spark--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI, out = width * (0.3f + RANDOM.nextFloat() * 0.6f);
            spark(entity.getX() + Mth.cos(angle) * out, surface, entity.getZ() + Mth.sin(angle) * out, Mth.cos(angle) * 0.012f, Mth.sin(angle) * 0.012f);
        }
    }

    private static void spark(double x, double surface, double z, float dx, float dz) {
        if (!Decals.room(Decals.MOTE)) return;
        float pale = RANDOM.nextFloat() * 0.45f;
        Decals.mote(Decals.CELL_SPARK, x, surface + 0.04, z, dx, 0.0005f, dz, 0.18f + RANDOM.nextFloat() * 0.16f, 34 + RANDOM.nextInt(50), RED + pale, GREEN + pale * 0.5f, BLUE,
                0.9f * strength, true, 0.1f + RANDOM.nextFloat() * 0.08f);
    }
}
