package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.renderer.chunk.SectionMesh;
import honeydusk.render.TerrainBatches;
import honeydusk.visuals.SunShadows;
import honeydusk.render.SeenSections;
import honeydusk.render.SkySight;

@Mixin(SectionRenderDispatcher.RenderSection.class)
abstract class RenderSectionMarkMixin implements SeenSections.Mark {
    @Unique private int honeydusk$listing;

    @Override public int honeydusk$listing() { return honeydusk$listing; }

    @Override public void honeydusk$listing(int listing) { honeydusk$listing = listing; }

    @Inject(require = 1, method = "setSectionMesh", at = @At("RETURN"))
    private void honeydusk$meshSet(SectionMesh mesh, CallbackInfoReturnable<SectionMesh> info) {
        TerrainBatches.meshChanged();
        SkySight.changed();
        SunShadows.meshChanged(((SectionRenderDispatcher.RenderSection) (Object) this).getRenderOrigin());
    }

    @Inject(require = 1, method = "reset", at = @At("RETURN"))
    private void honeydusk$meshDropped(CallbackInfo info) { TerrainBatches.meshChanged(); }

    @Inject(require = 1, method = "addSectionBuffersToUberBuffer", at = @At("HEAD"))
    private void honeydusk$setDown(CallbackInfoReturnable<Boolean> info) { TerrainBatches.bufferWritten(); }

    @Inject(require = 1, method = "vertexBufferUploadCallback", at = @At("HEAD"))
    private void honeydusk$verticesWritten(CallbackInfo info) { TerrainBatches.bufferWritten(); }

    @Inject(require = 1, method = "indexBufferUploadCallback", at = @At("HEAD"))
    private void honeydusk$indicesWritten(CallbackInfo info) { TerrainBatches.bufferWritten(); }
}