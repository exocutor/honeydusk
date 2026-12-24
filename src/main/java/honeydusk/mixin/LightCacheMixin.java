package honeydusk.mixin;

import honeydusk.light.LightGrid;
import it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.block.BlockModelLighter$Cache")
abstract class LightCacheMixin {
    @Shadow @Final @Mutable private Long2IntLinkedOpenHashMap colorCache;
    @Shadow @Final @Mutable private Long2FloatLinkedOpenHashMap brightnessCache;

    @Inject(require = 1, method = "<init>", at = @At("RETURN"))
    private void honeydusk$grids(CallbackInfo info) {
        colorCache = new LightGrid.Coords(colorCache.defaultReturnValue());
        brightnessCache = new LightGrid.Shades();
    }
}
