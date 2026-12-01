package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;

public final class BiomeTints {
    private record Tint(int tone, float lean, float rich) {}

    private record Look(Tint grass, Tint leaves, Tint water) {}

    private static final Tint GRASS = new Tint(0x7CC043, 0.08f, 1.1f), LEAVES = new Tint(0x4FA83A, 0.08f, 1.1f), WATER = new Tint(0x3C84E6, 0.12f, 1.08f);
    private static final Look PLAIN = new Look(GRASS, LEAVES, WATER);
    // looks by a part of the biome's name, the first that fits is taken
    private static final Object[][] LOOKS = {
        {"warm_ocean", look(GRASS, LEAVES, 0x22D6CC, 0.4f, 1.15f)},
        {"lukewarm", look(GRASS, LEAVES, 0x2FB4DC, 0.3f, 1.1f)},
        {"frozen_ocean", look(GRASS, LEAVES, 0x2B4FB4, 0.3f, 1.0f)},
        {"cold_ocean", look(GRASS, LEAVES, 0x2C5CC0, 0.25f, 1.05f)},
        {"frozen_river", look(0x86B8A8, 0.3f, 0.9f, 0x6FA694, 0.28f, 0.9f, 0x4E78C8, 0.25f, 0.95f)},
        {"river", look(GRASS, LEAVES, 0x3E96DA, 0.2f, 1.1f)},
        {"beach", look(0x9CC858, 0.15f, 1.05f, 0x62B040, 0.1f, 1.1f, 0x34A6DC, 0.22f, 1.1f)},
        {"mangrove", look(0x7C8A3A, 0.28f, 0.95f, 0x6F9A30, 0.22f, 1.05f, 0x4E7A5C, 0.3f, 0.9f)},
        {"swamp", look(0x6E7C38, 0.3f, 0.9f, 0x66762E, 0.3f, 0.9f, 0x56704A, 0.32f, 0.85f)},
        {"bamboo", look(0x62D234, 0.25f, 1.2f, 0x4CC62C, 0.25f, 1.2f, 0x2EB4B0, 0.22f, 1.1f)},
        {"sparse_jungle", look(0x6CCB3C, 0.18f, 1.15f, 0x44BA2E, 0.18f, 1.15f, 0x30A8BC, 0.18f, 1.1f)},
        {"jungle", look(0x3ECC2A, 0.24f, 1.22f, 0x2CB422, 0.24f, 1.22f, 0x2CAAB4, 0.22f, 1.1f)},
        {"savanna", look(0xC6B24A, 0.3f, 1.05f, 0xA9A23C, 0.28f, 1.05f, 0x4C9CC0, 0.15f, 1.0f)},
        {"badlands", look(0xB89A4C, 0.3f, 1.0f, 0xA88C3E, 0.3f, 1.0f, 0x5C9AAE, 0.2f, 0.95f)},
        {"desert", look(0xC2B45C, 0.25f, 1.0f, 0xAEA24A, 0.25f, 1.0f, 0x44B0C8, 0.2f, 1.05f)},
        {"pale_garden", look(0x8E968C, 0.35f, 0.6f, 0x8A908A, 0.35f, 0.6f, 0x6C8698, 0.3f, 0.7f)},
        {"dark_forest", look(0x2F6E3A, 0.3f, 1.0f, 0x28602E, 0.3f, 1.0f, 0x2C5E9C, 0.2f, 1.0f)},
        {"cherry", look(0xA6E28A, 0.25f, 1.05f, 0x8ED878, 0.2f, 1.05f, 0x58B4E0, 0.25f, 1.1f)},
        {"flower", look(0x84DA54, 0.24f, 1.18f, 0x5CC440, 0.2f, 1.15f, 0x3C9CE8, 0.18f, 1.12f)},
        {"sunflower", look(0xA4D848, 0.26f, 1.15f, 0x6CBC3C, 0.15f, 1.1f, 0x3C8CE6, 0.14f, 1.1f)},
        {"meadow", look(0x86D860, 0.26f, 1.15f, 0x5CC04A, 0.18f, 1.1f, 0x3E9AE4, 0.2f, 1.12f)},
        {"old_growth_birch", look(0x8CC850, 0.18f, 1.1f, 0xA4CC52, 0.25f, 1.1f, 0x3C88DC, 0.12f, 1.05f)},
        {"birch", look(0x90CC54, 0.16f, 1.1f, 0x9CCB5A, 0.22f, 1.1f, 0x3C88DC, 0.12f, 1.05f)},
        {"old_growth", look(0x5C8C52, 0.28f, 0.95f, 0x3E7C52, 0.28f, 1.0f, 0x2E6CA8, 0.2f, 1.0f)},
        {"snowy_taiga", look(0x74A698, 0.32f, 0.9f, 0x548C7E, 0.32f, 0.92f, 0x3C64B8, 0.25f, 1.0f)},
        {"taiga", look(0x5C9A78, 0.28f, 1.0f, 0x44866A, 0.3f, 1.0f, 0x3470B4, 0.2f, 1.0f)},
        {"grove", look(0x7CAE9E, 0.3f, 0.9f, 0x5A927E, 0.3f, 0.92f, 0x4470C0, 0.22f, 1.0f)},
        {"ice_spikes", look(0x8CC0B4, 0.35f, 0.85f, 0x6CA898, 0.3f, 0.9f, 0x4C84D8, 0.3f, 1.0f)},
        {"snowy", look(0x86B8A8, 0.32f, 0.88f, 0x66A08E, 0.3f, 0.9f, 0x4470C4, 0.25f, 1.0f)},
        {"frozen", look(0x86B8A8, 0.32f, 0.88f, 0x66A08E, 0.3f, 0.9f, 0x4068C0, 0.28f, 1.0f)},
        {"jagged", look(0x86B8A8, 0.3f, 0.88f, 0x66A08E, 0.3f, 0.9f, 0x4470C4, 0.22f, 1.0f)},
        {"windswept", look(0x7CA468, 0.25f, 0.9f, 0x5C8E58, 0.25f, 0.92f, 0x3A74B8, 0.16f, 1.0f)},
        {"stony", look(0x84A870, 0.22f, 0.9f, 0x628E5C, 0.22f, 0.92f, 0x3A7CC0, 0.16f, 1.0f)},
        {"mushroom", look(0x7AD08A, 0.2f, 1.1f, 0x5CB878, 0.2f, 1.1f, 0x7A6CD0, 0.22f, 1.05f)},
        {"lush", look(0x6CD048, 0.22f, 1.2f, 0x4CC038, 0.22f, 1.2f, 0x30B8B0, 0.28f, 1.12f)},
        {"dripstone", look(GRASS, LEAVES, 0x5C8C9C, 0.25f, 0.9f)},
        {"deep_dark", look(GRASS, LEAVES, 0x1C5C6C, 0.35f, 0.95f)},
        {"deep", look(GRASS, LEAVES, 0x2A60C8, 0.2f, 1.08f)},
        {"ocean", look(GRASS, LEAVES, 0x3080E0, 0.18f, 1.1f)},
        {"forest", look(0x66B43C, 0.14f, 1.12f, 0x3F9A38, 0.18f, 1.12f, 0x3A80DC, 0.12f, 1.08f)},
        {"plains", look(0x8FD04A, 0.2f, 1.14f, 0x62B840, 0.12f, 1.1f, 0x3C8CE6, 0.14f, 1.1f)},
    };
    private static final ConcurrentHashMap<Biome, Look> KNOWN = new ConcurrentHashMap<>();

