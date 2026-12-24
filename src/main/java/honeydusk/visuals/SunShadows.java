package honeydusk.visuals;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import honeydusk.HoneyduskOptions;
import honeydusk.budget.Meter;
import honeydusk.budget.Steady;
import honeydusk.render.SunCast;
import honeydusk.render.SunMap;

// shadows of the land under the sun and the moon: where the light's map of depths lies, when it is drawn anew, and what the land's shader is told of it
public final class SunShadows {
    // what the shadows add to the game's shared block of shader values: three rows into the map, the light, how it looks, where the map of moving things lies in it and which part of it they take
    public static final int EXTRA_BYTES = 7 * 16;
    // the light's path leans to the south, so a noon sun still throws a shadow
    private static final float LEAN = (float) Math.toRadians(20.0);
    // how far a high light turns before the map is drawn anew
    private static final float STEP = (float) Math.toRadians(0.2);
    // blocks the camera moves before the map follows
    private static final float CELL = 8.0f;
    // blocks toward the light past the map's own reach from which land still casts
    private static final float ABOVE = 128.0f;
    // frames one drawing of the map is spread over
    private static final int PARTS = 4;
    private static final long CHANGE_NANOS = 150_000_000L;
    // half of a section's diagonal
    private static final float ROUND = 13.9f;
    private static final int LOOKED_EACH_FRAME = 16;
    // the width of the map of moving things
    static final int BODY_SIZE = 1024;

    // one map: the light's axes, the middle of the map along them, and its size
    private static final class Map {
        final int slot;
        boolean drawn;
        float turn;
        boolean moon;
        final double[] right = new double[3], up = new double[3], light = new double[3];
        double middleRight, middleUp, middleLight;
        float half, reach;

        Map(int slot) { this.slot = slot; }

        float depth() { return 2.0f * half + ABOVE; }

        void aim(float turn, boolean moon, Vec3 camera, float reach, int size) {
            this.turn = turn;
            this.moon = moon;
            this.reach = reach;
            half = reach + CELL;
            double across = -Math.sin(turn), height = Math.cos(turn);
            double sign = moon ? -1.0 : 1.0, sin = Math.sin(LEAN), cos = Math.cos(LEAN);
            // the moon runs along the same leaning circle, so both lights lean to the south when they stand high
            set(light, sign * across, sign * height * cos, height * sin * sign);
            set(right, 0.0, -sin, cos);
            set(up, light[1] * right[2] - light[2] * right[1], light[2] * right[0] - light[0] * right[2], light[0] * right[1] - light[1] * right[0]);
            double texel = 2.0 * half / size, cell = Math.ceil(CELL / texel) * texel;
            middleRight = Math.round(along(right, camera) / cell) * cell;
            middleUp = Math.round(along(up, camera) / cell) * cell;
            middleLight = Math.round(along(light, camera) / CELL) * CELL;
        }

        boolean holds(Vec3 camera) {
            return Math.abs(along(right, camera) - middleRight) < CELL && Math.abs(along(up, camera) - middleUp) < CELL
                    && Math.abs(along(light, camera) - middleLight) < CELL;
        }

        // the place in the map of a point given from the camera, as three rows: across, up, and depth that grows toward the light
        void rows(Vec3 camera, float[] into) {
            row(into, 0, right, 0.5 / half, (along(right, camera) - middleRight) * 0.5 / half + 0.5);
            row(into, 4, up, 0.5 / half, (along(up, camera) - middleUp) * 0.5 / half + 0.5);
            row(into, 8, light, 1.0 / depth(), (along(light, camera) - middleLight + half) / depth());
        }
    }

