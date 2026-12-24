package honeydusk.mixin;

import com.mojang.blaze3d.vertex.QuadInstance;
import honeydusk.render.Corners;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(QuadInstance.class)
abstract class QuadTintMixin implements Corners.Tinted {
    @Unique private long honeydusk$tints;

    @Override public long honeydusk$tints() { return honeydusk$tints; }

    @Override public void honeydusk$tints(long tints) { honeydusk$tints = tints; }
}
