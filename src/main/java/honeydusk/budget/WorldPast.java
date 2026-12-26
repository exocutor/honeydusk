package honeydusk.budget;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Draw;
import honeydusk.visuals.Gusts;
import honeydusk.visuals.PostShaders;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

// where the camera and all that moves by itself stood in the last frame, so that what was gathered then can be found again
final class WorldPast {
    static final String BLOCK = "HoneyduskPast";
    private static final int BODIES = 24;
    static final int SLOTS = 20 + BODIES * 3;
    // creatures farther away than this are small enough to be gathered anew
    private static final double REACH = 64.0;
    // a camera that was put somewhere else finds nothing of what it saw before
    private static final double JUMP = 8.0;

    // a moving body: its middle from the camera, half its size, its way since the last frame and its turn
    private record Body(double x, double y, double z, double wide, double high, double dx, double dy, double dz, float turn) {
        double size() { return (wide * wide + high * high) / Math.max(0.5, x * x + y * y + z * z); }
    }

    private static final Matrix4d before = new Matrix4d(), now = new Matrix4d();
    private static final Matrix4f back = new Matrix4f(), place = new Matrix4f(), then = new Matrix4f();
    private static Vec3 stood = Vec3.ZERO;
    // the wind, how far its gusts have run and the time of day, now and in the last frame
    private static float[] air = new float[5], blew = air;
    private static float time, was;
    private static boolean known;
    private static int step;
    private static float shiftX, shiftY, lastX, lastY;
    private static Int2ObjectOpenHashMap<double[]> places = new Int2ObjectOpenHashMap<>(), seen = new Int2ObjectOpenHashMap<>();
    static GpuBuffer buffer;
    private static ByteBuffer data;

    private WorldPast() {}

    static void forget() { known = false; }

    // the projection the world is drawn with: every frame looks between other pixels of the last one
    static Matrix4f shifted(Matrix4f projection, int width, int height, float share) {
        now.set(projection);
        lastX = shiftX;
        lastY = shiftY;
        step = (step + 1) % Math.max(8, (int) Math.ceil(8.0f / (share * share)));
        shiftX = part(step + 1, 2) - 0.5f;
        shiftY = part(step + 1, 3) - 0.5f;
        return new Matrix4f().translation(2.0f * shiftX / width, 2.0f * shiftY / height, 0.0f).mul(projection);
    }

    // the digits of a number in the given base, read backwards behind the point
    private static float part(int number, int base) {
        float sum = 0.0f, digit = 1.0f;
        for (int left = number; left > 0; left /= base) {
            digit /= base;
            sum += digit * (left % base);
        }
        return sum;
    }

    static void write(RenderTarget main, RenderTarget small) {
        if (buffer == null) {
            data = ByteBuffer.allocateDirect(SLOTS * 16).order(ByteOrder.nativeOrder());
            buffer = Draw.buffer("Honeydusk past", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SLOTS * 16);
        }
        var game = Minecraft.getInstance();
        var camera = game.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        var pos = camera.pos;
        now.mul(new Matrix4d((Matrix4fc) camera.viewRotationMatrix));
        if (pos.distanceToSqr(stood) > JUMP * JUMP) known = false;
        var away = new Matrix4d(now).invert();
        var moved = new Matrix4d(before).translate(pos.x - stood.x, pos.y - stood.y, pos.z - stood.z);
        place.set(away);
        then.set(moved);
        back.set(moved.mul(away));
        var bodies = bodies(game, pos);
        data.clear();
        var block = Std140Builder.intoBuffer(data);
        for (var matrix : List.of(back, place, then)) block.putMat4f(matrix);
        block.putVec4(shiftX, shiftY, lastX, lastY);
        block.putVec4(small.width / (float) main.width, small.height / (float) main.height, 1.0f / small.width, 1.0f / small.height);
        // one over the distance runs evenly over a flat surface, so it can be compared and guessed on
        boolean half = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        float over = 1.0f / camera.projectionMatrix.m32();
        block.putVec4(half ? over : 2.0f * over, (camera.projectionMatrix.m22() - (half ? 0.0f : 1.0f)) * over, half ? 1.0f : 0.0f, PostShaders.edges());
        block.putVec4(known ? 1.0f : 0.0f, bodies.size(), main.width, main.height);
        blew = known ? air : Gusts.now();
        air = Gusts.now();
        was = known ? time : time(game);
        time = time(game);
        block.putVec4(air[0], air[1], (float) Gusts.wrapped(pos.x), (float) Gusts.wrapped(pos.z));
        block.putVec4(blew[0], blew[1], HoneyduskOptions.motionWritten() ? HoneyduskOptions.windStrength() : 0.0f, (float) (pos.y - Math.floor(pos.y / 16.0) * 16.0));
        block.putVec4(air[2], air[3], air[4], time);
        block.putVec4(blew[2], blew[3], blew[4], was);
        for (int i = 0; i < BODIES; i++) {
            if (i >= bodies.size()) {
                for (int slot = 0; slot < 3; slot++) block.putVec4(0.0f, 0.0f, 0.0f, 0.0f);
                continue;
            }
            var body = bodies.get(i);
            block.putVec4((float) body.x, (float) body.y, (float) body.z, Mth.cos(body.turn));
            block.putVec4((float) body.wide, (float) body.high, (float) body.wide, Mth.sin(body.turn));
            block.putVec4((float) body.dx, (float) body.dy, (float) body.dz, 0.0f);
        }
        data.position(0).limit(SLOTS * 16);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
        before.set(now);
        stood = pos;
        known = true;
    }

    // the part of the day that has passed, as the game's shaders have it
    private static float time(Minecraft game) {
        return game.level == null ? 0.0f : ((float) (game.level.getGameTime() % 24000L) + game.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 24000.0f;
    }

    private static List<Body> bodies(Minecraft game, Vec3 camera) {
        var last = places;
        var found = new ArrayList<Body>();
        places = seen;
        seen = last;
        places.clear();
        if (game.level == null) return found;
        float part = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var ticks = game.level.tickRateManager();
        for (var entity : game.level.entitiesForRendering()) {
            float share = ticks.isEntityFrozen(entity) ? 1.0f : part;
            double x = Mth.lerp(share, entity.xOld, entity.getX()), y = Mth.lerp(share, entity.yOld, entity.getY()), z = Mth.lerp(share, entity.zOld, entity.getZ());
            double offX = x - camera.x, offY = y - camera.y, offZ = z - camera.z;
            if (offX * offX + offY * offY + offZ * offZ > REACH * REACH) continue;
            float turn = entity instanceof LivingEntity living ? Mth.rotLerp(share, living.yBodyRotO, living.yBodyRot) : Mth.rotLerp(share, entity.yRotO, entity.getYRot());
            places.put(entity.getId(), new double[] {x, y, z, turn});
            var old = last.get(entity.getId());
            if (!known || old == null) continue;
            double dx = x - old[0], dy = y - old[1], dz = z - old[2];
            float turned = Mth.wrapDegrees(turn - (float) old[3]) * Mth.DEG_TO_RAD;
            if (dx * dx + dy * dy + dz * dz < 1.0e-8 && Math.abs(turned) < 0.0005f) continue;
            double wide = entity.getBbWidth() * 0.5 + 0.45, high = entity.getBbHeight() * 0.5 + 0.35;
            found.add(new Body(offX, offY + entity.getBbHeight() * 0.5, offZ, wide, high, dx, dy, dz, turned));
        }
        if (found.size() > BODIES) {
            found.sort(Comparator.comparingDouble(Body::size).reversed());
            return found.subList(0, BODIES);
        }
        return found;
    }
}
