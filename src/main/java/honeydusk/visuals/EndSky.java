package honeydusk.visuals;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Draw;
import honeydusk.render.FogReach;
import honeydusk.render.Picture;
import honeydusk.render.SkySight;
import honeydusk.shader.AirShader;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

// clouds of violet light and small stars all round the islands of the End, lit from behind by its flashes
public final class EndSky {
    private static final RenderPipeline PIPELINE = Draw.pipeline("pipeline/honeydusk_end_sky", "core/position_color",
            Identifier.fromNamespaceAndPath("honeydusk", AirShader.END_SKY), DefaultVertexFormat.POSITION_COLOR, false, null, false, false, true);
    private static final Identifier CLOUDS = Identifier.fromNamespaceAndPath("honeydusk", "end_clouds");
    private static final int SIDE = 2048;
    private static final honeydusk.Clock.Even CLOCK = new honeydusk.Clock.Even();
    // the clouds are worked out once, row by row: by one thread that leaves the others in peace, by all as soon as someone stands in the End
    private static final AtomicInteger next = new AtomicInteger(), done = new AtomicInteger();
    private static NativeImage picture;
    private static int makers;
    private static boolean laid;
    private static GpuBufferSlice transform;
    private static final float[] flare = new float[3];
    // a falling star: its head, how brightly it burns, and the way and length of its tail
    private static final float[] fall = new float[7];
    private static final Random RANDOM = new Random();
    private static final double FALL_LIFE = 44.0;
    private static double askedFall = -1.0e12, askedAround;
    private static boolean askedLeft;
    // the clouds can stand behind the fog of a boss, there is such fog, and how thick it hangs before them
    private static boolean behind, fogged;
    private static float veil;
    private static long drawn;

    private EndSky() {}

    // where the flash burns, by the turns the game gives it
    public static void flare(float across, float around) {
        float a = across * Mth.DEG_TO_RAD, b = around * Mth.DEG_TO_RAD;
        flare[0] = -Mth.cos(a) * Mth.sin(b);
        flare[1] = -Mth.sin(a);
        flare[2] = Mth.cos(a) * Mth.cos(b);
    }

    // settled once a frame, ahead of everything that asks whether there is a sky
    public static void frame(SkyRenderState state) {
        boolean end = state.skybox == DimensionType.Skybox.END;
        if (end) prepare();
        behind = end && laid && HoneyduskOptions.endNebula();
        if (behind) state.endFlashIntensity *= 1.0f - veil * fog(flare[1]);
    }

    // the game leaves the sky out in the fog of a boss, with these clouds it is drawn and fades into the fog
    public static boolean behindFog(boolean fog) {
        fogged = fog;
        return behind;
    }

    public static boolean shownInFog() { return behind && fogged; }

    // the share of the fog at a height in the sky, as in the shader
    private static float fog(float high) { return 1.0f - 0.9f * smooth(0.05f, 0.75f, high); }

    // true once the clouds are there to be drawn, with the values of this frame sent off ahead of the pass
    public static boolean ready() {
        if (!laid || !HoneyduskOptions.endNebula() || SkySight.unseen() && !fogged) return false;
        long now = honeydusk.Clock.nanos();
        float passed = (now - drawn) / 1.0e9f, full = fogged ? 1.0f : 0.0f;
        drawn = now;
        veil = passed > 1.0f ? full : veil + Math.clamp(full - veil, passed * -0.5f, passed * 0.5f);
        var game = Minecraft.getInstance();
        double time = CLOCK.at(game.level.getGameTime() + game.getDeltaTracker().getGameTimeDeltaPartialTick(false), game.isPaused());
        fall(time);
        var values = new Matrix4f(flare[0], flare[1], flare[2], EndFlash.intensity(), (float) (time % 72000.0) / 20.0f, fall[4], fall[5], fall[6],
                FogReach.color(0), FogReach.color(1), FogReach.color(2), veil, fall[0], fall[1], fall[2], fall[3]);
        transform = Draw.transform(new Matrix4f(RenderSystem.getModelViewStack()), new Vector4f(1.0f), new Vector3f(), values);
        return true;
    }

