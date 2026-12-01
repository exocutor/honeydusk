package honeydusk.visuals;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import honeydusk.HoneyduskOptions;

public final class Atmosphere {
    private static final int STEP = 8;
    private static final int REACH = 3;
    private static final float EASE = 0.09f;
    private static final int SIZE = 15;
    private static final int FOG = 0, SHARE = 3, DAY = 4, NIGHT = 5, LIGHT = 6, HAZE = 9, VIVID = 10, SKY = 11, SKY_SHARE = 14;
    // the Nether's haze and the glow that lights it, the light of the End's islands
    private static final int NETHER_HAZE = 0x5A2620, NETHER_GLOW = 0xFFC0A8, END_GLOW = 0xD6CCEA;
    // the gold of the sky low around the setting or rising sun
    private static final float[] GOLD = {1.0f, 0.7f, 0.36f};
    // the moonlit mist that fills the open air at night
    private static final float[] NIGHT_MIST = {0.24f, 0.29f, 0.38f};
    private static final float[] now = new float[SIZE];
    private static final float[] goal = new float[SIZE];
    private static final Map<Holder<Biome>, Air> AIRS = new IdentityHashMap<>();
    private static final Air PLAIN = new Air(-1, 1.0f, 0.62f, 0.35f, 0xFFFFFF, 0.0f, -1);
    private static ClientLevel world;
    private static boolean ready;
    // 0 the Overworld, 1 the Nether, 2 the End
    private static int realm;
    private static float underground;
    private static float covered;
    private static float sunGlow, rain, daylight = 1.0f;
    // how bright a lightning strike still lights the world, 0 to 1
    private static float flash;
    private static float sunHeight = 1.0f;
    private static final float[] sunrise = {1.0f, 0.7f, 0.36f};
    private static final float[] fogNow = {0.75f, 0.85f, 1.0f};
    // the sky colour as the game gives it, before the air deepens it
    private static final float[] skyPlain = {0.47f, 0.65f, 1.0f};

    private Atmosphere() {}

    private record Air(int fog, float day, float night, float haze, int light, float vivid, int sky) {
        static Air of(int fog, float day, float haze, int light, float vivid, int sky) {
            return new Air(fog, day, day * 0.62f, haze, light, vivid, sky);
        }
    }

