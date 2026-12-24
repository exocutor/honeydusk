package honeydusk.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.Gems;
import honeydusk.visuals.Shards;
import honeydusk.visuals.SkinLayers;

// what was read from the pictures of a pack goes with the pack
@Mixin(EntityRenderDispatcher.class)
abstract class LooksReloadMixin {
    @Inject(require = 1, method = "onResourceManagerReload", at = @At("HEAD"))
    private void honeydusk$forget(ResourceManager resources, CallbackInfo info) {
        SkinLayers.forget();
        Gems.forget();
        Shards.forget();
    }
}
