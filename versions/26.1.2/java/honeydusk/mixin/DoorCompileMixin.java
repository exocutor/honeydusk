package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandPace;
import honeydusk.visuals.Doors;

// a section a door starts or stops swinging in is built at once, so the door never shows twice.
// The blocks around the others are copied on the render thread, what a frame has no time for stays changed and comes with the next
@Mixin(LevelRenderer.class)
abstract class DoorCompileMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;
    @Unique private long honeydusk$begun, honeydusk$room;
    @Unique private boolean honeydusk$waits;

    @Inject(method = "compileSections", require = 0, at = @At("HEAD"))
    private void honeydusk$begin(CallbackInfo info) { honeydusk$begun = 0L; }

    @Redirect(method = "compileSections", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;rebuildSectionAsync(Lnet/minecraft/client/renderer/chunk/RenderRegionCache;)V"))
    private void honeydusk$doorsAtOnce(SectionRenderDispatcher.RenderSection section, RenderRegionCache cache) {
        honeydusk$waits = false;
        if (Doors.urgent(section.getSectionNode())) {
            sectionRenderDispatcher.rebuildSectionSync(section, cache);
            return;
        }
        long now = Util.getNanos();
        if (honeydusk$begun == 0L) {
            honeydusk$begun = now;
            honeydusk$room = LandPace.room();
        }
        honeydusk$waits = now - honeydusk$begun > honeydusk$room && !section.isDirtyFromPlayer();
        if (!honeydusk$waits) section.rebuildSectionAsync(cache);
    }

    @Redirect(method = "compileSections", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;setNotDirty()V", ordinal = 1))
    private void honeydusk$taken(SectionRenderDispatcher.RenderSection section) { if (!honeydusk$waits) section.setNotDirty(); }
}
