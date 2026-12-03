package honeydusk.mixin;

import honeydusk.visuals.RestingItems;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
abstract class RestingItemMixin implements RestingItems.Ground {
    @Unique private int honeydusk$landedTick = -1;

    @Override public int honeydusk$landed() { return honeydusk$landedTick; }

    @Override public void honeydusk$landed(int tick) { honeydusk$landedTick = tick; }

    @Inject(require = 0, method = "tick", at = @At("TAIL"))
    private void honeydusk$ground(CallbackInfo info) { RestingItems.tick((ItemEntity) (Object) this, this); }
}
