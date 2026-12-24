package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.visuals.Doors;

// a section a door starts or stops swinging in is built at once, so the door never shows twice
@Mixin(LevelRenderer.class)
abstract class DoorCompileMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;

    @Redirect(method = "compileSections", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;rebuildSectionAsync(Lnet/minecraft/client/renderer/chunk/RenderRegionCache;)V"))
    private void honeydusk$doorsAtOnce(SectionRenderDispatcher.RenderSection section, RenderRegionCache cache) {
        if (Doors.urgent(section.getSectionNode())) sectionRenderDispatcher.rebuildSectionSync(section, cache);
        else section.rebuildSectionAsync(cache);
    }
}
