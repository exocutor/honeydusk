package honeydusk.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import honeydusk.burden.Shares;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BufferBuilder.class)
abstract class BurdenDrawMixin implements Shares.Holder {
    @Unique private Shares honeydusk$shares;

    @Override public Shares honeydusk$shares() { return honeydusk$shares; }

    @Override public void honeydusk$shares(Shares shares) { honeydusk$shares = shares; }
}
