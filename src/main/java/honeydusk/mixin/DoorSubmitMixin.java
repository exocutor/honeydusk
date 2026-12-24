package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.Doors;

// swinging doors are handed to the game beside the chests and signs
@Mixin(LevelRenderer.class)
abstract class DoorSubmitMixin {
    @Inject(method = "submitBlockEntities", require = 0, at = @At("TAIL"))
    private void honeydusk$doors(PoseStack pose, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo info) {
        Doors.submit(pose, collector, state.cameraRenderState.pos);
    }
}
