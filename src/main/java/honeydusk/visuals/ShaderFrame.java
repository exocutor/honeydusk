package honeydusk.visuals;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import honeydusk.HoneyduskOptions;
import honeydusk.light.LightVolume;
import honeydusk.light.PostLights;

final class ShaderFrame {
    // four-float slots of the frame's uniform block, see frame.glsl for what each holds
    static final int SLOTS = 27 + PostLights.MAX * 2;
    // glows fade out over this many blocks past the frame's glow distance
    private static final float FADE_RANGE = 12.0f;
    // the fast look brightens a little, which makes up for the vibrance the full one gives
    private static final float LIFT = 1.04f;

    private boolean bloom, shafts, grade, ao, heat, dof, antialias;
    private final Matrix4f view = new Matrix4f();
    private final Matrix4f projection = new Matrix4f();
    private float time;
    private float fogNear, fogFar = 128.0f;
    private float sunU, sunV, sunVisible;
    private final float[] sunDir = new float[3];
    private final float[] shaftColor = new float[3];
    private float lampStrength = 0.9f;
    private float generalGlow;
    private float bloomStrength = 1.0f;
    private float glowDistance = 48.0f;
    private float haze;
    private float heatAmount;
    // 0 air, 1 water, 2 lava
    private int medium;
    private final float[] mediumColor = new float[3];
    private final float[] mediumDeep = new float[3];
    private float clarity;
    private float depthBelow;
    private float skyExposure = 1.0f;
    private final float[] skyColor = new float[3];
    private final float[] fogColor = new float[3];
    private final float[] camPos = new float[3];
    private final float[] shadowTint = {1.0f, 1.0f, 1.0f};
    private final float[] highTint = {1.0f, 1.0f, 1.0f};
    private float saturation = 1.0f;
    private static float edges;
    private float vignette = 0.08f;
    private final float[] gradeColor = {1.0f, 1.0f, 1.0f};
    private float gradeStrength;
    private float vibrance;
    private float aspect = 1.0f;
    private boolean depthZeroToOne;
    private float skyDepth = 1.0f;
    private float sunUp;
    private final float[] cloudPlace = new float[4];
    private final float[] cloudSize = new float[4];

    private final float[] targetShadow = new float[3];
    private final float[] targetHigh = new float[3];
    private long lastNanos;
    private long lastLavaScan;
    private float lavaNear;
    private float smoothHeat;

