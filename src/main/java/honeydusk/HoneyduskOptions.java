package honeydusk;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;
import honeydusk.Platform;

public final class HoneyduskOptions {
    private static final Properties VALUES = load();
    // what every switch and number stands at until it is changed, by its key
    private static final java.util.Map<String, Object> STANDARD = new java.util.HashMap<>();
    // how many times a switch or a number has been set since the game started
    private static int changes;
    private static boolean TERRAIN_BATCHING = flag("terrain-batching") && Platform.TERRAIN_RENDERER;
    private static boolean FACE_CULLING = flag("face-culling");
    private static boolean LEAF_CULLING = flag("leaf-culling");
    private static boolean DETAIL_CULLING = flag("detail-culling");
    private static boolean FAR_LEAF_CULLING = flag("far-leaf-culling");
    private static boolean TRANSLUCENT_FACE_CULLING = optional("translucent-face-culling");
    private static boolean GROUND_OCCLUSION = flag("ground-occlusion");
    private static boolean CREATURE_PACE = flag("creature-pace");
    private static boolean SKIN_LAYERS = flag("skin-layers");
    private static boolean FLOWING_CAPE = flag("flowing-cape");
    private static boolean LID_SWING = flag("lid-swing");
    private static boolean RESTING_ITEMS = flag("resting-items");
    private static boolean CHAT_ARRIVAL = optional("chat-arrival");
    private static boolean ITEM_PLAY = flag("item-play");
    private static boolean POINTER_THEME = optional("pointer-theme");
    private static int POINTER_STYLE = read("pointer-style", 1);
    private static boolean POINTER_TRAIL = flag("pointer-trail");
    private static boolean POINTER_SOUND = flag("pointer-sound");
    private static int CHAT_STYLE = read("chat-style", 1);
    private static boolean CHAT_SOUND = optional("chat-sound");
    private static int CHAT_SPEED = read("chat-speed", 100);
    private static boolean SHULKER_PEEK = flag("shulker-peek");
    private static boolean CAT_EYES = optional("cat-eyes");
    private static final String FOG_CULLING = System.getProperty("honeydusk.fog-culling", VALUES.getProperty("fog-culling", "auto")).strip();
    private static boolean STARRY_SKY = flag("starry-sky");
    private static boolean AURORA = flag("aurora");
    private static boolean SHOOTING_STARS = flag("shooting-stars");
    private static boolean SKY_GLOW = flag("sky-glow");
    private static boolean CLOUD_SHADOWS = optional("cloud-shadows");
    private static boolean MORNING_MIST = optional("morning-mist");
    private static boolean CLOUD_LAYERS = flag("cloud-layers");
    private static boolean CLOUD_STROKE = flag("cloud-stroke");
    private static boolean NETHER_MIST = flag("nether-mist");
    private static boolean PORTAL_MOTES = flag("portal-motes");
    private static boolean BREATHING_LIGHT = flag("breathing-light");
    private static boolean CAMERA_MOTION = optional("camera-motion");
    private static int ZOOM_LEVEL = read("zoom-level", 4);
    private static boolean ZOOM_SCROLL = flag("zoom-scroll");
    private static boolean ZOOM_SMOOTH = optional("zoom-smooth");
    private static boolean BIOME_TINTS = flag("biome-tints");
    private static boolean SHORE_LINES = flag("shore-lines");
    private static boolean WATER_MURK = flag("water-murk");
    private static boolean MARSH_LIFE = flag("marsh-life");
    private static boolean WATERFALL_FOAM = flag("waterfall-foam");
    private static boolean END_MOTES = flag("end-motes");
    private static boolean SHINING_ORES = flag("shining-ores");
    private static boolean LIGHTNING_FLASH = flag("lightning-flash");
    private static boolean LEAF_LITTER = flag("leaf-litter");
    private static boolean SPLASHES = flag("splashes");
    private static boolean CAVE_DUST = flag("cave-dust");
    private static boolean LAVA_BUBBLES = flag("lava-bubbles");
    private static boolean FIREFLIES = flag("fireflies");
    private static boolean SANDSTORMS = flag("sandstorms");
    private static boolean MODEL_GAP_FIX = flag("model-gap-fix");
    private static boolean MENU_PANORAMA = flag("menu-panorama");
    private static boolean FALLING_LEAVES = flag("falling-leaves");
    private static boolean FLOATING_PETALS = flag("floating-petals");
    private static boolean WATER_RIPPLES = flag("water-ripples");
    private static boolean BOAT_WAKE = flag("boat-wake");
    private static boolean VISUALS = flag("visuals");
    private static boolean SLANTED_RAIN = flag("slanted-rain");
    private static boolean SHADERS = flag("shaders");
    private static boolean FAST_SHADERS = flag("fast-shaders");
    private static boolean BLOOM = flag("bloom");
    private static boolean LIGHT_SHAFTS = flag("light-shafts");
    private static boolean COLOR_GRADING = flag("color-grading");
    private static boolean AMBIENT_OCCLUSION = flag("ambient-occlusion");
    private static boolean HEAT_HAZE = flag("heat-haze");
    private static boolean UNDERWATER = flag("underwater");
    private static boolean ANTIALIASING = flag("antialiasing");
    private static boolean DEPTH_OF_FIELD = optional("depth-of-field");
    private static boolean WAVING_PLANTS = flag("waving-plants");
    private static boolean WAVING_LEAVES = flag("waving-leaves");
    private static boolean WAVING_WATER = optional("waving-water");
    private static boolean BIOME_ATMOSPHERE = flag("biome-atmosphere");
    private static boolean DYNAMIC_LIGHTS = flag("dynamic-lights");
    private static boolean COLORED_LIGHT = flag("colored-light");
    private static boolean AURORA_EVERYWHERE = optional("aurora-everywhere");
    private static int CLOUD_SPEED = read("cloud-speed", 100);
    private static int CLOUD_COUNT = read("cloud-count", 3);
    private static int CLOUD_SHADOW_STRENGTH = read("cloud-shadow-strength", 100);
    private static int BLOOM_STRENGTH = read("bloom-strength", 100);
    private static int SHAFT_STRENGTH = read("shaft-strength", 100);
    private static int GRADE_STRENGTH = read("grade-strength", 100);
    private static int AURORA_BRIGHTNESS = read("aurora-brightness", 100);
    private static int CREASE_STRENGTH = read("crease-strength", 100);
    private static int VIGNETTE_STRENGTH = read("vignette-strength", 100);
    private static int HAZE_STRENGTH = read("haze-strength", 100);
    private static int STAR_BRIGHTNESS = read("star-brightness", 100);
    private static int FOCUS_STRENGTH = read("focus-strength", 100);
    private static int LAMP_STRENGTH = read("lamp-strength", 100);
    private static int WIND_STRENGTH = read("wind-strength", 100);
    private static int AMBIENCE_AMOUNT = read("ambience-amount", 100);

