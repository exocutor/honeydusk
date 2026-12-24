package honeydusk.mixin;

import honeydusk.render.HeadSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntity.class)
abstract class HeadKeptMixin implements HeadSlot.Kept {
    @Unique private int honeydusk$headTick;
    @Unique private boolean honeydusk$dragonHead;

    @Override public int honeydusk$headTick() { return honeydusk$headTick; }

    @Override public boolean honeydusk$dragonHead() { return honeydusk$dragonHead; }

    @Override public void honeydusk$head(int tick, boolean dragon) {
        honeydusk$headTick = tick;
        honeydusk$dragonHead = dragon;
    }
}
