package honeydusk;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import honeydusk.Platform;
import honeydusk.packs.PackState;

public final class HoneyduskOptions {
    private static final Properties VALUES = load();
    // what every switch and number stands at until it is changed, by its key
    private static final java.util.Map<String, Object> STANDARD = new java.util.HashMap<>();
    // the lowest and the highest each number may be
    private static final java.util.Map<String, int[]> RANGES = new java.util.HashMap<>();
    // how many times a switch or a number has been set since the game started
    private static int changes;
    private static boolean TERRAIN_BATCHING = flag("terrain-batching");
    private static boolean FACE_CULLING = flag("face-culling");
    private static boolean LEAF_CULLING = flag("leaf-culling");
    private static boolean DETAIL_CULLING = flag("detail-culling");
    private static boolean FAR_LEAF_CULLING = flag("far-leaf-culling");
    private static boolean TRANSLUCENT_FACE_CULLING = optional("translucent-face-culling");
    private static boolean GROUND_OCCLUSION = flag("ground-occlusion");
    private static boolean LAND_SIGHT = optional("land-sight");
    private static boolean CREATURE_PACE = flag("creature-pace");
    private static boolean QUICK_RESPONSE = optional("quick-response");
    private static boolean EVEN_FRAMES = optional("even-frames");
    private static boolean SKIN_LAYERS = flag("skin-layers");
    private static boolean FLOWING_CAPE = flag("flowing-cape");
    private static boolean LID_SWING = flag("lid-swing");
    private static boolean DOOR_SWING = optional("door-swing");
    private static boolean SOFT_GLINT = optional("soft-glint");
    private static boolean RESTING_ITEMS = flag("resting-items");
    private static boolean CHAT_ARRIVAL = optional("chat-arrival");
    private static boolean ITEM_PLAY = flag("item-play");
    private static boolean HOTBAR_GLIDE = optional("hotbar-glide");
    private static boolean WINDOW_POP = optional("window-pop");
    private static boolean POINTER_THEME = optional("pointer-theme");
    private static int POINTER_STYLE = read("pointer-style", 1, 1, 2);
    private static boolean POINTER_TRAIL = flag("pointer-trail");
    private static boolean POINTER_SOUND = flag("pointer-sound");
    private static int CHAT_STYLE = read("chat-style", 1, 1, 5);
    // heads in the tab list: 1 as the game decides by the server, 2 always, 3 never
    private static int TAB_HEADS = read("tab-heads", 1, 1, 3);
    private static boolean CHAT_SOUND = optional("chat-sound");
    private static int CHAT_SPEED = read("chat-speed", 100, 50, 300);
    private static boolean SHULKER_PEEK = flag("shulker-peek");
    private static boolean LOOK_PLATE = optional("look-plate");
    private static boolean PICKUP_NOTES = optional("pickup-notes");
    private static boolean GEAR_PLATE = optional("gear-plate");
    private static boolean EFFECT_TIMERS = optional("effect-timers");
    private static boolean PEEK_MAP = optional("peek-map");
    private static boolean PEEK_FOOD = optional("peek-food");
    private static boolean LOW_HEALTH = optional("low-health");
    private static boolean SMOOTH_SCROLL = optional("smooth-scroll");
    private static boolean CAT_EYES = optional("cat-eyes");
    private static final String FOG_CULLING = System.getProperty("honeydusk.fog-culling", VALUES.getProperty("fog-culling", "auto")).strip();
    private static boolean STARRY_SKY = flag("starry-sky");
    private static boolean AURORA = flag("aurora");
    private static boolean SHOOTING_STARS = flag("shooting-stars");
    private static boolean SKY_GLOW = flag("sky-glow");
    private static boolean CLOUD_SHADOWS = optional("cloud-shadows");
    private static boolean MORNING_MIST = optional("morning-mist");
    private static boolean SEA_GLOW = optional("sea-glow");
    private static boolean DRIFTING_SEEDS = optional("drifting-seeds");
    private static boolean CRUMBS = optional("crumbs");
    private static boolean CREATURE_CRUMBS = optional("creature-crumbs");
    private static boolean LAMP_LIFE = optional("lamp-life");
    private static boolean CLOUD_LAYERS = flag("cloud-layers");
    private static boolean CLOUD_STROKE = flag("cloud-stroke");
    private static boolean NETHER_MIST = flag("nether-mist");
    private static boolean PORTAL_MOTES = flag("portal-motes");
    private static boolean BREATHING_LIGHT = flag("breathing-light");
    private static boolean CAMERA_MOTION = optional("camera-motion");
    private static boolean PHOTO_MODE = optional("photo-mode");
    private static int ZOOM_LEVEL = read("zoom-level", 4, 2, 10);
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
    private static boolean SHADER_PACKS = optional("shader-packs");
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
    private static boolean SUN_SHADOWS = optional("sun-shadows");
    private static boolean HEAT_HAZE = flag("heat-haze");
    private static boolean UNDERWATER = flag("underwater");
    private static boolean ANTIALIASING = flag("antialiasing");
    private static boolean DEPTH_OF_FIELD = optional("depth-of-field");
    private static boolean WAVING_PLANTS = flag("waving-plants");
    private static boolean WAVING_LEAVES = flag("waving-leaves");
    private static boolean LANTERN_SWAY = optional("lantern-sway");
    private static boolean WAVING_WATER = optional("waving-water");
    private static boolean BIOME_ATMOSPHERE = flag("biome-atmosphere");
    private static boolean DYNAMIC_LIGHTS = flag("dynamic-lights");
    private static boolean COLORED_LIGHT = flag("colored-light");
    private static boolean AURORA_EVERYWHERE = optional("aurora-everywhere");
    private static boolean END_NEBULA = optional("end-nebula");
    private static int CLOUD_SPEED = read("cloud-speed", 100, 25, 400);
    private static int CLOUD_COUNT = read("cloud-count", 3, 1, 3);
    private static int CLOUD_SHADOW_STRENGTH = read("cloud-shadow-strength", 100, 25, 200);
    private static int BLOOM_STRENGTH = read("bloom-strength", 100, 25, 200);
    private static int SHAFT_STRENGTH = read("shaft-strength", 100, 25, 200);
    private static int GRADE_STRENGTH = read("grade-strength", 100, 25, 200);
    private static int AURORA_BRIGHTNESS = read("aurora-brightness", 100, 25, 200);
    private static int CREASE_STRENGTH = read("crease-strength", 100, 25, 200);
    private static boolean KEEP_FRAMES = optional("keep-frames");
    private static int FRAME_GOAL = read("frame-goal", 60, 30, 240);
    private static boolean WORLD_SCALE = optional("world-scale");
    private static int WORLD_SHARE = read("world-share", 70, 50, 80);
    private static int SUN_SHADOW_STRENGTH = read("sun-shadow-strength", 100, 25, 200);
    // how many blocks around the camera the shadows reach
    private static int SUN_SHADOW_DISTANCE = read("sun-shadow-distance", 80, 48, 160);
    private static int VIGNETTE_STRENGTH = read("vignette-strength", 100, 0, 300);
    private static int HAZE_STRENGTH = read("haze-strength", 100, 25, 200);
    private static int STAR_BRIGHTNESS = read("star-brightness", 100, 25, 200);
    private static int FOCUS_STRENGTH = read("focus-strength", 100, 25, 200);
    private static int LAMP_STRENGTH = read("lamp-strength", 100, 25, 200);
    private static int WIND_STRENGTH = read("wind-strength", 100, 0, 300);
    private static int AMBIENCE_AMOUNT = read("ambience-amount", 100, 25, 300);
    private static int METEOR_RATE = read("meteor-rate", 100, 25, 400);
    private static int CARRIED_STRENGTH = read("carried-strength", 100, 25, 200);
    private static int LANTERN_STRENGTH = read("lantern-strength", 100, 25, 200);
    private static int WAVE_STRENGTH = read("wave-strength", 100, 25, 150);
    private static int RAIN_AMOUNT = read("rain-amount", 100, 25, 200);
    private static int SPLASH_SIZE = read("splash-size", 100, 50, 200);
    private static int HOTBAR_SPEED = read("hotbar-speed", 100, 25, 200);
    private static int WINDOW_SPEED = read("window-speed", 100, 25, 200);
    private static int POINTER_SIZE = read("pointer-size", 2, 1, 4);
    private static int TRAIL_LENGTH = read("trail-length", 100, 50, 300);
    private static int DOOR_SPEED = read("door-speed", 100, 25, 200);
    private static int LID_SPEED = read("lid-speed", 100, 50, 200);
    private static int CAPE_STRENGTH = read("cape-strength", 100, 0, 200);
    private static int GLINT_STRENGTH = read("glint-strength", 100, 25, 200);
    private static int CAMERA_STRENGTH = read("camera-strength", 100, 25, 200);

