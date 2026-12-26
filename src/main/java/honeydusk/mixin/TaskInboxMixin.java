package honeydusk.mixin;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.TaskInbox;

// each worker looks through the whole queue for the nearest section and holds it for as long. What a frame adds lies beside the queue,
// and the next worker that looks takes it in
@Mixin(SectionTaskDynamicQueue.class)
abstract class TaskInboxMixin implements TaskInbox {
    @Shadow @Final private List<Object> tasks;
    @Unique private final ConcurrentLinkedQueue<Object> honeydusk$inbox = new ConcurrentLinkedQueue<>();

    @Override public void honeydusk$hand(Object task) { honeydusk$inbox.add(task); }

    @Unique private void honeydusk$takeIn() {
        for (Object task; (task = honeydusk$inbox.poll()) != null; ) tasks.add(task);
    }

    // both hold the queue here already
    @Inject(require = 1, method = "poll", at = @At("HEAD"))
    private void honeydusk$look(CallbackInfoReturnable<Object> found) { honeydusk$takeIn(); }

    @Inject(require = 1, method = "clear", at = @At("HEAD"))
    private void honeydusk$clear(CallbackInfo info) { honeydusk$takeIn(); }

    @Inject(require = 1, method = "size", at = @At("RETURN"), cancellable = true)
    private void honeydusk$all(CallbackInfoReturnable<Integer> size) {
        int more = honeydusk$inbox.size();
        if (more > 0) size.setReturnValue(size.getReturnValueI() + more);
    }
}
