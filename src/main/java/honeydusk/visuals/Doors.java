package honeydusk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import honeydusk.HoneyduskOptions;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// doors and trapdoors swing about their hinges instead of jumping, with a little bounce where they stop
public final class Doors {
    private static final class Swing {
        BlockPos pos;
        BlockState closed;
        // the hinge: which axis it runs along, a point on it inside the block, which way the door turns open
        int axis;
        float hingeX, hingeY, hingeZ, sign;
        boolean opening;
        // how far open it was when it last turned, 0 shut to 1 open
        float from;
        long since, returnAt, releasedAt;
        boolean released;
        // what is handed to the game to draw, one for each door as the game may draw it later in the frame
        final MovingBlockRenderState moving = new Lit();
    }

    // a turning door takes the light of the block it stands in wherever its neighbours would leave a face dark
    private static final class Lit extends MovingBlockRenderState {
        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            int own = super.getBrightness(layer, blockPos);
            return pos.equals(blockPos) ? own : Math.max(own, super.getBrightness(layer, pos));
        }
    }

    // how long a swing takes to settle at its usual speed, and how long it is still drawn while the land is built again with the door in it
    private static final float SETTLED = 0.9f, HANDED_BACK = 0.1f;
    private static final ConcurrentHashMap<Long, Swing> SWINGS = new ConcurrentHashMap<>();
    // sections to be built within the frame, as a door in them starts or stops swinging
    private static final java.util.Set<Long> URGENT = ConcurrentHashMap.newKeySet();

    private Doors() {}

    public static boolean on() { return HoneyduskOptions.doorSwing(); }

    private static boolean swings(BlockState state) {
        return (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock) && state.hasProperty(BlockStateProperties.OPEN);
    }

    // while a door swings, the land is built without it and it is drawn on its own
    public static boolean hides(BlockPos pos, BlockState state) { return hides(pos.getX(), pos.getY(), pos.getZ(), state); }

    public static boolean hides(int x, int y, int z, BlockState state) {
        if (SWINGS.isEmpty() || !swings(state)) return false;
        var swing = SWINGS.get(BlockPos.asLong(x, y, z));
        return swing != null && !swing.released;
    }

    public static boolean waitedFor(long section) { return URGENT.contains(section); }

    public static boolean urgent(long section) {
        return !URGENT.isEmpty() && URGENT.remove(section);
    }

    public static void changed(BlockPos pos, BlockState before, BlockState after) {
        if (!on() || !swings(after) || before.getBlock() != after.getBlock()) return;
        // too far off to be seen turning
        var viewer = Minecraft.getInstance().getCameraEntity();
        if (viewer == null || pos.distToCenterSqr(viewer.position()) > 64.0 * 64.0) return;
        boolean wasOpen = before.getValue(BlockStateProperties.OPEN), isOpen = after.getValue(BlockStateProperties.OPEN);
        if (wasOpen != isOpen) start(pos, after, isOpen, 0L);
    }

    // a door looked at opens and, a moment later, shuts again, without the world being changed
    public static boolean test(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        var state = level.getBlockState(pos);
        if (!swings(state)) return false;
        boolean opening = !state.getValue(BlockStateProperties.OPEN);
        long returnAt = honeydusk.Clock.nanos() + 1_200_000_000L;
        start(pos, state, opening, returnAt);
        rebuild(pos);
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            // both halves of a door turn as one
            var other = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? pos.above() : pos.below();
            var half = level.getBlockState(other);
            if (half.getBlock() == state.getBlock()) {
                start(other, half, opening, returnAt);
                rebuild(other);
            }
        }
        return true;
    }

    private static void start(BlockPos pos, BlockState state, boolean opening, long returnAt) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = honeydusk.Clock.nanos();
        long key = pos.asLong();
        var swing = SWINGS.get(key);
        if (swing == null) {
            swing = new Swing();
            swing.pos = pos.immutable();
            swing.closed = state.setValue(BlockStateProperties.OPEN, false);
            if (!hinge(swing, level, state)) return;
            swing.from = opening ? 0.0f : 1.0f;
        } else {
            swing.from = share(swing, now);
        }
        swing.opening = opening;
        swing.since = now;
        swing.returnAt = returnAt;
        swing.released = false;
        SWINGS.put(key, swing);
        URGENT.add(SectionPos.asLong(pos));
    }

    // the hinge is where the shut door and the open one overlap, and the door turns about it by a quarter
    private static boolean hinge(Swing swing, net.minecraft.world.level.Level level, BlockState state) {
        AABB shut = swing.closed.getShape(level, swing.pos).bounds(), open = state.setValue(BlockStateProperties.OPEN, true).getShape(level, swing.pos).bounds();
        AABB both = shut.intersect(open);
        double alongX = both.getXsize(), alongY = both.getYsize(), alongZ = both.getZsize();
        swing.axis = alongY >= alongX && alongY >= alongZ ? 1 : alongX >= alongZ ? 0 : 2;
        var middle = both.getCenter();
        swing.hingeX = (float) middle.x;
        swing.hingeY = (float) middle.y;
        swing.hingeZ = (float) middle.z;
        var from = shut.getCenter().subtract(middle).toVector3f();
        var to = open.getCenter().subtract(middle).toVector3f();
        float best = Float.MAX_VALUE;
        for (float sign : new float[] {1.0f, -1.0f}) {
            var turned = turn(swing.axis, sign * (float) (Math.PI / 2.0)).transform(new Vector3f(from));
            float away = turned.distance(to);
            if (away < best) {
                best = away;
                swing.sign = sign;
            }
        }
        return best < 0.25f;
    }

    private static Quaternionf turn(int axis, float angle) {
        return axis == 0 ? new Quaternionf().rotationX(angle) : axis == 1 ? new Quaternionf().rotationY(angle) : new Quaternionf().rotationZ(angle);
    }

    // how far open the door stands now: thrown open past the mark and back, or swung shut with a knock against the frame
    private static float share(Swing swing, long now) {
        float seconds = (now - swing.since) / 1.0e9f * HoneyduskOptions.doorSpeed();
        if (swing.opening) {
            double spring = Math.exp(-seconds * 8.0) * (Math.cos(seconds * 14.0) + 8.0 / 14.0 * Math.sin(seconds * 14.0));
            return 1.0f + (swing.from - 1.0f) * (float) spring;
        }
        return Math.abs(swing.from * (float) (Math.exp(-seconds * 9.0) * (Math.cos(seconds * 12.0) + 0.75 * Math.sin(seconds * 12.0))));
    }

    private static void rebuild(BlockPos pos) {
        URGENT.add(SectionPos.asLong(pos));
        var game = Minecraft.getInstance();
        game.levelExtractor.setSectionDirty(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()),
                SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public static void submit(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
        if (SWINGS.isEmpty()) URGENT.clear();
        if (SWINGS.isEmpty() || camera == null) return;
        var level = Minecraft.getInstance().level;
        if (level == null) {
            SWINGS.clear();
            return;
        }
        long now = honeydusk.Clock.nanos();
        for (var each = SWINGS.values().iterator(); each.hasNext(); ) {
            var swing = each.next();
            if (swing.returnAt != 0L && now > swing.returnAt) {
                swing.from = share(swing, now);
                swing.opening = !swing.opening;
                swing.since = now;
                swing.returnAt = 0L;
            }
            float seconds = (now - swing.since) / 1.0e9f, settled = SETTLED / HoneyduskOptions.doorSpeed();
            // the time is taken from the moment it was handed back, so a long frame never lets go of a door the land was not asked to take
            if (swing.released && (now - swing.releasedAt) / 1.0e9f > HANDED_BACK || level.getBlockState(swing.pos).getBlock() != swing.closed.getBlock()) {
                each.remove();
                continue;
            }
            if (seconds > settled && !swing.released && swing.returnAt == 0L) {
                swing.released = true;
                swing.releasedAt = now;
                rebuild(swing.pos);
            }
            float open = swing.released ? (swing.opening ? 1.0f : 0.0f) : share(swing, now);
            // the door is drawn as it will stand when it comes to rest, turned back by what it still has to go
            var moving = swing.moving;
            moving.randomSeedPos = swing.pos;
            moving.blockPos = swing.pos;
            moving.blockState = swing.opening ? swing.closed.setValue(BlockStateProperties.OPEN, true) : swing.closed;
            moving.biome = level.getBiome(swing.pos);
            moving.cardinalLighting = level.cardinalLighting();
            moving.lightEngine = level.getLightEngine();
            pose.pushPose();
            pose.translate(swing.pos.getX() - camera.x + swing.hingeX, swing.pos.getY() - camera.y + swing.hingeY, swing.pos.getZ() - camera.z + swing.hingeZ);
            float angle = swing.sign * (swing.opening ? open - 1.0f : open) * (float) (Math.PI / 2.0);
            if (swing.axis == 0) pose.rotate(Axis.XP, angle);
            else if (swing.axis == 1) pose.rotate(Axis.YP, angle);
            else pose.rotate(Axis.ZP, angle);
            pose.translate(-swing.hingeX, -swing.hingeY, -swing.hingeZ);
            collector.submitMovingBlock(pose, moving, 0);
            pose.popPose();
        }
    }
}
