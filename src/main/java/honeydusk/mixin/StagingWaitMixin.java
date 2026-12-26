package honeydusk.mixin;

import java.util.concurrent.locks.LockSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// a finished section waits asleep for room in the staging buffer, awake it would hold the lock the frame needs to make that room
@Mixin(targets = {"net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask",
        "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$ResortTransparencyTask"})
abstract class StagingWaitMixin {
    @Unique private static final long honeydusk$REST_NANOS = 100_000L;

    @Redirect(require = 1, method = "doTask", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;onSpinWait()V"))
    private void honeydusk$asleep() { LockSupport.parkNanos(honeydusk$REST_NANOS); }
}
