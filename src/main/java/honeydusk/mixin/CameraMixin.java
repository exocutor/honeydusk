package honeydusk.mixin;

import honeydusk.visuals.CameraMotion;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;

    @Inject(method = "update", at = @At("TAIL"))
    private void honeydusk$motion(CallbackInfo info) {
        if (honeydusk.photo.PhotoMode.on()) return;
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float roll = CameraMotion.roll(partialTick), dip = CameraMotion.dip(partialTick);
        if (Math.abs(roll) < 1.0e-4f && dip < 1.0e-4f) return;
        rotation.rotateX(-dip).rotateZ(roll);
        forwards.set(0.0f, 0.0f, -1.0f).rotate(rotation);
        up.set(0.0f, 1.0f, 0.0f).rotate(rotation);
        left.set(-1.0f, 0.0f, 0.0f).rotate(rotation);
    }
}