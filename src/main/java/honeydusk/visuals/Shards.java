package honeydusk.visuals;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.render.Draw;
import honeydusk.render.Picture;
import honeydusk.render.SpriteVertices;
import honeydusk.IrisPacks;
import java.util.Random;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;

// small solid bits of blocks, items and creatures: they fly, hop, come to lie, and wear away. Those alive stand at the front of every array
public final class Shards {
    static final int MOST = 1100;
    static final float PIXEL = 1.0f / 16.0f;
    // the middle now and a tick ago, and the height of the ground it lies on
    private static final int X = 0, Y = 1, Z = 2, WAS_X = 3, WAS_Y = 4, WAS_Z = 5, GROUND = 6, PLACE = 7;
    // speed, turn, spin, half its size, the piece of the picture on it, half a pixel of that picture, how it moves, and how far it turned in the last tick
    private static final int VX = 0, VY = 1, VZ = 2, QX = 3, QY = 4, QZ = 5, QW = 6, SX = 7, SY = 8, SZ = 9, HX = 10, HY = 11, HZ = 12, U0 = 13, V0 = 14, U1 = 15, V1 = 16,
            IU = 17, IV = 18, WEIGHT = 19, DRAG = 20, BOUNCE = 21, AIRY = 22, LOW = 23, TX = 24, TY = 25, TZ = 26, SHAPE = 27;
    private static final int AGE = 0, LIFE = 1, HUE = 2, LIGHT = 3, SHEET = 4, STATE = 5, MARK = 6;
    private static final int LIES = 1, STILL = 2, OPEN = 4, TIGHT = 8, WET = 16, EMBER = 32, SOUL = 64, FLUSHED = 128;
    // ticks in which a bit wears away
    private static final float WEARS = 12.0f;
    // a landing slower than this is its last
    private static final float SLOW = 0.05f;
    // an ember from the flame until it is ash
    private static final int[] FIRE = {0xFFF6C8, 0xFFD25A, 0xFF9A2E, 0xE8601C, 0xA83412, 0x54241A}, BLUE = {0xE8FFFF, 0x9CF4F6, 0x4CD6E2, 0x229CB8, 0x166078, 0x1C2C3A};

    private static final double[] place = new double[MOST * PLACE];
    private static final float[] shape = new float[MOST * SHAPE];
    private static final int[] mark = new int[MOST * MARK];
    private static final Entity[] goal = new Entity[MOST];
    private static int live;

    private static final Identifier[] sheets = new Identifier[10];
    private static final int[] used = new int[sheets.length], first = new int[sheets.length], quads = new int[sheets.length];
    private static final GpuTextureView[] views = new GpuTextureView[sheets.length];

    static final Random RANDOM = new Random();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static ClientLevel world;
    private static float windX, windZ;
    // what the last look at a block found: the top of what is solid there, whether it fills only a part of the block, and whether it is wet
    private static double top;
    private static boolean partly, wet, burns;

    private static final RenderPipeline PIPELINE = Draw.solid("pipeline/honeydusk_shards", "core/particle", Decals.SPRITE, DefaultVertexFormat.PARTICLE);
    private static SpriteVertices vertices;
    private static GpuBuffer buffer;
    private static GpuBufferSlice transform;
    private static boolean ready, unreadable;

    private Shards() {}

    public static void clear() {
        java.util.Arrays.fill(goal, 0, live, null);
        java.util.Arrays.fill(used, 0);
        live = 0;
        ready = false;
    }

    // the pictures bits are cut from are read anew after the packs were
    public static void forget() {
        Cut.forget();
        clear();
    }

