package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.Slabs;

@Mixin(RenderSectionRegion.class)
abstract class RegionTakenMixin implements Slabs.Taken {
    @Unique private int honeydusk$taken;

    @Inject(require = 1, method = "<init>*", at = @At("RETURN"))
    private void honeydusk$copied(CallbackInfo info) { honeydusk$taken = Slabs.now(); }

    @Override public int honeydusk$taken() { return honeydusk$taken; }
}
