package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.SplittableRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.levelgen.Heightmap;

// rain that leans with the wind and comes in gusts, and what it does where it lands
public final class Rainfall {
    // asked thousands of times a tick, so it is the one without a lock
    private static final SplittableRandom RANDOM = new SplittableRandom();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static final double LIFT = 0.012;
    // a rain asked for by hand falls for this many ticks
    private static final int ASKED = 600;
    private static long asked = Long.MIN_VALUE / 2;
    // how wet the land has become: it soaks through in the rain and dries slowly after it
    private static float soaked;
    // how hard it pours, from the first fine drops to a downpour. it follows the sky slowly, both ways. below nothing where no sky was seen yet
    private static float pours = -1.0f;

    private Rainfall() {}

    public static void test(Level level) { asked = level.getGameTime(); }

    static void forget() {
        world = null;
        soaked = 0.0f;
        pours = -1.0f;
        java.util.Arrays.fill(seen, NEVER);
        java.util.Arrays.fill(frontSeen, NEVER);
        snowSeen = NEVER;
        swept = 0;
    }

    // whether the rain of this world is Honeydusk's to draw. where it is not, the game's own stays
    public static boolean falls(Level level) { return HoneyduskOptions.slantedRain() && level.canHaveWeather(); }

    static float asked(Level level) {
        double since = level.getGameTime() - asked;
        return since >= 0.0 && since < ASKED ? (float) Math.clamp(Math.min(since / 60.0, (ASKED - since) / 80.0), 0.0, 1.0) : 0.0f;
    }

    // what lies on top of a column of the land: nothing rain falls on, what it bursts on, water, leaves, soil and sand it sinks into
    private static final int DRY = 0, HARD = 1, WATER = 2, LEAVES = 3, SOFT = 4;
    // the columns around the viewer, looked up once and kept for a while, as rain asks for them hundreds of times a tick
    private static final int SPAN = 64, KEPT = 40, NEVER = Integer.MIN_VALUE / 2;
    private static final int[] columnX = new int[SPAN * SPAN], columnZ = new int[SPAN * SPAN], seen = new int[SPAN * SPAN], tops = new int[SPAN * SPAN], lights = new int[SPAN * SPAN], tones = new int[SPAN * SPAN];
    private static final float[] grounds = new float[SPAN * SPAN];
    private static final byte[] kinds = new byte[SPAN * SPAN], edges = new byte[SPAN * SPAN];
    private static final boolean[] rainy = new boolean[SPAN * SPAN];
    private static final int[] SIDE_X = {1, -1, 0, 0}, SIDE_Z = {0, 0, 1, -1};
    private static ClientLevel world;
    // the ticks counted here, for what is kept, and the time of the world, for what moves
    private static int now;
    private static double time;

    private static int column(ClientLevel level, int x, int z) {
        int at = (x & SPAN - 1) | (z & SPAN - 1) << 6;
        // they come due one after another, never all in one tick
        if (columnX[at] != x || columnZ[at] != z || now - seen[at] > KEPT + (at * 7 & 15)) look(level, x, z, at);
        return at;
    }