    private static Air air(Holder<Biome> biome) {
        return AIRS.computeIfAbsent(biome, holder -> {
            String name = holder.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
            // under the ground
            if (name.contains("deep_dark")) return new Air(0x0A1E26, 0.3f, 0.3f, 0.0f, 0xC8E6F0, -0.25f, -1);
            if (name.contains("lush_caves")) return new Air(0x4E8A5A, 0.55f, 0.55f, 0.0f, 0xE0F4D0, 0.2f, -1);
            if (name.contains("dripstone")) return new Air(0x6A5A48, 0.5f, 0.5f, 0.0f, 0xF4E6D2, -0.1f, -1);
            if (name.contains("desert")) return Air.of(0xF0D6AC, 0.42f, 0.7f, 0xFFFAF2, 0.05f, 0x9CC2E4);
            // badlands: red dust hangs low and the sky burns a deeper blue over it
            if (name.contains("badlands")) return Air.of(0xE0A078, 0.45f, 0.7f, 0xFFEEDD, 0.2f, 0x6A9CE0);
            // savanna: dry gold air, far sight
            if (name.contains("savanna")) return Air.of(0xE6D49A, 0.75f, 0.55f, 0xFFF4DC, 0.1f, 0x8CC0E8);
            if (name.contains("mangrove")) return new Air(0x6E7A50, 0.42f, 0.36f, 0.6f, 0xDCDCB4, -0.05f, 0x8AA890);
            // swamp: cool grey-green mist in dim green light
            if (name.contains("swamp")) return new Air(0x5E7270, 0.5f, 0.42f, 0.5f, 0xCCDCBE, -0.15f, 0x7C9A96);
            // jungles: humid green, thickest among bamboo
            if (name.contains("bamboo")) return new Air(0xA8CC94, 0.5f, 0.42f, 0.5f, 0xE0F4C4, 0.2f, 0x74C4C0);
            if (name.contains("sparse_jungle")) return new Air(0xACD0A8, 0.75f, 0.6f, 0.4f, 0xE4F4D4, 0.2f, 0x6CC0D8);
            if (name.contains("jungle")) return new Air(0xA4CCA2, 0.6f, 0.5f, 0.45f, 0xDCF0CC, 0.25f, 0x62B8D4);
            // frozen lands: pale and icy, whatever grows on them
            if (name.contains("snowy") || name.contains("frozen") || name.contains("grove") && !name.contains("cherry") && !name.contains("mangrove")) {
                return Air.of(0xD4E4F6, 0.75f, 0.5f, 0xDCE6FF, -0.1f, 0x8CBCF0);
            }
            if (name.contains("cherry")) return Air.of(0xF0C8D8, 0.8f, 0.7f, 0xFFF0F4, 0.15f, 0xE8B4D8);
            // pale garden: a colourless hush
            if (name.contains("pale")) return new Air(0xB8BCB8, 0.4f, 0.3f, 0.75f, 0xE8ECE8, -0.55f, 0xA8B0B0);
            // dark forest: deep blue-green gloom under a closed roof
            if (name.contains("dark_forest")) return new Air(0x34564E, 0.42f, 0.3f, 0.5f, 0xBCD4C8, -0.1f, 0x4E7C84);
            // flower forest: clear pastel air
            if (name.contains("flower")) return Air.of(0xC8E4D0, 0.9f, 0.4f, 0xFFF8EC, 0.3f, 0x7CC4F0);
            // birch forest: light and airy
            if (name.contains("birch")) return Air.of(0x9CCCA8, 0.8f, 0.4f, 0xF0F8DC, 0.15f, 0x78C0E4);
            // old growth: mist between great trunks
            if (name.contains("old_growth")) return Air.of(0x4C7468, 0.42f, 0.5f, 0xC4DCD0, -0.05f, 0x5E94A0);
            // taiga: deep teal under the firs
            if (name.contains("taiga")) return Air.of(0x3E6E72, 0.5f, 0.42f, 0xBCDCD8, 0.0f, 0x5890B4);
            // forest: teal shade under the leaves
            if (name.contains("forest")) return Air.of(0x4E8A7A, 0.55f, 0.45f, 0xD4ECDC, 0.1f, -1);
            if (name.contains("ice_spikes")) return Air.of(0xBCE0FF, 0.85f, 0.55f, 0xD4E8FF, 0.15f, 0x58A8F8);
            // peaks: thin, clear, very blue
            if (name.contains("peaks")) return Air.of(0xC4D8F0, 0.95f, 0.3f, 0xF0F6FF, 0.1f, 0x3E84E8);
            // mushroom fields: violet
            if (name.contains("mushroom")) return new Air(0xB08CC4, 0.7f, 0.55f, 0.6f, 0xEED8F2, 0.15f, 0x9C84D8);
            // high open lands: thin grey-blue, wind-swept
            if (name.contains("windswept") || name.contains("hills") || name.contains("slopes") || name.contains("stony")) {
                return Air.of(0xB4C4D2, 0.8f, 0.4f, 0xFFFFFF, -0.05f, 0x6CA0DC);
            }
            // meadow: bright alpine air
            if (name.contains("meadow")) return Air.of(0xC4E8E0, 0.95f, 0.35f, 0xFFFCEC, 0.3f, 0x5CB0F4);
            if (name.contains("warm_ocean")) return Air.of(0x8CE0E0, 1.0f, 0.45f, 0xFFFCF0, 0.25f, 0x48C0E8);
            if (name.contains("frozen_ocean") || name.contains("cold_ocean")) return Air.of(0x9CB4CC, 0.85f, 0.45f, 0xE4ECFF, -0.1f, 0x6C98CC);
            if (name.contains("ocean")) return Air.of(0x7CC8EE, 1.0f, 0.35f, 0xFFFFFF, 0.1f, 0x4CA4EC);
            if (name.contains("beach")) return Air.of(0xC8E8F0, 1.0f, 0.3f, 0xFFFCF0, 0.15f, 0x54B4F0);
            if (name.contains("river")) return Air.of(0x9CD0D8, 0.9f, 0.3f, 0xF4FCFF, 0.05f, -1);
            // sunflower plains: golden light
            if (name.contains("sunflower")) return Air.of(0xE8E4B0, 0.95f, 0.3f, 0xFFF6D0, 0.25f, 0x64B4F0);
            return PLAIN;
        });
    }

    private static float strengthened(int light, int shift) {
        return Mth.clamp(255 - (255 - (light >> shift & 255)) * 2, 96, 255) / 255.0f;
    }

