package honeydusk.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import honeydusk.render.SunMap;

@Mixin(ChunkSectionsToRender.class)
abstract class TerrainSunMixin {
    @ModifyVariable(method = "renderLayers", at = @At("HEAD"), argsOnly = true)
    private RenderPass honeydusk$sunMap(RenderPass pass) {
        SunMap.bind(pass);
        return pass;
    }
}