    private HoneyduskOptions() {}

    public static boolean terrainBatching() { return TERRAIN_BATCHING; }

    public static boolean faceCulling() { return TERRAIN_BATCHING && FACE_CULLING; }

    public static boolean leafCulling() { return LEAF_CULLING; }

    public static boolean detailCulling() { return DETAIL_CULLING; }

    public static boolean farLeafCulling() { return faceCulling() && FAR_LEAF_CULLING; }

    public static boolean translucentFaceCulling() { return faceCulling() && TRANSLUCENT_FACE_CULLING; }

    public static boolean groundOcclusion() { return TERRAIN_BATCHING && GROUND_OCCLUSION; }

    public static boolean creaturePace() { return CREATURE_PACE; }

    public static boolean skinLayers() { return VISUALS && SKIN_LAYERS; }

    public static boolean flowingCape() { return VISUALS && FLOWING_CAPE; }

    public static boolean restingItems() { return VISUALS && RESTING_ITEMS; }

    public static boolean catEyes() { return VISUALS && CAT_EYES; }

    public static boolean shulkerPeek() { return VISUALS && SHULKER_PEEK; }

    public static boolean lidSwing() { return VISUALS && LID_SWING; }

    public static boolean fogCulling(boolean softwareRasteriser) {
        if (!TERRAIN_BATCHING || "false".equalsIgnoreCase(FOG_CULLING)) return false;
        return "true".equalsIgnoreCase(FOG_CULLING) || softwareRasteriser;
    }

    public static boolean visuals() { return VISUALS; }

    public static boolean starrySky() { return VISUALS && STARRY_SKY; }

    public static boolean aurora() { return VISUALS && AURORA; }

    public static boolean auroraEverywhere() { return VISUALS && AURORA_EVERYWHERE; }

    public static boolean dynamicLights() { return VISUALS && DYNAMIC_LIGHTS; }

    public static boolean coloredLight() { return VISUALS && COLORED_LIGHT; }

    public static boolean skyGlow() { return VISUALS && SKY_GLOW; }

    public static boolean morningMist() { return VISUALS && MORNING_MIST; }

    public static boolean cloudShadows() { return VISUALS && SHADERS && CLOUD_SHADOWS; }

    public static boolean menuPanorama() { return MENU_PANORAMA; }

    public static boolean modelGapFix() { return MODEL_GAP_FIX; }

    public static boolean cloudStroke() { return VISUALS && CLOUD_LAYERS && CLOUD_STROKE; }