    private HoneyduskOptions() {}

    public static boolean terrainBatching() { return Platform.TERRAIN_RENDERER && TERRAIN_BATCHING; }

    public static boolean faceCulling() { return terrainBatching() && FACE_CULLING; }

    public static boolean leafCulling() { return LEAF_CULLING; }

    public static boolean detailCulling() { return DETAIL_CULLING; }

    public static boolean farLeafCulling() { return faceCulling() && FAR_LEAF_CULLING && !PackState.drawing; }

    public static boolean translucentFaceCulling() { return faceCulling() && TRANSLUCENT_FACE_CULLING && !PackState.drawing; }

    public static boolean groundOcclusion() { return terrainBatching() && GROUND_OCCLUSION; }

    public static boolean landSight() { return terrainBatching() && LAND_SIGHT && !PackState.drawing; }

    // the picture of solid land that tells what is hidden
    public static boolean cover() { return landSight(); }

    public static boolean creaturePace() { return CREATURE_PACE && !Platform.SODIUM && !PackState.drawing; }

    public static boolean quickResponse() { return QUICK_RESPONSE; }

    public static boolean evenFrames() { return EVEN_FRAMES; }

    public static boolean skinLayers() { return SKIN_LAYERS; }

    public static boolean flowingCape() { return FLOWING_CAPE; }

