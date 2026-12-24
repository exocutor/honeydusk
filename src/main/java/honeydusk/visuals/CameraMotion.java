package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class CameraMotion {
    // the most the view leans, and the most it dips on landing, in radians
    private static final float MOST_LEAN = (float) Math.toRadians(1.6), MOST_DIP = (float) Math.toRadians(3.5);
    private static float lean, prevLean, dip, prevDip;
    private static float lastYaw;
    private static double lastFall;
    private static boolean wasOnGround = true;

    private CameraMotion() {}

    public static void tick(Minecraft game) {
        prevLean = lean;
        prevDip = dip;
        var viewer = game.getCameraEntity();
        if (viewer == null || game.level == null || !HoneyduskOptions.cameraMotion() || !game.options.getCameraType().isFirstPerson()
                || viewer.isSpectator() || viewer.isPassenger()) {
            lean *= 0.6f;
            dip *= 0.6f;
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
        if (onGround && !wasOnGround && lastFall < -0.45) dip = Math.max(dip, Math.min(MOST_DIP, (float) (-lastFall - 0.35) * 0.09f));
        else dip *= 0.72f;
        wasOnGround = onGround;
        lastFall = viewer.getY() - viewer.yo;
    }

    public static float roll(float partialTick) { return Mth.lerp(partialTick, prevLean, lean) * HoneyduskOptions.cameraStrength(); }

    public static float dip(float partialTick) { return Mth.lerp(partialTick, prevDip, dip) * HoneyduskOptions.cameraStrength(); }
}