    public static boolean cloudLayers() { return VISUALS && CLOUD_LAYERS; }

    public static boolean biomeAtmosphere() { return VISUALS && BIOME_ATMOSPHERE; }

    public static boolean wavingPlants() { return VISUALS && WAVING_PLANTS; }

    public static boolean shaders() { return VISUALS && SHADERS; }

    public static boolean fastShaders() { return FAST_SHADERS; }

    public static boolean bloom() { return VISUALS && BLOOM; }

    public static boolean lightShafts() { return VISUALS && LIGHT_SHAFTS; }

    public static boolean colorGrading() { return VISUALS && COLOR_GRADING; }

    public static boolean ambientOcclusion() { return VISUALS && AMBIENT_OCCLUSION; }

    public static boolean heatHaze() { return VISUALS && HEAT_HAZE; }

    public static boolean underwater() { return VISUALS && UNDERWATER; }

    public static boolean antialiasing() { return VISUALS && ANTIALIASING; }

    public static boolean depthOfField() { return VISUALS && DEPTH_OF_FIELD; }

    public static boolean wavingLeaves() { return VISUALS && WAVING_LEAVES; }

    public static boolean wavingWater() { return VISUALS && WAVING_WATER; }

    public static boolean shootingStars() { return VISUALS && SHOOTING_STARS; }

    public static boolean fallingLeaves() { return VISUALS && FALLING_LEAVES; }

    public static boolean floatingPetals() { return VISUALS && FLOATING_PETALS; }

    public static boolean waterRipples() { return VISUALS && WATER_RIPPLES; }

    public static boolean boatWake() { return VISUALS && BOAT_WAKE; }

    public static boolean slantedRain() { return VISUALS && SLANTED_RAIN; }

    private static boolean optional(String key) {
        STANDARD.put(key, false);
        return "true".equalsIgnoreCase(System.getProperty("honeydusk." + key, VALUES.getProperty(key, "false")).strip());
    }

    public static boolean leafLitter() { return VISUALS && LEAF_LITTER; }

    public static boolean splashes() { return VISUALS && SPLASHES; }

    public static boolean caveDust() { return VISUALS && CAVE_DUST; }

    public static boolean lavaBubbles() { return VISUALS && LAVA_BUBBLES; }

    public static boolean fireflies() { return VISUALS && FIREFLIES; }

    public static boolean sandstorms() { return VISUALS && SANDSTORMS; }

    public static boolean shiningOres() { return VISUALS && SHINING_ORES; }

    public static boolean lightningFlash() { return VISUALS && LIGHTNING_FLASH; }

    public static boolean waterfallFoam() { return VISUALS && WATERFALL_FOAM; }

    public static boolean endMotes() { return VISUALS && END_MOTES; }

    public static boolean waterMurk() { return VISUALS && WATER_MURK; }

    public static boolean marshLife() { return VISUALS && MARSH_LIFE; }

    public static boolean shoreLines() { return VISUALS && SHORE_LINES; }

    public static boolean biomeTints() { return VISUALS && BIOME_TINTS; }

    public static boolean cameraMotion() { return VISUALS && CAMERA_MOTION; }

    public static int zoomLevel() { return ZOOM_LEVEL; }

    public static boolean chatArrival() { return VISUALS && CHAT_ARRIVAL; }

    public static int chatStyle() { return CHAT_STYLE; }

    public static boolean chatSound() { return VISUALS && CHAT_ARRIVAL && CHAT_SOUND; }

    public static float chatSpeed() { return share(CHAT_SPEED); }

    public static boolean itemPlay() { return VISUALS && ITEM_PLAY; }

    public static boolean pointerTheme() { return VISUALS && POINTER_THEME; }

    public static int pointerStyle() { return POINTER_STYLE; }

    public static boolean pointerTrail() { return POINTER_TRAIL; }

    public static boolean pointerSound() { return POINTER_SOUND; }

    public static boolean zoomScroll() { return ZOOM_SCROLL; }

    public static boolean zoomSmooth() { return ZOOM_SMOOTH; }

    public static boolean breathingLight() { return VISUALS && BREATHING_LIGHT; }

    public static boolean portalMotes() { return VISUALS && PORTAL_MOTES; }

    public static boolean netherMist() { return VISUALS && NETHER_MIST; }


    public static float cloudSpeed() { return share(CLOUD_SPEED); }

    public static int cloudCount() { return Math.max(1, Math.min(3, CLOUD_COUNT)); }

    public static float cloudShadowStrength() { return share(CLOUD_SHADOW_STRENGTH); }

    public static float bloomStrength() { return share(BLOOM_STRENGTH); }