    // one crosses the sky the viewer looks at, by turns to the right and to the left
    public static void testStar(double time, float yawDegrees) {
        askedFall = time;
        askedAround = Math.toRadians(yawDegrees);
        askedLeft = !askedLeft;
    }

    // one star at a time falls past the clouds, about every ten seconds
    private static void fall(double time) {
        fall[3] = 0.0f;
        if (!HoneyduskOptions.shootingStars()) return;
        double asked = time - askedFall;
        if (asked >= 0.0 && asked < FALL_LIFE) {
            fall(asked / FALL_LIFE, askedAround + (askedLeft ? -0.1 : 0.35), 0.78, askedLeft ? 2.6 : 0.55, 0.55);
            return;
        }
        double every = 200.0 / Math.max(0.05, HoneyduskOptions.meteorRate());
        every = Math.max(FALL_LIFE, every);
        long slot = (long) Math.floor(time / every);
        RANDOM.setSeed(slot * 7919L + 53L);
        double age = (time - slot * every - RANDOM.nextDouble() * (every - FALL_LIFE)) / FALL_LIFE;
        double around = RANDOM.nextDouble() * Math.PI * 2.0, high = 0.45 + RANDOM.nextDouble() * 0.6, course = 0.35 + RANDOM.nextDouble() * 2.44, reach = 0.4 + RANDOM.nextDouble() * 0.35;
        if (age >= 0.0 && age < 1.0) fall(age, around, high, course, reach);
    }

    // course 0 goes level to one side, a half turn level to the other, between them it falls
    private static void fall(double age, double around, double high, double course, double reach) {
        double kindled = smooth(0.0f, 0.12f, (float) age), dying = smooth(0.6f, 1.0f, (float) age), gone = age * (1.2 - 0.2 * age) * reach;
        double x = -Math.cos(high) * Math.sin(around), y = Math.sin(high), z = Math.cos(high) * Math.cos(around), side = Math.cos(course), down = -Math.sin(course);
        double wx = -Math.cos(around) * side + Math.sin(high) * Math.sin(around) * down, wy = Math.cos(high) * down, wz = -Math.sin(around) * side - Math.sin(high) * Math.cos(around) * down;
        double cos = Math.cos(gone), sin = Math.sin(gone), tail = Math.max(0.001, Math.min(gone, 0.3 * reach + 0.1) * (1.0 - 0.6 * dying));
        fall[0] = (float) (x * cos + wx * sin);
        fall[1] = (float) (y * cos + wy * sin);
        fall[2] = (float) (z * cos + wz * sin);
        fall[3] = (float) (kindled * (1.0 - dying) * (1.0 + 0.6 * Math.exp(-Math.pow((age - 0.62) / 0.07, 2.0))));
        fall[4] = (float) ((x * sin - wx * cos) * tail);
        fall[5] = (float) ((y * sin - wy * cos) * tail);
        fall[6] = (float) ((z * sin - wz * cos) * tail);
    }

    static void prepare() {
        if (laid || !HoneyduskOptions.endNebula()) return;
        if (picture == null) picture = new NativeImage(NativeImage.Format.RGBA, SIDE, SIDE, false);
        var level = Minecraft.getInstance().level;
        int wanted = level != null && level.dimension() == Level.END ? Math.max(1, Runtime.getRuntime().availableProcessors() - 1) : 1;
        for (; makers < wanted && next.get() < SIDE; makers++) {
            var thread = new Thread(EndSky::make, "Honeydusk End clouds");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.start();
        }
        if (done.get() < SIDE) return;
        Picture.show("Honeydusk End clouds", CLOUDS, picture);
        picture = null;
        laid = true;
    }

