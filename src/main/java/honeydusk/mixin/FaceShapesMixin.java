package honeydusk.mixin;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import honeydusk.render.FaceShapes;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionBufferBuilder.class)
abstract class FaceShapesMixin {
    @Shadow @Final @Mutable private Object2IntMap<BakedQuad> bakedQuadCache;

    @Inject(require = 1, method = "<init>", at = @At("RETURN"))
    private void honeydusk$shapes(ByteBufferBuilder buffer, PrimitiveTopology topology, ChunkSectionLayer layer, CallbackInfo info) {
        int none = bakedQuadCache.defaultReturnValue();
        bakedQuadCache = new FaceShapes();
        bakedQuadCache.defaultReturnValue(none);
    }
}