    public static float shaftStrength() { return share(SHAFT_STRENGTH); }

    public static float gradeStrength() { return share(GRADE_STRENGTH); }

    public static float auroraBrightness() { return share(AURORA_BRIGHTNESS); }

    public static float creaseStrength() { return share(CREASE_STRENGTH); }

    public static float vignetteStrength() { return share(VIGNETTE_STRENGTH); }

    public static float hazeStrength() { return share(HAZE_STRENGTH); }

    public static float starBrightness() { return share(STAR_BRIGHTNESS); }

    public static float focusStrength() { return share(FOCUS_STRENGTH); }

    public static float lampStrength() { return share(LAMP_STRENGTH); }

    public static float windStrength() { return share(WIND_STRENGTH); }

    public static float ambienceAmount() { return share(AMBIENCE_AMOUNT); }

    private static float share(int hundredths) { return Math.max(0, Math.min(400, hundredths)) / 100.0f; }

    public static int changes() { return changes; }

    public static int standard(String key) { return STANDARD.get(key) instanceof Integer number ? number : 0; }

    public static void reset() {
        changes++;
        for (var field : HoneyduskOptions.class.getDeclaredFields()) {
            String key = field.getName().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
            Object standard = STANDARD.get(key);
            if (standard == null || java.lang.reflect.Modifier.isFinal(field.getModifiers())) continue;
            try {
                if (standard instanceof Boolean on && field.getType() == boolean.class) field.setBoolean(null, on && (!key.equals("terrain-batching") || Platform.TERRAIN_RENDERER));
                else if (standard instanceof Integer number && field.getType() == int.class) field.setInt(null, number);
            } catch (IllegalAccessException unwritable) {
                Honeydusk.LOG.warn("Could not reset {}", key);
            }
        }
    }

    public static boolean get(String key) {
        try {
            var field = HoneyduskOptions.class.getDeclaredField(key.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
            return field.getType() == boolean.class && field.getBoolean(null);
        } catch (ReflectiveOperationException unknown) {
            return false;
        }
    }

    public static void set(String key, boolean value) {
        try {
            var field = HoneyduskOptions.class.getDeclaredField(key.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
            if (field.getType() == boolean.class) field.setBoolean(null, value);
            changes++;
        } catch (ReflectiveOperationException unknown) {
            Honeydusk.LOG.warn("No switch is called {}", key);
        }
    }

    public static int number(String key) {
        try {
            var field = HoneyduskOptions.class.getDeclaredField(key.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
            return field.getType() == int.class ? field.getInt(null) : 0;
        } catch (ReflectiveOperationException unknown) {
            return 0;
        }
    }

    public static void number(String key, int value) {
        try {
            var field = HoneyduskOptions.class.getDeclaredField(key.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
            if (field.getType() == int.class) field.setInt(null, value);
            changes++;
        } catch (ReflectiveOperationException unknown) {
            Honeydusk.LOG.warn("No number is called {}", key);
        }
    }

    public static void save() {
        var values = new Properties();
        for (var field : HoneyduskOptions.class.getDeclaredFields()) {
            boolean numbered = field.getType() == int.class;
            if (field.getType() != boolean.class && !numbered || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
            try {
                values.setProperty(field.getName().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), numbered ? String.valueOf(field.getInt(null)) : String.valueOf(field.getBoolean(null)));
            } catch (IllegalAccessException unreadable) {
                continue;
            }
        }
        values.setProperty("fog-culling", FOG_CULLING);
        var file = Honeydusk.configDirectory().resolve("honeydusk.properties");
        try (var output = Files.newOutputStream(file)) {
            values.store(output, "Honeydusk");
        } catch (IOException unwritable) {
            Honeydusk.LOG.warn("Could not write {}: {}", file, unwritable.toString());
        }
    }

    private static int read(String key, int otherwise) {
        STANDARD.put(key, otherwise);
        try {
            return Integer.parseInt(System.getProperty("honeydusk." + key, VALUES.getProperty(key, String.valueOf(otherwise))).strip());
        } catch (NumberFormatException unreadable) {
            return otherwise;
        }
    }

    private static boolean flag(String key) {
        STANDARD.put(key, true);
        return !"false".equalsIgnoreCase(System.getProperty("honeydusk." + key, VALUES.getProperty(key, "true")).strip());
    }

    private static Properties load() {
        var values = new Properties();
        var file = Honeydusk.configDirectory().resolve("honeydusk.properties");
        if (Files.isRegularFile(file)) {
            try (var input = Files.newInputStream(file)) {
                values.load(input);
            } catch (IOException unreadable) {
                Honeydusk.LOG.warn("Could not read {}: {}", file, unreadable.toString());
            }
        }
        return values;
    }
}
