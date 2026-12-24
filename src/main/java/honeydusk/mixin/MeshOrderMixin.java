package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import honeydusk.render.MeshOrder;

@Mixin(CompiledSectionMesh.class)
abstract class MeshOrderMixin implements MeshOrder {
    @Unique private long honeydusk$asked = ASKED.incrementAndGet();

    @Override public long honeydusk$asked() { return honeydusk$asked; }

    @Override public void honeydusk$asked(long asked) { honeydusk$asked = asked; }
}
