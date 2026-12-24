package honeydusk.mixin;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.server.level.ChunkTaskPriorityQueue;
import net.minecraft.server.level.ThrottlingChunkTaskDispatcher;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the game's own server loads more chunks for a player at a time for as long as each is through within a tick. Land that is
// still to be made takes longer and stays near the game's own number. Where another mod has the say already, this one stands aside
@Mixin(ThrottlingChunkTaskDispatcher.class)
abstract class ChunkLoadsMixin {
    @Unique private static final int honeydusk$MOST = 32;
    @Unique private static final long honeydusk$TICK_NANOS = 50_000_000L;
    @Shadow @Final private int maxChunksInExecution;
    @Unique private final Long2LongOpenHashMap honeydusk$begun = new Long2LongOpenHashMap();
    @Unique private int honeydusk$more;

    @Inject(require = 0, method = "scheduleForExecution", at = @At("HEAD"))
    private void honeydusk$begin(ChunkTaskPriorityQueue.TasksForChunk tasks, CallbackInfo info) { honeydusk$begun.put(tasks.chunkPos(), System.nanoTime()); }

    @Inject(require = 0, method = "onRelease", at = @At("HEAD"))
    private void honeydusk$end(long chunk, CallbackInfo info) {
        long begun = honeydusk$begun.remove(chunk);
        if (begun == 0L) return;
        long took = System.nanoTime() - begun;
        if (took > honeydusk$TICK_NANOS) honeydusk$more /= 2;
        else if (maxChunksInExecution + honeydusk$more < honeydusk$MOST) honeydusk$more++;
    }

    @Redirect(require = 0, method = "popTasks", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/server/level/ThrottlingChunkTaskDispatcher;maxChunksInExecution:I"))
    private int honeydusk$atOnce(ThrottlingChunkTaskDispatcher dispatcher) { return maxChunksInExecution + honeydusk$more; }
}