    private static final Map[] MAPS = {new Map(0), new Map(1)};
    private static int front;
    private static boolean ready;
    private static Map drawing;
    private static int part, parts;
    private static final ObjectArrayList<RenderSection> CASTERS = new ObjectArrayList<>();
    private static List<RenderSection> casting = List.of();
    private static int looked;
    private static volatile boolean touched;
    private static volatile double nearX, nearZ;
    private static long startedAt;
    private static ClientLevel world;
    private static float amount;
    private static long eased;
    private static int size = 2048;
    // the middle of the map of moving things within the map of the land, and how many times it fits in there
    private static float bodyRight, bodyUp, bodyScale = 1.0f;
    // the part of the map of the land behind which moving things stand: two low edges, two high ones
    private static final float[] BODY_EDGES = {1.0f, 1.0f, 0.0f, 0.0f};
    private static boolean bodiesDue;
    private static float reached;
    private static Map bodiesOf;
    private static float bodiesTurn;
    // until when the shadows are shown at full strength for a trial, in nanoseconds
    private static long asked;
    private static final Long2IntOpenHashMap LOWEST = new Long2IntOpenHashMap();
    private static long lowestAt;

    private SunShadows() {}

    public static void test() { asked = System.nanoTime() + 60_000_000_000L; }

    public static boolean showing() { return amount > 0.0f; }

    // the slot of the map the land reads
    public static int front() { return MAPS[front].drawn ? front : -1; }

    public static List<RenderSection> casting() { return casting; }

    // the way to the light of the map being drawn
    public static double light(int axis) { return drawing.light[axis]; }

    // how much of the shadows this frame shows
    static float shown() { return MAPS[front].drawn && !Meter.mutes("sun-shadows") ? amount * Math.min(1.0f, HoneyduskOptions.sunShadowStrength()) : 0.0f; }

    // the way to the light of the map the land reads
    static double toward(int axis) { return MAPS[front].light[axis]; }

    // the sky's light that is left in the shade
    static float skyInShade() { return Math.max(2.0f, 15.0f - 7.0f * Math.max(1.0f, HoneyduskOptions.sunShadowStrength())); }

    public static void meshChanged(BlockPos origin) {
        if (touched) return;
        double reach = MAPS[front].half + ABOVE;
        if (Math.abs(origin.getX() - nearX) < reach && Math.abs(origin.getZ() - nearZ) < reach) touched = true;
    }

    // a section that should cast was still waiting for its faces to reach the graphics card
    public static void waiting() { touched = true; }

    // the sections in sight, and with them a few that only the light sees, so that those are built as well
    public static ObjectArrayList<RenderSection> withUnseen(ObjectArrayList<RenderSection> visible) {
        if (CASTERS.isEmpty() || !HoneyduskOptions.sunShadows()) return visible;
        int count = Math.min(LOOKED_EACH_FRAME, CASTERS.size());
        var both = new ObjectArrayList<RenderSection>(visible.size() + count);
        both.addAll(visible);
        for (int each = 0; each < count; each++) {
            looked = (looked + 1) % CASTERS.size();
            both.add(CASTERS.get(looked));
        }
        return both;
    }

    private static void forget() {
        for (var map : MAPS) map.drawn = false;
        ready = false;
        drawing = null;
        CASTERS.clear();
        casting = List.of();
        LOWEST.clear();
        BodyShadows.forget();
        amount = 0.0f;
    }

    private static void release() {
        forget();
        world = null;
        SunMap.release();
    }

