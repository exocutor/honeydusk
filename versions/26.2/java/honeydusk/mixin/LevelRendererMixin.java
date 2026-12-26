package honeydusk.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuTextureView;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.HoneyduskOptions;
import honeydusk.render.DrawGroups;
import honeydusk.render.LandSight;
import honeydusk.render.SectionCulling;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;

    // the game goes through its own method, other mods hang onto the end of it
    @Inject(method = "prepareChunkRenders", at = @At("HEAD"))
    private void honeydusk$batches(Matrix4fc modelView, CallbackInfoReturnable<ChunkSectionsToRender> result) {
        if (LandSight.on()) return;
        DrawGroups.make(!HoneyduskOptions.terrainBatching() || sectionRenderDispatcher == null ? null
                : DrawGroups.sections(sectionRenderDispatcher, visibleSections, modelView, Minecraft.getInstance().getTextureManager()));
    }

    @Redirect(method = "prepareChunkRenders", at = @At(value = "NEW", target = "net/minecraft/client/renderer/chunk/ChunkSectionsToRender"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private ChunkSectionsToRender honeydusk$made(GpuTextureView atlas, EnumMap groups, int longest, GpuBufferSlice[] sections) {
        return DrawGroups.made() ? DrawGroups.take() : new ChunkSectionsToRender(atlas, groups, longest, sections);
    }

    // with the batches switched off the game builds its own list, from the sections that are not hidden
    @ModifyVariable(method = "prepareChunkRenders", ordinal = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;listIterator(I)Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"))
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> honeydusk$shown(ObjectListIterator<SectionRenderDispatcher.RenderSection> all) {
        return DrawGroups.made() ? ObjectLists.<SectionRenderDispatcher.RenderSection>emptyList().listIterator() : SectionCulling.shown(visibleSections);
    }
}
