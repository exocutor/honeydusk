package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderPass;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import honeydusk.render.SunMap;

@Mixin(ChunkSectionsToRender.class)
abstract class TerrainSunMixin {
    @ModifyArg(method = "renderGroup", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;bindDefaultUniforms(Lcom/mojang/blaze3d/systems/RenderPass;)V"))
    private RenderPass honeydusk$sunMap(RenderPass pass) {
        SunMap.bind(pass);
        return pass;
    }
}
