package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class CameraMotion {
    // the most the view leans, and the most it dips on landing, in radians
    private static final float MOST_LEAN = (float) Math.toRadians(1.6), MOST_DIP = (float) Math.toRadians(3.5);
    // how fast the dip swings through, it is deepest after 1 / SWING ticks
    private static final float SWING = 0.35f;
    private static float lean, prevLean, dip, prevDip, sink, prevSink;
    private static float lastYaw;
    private static double lastFall;
    private static boolean wasOnGround = true;

    private CameraMotion() {}

    public static void tick(Minecraft game) {
        prevLean = lean;
        prevDip = dip;
        prevSink = sink;
        dip = swung(prevDip, prevSink, 1.0f);
        sink = (prevSink - SWING * (prevSink + SWING * prevDip)) * (float) Math.exp(-SWING);
        var viewer = game.getCameraEntity();
        if (viewer == null || game.level == null || !HoneyduskOptions.cameraMotion() || !game.options.getCameraType().isFirstPerson()
                || viewer.isSpectator() || viewer.isPassenger()) {
            lean *= 0.6f;
            if (viewer != null) {
                lastYaw = viewer.getYRot();
                wasOnGround = viewer.onGround();
                lastFall = 0.0;
            }
            return;
        }
        float yaw = viewer.getYRot();
        double stepX = viewer.getX() - viewer.xo, stepZ = viewer.getZ() - viewer.zo;
        // how fast the body moves to its own right, in blocks a tick
        double radians = Math.toRadians(yaw);
        double sideways = -stepX * Math.cos(radians) - stepZ * Math.sin(radians);
        float turned = Mth.wrapDegrees(yaw - lastYaw);
        lastYaw = yaw;
        float wanted = Math.clamp((float) (sideways * 0.09) + turned * 0.0012f, -MOST_LEAN, MOST_LEAN);
        lean += (wanted - lean) * 0.22f;
        boolean onGround = viewer.onGround();
        if (onGround && !wasOnGround && lastFall < -0.45) sink = Math.max(sink, Math.min(MOST_DIP, (float) (-lastFall - 0.35) * 0.09f) * SWING * (float) Math.E);
        wasOnGround = onGround;
        lastFall = viewer.getY() - viewer.yo;
    }

    public static float roll(float partialTick) { return Mth.lerp(partialTick, prevLean, lean) * HoneyduskOptions.cameraStrength(); }

    public static float dip(float partialTick) { return swung(prevDip, prevSink, partialTick) * HoneyduskOptions.cameraStrength(); }

    // a spring that settles without swinging back
    private static float swung(float at, float speed, float ticks) { return (at + (speed + SWING * at) * ticks) * (float) Math.exp(-SWING * ticks); }
}