    public static boolean restingItems() { return RESTING_ITEMS; }

    public static boolean catEyes() { return CAT_EYES; }

    public static boolean shulkerPeek() { return SHULKER_PEEK; }

    public static boolean lookPlate() { return LOOK_PLATE; }

    public static boolean pickupNotes() { return PICKUP_NOTES; }

    public static boolean gearPlate() { return GEAR_PLATE; }

    public static boolean effectTimers() { return EFFECT_TIMERS; }

    public static boolean peekMap() { return PEEK_MAP; }

    public static boolean peekFood() { return PEEK_FOOD; }

    public static boolean lowHealth() { return LOW_HEALTH; }

    public static boolean smoothScroll() { return SMOOTH_SCROLL; }

    public static boolean lidSwing() { return LID_SWING; }

    public static boolean doorSwing() { return DOOR_SWING; }

    public static boolean softGlint() { return SOFT_GLINT; }

    public static boolean fogCulling(boolean softwareRasteriser) {
        if (!terrainBatching() || PackState.drawing || "false".equalsIgnoreCase(FOG_CULLING)) return false;
        return "true".equalsIgnoreCase(FOG_CULLING) || softwareRasteriser;
    }

    public static boolean visuals() { return VISUALS; }

    // a shader pack shades the land, the sky and the clouds by itself
    private static boolean shading() { return VISUALS && !IrisPacks.on(); }

    // what is written into the programs of the land and laid over the picture rests while a pack of Honeydusk's own page draws both
    private static boolean painting() { return VISUALS && !PackState.drawing; }

