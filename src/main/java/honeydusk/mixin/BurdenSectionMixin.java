package honeydusk.mixin;

import honeydusk.burden.Ground;
import honeydusk.burden.Ledger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionRenderDispatcher.RenderSection.class)
abstract class BurdenSectionMixin {
    @Shadow @Final public AtomicReference<SectionMesh> sectionMesh;
    @Shadow private volatile long sectionNode;

    @Inject(require = 0, method = {"compileAsync", "compileSync"}, at = @At("HEAD"))
    private void honeydusk$again(CallbackInfo info) { if (Ledger.on && sectionMesh.get() != CompiledSectionMesh.UNCOMPILED) Ground.changed(sectionNode); }
}
