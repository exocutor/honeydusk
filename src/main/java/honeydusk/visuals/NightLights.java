package honeydusk.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Matrix4f;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Draw;
import honeydusk.render.SkySight;

public final class NightLights {
    // curtains and streaks add their light to the sky and are seen from either side
    private static final RenderPipeline PIPELINE = Draw.pipeline("pipeline/honeydusk_night_lights", "core/position_color",
            Identifier.withDefaultNamespace("core/position_color"), DefaultVertexFormat.POSITION_COLOR, false, BlendFunction.OVERLAY, false, false, false);
    private static final int CURTAINS = 4;
    private static final int COLUMNS = 180;
    // a shooting star's tail is drawn in this many steps, its head as a disc of this many rays
    private static final int STAR_STEPS = 8, STAR_RAYS = 10, STARS = 6;
    private static final int MAX_VERTICES = CURTAINS * (COLUMNS - 1) * 24 + STARS * (2 * STAR_STEPS * 6 + 2 * STAR_RAYS * 3);
    private static final int VERTEX_SIZE = DefaultVertexFormat.POSITION_COLOR.getVertexSize();
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(MAX_VERTICES * VERTEX_SIZE);
    private static final Random RANDOM = new Random();
    private static GpuBuffer buffer;
    private static GpuBufferSlice transform;
    private static int vertices;
    // how strongly the aurora shows here, eased so crossing into a cold land brings it up slowly
    private static float aurora;
    private static long auroraAt;
    private static float glow;

    private NightLights() {}

    // how bright the aurora burns in this frame
    static float glow() { return glow; }