    // draws what is due of the map, before the land of this frame
    public static void update(LevelRenderer renderer, SectionRenderDispatcher dispatcher) {
        var game = Minecraft.getInstance();
        var level = game.level;
        var state = game.gameRenderer.gameRenderState().levelRenderState;
        var camera = state.cameraRenderState.pos;
        var sky = state.skyRenderState;
        if (level != world) {
            forget();
            world = level;
        }
        boolean wanted = HoneyduskOptions.sunShadows() && level != null && camera != null && sky.skybox == DimensionType.Skybox.OVERWORLD;
        long now = System.nanoTime();
        float target = 0.0f;
        boolean moon = false;
        if (wanted) {
            float height = Mth.cos(sky.sunAngle);
            moon = height < 0.0f;
            float clear = 1.0f - Math.max(level.getRainLevel(1.0f), level.getThunderLevel(1.0f));
            target = clear * (moon ? 0.7f * moonlight(sky.moonPhase.index()) * smooth(0.04f, 0.2f, -height) : smooth(0.02f, 0.14f, height));
            if (now < asked) target = 1.0f;
        }
        float seconds = eased == 0L ? 1.0f : Math.clamp((now - eased) / 1.0e9f, 0.0f, 1.0f);
        eased = now;
        amount += Math.clamp(target - amount, -seconds * 2.0f, seconds * 2.0f);
        if (!wanted && amount <= 0.0f) {
            if (SunMap.held()) release();
            return;
        }
        if (target <= 0.0f && amount <= 0.0f || !wanted) return;
        nearX = camera.x;
        nearZ = camera.z;
        float reach = Math.min(Steady.shade(HoneyduskOptions.sunShadowDistance()), game.options.getEffectiveRenderDistance() * 16.0f);
        int wide = Math.min(HoneyduskOptions.sunShadowDistance(), game.options.getEffectiveRenderDistance() * 16.0f) > 104.0f ? 3072 : 2048;
        if (wide != size) {
            size = wide;
            forget();
            amount = 0.0f;
        }
        // a low sun moves the long shadows faster, so it is followed in finer steps
        float high = Math.abs(Mth.cos(sky.sunAngle)), step = high > 0.7f ? STEP : high > 0.45f ? STEP * 0.5f : STEP * 0.25f;
        float turn = Math.round(sky.sunAngle / step) * step;
        var shown = MAPS[front];
        if (bodiesDue && shown.drawn) {
            bodiesDue = false;
            BodyShadows.draw(level, state.cameraRenderState);
        }
        if (drawing == null && !ready) {
            boolean jump = !shown.drawn || shown.moon != moon || Math.abs(Mth.wrapDegrees(Math.toDegrees(turn - shown.turn))) > 2.0;
            boolean moved = jump || shown.turn != turn || shown.reach != reach || !shown.holds(camera) || Meter.sunMoves(now - startedAt);
            if (moved || touched && now - startedAt > CHANGE_NANOS) {
                touched = false;
                startedAt = now;
                drawing = MAPS[1 - front];
                drawing.drawn = false;
                drawing.aim(turn, moon, camera, reach, size);
                gather(level);
                part = 0;
                parts = jump ? 1 : PARTS;
            }
        }
        if (drawing == null) return;
        int from = CASTERS.size() * part / parts, to = CASTERS.size() * (part + 1) / parts;
        casting = CASTERS.subList(from, to);
        float[] row = new float[12];
        drawing.rows(camera, row);
        SunCast.draw(renderer, dispatcher, drawing.slot, size, matrix(row), part == 0);
        casting = List.of();
        if (++part >= parts) {
            drawing = null;
            ready = true;
        }
    }

    private static Matrix4f matrix(float[] row) {
        boolean zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        float deep = zeroToOne ? 1.0f : 2.0f, shift = zeroToOne ? 0.0f : 1.0f;
        return new Matrix4f(row[0] * 2.0f, row[4] * 2.0f, row[8] * deep, 0.0f,
                row[1] * 2.0f, row[5] * 2.0f, row[9] * deep, 0.0f,
                row[2] * 2.0f, row[6] * 2.0f, row[10] * deep, 0.0f,
                row[3] * 2.0f - 1.0f, row[7] * 2.0f - 1.0f, row[11] * deep - shift, 1.0f);
    }

