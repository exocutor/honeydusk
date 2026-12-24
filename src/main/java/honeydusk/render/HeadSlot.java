package honeydusk.render;

import honeydusk.HoneyduskOptions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// the game looks at every creature's helmet every frame, only to widen the box of one wearing a dragon head;
// the answer is kept for the tick and the helmet looked at again on the next one
public final class HeadSlot {
    public interface Kept {
        int honeydusk$headTick();

        boolean honeydusk$dragonHead();

        void honeydusk$head(int tick, boolean dragon);
    }

    private HeadSlot() {}

    public static ItemStack forCulling(LivingEntity entity, EquipmentSlot slot) {
        if (slot != EquipmentSlot.HEAD || !HoneyduskOptions.terrainBatching()) return entity.getItemBySlot(slot);
        var kept = (Kept) entity;
        if (kept.honeydusk$headTick() != entity.tickCount + 1) {
            var helmet = entity.getItemBySlot(slot);
            kept.honeydusk$head(entity.tickCount + 1, helmet.is(Items.DRAGON_HEAD));
            return helmet;
        }
        return kept.honeydusk$dragonHead() ? entity.getItemBySlot(slot) : ItemStack.EMPTY;
    }
}