    public static void tick(Minecraft game) {
        var level = game.level;
        var viewer = game.getCameraEntity();
        if (level == null || viewer == null) {
            ready = false;
            world = null;
            return;
        }
        realm = level.dimension() == Level.NETHER ? 1 : level.dimension() == Level.END ? 2 : level.dimension() == Level.OVERWORLD ? 0 : -1;
        if (realm < 0 || realm == 0 && !HoneyduskOptions.biomeAtmosphere()) {
            ready = false;
            world = null;
            return;
        }
        java.util.Arrays.fill(goal, 0.0f);
        var pos = new BlockPos.MutableBlockPos();
        int x = Mth.floor(viewer.getX()), y = Mth.floor(viewer.getEyeY()), z = Mth.floor(viewer.getZ());
        if (realm == 1) {
            // in the Nether the haze is the whole fog, and the glow lights the caverns
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    String name = HoneyduskOptions.netherMist()
                            ? level.getBiome(pos.set(x + dx * STEP, y, z + dz * STEP)).unwrapKey().map(key -> key.identifier().getPath()).orElse("") : "";
                    int haze = NETHER_HAZE, glow = NETHER_GLOW;
                    if (name.contains("crimson")) {
                        haze = 0x6E1418;
                        glow = 0xFF9488;
                    } else if (name.contains("warped")) {
                        haze = 0x123E42;
                        glow = 0x98F0DC;
                    } else if (name.contains("soul")) {
                        haze = 0x1C3A44;
                        glow = 0xA4E2F6;
                    } else if (name.contains("basalt")) {
                        haze = 0x4A4652;
                        glow = 0xDCD6EA;
                    }
                    color(FOG, haze, 1.0f / 9.0f);
                    color(LIGHT, glow, 1.0f / 9.0f);
                }
            }
            goal[SHARE] = goal[DAY] = goal[NIGHT] = 1.0f;
        } else if (realm == 2) {
            // the End keeps its sky and has no fog, only the light takes the colour of its islands
            color(LIGHT, END_GLOW, 1.0f);
        } else {
            float total = 0.0f;
            for (int dx = -REACH; dx <= REACH; dx++) {
                for (int dz = -REACH; dz <= REACH; dz++) {
                    float weight = (float) Math.exp(-(dx * dx + dz * dz) / 4.5);
                    var air = air(level.getBiome(pos.set(x + dx * STEP, y, z + dz * STEP)));
                    if (air.fog >= 0) {
                        color(FOG, air.fog, weight);
                        goal[SHARE] += weight;
                        goal[HAZE] += air.haze * weight;
                    }
                    goal[DAY] += air.day * weight;
                    goal[NIGHT] += air.night * weight;
                    goal[LIGHT] += strengthened(air.light, 16) * weight;
                    goal[LIGHT + 1] += strengthened(air.light, 8) * weight;
                    goal[LIGHT + 2] += strengthened(air.light, 0) * weight;
                    goal[VIVID] += air.vivid * weight;
                    if (air.sky >= 0) {
                        color(SKY, air.sky, weight);
                        goal[SKY_SHARE] += weight;
                    }
                    total += weight;
                }
            }
            for (int index = 0; index < SIZE; index++) goal[index] /= total;
        }
        // underground: no sky light reaches the eyes and the viewer is below the sea's level
        float deep = realm == 0 && y < level.getSeaLevel() && level.getBrightness(LightLayer.SKY, pos.set(x, y, z)) == 0 ? 1.0f : 0.0f;
        float shut = realm == 0 ? 1.0f - level.getBrightness(LightLayer.SKY, pos.set(x, y, z)) / 15.0f : 0.0f;
        rain = realm == 0 ? level.getRainLevel(1.0f) : 0.0f;
        // a strike lights everything at once and dies away within a few ticks
        boolean struck = false;
        if (realm == 0 && HoneyduskOptions.lightningFlash() && level.getThunderLevel(1.0f) > 0.0f) {
            for (var entity : level.entitiesForRendering()) {
                // a bolt lights the world in its first few ticks
                if (entity instanceof net.minecraft.world.entity.LightningBolt && entity.tickCount < 3) {
                    struck = true;
                    break;
                }
            }
        }
        flash = struck ? 1.0f : flash < 0.03f ? 0.0f : flash * 0.55f;
        if (world != level) {
            world = level;
            System.arraycopy(goal, 0, now, 0, SIZE);
            underground = deep;
            covered = shut;
        } else {
            for (int index = 0; index < SIZE; index++) now[index] += (goal[index] - now[index]) * EASE;
            underground += (deep - underground) * EASE;
            covered += (shut - covered) * 0.3f;
        }
        ready = true;
    }

    private static void color(int at, int rgb, float weight) {
        goal[at] += (rgb >> 16 & 255) / 255.0f * weight;
        goal[at + 1] += (rgb >> 8 & 255) / 255.0f * weight;
        goal[at + 2] += (rgb & 255) / 255.0f * weight;
    }

    private static float morning;

    public static float morning() { return morning; }

    public static void sun(float glow, float sunAngle) {
        sunGlow = glow;
        sunHeight = Mth.cos(sunAngle);
        // the sun comes up where its turn stands at three quarters of a circle
        float turn = sunAngle - Mth.TWO_PI * (float) Math.floor(sunAngle / Mth.TWO_PI) - 1.5f * Mth.PI;
        morning = Mth.clamp((turn + 0.3f) / 0.25f, 0.0f, 1.0f) * Mth.clamp((0.75f - turn) / 0.45f, 0.0f, 1.0f);
        daylight = Mth.clamp(sunHeight * 2.0f + 0.5f, 0.0f, 1.0f);
    }

    public static void sunrise(float red, float green, float blue) {
        sunrise[0] = red;
        sunrise[1] = green;
        sunrise[2] = blue;
    }

    public static boolean ready() { return ready; }

    private static boolean overworld() { return ready && realm == 0; }

    public static float golden() { return overworld() ? sunGlow * (1.0f - rain * 0.7f) : 0.0f; }

    public static float fogShare() { return ready ? now[SHARE] : 0.0f; }

    public static float fogColor(int channel) { return ready && now[SHARE] > 0.001f ? now[FOG + channel] / now[SHARE] : 0.0f; }

    public static float skyHaze() { return overworld() ? Math.min(0.9f, now[HAZE]) : 0.0f; }

    public static float light(int channel) { return ready ? now[LIGHT + channel] : 1.0f; }

    public static float vivid() { return overworld() ? now[VIVID] : 0.0f; }

    public static float underground() { return underground; }

    public static float covered() { return covered; }

    private static float gild(float value, int channel, float share) {
        float gold = GOLD[channel] * Math.min(1.0f, 0.55f + value * 0.6f);
        return value + (gold - value) * share;
    }

    public static Vector3fc fog(Vector3fc plain) {
        var air = air(plain);
        fogNow[0] = air.x();
        fogNow[1] = air.y();
        fogNow[2] = air.z();
        return air;
    }

    public static float sunHeight() { return sunHeight; }

    public static float fogNow(int channel) { return fogNow[channel]; }

    private static Vector3fc air(Vector3fc plain) {
        if (!ready) return plain;
        float red = plain.x(), green = plain.y(), blue = plain.z();
        if (realm == 2) {
            // a flash in the End's sky lifts its haze, pale violet
            float burst = EndFlash.intensity() * 0.22f;
            return new Vector3f(light(0) * 0.3f + burst * 0.9f, light(1) * 0.24f + burst * 0.78f, light(2) * 0.36f + burst);
        }
        if (realm == 0) {
            float skyHigh = Math.max(skyPlain[0], Math.max(skyPlain[1], skyPlain[2]));
            float lit = Math.max(red, Math.max(green, blue));
            if (skyHigh > 0.01f) {
                float clear = 1.0f - rain;
                red += ((skyPlain[0] / skyHigh + (1.0f - skyPlain[0] / skyHigh) * 0.28f) * lit - red) * clear;
                green += ((skyPlain[1] / skyHigh + (1.0f - skyPlain[1] / skyHigh) * 0.28f) * lit - green) * clear;
                blue += ((skyPlain[2] / skyHigh + (1.0f - skyPlain[2] / skyHigh) * 0.28f) * lit - blue) * clear;
            }
        }
        float share = fogShare() * (realm == 1 ? 0.9f : 0.88f);
        // the Nether's mist is a little lighter than its dark rock, so the distance glows warmly
        float bright = realm == 1 ? 1.3f : Math.max(red, Math.max(green, blue));
        red += (fogColor(0) * bright - red) * share;
        green += (fogColor(1) * bright - green) * share;
        blue += (fogColor(2) * bright - blue) * share;
        if (realm == 0) {
            // in rain the air turns a cool, even grey at its own brightness
            float wet = rain * 0.65f;
            if (wet > 0.0f) {
                float grey = (red + green + blue) / 3.0f * 0.85f;
                red += (grey * 0.94f - red) * wet;
                green += (grey * 0.98f - green) * wet;
                blue += (grey * 1.08f - blue) * wet;
            }
            // at night the open air fills with a moonlit blue mist instead of fading to black
            float mist = (1.0f - daylight) * (1.0f - covered) * (1.0f - rain * 0.4f);
            if (mist > 0.0f) {
                red = Math.max(red, NIGHT_MIST[0] * mist);
                green = Math.max(green, NIGHT_MIST[1] * mist);
                blue = Math.max(blue, NIGHT_MIST[2] * mist);
            }
            if (flash > 0.0f) {
                float lit = flash * 0.6f * (1.0f - covered);
                red += (0.85f - red) * lit;
                green += (0.88f - green) * lit;
                blue += (1.0f - blue) * lit;
            }
            float gold = golden() * 0.85f * (1.0f - covered);
            red = gild(red, 0, gold);
            green = gild(green, 1, gold);
            blue = gild(blue, 2, gold);
            float dark = 1.0f - 0.88f * covered * covered;
            red *= dark;
            green *= dark;
            blue *= dark;
        }
        return new Vector3f(red, green, blue);
    }

    public static float fogReach(ClientLevel level) {
        // the Nether's haze hangs closer than plain air
        if (ready && realm == 1 && HoneyduskOptions.netherMist()) return 0.8f;
        if (!overworld()) return 1.0f;
        float reach = now[DAY] + (now[NIGHT] - now[DAY]) * (1.0f - daylight);
        return reach * (1.0f - underground) + underground;
    }

    public static Vector3fc sky(Vector3fc plain) {
        skyPlain[0] = plain.x();
        skyPlain[1] = plain.y();
        skyPlain[2] = plain.z();
        if (!overworld()) return plain;
        float red = plain.x(), green = plain.y(), blue = plain.z();
        float high = Math.max(red, Math.max(green, blue)), low = Math.min(red, Math.min(green, blue));
        if (high <= 0.001f) return plain;
        float hue = high == low ? 0.6f : high == red ? ((green - blue) / (high - low) + 6.0f) % 6.0f / 6.0f
                : high == green ? ((blue - red) / (high - low) + 2.0f) / 6.0f : ((red - green) / (high - low) + 4.0f) / 6.0f;
        hue += (0.6f - hue) * 0.25f;
        float saturation = Math.min(1.0f, (high - low) / high * 1.55f + 0.12f);
        float value = high * 0.95f;
        float sector = hue * 6.0f;
        float part = sector - (float) Math.floor(sector);
        float p = value * (1.0f - saturation), q = value * (1.0f - saturation * part), t = value * (1.0f - saturation * (1.0f - part));
        switch ((int) Math.floor(sector) % 6) {
            case 0 -> { red = value; green = t; blue = p; }
            case 1 -> { red = q; green = value; blue = p; }
            case 2 -> { red = p; green = value; blue = t; }
            case 3 -> { red = p; green = q; blue = value; }
            case 4 -> { red = t; green = p; blue = value; }
            default -> { red = value; green = p; blue = q; }
        }
        if (now[SKY_SHARE] > 0.001f) {
            // the sky leans to the land's own blue, or rose, or grey, at its present brightness
            float lean = Math.min(1.0f, now[SKY_SHARE]) * 0.7f, bright = Math.max(red, Math.max(green, blue));
            float tintHigh = Math.max(now[SKY], Math.max(now[SKY + 1], now[SKY + 2])) / now[SKY_SHARE];
            if (tintHigh > 0.001f) {
                red += (now[SKY] / now[SKY_SHARE] / tintHigh * bright - red) * lean;
                green += (now[SKY + 1] / now[SKY_SHARE] / tintHigh * bright - green) * lean;
                blue += (now[SKY + 2] / now[SKY_SHARE] / tintHigh * bright - blue) * lean;
            }
        }
        float haze = skyHaze() * 0.45f;
        if (haze > 0.0f && now[SHARE] > 0.001f) {
            // the fog's colour at the sky's own brightness, so the night sky stays dark
            float lit = Math.min(1.0f, high / 0.85f);
            red += (fogColor(0) * lit - red) * haze;
            green += (fogColor(1) * lit - green) * haze;
            blue += (fogColor(2) * lit - blue) * haze;
        }
        float gold = golden() * 0.7f;
        return new Vector3f(gild(red, 0, gold), gild(green, 1, gold), gild(blue, 2, gold));
    }

    public static Vector3fc clouds(Vector3fc plain) {
        float haze = skyHaze() * 0.85f;
        if (haze <= 0.001f || now[SHARE] <= 0.001f) return plain;
        float bright = Math.max(plain.x(), Math.max(plain.y(), plain.z()));
        return new Vector3f(plain.x() + (fogColor(0) * bright - plain.x()) * haze, plain.y() + (fogColor(1) * bright - plain.y()) * haze,
                plain.z() + (fogColor(2) * bright - plain.z()) * haze);
    }

    public static int cloudColor(int color, float opacity) {
        float red = (color >> 16 & 255) / 255.0f, green = (color >> 8 & 255) / 255.0f, blue = (color & 255) / 255.0f;
        float alpha = (color >>> 24) / 255.0f;
        if (overworld()) {
            var hazed = clouds(new Vector3f(red, green, blue));
            float warm = sunGlow * 0.65f;
            red = hazed.x() + (sunrise[0] - hazed.x()) * warm;
            green = hazed.y() + (sunrise[1] - hazed.y()) * warm;
            blue = hazed.z() + (sunrise[2] - hazed.z()) * warm;
            float lit = Mth.clamp(sunHeight * 1.6f + 0.7f, 0.0f, 1.0f);
            alpha = 0.97f * (0.06f + 0.94f * lit * lit * (3.0f - 2.0f * lit)) * (1.0f - rain * 0.75f);
        }
        return Math.round(Mth.clamp(alpha * opacity, 0.0f, 1.0f) * 255.0f) << 24 | Math.round(Mth.clamp(red, 0.0f, 1.0f) * 255.0f) << 16
                | Math.round(Mth.clamp(green, 0.0f, 1.0f) * 255.0f) << 8 | Math.round(Mth.clamp(blue, 0.0f, 1.0f) * 255.0f);
    }

    public static int cloudStroke(int color) {
        float red = (color >> 16 & 255) * 0.82f, green = (color >> 8 & 255) * 0.88f, blue = (color & 255) * 0.98f;
        int alpha = Math.round((color >>> 24) * 0.9f * (1.0f - (overworld() ? rain : 0.0f)));
        return alpha << 24 | Math.round(red + (255.0f - red) * 0.22f) << 16 | Math.round(green + (255.0f - green) * 0.22f) << 8
                | Math.round(blue + (255.0f - blue) * 0.22f);
    }

    public static float lightmap(Vector3f skyLight, float skyFactor, Vector3f ambient, Vector3f blockTint) {
        if (!ready) return skyFactor;
        if (realm == 1) {
            ambient.set(0.035f + light(0) * 0.07f, 0.025f + light(1) * 0.055f, 0.025f + light(2) * 0.05f);
            blockTint.set(1.0f, 0.76f, 0.53f);
            return skyFactor;
        }
        if (realm == 2) {
            // a flash in the sky lights the islands for as long as it burns, pale violet
            float burst = EndFlash.intensity() * 0.5f;
            ambient.set(light(0) * 0.3f + burst * 0.9f, light(1) * 0.3f + burst * 0.8f, light(2) * 0.3f + burst);
            return skyFactor;
        }
        float gold = sunGlow * 0.85f * (1.0f - rain * 0.7f);
        skyFactor += (0.92f - skyFactor) * Math.max(0.0f, gold * 0.8f);
        skyLight.mul(light(0) * (1.0f + gold * 0.55f), light(1) * (1.0f - gold * 0.04f), light(2) * (1.0f - gold * 0.5f));
        // moonlight rides on the sky light, so caves and roofed places stay as dark as ever
        float moon = (1.0f - daylight) * (1.0f - rain * 0.5f) / Math.max(skyFactor, 0.2f);
        skyLight.add(0.1f * moon, 0.13f * moon, 0.2f * moon);
        // lightning lights what the sky reaches, cold and hard
        if (flash > 0.0f) skyLight.add(0.55f * flash / Math.max(skyFactor, 0.2f), 0.6f * flash / Math.max(skyFactor, 0.2f), 0.75f * flash / Math.max(skyFactor, 0.2f));
        return skyFactor;
    }
}