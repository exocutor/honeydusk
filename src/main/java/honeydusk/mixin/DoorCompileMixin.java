package honeydusk.mixin;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.visuals.Doors;

// a section a door starts or stops swinging in is built at once, so the door never shows twice
@Mixin(LevelRenderer.class)
abstract class DoorCompileMixin {
    @Unique private static MethodHandle honeydusk$sync, honeydusk$async;

    @Redirect(method = "compileSections", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;compileAsync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;)V"))
    private void honeydusk$doorsAtOnce(SectionRenderDispatcher.RenderSection section, RenderSectionRegion region) {
        if (Doors.urgent(section.getSectionNode())) section.compileSync(region);
        else section.compileAsync(region);
    }

    // NeoForge hands over what other mods add to the section as well
    @Redirect(method = "compileSections", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;compileAsync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Ljava/util/List;)V"))
    private void honeydusk$doorsAtOnceWithMore(SectionRenderDispatcher.RenderSection section, RenderSectionRegion region, List<?> more) {
        try {
            if (honeydusk$async == null) {
                var type = MethodType.methodType(void.class, RenderSectionRegion.class, List.class);
                honeydusk$sync = MethodHandles.lookup().findVirtual(SectionRenderDispatcher.RenderSection.class, "compileSync", type);
                honeydusk$async = MethodHandles.lookup().findVirtual(SectionRenderDispatcher.RenderSection.class, "compileAsync", type);
            }
            (Doors.urgent(section.getSectionNode()) ? honeydusk$sync : honeydusk$async).invoke(section, region, more);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException(failure);
        }
    }
}
