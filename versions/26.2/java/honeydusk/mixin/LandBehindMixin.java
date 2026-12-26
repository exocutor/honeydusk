package honeydusk.mixin;

import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandDraws;

@Mixin(ChunkSectionsToRender.class)
abstract class LandBehindMixin {
    @Inject(method = "renderGroup", at = @At("RETURN"))
    private void honeydusk$behind(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo info) {
        LandDraws.judged((ChunkSectionsToRender) (Object) this, group, sampler);
    }
}
