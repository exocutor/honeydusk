package honeydusk.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class FrameCamera {
    static final Matrix4f projection = new Matrix4f();
    // the camera's rotation alone
    static final Matrix4f view = new Matrix4f();
    static final float[] fogColor = new float[3];
    // where the fog starts and where it closes in, in blocks, 0 when it is not known
    static float fogStart, fogEnd;
    public static FogType medium = FogType.NONE;
    static Vec3 pos = Vec3.ZERO;

    private FrameCamera() {}

    static boolean read(Minecraft game) {
        var camera = game.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (camera == null || camera.projectionMatrix == null || camera.viewRotationMatrix == null) return false;
        projection.set(camera.projectionMatrix);
        view.set(camera.viewRotationMatrix);
        float air = camera.fogData == null ? 0.0f : camera.fogData.environmentalEnd, edge = camera.fogData == null ? 0.0f : camera.fogData.renderDistanceEnd;
        boolean airNearer = air > 1.0f && (edge <= 1.0f || air < edge);
        fogEnd = airNearer ? air : edge;
        fogStart = camera.fogData == null ? 0.0f : airNearer ? camera.fogData.environmentalStart : camera.fogData.renderDistanceStart;
        if (camera.fogData != null && camera.fogData.color != null) {
            fogColor[0] = camera.fogData.color.x();
            fogColor[1] = camera.fogData.color.y();
            fogColor[2] = camera.fogData.color.z();
        }
        medium = camera.fogType;
        pos = camera.pos;
        return true;
    }
}