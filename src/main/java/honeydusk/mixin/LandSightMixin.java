package honeydusk.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.LandSight;
import honeydusk.render.SunCast;

@Mixin(LevelRenderer.class)
abstract class LandSightMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow @Final private OptionsRenderState optionsRenderState;
    @Shadow @Final private LevelRenderState levelRenderState;
    @Shadow private GpuSampler chunkLayerSampler;

    @Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"), cancellable = true)
    private void honeydusk$part(Matrix4fc modelView, boolean ordered, CallbackInfoReturnable<ChunkSectionsToRender> result) {
        if (LandSight.on() && !SunCast.casting()) {
            result.setReturnValue(LandSight.prepare(modelView, ordered, sectionRenderDispatcher, visibleSections, optionsRenderState.chunkSectionFadeInTime));
        }
    }

    @Inject(method = "executeSolid", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;"
            + "renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;"
            + "Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;ZZ)V"))
    private void honeydusk$behind(ChunkSectionsToRender land, ChunkSectionsToRender.ImprovedFogTextures fog, FeatureRenderDispatcher.PreparedFrame features,
                                  RenderPass pass, boolean waterMask, CallbackInfo info) {
        var behind = LandSight.judged(land, pass);
        if (behind != null) {
            behind.renderGroup(ChunkSectionLayerGroup.OPAQUE, pass, chunkLayerSampler,
                    Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView(), fog, levelRenderState.renderWireframeTerrain, waterMask);
        }
    }
}