    // every section in the light's way to the map, save those that lie wholly under the ground
    private static void gather(ClientLevel level) {
        CASTERS.clear();
        var area = Minecraft.getInstance().levelRenderer.viewArea();
        if (area == null) return;
        long now = System.nanoTime();
        if (now - lowestAt > 5_000_000_000L) {
            LOWEST.clear();
            lowestAt = now;
        }
        var map = drawing;
        float side = map.half + ROUND, far = map.half + ABOVE + ROUND;
        // the middle of the map in the world
        double x = map.right[0] * map.middleRight + map.up[0] * map.middleUp + map.light[0] * map.middleLight;
        double y = map.right[1] * map.middleRight + map.up[1] * map.middleUp + map.light[1] * map.middleLight;
        double z = map.right[2] * map.middleRight + map.up[2] * map.middleUp + map.light[2] * map.middleLight;
        double wideX = Math.abs(map.right[0]) * side + Math.abs(map.up[0]) * side, wideZ = Math.abs(map.right[2]) * side + Math.abs(map.up[2]) * side;
        int lowX = floor(x - wideX + Math.min(-map.light[0] * side, map.light[0] * far)), highX = floor(x + wideX + Math.max(-map.light[0] * side, map.light[0] * far));
        int lowZ = floor(z - wideZ + Math.min(-map.light[2] * side, map.light[2] * far)), highZ = floor(z + wideZ + Math.max(-map.light[2] * side, map.light[2] * far));
        int bottom = level.getMinY() >> 4, top = level.getMaxY() >> 4;
        var place = new BlockPos.MutableBlockPos();
        for (int sectionX = lowX; sectionX <= highX; sectionX++) {
            for (int sectionZ = lowZ; sectionZ <= highZ; sectionZ++) {
                int ground = Integer.MIN_VALUE;
                for (int sectionY = top; sectionY >= bottom; sectionY--) {
                    double fromX = sectionX * 16 + 8 - x, fromY = sectionY * 16 + 8 - y, fromZ = sectionZ * 16 + 8 - z;
                    if (Math.abs(dot(map.right, fromX, fromY, fromZ)) > side || Math.abs(dot(map.up, fromX, fromY, fromZ)) > side) continue;
                    double toward = dot(map.light, fromX, fromY, fromZ);
                    if (toward < -side || toward > far) continue;
                    if (ground == Integer.MIN_VALUE) ground = around(level, sectionX, sectionZ);
                    if (sectionY * 16 + 24 < ground) break;
                    var section = area.getRenderSectionAt(place.set(sectionX * 16, sectionY * 16, sectionZ * 16));
                    if (section != null) CASTERS.add(section);
                }
            }
        }
    }

