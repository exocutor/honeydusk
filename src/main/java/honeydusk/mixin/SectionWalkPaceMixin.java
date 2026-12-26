package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// from each section that is ready the walk goes on to those behind it. Where much land comes in at once it stops in time and goes on
// in the next frame, in the same order
@Mixin(SectionOcclusionGraph.class)
abstract class SectionWalkPaceMixin {
    // the land is found from section to section, so a walk that is cut short often makes all of it come later. Few reach this
    @Unique private static final long honeydusk$LONGEST_NANOS = 8_000_000L;
    @Unique private Queue<Object> honeydusk$rest;
    // tells the graphs apart, each has a queue of its own
    @Unique private BlockingQueue<?> honeydusk$graph;
    @Unique private long honeydusk$until;

    @Inject(require = 1, method = "waitAndReset", at = @At("HEAD"))
    private void honeydusk$forget(ViewArea area, CallbackInfo info) {
        honeydusk$rest = null;
        honeydusk$graph = null;
    }

    @Redirect(require = 1, method = "runPartialUpdate", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/BlockingQueue;isEmpty()Z", ordinal = 0))
    private boolean honeydusk$nothing(BlockingQueue<?> ready) {
        // a graph walked anew from the camera has found what the one before was still looking for
        if (honeydusk$graph != ready) honeydusk$rest = null;
        honeydusk$graph = ready;
        honeydusk$until = 0L;
        return honeydusk$rest == null && ready.isEmpty();
    }

    @Redirect(require = 1, method = "runUpdates", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"))
    private boolean honeydusk$walked(Queue<Object> queue) {
        // the walk from the camera runs on a worker and has all the time it needs
        if (!RenderSystem.isOnRenderThread()) return queue.isEmpty();
        long now = Util.getNanos();
        if (honeydusk$until == 0L) {
            honeydusk$until = now + honeydusk$LONGEST_NANOS;
            if (honeydusk$rest != null) {
                honeydusk$rest.addAll(queue);
                queue.clear();
                queue.addAll(honeydusk$rest);
                honeydusk$rest = null;
            }
        }
        if (queue.isEmpty()) return true;
        if (now < honeydusk$until) return false;
        honeydusk$rest = queue;
        return true;
    }
}
