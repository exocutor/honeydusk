package honeydusk.light;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

public final class HeldLight {
    private HeldLight() {}

    public static int of(Item item) {
        if (item instanceof BlockItem block) return block.getBlock().defaultBlockState().getLightEmission();
        return switch (BuiltInRegistries.ITEM.getKey(item).getPath()) {
            case "lava_bucket" -> 15;
            case "blaze_rod" -> 10;
            case "fire_charge" -> 9;
            case "glowstone_dust", "blaze_powder" -> 8;
            case "glow_ink_sac", "glow_berries", "magma_cream" -> 6;
            default -> 0;
        };
    }
}