    public static void prepare(SkyRenderState sky) {
        NightSky.prepare(sky.starBrightness, sky.starAngle, sky.sunAngle);
        vertices = 0;
        glow = 0.0f;
        boolean auroras = HoneyduskOptions.aurora();
        boolean shooting = HoneyduskOptions.shootingStars();
        var game = Minecraft.getInstance();
        var level = game.level;
        if (level == null || game.player == null || SkySight.unseen() || !auroras && !shooting) return;
        boolean sunlit = level.dimensionType().hasSkyLight() && sky.skyColor != null;
        if (!sunlit) return;
        float night = Atmosphere.dark(sky.starBrightness);
        double time = CLOCK.at(level.getGameTime() + game.getDeltaTracker().getGameTimeDeltaPartialTick(false), game.isPaused());
        long day = (long) Math.floor((time + 12000.0) / 24000.0);
        boolean cold = level.getBiome(game.player.blockPosition()).value().getBaseTemperature() < 0.3f;
        float wanted = cold || HoneyduskOptions.auroraEverywhere() ? 1.0f : hash(day * 7L + 3L) % 5L == 0L ? 0.55f : 0.0f;
        // an aurora asked for by command comes up in three seconds and goes as slowly as any other
        double asked = time - askedAurora;
        if (asked >= 0.0 && asked < ASKED_AURORA) wanted = 1.0f;
        long now = honeydusk.Clock.nanos();
        float seconds = Math.clamp((now - auroraAt) / 1.0e9f, 0.0f, 0.25f);
        auroraAt = now;
        aurora += (wanted - aurora) * (1.0f - (float) Math.exp(-seconds * (asked >= 0.0 && asked < 60.0 ? 2.5f : 0.6f)));
        // the aurora waits for the full dark
        float deep = smooth(0.68f, 1.0f, night);
        if (auroras) glow = deep * aurora * HoneyduskOptions.auroraBrightness();
        if (night <= 0.01f || aurora <= 0.01f && !shooting) return;
        var builder = Draw.builder(BYTES, DefaultVertexFormat.POSITION_COLOR, false);
        int count = 0;
        if (glow > 0.005f) count += aurora(builder, time, glow);
        if (night > 0.01f && shooting) count += shootingStars(builder, time, day, night);
        if (count == 0) return;
        try (var mesh = builder.buildOrThrow()) {
            if (buffer == null) {
                buffer = Draw.buffer("Honeydusk night lights", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, MAX_VERTICES * VERTEX_SIZE);
            }
            var data = mesh.vertexBuffer();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0, data.remaining()), data);
            vertices = count;
        }
    }

    public static void place() {
        if (vertices > 0) transform = Draw.transform(new Matrix4f(RenderSystem.getModelViewStack()), 1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void render(RenderPass pass) {
        if (vertices > 0) draw(pass, PIPELINE, buffer, vertices);
    }

    private static void draw(RenderPass pass, RenderPipeline pipeline, GpuBuffer buffer, int count) {
        if (buffer == null || transform == null) return;
        pass.pushDebugGroup(() -> "Honeydusk sky lights");
        Draw.begin(pass, pipeline, transform);
        Draw.triangles(pass, buffer, VERTEX_SIZE, 0, count);
        pass.popDebugGroup();
    }

    private static long hash(long value) {
        value ^= value >>> 33;
        value *= -49064778989728563L;
        value ^= value >>> 33;
        return value & Long.MAX_VALUE;
    }

    private static void dome(float[] point, double azimuth, double elevation) {
        point[0] = (float) (Math.sin(azimuth) * Math.cos(elevation) * 100.0);
        point[1] = (float) (Math.sin(elevation) * 100.0);
        point[2] = (float) (-Math.cos(azimuth) * Math.cos(elevation) * 100.0);
    }

    private static final float[] CURTAIN_NORTH = {210.0f, 300.0f, 400.0f, 520.0f}, CURTAIN_FOOT = {84.0f, 100.0f, 118.0f, 134.0f},
            CURTAIN_TALL = {170.0f, 195.0f, 220.0f, 240.0f}, CURTAIN_LIGHT = {1.0f, 0.78f, 0.58f, 0.42f};
    // how wide a curtain fades out towards its folds, as a turn of the eye
    private static final double FOLD_FADE = 0.2;
    private static final float[] ROW_HEIGHT = {-0.05f, 0.03f, 0.3f, 0.66f, 1.0f}, ROW_LIGHT = {0.0f, 1.0f, 0.64f, 0.36f, 0.0f};
    private static final float[][] ROW_COLOR = {{0.95f, 0.38f, 0.62f}, {0.34f, 1.0f, 0.52f}, {0.2f, 0.95f, 0.62f}, {0.3f, 0.56f, 1.0f}, {0.74f, 0.32f, 0.96f}};

    private static int aurora(BufferBuilder builder, double time, float strength) {
        var rows = new float[COLUMNS][ROW_HEIGHT.length][3];
        var glow = new float[COLUMNS];
        double[] azimuth = new double[COLUMNS], open = new double[COLUMNS];
        int count = 0;
        for (int curtain = 0; curtain < CURTAINS; curtain++) {
            float north = CURTAIN_NORTH[curtain], footHeight = CURTAIN_FOOT[curtain], tall = CURTAIN_TALL[curtain];
            for (int column = 0; column < COLUMNS; column++) {
                double along = column / (COLUMNS - 1.0);
                double east = (along * 2.0 - 1.0) * 430.0 + Math.sin(time * 0.0011 + curtain * 2.1) * 26.0;
                double away = north + Math.sin(along * 8.5 + time * 0.0042 + curtain * 2.3) * 46.0
                        + Math.sin(along * 21.0 - time * 0.0069 + curtain * 1.1) * 19.0 + Math.sin(along * 57.0 + time * 0.011 + curtain * 3.7) * 7.0;
                azimuth[column] = Math.atan2(east, away);
                double ray = 0.5 + 0.5 * Math.sin(along * 151.0 + time * 0.021 + curtain * 1.7) * Math.sin(along * 89.0 - time * 0.013 + curtain * 0.6);
                double patch = 0.5 + 0.5 * Math.sin(along * 5.3 + time * 0.0031 + curtain * 1.3);
                double wave = 0.72 + 0.28 * Math.sin(along * 3.1 - time * 0.019 + curtain * 0.9);
                double ends = 1.0 - smooth(0.4f, 0.92f, (float) (Math.abs(azimuth[column]) / Math.atan(430.0 / north)));
                glow[column] = (float) (strength * CURTAIN_LIGHT[curtain] * (0.3 + 0.7 * patch) * (0.5 + 0.5 * ray) * wave * ends);
                double top = tall * (0.55 + 0.45 * ray) * (0.75 + 0.25 * patch);
                for (int row = 0; row < ROW_HEIGHT.length; row++) {
                    double up = footHeight + top * ROW_HEIGHT[row];
                    double far = Math.sqrt(east * east + up * up + away * away);
                    rows[column][row][0] = (float) (east / far * 100.0);
                    rows[column][row][1] = (float) (up / far * 100.0);
                    rows[column][row][2] = (float) (-away / far * 100.0);
                }
            }
            // a fold seen edge-on would crowd into a hard bright line, so the light goes out towards it over a stretch of sky
            for (int column = 0; column < COLUMNS; column++) {
                int before = Math.max(0, column - 1), after = Math.min(COLUMNS - 1, column + 1);
                double flat = Math.atan((after * 2.0 / (COLUMNS - 1.0) - 1.0) * 430.0 / north) - Math.atan((before * 2.0 / (COLUMNS - 1.0) - 1.0) * 430.0 / north);
                open[column] = Math.clamp(((azimuth[after] - azimuth[before]) / flat - 0.05) / 0.7, 0.0, 1.0);
            }
            for (int column = 1; column < COLUMNS; column++) open[column] = Math.min(open[column], open[column - 1] + Math.abs(azimuth[column] - azimuth[column - 1]) / FOLD_FADE);
            for (int column = COLUMNS - 2; column >= 0; column--) open[column] = Math.min(open[column], open[column + 1] + Math.abs(azimuth[column] - azimuth[column + 1]) / FOLD_FADE);
            for (int column = 0; column < COLUMNS; column++) glow[column] *= smooth(0.0f, 1.0f, (float) open[column]);
            for (int column = 0; column + 1 < COLUMNS; column++) {
                int next = column + 1;
                if (glow[column] <= 0.003f && glow[next] <= 0.003f) continue;
                for (int row = 0; row + 1 < ROW_HEIGHT.length; row++) {
                    ray(builder, rows[column][row], row, glow[column]);
                    ray(builder, rows[column][row + 1], row + 1, glow[column]);
                    ray(builder, rows[next][row], row, glow[next]);
                    ray(builder, rows[next][row], row, glow[next]);
                    ray(builder, rows[column][row + 1], row + 1, glow[column]);
                    ray(builder, rows[next][row + 1], row + 1, glow[next]);
                    count += 6;
                }
            }
        }
        return count;
    }

    private static void ray(BufferBuilder builder, float[] point, int row, float glow) {
        var color = ROW_COLOR[row];
        builder.addVertex(point[0], point[1], point[2]).setColor(color[0], color[1], color[2], Math.min(1.0f, glow * ROW_LIGHT[row]));
    }

    // how long an aurora asked for by command stays, in ticks, and when it was asked for
    private static final double ASKED_AURORA = 1200.0;
    private static double askedAurora = -1.0e12;
    // the time the lights move by
    private static final honeydusk.Clock.Even CLOCK = new honeydusk.Clock.Even();

    public static void testAurora(double time) { askedAurora = time; }

    private static final double ASKED_LIFE = 56.0;
    private static double askedStar = -1.0e12, askedAzimuth;

    public static void testStar(double time, float yawDegrees) {
        askedStar = time;
        askedAzimuth = Math.toRadians(yawDegrees + 180.0) - 0.28;
    }

    private static int shootingStars(BufferBuilder builder, double time, long day, float night) {
        boolean shower = hash(day * 13L + 1L) % 4L == 0L;
        int slotTicks = Math.max(20, Math.round((shower ? 40 : 240) / HoneyduskOptions.meteorRate()));
        long slot = (long) Math.floor(time / slotTicks);
        int count = 0;
        // back to the oldest that may still be flying
        for (long current = slot - 1L - 61 / slotTicks; current <= slot; current++) {
            RANDOM.setSeed(hash(current * 31L + 17L));
            if (RANDOM.nextFloat() > (shower ? 0.8f : 0.6f)) continue;
            double start = current * (double) slotTicks + RANDOM.nextInt(slotTicks);
            // a star takes two to three seconds to cross its stretch of sky
            double life = 38.0 + RANDOM.nextInt(24);
            double age = (time - start) / life;
            double azimuth = RANDOM.nextDouble() * Math.PI * 2.0;
            double elevation = Math.toRadians(28.0 + RANDOM.nextDouble() * 44.0);
            double course = RANDOM.nextDouble() * Math.PI * 2.0;
            double reach = Math.toRadians(26.0 + RANDOM.nextDouble() * 22.0);
            float green = RANDOM.nextFloat();
            if (age < 0.0 || age >= 1.0) continue;
            count += star(builder, (float) age, azimuth, elevation, course, reach, night, green);
        }
        double asked = (time - askedStar) / ASKED_LIFE;
        if (asked >= 0.0 && asked < 1.0) count += star(builder, (float) asked, askedAzimuth, Math.toRadians(46.0), 0.5, Math.toRadians(40.0), night, 0.2f);
        return count;
    }

    private static int star(BufferBuilder builder, float age, double azimuth, double elevation, double course, double reach, float night, float green) {
        // the course across the dome, mostly sloping down towards the horizon
        double turn = Math.cos(course) * reach;
        double fall = -Math.abs(Math.sin(course)) * reach * 0.8 - reach * 0.2;
        float front = age * (1.18f - 0.18f * age);
        float kindled = smooth(0.0f, 0.14f, age), dying = smooth(0.72f, 1.0f, age);
        float back = Math.max(0.0f, front - 0.5f * smooth(0.0f, 0.3f, age) * (1.0f - dying * 0.75f));
        float flare = (float) Math.exp(-Math.pow((age - 0.7f) / 0.06f, 2.0));
        float light = Math.min(1.0f, night * 1.6f) * kindled * (1.0f - dying) * (1.0f + 0.5f * flare);
        if (light <= 0.004f) return 0;
        float tailR = 0.55f + 0.1f * green, tailG = 0.78f + 0.2f * green, tailB = 1.0f - 0.25f * green;
        var points = new float[STAR_STEPS + 1][3];
        for (int step = 0; step <= STAR_STEPS; step++) {
            double at = back + (front - back) * step / STAR_STEPS;
            dome(points[step], azimuth + turn * at, elevation + fall * at);
        }
        float[] head = points[STAR_STEPS], before = points[STAR_STEPS - 1];
        float dx = head[0] - before[0], dy = head[1] - before[1], dz = head[2] - before[2];
        // across the streak: square to its flight and to the line of sight
        float sx = dy * head[2] - dz * head[1], sy = dz * head[0] - dx * head[2], sz = dx * head[1] - dy * head[0];
        float across = (float) Math.sqrt(sx * sx + sy * sy + sz * sz), along = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (across < 1.0e-5f || along < 1.0e-5f) return 0;
        sx /= across;
        sy /= across;
        sz /= across;
        int count = 0;
        // the wide faint thread, then the thin bright one inside it
        for (int thread = 0; thread < 2; thread++) {
            float wide = thread == 0 ? 0.95f : 0.25f, strength = thread == 0 ? 0.34f : 1.0f, taper = thread == 0 ? 0.7f : 0.5f, fade = thread == 0 ? 2.0f : 1.4f;
            for (int step = 0; step < STAR_STEPS; step++) {
                float near = step / (float) STAR_STEPS, far = (step + 1) / (float) STAR_STEPS;
                float nearWide = wide * (float) Math.pow(near, taper), farWide = wide * (float) Math.pow(far, taper);
                float nearLight = light * strength * (float) Math.pow(near, fade), farLight = light * strength * (float) Math.pow(far, fade);
                float[] from = points[step], to = points[step + 1];
                float nearR = tailR + (1.0f - tailR) * near, nearG = tailG + (0.97f - tailG) * near, nearB = tailB + (0.9f - tailB) * near;
                float farR = tailR + (1.0f - tailR) * far, farG = tailG + (0.97f - tailG) * far, farB = tailB + (0.9f - tailB) * far;
                builder.addVertex(from[0] + sx * nearWide, from[1] + sy * nearWide, from[2] + sz * nearWide).setColor(nearR, nearG, nearB, nearLight);
                builder.addVertex(to[0] + sx * farWide, to[1] + sy * farWide, to[2] + sz * farWide).setColor(farR, farG, farB, farLight);
                builder.addVertex(to[0] - sx * farWide, to[1] - sy * farWide, to[2] - sz * farWide).setColor(farR, farG, farB, farLight);
                builder.addVertex(from[0] + sx * nearWide, from[1] + sy * nearWide, from[2] + sz * nearWide).setColor(nearR, nearG, nearB, nearLight);
                builder.addVertex(to[0] - sx * farWide, to[1] - sy * farWide, to[2] - sz * farWide).setColor(farR, farG, farB, farLight);
                builder.addVertex(from[0] - sx * nearWide, from[1] - sy * nearWide, from[2] - sz * nearWide).setColor(nearR, nearG, nearB, nearLight);
                count += 6;
            }
        }
        // the head: a soft halo, swelling as the star flares, around a small white-hot point
        float ax = dx / along, ay = dy / along, az = dz / along;
        for (int disc = 0; disc < 2; disc++) {
            float radius = disc == 0 ? 2.3f * (0.8f + 0.9f * flare) : 0.6f * (1.0f + 0.5f * flare);
            float core = disc == 0 ? light * 0.55f : light;
            for (int ray = 0; ray < STAR_RAYS; ray++) {
                double fromAngle = ray * Math.PI * 2.0 / STAR_RAYS, toAngle = (ray + 1) * Math.PI * 2.0 / STAR_RAYS;
                float fromAlong = (float) Math.cos(fromAngle) * radius, fromAcross = (float) Math.sin(fromAngle) * radius;
                float toAlong = (float) Math.cos(toAngle) * radius, toAcross = (float) Math.sin(toAngle) * radius;
                builder.addVertex(head[0], head[1], head[2]).setColor(1.0f, 0.99f, 0.94f, core);
                builder.addVertex(head[0] + ax * fromAlong + sx * fromAcross, head[1] + ay * fromAlong + sy * fromAcross, head[2] + az * fromAlong + sz * fromAcross)
                        .setColor(tailR, tailG, tailB, 0.0f);
                builder.addVertex(head[0] + ax * toAlong + sx * toAcross, head[1] + ay * toAlong + sy * toAcross, head[2] + az * toAlong + sz * toAcross)
                        .setColor(tailR, tailG, tailB, 0.0f);
                count += 3;
            }
        }
        return count;
    }

    private static float smooth(float low, float high, float value) {
        float share = Math.max(0.0f, Math.min(1.0f, (value - low) / (high - low)));
        return share * share * (3.0f - 2.0f * share);
    }
}
