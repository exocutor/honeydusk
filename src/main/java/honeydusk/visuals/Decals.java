package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.Honeydusk;
import honeydusk.render.Draw;
import honeydusk.render.SpriteVertices;
import java.io.IOException;
import java.util.Random;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

public final class Decals {
    public static final int RING = 0, RAIN_RING = 1, FOAM = 2, PETAL = 3, PUFF = 4, SPECK = 5, SPLASH = 6, STREAK = 7;
    // a leaf or petal falling from a crown, turning and swaying, it lies or floats where it lands
    public static final int FALLING = 8;
    // a mote hanging in the air: dust, an ember, a firefly, a grain of blown sand
    public static final int MOTE = 9;
    public static final int CUBE = 10;
    public static final int HALO = 11;
    private static final int KINDS = 12;
    // how many ticks a halo takes to come up or die away
    private static final float HALO_FADE = 14.0f;
    // how far off a halo is seen at all, in blocks
    private static final float HALO_REACH = 30.0f;
    private static final int HALO_SPOKES = 12;
    private static final float[] HALO_RING = {0.0f, 0.3f, 0.62f, 1.0f}, HALO_SHARE = {0.62f, 0.5f, 0.22f, 0.0f};
    private static final int HALO_QUADS = HALO_SPOKES * (HALO_RING.length - 1);
    private static final float[] HALO_COS = new float[HALO_SPOKES + 1], HALO_SIN = new float[HALO_SPOKES + 1];
    static {
        for (int spoke = 0; spoke <= HALO_SPOKES; spoke++) {
            HALO_COS[spoke] = Mth.cos(spoke * Mth.TWO_PI / HALO_SPOKES);
            HALO_SIN[spoke] = Mth.sin(spoke * Mth.TWO_PI / HALO_SPOKES);
        }
    }
    // how many of each kind may live at once
    private static final int[] CAP = {72, 240, 120, 220, 180, 220, 280, 1200, 40, 560, 160, 96};

    public static final int CELL_RING = 0, CELL_RAIN_RING = 1;
    // two flat foam blobs, this cell and the next
    public static final int CELL_FOAM = 2;
    public static final int CELL_PETAL = 4, CELL_PETALS = 5, CELL_LEAF = 6, CELL_WHITE = 7;
    // three foam puffs from this cell on
    public static final int CELL_PUFF = 8;
    // two frames of a rain splash from this cell on
    public static final int CELL_SPLASH = 11;
    // a soft round glow, a small bright spark, and a speck of dust
    public static final int CELL_GLOW = 22, CELL_SPARK = 23, CELL_DUST = 31;
    // texture coordinates of a texel inside the solid white cell
    private static final float WHITE_U = 0.9375f, WHITE_V = 0.0625f;

    // pale blue-white of the ripple rings
    private static final float RING_R = 0.8f, RING_G = 0.9f, RING_B = 0.95f;
    private static final float SPECK_GRAVITY = 0.04f;
    // petals and leaves on water live at least this long, shorter-lived ones lie on the ground
    private static final int FLOATING_LIFE = 1000;
    // how far above its surface a flat decal lies, so the two do not flicker
    private static final double LIFT = 0.012;

    private static final int MAX = 3584;
    private static final int[] kind = new int[MAX], cell = new int[MAX], age = new int[MAX], life = new int[MAX];
    private static final boolean[] live = new boolean[MAX];
    private static final double[] x = new double[MAX], y = new double[MAX], z = new double[MAX];
    private static final double[] prevX = new double[MAX], prevY = new double[MAX], prevZ = new double[MAX];
    private static final float[] vx = new float[MAX], vy = new float[MAX], vz = new float[MAX];
    // where a speck, streak or falling leaf stops: the water or ground below it
    private static final double[] stop = new double[MAX];
    private static final int[] impact = new int[MAX];
    private static final float[] size0 = new float[MAX], size1 = new float[MAX];
    private static final float[] red = new float[MAX], green = new float[MAX], blue = new float[MAX], alpha = new float[MAX];
    private static final float[] level = new float[MAX];
    private static final int[] turn = new int[MAX], light = new int[MAX];
    // whether a decal lies on water, and so rides its waves
    private static final boolean[] afloat = new boolean[MAX];
    private static final int[] count = new int[KINDS];
    private static int cursor;
    // which of the three puff pictures the next puff takes
    private static int puffs;
    private static ClientLevel world;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    // the fragment shader of the world sprites, under the name their pipeline asks for
    public static final Identifier SPRITE = Identifier.fromNamespaceAndPath("honeydusk", "core/sprite");

    public static String spriteSource(String particle) {
        return particle.replace("color.a < 0.1", "color.a < 0.004");
    }
    private static final RenderPipeline PIPELINE = Draw.pipeline("pipeline/honeydusk_sprites", "core/particle", SPRITE, DefaultVertexFormat.PARTICLE, true,
            BlendFunction.TRANSLUCENT, true, true, true);
    private static final Identifier SHEET = Identifier.fromNamespaceAndPath("honeydusk", "textures/environment/decals.png");
    private static final int VERTEX_SIZE = DefaultVertexFormat.PARTICLE.getVertexSize();
    private static GpuBuffer buffer;
    private static GpuBufferSlice transform;

    private Decals() {}

    public static void watch(ClientLevel level) {
        if (level != world) {
            world = level;
            clear();
        }
    }

    public static void clear() {
        java.util.Arrays.fill(live, false);
        java.util.Arrays.fill(count, 0);
        Wake.clear();
    }