    public static void render(RenderPass pass) {
        var view = Picture.view(CLOUDS);
        pass.pushDebugGroup(() -> "Honeydusk End sky");
        Draw.begin(pass, PIPELINE, transform);
        Draw.texture(pass, "Sampler0", view, true);
        Draw.texture(pass, "Sampler2", view, true);
        SkyDome.box(pass);
        pass.popDebugGroup();
    }

    private static void make() {
        for (int row = next.getAndIncrement(); row < SIDE; row = next.getAndIncrement()) {
            for (int column = 0; column < SIDE; column++) {
                float u = column * 2.0f / (SIDE - 1) - 1.0f, v = row * 2.0f / (SIDE - 1) - 1.0f;
                float y = 1.0f - Math.abs(u) - Math.abs(v), x = u, z = v;
                if (y < 0.0f) {
                    x = (1.0f - Math.abs(v)) * (u >= 0.0f ? 1.0f : -1.0f);
                    z = (1.0f - Math.abs(u)) * (v >= 0.0f ? 1.0f : -1.0f);
                }
                float far = (float) Math.sqrt(x * x + y * y + z * z);
                picture.setPixel(column, row, cloud(x / far, y / far, z / far));
            }
            done.incrementAndGet();
        }
    }

    private static int cloud(float x, float y, float z) {
        // one great band leans across the sky, thick at one end of it, and thin veils lie elsewhere
        float across = 0.42f * x + 0.86f * y - 0.29f * z, along = 0.6f * x - 0.03f * y + 0.8f * z;
        float bend = noise(x * 1.7f + 11.0f, y * 1.7f, z * 1.7f, 4) - 0.5f, turn = noise(x * 1.7f, y * 1.7f + 23.0f, z * 1.7f, 4) - 0.5f;
        float wx = x + bend * 0.9f, wy = y + turn * 0.9f, wz = z + (bend - turn) * 0.6f;
        // the threads in the clouds are pulled along by a second, smaller stir
        float stir = noise(wx * 4.0f + 31.0f, wy * 4.0f, wz * 4.0f, 4) - 0.5f, swirl = noise(wx * 4.0f, wy * 4.0f + 57.0f, wz * 4.0f, 4) - 0.5f;
        float tx = wx + stir * 0.34f, ty = wy + swirl * 0.34f, tz = wz + (swirl - stir) * 0.26f;
        float body = noise(wx * 2.6f, wy * 2.6f, wz * 2.6f, 6), fine = noise(tx * 9.0f + 5.0f, ty * 9.0f, tz * 9.0f, 5);
        float thread = 1.0f - Math.abs(noise(tx * 5.0f + 17.0f, ty * 5.0f, tz * 5.0f, 5) * 2.0f - 1.0f);
        float band = (float) Math.exp(-(across + bend * 0.5f) * (across + bend * 0.5f) * 7.0f) * (0.62f + 0.38f * along);
        float soft = smooth(0.42f, 1.0f, body * 0.72f + fine * 0.2f + band * 0.36f);
        float thick = Math.max(0.0f, soft * (0.4f + 0.6f * smooth(0.55f, 0.98f, thread) + 0.55f * (fine - 0.5f)));
        // dark lanes of dust run through the bright parts
        float lane = 1.0f - Math.abs(noise(wx * 3.4f + 40.0f, wy * 3.4f, wz * 3.4f, 6) * 2.0f - 1.0f);
        float dust = 1.0f - 0.85f * smooth(0.8f, 0.97f, lane) * smooth(0.1f, 0.5f, soft);
        // hair-thin fibres give the brightest parts their grain
        float fibre = 1.0f - Math.abs(noise(tx * 13.0f + 3.0f, ty * 13.0f, tz * 13.0f, 5) * 2.0f - 1.0f);
        float heart = smooth(0.3f, 0.95f, thick) * dust * (0.4f + 0.6f * smooth(0.5f, 1.0f, fibre * 0.6f + fine * 0.6f));
        float teal = smooth(0.48f, 0.74f, noise(x * 2.1f + 70.0f, y * 2.1f, z * 2.1f, 5)) * (0.2f + 0.8f * soft) * (0.4f + 0.6f * smooth(0.6f, 1.0f, thread));
        // the violet leans to rose on one side and to deep blue on the other
        float hue = smooth(0.36f, 0.7f, (1.0f - noise(wx * 1.5f + 90.0f, wy * 1.5f, wz * 1.5f, 3)) * 0.75f + thick * 0.25f);
        float veil = 0.6f + 0.4f * body, glow = thick * dust, lit = 1.0f / (1.0f + 0.35f * heart);
        float red = (0.045f * veil + 0.015f * hue + glow * Mth.lerp(hue, 0.25f, 0.4f) + heart * Mth.lerp(hue, 0.32f, 0.5f)) * lit;
        float green = (0.028f * veil + glow * Mth.lerp(hue, 0.12f, 0.1f) + heart * Mth.lerp(hue, 0.36f, 0.33f) + teal * 0.2f) * lit;
        float blue = (0.105f * veil + glow * Mth.lerp(hue, 0.66f, 0.62f) + heart * 0.42f + teal * 0.23f) * lit;
        // the dust of far stars, thickest along the band
        float speck = hash(Math.round(x * 5000.0f), Math.round(y * 5000.0f), Math.round(z * 5000.0f));
        float rare = 0.9965f - 0.012f * band * dust, far = speck > rare ? (speck - rare) / (1.0f - rare) : 0.0f;
        far *= far * 0.4f * (1.0f - 0.6f * Math.min(1.0f, thick));
        float grain = (speck - 0.5f) / 255.0f;
        return Math.round(Math.min(1.0f, thick) * 255.0f) << 24 | part(red + grain + far * 0.9f) << 16 | part(green + grain + far * 0.86f) << 8 | part(blue + grain + far);
    }

