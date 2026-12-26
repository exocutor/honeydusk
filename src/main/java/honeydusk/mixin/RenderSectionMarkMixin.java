package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.renderer.chunk.SectionMesh;
import honeydusk.render.Cover;
import honeydusk.render.Listing;
import honeydusk.render.TerrainBatches;
import honeydusk.visuals.SunShadows;
import honeydusk.render.SeenSections;
import honeydusk.render.SkySight;

@Mixin(SectionRenderDispatcher.RenderSection.class)
abstract class RenderSectionMarkMixin implements SeenSections.Mark, Cover.Mark, Listing.Section {
    @Unique private int honeydusk$listing, honeydusk$shown, honeydusk$looked, honeydusk$changed, honeydusk$walked, honeydusk$sound;
    @Unique private volatile int honeydusk$meshed;
    @Unique private volatile boolean honeydusk$opens;

    @Shadow public abstract SectionMesh getSectionMesh();

    @Override public int honeydusk$listing() { return honeydusk$listing; }

    @Override public void honeydusk$listing(int listing) { honeydusk$listing = listing; }

    @Override public int honeydusk$shown() { return honeydusk$shown; }

    @Override public void honeydusk$shown(int picture) { honeydusk$shown = picture; }

    @Override public int honeydusk$looked() { return honeydusk$looked; }

    @Override public void honeydusk$looked(int pass) { honeydusk$looked = pass; }

    @Override public int honeydusk$changed() { return honeydusk$changed; }

    @Override public void honeydusk$changed(int change) { honeydusk$changed = change; }

    @Override public int honeydusk$meshed() { return honeydusk$meshed; }

    @Override public boolean honeydusk$opens() { return honeydusk$opens; }

    @Override public int honeydusk$walked() { return honeydusk$walked; }

    @Override public void honeydusk$walked(int walk) { honeydusk$walked = walk; }

    @Override public int honeydusk$sound() { return honeydusk$sound; }

    @Override public void honeydusk$sound(int walk) { honeydusk$sound = walk; }

    // told before the mesh is there and after it, a pass may lie between the two
    @Inject(require = 1, method = "setSectionMesh", at = @At("HEAD"))
    private void honeydusk$meshComes(SectionMesh mesh, CallbackInfoReturnable<SectionMesh> info) {
        honeydusk$meshed = Cover.pass();
        honeydusk$opens = Listing.opens(getSectionMesh(), mesh);
    }

    @Inject(require = 1, method = "setSectionMesh", at = @At("RETURN"))
    private void honeydusk$meshSet(SectionMesh mesh, CallbackInfoReturnable<SectionMesh> info) {
        honeydusk$meshed = Cover.pass();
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