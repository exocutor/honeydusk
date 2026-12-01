package honeydusk.mixin;

import net.minecraft.client.SectionUpdateTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.SectionChanges;

@Mixin(SectionUpdateTracker.SectionDirtyState.class)
abstract class SectionDirtyStateMixin {
    @Inject(require = 1, method = "<init>", at = @At("RETURN"))
    private void honeydusk$made(CallbackInfo info) { SectionChanges.happened(); }

    @Inject(require = 1, method = "setDirty", at = @At("HEAD"))
    private void honeydusk$set(boolean fromPlayer, CallbackInfo info) { SectionChanges.happened(); }

    @Inject(require = 1, method = "setSectionNode", at = @At("HEAD"))
    private void honeydusk$moved(long sectionNode, CallbackInfo info) { SectionChanges.happened(); }
}