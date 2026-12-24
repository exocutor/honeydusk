package honeydusk.mixin;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// making a buffer for the land holds a frame up for as long as the buffer is large, so few are made and an emptied one waits for the land that comes next
@Mixin(UberGpuBuffer.class)
abstract class LandBuffersMixin {
    // what a layer takes at a time once its first buffer is full
    @Unique private static final long honeydusk$STEP = 32L << 20;
    @Unique private static final long honeydusk$KEPT_NANOS = 30_000_000_000L;

    @Shadow @Final private List<Pair<TlsfAllocator, UberGpuBuffer.UberGpuBufferHeap>> nodes;
    // the mesh a place was last looked for, and since when there has been a buffer to spare
    @Unique private long honeydusk$asked, honeydusk$spareSince;

    @ModifyArg(method = "uploadStagedAllocations", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/TlsfAllocator;allocate(JI)Lcom/mojang/blaze3d/vertex/TlsfAllocator$Allocation;"), index = 0)
    private long honeydusk$ask(long size) { return honeydusk$asked = size; }

    @ModifyArg(method = "uploadStagedAllocations", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/UberGpuBuffer$UberGpuBufferHeap;<init>("
            + "JLcom/mojang/renderpearl/api/device/GpuDevice;ILjava/lang/String;)V"), index = 0)
    private long honeydusk$size(long whole) { return Math.min(whole, Math.max(honeydusk$STEP, honeydusk$asked * 2L)); }

    @Inject(method = "uploadStagedAllocations", at = @At("HEAD"))
    private void honeydusk$look(CallbackInfoReturnable<Boolean> result) {
        boolean spare = false;
        for (int each = 0; each < nodes.size() && nodes.size() > 1 && !spare; each++) spare = nodes.get(each).getFirst().isCompletelyFree();
        if (!spare) honeydusk$spareSince = 0L;
        else if (honeydusk$spareSince == 0L) honeydusk$spareSince = System.nanoTime();
    }

    @Redirect(method = "uploadStagedAllocations", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/TlsfAllocator;isCompletelyFree()Z"))
    private boolean honeydusk$spent(TlsfAllocator heap) {
        if (honeydusk$spareSince == 0L || System.nanoTime() - honeydusk$spareSince < honeydusk$KEPT_NANOS || !heap.isCompletelyFree()) return false;
        honeydusk$spareSince = 0L;
        return true;
    }
}