    void gather(Minecraft game) {
        bloom = HoneyduskOptions.bloom() && PostShaders.bloomBuilt();
        shafts = HoneyduskOptions.lightShafts() && PostShaders.shaftsBuilt();
        grade = HoneyduskOptions.colorGrading();
        ao = HoneyduskOptions.ambientOcclusion() && PostShaders.creasesBuilt();
        heat = HoneyduskOptions.heatHaze();
        dof = HoneyduskOptions.depthOfField() && PostShaders.focusBuilt();
        antialias = HoneyduskOptions.antialiasing();
        var level = game.level;
        var state = game.gameRenderer.gameRenderState().levelRenderState;
        if (level == null || !FrameCamera.read(game)) return;
        projection.set(FrameCamera.projection);
        view.set(FrameCamera.view);
        var window = game.getWindow();
        aspect = window.getWidth() / (float) Math.max(1, window.getHeight());
        depthZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        // a projection whose depth runs backwards leaves the open sky at 0
        skyDepth = projection.m32() > 0.0f ? 0.0f : 1.0f;

        long now = honeydusk.Clock.nanos();
        float seconds = lastNanos == 0L ? 0.016f : Math.min(0.25f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        float ease = 1.0f - (float) Math.exp(-seconds * 2.5f);
        time = (now % 3600000000000L) / 1.0e9f;
        float fogEnd = FrameCamera.fogEnd > 1.0f ? FrameCamera.fogEnd : honeydusk.render.FogReach.closing();
        fogFar = fogEnd > 1.0f && fogEnd < 100000.0f ? fogEnd : game.options.getEffectiveRenderDistance() * 16.0f;
        // where the fog's start is not known it is taken to gather over the far half of its reach
        fogNear = FrameCamera.fogEnd > 1.0f ? Math.clamp(FrameCamera.fogStart, 0.0f, fogFar - 1.0f) : fogFar * 0.5f;

        var pos = FrameCamera.pos;
        camPos[0] = (float) (pos.x - Math.floor(pos.x / 256.0) * 256.0);
        camPos[1] = (float) (pos.y - Math.floor(pos.y / 256.0) * 256.0);
        camPos[2] = (float) (pos.z - Math.floor(pos.z / 256.0) * 256.0);
        var eye = BlockPos.containing(pos);

        boolean nether = level.dimension() == Level.NETHER;
        boolean end = level.dimension() == Level.END;
        boolean hasSky = level.dimensionType().hasSkyLight();
        float rain = level.getRainLevel(1.0f);
        set(fogColor, FrameCamera.fogColor[0], FrameCamera.fogColor[1], FrameCamera.fogColor[2]);
        var sky = state.skyRenderState;
        if (sky.skyColor != null) set(skyColor, sky.skyColor.x(), sky.skyColor.y(), sky.skyColor.z());

        boolean under = medium == 1;
        medium = FrameCamera.medium == FogType.WATER ? 1 : FrameCamera.medium == FogType.LAVA ? 2 : 0;
        float daylight = Math.clamp(Mth.cos(sky.sunAngle) * 2.0f + 0.5f, 0.0f, 1.0f);
        if (medium != 1) clarity = 0.0f;
        if (medium == 1) {
            int above = 0;
            var probe = new BlockPos.MutableBlockPos();
            while (above < 32 && level.getFluidState(probe.set(eye.getX(), eye.getY() + above + 1, eye.getZ())).is(FluidTags.WATER)) above++;
            // the depth is counted in blocks and the light in steps, so both are followed smoothly once the eye is under
            float follow = under ? ease : 1.0f;
            depthBelow += (above + 0.5f - depthBelow) * follow;
            // only water open to the sky is lit from above: a flooded cave stays dim
            float open = level.getBrightness(LightLayer.SKY, eye) / 15.0f;
            float lit = hasSky && HoneyduskOptions.underwater() ? daylight * open * (1.0f - rain * 0.5f) * Math.max(0.0f, 1.0f - depthBelow / 32.0f) : 0.0f;
            clarity += (lit - clarity) * follow;
            set(mediumColor, 1.02f, 1.03f, 0.94f);
            set(mediumDeep, fogColor[0] * 1.1f, fogColor[1] * 1.1f, fogColor[2] * 1.1f);
        } else if (medium == 2) {
            set(mediumColor, 1.0f, 0.72f, 0.45f);
            set(mediumDeep, 0.55f, 0.16f, 0.02f);
        }

        // worlds without a sky have none to reflect or to be open to
        float open = hasSky ? level.getBrightness(LightLayer.SKY, eye) / 15.0f : 0.0f;
        skyExposure += (open - skyExposure) * ease;

        sunVisible = 0.0f;
        sunUp = 0.0f;
        set(shaftColor, 0.0f, 0.0f, 0.0f);
        float day = 0.0f;
        float golden = 0.0f;
        if (!nether && !end) {
            day = gatherSun(sky.sunAngle, sky.sunriseAndSunsetColor == null ? null : new float[] {sky.sunriseAndSunsetColor.x(),
                    sky.sunriseAndSunsetColor.y(), sky.sunriseAndSunsetColor.z(), sky.sunriseAndSunsetColor.w()}, rain);
            golden = sky.sunriseAndSunsetColor == null ? 0.0f : sky.sunriseAndSunsetColor.w() * (1.0f - rain * 0.7f);
        }

        glowDistance = 48.0f;
        haze = 0.35f;
        if (nether) {
            lampStrength = 0.7f;
            bloomStrength = 1.4f;
            generalGlow = 0.5f;
            glowDistance = 96.0f;
            haze = 0.8f;
            set(targetHigh, 1.02f, 1.0f, 0.98f);
            set(targetShadow, 1.01f, 0.99f, 0.98f);
        } else if (end) {
            // while a flash burns in the End's sky, what glows blooms wider
            float burst = EndFlash.intensity();
            lampStrength = 1.0f;
            bloomStrength = 1.6f + 0.7f * burst;
            generalGlow = 0.4f + 0.3f * burst;
            set(targetHigh, 1.0f, 0.98f, 1.03f);
            set(targetShadow, 0.99f, 0.98f, 1.03f);
        } else {
            float sunlit = day * skyExposure * (1.0f - rain * 0.5f);
            lampStrength = 1.0f - 0.85f * sunlit;
            bloomStrength = 1.8f - 0.8f * sunlit;
            generalGlow = 0.45f * (1.0f - sunlit);
            set(targetHigh, 1.0f, 1.0f, 1.0f);
            set(targetShadow, 1.0f - 0.02f * (1.0f - day), 1.0f - 0.01f * (1.0f - day), 1.0f + 0.03f * (1.0f - day));
        }
        // motes drifting in the water stay small sharp specks, not soft glows
        if (medium == 1) generalGlow = 0.0f;

        for (int channel = 0; channel < 3; channel++) {
            highTint[channel] += (targetHigh[channel] - highTint[channel]) * ease;
            shadowTint[channel] += (targetShadow[channel] - shadowTint[channel]) * ease;
        }

        // rain mutes the colours of the land
        saturation = (1.0f - (!nether && !end ? rain * 0.38f : 0.0f)) * (1.0f + Atmosphere.vivid() * 0.6f);
        vignette = 0.08f;
        gatherGrade(nether, end, day, golden, ease);
        LightVolume.frame();
        CloudShadows.gather(cloudPlace, cloudSize, pos.y, sunUp, rain, skyExposure);
        PostLights.gather(game, pos, game.getDeltaTracker().getGameTimeDeltaPartialTick(false),
                nether ? 0.65f : end ? 0.0f : day * skyExposure * (1.0f - rain * 0.5f));

        if (heat && now - lastLavaScan > 500000000L) {
            lastLavaScan = now;
            lavaNear = scanLava(level, eye);
        }
        float wanted = heat && medium == 0 ? Math.min(1.0f, (nether ? 0.4f : 0.0f) + 0.6f * lavaNear) : 0.0f;
        smoothHeat += (wanted - smoothHeat) * ease;
        heatAmount = smoothHeat < 0.01f ? 0.0f : smoothHeat;
    }

    private void gatherGrade(boolean nether, boolean end, float day, float golden, float ease) {
        float strength = 0.0f, red = 1.0f, green = 1.0f, blue = 1.0f, vivid = 0.0f;
        if (nether || end) {
            int glow = nether ? 0xFFC0A8 : 0xD6CCEA;
            red = (glow >> 16 & 255) / 255.0f;
            green = (glow >> 8 & 255) / 255.0f;
            blue = (glow & 255) / 255.0f;
            strength = 0.2f;
        } else if (Atmosphere.ready()) {
            float share = Atmosphere.fogShare();
            if (share > 0.001f) {
                red = Atmosphere.fogColor(0);
                green = Atmosphere.fogColor(1);
                blue = Atmosphere.fogColor(2);
            }
            strength = Math.min(0.22f, share * 0.22f);
            // night: toward blue-grey
            float night = (1.0f - day) * 0.25f * (1.0f - golden);
            float lean = night / Math.max(strength + night, 0.001f);
            red += (0.55f - red) * lean;
            green += (0.62f - green) * lean;
            blue += (0.78f - blue) * lean;
            strength = Math.max(strength, night);
            // golden hour: the whole scene leans into warm gold, the land as well as the sky
            float gold = golden * 0.3f * (1.0f - Atmosphere.covered());
            if (gold > 0.0f) {
                lean = gold / Math.max(strength + gold, 0.001f);
                red += (1.0f - red) * lean;
                green += (0.74f - green) * lean;
                blue += (0.34f - blue) * lean;
                strength = Math.max(strength, gold);
            }
            // underground: toward warm ochre
            float deep = Atmosphere.underground() * 0.22f;
            if (deep > 0.0f) {
                lean = deep / Math.max(strength + deep, 0.001f);
                red += (0.8f - red) * lean;
                green += (0.62f - green) * lean;
                blue += (0.38f - blue) * lean;
                strength = Math.max(strength, deep);
            }
            vivid = 0.25f * day * skyExposure;
        }
        gradeColor[0] += (red - gradeColor[0]) * ease;
        gradeColor[1] += (green - gradeColor[1]) * ease;
        gradeColor[2] += (blue - gradeColor[2]) * ease;
        gradeStrength += (strength - gradeStrength) * ease;
        vibrance += (vivid - vibrance) * ease;
    }

    private float gatherSun(float sunAngle, float[] sunrise, float rain) {
        // the sun stands at +Y at noon and turns about the east-west axis
        float across = -Mth.sin(sunAngle);
        float up = Mth.cos(sunAngle);
        float daylight = Math.clamp(up * 2.0f + 0.5f, 0.0f, 1.0f);
        boolean sun = up > -0.05f;
        float shown, red, green, blue, shaft;
        if (sun) {
            set(sunDir, across, up, 0.0f);
            sunUp = up;
            shown = smoothstep(-0.05f, 0.15f, up);
            red = 1.0f;
            green = 0.85f;
            blue = 0.58f;
            if (sunrise != null) {
                float low = sunrise[3] * 0.8f;
                red += (sunrise[0] - red) * low;
                green += (sunrise[1] - green) * low;
                blue += (sunrise[2] - blue) * low;
            }
            shaft = 0.3f;
        } else {
            set(sunDir, -across, -up, 0.0f);
            shown = smoothstep(0.05f, 0.25f, -up);
            red = 0.5f;
            green = 0.6f;
            blue = 0.85f;
            shaft = 0.12f;
        }
        float strength = shown * (1.0f - rain);
        // into view space, then through the projection
        float x = sunDir[0], y = sunDir[1], z = sunDir[2];
        float viewX = view.m00() * x + view.m10() * y + view.m20() * z;
        float viewY = view.m01() * x + view.m11() * y + view.m21() * z;
        float viewZ = view.m02() * x + view.m12() * y + view.m22() * z;
        float clipX = projection.m00() * viewX + projection.m10() * viewY + projection.m20() * viewZ;
        float clipY = projection.m01() * viewX + projection.m11() * viewY + projection.m21() * viewZ;
        float clipW = projection.m03() * viewX + projection.m13() * viewY + projection.m23() * viewZ;
        if (clipW > 0.0001f) {
            float screenX = clipX / clipW, screenY = clipY / clipW;
            sunU = screenX * 0.5f + 0.5f;
            sunV = screenY * 0.5f + 0.5f;
            float inView = 1.0f - smoothstep(1.0f, 1.6f, Math.max(Math.abs(screenX), Math.abs(screenY)));
            sunVisible = strength * (1.0f - rain * 0.85f) * inView * (medium == 0 ? 1.0f : 0.3f);
        } else {
            sunU = -2.0f;
            sunV = -2.0f;
            sunVisible = 0.0f;
        }
        float light = shaft * sunVisible;
        set(shaftColor, red * light, green * light, blue * light);
        return daylight;
    }

    private static float scanLava(Level level, BlockPos eye) {
        int nearest = 99;
        var pos = new BlockPos.MutableBlockPos();
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    if (!level.getFluidState(pos.set(eye.getX() + dx, eye.getY() + dy, eye.getZ() + dz)).is(FluidTags.LAVA)) continue;
                    nearest = Math.min(nearest, Math.max(Math.max(Math.abs(dx), Math.abs(dz)), Math.abs(dy)));
                }
            }
        }
        return nearest > 7 ? 0.0f : 1.0f - nearest / 8.0f;
    }

    void write(Std140Builder block) {
        block.putVec4(projection.m00(), projection.m11(), projection.m22(), projection.m32());
        block.putVec4(flag(bloom), flag(shafts && sunVisible > 0.002f), flag(ao), dof ? 1.0f + HoneyduskOptions.focusStrength() : 0.0f);
        block.putVec4(flag(grade), heat ? Math.min(1.0f, heatAmount * HoneyduskOptions.hazeStrength()) : 0.0f, honeydusk.budget.WorldScale.gathering() ? 2.0f : flag(antialias), medium);
        block.putVec4(time, fogFar, skyExposure, generalGlow);
        block.putVec4(sunU, sunV, sunVisible, aspect);
        block.putVec4(sunDir[0], sunDir[1], sunDir[2], flag(depthZeroToOne));
        float shaft = HoneyduskOptions.shaftStrength();
        block.putVec4(shaftColor[0] * shaft, shaftColor[1] * shaft, shaftColor[2] * shaft, bloomStrength * HoneyduskOptions.bloomStrength());
        block.putVec4(skyColor[0], skyColor[1], skyColor[2], saturation);
        block.putVec4(fogColor[0], fogColor[1], fogColor[2], edges());
        block.putVec4(shadowTint[0], shadowTint[1], shadowTint[2], Math.min(1.0f, gradeStrength * HoneyduskOptions.gradeStrength()));
        block.putVec4(highTint[0], highTint[1], highTint[2], vibrance);
        block.putVec4(gradeColor[0], gradeColor[1], gradeColor[2], clarity);
        block.putVec4(mediumColor[0], mediumColor[1], mediumColor[2], depthBelow);
        block.putVec4(mediumDeep[0], mediumDeep[1], mediumDeep[2], haze);
        block.putVec4(camPos[0], camPos[1], camPos[2], skyDepth);
        // the camera's rotation turned back: its rows as columns
        block.putVec4(view.m00(), view.m10(), view.m20(), 0.0f);
        block.putVec4(view.m01(), view.m11(), view.m21(), 0.0f);
        block.putVec4(view.m02(), view.m12(), view.m22(), 0.0f);
        block.putVec4(lampStrength * HoneyduskOptions.lampStrength(), glowDistance, FADE_RANGE, flag(HoneyduskOptions.breathingLight()));
        block.putVec4(cloudPlace[0], cloudPlace[1], cloudPlace[2], cloudPlace[3]);
        block.putVec4(cloudSize[0], cloudSize[1], fogNear, HoneyduskOptions.creaseStrength());
        float across = 1.0f / projection.m00(), up = 1.0f / projection.m11();
        block.putVec4(-view.m00() * across - view.m01() * up - view.m02(), -view.m10() * across - view.m11() * up - view.m12(),
                -view.m20() * across - view.m21() * up - view.m22(), 1.0f / (fogFar * 0.55f));
        block.putVec4(view.m00() * across * 2.0f, view.m10() * across * 2.0f, view.m20() * across * 2.0f, 0.0f);
        block.putVec4(view.m01() * up * 2.0f, view.m11() * up * 2.0f, view.m21() * up * 2.0f, 0.0f);
        writeTone(block);
        PostLights.write(block, time);
    }

    // how dark the picture's edges are made. a picture gathered over the frames gets them once it is whole, so that they stay in place while the land moves
    private float edges() {
        float dark = grade ? vignette * HoneyduskOptions.vignetteStrength() : 0.0f;
        if (!honeydusk.budget.WorldScale.gathering()) return dark;
        edges = dark;
        return 0.0f;
    }

    static float takeEdges() {
        float dark = edges;
        edges = 0.0f;
        return dark;
    }

    private void writeTone(Std140Builder block) {
        if (!grade) {
            block.putVec4(LIFT, LIFT, LIFT, 0.0f);
            block.putVec4(0.0f, 0.0f, 0.0f, 0.0f);
            return;
        }
        block.putVec4(LIFT * (shadowTint[0] + highTint[0]) * 0.5f, LIFT * (shadowTint[1] + highTint[1]) * 0.5f, LIFT * (shadowTint[2] + highTint[2]) * 0.5f,
                edges());
        float luma = Math.max(0.05f, gradeColor[0] * 0.2126f + gradeColor[1] * 0.7152f + gradeColor[2] * 0.0722f);
        float lean = Math.min(1.0f, gradeStrength * HoneyduskOptions.gradeStrength()) * 0.6f;
        block.putVec4((gradeColor[0] / luma - 1.0f) * lean, (gradeColor[1] / luma - 1.0f) * lean, (gradeColor[2] / luma - 1.0f) * lean, 0.0f);
    }

    private static float flag(boolean on) { return on ? 1.0f : 0.0f; }

    private static float smoothstep(float low, float high, float value) {
        float share = Math.clamp((value - low) / (high - low), 0.0f, 1.0f);
        return share * share * (3.0f - 2.0f * share);
    }

    private static void set(float[] color, float red, float green, float blue) {
        color[0] = red;
        color[1] = green;
        color[2] = blue;
    }
}