    public static boolean starrySky() { return shading() && STARRY_SKY; }

    public static boolean aurora() { return shading() && AURORA; }

    public static boolean endNebula() { return shading() && END_NEBULA; }

    public static boolean auroraEverywhere() { return shading() && AURORA_EVERYWHERE; }

    public static boolean dynamicLights() { return painting() && DYNAMIC_LIGHTS; }

    public static boolean coloredLight() { return painting() && COLORED_LIGHT; }

    public static boolean skyGlow() { return shading() && SKY_GLOW; }

    public static boolean morningMist() { return shading() && MORNING_MIST; }

    public static boolean seaGlow() { return painting() && SEA_GLOW; }

    public static boolean driftingSeeds() { return VISUALS && DRIFTING_SEEDS; }

    public static boolean crumbs() { return VISUALS && CRUMBS; }

    public static boolean creatureCrumbs() { return VISUALS && CREATURE_CRUMBS; }

    public static boolean lampLife() { return VISUALS && LAMP_LIFE; }

    public static boolean cloudShadows() { return shading() && SHADERS && CLOUD_SHADOWS; }

    public static boolean menuPanorama() { return MENU_PANORAMA; }

    public static boolean modelGapFix() { return MODEL_GAP_FIX; }

    public static boolean shaderPacks() { return SHADER_PACKS; }

    public static boolean cloudStroke() { return shading() && CLOUD_LAYERS && CLOUD_STROKE; }

    public static boolean cloudLayers() { return shading() && CLOUD_LAYERS; }

    // whether the clouds' shader is written for the layers, shown or not
    public static boolean cloudLayersWritten() { return CLOUD_LAYERS; }

    public static boolean biomeAtmosphere() { return shading() && BIOME_ATMOSPHERE; }

    public static boolean wavingPlants() { return painting() && WAVING_PLANTS; }

    public static boolean shaders() { return shading() && SHADERS; }

    public static boolean fastShaders() { return FAST_SHADERS; }

    public static boolean bloom() { return painting() && BLOOM; }

    public static boolean lightShafts() { return painting() && LIGHT_SHAFTS; }

    public static boolean colorGrading() { return painting() && COLOR_GRADING; }

    public static boolean ambientOcclusion() { return painting() && AMBIENT_OCCLUSION; }

    public static boolean sunShadows() { return Platform.TERRAIN_RENDERER && shading() && SHADERS && SUN_SHADOWS; }

    // whether the land's shader is written with the shadows in it, shown or not
    public static boolean sunShadowsWritten() { return SUN_SHADOWS; }

    // the same for what moves in the wind, for the hues of lava and for the glint: whether the shaders are given them, shown or not
    public static boolean motionWritten() { return WAVING_PLANTS || WAVING_LEAVES || WAVING_WATER || LANTERN_SWAY; }

    public static boolean tintsWritten() { return BIOME_TINTS; }

    public static boolean glintWritten() { return SOFT_GLINT; }

    public static boolean heatHaze() { return painting() && HEAT_HAZE; }

    public static boolean underwater() { return painting() && UNDERWATER; }

    public static boolean antialiasing() { return painting() && ANTIALIASING; }

    public static boolean depthOfField() { return painting() && DEPTH_OF_FIELD; }

    public static boolean wavingLeaves() { return painting() && WAVING_LEAVES; }
    public static boolean lanternSway() { return painting() && LANTERN_SWAY; }

    public static boolean wavingWater() { return painting() && WAVING_WATER; }

    public static boolean shootingStars() { return shading() && SHOOTING_STARS; }

    public static boolean fallingLeaves() { return VISUALS && FALLING_LEAVES; }

    public static boolean floatingPetals() { return VISUALS && FLOATING_PETALS; }

    public static boolean waterRipples() { return VISUALS && WATER_RIPPLES; }

    public static boolean boatWake() { return VISUALS && BOAT_WAKE; }

