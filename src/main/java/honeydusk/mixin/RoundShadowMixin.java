package honeydusk.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.BodyShadows;

@Mixin(EntityRenderer.class)
abstract class RoundShadowMixin {
    @Inject(method = "extractShadow", at = @At("TAIL"), require = 0)
    private void honeydusk$rounded(EntityRenderState state, Minecraft game, Level level, CallbackInfo info) { BodyShadows.rounded(state); }
}
