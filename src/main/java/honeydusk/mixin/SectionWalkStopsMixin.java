package honeydusk.mixin;

import honeydusk.render.Listing;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.client.renderer.ViewArea;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.SectionOcclusionGraph$GraphStorage")
abstract class SectionWalkStopsMixin {
    @Shadow @Final public Long2ObjectMap<?> sectionsWaitingForChunkLoads;

    @Inject(require = 1, method = "<init>", at = @At("RETURN"))
    private void honeydusk$begun(ViewArea area, CallbackInfo info) { Listing.stopping(sectionsWaitingForChunkLoads.keySet()); }
}
