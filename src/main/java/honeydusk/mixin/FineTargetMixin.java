package honeydusk.mixin;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import honeydusk.budget.WorldScale;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// what is gathered over the frames is written finer than a colour
@Mixin(PostPass.class)
abstract class FineTargetMixin {
    @Unique private static final RenderPassLayout honeydusk$FINE = RenderPassLayout.simple("Honeydusk fine colour", GpuFormat.RGBA16_FLOAT);
    @Shadow @Final private Identifier outputTargetId;

    @Redirect(method = "lambda$addToFrame$1", at = @At(value = "FIELD", opcode = 178,
            target = "Lnet/minecraft/client/renderer/RenderPassLayouts;COLOR_ONLY:Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout;"))
    private RenderPassLayout honeydusk$layout() { return WorldScale.fine(outputTargetId) ? honeydusk$FINE : RenderPassLayouts.COLOR_ONLY; }
}