    public static boolean slantedRain() { return painting() && SLANTED_RAIN; }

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

    public static boolean lightningFlash() { return painting() && LIGHTNING_FLASH; }

    public static boolean waterfallFoam() { return VISUALS && WATERFALL_FOAM; }

    public static boolean endMotes() { return VISUALS && END_MOTES; }

    public static boolean waterMurk() { return painting() && WATER_MURK; }

    public static boolean marshLife() { return VISUALS && MARSH_LIFE; }

    public static boolean shoreLines() { return painting() && SHORE_LINES; }

    public static boolean biomeTints() { return painting() && BIOME_TINTS; }

    public static boolean cameraMotion() { return CAMERA_MOTION; }

    public static boolean photoMode() { return PHOTO_MODE; }

    public static int zoomLevel() { return ZOOM_LEVEL; }

    public static boolean chatArrival() { return CHAT_ARRIVAL; }

    public static int chatStyle() { return CHAT_STYLE; }

    public static boolean tabHeads(boolean gameWould) { return TAB_HEADS == 2 || TAB_HEADS != 3 && gameWould; }

    public static boolean chatSound() { return CHAT_ARRIVAL && CHAT_SOUND; }

    public static float chatSpeed() { return share(CHAT_SPEED); }

    public static boolean itemPlay() { return ITEM_PLAY; }
    public static boolean hotbarGlide() { return HOTBAR_GLIDE; }
    public static boolean windowPop() { return WINDOW_POP; }

    public static boolean pointerTheme() { return POINTER_THEME; }

    public static int pointerStyle() { return POINTER_STYLE; }

    public static boolean pointerTrail() { return POINTER_TRAIL; }

    public static boolean pointerSound() { return POINTER_SOUND; }

    public static boolean zoomScroll() { return ZOOM_SCROLL; }

    public static boolean zoomSmooth() { return ZOOM_SMOOTH; }

    public static boolean breathingLight() { return VISUALS && BREATHING_LIGHT; }

    public static boolean portalMotes() { return VISUALS && PORTAL_MOTES; }

    public static boolean netherMist() { return shading() && NETHER_MIST; }


    public static float cloudSpeed() { return share(CLOUD_SPEED); }

    public static int cloudCount() { return Math.max(1, Math.min(3, CLOUD_COUNT)); }

    public static float cloudShadowStrength() { return share(CLOUD_SHADOW_STRENGTH); }

    public static float bloomStrength() { return share(BLOOM_STRENGTH); }

    public static float shaftStrength() { return share(SHAFT_STRENGTH); }

    public static float gradeStrength() { return share(GRADE_STRENGTH); }

    public static float auroraBrightness() { return share(AURORA_BRIGHTNESS); }

    public static float creaseStrength() { return share(CREASE_STRENGTH); }

    public static boolean keepFrames() { return KEEP_FRAMES; }

    public static int frameGoal() { return Math.max(20, Math.min(500, FRAME_GOAL)); }

    public static boolean worldScale() { return WORLD_SCALE && heldBy("world-scale") == null; }

    // the part of the screen's width and height the world is drawn at, or may be drawn at least
    public static float worldShare() { return Math.max(0.5f, Math.min(1.0f, share(WORLD_SHARE))); }

    public static float sunShadowStrength() { return share(SUN_SHADOW_STRENGTH); }

    public static int sunShadowDistance() { return Math.max(32, Math.min(160, SUN_SHADOW_DISTANCE)); }

    public static float vignetteStrength() { return share(VIGNETTE_STRENGTH); }

    public static float hazeStrength() { return share(HAZE_STRENGTH); }

    public static float starBrightness() { return share(STAR_BRIGHTNESS); }

    public static float focusStrength() { return share(FOCUS_STRENGTH); }

    public static float lampStrength() { return share(LAMP_STRENGTH); }

    public static float windStrength() { return share(WIND_STRENGTH); }

    public static float ambienceAmount() { return share(AMBIENCE_AMOUNT); }