    private BiomeTints() {}

    private static Look look(Tint grass, Tint leaves, int water, float lean, float rich) {
        return new Look(grass, leaves, new Tint(water, lean, rich));
    }

    private static Look look(int grass, float grassLean, float grassRich, int leaves, float leavesLean, float leavesRich, int water, float waterLean,
                             float waterRich) {
        return new Look(new Tint(grass, grassLean, grassRich), new Tint(leaves, leavesLean, leavesRich), new Tint(water, waterLean, waterRich));
    }

    private static Look of(Biome biome) {
        var known = KNOWN.get(biome);
        if (known != null) return known;
        var world = Minecraft.getInstance().level;
        if (world == null) return null;
        String name = world.registryAccess().lookupOrThrow(Registries.BIOME).getResourceKey(biome).map(Object::toString).orElse("");
        Look found = PLAIN;
        for (var entry : LOOKS) {
            if (name.contains((String) entry[0])) {
                found = (Look) entry[1];
                break;
            }
        }
        if (KNOWN.size() > 512) KNOWN.clear();
        KNOWN.put(biome, found);
        return found;
    }

    // the usual colour of lava, which it keeps wherever its biome gives it no other
    private static final int ORANGE = 0xFFA02C;
    // hues of lava by a part of the biome's name
    private static final Object[][] LAVA = {
        {"crimson", 0xF02E44}, {"warped", 0x3CE6B4}, {"soul_sand", 0x4ED8F0}, {"basalt", 0xFF7A30}, {"lush", 0xD8F040}, {"dripstone", 0xFFD040},
        {"deep_dark", 0x2FB8D0}, {"mushroom", 0xA24EF0},
    };
    private static final ConcurrentHashMap<Biome, Integer> LAVA_KNOWN = new ConcurrentHashMap<>();
    private static final int[][] AROUND = {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {4, 0}, {-4, 0}, {0, 4}, {0, -4}};
    // alpha of a lava vertex that carries its hue, honeydusk.shader.TerrainShader knows it by this
    private static final int LAVA_MARK = 0xBF000000;

