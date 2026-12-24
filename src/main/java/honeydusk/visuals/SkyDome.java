package honeydusk.visuals;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Draw;
import honeydusk.render.Picture;
import honeydusk.render.SkySight;
import honeydusk.shader.AirShader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

// the whole of the sky's air: a fine mesh about the eye carries what changes slowly, the rest is worked out pixel by pixel
public final class SkyDome {
    private static final Identifier NOISE = Identifier.fromNamespaceAndPath("honeydusk", "sky_noise");
    // by night stars and the moon add their light to a black ground and the air is laid over them once, by day it lies behind the sun and hides only what has set
    private static final RenderPipeline GROUND = Draw.pipeline("pipeline/honeydusk_sky_ground", "core/position_color", Identifier.withDefaultNamespace("core/position_color"),
            DefaultVertexFormat.POSITION_COLOR, false, null, false, false, false);
    private static final RenderPipeline WHOLE = air("whole", AirShader.SKY, null), WHOLE_STORM = air("whole_storm", AirShader.STORM, null);
    private static final RenderPipeline OVER = air("over", AirShader.SKY, BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA), OVER_STORM = air("over_storm", AirShader.STORM, BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
    private static final RenderPipeline FOOT = air("foot", AirShader.SKY, BlendFunction.TRANSLUCENT);
    private static final int BOX_VERTEX = DefaultVertexFormat.POSITION_COLOR.getVertexSize(), BOX_COUNT = 36;
    private static final int COLUMNS = 96;
    // heights of the mesh's rows, closest together along the land's edge
    private static final float[] ROWS = rows();
    // the row under which nothing that has set shows any more, and the land's edge
    private static final int HIDING = row(-0.055f), LEVEL = row(0.0f), TOP = ROWS.length - 1;
    private static final float RADIUS = 100.0f;
    // the noise repeats after this many of its lobes
    private static final int PERIOD = 16, NOISE_SIDE = 512;
    private static CompletableFuture<int[]> making = CompletableFuture.supplyAsync(SkyDome::noise);
    private static final honeydusk.Clock.Even CLOCK = new honeydusk.Clock.Even();
    private static GpuBuffer box, mesh, indices;
    private static GpuBufferSlice transform, behind, clouds;
    private static float red, green, blue, stars, clear = 1.0f, moonlight;
    private static boolean shown, dark, storm, overcast;

    private SkyDome() {}

    // the sky as it stands in this frame: its colour, its stars, how free of rain it is and how full the moon
    public static void take(float skyRed, float skyGreen, float skyBlue, float starlight, float rainless, int moonPhase) {
        red = skyRed;
        green = skyGreen;
        blue = skyBlue;
        stars = starlight;
        clear = rainless;
        float full = Math.abs(moonPhase - 4) / 4.0f;
        moonlight = Math.min(1.0f, stars * 2.0f) * clear * (0.12f + 0.88f * full);
    }

    static float moonlight() { return moonlight; }

    static float dark() { return Atmosphere.dark(stars); }

    // what goes to the graphics card once, ahead of the sky's own pass
    public static void prepare() {
        if (box == null) build();
        EndSky.prepare();
    }

    // true where the dome stands in for the game's plain sky
    public static boolean ready() {
        shown = HoneyduskOptions.skyGlow() && !SkySight.unseen() && Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogType != FogType.WATER;
        if (!shown || box == null) return shown = false;
        float bright = Math.clamp(Math.max(red, Math.max(green, blue)) * 1.6f - 0.35f, 0.0f, 1.0f);
        float tint = 0.8f * bright * clear * (1.0f - Atmosphere.golden()) * (1.0f - Atmosphere.skyHaze());
        float[] air = Atmosphere.airlight(), strike = Atmosphere.strike();
        var game = Minecraft.getInstance();
        var level = game.level;
        var values = new Matrix4f(
                air[0], air[1], air[2], air[3],
                red * 0.72f, Math.min(1.0f, green * 1.2f + 0.08f), Math.min(1.0f, blue * 1.03f + 0.04f), Atmosphere.opened(),
                strike[0], strike[1], strike[2], Math.round(Atmosphere.nightAir() * 200.0f) + Atmosphere.auroraAir() * 0.9f,
                Storm.along(), Atmosphere.stormEdge(Storm.lead()), Storm.trail(), (float) (CLOCK.at(level.getGameTime() + game.getDeltaTracker().getGameTimeDeltaPartialTick(false), game.isPaused()) % 48000.0) / 20.0f);
        var turned = new Matrix4f(RenderSystem.getModelViewStack());
        var colour = new Vector4f(red, green, blue, tint);
        var haze = new Vector3f(Atmosphere.fogNow(0), Atmosphere.fogNow(1), Atmosphere.fogNow(2));
        dark = Atmosphere.nightAir() > 0.0f;
        storm = values.m31() > -0.89f;
        transform = Draw.transform(turned, colour, haze, values);
        // a value below zero tells the shader that the sky is laid down whole
        behind = dark ? Draw.transform(turned, 0.0f, 0.0f, 0.0f, 1.0f) : Draw.transform(turned, colour, haze, new Matrix4f(values).m13(-values.m13()));
        // a storm over all of the sky by day, no strike in it and no sun through it
        overcast = storm && !dark && values.m31() > 1.199f && values.m32() < -1.199f && air[1] + air[2] + air[3] < 0.004f && strike[2] < 0.002f;
        if (overcast) clouds = Draw.transform(turned, colour, haze.mul(values.m13()), clouds(haze, values));
        return true;
    }

    // nothing of the sun or a strike is left to tell the shader, so the clouds' colours go in their place, below zero: the pale one and what the thick parts lack of it
    private static Matrix4f clouds(Vector3f haze, Matrix4f values) {
        float grey = haze.x * 0.3f + haze.y * 0.5f + haze.z * 0.2f, light = Math.min(1.0f, grey * 2.38f), hue = 0.6f / (grey + 0.001f);
        float redLight = (0.4f + haze.x * hue) * light, greenLight = (0.4f + haze.y * hue) * light, blueLight = (0.4f + haze.z * hue) * light;
        return new Matrix4f(-0.45f * redLight, -0.5f * greenLight, -0.57f * blueLight, 0.0f, 0.0f, 0.0f, 0.0f, -1.0f,
                -0.24f * redLight, -0.255f * greenLight, -0.265f * blueLight, 0.0f, values.m30(), values.m31(), values.m32(), values.m33());
    }

    public static boolean shown() { return shown; }

    static void box(RenderPass pass) { Draw.triangles(pass, box, BOX_VERTEX, 0, BOX_COUNT); }

    // what the sun, the moon and the stars stand before
    public static void behind(RenderPass pass) {
        pass.pushDebugGroup(() -> "Honeydusk sky");
        if (dark) {
            Draw.begin(pass, GROUND, behind);
            box(pass);
        } else {
            air(pass, WHOLE, behind, HIDING, LEVEL);
            air(pass, storm ? WHOLE_STORM : WHOLE, overcast ? clouds : behind, LEVEL, TOP);
        }
        pass.popDebugGroup();
    }

    // what lies before them
    public static void before(RenderPass pass) {
        if (!shown) return;
        pass.pushDebugGroup(() -> "Honeydusk sky's foot");
        // where clouds hide all that sets, the land's edge is done already
        air(pass, dark ? OVER : FOOT, transform, 0, overcast ? HIDING : LEVEL);
        if (dark) air(pass, storm ? OVER_STORM : OVER, transform, LEVEL, TOP);
        pass.popDebugGroup();
    }

    private static RenderPipeline air(String name, String shader, BlendFunction blend) {
        return Draw.pipeline("pipeline/honeydusk_sky_" + name, "honeydusk:" + AirShader.SKY, Identifier.fromNamespaceAndPath("honeydusk", shader), DefaultVertexFormat.POSITION, false, blend, false, false, true);
    }

    private static void air(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice values, int fromRow, int toRow) {
        Draw.begin(pass, pipeline, values);
        Draw.tile(pass, "Sampler0", Picture.view(NOISE));
        Draw.tile(pass, "Sampler2", Picture.view(NOISE));
        Draw.mesh(pass, mesh, indices, fromRow * COLUMNS * 6, (toRow - fromRow) * COLUMNS * 6);
    }

    private static float[] rows() {
        var rows = new float[128];
        int count = 0;
        for (float low : new float[] {-1.0f, -0.8f, -0.6f, -0.45f, -0.35f, -0.28f, -0.22f, -0.17f, -0.13f, -0.1f, -0.08f, -0.065f, -0.055f}) rows[count++] = low;
        for (int step = -8; step <= 25; step++) rows[count++] = step * 0.006f;
        for (float step = 0.0066f; rows[count - 1] < 0.985f; step *= 1.13f) rows[count++] = Math.min(0.985f, rows[count - 2] + step);
        rows[count++] = 0.996f;
        rows[count++] = 1.0f;
        return java.util.Arrays.copyOf(rows, count);
    }

    private static int row(float height) {
        int row = 0;
        while (ROWS[row] < height) row++;
        return row;
    }

    private static void build() {
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var bytes = new ByteBufferBuilder(BOX_COUNT * BOX_VERTEX)) {
            var builder = Draw.builder(bytes, DefaultVertexFormat.POSITION_COLOR, false);
            // corners of the box by their bits, two triangles to a side
            for (int side : new int[] {0x0132, 0x4576, 0x0154, 0x2376, 0x0264, 0x1375}) {
                for (int turn : new int[] {12, 8, 4, 12, 4, 0}) {
                    int corner = side >> turn & 7;
                    float x = corner & 1, y = corner >> 1 & 1, z = corner >> 2;
                    builder.addVertex((x * 2.0f - 1.0f) * RADIUS, (y * 2.0f - 1.0f) * RADIUS, (z * 2.0f - 1.0f) * RADIUS).setColor(x, y, z, 1.0f);
                }
            }
            try (var built = builder.buildOrThrow()) {
                var data = built.vertexBuffer();
                box = Draw.buffer("Honeydusk sky box", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, data.remaining());
                encoder.writeToBuffer(box.slice(0, data.remaining()), data);
            }
        }
        var places = ByteBuffer.allocateDirect(ROWS.length * COLUMNS * 12).order(ByteOrder.nativeOrder());
        for (float high : ROWS) {
            double level = Math.sqrt(Math.max(0.0, 1.0 - high * high)) * RADIUS;
            for (int column = 0; column < COLUMNS; column++) {
                double round = column * Math.PI * 2.0 / COLUMNS;
                places.putFloat((float) (Math.cos(round) * level)).putFloat(high * RADIUS).putFloat((float) (Math.sin(round) * level));
            }
        }
        var order = ByteBuffer.allocateDirect((ROWS.length - 1) * COLUMNS * 12).order(ByteOrder.nativeOrder());
        for (int row = 0; row < ROWS.length - 1; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                int here = row * COLUMNS, next = (column + 1) % COLUMNS;
                for (int corner : new int[] {here + column, here + next, here + COLUMNS + next, here + column, here + COLUMNS + next, here + COLUMNS + column}) order.putShort((short) corner);
            }
        }
        mesh = Draw.buffer("Honeydusk sky", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, places.flip().remaining());
        encoder.writeToBuffer(mesh.slice(0, places.remaining()), places);
        indices = Draw.buffer("Honeydusk sky order", GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_COPY_DST, order.flip().remaining());
        encoder.writeToBuffer(indices.slice(0, order.remaining()), order);
        int[] pixels = making.join();
        making = null;
        var image = new NativeImage(NativeImage.Format.RGBA, NOISE_SIDE, NOISE_SIDE, false);
        for (int y = 0; y < NOISE_SIDE; y++) for (int x = 0; x < NOISE_SIDE; x++) image.setPixel(x, y, pixels[y * NOISE_SIDE + x]);
        Picture.show("Honeydusk sky noise", NOISE, image);
    }

    // red: broad lobes and rags laid slantwise, green: shreds, blue: the curtains of rain
    private static int[] noise() {
        int[] pixels = new int[NOISE_SIDE * NOISE_SIDE];
        IntStream.range(0, NOISE_SIDE).parallel().forEach(row -> {
            for (int column = 0; column < NOISE_SIDE; column++) {
                float x = (column + 0.5f) * PERIOD / NOISE_SIDE, y = (row + 0.5f) * PERIOD / NOISE_SIDE;
                float curtain = soft(x, y, 1, 0, PERIOD, 4) * soft(x * 3.0f, y * 3.0f, 1, 0, PERIOD * 3, 5);
                // the lobes are bent by a slower stir, so that no edge follows the cells
                float bentX = x + 1.3f * soft(x, y, 1, 0, PERIOD, 6), bentY = y + 1.3f * soft(x, y, 1, 0, PERIOD, 7);
                float broad = 0.6f * lobes(bentX, bentY) + 0.4f * soft(2.0f * bentX - bentY, bentX + 2.0f * bentY, 2, 1, PERIOD * 5, 2);
                pixels[row * NOISE_SIDE + column] = 0xFF000000 | part(broad) << 16 | part(soft(bentX, bentY, 1, 0, PERIOD, 3)) << 8 | part(curtain);
            }
        });
        return pixels;
    }

    private static int part(float value) { return Math.round(value * 255.0f); }

    // smooth noise on whole cells. a cell is known by where its turned lattice stands within the period
    private static float soft(float x, float y, int a, int b, int period, int seed) {
        int lowX = (int) Math.floor(x), lowY = (int) Math.floor(y);
        float alongX = x - lowX, alongY = y - lowY;
        alongX = alongX * alongX * (3.0f - 2.0f * alongX);
        alongY = alongY * alongY * (3.0f - 2.0f * alongY);
        float low = chance(lowX, lowY, a, b, period, seed), lowNext = chance(lowX + 1, lowY, a, b, period, seed);
        float high = chance(lowX, lowY + 1, a, b, period, seed), highNext = chance(lowX + 1, lowY + 1, a, b, period, seed);
        low += (lowNext - low) * alongX;
        high += (highNext - high) * alongX;
        return low + (high - low) * alongY;
    }

    // slopes laid at the cells' corners, rounder than plain noise
    private static float lobes(float x, float y) {
        int lowX = (int) Math.floor(x), lowY = (int) Math.floor(y);
        float alongX = x - lowX, alongY = y - lowY, sum = 0.0f;
        for (int corner = 0; corner < 4; corner++) {
            int right = corner & 1, up = corner >> 1;
            float awayX = alongX - right, awayY = alongY - up, turn = chance(lowX + right, lowY + up, 1, 0, PERIOD, 1) * 6.2831855f;
            float shareX = right == 0 ? 1.0f - alongX : alongX, shareY = up == 0 ? 1.0f - alongY : alongY;
            sum += shareX * shareX * (3.0f - 2.0f * shareX) * shareY * shareY * (3.0f - 2.0f * shareY) * (awayX * (float) Math.cos(turn) + awayY * (float) Math.sin(turn));
        }
        return Math.clamp(0.5f + 0.95f * sum, 0.0f, 1.0f);
    }

    private static float chance(int x, int y, int a, int b, int period, int seed) {
        int mixed = Math.floorMod(a * x + b * y, period) * 374761393 + Math.floorMod(a * y - b * x, period) * 668265263 + seed * 1274126177;
        mixed = (mixed ^ mixed >>> 13) * 1103515245;
        return ((mixed ^ mixed >>> 16) & 0xFFFF) / 65535.0f;
    }
}
