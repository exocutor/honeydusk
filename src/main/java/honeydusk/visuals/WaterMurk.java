package honeydusk.visuals;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;

public final class WaterMurk {
    // per biome: the murk's colour, with how thick it is, 0 to 255, in the top byte
    private static final Map<Biome, Integer> KNOWN = new ConcurrentHashMap<>();
    // how far apart, in blocks, the biomes are read whose murk is blended into one place's
    private static final int STEP = 2;
    private WaterMurk() {}

    public static boolean marsh(Biome biome) { return of(biome) >>> 24 >= 120; }

    public static int at(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level == null) return 0;
        var at = new BlockPos.MutableBlockPos();
        int red = 0, green = 0, blue = 0, thick = 0;
        for (int dx = -STEP; dx <= STEP; dx += STEP) {
            for (int dz = -STEP; dz <= STEP; dz += STEP) {
                int murk = of(level.getBiome(at.set(pos.getX() + dx, pos.getY(), pos.getZ() + dz)).value()), weight = murk >>> 24;
                red += (murk >> 16 & 255) * weight;
                green += (murk >> 8 & 255) * weight;
                blue += (murk & 255) * weight;
                thick += weight;
            }
        }
        if (thick == 0) return 0;
        return thick / 9 << 24 | red / thick << 16 | green / thick << 8 | blue / thick;
    }

    private static int of(Biome biome) {
        Integer known = KNOWN.get(biome);
        if (known != null) return known;
        var level = Minecraft.getInstance().level;
        if (level == null) return 0;
        var key = level.registryAccess().lookupOrThrow(Registries.BIOME).getKey(biome);
        String name = key == null ? "" : key.getPath();
        int found;
        if (name.contains("mangrove")) found = 0x8C3A4A2E;
        else if (name.contains("swamp")) found = 0xA54C5E30;
        else if (name.contains("river")) found = 0x383C7A72;
        else if (name.contains("frozen") || name.contains("cold_ocean")) found = 0x30284E70;
        else if (name.contains("jungle")) found = 0x40347A4A;
        else if (name.contains("dark_forest") || name.contains("taiga")) found = 0x2A33605C;
        else if (name.contains("warm_ocean") || name.contains("lukewarm")) found = 0;
        else found = 0x18305E78;
        KNOWN.put(biome, found);
        return found;
    }
}