    public static float meteorRate() { return pace(METEOR_RATE); }

    public static float carriedStrength() { return share(CARRIED_STRENGTH); }

    public static float lanternStrength() { return share(LANTERN_STRENGTH); }

    public static float waveStrength() { return share(WAVE_STRENGTH); }

    public static float rainAmount() { return share(RAIN_AMOUNT); }

    public static float splashSize() { return share(SPLASH_SIZE); }

    public static float hotbarSpeed() { return pace(HOTBAR_SPEED); }

    public static float windowSpeed() { return pace(WINDOW_SPEED); }

    public static int pointerSize() { return Math.max(1, Math.min(4, POINTER_SIZE)); }

    public static float trailLength() { return share(TRAIL_LENGTH); }

    public static float doorSpeed() { return pace(DOOR_SPEED); }

    public static float lidSpeed() { return pace(LID_SPEED); }

    public static float capeStrength() { return share(CAPE_STRENGTH); }

    public static float glintStrength() { return share(GLINT_STRENGTH); }

    public static float cameraStrength() { return share(CAMERA_STRENGTH); }

    // a share something is sped up by, never so slow that it stands still
    private static float pace(int hundredths) { return Math.max(0.1f, share(hundredths)); }

    private static float share(int hundredths) { return Math.max(0, Math.min(400, hundredths)) / 100.0f; }

    public static int changes() { return changes; }

    // something beside the switches has changed what they do
    public static void changed() { changes++; }

    private static final java.util.Set<String> LAND = java.util.Set.of("terrain-batching", "face-culling", "leaf-culling", "detail-culling", "far-leaf-culling",
            "translucent-face-culling", "ground-occlusion", "creature-pace", "sun-shadows", "waving-plants", "waving-leaves", "waving-water", "lantern-sway",
            "shore-lines", "water-murk", "land-sight", "world-scale");
    private static final java.util.Set<String> SHADED = java.util.Set.of("starry-sky", "aurora", "aurora-everywhere", "shooting-stars", "sky-glow", "morning-mist",
            "cloud-shadows", "cloud-stroke", "cloud-layers", "biome-atmosphere", "nether-mist", "end-nebula", "shaders", "world-scale");

    // what else rests while a pack of Honeydusk's own page draws the land and the picture
    private static final java.util.Set<String> PAINTED = java.util.Set.of("far-leaf-culling", "translucent-face-culling", "land-sight",
            "creature-pace", "sun-shadows", "waving-plants", "waving-leaves", "waving-water", "lantern-sway", "shore-lines", "water-murk", "biome-tints", "dynamic-lights",
            "colored-light", "sea-glow", "bloom", "light-shafts", "color-grading", "ambient-occlusion", "heat-haze", "underwater", "antialiasing",
            "depth-of-field", "lightning-flash", "slanted-rain", "fast-shaders");

    // what a switch rests for however it is set: what the game lacks, sodium, iris, the pack that shades the world, or null
    public static String heldBy(String key) {
        String lacks = Lacks.of(key);
        if (lacks != null) return lacks;
        if (Platform.SODIUM && LAND.contains(key)) return "sodium";
        if (IrisPacks.INSTALLED && key.equals("world-scale")) return "iris";
        return IrisPacks.on() && SHADED.contains(key) || PackState.drawing && PAINTED.contains(key) ? "pack" : null;
    }

    public static int lowest(String key) { return RANGES.get(key)[0]; }

    public static int highest(String key) { return RANGES.get(key)[1]; }

    public static int standard(String key) { return STANDARD.get(key) instanceof Integer number ? number : 0; }

    // whether a switch or a number stands anywhere but where the mod sets it
    public static boolean moved(String key) {
        if (Lacks.of(key) != null) return false;
        Object standard = STANDARD.get(key);
        if (standard instanceof Integer number) return number(key) != number;
        return standard instanceof Boolean on && get(key) != on;
    }