    public static int live() {
        int total = 0;
        for (int each : count) total += each;
        return total;
    }

    public static boolean room(int kind) { return count[kind] < CAP[kind]; }

    public static int add(int kindOf, int cellOf, double px, double py, double pz, float from, float to, int lifetime,
                          float r, float g, float b, float a) {
        if (world == null || count[kindOf] >= CAP[kindOf]) return -1;
        for (int step = 0; step < MAX; step++) {
            int slot = (cursor + step) & (MAX - 1);
            if (live[slot]) continue;
            cursor = slot + 1;
            live[slot] = true;
            kind[slot] = kindOf;
            cell[slot] = cellOf;
            x[slot] = prevX[slot] = px;
            y[slot] = prevY[slot] = py;
            z[slot] = prevZ[slot] = pz;
            vx[slot] = vy[slot] = vz[slot] = 0.0f;
            stop[slot] = py;
            impact[slot] = 0;
            age[slot] = 0;
            life[slot] = Math.max(1, lifetime);
            size0[slot] = from;
            size1[slot] = to;
            red[slot] = r;
            green[slot] = g;
            blue[slot] = b;
            alpha[slot] = a;
            level[slot] = 0.0f;
            turn[slot] = (int) ((px * 7.0 + pz * 13.0) * 3.0) & 3;
            light[slot] = lightAt(px, py, pz);
            afloat[slot] = (kindOf <= PUFF || kindOf == CUBE) && surfaceAt(px, py, pz);
            count[kindOf]++;
            return slot;
        }
        return -1;
    }

    static int lightAt(double px, double py, double pz) {
        return LightCoordsUtil.getLightCoords(world, POS.set(Mth.floor(px), Mth.floor(py + 0.2), Mth.floor(pz)));
    }

    public static int ring(double px, double py, double pz, float from, float to, int lifetime, float a) {
        return add(RING, CELL_RING, px, py, pz, from, to, lifetime, RING_R, RING_G, RING_B, a);
    }

    public static int puff(double px, double py, double pz, float size, int lifetime, float dx, float dz) {
        puffs = (puffs + 1) % 3;
        int slot = add(PUFF, CELL_PUFF + puffs, px, py, pz, size * 0.6f, size, lifetime, 1.0f, 1.0f, 1.0f, 1.0f);
        drift(slot, dx, dz);
        if (slot >= 0) vy[slot] = 0.03f;
        return slot;
    }