    private static int part(float value) { return Math.round(Math.clamp(value, 0.0f, 1.0f) * 255.0f); }

    private static float smooth(float low, float high, float value) {
        float share = Math.clamp((value - low) / (high - low), 0.0f, 1.0f);
        return share * share * (3.0f - 2.0f * share);
    }

    private static float noise(float x, float y, float z, int layers) {
        float sum = 0.0f, weight = 0.5f, all = 0.0f;
        for (int layer = 0; layer < layers; layer++) {
            sum += smoothNoise(x, y, z) * weight;
            all += weight;
            weight *= 0.52f;
            x = x * 2.03f + 7.1f;
            y = y * 2.03f + 3.7f;
            z = z * 2.03f + 5.3f;
        }
        return sum / all;
    }

    private static float smoothNoise(float x, float y, float z) {
        int cx = Mth.floor(x), cy = Mth.floor(y), cz = Mth.floor(z);
        float fx = x - cx, fy = y - cy, fz = z - cz;
        fx = fx * fx * (3.0f - 2.0f * fx);
        fy = fy * fy * (3.0f - 2.0f * fy);
        fz = fz * fz * (3.0f - 2.0f * fz);
        float low = Mth.lerp(fz, Mth.lerp(fx, hash(cx, cy, cz), hash(cx + 1, cy, cz)), Mth.lerp(fx, hash(cx, cy, cz + 1), hash(cx + 1, cy, cz + 1)));
        float high = Mth.lerp(fz, Mth.lerp(fx, hash(cx, cy + 1, cz), hash(cx + 1, cy + 1, cz)), Mth.lerp(fx, hash(cx, cy + 1, cz + 1), hash(cx + 1, cy + 1, cz + 1)));
        return low + (high - low) * fy;
    }

    private static float hash(int x, int y, int z) {
        int mixed = x * 374761393 + y * 668265263 + z * 1274126177;
        mixed = (mixed ^ mixed >>> 13) * 1103515245;
        return ((mixed ^ mixed >>> 16) & 0xFFFF) / 65535.0f;
    }
}
