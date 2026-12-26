package honeydusk.visuals;

import com.mojang.blaze3d.buffers.Std140Builder;
import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

// the wind as the land shows it: gusts that travel the way it blows, and the feet that part the grass
public final class Gusts {
    private static final int FEET = 8;
    // the wind and the eye, the gusts, how strong the player wants wind, lanterns, waves and glint, then the feet, each with the place it trails behind it
    public static final int EXTRA_BYTES = 48 + FEET * 32;
    // three waves make the gusts, each a whole number of times over the blocks they repeat in, core/sway.glsl has the same ones
    private static final int SPAN = 256;
    private static final int[] BY_X = {9, -4, 13}, BY_Z = {3, 10, -8};
    private static final float[] SHARE = {1.0f, 1.0f, 0.6f}, OWN = {0.011f, -0.008f, 0.017f};
    private static final double TURN = Math.PI * 2.0 / SPAN;
    // how fast the gusts run in the lightest and in the strongest wind, in blocks a tick
    private static final float SLOW = 0.2f, FAST = 0.5f;
    // how far from the eye grass gives way to feet
    private static final double NEAR = 14.0;
    private static final double[] phase = new double[3];
    private static final Entity[] who = new Entity[FEET];
    private static final double[] footX = new double[FEET], footY = new double[FEET], footZ = new double[FEET];
    private static final double[] trailX = new double[FEET], trailY = new double[FEET], trailZ = new double[FEET];
    private static final float[] wide = new float[FEET], shown = new float[FEET];
    private static final boolean[] here = new boolean[FEET];
    private static double last = Double.NaN;
    private static float windX, windZ;

    private Gusts() {}

    // the wind and how far each wave of the gusts has run, as the land's shader has them in this frame
    public static float[] now() { return new float[] {windX, windZ, (float) phase[0], (float) phase[1], (float) phase[2]}; }

    // how hard a gust blows at a place right now, from 0 to 1
    public static float at(double x, double z) {
        double sum = 0.0;
        for (int wave = 0; wave < 3; wave++) sum += Math.sin((x * BY_X[wave] + z * BY_Z[wave]) * TURN - phase[wave]) * SHARE[wave];
        float share = Math.clamp((float) (sum - 0.1) / 1.8f, 0.0f, 1.0f);
        return share * share * (3.0f - 2.0f * share);
    }

    // who treads the grass near the viewer
    public static void tick(Minecraft game) {
        java.util.Arrays.fill(here, false);
        var viewer = game.getCameraEntity();
        if (game.level == null || viewer == null) {
            java.util.Arrays.fill(who, null);
            java.util.Arrays.fill(shown, 0.0f);
            return;
        }
        if (!HoneyduskOptions.wavingPlants()) return;
        for (int index = 0; index < Walkers.count(); index++) tread(Walkers.at(index), viewer);
        for (int slot = 0; slot < FEET; slot++) if (!here[slot] && shown[slot] <= 0.0f) who[slot] = null;
    }

    private static void tread(Entity entity, Entity viewer) {
        if (entity.isSpectator() || entity.distanceToSqr(viewer) > NEAR * NEAR) return;
        int free = -1;
        for (int slot = 0; slot < FEET; slot++) {
            if (who[slot] == entity) {
                here[slot] = true;
                return;
            }
            if (who[slot] == null) free = slot;
        }
        if (free < 0) return;
        who[free] = entity;
        here[free] = true;
        shown[free] = 0.0f;
        wide[free] = 0.45f + entity.getBbWidth() * 0.75f;
        trailX[free] = footX[free] = entity.getX();
        trailY[free] = footY[free] = entity.getY();
        trailZ[free] = footZ[free] = entity.getZ();
    }

