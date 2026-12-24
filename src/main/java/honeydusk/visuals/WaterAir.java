package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.tags.FluidTags;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class WaterAir {
    private static final int STEP = 8;
    private static final float EASE = 0.05f;
    // colour weighted by its share, that share, how far the eye sees, where the murk begins
    private static final int SIZE = 6;
    private static final int COLOR = 0, SHARE = 3, REACH = 4, START = 5;
    // what a frame sees, between the two ticks it falls among
    private static final float[] now = new float[SIZE], before = new float[SIZE], after = new float[SIZE], goal = new float[SIZE];
    private static final Map<Holder<Biome>, Water> WATERS = new IdentityHashMap<>();
    private static final Water PLAIN = new Water(-1, 1.0f, 0.25f);
    private static final float[] DEEP = {0.03f, 0.08f, 0.2f}, CLEAR = {0.26f, 0.56f, 0.62f}, SUNLIT = {0.42f, 0.6f, 0.52f};
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static ClientLevel world;
    private static boolean ready;
    private static float clarity, clarityBefore, clarityAfter;
    // how far the eyes have grown used to the water, by the tick as the game counts it and for the frame
    private static float sight, sightBefore, sightAfter;

    private WaterAir() {}

    private record Water(int color, float reach, float start) {}

    private static Water water(Holder<Biome> biome) {
        return WATERS.computeIfAbsent(biome, holder -> {
            String name = holder.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
            // swamps: a thick olive murk that begins at the eye
            if (name.contains("swamp")) return new Water(0x4C6A3A, 0.4f, 0.0f);
            // warm seas: clear turquoise, open far out
            if (name.contains("lukewarm")) return new Water(0x35A8D0, 1.35f, 0.35f);
            if (name.contains("warm_ocean")) return new Water(0x38C8D8, 1.6f, 0.4f);
            // cold and frozen seas: dim steel blue
            if (name.contains("frozen") || name.contains("cold_ocean")) return new Water(0x2A557E, 0.85f, 0.2f);
            if (name.contains("deep")) return new Water(0x1F4F96, 1.0f, 0.2f);
            if (name.contains("ocean")) return new Water(0x2A6FB8, 1.2f, 0.3f);
            // rivers: greenish and a little silty
            if (name.contains("river")) return new Water(0x3F8A8A, 0.7f, 0.15f);
            // jungle pools: green
            if (name.contains("jungle")) return new Water(0x2F9A6A, 0.6f, 0.1f);
            // lush caves: clear teal
            if (name.contains("lush")) return new Water(0x3FA888, 1.1f, 0.3f);
            if (name.contains("mushroom")) return new Water(0x7A6AB0, 0.8f, 0.2f);
            if (name.contains("cherry")) return new Water(0x8FB0D8, 1.0f, 0.3f);
            if (name.contains("desert") || name.contains("badlands")) return new Water(0x6FA090, 0.8f, 0.2f);
            return PLAIN;
        });
    }

    public static void tick(Minecraft game) {
        var level = game.level;
        var viewer = game.getCameraEntity();
        if (level == null || viewer == null || !HoneyduskOptions.underwater()) {
            ready = false;
            world = null;
            return;
        }
        int x = Mth.floor(viewer.getX()), y = Mth.floor(viewer.getEyeY()), z = Mth.floor(viewer.getZ());
        java.util.Arrays.fill(goal, 0.0f);
        float total = 0.0f;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                float weight = dx == 0 && dz == 0 ? 3.0f : 1.0f;
                var water = water(level.getBiome(POS.set(x + dx * STEP, y, z + dz * STEP)));
                if (water.color >= 0) {
                    goal[COLOR] += (water.color >> 16 & 255) / 255.0f * weight;
                    goal[COLOR + 1] += (water.color >> 8 & 255) / 255.0f * weight;
                    goal[COLOR + 2] += (water.color & 255) / 255.0f * weight;
                    goal[SHARE] += weight;
                }
                goal[REACH] += water.reach * weight;
                goal[START] += water.start * weight;
                total += weight;
            }
        }
        for (int index = 0; index < SIZE; index++) goal[index] /= total;
        int above = 0;
        while (above < 24 && level.getFluidState(POS.set(x, y + above + 1, z)).is(FluidTags.WATER)) above++;
        float open = level.dimensionType().hasSkyLight() ? level.getBrightness(LightLayer.SKY, POS.set(x, y, z)) / 15.0f : 0.0f;
        float daylight = Math.clamp(Atmosphere.sunHeight() * 2.0f + 0.5f, 0.0f, 1.0f) * (1.0f - level.getRainLevel(1.0f) * 0.5f);
        float clear = daylight * Math.max(open, 0.15f) * Math.clamp(1.0f - (above + 0.5f) / 24.0f, 0.0f, 1.0f);
        if (world != level) {
            world = level;
            System.arraycopy(goal, 0, after, 0, SIZE);
            System.arraycopy(goal, 0, before, 0, SIZE);
            clarityBefore = clarityAfter = clear;
        } else {
            System.arraycopy(after, 0, before, 0, SIZE);
            clarityBefore = clarityAfter;
            for (int index = 0; index < SIZE; index++) after[index] += (goal[index] - after[index]) * EASE;
            clarityAfter += (clear - clarityAfter) * EASE;
        }
        sightBefore = sightAfter;
        sightAfter = viewer instanceof LocalPlayer player ? player.getWaterVision() : 1.0f;
        ready = true;
    }

    private static void frame(float partial) {
        for (int index = 0; index < SIZE; index++) now[index] = before[index] + (after[index] - before[index]) * partial;
        clarity = clarityBefore + (clarityAfter - clarityBefore) * partial;
        sight = sightBefore + (sightAfter - sightBefore) * partial;
    }

    public static Vector3fc color(Vector3fc plain, float partial) {
        if (!ready) return plain;
        frame(partial);
        float high = Math.max(plain.x(), Math.max(plain.y(), plain.z()));
        float[] tint = {high > 0.001f ? plain.x() / high : 0.4f, high > 0.001f ? plain.y() / high : 0.7f, high > 0.001f ? plain.z() / high : 1.0f};
        if (now[SHARE] > 0.001f) {
            float share = Math.min(1.0f, now[SHARE]);
            float own = Math.max(now[COLOR], Math.max(now[COLOR + 1], now[COLOR + 2])) / now[SHARE];
            for (int channel = 0; channel < 3; channel++) {
                tint[channel] += (now[COLOR + channel] / now[SHARE] / Math.max(own, 0.001f) - tint[channel]) * share;
            }
        }
        float[] color = new float[3];
        for (int channel = 0; channel < 3; channel++) {
            float lit = CLEAR[channel] + (SUNLIT[channel] - CLEAR[channel]) * clarity * clarity * 0.6f;
            float base = DEEP[channel] + (lit - DEEP[channel]) * clarity;
            // so near a wall of water holds less light than the far one the eyes find later
            color[channel] = base * (0.5f + 0.75f * tint[channel]) * (0.7f + 0.3f * Math.min(1.0f, sight * 1.6f));
        }
        return new Vector3f(color[0], color[1], color[2]);
    }

    // the game widens the view by the tick, here it widens by the frame
    public static float reach() { return ready ? now[REACH] * (0.8f + 0.5f * clarity) * Math.max(0.25f, sight) / Math.max(0.25f, sightAfter) : 1.0f; }

    // how far the eyes have grown used to the water, followed by the frame
    public static float sight(float given) { return ready ? sight : given; }

    public static float start() { return ready ? now[START] : -1.0f; }
}