    // how many of so many bits the game's particle setting leaves
    static int some(int count) {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> count;
            case DECREASED -> (count + 1) / 2;
            case MINIMAL -> (count + 3) / 5;
        };
    }

    private static int sheet(Identifier name) {
        int free = -1;
        for (int at = 0; at < sheets.length; at++) {
            if (used[at] > 0 && name.equals(sheets[at])) return at;
            if (used[at] == 0 && free < 0) free = at;
        }
        if (free >= 0) sheets[free] = name;
        return free;
    }

    // a bit with its middle here, so many pixels wide, tall and deep. Below nothing when there is no room for it
    static int add(Identifier picture, double x, double y, double z, float wide, float tall, float deep, float u0, float v0, float u1, float v1, int hue, int light) {
        if (live == MOST) return -1;
        int sheet = sheet(picture);
        if (sheet < 0) return -1;
        int slot = live++, p = slot * PLACE, s = slot * SHAPE, m = slot * MARK;
        used[sheet]++;
        place[p + X] = place[p + WAS_X] = x;
        place[p + Y] = place[p + WAS_Y] = y;
        place[p + Z] = place[p + WAS_Z] = z;
        place[p + GROUND] = y;
        java.util.Arrays.fill(shape, s, s + SHAPE, 0.0f);
        shape[s + QW] = 1.0f;
        shape[s + HX] = wide * PIXEL * 0.5f;
        shape[s + HY] = tall * PIXEL * 0.5f;
        shape[s + HZ] = deep * PIXEL * 0.5f;
        // a hair inside the piece, so no neighbour shows at its edge
        float slackU = (u1 - u0) * 0.02f, slackV = (v1 - v0) * 0.02f;
        shape[s + U0] = u0 + slackU;
        shape[s + V0] = v0 + slackV;
        shape[s + U1] = u1 - slackU;
        shape[s + V1] = v1 - slackV;
        shape[s + IU] = (u1 - u0) / (2.0f * Math.max(1.0f, wide));
        shape[s + IV] = (v1 - v0) / (2.0f * Math.max(1.0f, tall));
        shape[s + DRAG] = 0.98f;
        mark[m + AGE] = 0;
        mark[m + LIFE] = 40;
        mark[m + HUE] = hue & 0xFFFFFF;
        mark[m + LIGHT] = light;
        mark[m + SHEET] = sheet;
        mark[m + STATE] = 0;
        goal[slot] = null;
        return slot;
    }

    // a bit cut out of a picture by chance
    static int cut(Cut cut, double x, double y, double z, int wide, int tall, float deep, int hue, int light) {
        boolean broad = wide > 1 || tall > 1;
        if (broad && !cut.wide()) {
            broad = false;
            if (tall > 1 && wide > 1) wide = tall = 1;
        }
        int spot = cut.spot(RANDOM, broad);
        if (spot < 0) return -1;
        float u = cut.left + (spot & 15) * cut.across, v = cut.top + (spot >> 4) * cut.down;
        // a long splinter repeats what it has
        return add(cut.sheet, x, y, z, wide, tall, deep, u, v, u + cut.across * (broad ? Math.min(Cut.BROAD, wide) : 1), v + cut.down * (broad ? Math.min(Cut.BROAD, tall) : 1), hue, light);
    }

    static int free() { return MOST - live; }

    // a push that is a little different for every bit
    static void pushSome(int slot, double aside, double up) {
        if (slot >= 0) push(slot, (RANDOM.nextDouble() - 0.5) * 2.0 * aside * 0.5, RANDOM.nextDouble() * up, (RANDOM.nextDouble() - 0.5) * 2.0 * aside * 0.5);
    }

    static void push(int slot, double dx, double dy, double dz) {
        int s = slot * SHAPE;
        shape[s + VX] += (float) dx;
        shape[s + VY] += (float) dy;
        shape[s + VZ] += (float) dz;
    }

    static void moves(int slot, float weight, float drag, float bounce, float airy, int life) {
        int s = slot * SHAPE;
        shape[s + WEIGHT] = weight;
        shape[s + DRAG] = drag;
        shape[s + BOUNCE] = bounce;
        shape[s + AIRY] = airy;
        mark[slot * MARK + LIFE] = life;
    }

    static void scaled(int slot, float scale) {
        int s = slot * SHAPE;
        for (int axis = HX; axis <= HZ; axis++) shape[s + axis] *= scale;
    }

    // it hangs where it is for so many ticks
    static void waits(int slot, int ticks) { mark[slot * MARK + AGE] = -ticks; }

    static void open(int slot, boolean open) { if (open) mark[slot * MARK + STATE] |= OPEN; }

    static void glows(int slot, boolean soul) {
        mark[slot * MARK + STATE] |= soul ? EMBER | SOUL : EMBER;
        mark[slot * MARK + LIGHT] = LightCoordsUtil.FULL_BRIGHT;
    }

    static void follows(int slot, Entity who) { goal[slot] = who; }

    // red from the blow, as the game shows a creature that is hurt, for its first moments
    static void flushed(int slot) { mark[slot * MARK + STATE] |= FLUSHED; }

    static void turned(int slot, float x, float y, float z, float w) {
        int s = slot * SHAPE;
        shape[s + QX] = x;
        shape[s + QY] = y;
        shape[s + QZ] = z;
        shape[s + QW] = w;
    }

    static void tumbles(int slot, float spin) {
        int s = slot * SHAPE;
        for (int axis = SX; axis <= SZ; axis++) shape[s + axis] = (RANDOM.nextFloat() - 0.5f) * 2.0f * spin;
    }

    // turned any way at all
    static void anyhow(int slot) {
        float x = RANDOM.nextFloat() - 0.5f, y = RANDOM.nextFloat() - 0.5f, z = RANDOM.nextFloat() - 0.5f, w = RANDOM.nextFloat() - 0.5f, size = Mth.sqrt(x * x + y * y + z * z + w * w);
        if (size > 1.0e-3f) turned(slot, x / size, y / size, z / size, w / size);
    }

    // a pale speck of dust that hangs in the air and goes with the wind
    static void speck(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        Decals.sheet();
        float size = 0.5f + RANDOM.nextFloat() * 0.4f;
        int slot = add(Decals.SHEET, x, y, z, size, size, size, Decals.WHITE_U, Decals.WHITE_V, Decals.WHITE_U, Decals.WHITE_V, 0xD6CCB8, lightAt(level, x, y, z));
        if (slot < 0) return;
        moves(slot, 0.0007f, 0.9f, 0.0f, 0.7f, 26 + RANDOM.nextInt(24));
        tumbles(slot, 0.15f);
        open(slot, open(level, x, y, z));
        push(slot, dx, dy, dz);
    }

    static boolean open(ClientLevel level, double x, double y, double z) { return level.getBrightness(LightLayer.SKY, POS.set(Mth.floor(x), Mth.floor(y), Mth.floor(z))) >= 9; }

    static int lightAt(ClientLevel level, double x, double y, double z) { return LightCoordsUtil.getLightCoords(level, POS.set(Mth.floor(x), Mth.floor(y), Mth.floor(z))); }

    // inside a full block there is no light, a shard that grazes one keeps its own
    private static int lightAt(ClientLevel level, double x, double y, double z, int had) {
        int light = lightAt(level, x, y, z);
        return light == 0 && level.getBlockState(POS).canOcclude() ? had : light;
    }

    // the light round a block, which itself may be dark inside
    static int lightRound(ClientLevel level, BlockPos pos) {
        int block = 0, sky = 0;
        for (int side = -1; side < 6; side++) {
            var step = side < 0 ? null : Direction.from3DDataValue(side);
            POS.set(pos.getX() + (step == null ? 0 : step.getStepX()), pos.getY() + (step == null ? 0 : step.getStepY()), pos.getZ() + (step == null ? 0 : step.getStepZ()));
            int light = LightCoordsUtil.getLightCoords(level, POS);
            block = Math.max(block, light & 0xFFFF);
            sky = Math.max(sky, light >>> 16);
        }
        return sky << 16 | block;
    }

    public static void tick(Minecraft game) {
        var level = game.level;
        if (level != world) {
            world = level;
            clear();
            Lamps.clear();
        }
        if (level == null || game.isPaused() || !level.tickRateManager().runsNormally()) return;
        Lamps.tick(game, level);
        if (live == 0) return;
        windX = Wind.x(level);
        windZ = Wind.z(level);
        for (int slot = 0; slot < live; slot++) if (!step(level, slot)) remove(slot--);
    }

    private static void remove(int slot) {
        used[mark[slot * MARK + SHEET]]--;
        int last = --live;
        if (slot != last) {
            System.arraycopy(place, last * PLACE, place, slot * PLACE, PLACE);
            System.arraycopy(shape, last * SHAPE, shape, slot * SHAPE, SHAPE);
            System.arraycopy(mark, last * MARK, mark, slot * MARK, MARK);
            goal[slot] = goal[last];
        }
        goal[last] = null;
    }

    // whether it lives on
    private static boolean step(ClientLevel level, int slot) {
        int p = slot * PLACE, s = slot * SHAPE, m = slot * MARK, age = ++mark[m + AGE];
        if (age <= 0) return true;
        if (age >= mark[m + LIFE]) return false;
        place[p + WAS_X] = place[p + X];
        place[p + WAS_Y] = place[p + Y];
        place[p + WAS_Z] = place[p + Z];
        int state = mark[m + STATE];
        if (goal[slot] != null) return chase(slot, p, s, age);
        if ((state & STILL) == 0) spin(s);
        if ((state & LIES) != 0) return lie(level, slot, p, s, m, age, state);
        fly(level, slot, p, s, m, state);
        return mark[m + AGE] < mark[m + LIFE];
    }

    private static boolean chase(int slot, int p, int s, int age) {
        var who = goal[slot];
        double dx = who.getX() - place[p + X], dy = who.getY() + who.getBbHeight() * 0.55 - place[p + Y], dz = who.getZ() - place[p + Z];
        if (dx * dx + dy * dy + dz * dz < 0.12 || who.isRemoved()) return false;
        // it leaps up first and then goes ever straighter for the one who took it
        float pull = Math.min(0.6f, age * 0.07f);
        shape[s + VX] += (float) (dx * 0.45 - shape[s + VX]) * pull;
        shape[s + VY] += (float) (dy * 0.45 - shape[s + VY]) * pull;
        shape[s + VZ] += (float) (dz * 0.45 - shape[s + VZ]) * pull;
        place[p + X] += shape[s + VX];
        place[p + Y] += shape[s + VY];
        place[p + Z] += shape[s + VZ];
        spin(s);
        return true;
    }

    private static void fly(ClientLevel level, int slot, int p, int s, int m, int state) {
        float drag = shape[s + DRAG], airy = shape[s + AIRY], vx = shape[s + VX] * drag, vy = shape[s + VY] * drag - shape[s + WEIGHT], vz = shape[s + VZ] * drag;
        double x = place[p + X], y = place[p + Y], z = place[p + Z];
        if (airy > 0.0f && (state & OPEN) != 0) {
            float gust = Gusts.at(x, z), hold = 0.05f + 0.34f * gust;
            vx += (windX * hold - vx) * 0.12f * airy;
            vz += (windZ * hold - vz) * 0.12f * airy;
            vy += (gust * 0.02f + 0.004f * Mth.sin(mark[m + AGE] * 0.3f + slot)) * airy * Mth.sqrt(windX * windX + windZ * windZ);
        }
        if ((state & WET) != 0) {
            // light things float up, heavy ones sink slowly
            vx *= 0.8f;
            vz *= 0.8f;
            vy = vy * 0.7f + (shape[s + WEIGHT] < 0.042f ? 0.03f : 0.005f);
        }
        float low = low(s);
        // a body that lies has parts below the ground, they come out of it on top
        boolean begins = mark[m + AGE] == 1;
        if (begins && solid(level, x, y - low, z) && top - (y - low) <= 0.5) y = top + low;
        // a turn may push its lowest corner into the ground, so it counts from where that was. The hair more holds what stands right on the edge of a block
        int cellX = Mth.floor(x), cellY = Mth.floor(y - (begins ? low : shape[s + LOW]) + 1.0e-4), cellZ = Mth.floor(z);
        shape[s + LOW] = low;
        boolean tight = (state & TIGHT) != 0;
        double nx = x + vx, ny = y + vy, nz = z + vz;
        if ((tight || Mth.floor(nx) != cellX) && solid(level, nx, y, z)) {
            vx *= -shape[s + BOUNCE];
            nx = x;
        }
        if ((tight || Mth.floor(nz) != cellZ) && solid(level, nx, y, nz)) {
            vz *= -shape[s + BOUNCE];
            nz = z;
        }
        if ((tight || Mth.floor(ny - low) != cellY) && solid(level, nx, ny - low, nz)) {
            if (vy > 0.0f || top - (y - low) > 0.5) {
                vy = 0.0f;
                ny = y;
            } else {
                float up = -vy * shape[s + BOUNCE];
                ny = top + low;
                vx *= 0.65f;
                vz *= 0.65f;
                if (up > SLOW) {
                    vy = up;
                    for (int axis = SX; axis <= SZ; axis++) shape[s + axis] = shape[s + axis] * -0.6f + (RANDOM.nextFloat() - 0.5f) * 0.5f;
                } else {
                    vy = 0.0f;
                    state |= LIES;
                    place[p + GROUND] = top;
                    for (int axis = SX; axis <= SZ; axis++) shape[s + axis] *= 0.3f;
                }
            }
        }
        int inX = Mth.floor(nx), inY = Mth.floor(ny - low), inZ = Mth.floor(nz);
        if (inX != cellX || inY != cellY || inZ != cellZ || mark[m + AGE] == 3) {
            solid(level, nx, ny - low, nz);
            state = state & ~(TIGHT | WET) | (partly ? TIGHT : 0) | (wet ? WET : 0);
            if (burns) mark[m + LIFE] = mark[m + AGE];
            if ((state & EMBER) == 0) mark[m + LIGHT] = lightAt(level, nx, ny + 0.02, nz, mark[m + LIGHT]);
            else if (wet) mark[m + LIFE] = mark[m + AGE];
        }
        place[p + X] = nx;
        place[p + Y] = ny;
        place[p + Z] = nz;
        shape[s + VX] = vx;
        shape[s + VY] = vy;
        shape[s + VZ] = vz;
        mark[m + STATE] = state;
    }

    private static boolean lie(ClientLevel level, int slot, int p, int s, int m, int age, int state) {
        float vx = shape[s + VX] * 0.6f, vz = shape[s + VZ] * 0.6f;
        double x = place[p + X], z = place[p + Z];
        if ((state & STILL) == 0) {
            if (vx * vx + vz * vz > 1.0e-5f) {
                double nx = x + vx, nz = z + vz;
                if (Mth.floor(nx) != Mth.floor(x) || Mth.floor(nz) != Mth.floor(z)) {
                    // over an edge it falls on, at a wall it stops
                    if (solid(level, nx, place[p + GROUND] + 0.03, nz)) vx = vz = 0.0f;
                    else if (!solid(level, nx, place[p + GROUND] - 0.03, nz)) state &= ~LIES;
                }
                x += vx;
                z += vz;
            } else vx = vz = 0.0f;
            boolean flat = settles(s);
            shape[s + LOW] = low(s);
            if (flat && vx == 0.0f && vz == 0.0f) state |= STILL;
            place[p + Y] = place[p + GROUND] + shape[s + LOW];
        }
        if ((age + slot & 15) == 0 && !solid(level, x, place[p + GROUND] - 0.03, z)) state &= ~(LIES | STILL);
        // a gust takes light things up again
        if (shape[s + AIRY] > 0.4f && (state & OPEN) != 0 && (age + slot & 3) == 0 && RANDOM.nextInt(3) == 0) {
            float gust = Gusts.at(x, z);
            if (gust > 0.6f) {
                state &= ~(LIES | STILL);
                shape[s + VY] = 0.05f + 0.07f * gust;
                vx = windX * 0.14f;
                vz = windZ * 0.14f;
                tumbles(slot, 0.5f);
            }
        }
        place[p + X] = x;
        place[p + Z] = z;
        shape[s + VX] = vx;
        shape[s + VZ] = vz;
        mark[m + STATE] = state;
        return true;
    }

    private static boolean solid(ClientLevel level, double x, double y, double z) {
        int bx = Mth.floor(x), by = Mth.floor(y), bz = Mth.floor(z);
        var state = level.getBlockState(POS.set(bx, by, bz));
        partly = wet = burns = false;
        if (state.isAir()) return false;
        var fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            burns = fluid.is(net.minecraft.tags.FluidTags.LAVA);
            wet = !burns;
        }
        var solid = state.getCollisionShape(level, POS);
        if (solid.isEmpty()) return false;
        top = by + solid.max(Direction.Axis.Y);
        if (state.isCollisionShapeFullBlock(level, POS)) return true;
        partly = true;
        double inX = x - bx, inY = y - by, inZ = z - bz;
        return inY <= solid.max(Direction.Axis.Y) && inY >= solid.min(Direction.Axis.Y) && inX >= solid.min(Direction.Axis.X) && inX <= solid.max(Direction.Axis.X)
                && inZ >= solid.min(Direction.Axis.Z) && inZ <= solid.max(Direction.Axis.Z);
    }

    // turned on by its spin for a tick
    private static void spin(int s) {
        System.arraycopy(shape, s + SX, shape, s + TX, 3);
        float wx = shape[s + SX] * 0.5f, wy = shape[s + SY] * 0.5f, wz = shape[s + SZ] * 0.5f, x = shape[s + QX], y = shape[s + QY], z = shape[s + QZ], w = shape[s + QW];
        float nx = x + wx * w + wy * z - wz * y, ny = y + wy * w + wz * x - wx * z, nz = z + wz * w + wx * y - wy * x, nw = w - wx * x - wy * y - wz * z;
        float size = 1.0f / Mth.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
        shape[s + QX] = nx * size;
        shape[s + QY] = ny * size;
        shape[s + QZ] = nz * size;
        shape[s + QW] = nw * size;
    }

    // how far its lowest corner is below its middle
    private static float low(int s) {
        float x = shape[s + QX], y = shape[s + QY], z = shape[s + QZ], w = shape[s + QW];
        return Math.abs(2.0f * (x * y + w * z)) * shape[s + HX] + Math.abs(1.0f - 2.0f * (x * x + z * z)) * shape[s + HY] + Math.abs(2.0f * (y * z - w * x)) * shape[s + HZ];
    }

    // it tips over onto its broadest side. Whether it is there
    private static boolean settles(int s) {
        float x = shape[s + QX], y = shape[s + QY], z = shape[s + QZ], w = shape[s + QW], best = -1.0f, ax = 0.0f, ay = 1.0f, az = 0.0f;
        for (int axis = 0; axis < 3; axis++) {
            float up = axis == 0 ? 2.0f * (x * y + w * z) : axis == 1 ? 1.0f - 2.0f * (x * x + z * z) : 2.0f * (y * z - w * x);
            float weighed = Math.abs(up) / shape[s + HX + axis];
            if (weighed <= best) continue;
            best = weighed;
            float side = up < 0.0f ? -1.0f : 1.0f;
            ax = side * (axis == 0 ? 1.0f - 2.0f * (y * y + z * z) : axis == 1 ? 2.0f * (x * y - w * z) : 2.0f * (x * z + w * y));
            ay = side * up;
            az = side * (axis == 0 ? 2.0f * (x * z - w * y) : axis == 1 ? 2.0f * (y * z + w * x) : 1.0f - 2.0f * (x * x + y * y));
        }
        // the turn from that side's way to straight up
        shape[s + SX] = -az * 0.55f;
        shape[s + SY] *= 0.5f;
        shape[s + SZ] = ax * 0.55f;
        if (ay > 0.9998f && Math.abs(shape[s + SY]) < 0.01f) {
            shape[s + SX] = shape[s + SY] = shape[s + SZ] = 0.0f;
            return true;
        }
        return false;
    }

    public static void prepare() {
        ready = false;
        var game = Minecraft.getInstance();
        if (live == 0 || game.level != world || unreadable) return;
        if (vertices == null) {
            vertices = SpriteVertices.of(DefaultVertexFormat.PARTICLE);
            unreadable = vertices == null;
            if (unreadable) return;
        }
        var camera = game.gameRenderer.mainCamera();
        var eye = camera.position();
        var left = camera.leftVector();
        var up = camera.upVector();
        float aheadX = left.y() * up.z() - left.z() * up.y(), aheadY = left.z() * up.x() - left.x() * up.z(), aheadZ = left.x() * up.y() - left.y() * up.x();
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        vertices.begin(live * 12, IrisPacks.particleBytes(DefaultVertexFormat.PARTICLE.getVertexSize()));
        int total = 0;
        for (int sheet = 0; sheet < sheets.length; sheet++) {
            first[sheet] = total;
            quads[sheet] = 0;
            if (used[sheet] == 0) continue;
            for (int slot = 0; slot < live; slot++) if (mark[slot * MARK + SHEET] == sheet) quads[sheet] += build(slot, partial, eye.x, eye.y, eye.z, aheadX, aheadY, aheadZ);
            total += quads[sheet];
            views[sheet] = quads[sheet] > 0 ? Picture.view(sheets[sheet]) : null;
        }
        if (total == 0) return;
        if (buffer == null) buffer = Draw.buffer("Honeydusk shards", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, MOST * 12 * SpriteVertices.WIDEST);
        var data = vertices.written();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0, data.remaining()), data);
        ready = true;
    }

    private static int build(int slot, float partial, double eyeX, double eyeY, double eyeZ, float aheadX, float aheadY, float aheadZ) {
        int p = slot * PLACE, s = slot * SHAPE, m = slot * MARK, state = mark[m + STATE];
        float px = (float) (Mth.lerp(partial, place[p + WAS_X], place[p + X]) - eyeX), py = (float) (Mth.lerp(partial, place[p + WAS_Y], place[p + Y]) - eyeY),
                pz = (float) (Mth.lerp(partial, place[p + WAS_Z], place[p + Z]) - eyeZ), far = Mth.sqrt(px * px + py * py + pz * pz);
        if (far < 0.2f || px * aheadX + py * aheadY + pz * aheadZ < far * 0.1f - 1.0f) return 0;
        float lived = Math.max(0.0f, mark[m + AGE] + partial), left = mark[m + LIFE] - lived, scale = Math.clamp(left / WEARS, 0.0f, 1.0f);
        if (scale <= 0.02f) return 0;
        // right before the eye it looks no larger than a block away
        if (far < 1.0f) scale *= far;
        // what lies stays on the ground as it wears away
        if ((state & LIES) != 0) py -= shape[s + LOW] * (1.0f - scale);
        float x = shape[s + QX], y = shape[s + QY], z = shape[s + QZ], w = shape[s + QW];
        if ((state & STILL) == 0 && mark[m + AGE] > 0) {
            // back from the turn at the end of this tick
            float back = (partial - 1.0f) * 0.5f, wx = shape[s + TX] * back, wy = shape[s + TY] * back, wz = shape[s + TZ] * back;
            float nx = x + wx * w + wy * z - wz * y, ny = y + wy * w + wz * x - wx * z, nz = z + wz * w + wx * y - wy * x, nw = w - wx * x - wy * y - wz * z;
            float size = 1.0f / Mth.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
            x = nx * size;
            y = ny * size;
            z = nz * size;
            w = nw * size;
        }
        float ax = 1.0f - 2.0f * (y * y + z * z), ay = 2.0f * (x * y + w * z), az = 2.0f * (x * z - w * y);
        float bx = 2.0f * (x * y - w * z), by = 1.0f - 2.0f * (x * x + z * z), bz = 2.0f * (y * z + w * x);
        float cx = 2.0f * (x * z + w * y), cy = 2.0f * (y * z - w * x), cz = 1.0f - 2.0f * (x * x + y * y);
        float hx = shape[s + HX] * scale, hy = shape[s + HY] * scale, hz = shape[s + HZ] * scale;
        float u0 = shape[s + U0], v0 = shape[s + V0], u1 = shape[s + U1], v1 = shape[s + V1];
        int hue = mark[m + HUE], light = mark[m + LIGHT];
        boolean ember = (state & EMBER) != 0;
        if (ember) {
            int[] ramp = (state & SOUL) != 0 ? BLUE : FIRE;
            hue = ramp[Math.min(ramp.length - 1, (int) (lived / mark[m + LIFE] * ramp.length))];
        }
        if ((state & FLUSHED) != 0 && lived < 10.0f) {
            float pale = 0.62f + 0.038f * lived;
            hue = hue & 0xFF0000 | (int) ((hue >> 8 & 255) * pale) << 8 | (int) ((hue & 255) * pale);
        }
        int made = 0;
        // of each pair of sides the one that faces the eye is drawn
        float a = px * ax + py * ay + pz * az, b = px * bx + py * by + pz * bz, c = px * cx + py * cy + pz * cz;
        if (Math.abs(c) > hz) {
            float side = c > 0.0f ? -hz : hz;
            int color = shaded(hue, cx, cy, cz, side, ember);
            float ox = px + cx * side, oy = py + cy * side, oz = pz + cz * side;
            corner(ox, oy, oz, ax, ay, az, -hx, bx, by, bz, -hy, u0, v0, color, light);
            corner(ox, oy, oz, ax, ay, az, -hx, bx, by, bz, hy, u0, v1, color, light);
            corner(ox, oy, oz, ax, ay, az, hx, bx, by, bz, hy, u1, v1, color, light);
            corner(ox, oy, oz, ax, ay, az, hx, bx, by, bz, -hy, u1, v0, color, light);
            made++;
        }
        if (Math.abs(a) > hx) {
            boolean near = a > 0.0f;
            float side = near ? -hx : hx, u = near ? u0 + shape[s + IU] : u1 - shape[s + IU];
            int color = shaded(hue, ax, ay, az, side, ember);
            float ox = px + ax * side, oy = py + ay * side, oz = pz + az * side;
            corner(ox, oy, oz, cx, cy, cz, -hz, bx, by, bz, -hy, u, v0, color, light);
            corner(ox, oy, oz, cx, cy, cz, -hz, bx, by, bz, hy, u, v1, color, light);
            corner(ox, oy, oz, cx, cy, cz, hz, bx, by, bz, hy, u, v1, color, light);
            corner(ox, oy, oz, cx, cy, cz, hz, bx, by, bz, -hy, u, v0, color, light);
            made++;
        }
        if (Math.abs(b) > hy) {
            boolean near = b > 0.0f;
            float side = near ? -hy : hy, v = near ? v0 + shape[s + IV] : v1 - shape[s + IV];
            int color = shaded(hue, bx, by, bz, side, ember);
            float ox = px + bx * side, oy = py + by * side, oz = pz + bz * side;
            corner(ox, oy, oz, ax, ay, az, -hx, cx, cy, cz, -hz, u0, v, color, light);
            corner(ox, oy, oz, ax, ay, az, -hx, cx, cy, cz, hz, u0, v, color, light);
            corner(ox, oy, oz, ax, ay, az, hx, cx, cy, cz, hz, u1, v, color, light);
            corner(ox, oy, oz, ax, ay, az, hx, cx, cy, cz, -hz, u1, v, color, light);
            made++;
        }
        return made;
    }

    private static void corner(float ox, float oy, float oz, float ax, float ay, float az, float along, float bx, float by, float bz, float across, float u, float v, int color, int light) {
        vertices.put(ox + ax * along + bx * across, oy + ay * along + by * across, oz + az * along + bz * across, u, v, color, light);
    }

    // the land's own light on a side: full from above, less on the sides, least below
    private static int shaded(int hue, float nx, float ny, float nz, float side, boolean ember) {
        if (ember) return 0xFF000000 | hue;
        float shade = nx * nx * 0.62f + nz * nz * 0.8f + ny * ny * (ny * side > 0.0f ? 1.0f : 0.5f);
        return 0xFF000000 | (int) ((hue >> 16 & 255) * shade) << 16 | (int) ((hue >> 8 & 255) * shade) << 8 | (int) ((hue & 255) * shade);
    }

    public static void place() {
        if (ready) transform = Draw.transform(new Matrix4f(RenderSystem.getModelViewStack()), 1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void render(RenderPass pass) {
        if (!ready || transform == null) return;
        pass.pushDebugGroup(() -> "Honeydusk shards");
        Draw.begin(pass, PIPELINE, transform);
        Draw.texture(pass, "Sampler2", Minecraft.getInstance().gameRenderer.lightmap(), true);
        for (int sheet = 0; sheet < sheets.length; sheet++) {
            if (quads[sheet] == 0 || views[sheet] == null) continue;
            Draw.texture(pass, "Sampler0", views[sheet], false);
            Draw.quads(pass, buffer, vertices.stride(), first[sheet], quads[sheet]);
        }
        pass.popDebugGroup();
    }
}
