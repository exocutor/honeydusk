package honeydusk.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityPaceReloadMixin {
    @Inject(require = 1, method = "onResourceManagerReload", at = @At("HEAD"))
    private void honeydusk$letGo(ResourceManager resources, CallbackInfo info) {
        EntityPace.letGo();
        honeydusk.visuals.SkinLayers.forget();
    }
}