    // moves the gusts on to this frame's moment and hands them to the land's shader
    public static void write(Std140Builder block, Vec3 camera) {
        var game = Minecraft.getInstance();
        var level = game.level;
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false), passed = 0.0f;
        if (level != null) {
            double now = level.getGameTime() + (double) partial;
            passed = Double.isNaN(last) ? 0.0f : (float) Math.clamp(now - last, 0.0, 4.0);
            last = now;
            float strength = Wind.strength(level), heading = Wind.heading(level);
            windX = Mth.cos(heading) * strength;
            windZ = Mth.sin(heading) * strength;
            float pace = SLOW + (FAST - SLOW) * strength, runX = Mth.cos(heading) * pace, runZ = Mth.sin(heading) * pace;
            for (int wave = 0; wave < 3; wave++) phase[wave] = (phase[wave] + ((runX * BY_X[wave] + runZ * BY_Z[wave]) * TURN + OWN[wave]) * passed) % (Math.PI * 2.0);
        }
        block.putVec4(windX, windZ, camera == null ? 0.0f : (float) wrapped(camera.x), camera == null ? 0.0f : (float) wrapped(camera.z));
        float follow = 1.0f - (float) Math.exp(-passed * 0.16f), reach = 0.0f;
        for (int slot = 0; slot < FEET; slot++) {
            var entity = who[slot];
            if (entity == null) continue;
            shown[slot] = Math.clamp(shown[slot] + (here[slot] && !entity.isRemoved() ? passed * 0.2f : -passed * 0.1f), 0.0f, 1.0f);
            if (here[slot]) {
                footX[slot] = Mth.lerp(partial, entity.xo, entity.getX());
                footY[slot] = Mth.lerp(partial, entity.yo, entity.getY());
                footZ[slot] = Mth.lerp(partial, entity.zo, entity.getZ());
            }
            trailX[slot] += (footX[slot] - trailX[slot]) * follow;
            trailY[slot] += (footY[slot] - trailY[slot]) * follow;
            trailZ[slot] += (footZ[slot] - trailZ[slot]) * follow;
            if (camera != null && shown[slot] > 0.0f) reach = Math.max(reach, (float) Math.sqrt(camera.distanceToSqr(footX[slot], footY[slot], footZ[slot])) + 4.0f);
        }
        block.putVec4((float) phase[0], (float) phase[1], (float) phase[2], reach * reach);
        // the game multiplies the glint by itself as it adds it, so the root makes twice the number twice the light
        boolean moves = HoneyduskOptions.visuals();
        block.putVec4(moves ? HoneyduskOptions.windStrength() : 0.0f, moves ? HoneyduskOptions.lanternStrength() : 0.0f, moves ? HoneyduskOptions.waveStrength() : 0.0f,
                HoneyduskOptions.softGlint() ? Mth.sqrt(HoneyduskOptions.glintStrength()) : 0.0f);
        for (int slot = 0; slot < FEET; slot++) {
            boolean treads = camera != null && who[slot] != null;
            float eased = treads ? shown[slot] * shown[slot] * (3.0f - 2.0f * shown[slot]) : 0.0f;
            block.putVec4(treads ? (float) (footX[slot] - camera.x) : 0.0f, treads ? (float) (footY[slot] - camera.y) : 0.0f, treads ? (float) (footZ[slot] - camera.z) : 0.0f, wide[slot]);
            block.putVec4(treads ? (float) (trailX[slot] - camera.x) : 0.0f, treads ? (float) (trailY[slot] - camera.y) : 0.0f, treads ? (float) (trailZ[slot] - camera.z) : 0.0f, eased);
        }
    }

    // how far off the land still stirs
    public static float reach() {
        if (!HoneyduskOptions.visuals() || !HoneyduskOptions.motionWritten()) return 0.0f;
        return HoneyduskOptions.windStrength() > 0.0f ? 68.0f : HoneyduskOptions.lanternStrength() > 0.0f || HoneyduskOptions.waveStrength() > 0.0f ? 44.0f : 0.0f;
    }

    public static double wrapped(double at) { return at - Math.floor(at / SPAN) * SPAN; }
}
