package honeydusk.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;

public final class WeatherColumns {
    private static final int SLOTS = 4096;
    private static final long[] PLACES = new long[SLOTS];
    private static final long[] MOMENTS = new long[SLOTS];
    private static final Biome.Precipitation[] FALLS = new Biome.Precipitation[SLOTS];
    private static ClientLevel world;

    private WeatherColumns() {}

    public static void forget() { world = null; }

    public static Biome.Precipitation at(ClientLevel level, BlockPos place) {
        if (level != world) {
            world = level;
            java.util.Arrays.fill(FALLS, null);
        }
        long key = place.asLong(), moment = level.getGameTime() >> 6;
        int slot = (int) (key * 0x9E3779B97F4A7C15L >>> 52);
        var falls = FALLS[slot];
        if (falls == null || PLACES[slot] != key || MOMENTS[slot] != moment) {
            falls = level.getPrecipitationAt(place);
            FALLS[slot] = falls;
            PLACES[slot] = key;
            MOMENTS[slot] = moment;
        }
        return falls == Biome.Precipitation.RAIN && honeydusk.visuals.Rainfall.falls(level) && !honeydusk.photo.PhotoSky.stillRain() ? Biome.Precipitation.NONE : falls;
    }
}