    public static java.util.Set<String> keys() { return STANDARD.keySet(); }

    public static void reset(String key) {
        if (!moved(key)) return;
        if (STANDARD.get(key) instanceof Integer number) number(key, number);
        else set(key, !get(key));
    }

    // each option's field, looked up once
    private static final java.util.Map<String, java.lang.reflect.Field> FIELDS = new java.util.concurrent.ConcurrentHashMap<>();

    private static java.lang.reflect.Field field(String key) throws NoSuchFieldException {
        var known = FIELDS.get(key);
        if (known == null) FIELDS.put(key, known = HoneyduskOptions.class.getDeclaredField(key.toUpperCase(java.util.Locale.ROOT).replace('-', '_')));
        return known;
    }

    public static boolean get(String key) {
        try {
            var field = field(key);
            return field.getType() == boolean.class && field.getBoolean(null);
        } catch (ReflectiveOperationException unknown) {
            return false;
        }
    }

    public static void set(String key, boolean value) {
        if (Lacks.of(key) != null) return;
        try {
            var field = field(key);
            if (field.getType() == boolean.class) field.setBoolean(null, value);
            changes++;
        } catch (ReflectiveOperationException unknown) {
            Honeydusk.LOG.warn("No switch is called {}", key);
        }
    }

    public static int number(String key) {
        try {
            var field = field(key);
            return field.getType() == int.class ? field.getInt(null) : 0;
        } catch (ReflectiveOperationException unknown) {
            return 0;
        }
    }

    public static void number(String key, int value) {
        try {
            var field = field(key);
            if (field.getType() == int.class) field.setInt(null, value);
            changes++;
        } catch (ReflectiveOperationException unknown) {
            Honeydusk.LOG.warn("No number is called {}", key);
        }
    }

    // the player's own value of each switch that is turned over for a moment
    private static final java.util.Map<String, Boolean> LENT = new java.util.HashMap<>();

    // turns a switch over without it counting as the player's choice
    public static void lend(String key, boolean value) {
        try {
            var field = HoneyduskOptions.class.getDeclaredField(key.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
            LENT.putIfAbsent(key, field.getBoolean(null));
            field.setBoolean(null, value);
        } catch (ReflectiveOperationException unknown) {
            Honeydusk.LOG.warn("No switch is called {}", key);
        }
    }

    public static void giveBack() {
        if (LENT.isEmpty()) return;
        for (var each : LENT.entrySet()) {
            try {
                HoneyduskOptions.class.getDeclaredField(each.getKey().toUpperCase(java.util.Locale.ROOT).replace('-', '_')).setBoolean(null, each.getValue());
            } catch (ReflectiveOperationException unknown) {
                Honeydusk.LOG.warn("No switch is called {}", each.getKey());
            }
        }
        LENT.clear();
    }

    public static void save() {
        giveBack();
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
        try {
            write(values, file, "Honeydusk");
        } catch (IOException unwritable) {
            Honeydusk.LOG.warn("Could not write {}: {}", file, unwritable.toString());
        }
    }

    // written beside the file and moved over it, so a crash leaves the old file or the whole new one
    public static void write(Properties values, Path file, String title) throws IOException {
        var beside = file.resolveSibling(file.getFileName() + ".tmp");
        try (var output = Files.newOutputStream(beside)) {
            values.store(output, title);
        }
        try {
            Files.move(beside, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException refused) {
            Files.move(beside, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static int read(String key, int otherwise, int low, int high) {
        STANDARD.put(key, otherwise);
        RANGES.put(key, new int[] {low, high});
        try {
            return Math.clamp(Integer.parseInt(System.getProperty("honeydusk." + key, VALUES.getProperty(key, String.valueOf(otherwise))).strip()), low, high);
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
            } catch (IOException | IllegalArgumentException unreadable) {
                Honeydusk.LOG.warn("Could not read {}: {}", file, unreadable.toString());
            }
        }
        return values;
    }
}
