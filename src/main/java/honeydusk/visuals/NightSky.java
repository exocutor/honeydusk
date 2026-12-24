package honeydusk.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.Random;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Draw;

public final class NightSky {
    private static final float[][] TINTS = {{0.86f, 0.92f, 1.0f}, {1.0f, 0.9f, 0.7f}, {1.0f, 0.82f, 0.88f}, {0.8f, 0.74f, 1.0f}};
    // each tint's stars twinkle in this many groups, the band's shimmer in fewer and more slowly
    private static final int PACES = 4, BAND_PACES = 2;
    private static final int BAND = TINTS.length - 1;
    private static final int SETS = BAND * PACES + BAND_PACES;
    private static final int[] TINT_COUNTS = {1500, 500, 300, 2600};
    private static final float RADIUS = 100.0f;
    private static final int VERTEX_SIZE = DefaultVertexFormat.POSITION.getVertexSize();
    private static GpuBuffer[] buffers;
    private static final int[] COUNTS = new int[SETS];
    private static final GpuBufferSlice[] TRANSFORMS = new GpuBufferSlice[SETS];

    private static final int BRIGHT = 120, RAYS = 8;
    // per bright star: its direction (3), tint (3), size, and the pace and moment of its trembling
    private static final float[] BRIGHT_STARS = new float[BRIGHT * 9];
    private static final int BRIGHT_VERTEX = DefaultVertexFormat.POSITION_COLOR.getVertexSize();
    private static final int BRIGHT_VERTICES = BRIGHT * (2 * RAYS * 3 + 4 * 3);
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(BRIGHT_VERTICES * BRIGHT_VERTEX);
    // the bright stars add their light to the sky
    private static final RenderPipeline BRIGHT_PIPELINE = Draw.pipeline("pipeline/honeydusk_bright_stars", "core/position_color",
            Identifier.withDefaultNamespace("core/position_color"), DefaultVertexFormat.POSITION_COLOR, false, BlendFunction.OVERLAY, false, false, false);
    private static GpuBuffer brightBuffer;
    private static GpuBufferSlice brightTransform;
    private static int brightVertices;

    private NightSky() {}

    private static int tintOf(int set) { return set < BAND * PACES ? set / PACES : BAND; }

    public static void place(float brightness, PoseStack pose) {
        if (buffers == null) buffers = build();
        var modelView = new Matrix4f(RenderSystem.getModelViewStack()).mul(pose.last().pose());
        float time = ticks();
        float dark = Atmosphere.dark(brightness), most = HoneyduskOptions.starBrightness();
        for (int set = 0; set < SETS; set++) {
            int tintAt = tintOf(set);
            float twinkle = tintAt == BAND ? 0.72f + 0.08f * (float) Math.sin(time * 0.011f + set * 2.9f)
                    : 0.82f + 0.18f * (float) (Math.sin(time * (0.043f + set * 0.0071f) + set * 2.1f) * Math.sin(time * (0.017f + set * 0.0037f) + set * 0.7f));
            // the field fills from its larger stars down, and the band across the sky comes last
            float light = most * twinkle * (tintAt == BAND ? smooth(0.72f, 1.0f, dark) : smooth(0.3f + 0.14f * (set % PACES), 0.56f + 0.14f * (set % PACES), dark));
            var tint = TINTS[tintAt];
            TRANSFORMS[set] = Draw.transform(modelView, tint[0] * light, tint[1] * light, tint[2] * light, light);
        }
        brightTransform = Draw.transform(modelView, most, most, most, most);
    }

    public static void prepare(float brightness, float starTurn, float sunTurn) {
        brightVertices = 0;
        if (!HoneyduskOptions.starrySky() || brightness <= 0.005f) return;
        if (buffers == null) buffers = build();
        float time = ticks(), dark = Atmosphere.dark(brightness);
        float cos = (float) Math.cos(starTurn), sin = (float) Math.sin(starTurn), sunEast = (float) -Math.sin(sunTurn), sunUp = (float) Math.cos(sunTurn);
        var builder = Draw.builder(BYTES, DefaultVertexFormat.POSITION_COLOR, false);
        int count = 0;
        for (int star = 0; star < BRIGHT; star++) {
            // the largest come out first, high up and away from the sun before the others
            int at = star * 9;
            float up = BRIGHT_STARS[at + 1] * cos - BRIGHT_STARS[at + 2] * sin, east = -(BRIGHT_STARS[at + 1] * sin + BRIGHT_STARS[at + 2] * cos);
            float waits = 0.04f + 0.44f * (1.2f - BRIGHT_STARS[at + 6]) / 0.7f + 0.18f * (1.0f - Math.max(0.0f, up)) + 0.2f * Math.max(0.0f, east * sunEast + up * sunUp);
            float out = smooth(waits, waits + 0.12f, dark);
            if (out > 0.004f && up > -0.1f) count += bright(builder, star, time, out);
        }
        if (count == 0) return;
        try (var mesh = builder.buildOrThrow()) {
            if (brightBuffer == null) {
                brightBuffer = Draw.buffer("Honeydusk bright stars", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, BRIGHT_VERTICES * BRIGHT_VERTEX);
            }
            var data = mesh.vertexBuffer();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(brightBuffer.slice(0, data.remaining()), data);
            brightVertices = count;
        }
    }