    private static void look(ClientLevel level, int x, int z, int at) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        // the climate of a place hardly changes, so it is asked for when the place is new, and now and then
        if (columnX[at] != x || columnZ[at] != z || tops[at] != top || seen[at] == NEVER || RANDOM.nextInt(12) == 0) {
            rainy[at] = level.getBiome(POS.set(x, top, z)).value().getPrecipitationAt(POS, level.getSeaLevel()) == Biome.Precipitation.RAIN;
        }
        columnX[at] = x;
        columnZ[at] = z;
        seen[at] = now;
        tops[at] = top;
        grounds[at] = top;
        edges[at] = 0;
        kinds[at] = DRY;
        if (!rainy[at]) return;
        int light = LightCoordsUtil.getLightCoords(level, POS.set(x, top, z)), lamp = LightCoordsUtil.block(light);
        // drops catch the light of a lamp and show it brighter than the land does
        lights[at] = lamp > 3 ? LightCoordsUtil.withBlock(light, Math.min(15, lamp + 3)) : light;
        var state = level.getBlockState(POS.set(x, top - 1, z));
        var fluid = state.getFluidState();
        if (fluid.is(FluidTags.WATER)) {
            grounds[at] = top - 1 + fluid.getHeight(level, POS);
            kinds[at] = WATER;
            return;
        }
        // what is hot turns rain to smoke, as the game itself shows
        if (!fluid.isEmpty() || state.is(Blocks.MAGMA_BLOCK) || state.is(BlockTags.CAMPFIRES)) return;
        var shape = state.getCollisionShape(level, POS);
        if (!shape.isEmpty()) grounds[at] = top - 1 + (float) shape.max(Direction.Axis.Y);
        // a block with silverfish in it takes the rain like the one it passes for
        if (state.getBlock() instanceof InfestedBlock infested) state = infested.getHostBlock().defaultBlockState();
        // what a hand digs quickly is soft, glass aside
        kinds[at] = (byte) (state.is(BlockTags.LEAVES) ? LEAVES : state.getDestroySpeed(level, POS) < 1.0f && !state.is(BlockTags.IMPERMEABLE) ? SOFT : HARD);
        tones[at] = state.getMapColor(level, POS).col;
        for (int side = 0; side < 4; side++) {
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + SIDE_X[side], z + SIDE_Z[side]) <= top - 2) edges[at] |= (byte) (1 << side);
        }
    }

    // gusts cross the land as long fronts, one behind another: how hard it rains there now, 0 to 1
    // worked out for squares of four blocks and kept for a few ticks
    private static float front(double x, double z) {
        int cellX = Mth.floor(x * 0.25), cellZ = Mth.floor(z * 0.25), at = cellX & 15 | (cellZ & 15) << 4;
        if (frontX[at] != cellX || frontZ[at] != cellZ || now - frontSeen[at] > 3) {
            frontX[at] = cellX;
            frontZ[at] = cellZ;
            frontSeen[at] = now;
            fronts[at] = swell(cellX * 4.0 + 2.0, cellZ * 4.0 + 2.0);
        }
        return fronts[at];
    }

    private static final int[] frontX = new int[256], frontZ = new int[256], frontSeen = new int[256];
    private static final float[] fronts = new float[256];

    private static float swell(double x, double z) {
        double along = x * windToX + z * windToZ, across = z * windToX - x * windToZ;
        float swell = 0.5f + 0.5f * Mth.sin(along * 0.16 - time * 0.075 + 1.5 * Mth.sin(across * 0.07 + time * 0.004) + 0.7 * Mth.sin(across * 0.21 - time * 0.011));
        return swell * swell * (3.0f - 2.0f * swell);
    }

    private static float windToX, windToZ;

    // when snow was last found falling within sight, and how many places have been looked at since the world came up
    private static int snowSeen = NEVER, swept;

    // looks over the places the game draws its own rain and snow in, a few each tick
    private static void lookForSnow(ClientLevel level, Entity viewer) {
        for (int step = 0; step < 5; step++, swept++) {
            int place = swept % 100, x = Mth.floor(viewer.getX()) + place % 10 * 3 - 13, z = Mth.floor(viewer.getZ()) + place / 10 * 3 - 13;
            if (level.getBiome(POS.set(x, Mth.floor(viewer.getEyeY()), z)).value().getPrecipitationAt(POS, level.getSeaLevel()) == Biome.Precipitation.SNOW) snowSeen = now;
        }
        swept = swept >= 200 ? swept - 100 : swept;
    }

    // whether nothing falls here but rain, all of it drawn by Honeydusk, so the game has no columns to draw
    public static boolean alone(Level level) {
        return level == world && swept >= 100 && now - snowSeen > 40 && falls(level) && !honeydusk.photo.PhotoSky.stillRain();
    }

    static void tick(ClientLevel level, Entity viewer, float rain) {
        if (!falls(level)) {
            soaked = 0.0f;
            pours = -1.0f;
            return;
        }
        world = level;
        now++;
        time = level.getGameTime();
        lookForSnow(level, viewer);
        soaked = soaked < rain ? Math.min(rain, soaked + 0.004f) : Math.max(rain, soaked - 0.0007f);
        if (soaked > 0.02f) {
            eaves(level, viewer);
            drips(level, viewer);
        }
        pours = pours < 0.0f ? rain : pours < rain ? Math.min(rain, pours + 0.007f) : Math.max(rain, pours - 0.006f);
        if (pours < 0.01f) return;
        float thunder = level.getThunderLevel(1.0f), heading = Wind.heading(level);
        windToX = Mth.cos(heading);
        windToZ = Mth.sin(heading);
        // the slant follows the wind and swings with slow gusts, the whole fall leaning together
        float gust = 0.6f + 0.2f * Mth.sin(time * 0.043) + 0.1f * Mth.sin(time * 0.117 + 1.3), blows = Wind.strength(level) * gust;
        // a rain eases off and picks up again about once a minute, a thunderstorm never does
        float pour = pours * (1.0f - (0.08f - 0.08f * thunder) * (1.0f + Mth.sin(time * 0.0052)));
        // how much of the rain comes in the fronts and not evenly
        float depth = 0.46f + 0.22f * thunder;
        float amount = HoneyduskOptions.rainAmount();
        streaks(level, viewer, pour, amount, thunder, blows, depth);
        landings(level, viewer, pour * amount, thunder, depth);
        beaten(level, viewer, pour, thunder, blows, depth);
    }

    // whether a place is passed over by a drop, given how much of the rain the fronts hold
    private static boolean spared(float depth, float gust) { return RANDOM.nextFloat() > 1.0f - depth + depth * gust; }

    private static void streaks(ClientLevel level, Entity viewer, float pour, float amount, float thunder, float blows, float depth) {
        double vx = viewer.getX(), vy = viewer.getY(), vz = viewer.getZ();
        // few drops pass close by, large, long and fast, and many fine ones farther off
        int close = (int) (pour * amount * (40.0f + 24.0f * thunder) + RANDOM.nextFloat()), middle = (int) (pour * amount * (130.0f + 60.0f * thunder) + RANDOM.nextFloat());
        for (int index = 0; index < close + middle && Decals.room(Decals.STREAK); index++) {
            boolean near = index < close;
            double away = near ? 1.6 + RANDOM.nextDouble() * 4.9 : 6.0 + RANDOM.nextDouble() * 11.0;
            float round = RANDOM.nextFloat() * Mth.TWO_PI;
            double px = vx + Mth.cos(round) * away, pz = vz + Mth.sin(round) * away, py = vy - 1.5 + RANDOM.nextDouble() * (near ? 9.5 : 14.5);
            float gust = front(px, pz);
            if (spared(depth, gust)) continue;
            int at = column(level, Mth.floor(px), Mth.floor(pz)), kind = kinds[at];
            // over a deep valley a drop ends in the air, out of sight
            double ground = Math.max(grounds[at], py - 24.0);
            if (kind == DRY || tops[at] >= py - 0.5) continue;
            float lean = blows * (0.7f + 0.8f * gust), dx = windToX * lean + (RANDOM.nextFloat() - 0.5f) * 0.05f, dz = windToZ * lean + (RANDOM.nextFloat() - 0.5f) * 0.05f;
            // a drizzle is short, fine and slow, a downpour long and fast
            float heavy = pour * (0.75f + 0.25f * RANDOM.nextFloat()), dy = -(near ? 0.75f : 0.65f) - (near ? 0.95f : 0.75f) * heavy - 0.2f * thunder;
            double ticks = (py - ground) / -dy;
            // right before the eye few of them leave a mark
            int leaves = away > 9.0 || ground > grounds[at] || away * away < RANDOM.nextFloat() * 36.0 ? 0 : (kind == WATER ? Decals.RAIN_RING : Decals.SPLASH) | (kind == LEAVES || kind == SOFT ? Decals.SINKS : 0) | (RANDOM.nextInt(3) == 0 ? Decals.JUMPS : 0);
            float length = (near ? 0.4f + 1.5f * heavy : 0.3f + 1.0f * heavy) * (0.75f + 0.5f * RANDOM.nextFloat());
            float wide = near ? 0.03f + 0.018f * heavy : (float) away * (0.0034f + 0.0016f * heavy), strong = near ? 0.75f + 0.25f * RANDOM.nextFloat() : 0.55f + 0.35f * RANDOM.nextFloat();
            // a slanted drop must have come past every roof and wall upwind
            boolean roofed = false;
            for (int step = 1; step <= ticks && !roofed; step += 2) roofed = tops[column(level, Mth.floor(px - dx * step), Mth.floor(pz - dz * step))] > ground - dy * step;
            if (roofed) continue;
            Decals.streak(near, px - dx * ticks, py, pz - dz * ticks, dx, dy, dz, ground, leaves, tones[at], length, wide, strong, lights[at]);
        }
        // beyond them the rain hangs in veils, one row behind another, paler and slower the farther off, and thick where a gust goes through
        for (int index = (int) (pour * amount * (11.0f + 7.0f * thunder) + RANDOM.nextFloat()); index > 0 && Decals.room(Decals.VEIL); index--) {
            boolean far = (index & 1) == 0;
            double away = far ? 19.0 + RANDOM.nextDouble() * 11.0 : 12.0 + RANDOM.nextDouble() * 7.0;
            float round = RANDOM.nextFloat() * Mth.TWO_PI;
            double px = vx + Mth.cos(round) * away, pz = vz + Mth.sin(round) * away, py = vy + 3.0 + RANDOM.nextDouble() * (far ? 9.0 : 7.0);
            float gust = front(px, pz);
            if (spared(depth, gust)) continue;
            int at = column(level, Mth.floor(px), Mth.floor(pz));
            if (kinds[at] == DRY || tops[at] > py - 2.0) continue;
            float lean = blows * (0.7f + 0.8f * gust), speed = (far ? 0.75f : 1.0f) * (0.7f + 0.5f * pour);
            Decals.veil(px, py, pz, windToX * lean * speed, -speed, windToZ * lean * speed, far ? 10.0f + RANDOM.nextFloat() * 5.0f : 6.0f + RANDOM.nextFloat() * 2.0f, far ? 15 : 12,
                    ((far ? 0.5f : 0.42f) + 0.16f * thunder) * (0.4f + 0.9f * gust), lights[at]);
        }
    }

    // drops landing all over the surfaces around, everywhere as thick
    private static void landings(ClientLevel level, Entity viewer, float pour, float thunder, float depth) {
        double vx = viewer.getX(), vy = viewer.getY(), vz = viewer.getZ();
        for (int index = (int) (pour * (40.0f + 26.0f * thunder) + RANDOM.nextFloat()); index > 0; index--) {
            double away = 1.2 + 12.8 * Math.sqrt(RANDOM.nextDouble());
            float round = RANDOM.nextFloat() * Mth.TWO_PI;
            double px = vx + Mth.cos(round) * away, pz = vz + Mth.sin(round) * away;
            if (spared(depth, front(px, pz))) continue;
            int at = column(level, Mth.floor(px), Mth.floor(pz)), kind = kinds[at];
            if (kind == DRY || grounds[at] > vy + 5.0 || grounds[at] < vy - 16.0) continue;
            Decals.strike(px, grounds[at], pz, kind == WATER, kind == LEAVES || kind == SOFT, tones[at], away < 9.0 && RANDOM.nextInt(4) == 0, lights[at]);
        }
        // farther out whole stretches of land and water are pocked at once, and only where a gust passes, so it is seen crossing them
        for (int index = (int) (pour * (24.0f + 14.0f * thunder) + RANDOM.nextFloat()); index > 0 && Decals.room(Decals.PATTER); index--) {
            double away = 6.0 + 23.0 * RANDOM.nextDouble();
            float round = RANDOM.nextFloat() * Mth.TWO_PI;
            double px = vx + Mth.cos(round) * away, pz = vz + Mth.sin(round) * away;
            float gust = front(px, pz);
            if (RANDOM.nextFloat() > gust) continue;
            int at = column(level, Mth.floor(px), Mth.floor(pz)), kind = kinds[at];
            float ground = grounds[at];
            if (kind == DRY || kind == LEAVES || Math.abs(ground - vy) > 16.0f || !level(level, px, pz, ground, kind == WATER)) continue;
            float strong = 0.55f + 0.45f * gust;
            if (kind == WATER) Decals.patter(px, ground + LIFT, pz, 9 + RANDOM.nextInt(3), strong, lights[at]);
            else Decals.beaten(px, ground + LIFT, pz, 9 + RANDOM.nextInt(3), tones[at], strong, lights[at]);
        }
    }

    // whether the ground is of one height, or all of it water, for a block to every side
    private static boolean level(ClientLevel level, double x, double z, float height, boolean water) {
        for (int corner = 0; corner < 4; corner++) {
            int at = column(level, Mth.floor(x + ((corner & 1) == 0 ? -0.95 : 0.95)), Mth.floor(z + ((corner & 2) == 0 ? -0.95 : 0.95)));
            if (grounds[at] != height || kinds[at] == DRY || (kinds[at] == WATER) != water) return false;
        }
        return true;
    }

    // hard rain beats a fine spray up from the ground and raises a low mist, and the wind carries both along with its fronts
    private static void beaten(ClientLevel level, Entity viewer, float pour, float thunder, float blows, float depth) {
        if (pour < 0.35f) return;
        float hard = Math.min(1.0f, (pour - 0.3f) * 1.6f);
        for (int index = (int) (hard * (6.5f + 7.0f * thunder) + RANDOM.nextFloat()); index > 0 && Decals.room(Decals.SPRAY); index--) {
            boolean mist = index % 3 == 0;
            double away = mist ? 6.0 + 20.0 * RANDOM.nextDouble() : 3.5 + 16.0 * RANDOM.nextDouble();
            float round = RANDOM.nextFloat() * Mth.TWO_PI;
            double px = viewer.getX() + Mth.cos(round) * away, pz = viewer.getZ() + Mth.sin(round) * away;
            float gust = front(px, pz);
            if (mist ? RANDOM.nextFloat() > gust : spared(depth, gust)) continue;
            int at = column(level, Mth.floor(px), Mth.floor(pz));
            // the mist belongs to the land, water stays clear
            if (kinds[at] == DRY || kinds[at] == LEAVES || mist && kinds[at] == WATER || Math.abs(grounds[at] - viewer.getY()) > 12.0) continue;
            float carried = blows * (mist ? 0.5f : 0.12f + 0.1f * gust), strong = hard * (1.0f + 0.4f * thunder), ground = grounds[at];
            float dx = windToX * carried, dz = windToZ * carried;
            int lit = lights[at], lifetime = open(level, px, pz, ground, dx, dz, mist ? 2.0 : 0.6, mist ? 34 + RANDOM.nextInt(16) : 16 + RANDOM.nextInt(12));
            if (lifetime < 10) continue;
            if (mist) Decals.haze(px, ground - 0.06, pz, dx, dz, lifetime, (0.2f + 0.3f * gust) * strong, lit);
            else Decals.spray(px, ground, pz, dx, dz, 1.0f, lifetime, (0.3f + 0.3f * gust) * strong, lit);
        }
    }

    // for how many of these ticks the wind carries something so wide over open ground, before it would pass into a house
    private static int open(ClientLevel level, double x, double z, float ground, float dx, float dz, double reach, int lifetime) {
        for (int tick = 0; tick <= lifetime; tick += 6) {
            for (int corner = 0; corner < 4; corner++) {
                int at = column(level, Mth.floor(x + dx * tick + ((corner & 1) == 0 ? -reach : reach)), Mth.floor(z + dz * tick + ((corner & 2) == 0 ? -reach : reach)));
                if (grounds[at] > ground + 2.0f && kinds[at] != LEAVES) return tick - 6;
            }
        }
        return lifetime;
    }

    // rain bursting on a creature's head and back
    static void onto(ClientLevel level, Entity entity, float rain) {
        var box = entity.getBoundingBox();
        double x = Mth.lerp(RANDOM.nextDouble(), box.minX, box.maxX), z = Mth.lerp(RANDOM.nextDouble(), box.minZ, box.maxZ);
        int at = column(level, Mth.floor(x), Mth.floor(z));
        if (kinds[at] == DRY || grounds[at] > box.maxY || RANDOM.nextFloat() > rain) return;
        Decals.plip(x, box.maxY, z, 0.7f + RANDOM.nextFloat() * 0.3f, 6, 0.9f, lights[at], false);
        if (RANDOM.nextInt(3) == 0) {
            Decals.drop(RANDOM.nextBoolean() ? box.minX : box.maxX, box.minY + entity.getBbHeight() * (0.3 + 0.4 * RANDOM.nextDouble()), z, Math.max(grounds[at], box.minY), 0.0f, 0.0f, 0.0f, 0,
                    Decals.RAIN_R, Decals.RAIN_G, Decals.RAIN_B, lights[at], true);
        }
    }

    // water runs off roofs and the rims of tree crowns in threads of drops, each always from the same place, and goes on for a while after the rain
    private static void eaves(ClientLevel level, Entity viewer) {
        int vx = Mth.floor(viewer.getX()), vz = Mth.floor(viewer.getZ()), reach = 13;
        double vy = viewer.getY();
        for (int z = vz - reach; z <= vz + reach; z++) {
            for (int x = vx - reach; x <= vx + reach; x++) {
                int at = column(level, x, z), open = edges[at];
                if (open == 0 || kinds[at] == DRY || grounds[at] > vy + 14.0 || grounds[at] < vy - 6.0) continue;
                boolean leaves = kinds[at] == LEAVES;
                for (int side = 0; side < 4; side++) {
                    if ((open & 1 << side) == 0) continue;
                    for (int spot = leaves ? 1 : 0; spot < 2; spot++) {
                        int mark = (x * 73856093 ^ z * 19349663 ^ (side * 2 + spot) * 83492791) >>> 7;
                        int period = (int) ((leaves ? 14 + (mark & 15) : 10 + (mark & 15)) / Math.max(0.12f, soaked));
                        // off a roof they come three in a row, a heavy one first
                        int beat = (now + (mark >>> 4)) % period;
                        if (beat >= (leaves ? 1 : 3) || !Decals.room(Decals.DROP)) continue;
                        double along = (((mark >>> 9) % 14) + 1.5) / 16.0, px = x + 0.5 + SIDE_X[side] * 0.54 + (SIDE_X[side] == 0 ? along - 0.5 : 0.0),
                                pz = z + 0.5 + SIDE_Z[side] * 0.54 + (SIDE_Z[side] == 0 ? along - 0.5 : 0.0), py = grounds[at] - 1.5 / 16.0;
                        int below = column(level, x + SIDE_X[side], z + SIDE_Z[side]);
                        if (grounds[below] > py - 0.5) continue;
                        int drop = Decals.drop(px, py, pz, grounds[below], SIDE_X[side] * 0.006f, 0.0f, SIDE_Z[side] * 0.006f, (leaves ? (mark >>> 14) % 3 : beat) == 0 ? 1 : 0, Decals.RAIN_R, Decals.RAIN_G, Decals.RAIN_B, lights[below], true);
                        Decals.over(drop, kinds[below] == WATER);
                    }
                }
            }
        }
    }

    private static boolean open(ClientLevel level, int x, int y, int z) {
        var state = level.getBlockState(POS.set(x, y, z));
        return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, POS).isEmpty();
    }

    // drops gather under the leaves and let go, long after the rain itself has passed
    private static void drips(ClientLevel level, Entity viewer) {
        int vx = Mth.floor(viewer.getX()), vy = Mth.floor(viewer.getY()), vz = Mth.floor(viewer.getZ());
        for (int attempt = (int) (soaked * 16.0f + RANDOM.nextFloat()); attempt > 0 && Decals.room(Decals.DROP); attempt--) {
            int x = vx + RANDOM.nextInt(19) - 9, y = vy + 1 + RANDOM.nextInt(10), z = vz + RANDOM.nextInt(19) - 9;
            if (tops[column(level, x, z)] <= y || !level.getBlockState(POS.set(x, y, z)).is(BlockTags.LEAVES) || !open(level, x, y - 1, z)) continue;
            int below = y - 2;
            while (below > y - 14 && open(level, x, below, z)) below--;
            if (below <= y - 14) continue;
            double px = x + 0.1 + RANDOM.nextDouble() * 0.8, pz = z + 0.1 + RANDOM.nextDouble() * 0.8, ground = Splashes.ground(level, px, below, pz);
            if (!Double.isNaN(ground)) Decals.drop(px, y - 0.05, pz, ground, 0.0f, 0.0f, 0.0f, RANDOM.nextInt(3) == 0 ? 1 : 0, Decals.RAIN_R, Decals.RAIN_G, Decals.RAIN_B, Decals.lightAt(px, y - 1, pz), true);
        }
    }
}
