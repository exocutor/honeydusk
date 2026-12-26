package honeydusk.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.EnumMap;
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
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.DrawGroups;
import honeydusk.render.LandDraws;
import honeydusk.render.LandSight;
import honeydusk.render.SunCast;

@Mixin(LevelRenderer.class)
abstract class LandSightMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow @Final private OptionsRenderState optionsRenderState;
    @Shadow @Final private LevelRenderState levelRenderState;
    @Shadow private GpuSampler chunkLayerSampler;

    @Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"))
    private void honeydusk$part(Matrix4fc modelView, boolean ordered, CallbackInfoReturnable<ChunkSectionsToRender> result) {
        DrawGroups.make(!LandSight.on() || SunCast.casting() ? null
                : LandDraws.prepare(modelView, ordered, sectionRenderDispatcher, visibleSections, optionsRenderState.chunkSectionFadeInTime));
    }

    @Redirect(method = "prepareChunkRendersIndirect", at = @At(value = "NEW", target = "net/minecraft/client/renderer/chunk/ChunkSectionsToRender$DrawIndirect"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private ChunkSectionsToRender.DrawIndirect honeydusk$made(GpuBufferSlice view, EnumMap groups, int longest, GpuBufferSlice sections) {
        return DrawGroups.made() ? (ChunkSectionsToRender.DrawIndirect) DrawGroups.take() : new ChunkSectionsToRender.DrawIndirect(view, groups, longest, sections);
    }

    @Inject(method = "executeSolid", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;"
            + "renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;"
            + "Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;ZZ)V"))
    private void honeydusk$behind(ChunkSectionsToRender land, ChunkSectionsToRender.ImprovedFogTextures fog, FeatureRenderDispatcher.PreparedFrame features,
                                  RenderPass pass, boolean waterMask, CallbackInfo info) {
        var behind = LandDraws.judged(land, pass);
        if (behind != null) {
            behind.renderGroup(ChunkSectionLayerGroup.OPAQUE, pass, chunkLayerSampler,
                    Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView(), fog, levelRenderState.renderWireframeTerrain, waterMask);
        }
    }
}
