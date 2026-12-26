package honeydusk.mixin;

import honeydusk.burden.Shares;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(StagedVertexBuffer.Draw.class)
abstract class BurdenDrawMixin implements Shares.Holder {
    @Unique private Shares honeydusk$shares;

    @Override public Shares honeydusk$shares() { return honeydusk$shares; }

    @Override public void honeydusk$shares(Shares shares) { honeydusk$shares = shares; }
}
