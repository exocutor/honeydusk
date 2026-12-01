package honeydusk.mixin;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.TranslucentFaces;

@Mixin(MeshData.SortState.class)
abstract class SortStateMixin implements TranslucentFaces.Sorted {
    @Unique private volatile byte[] honeydusk$facings;
    @Unique private volatile long honeydusk$origin;
    @Unique private volatile int honeydusk$leftOut;

    @Override public byte[] honeydusk$facings() { return honeydusk$facings; }

    @Override public long honeydusk$origin() { return honeydusk$origin; }

    @Override public void honeydusk$facings(byte[] facings, long origin) {
        honeydusk$origin = origin;
        honeydusk$facings = facings;
    }

    @Override public int honeydusk$leftOut() { return honeydusk$leftOut; }

    @Override public void honeydusk$leftOut(int groups) { honeydusk$leftOut = groups; }

    @Inject(method = "buildSortedIndexBuffer", at = @At("RETURN"))
    private void honeydusk$built(ByteBufferBuilder builder, VertexSorting sorting, CallbackInfoReturnable<ByteBufferBuilder.Result> result) {
        if (result.getReturnValue() != null) TranslucentFaces.leaveOut(result.getReturnValue().byteBuffer(), (MeshData.SortState) (Object) this);
    }

    @Inject(method = "writeSortedIndexBuffer", at = @At("RETURN"))
    private void honeydusk$written(ByteBuffer indices, VertexSorting sorting, CallbackInfo info) {
        TranslucentFaces.leaveOut(indices, (MeshData.SortState) (Object) this);
    }
}