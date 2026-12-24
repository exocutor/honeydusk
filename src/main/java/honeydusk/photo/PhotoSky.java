package honeydusk.photo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

// the time of day and the weather as this client alone sees them
public final class PhotoSky {
    private static final float DAY = 24000.0f;

    // ticks the seen sun is ahead of the world's
    private static float ahead;
    private static float weather, rain, thunder, worldRain;
    private static boolean reading;

    private PhotoSky() {}

    public static long time(long world) {
        if (reading || ahead == 0.0f) return world;
        long seen = world + Math.round(ahead);
        // an hour before the world's first morning is taken from the day after
        return seen < 0L ? seen + 24000L : seen;
    }

    public static float rain(Object level, float world) {
        if (weather == 0.0f || !(level instanceof ClientLevel)) return world;
        worldRain = world;
        return world + (rain - world) * weather;
    }

    public static float thunder(Object level, float world) {
        return weather == 0.0f || !(level instanceof ClientLevel) ? world : world + (thunder * rain - world) * weather;
    }

    // rain chosen for a world at rest, where no drop can be born or fall
    public static boolean stillRain() {
        return weather > 0.0f && rain > 0.0f && worldRain < 0.05f && Minecraft.getInstance().isPaused();
    }

    static boolean overSky(ClientLevel level) { return level.dimensionType().hasSkyLight() && level.canHaveWeather(); }

    // the hour and minute now to be seen, in minutes since midnight
    static int minutes(ClientLevel level) { return (int) ((Math.floorMod(time(clock(level)) + 6000L, 24000L) * 1440L + 12000L) / 24000L % 1440L); }

    private static long clock(ClientLevel level) {
        reading = true;
        try {
            return level.getOverworldClockTime();
        } finally {
            reading = false;
        }
    }

    static void advance(Minecraft game, boolean open, float seconds) {
        float wanted = 0.0f;
        if (open && PhotoLook.TIME.value() != PhotoLook.LIVE && overSky(game.level)) {
            float goal = Math.floorMod(Math.round(PhotoLook.TIME.value() * DAY / 144.0f) - 6000, 24000);
            wanted = goal - Math.floorMod(clock(game.level), 24000L);
            wanted -= DAY * Math.round(wanted / DAY);
        }
        float before = ahead, stood = weather, fell = rain, boomed = thunder;
        ahead += (wanted - ahead) * (1.0f - (float) Math.exp(-seconds * 7.0f));
        if (Math.abs(wanted - ahead) < 1.0f) ahead = wanted;
        int chosen = open && overSky(game.level) ? PhotoLook.WEATHER.value() : 0;
        float pace = seconds * 2.2f;
        if (chosen != 0) {
            float rainGoal = chosen >= 2 ? 1.0f : 0.0f, thunderGoal = chosen == 3 ? 1.0f : 0.0f;
            // a sky that was the world's own takes the chosen weather in as it fades over
            rain = weather == 0.0f ? rainGoal : toward(rain, rainGoal, pace);
            thunder = weather == 0.0f ? thunderGoal : toward(thunder, thunderGoal, pace);
        }
        weather = toward(weather, chosen == 0 ? 0.0f : 1.0f, pace);
        if (before == ahead && stood == weather && fell == rain && boomed == thunder) return;
        refresh(game);
    }

    static void drop(Minecraft game) {
        if (ahead == 0.0f && weather == 0.0f) return;
        ahead = weather = 0.0f;
        if (game.level != null && game.player != null) refresh(game);
    }

    // the game reads the sky once a tick and glides between two readings, a still world has no ticks
    private static void refresh(Minecraft game) {
        game.level.environmentAttributes().invalidateTickCache();
        game.gameRenderer.tick();
        game.gameRenderer.tick();
    }

    private static float toward(float from, float to, float most) { return from < to ? Math.min(to, from + most) : Math.max(to, from - most); }
}