    // the lowest open ground of a chunk and the eight about it
    private static int around(ClientLevel level, int chunkX, int chunkZ) {
        int lowest = Integer.MAX_VALUE;
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) lowest = Math.min(lowest, lowest(level, x, z));
        }
        return lowest;
    }

    private static int lowest(ClientLevel level, int chunkX, int chunkZ) {
        long key = (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
        if (LOWEST.containsKey(key)) return LOWEST.get(key);
        var chunk = level.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        int lowest = Integer.MAX_VALUE;
        for (int x = 0; x < 16 && chunk != null; x++) {
            for (int z = 0; z < 16; z++) lowest = Math.min(lowest, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
        }
        if (chunk != null) LOWEST.put(key, lowest);
        return lowest;
    }

    // how far off the land still takes the shadows of this frame
    public static float reach() { return reached; }

    // tells the shaders of this frame where the map lies; a map finished in the last frame is taken up here, so all of the frame reads the same one
    public static void write(Std140Builder block, Vec3 camera) {
        if (world != null && Minecraft.getInstance().level == null) release();
        if (ready) {
            ready = false;
            front = 1 - front;
            MAPS[front].drawn = true;
        }
        var map = MAPS[front];
        float[] row = new float[12];
        boolean on = map.drawn && camera != null && amount > 0.0f;
        if (on) map.rows(camera, row);
        for (int at = 0; at < 12; at += 4) block.putVec4(row[at], row[at + 1], row[at + 2], row[at + 3]);
        block.putVec4((float) map.light[0], (float) map.light[1], (float) map.light[2], on ? shown() : 0.0f);
        float texel = 2.0f * map.half / size;
        // the sky light left in the shade, the map's width in texels, how much depth a texel of slope makes, the reach, below zero under the moon
        block.putVec4(skyInShade(), size, on ? texel / map.depth() : 0.0f, map.moon ? -map.reach : map.reach);
        bodiesDue = on;
        reached = on ? map.reach + 2.0f : 0.0f;
        if (on) {
            // the edges found last are places in another map, so all of this one counts until they are found anew
            if (bodiesOf != map || bodiesTurn != map.turn) {
                BODY_EDGES[0] = BODY_EDGES[1] = 0.0f;
                BODY_EDGES[2] = BODY_EDGES[3] = 1.0f;
            }
            bodiesOf = map;
            bodiesTurn = map.turn;
            placeBodies(map, row);
        }
        // how much depth a texel makes on a face, for a side measured by the rows as they are
        float wide = 2.0f * map.half;
        block.putVec4(bodyRight - 0.5f / bodyScale, bodyUp - 0.5f / bodyScale, bodyScale, on ? wide * wide / (size * map.depth()) : 0.0f);
        block.putVec4(BODY_EDGES[0], BODY_EDGES[1], BODY_EDGES[2], BODY_EDGES[3]);
    }

    // keeps the map of moving things about the camera, in whole texels of its own
    private static void placeBodies(Map map, float[] row) {
        bodyScale = map.half / BodyShadows.REACH;
        float texel = 1.0f / (bodyScale * BODY_SIZE);
        bodyRight = Math.round(row[3] / texel) * texel;
        bodyUp = Math.round(row[7] / texel) * texel;
    }

    // finds the part of the map that the given corners take, and a little about it for the soft edge and the next step
    static void edges(ByteBuffer corners, Vec3 camera) {
        BODY_EDGES[0] = BODY_EDGES[1] = 1.0f;
        BODY_EDGES[2] = BODY_EDGES[3] = 0.0f;
        if (corners == null) return;
        float[] row = new float[12];
        MAPS[front].rows(camera, row);
        for (int at = corners.position(); at + 12 <= corners.limit(); at += 12) {
            float x = corners.getFloat(at), y = corners.getFloat(at + 4), z = corners.getFloat(at + 8);
            for (int side = 0; side < 2; side++) {
                float place = row[side * 4] * x + row[side * 4 + 1] * y + row[side * 4 + 2] * z + row[side * 4 + 3];
                BODY_EDGES[side] = Math.min(BODY_EDGES[side], place);
                BODY_EDGES[side + 2] = Math.max(BODY_EDGES[side + 2], place);
            }
        }
        float about = 0.25f / MAPS[front].half;
        BODY_EDGES[0] -= about;
        BODY_EDGES[1] -= about;
        BODY_EDGES[2] += about;
        BODY_EDGES[3] += about;
    }

    static Matrix4f bodyLight(Vec3 camera) {
        float[] row = new float[12];
        MAPS[front].rows(camera, row);
        for (int each = 0; each < 4; each++) {
            row[each] *= bodyScale;
            row[4 + each] *= bodyScale;
        }
        row[3] += 0.5f - bodyRight * bodyScale;
        row[7] += 0.5f - bodyUp * bodyScale;
        return matrix(row);
    }

    private static float moonlight(int phase) { return 0.4f + 0.15f * Math.abs(4 - phase); }

    private static float smooth(float low, float high, float value) {
        float share = Math.clamp((value - low) / (high - low), 0.0f, 1.0f);
        return share * share * (3.0f - 2.0f * share);
    }

    private static int floor(double block) { return Mth.floor(block) >> 4; }

    private static double along(double[] axis, Vec3 point) { return dot(axis, point.x, point.y, point.z); }

    private static double dot(double[] axis, double x, double y, double z) { return axis[0] * x + axis[1] * y + axis[2] * z; }

    private static void row(float[] into, int at, double[] axis, double scale, double shift) {
        for (int each = 0; each < 3; each++) into[at + each] = (float) (axis[each] * scale);
        into[at + 3] = (float) shift;
    }

    private static void set(double[] axis, double x, double y, double z) {
        axis[0] = x;
        axis[1] = y;
        axis[2] = z;
    }
}
