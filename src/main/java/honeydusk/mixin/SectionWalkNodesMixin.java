package honeydusk.mixin;

import honeydusk.render.SkySight;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.SectionOcclusionGraph$SectionToNodeMap")
abstract class SectionWalkNodesMixin {
    @Unique private final ObjectArrayList<RenderSection> honeydusk$reached = SkySight.begin();

    @Inject(method = "put", at = @At("HEAD"))
    private void honeydusk$reach(RenderSection section, @Coerce Object node, CallbackInfo info) { honeydusk$reached.add(section); }
}