    public static int jet(double px, double surface, double pz, float size, int lifetime, float dx, float dy, float dz) {
        puffs = (puffs + 1) % 3;
        int slot = add(PUFF, CELL_PUFF + puffs, px, surface, pz, size * 0.5f, size, lifetime, 0.84f, 0.92f, 1.0f, 1.0f);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            stop[slot] = surface;
            impact[slot] = 1;
            afloat[slot] = false;
        }
        return slot;
    }

    public static int mote(double px, double py, double pz, float dx, float dy, float dz, float size, int lifetime,
                           float r, float g, float b, float a, boolean glows, float flicker) {
        return mote(CELL_WHITE, px, py, pz, dx, dy, dz, size, lifetime, r, g, b, a, glows, flicker);
    }

    public static int mote(int picture, double px, double py, double pz, float dx, float dy, float dz, float size, int lifetime,
                           float r, float g, float b, float a, boolean glows, float flicker) {
        int slot = add(MOTE, picture, px, py, pz, size, size, lifetime, r, g, b, a);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            impact[slot] = glows ? 1 : 0;
            level[slot] = flicker;
            if (glows) light[slot] = LightCoordsUtil.FULL_BRIGHT;
        }
        return slot;
    }

    public static int bank(double px, double py, double pz, float dx, float dy, float dz, float wide, float tall, int lifetime, float r, float g, float b, float a) {
        int slot = mote(CELL_GLOW, px, py, pz, dx, dy, dz, wide, lifetime, r, g, b, a, false, 0.0f);
        if (slot >= 0) size1[slot] = tall;
        return slot;
    }

    public static int halo(double px, double py, double pz, float size, float before, float r, float g, float b, float a) {
        int slot = add(HALO, CELL_WHITE, px, py, pz, size, size, Integer.MAX_VALUE, r, g, b, a);
        if (slot >= 0) {
            light[slot] = LightCoordsUtil.FULL_BRIGHT;
            level[slot] = before;
        }
        return slot;
    }

    public static boolean halo(int slot, double px, double py, double pz) {
        return slot >= 0 && live[slot] && kind[slot] == HALO && life[slot] == Integer.MAX_VALUE && x[slot] == px && y[slot] == py && z[slot] == pz;
    }

    // the sides on which a wall, floor or ceiling shuts a halo's lamp in, as bits of #walls
    public static final int WEST = 1, EAST = 2, BELOW = 4, ABOVE = 8, NORTH = 16, SOUTH = 32;

    public static void walls(int slot, int sides) { impact[slot] = sides; }

    public static void strength(int slot, float a) { alpha[slot] = a; }

    public static void release(int slot) {
        if (slot >= 0 && live[slot] && kind[slot] == HALO && life[slot] == Integer.MAX_VALUE) life[slot] = age[slot] + (int) HALO_FADE;
    }

    public static int speck(double px, double py, double pz, double surface, float dx, float dy, float dz, float size) {
        int slot = add(SPECK, CELL_WHITE, px, py, pz, size, size, 40, 0.8f, 0.9f, 1.0f, 0.92f);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            stop[slot] = surface;
        }
        return slot;
    }

    public static int bubble(double px, double surface, double pz, float size, int lifetime, float r, float g, float b) {
        int slot = add(CUBE, CELL_WHITE, px, surface, pz, 0.0f, size, lifetime, r, g, b, 1.0f);
        if (slot >= 0) {
            stop[slot] = surface;
            level[slot] = ((slot * 37 & 63) / 63.0f - 0.5f) * 0.12f;
            light[slot] = LightCoordsUtil.FULL_BRIGHT;
        }
        return slot;
    }

    public static int marshBubble(double px, double surface, double pz, float size, int lifetime, float r, float g, float b) {
        int slot = add(CUBE, CELL_WHITE, px, surface, pz, 0.0f, size, lifetime, r, g, b, 1.0f);
        if (slot >= 0) {
            stop[slot] = surface;
            impact[slot] = 2;
            level[slot] = ((slot * 37 & 63) / 63.0f - 0.5f) * 0.05f;
        }
        return slot;
    }

    private static void burst(int bubble) {
        int pieces = 5 + (bubble & 3);
        for (int piece = 0; piece < pieces; piece++) {
            float angle = (piece + (bubble * 13 & 15) / 16.0f) / pieces * Mth.TWO_PI;
            float out = 0.03f + ((bubble * 7 + piece * 5) & 7) * 0.006f;
            int slot = add(CUBE, CELL_WHITE, x[bubble], y[bubble], z[bubble], 0.0f, 0.07f + ((bubble + piece * 3) & 7) * 0.012f, 30,
                    red[bubble], green[bubble], blue[bubble], 1.0f);
            if (slot < 0) return;
            vx[slot] = Mth.cos(angle) * out;
            vy[slot] = 0.16f + ((bubble * 3 + piece * 11) & 7) * 0.02f;
            vz[slot] = Mth.sin(angle) * out;
            stop[slot] = stop[bubble];
            impact[slot] = 1;
            level[slot] = ((slot * 29 & 31) / 31.0f - 0.5f) * 0.6f;
            light[slot] = LightCoordsUtil.FULL_BRIGHT;
        }
    }

    public static int streak(double px, double py, double pz, float dx, float dy, float dz, double ground, int leaves, float length, float wide, float a) {
        int slot = add(STREAK, CELL_WHITE, px, py, pz, length, wide, 60, 0.86f, 0.92f, 1.0f, a);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            stop[slot] = ground;
            impact[slot] = leaves;
        }
        return slot;
    }

    private static int cube(float px, float py, float pz, float half, float angle, float r, float g, float b, int lit) {
        float cos = Mth.cos(angle) * half, sin = Mth.sin(angle) * half;
        float[] cornerX = {cos, -sin, -cos, sin}, cornerZ = {sin, cos, -sin, -cos};
        for (int side = 0; side < 4; side++) {
            int next = side + 1 & 3;
            int shade = shaded(r, g, b, (side & 1) == 0 ? 0.8f : 0.66f);
            sprites.put(px + cornerX[side], py - half, pz + cornerZ[side], WHITE_U, WHITE_V, shade, lit);
            sprites.put(px + cornerX[side], py + half, pz + cornerZ[side], WHITE_U, WHITE_V, shade, lit);
            sprites.put(px + cornerX[next], py + half, pz + cornerZ[next], WHITE_U, WHITE_V, shade, lit);
            sprites.put(px + cornerX[next], py - half, pz + cornerZ[next], WHITE_U, WHITE_V, shade, lit);
        }
        for (int end = 0; end < 2; end++) {
            float height = end == 0 ? half : -half;
            // the top catches the lava's own light: lifted towards yellow
            int shade = end == 0 ? shaded(Math.min(1.0f, r * 1.08f), Math.min(1.0f, g * 1.35f), Math.min(1.0f, b * 1.6f + 0.06f), 1.0f) : shaded(r, g, b, 0.5f);
            for (int corner = 0; corner < 4; corner++) {
                int at = end == 0 ? corner : 3 - corner;
                sprites.put(px + cornerX[at], py + height, pz + cornerZ[at], WHITE_U, WHITE_V, shade, lit);
            }
        }
        return 6;
    }

    private static int shaded(float r, float g, float b, float shade) {
        return 0xFF000000 | Mth.clamp(Math.round(r * shade * 255.0f), 0, 255) << 16 | Mth.clamp(Math.round(g * shade * 255.0f), 0, 255) << 8
                | Mth.clamp(Math.round(b * shade * 255.0f), 0, 255);
    }

    private static boolean open(int bx, int by, int bz) {
        var state = world.getBlockState(POS.set(bx, by, bz));
        return state.getFluidState().isEmpty() && state.getCollisionShape(world, POS).isEmpty();
    }

    private static boolean water(int bx, int by, int bz) {
        return world.getFluidState(POS.set(bx, by, bz)).getType().isSame(Fluids.WATER);
    }

    public static double surface(int bx, int by, int bz) {
        if (world == null) return Double.NaN;
        for (int at = by - 1; at <= by + 2; at++) {
            if (water(bx, at, bz) && !water(bx, at + 1, bz)) return at + world.getFluidState(POS.set(bx, at, bz)).getHeight(world, POS);
        }
        return Double.NaN;
    }

    public static boolean surfaceAt(double px, double py, double pz) {
        int bx = Mth.floor(px), by = Mth.floor(py - 0.05), bz = Mth.floor(pz);
        return world != null && water(bx, by, bz) && !water(bx, by + 1, bz);
    }

    public static int falling(double px, double py, double pz, int cellOf, float r, float g, float b) {
        if (world == null || !room(FALLING)) return -1;
        int bx = Mth.floor(px), bz = Mth.floor(pz), by = Mth.floor(py);
        int below = by - 1;
        while (below > by - 24 && below > world.getMinY() && open(bx, below, bz)) below--;
        var state = world.getBlockState(POS.set(bx, below, bz));
        var fluid = state.getFluidState();
        if (open(bx, below, bz) || fluid.getType().isSame(Fluids.LAVA)) return -1;
        double ground = below + 1;
        int lands = 0;
        if (fluid.getType().isSame(Fluids.WATER)) {
            ground = surface(bx, below, bz);
            if (Double.isNaN(ground)) return -1;
            lands = PETAL;
        } else {
            var shape = state.getCollisionShape(world, POS.set(bx, below, bz));
            if (!shape.isEmpty()) ground = below + shape.max(Direction.Axis.Y);
        }
        int slot = add(FALLING, cellOf, px, py, pz, 1.0f, 1.0f, 600, r, g, b, 1.0f);
        if (slot >= 0) {
            vy[slot] = -0.03f - (slot & 7) * 0.003f;
            stop[slot] = ground + LIFT;
            impact[slot] = lands;
            // turning speed in radians a tick, either way round
            level[slot] = ((slot & 1) == 0 ? 1.0f : -1.0f) * (0.04f + (slot >> 1 & 7) * 0.01f);
        }
        return slot;
    }

    public static void drift(int slot, float dx, float dz) {
        if (slot >= 0) {
            vx[slot] = dx;
            vz[slot] = dz;
        }
    }

    public static void turn(int slot, int quarter) {
        if (slot >= 0) turn[slot] = quarter & 3;
    }

    private static void remove(int slot) {
        live[slot] = false;
        count[kind[slot]]--;
    }

    public static void tick(Entity viewer, float rain, float windX, float windZ) {
        if (world == null) return;
        Wake.tick();
        gatherPushers(viewer);
        for (int slot = 0; slot < MAX; slot++) {
            if (!live[slot]) continue;
            prevX[slot] = x[slot];
            prevY[slot] = y[slot];
            prevZ[slot] = z[slot];
            double dx = x[slot] - viewer.getX(), dz = z[slot] - viewer.getZ();
            // what is far from the viewer goes
            if (dx * dx + dz * dz > 1600.0) {
                remove(slot);
                continue;
            }
            int kindOf = kind[slot];
            if (++age[slot] >= life[slot]) {
                if (kindOf == CUBE && impact[slot] == 0) burst(slot);
                if (kindOf == CUBE && impact[slot] == 2) ring(x[slot], stop[slot] + LIFT, z[slot], size1[slot], size1[slot] * 3.2f, 26, 0.5f);
                remove(slot);
                continue;
            }
            if (kindOf == CUBE) {
                if (impact[slot] != 1) {
                    float grown = age[slot] / (float) life[slot];
                    float radius = size1[slot] * 0.5f * (1.0f - (1.0f - grown) * (1.0f - grown));
                    y[slot] = stop[slot] - radius * (0.5f - grown * 0.9f);
                } else {
                    vy[slot] -= 0.035f;
                    x[slot] += vx[slot];
                    y[slot] += vy[slot];
                    z[slot] += vz[slot];
                    if (vy[slot] < 0.0f && y[slot] < stop[slot]) remove(slot);
                }
                continue;
            }
            if (kindOf == HALO) continue;
            if (kindOf == MOTE) {
                // carried along, turning aside a little this way and that
                float wander = age[slot] * 0.11f + slot;
                x[slot] += vx[slot] + Mth.sin(wander) * 0.004f;
                y[slot] += vy[slot] + Mth.cos(wander * 0.8f) * 0.002f;
                z[slot] += vz[slot] + Mth.cos(wander * 1.3f) * 0.004f;
                if (impact[slot] == 0 && (age[slot] & 15) == (slot & 15)) light[slot] = lightAt(x[slot], y[slot], z[slot]);
                continue;
            }
            if (kindOf == SPECK || kindOf == STREAK) {
                if (kindOf == SPECK) vy[slot] -= SPECK_GRAVITY;
                x[slot] += vx[slot];
                y[slot] += vy[slot];
                z[slot] += vz[slot];
                if (y[slot] <= stop[slot] && vy[slot] < 0.0f) {
                    int leaves = impact[slot];
                    remove(slot);
                    // a drop of spray falling back onto water leaves a small ring
                    if (kindOf == SPECK && surfaceAt(x[slot], stop[slot], z[slot])) {
                        add(RAIN_RING, CELL_RAIN_RING, x[slot], stop[slot] + LIFT, z[slot], 0.2f, 0.7f, 12, RING_R, RING_G, RING_B, 0.45f);
                    }
                    if (leaves == SPLASH) {
                        add(SPLASH, CELL_SPLASH, x[slot], stop[slot], z[slot], 0.42f + (slot & 3) * 0.05f, 0.42f, 7, 0.94f, 0.97f, 1.0f, 0.9f);
                        // one landing in three throws a drop or two off to the side
                        if (slot % 3 == 0) {
                            float turn = slot * 2.4f;
                            for (int drop = 0; drop <= (slot & 1); drop++, turn += 2.6f) {
                                speck(x[slot], stop[slot] + 0.05, z[slot], stop[slot], Mth.cos(turn) * 0.05f, 0.1f + (slot >> 2 & 3) * 0.02f, Mth.sin(turn) * 0.05f, 0.05f);
                            }
                        }
                    } else if (leaves == RAIN_RING) {
                        add(RAIN_RING, CELL_RAIN_RING, x[slot], stop[slot] + LIFT, z[slot], 0.3f, 1.3f + (slot & 3) * 0.15f, 16, RING_R, RING_G, RING_B, 0.7f);
                    }
                }
                continue;
            }
            if (kindOf == FALLING || kindOf == PETAL) push(slot);
            if (kindOf == FALLING) {
                x[slot] += vx[slot];
                z[slot] += vz[slot];
                vx[slot] *= 0.9f;
                vz[slot] *= 0.9f;
                float sway = age[slot] * 0.08f + (slot & 31);
                x[slot] += Mth.sin(sway) * 0.025f + windX * 0.01f;
                z[slot] += Mth.cos(sway * 0.7f) * 0.015f + windZ * 0.01f;
                y[slot] += vy[slot];
                if (y[slot] <= stop[slot]) {
                    // lies a few seconds on the ground, or floats on when it came down on water
                    boolean floats = impact[slot] == PETAL && surfaceAt(x[slot], stop[slot], z[slot]);
                    remove(slot);
                    int lying = add(PETAL, cell[slot], x[slot], stop[slot], z[slot], 1.0f, 1.0f,
                            floats ? 1200 + (slot & 511) * 2 : 360 + (slot & 127), red[slot], green[slot], blue[slot], 1.0f);
                    turn(lying, slot & 3);
                    if (floats && lying >= 0) ring(x[slot], stop[slot], z[slot], 0.3f, 1.5f, 30, 0.5f);
                    continue;
                }
                if ((age[slot] & 15) == (slot & 15)) light[slot] = lightAt(x[slot], y[slot], z[slot]);
                continue;
            }
            if (kindOf == PUFF && impact[slot] == 1) {
                // thrown up: it arcs under its own weight and ends where it meets the water again
                vy[slot] -= 0.03f;
                x[slot] += vx[slot];
                y[slot] += vy[slot];
                z[slot] += vz[slot];
                if (vy[slot] < 0.0f && y[slot] < stop[slot]) remove(slot);
                continue;
            }
            if (kindOf == PUFF) {
                y[slot] += vy[slot];
                vy[slot] *= 0.7f;
            }
            if (vx[slot] != 0.0f || vz[slot] != 0.0f || kindOf == PETAL) {
                if (kindOf == PETAL) {
                    if (life[slot] >= FLOATING_LIFE) {
                        // on water they ease towards a slow drift with the wind
                        vx[slot] += (windX * 0.006f - vx[slot]) * 0.02f;
                        vz[slot] += (windZ * 0.006f - vz[slot]) * 0.02f;
                    } else {
                        vx[slot] = vx[slot] * 0.8f + windX * 0.0015f * ((age[slot] + slot) & 1);
                        vz[slot] = vz[slot] * 0.8f + windZ * 0.0015f * ((age[slot] + slot) & 1);
                    }
                } else {
                    vx[slot] *= 0.92f;
                    vz[slot] *= 0.92f;
                }
                double nextX = x[slot] + vx[slot], nextZ = z[slot] + vz[slot];
                if (kindOf == PETAL && life[slot] >= FLOATING_LIFE && (age[slot] & 7) == 0 && !surfaceAt(nextX, y[slot], nextZ)) {
                    // stopped at the bank
                    vx[slot] = vz[slot] = 0.0f;
                } else {
                    x[slot] = nextX;
                    z[slot] = nextZ;
                    if (kindOf == PETAL && life[slot] < FLOATING_LIFE && (age[slot] & 3) == 0
                            && open(Mth.floor(nextX), Mth.floor(y[slot] - 0.05), Mth.floor(nextZ))) {
                        // pushed off the edge of its block, a lying leaf falls again
                        int again = falling(nextX, y[slot], nextZ, cell[slot], red[slot], green[slot], blue[slot]);
                        if (again >= 0) {
                            vx[again] = vx[slot];
                            vz[again] = vz[slot];
                        }
                        remove(slot);
                        continue;
                    }
                }
            }
            if ((age[slot] & 15) == (slot & 15)) light[slot] = lightAt(x[slot], y[slot], z[slot]);
        }
    }

    private static final int MAX_PUSHERS = 16;
    private static final Entity[] PUSHERS = new Entity[MAX_PUSHERS];
    private static int pusherCount;

    private static void gatherPushers(Entity viewer) {
        java.util.Arrays.fill(PUSHERS, 0, pusherCount, null);
        pusherCount = 0;
        PUSHERS[pusherCount++] = viewer;
        for (var entity : world.entitiesForRendering()) {
            if (pusherCount >= MAX_PUSHERS) break;
            if (entity != viewer && entity instanceof LivingEntity && entity.onGround() && Math.abs(entity.getX() - viewer.getX()) < 16.0
                    && Math.abs(entity.getZ() - viewer.getZ()) < 16.0 && Math.abs(entity.getY() - viewer.getY()) < 6.0) {
                PUSHERS[pusherCount++] = entity;
            }
        }
    }

    private static void push(int slot) {
        for (int index = 0; index < pusherCount; index++) {
            var walker = PUSHERS[index];
            double dx = x[slot] - walker.getX(), dz = z[slot] - walker.getZ();
            double distance = dx * dx + dz * dz;
            double reach = Math.max(0.8, walker.getBbWidth() * 1.2);
            double height = y[slot] - walker.getBoundingBox().minY;
            if (distance > reach * reach || height < -0.6 || height > 1.9) continue;
            double stepX = walker.getX() - walker.xo, stepZ = walker.getZ() - walker.zo;
            double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
            if (step < 0.015 || step > 2.0) continue;
            double away = Math.sqrt(distance) + 0.05;
            float shove = (float) Math.min(0.12, step * 0.6);
            vx[slot] += (float) (dx / away) * shove + (float) stepX * 0.35f;
            vz[slot] += (float) (dz / away) * shove + (float) stepZ * 0.35f;
        }
    }

    public static int pick(int kindOf, Random random) {
        if (count[kindOf] == 0) return -1;
        int start = random.nextInt(MAX);
        for (int step = 0; step < MAX; step++) {
            int slot = (start + step) & (MAX - 1);
            if (live[slot] && kind[slot] == kindOf) return slot;
        }
        return -1;
    }

    public static double x(int slot) { return x[slot]; }

    public static double y(int slot) { return y[slot]; }

    public static double z(int slot) { return z[slot]; }

    // how many sprites are ready to draw this frame, and the sheet they are cut from
    private static int ready;
    private static SpriteVertices sprites;
    private static boolean unreadable;
    private static GpuTextureView sheet;
    private static boolean registered;

    public static void prepare() {
        ready = 0;
        var game = Minecraft.getInstance();
        if (world == null || game.level != world) return;
        int total = 0;
        for (int each : count) total += each;
        if (total == 0 && !Wake.any()) return;
        Waves.frame(game);
        var camera = game.gameRenderer.mainCamera();
        var eye = camera.position();
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // the camera's axes, for the sprites that turn to face it
        var left = camera.leftVector();
        var up = camera.upVector();
        float rx = -left.x(), ry = -left.y(), rz = -left.z(), ux = up.x(), uy = up.y(), uz = up.z();
        // the way the camera looks, for leaving out what lies behind it or far off to its side
        float aheadX = left.y() * uz - left.z() * uy, aheadY = left.z() * ux - left.x() * uz, aheadZ = left.x() * uy - left.y() * ux;
        // the level direction across the view, for sprites that stand upright
        float flat = Mth.sqrt(rx * rx + rz * rz);
        float fx = flat < 1.0e-4f ? 1.0f : rx / flat, fz = flat < 1.0e-4f ? 0.0f : rz / flat;
        int quads = 0;
        if (sprites == null && !unreadable) {
            sprites = SpriteVertices.of(DefaultVertexFormat.PARTICLE);
            unreadable = sprites == null;
            if (unreadable) Honeydusk.LOG.warn("The sprite vertex layout of this game is not one Honeydusk knows; its sprites are not drawn");
        }
        if (sprites == null) return;
        sprites.begin((total + count[CUBE] * 5 + count[RING] + count[HALO] * (HALO_QUADS - 1) + Wake.MAX_QUADS) * 4);
        for (int slot = 0; slot < MAX; slot++) {
            if (!live[slot]) continue;
            float span = Math.min(1.0f, (age[slot] + partial) / life[slot]);
            float size, a;
            float r = red[slot], g = green[slot], b = blue[slot];
            int kindOf = kind[slot];
            switch (kindOf) {
                case RING, RAIN_RING -> {
                    size = size0[slot] + (size1[slot] - size0[slot]) * (1.0f - (1.0f - span) * (1.0f - span));
                    // it comes up at once, holds through its spreading and thins out at the end
                    a = alpha[slot] * (1.0f - span) * (1.0f - 0.35f * span) * Math.min(1.0f, span * 10.0f + 0.4f);
                }
                case FOAM -> {
                    size = size0[slot] + (size1[slot] - size0[slot]) * span;
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 2.0f) * Math.min(1.0f, span * 8.0f + 0.3f);
                }
                case PETAL -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 6.0f) * Math.min(1.0f, span * 20.0f);
                }
                case PUFF -> {
                    // swells quickly, then shrinks and fades at the very end
                    size = span < 0.15f ? size0[slot] + (size1[slot] - size0[slot]) * span / 0.15f : size1[slot] * (1.0f - (span - 0.15f) * 0.55f);
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 5.0f);
                }
                case MOTE -> {
                    size = size0[slot];
                    float pulse = level[slot] > 0.0f ? 0.55f + 0.45f * Mth.sin((age[slot] + partial) * level[slot] + slot) : 1.0f;
                    a = alpha[slot] * Math.min(1.0f, Mth.sin(span * (float) Math.PI) * 2.5f) * pulse;
                }
                case HALO -> {
                    size = size0[slot];
                    float lived = age[slot] + partial;
                    a = alpha[slot] * Math.min(1.0f, lived / HALO_FADE) * Mth.clamp((life[slot] - lived) / HALO_FADE, 0.0f, 1.0f);
                }
                case SPLASH -> {
                    // springs up to its full size and thins away
                    size = size0[slot] * (0.5f + 0.5f * Math.min(1.0f, span * 2.5f));
                    a = alpha[slot] * (1.0f - span * span);
                }
                case CUBE -> {
                    size = impact[slot] != 1 ? size1[slot] * (1.0f - (1.0f - span) * (1.0f - span)) : size1[slot];
                    a = 1.0f;
                }
                default -> {
                    size = size0[slot];
                    a = alpha[slot];
                }
            }
            if (a <= 0.004f || size <= 0.01f) continue;
            float px = (float) (Mth.lerp(partial, prevX[slot], x[slot]) - eye.x);
            float py = (float) (Mth.lerp(partial, prevY[slot], y[slot]) - eye.y);
            float pz = (float) (Mth.lerp(partial, prevZ[slot], z[slot]) - eye.z);
            float half = size * 0.5f;
            boolean rides = afloat[slot];
            double worldX = px + eye.x, worldZ = pz + eye.z;
            float far = Mth.sqrt(px * px + py * py + pz * pz);
            if (px * aheadX + py * aheadY + pz * aheadZ < far * 0.1f - (size + 3.0f)) continue;
            if (rides && (kindOf == PUFF || kindOf == CUBE)) py += Waves.lift(worldX, worldZ, far);
            float lowX = Float.NEGATIVE_INFINITY, lowY = lowX, lowZ = lowX, highX = Float.POSITIVE_INFINITY, highY = highX, highZ = highX;
            if (kindOf == HALO) {
                // where solid blocks shut the lamp in, the halo ends just short of them
                int sides = impact[slot];
                if ((sides & WEST) != 0) lowX = px - 0.48f;
                if ((sides & EAST) != 0) highX = px + 0.48f;
                if ((sides & BELOW) != 0) lowY = py - 0.48f;
                if ((sides & ABOVE) != 0) highY = py + 0.48f;
                if ((sides & NORTH) != 0) lowZ = pz - 0.48f;
                if ((sides & SOUTH) != 0) highZ = pz + 0.48f;
                a *= Mth.clamp((HALO_REACH - far) / 8.0f, 0.0f, 1.0f) * Mth.clamp((far - 1.5f) / 4.5f, 0.0f, 1.0f);
                if (a <= 0.004f) continue;
                float pull = Math.min(level[slot], far * 0.4f) / Math.max(far, 1.0e-3f);
                px -= px * pull;
                py -= py * pull;
                pz -= pz * pull;
            }
            int picture = cell[slot];
            if (kindOf == SPLASH && span >= 0.5f) picture++;
            float u = (picture & 7) * 0.125f, v = (picture >> 3) * 0.125f, du = 0.125f, dv = 0.125f;
            int color = Mth.clamp(Math.round(a * 255.0f), 0, 255) << 24 | Mth.clamp(Math.round(r * 255.0f), 0, 255) << 16
                    | Mth.clamp(Math.round(g * 255.0f), 0, 255) << 8 | Mth.clamp(Math.round(b * 255.0f), 0, 255);
            int lit = light[slot];
            if (kindOf == HALO) {
                int hue = color & 0xFFFFFF;
                for (int ring = 0; ring < HALO_RING.length - 1; ring++) {
                    float inner = half * HALO_RING[ring], outer = half * HALO_RING[ring + 1];
                    int within = Math.round(a * HALO_SHARE[ring] * 255.0f) << 24 | hue, without = Math.round(a * HALO_SHARE[ring + 1] * 255.0f) << 24 | hue;
                    for (int spoke = 0; spoke < HALO_SPOKES; spoke++) {
                        float c0 = HALO_COS[spoke], s0 = HALO_SIN[spoke], c1 = HALO_COS[spoke + 1], s1 = HALO_SIN[spoke + 1];
                        for (int at = 0; at < 4; at++) {
                            float across = (at < 2 ? c1 : c0) * (at == 1 || at == 2 ? outer : inner);
                            float along = (at < 2 ? s1 : s0) * (at == 1 || at == 2 ? outer : inner);
                            sprites.put(Mth.clamp(px + rx * across + ux * along, lowX, highX), Mth.clamp(py + ry * across + uy * along, lowY, highY),
                                    Mth.clamp(pz + rz * across + uz * along, lowZ, highZ), WHITE_U, WHITE_V, at == 1 || at == 2 ? without : within, lit);
                        }
                    }
                }
                quads += HALO_QUADS - 1;
            } else if (kindOf == PUFF || kindOf == SPECK || kindOf == MOTE) {
                // turned to the camera, sitting on the water with its lower part sunk in
                float cy = kindOf == PUFF ? py + half * 0.5f : py;
                // a mote is as tall as it is wide, but for a bank of mist, which lies low
                float tall = kindOf == MOTE ? size1[slot] * 0.5f : half;
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, -half, -tall, u + du, v + dv, color, lit);
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, -half, tall, u + du, v, color, lit);
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, half, tall, u, v, color, lit);
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, half, -tall, u, v + dv, color, lit);
            } else if (kindOf == FALLING) {
                // turned to the camera, spinning about the line of sight and tipping as it tumbles
                float spin = (age[slot] + partial) * level[slot] + slot;
                float cos = Mth.cos(spin), sin = Mth.sin(spin);
                float tip = 0.45f + 0.55f * Math.abs(Mth.cos(spin * 0.6f + 1.0f));
                for (int at = 0; at < 4; at++) {
                    float side = at < 2 ? -1.0f : 1.0f, rise = at == 1 || at == 2 ? 1.0f : -1.0f;
                    corner(px, py, pz, rx, ry, rz, ux, uy, uz, (side * cos - rise * sin) * tip * half, (side * sin + rise * cos) * half,
                            side < 0.0f ? u + du : u, rise > 0.0f ? v : v + dv, color, lit);
                }
            } else if (kindOf == SPLASH) {
                float foot = py - size * 0.125f, head = foot + size;
                sprites.put(px - fx * half, foot, pz - fz * half, u + du, v + dv, color, lit);
                sprites.put(px - fx * half, head, pz - fz * half, u + du, v, color, lit);
                sprites.put(px + fx * half, head, pz + fz * half, u, v, color, lit);
                sprites.put(px + fx * half, foot, pz + fz * half, u, v + dv, color, lit);
            } else if (kindOf == CUBE) {
                quads += cube(px, py, pz, half, (age[slot] + partial) * level[slot], r, g, b, lit) - 1;
            } else if (kindOf == STREAK) {
                if (!streak(px, py, pz, vx[slot], vy[slot], vz[slot], size0[slot], size1[slot], color, lit)) continue;
            } else {
                int quarter = turn[slot];
                if (kindOf == RING) {
                    // a ring is a small wave: a dark trough runs just ahead of its crest
                    int trough = Mth.clamp(Math.round(a * 0.5f * 255.0f), 0, 255) << 24 | 0x0A1C38;
                    flat(px, py, pz, half * 1.09f, quarter, u, v, du, dv, trough, lit, rides, worldX, worldZ, far);
                    quads++;
                    py += 0.002f;
                }
                flat(px, py, pz, half, quarter, u, v, du, dv, color, lit, rides, worldX, worldZ, far);
            }
            quads++;
        }
        quads += Wake.build(sprites, eye.x, eye.y, eye.z, partial, WHITE_U, WHITE_V);
        if (quads == 0) return;
        if (buffer == null) {
            buffer = Draw.buffer("Honeydusk decals", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                    (MAX + CAP[CUBE] * 5 + CAP[RING] + CAP[HALO] * (HALO_QUADS - 1) + Wake.MAX_QUADS + 256) * 4 * VERTEX_SIZE);
        }
        var data = sprites.written();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0, data.remaining()), data);
        // the sheet is read in here: nothing can be loaded once the pass is open
        if (!registered) {
            registered = true;
            try (var stream = Decals.class.getResourceAsStream("/assets/honeydusk/textures/environment/decals.png")) {
                game.getTextureManager().register(SHEET, new DynamicTexture(() -> "Honeydusk decals", NativeImage.read(stream)));
            } catch (IOException | RuntimeException unreadable) {
                Honeydusk.LOG.warn("Could not read the decal sheet: {}", unreadable.toString());
            }
        }
        sheet = game.getTextureManager().getTexture(SHEET).getTextureView();
        ready = quads;
    }

    public static void place() {
        if (ready > 0) transform = Draw.transform(new Matrix4f(RenderSystem.getModelViewStack()), 1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void render(RenderPass pass) {
        int quads = ready;
        if (quads == 0 || buffer == null || sheet == null || transform == null) return;
        var game = Minecraft.getInstance();
        pass.pushDebugGroup(() -> "Honeydusk decals");
        Draw.begin(pass, PIPELINE, transform);
        Draw.texture(pass, "Sampler2", game.gameRenderer.lightmap(), true);
        Draw.texture(pass, "Sampler0", sheet, false);
        Draw.quads(pass, buffer, VERTEX_SIZE, quads);
        pass.popDebugGroup();
    }

    private static void flat(float px, float py, float pz, float half, int quarter, float u, float v, float du, float dv,
                             int color, int lit, boolean rides, double worldX, double worldZ, float far) {
        for (int at = 0; at < 4; at++) {
            int turned = (at + quarter) & 3;
            float cu = turned == 1 || turned == 2 ? du : 0.0f, cv = turned >= 2 ? dv : 0.0f;
            float ox = at == 1 || at == 2 ? half : -half, oz = at >= 2 ? half : -half;
            float oy = rides ? Waves.lift(worldX + ox, worldZ + oz, far) : 0.0f;
            sprites.put(px + ox, py + oy, pz + oz, u + cu, v + cv, color, lit);
        }
    }

    private static void corner(float px, float py, float pz, float rx, float ry, float rz, float ux, float uy, float uz,
                               float across, float along, float u, float v, int color, int lit) {
        sprites.put(px + rx * across + ux * along, py + ry * across + uy * along, pz + rz * across + uz * along, u, v, color, lit);
    }

    private static boolean streak(float px, float py, float pz, float dx, float dy, float dz, float far, float wide, int color, int lit) {
        float speed = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (speed < 1.0e-4f) return false;
        float nx = dx / speed, ny = dy / speed, nz = dz / speed;
        // across the streak: the fall direction crossed with the line of sight
        float sx = ny * pz - nz * py, sy = nz * px - nx * pz, sz = nx * py - ny * px;
        float length = Mth.sqrt(sx * sx + sy * sy + sz * sz);
        if (length < 1.0e-4f) return false;
        float scale = wide * 0.5f / length;
        sx *= scale;
        sy *= scale;
        sz *= scale;
        float tx = px - nx * far, ty = py - ny * far, tz = pz - nz * far;
        int faint = color & 0xFFFFFF | (int) ((color >>> 24) * 0.35f) << 24;
        sprites.put(px - sx, py - sy, pz - sz, WHITE_U, WHITE_V, color, lit);
        sprites.put(px + sx, py + sy, pz + sz, WHITE_U, WHITE_V, color, lit);
        sprites.put(tx + sx, ty + sy, tz + sz, WHITE_U, WHITE_V, faint, lit);
        sprites.put(tx - sx, ty - sy, tz - sz, WHITE_U, WHITE_V, faint, lit);
        return true;
    }
}