    private static int lava(Biome biome, net.minecraft.world.level.Level world) {
        var known = LAVA_KNOWN.get(biome);
        if (known != null) return known;
        String name = world.registryAccess().lookupOrThrow(Registries.BIOME).getResourceKey(biome).map(Object::toString).orElse("");
        int found = ORANGE;
        for (var entry : LAVA) {
            if (name.contains((String) entry[0])) {
                found = (Integer) entry[1];
                break;
            }
        }
        if (LAVA_KNOWN.size() > 512) LAVA_KNOWN.clear();
        LAVA_KNOWN.put(biome, found);
        return found;
    }

    public static int lavaHue(net.minecraft.core.BlockPos pos) {
        var world = Minecraft.getInstance().level;
        if (world == null || !HoneyduskOptions.biomeTints()) return ORANGE;
        var at = new net.minecraft.core.BlockPos.MutableBlockPos();
        int r = 0, g = 0, b = 0;
        for (var offset : AROUND) {
            int hue = lava(world.getBiome(at.set(pos.getX() + offset[0], pos.getY(), pos.getZ() + offset[1])).value(), world);
            r += hue >> 16 & 255;
            g += hue >> 8 & 255;
            b += hue & 255;
        }
        return r / AROUND.length << 16 | g / AROUND.length << 8 | b / AROUND.length;
    }

    public static int lavaAt(net.minecraft.core.BlockPos pos) {
        int hue = lavaHue(pos);
        if (hue == ORANGE) return -1;
        if (honeydusk.shader.TerrainShader.lavaHues()) return LAVA_MARK | hue;
        int r = hue >> 16 & 255, g = hue >> 8 & 255, b = hue & 255, most = Math.max(1, Math.max(r, Math.max(g, b)));
        return 0xFF000000 | 128 + 127 * r / most << 16 | 128 + 127 * g / most << 8 | 128 + 127 * b / most;
    }
    public static int grass(Biome biome, int color) { return tinted(biome, color, 0); }

    public static int leaves(Biome biome, int color) { return tinted(biome, color, 1); }

    public static int water(Biome biome, int color) { return tinted(biome, color, 2); }

    private static int tinted(Biome biome, int color, int part) {
        if (!HoneyduskOptions.biomeTints()) return color;
        var look = of(biome);
        if (look == null) return color;
        var tint = part == 0 ? look.grass : part == 1 ? look.leaves : look.water;
        float r = (color >> 16 & 255) / 255.0f, g = (color >> 8 & 255) / 255.0f, b = (color & 255) / 255.0f;
        r += ((tint.tone >> 16 & 255) / 255.0f - r) * tint.lean;
        g += ((tint.tone >> 8 & 255) / 255.0f - g) * tint.lean;
        b += ((tint.tone & 255) / 255.0f - b) * tint.lean;
        float grey = r * 0.3f + g * 0.59f + b * 0.11f;
        r = grey + (r - grey) * tint.rich;
        g = grey + (g - grey) * tint.rich;
        b = grey + (b - grey) * tint.rich;
        return color & 0xFF000000 | channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    private static int channel(float share) { return Math.max(0, Math.min(255, Math.round(share * 255.0f))); }
}