    private static RenderPipeline stars() { return RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.STARS)); }

    public static void renderStars(RenderPass pass) {
        if (buffers == null || TRANSFORMS[0] == null) return;
        pass.pushDebugGroup(() -> "Honeydusk stars");
        for (int set = 0; set < SETS; set++) {
            Draw.begin(pass, stars(), TRANSFORMS[set]);
            Draw.quads(pass, buffers[set], VERTEX_SIZE, COUNTS[set]);
        }
        if (brightVertices > 0 && brightBuffer != null && brightTransform != null) {
            Draw.begin(pass, BRIGHT_PIPELINE, brightTransform);
            Draw.triangles(pass, brightBuffer, BRIGHT_VERTEX, 0, brightVertices);
        }
        pass.popDebugGroup();
    }

    private static int bright(BufferBuilder builder, int star, float time, float out) {
        int at = star * 9;
        float x = BRIGHT_STARS[at], y = BRIGHT_STARS[at + 1], z = BRIGHT_STARS[at + 2];
        float red = BRIGHT_STARS[at + 3], green = BRIGHT_STARS[at + 4], blue = BRIGHT_STARS[at + 5];
        float size = BRIGHT_STARS[at + 6], pace = BRIGHT_STARS[at + 7], moment = BRIGHT_STARS[at + 8];
        float tremble = (float) (Math.sin(time * pace + moment) * 0.5 + Math.sin(time * pace * 2.7 + moment * 3.1) * 0.5);
        float flash = (float) Math.pow(Math.max(0.0, Math.sin(time * pace * 0.31 + moment * 1.7)), 12.0);
        // a star flares as it kindles
        flash = Math.min(1.0f, flash + 2.4f * out * (1.0f - out));
        float light = out * Math.min(1.0f, 0.72f + 0.2f * tremble + 0.5f * flash);
        // two directions across the line of sight: one level, one upright
        float levelLength = (float) Math.sqrt(x * x + z * z);
        float ax, ay = 0.0f, az;
        if (levelLength < 1.0e-4f) {
            ax = 1.0f;
            az = 0.0f;
        } else {
            ax = -z / levelLength;
            az = x / levelLength;
        }
        float bx = y * az - z * ay, by = z * ax - x * az, bz = x * ay - y * ax;
        float px = x * RADIUS, py = y * RADIUS, pz = z * RADIUS;
        int count = 0;
        for (int disc = 0; disc < 2; disc++) {
            float radius = disc == 0 ? size * 3.2f * (0.9f + 0.25f * flash) : size * 0.9f;
            float core = disc == 0 ? light * 0.42f : light;
            float coreRed = disc == 0 ? red : 1.0f, coreGreen = disc == 0 ? green : 1.0f, coreBlue = disc == 0 ? blue : 0.98f;
            for (int ray = 0; ray < RAYS; ray++) {
                double from = ray * Math.PI * 2.0 / RAYS, to = (ray + 1) * Math.PI * 2.0 / RAYS;
                float fromA = (float) Math.cos(from) * radius, fromB = (float) Math.sin(from) * radius;
                float toA = (float) Math.cos(to) * radius, toB = (float) Math.sin(to) * radius;
                builder.addVertex(px, py, pz).setColor(coreRed, coreGreen, coreBlue, core);
                builder.addVertex(px + ax * fromA + bx * fromB, py + ay * fromA + by * fromB, pz + az * fromA + bz * fromB).setColor(red, green, blue, 0.0f);
                builder.addVertex(px + ax * toA + bx * toB, py + ay * toA + by * toB, pz + az * toA + bz * toB).setColor(red, green, blue, 0.0f);
                count += 3;
            }
        }
        // four rays, long and hair-thin, along the level and the upright
        float reach = size * (4.2f + 1.6f * tremble + 5.0f * flash), thin = size * 0.22f;
        for (int ray = 0; ray < 4; ray++) {
            float alongA = ray == 0 ? 1.0f : ray == 1 ? -1.0f : 0.0f, alongB = ray == 2 ? 1.0f : ray == 3 ? -1.0f : 0.0f;
            float tipX = (ax * alongA + bx * alongB) * reach, tipY = (ay * alongA + by * alongB) * reach, tipZ = (az * alongA + bz * alongB) * reach;
            float sideX = (ax * alongB + bx * alongA) * thin, sideY = (ay * alongB + by * alongA) * thin, sideZ = (az * alongB + bz * alongA) * thin;
            builder.addVertex(px + sideX, py + sideY, pz + sideZ).setColor(1.0f, 1.0f, 1.0f, light * 0.55f);
            builder.addVertex(px - sideX, py - sideY, pz - sideZ).setColor(1.0f, 1.0f, 1.0f, light * 0.55f);
            builder.addVertex(px + tipX, py + tipY, pz + tipZ).setColor(red, green, blue, 0.0f);
            count += 3;
        }
        return count;
    }

    private static GpuBuffer[] build() {
        var random = new Random(10842L);
        var built = new GpuBuffer[SETS];
        for (int set = 0; set < SETS; set++) {
            int tintAt = tintOf(set);
            COUNTS[set] = TINT_COUNTS[tintAt] / (tintAt == BAND ? BAND_PACES : PACES);
            built[set] = buildSet(random, COUNTS[set], tintAt == BAND, set);
        }
        float[][] hues = {{0.72f, 0.84f, 1.0f}, {0.86f, 0.92f, 1.0f}, {1.0f, 0.93f, 0.78f}, {1.0f, 0.8f, 0.62f}, {1.0f, 0.78f, 0.86f}};
        for (int star = 0; star < BRIGHT; star++) {
            var place = new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian());
            if (place.lengthSquared() < 1.0e-6f) place.set(0.0f, 1.0f, 0.0f);
            place.normalize();
            var hue = hues[random.nextInt(hues.length)];
            float chance = random.nextFloat();
            int at = star * 9;
            BRIGHT_STARS[at] = place.x;
            BRIGHT_STARS[at + 1] = place.y;
            BRIGHT_STARS[at + 2] = place.z;
            BRIGHT_STARS[at + 3] = hue[0];
            BRIGHT_STARS[at + 4] = hue[1];
            BRIGHT_STARS[at + 5] = hue[2];
            BRIGHT_STARS[at + 6] = 0.5f + chance * chance * 0.7f;
            BRIGHT_STARS[at + 7] = 0.05f + random.nextFloat() * 0.09f;
            BRIGHT_STARS[at + 8] = random.nextFloat() * 6.2831855f;
        }
        return built;
    }

    private static GpuBuffer buildSet(Random random, int count, boolean band, int set) {
        try (var bytes = ByteBufferBuilder.exactlySized(VERTEX_SIZE * 4 * count)) {
            var builder = Draw.builder(bytes, DefaultVertexFormat.POSITION, true);
            var facing = new Matrix3f();
            var up = new Vector3f(0.0f, 1.0f, 0.0f);
            for (int star = 0; star < count; star++) {
                float x, y, z, size;
                if (band) {
                    // a point on a great circle tilted across the sky, scattered over a narrow band
                    double along = random.nextDouble() * Math.PI * 2.0;
                    double across = random.nextGaussian() * 0.11 + random.nextGaussian() * 0.03;
                    double cos = Math.cos(along), sin = Math.sin(along);
                    x = (float) cos;
                    y = (float) (sin * 0.82 + across * 0.57);
                    z = (float) (sin * -0.57 + across * 0.82);
                    size = 0.08f + random.nextFloat() * 0.06f;
                } else {
                    x = (float) random.nextGaussian();
                    y = (float) random.nextGaussian();
                    z = (float) random.nextGaussian();
                    // nearly all are pinpricks, the bright stars are drawn apart from the field
                    float chance = 1.0f - (set % PACES + random.nextFloat()) / PACES;
                    size = 0.11f + chance * chance * chance * 0.2f;
                }
                var center = new Vector3f(x, y, z);
                if (center.lengthSquared() < 1.0e-6f) center.set(0.0f, 1.0f, 0.0f);
                center.normalize(RADIUS);
                facing.identity().rotateTowards(new Vector3f(center).negate(), up);
                builder.addVertex(new Vector3f(size, -size, 0.0f).mul(facing).add(center));
                builder.addVertex(new Vector3f(size, size, 0.0f).mul(facing).add(center));
                builder.addVertex(new Vector3f(-size, size, 0.0f).mul(facing).add(center));
                builder.addVertex(new Vector3f(-size, -size, 0.0f).mul(facing).add(center));
            }
            try (var mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Honeydusk stars " + set, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    private static float smooth(float low, float high, float value) {
        float share = Math.clamp((value - low) / (high - low), 0.0f, 1.0f);
        return share * share * (3.0f - 2.0f * share);
    }

    private static float ticks() { return (float) (honeydusk.Clock.millis() % 2000000L / 50.0); }
}
