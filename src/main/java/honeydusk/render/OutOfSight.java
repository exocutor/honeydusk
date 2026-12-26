package honeydusk.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import honeydusk.mixin.EntityBoxInvoker;

// creatures, dropped things and blocks with a model of their own that stand wholly behind solid land
public final class OutOfSight {
    // how far wings, horns, oars and the round shadow reach out of a box, with something long in hand, and for small things
    private static final double LIMBS = 1.25, HELD = 2.0, SMALL = 0.5;
    // a banner is a block taller than its place, a head or an open lid less
    private static final double BLOCK = 1.0;
    // the models of the game are known to stay within that, those of other mods are not
    private static final ClassValue<Boolean> KNOWN = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> renderer) { return renderer.getName().startsWith("net.minecraft."); }
    };

    private OutOfSight() {}

    public static boolean hides(Entity entity) {
        if (!Cover.ready()) return false;
        if (entity.isCurrentlyGlowing() || entity.displayFireAnimation() || SeenSections.reaches(entity)) return false;
        EntityRenderer<? super Entity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        var measured = (EntityBoxInvoker) renderer;
        if (measured == null || !measured.honeydusk$culled(entity)) return false;
        double out = SMALL;
        if (entity instanceof LivingEntity living) out = (living.getMainHandItem().isEmpty() && living.getOffhandItem().isEmpty() ? LIMBS : HELD) * Math.max(1.0f, living.getScale());
        else if (entity instanceof VehicleEntity || entity instanceof EndCrystal) out = LIMBS;
        // between two ticks it is drawn on its way from the place before
        double x = entity.xOld - entity.getX(), y = entity.yOld - entity.getY(), z = entity.zOld - entity.getZ();
        var box = measured.honeydusk$box(entity, 1.0f);
        return Cover.hides(box.minX + Math.min(0.0, x) - out, box.minY + Math.min(0.0, y) - out, box.minZ + Math.min(0.0, z) - out,
                box.maxX + Math.max(0.0, x) + out, box.maxY + Math.max(0.0, y) + out, box.maxZ + Math.max(0.0, z) + out);
    }

    public static boolean hides(BlockEntity block, BlockEntityRenderer<?, ?> renderer) {
        if (!Cover.ready() || renderer == null || renderer.shouldRenderOffScreen() || !KNOWN.get(renderer.getClass())) return false;
        // a beam stands on it at times
        if (block instanceof TheEndGatewayBlockEntity) return false;
        if (block instanceof ShelfBlockEntity shelf && shelf.getItems().stream().anyMatch(SeenSections::figure)) return false;
        if (block instanceof CampfireBlockEntity fire && fire.getItems().stream().anyMatch(SeenSections::figure)) return false;
        var place = block.getBlockPos();
        int x = place.getX(), y = place.getY(), z = place.getZ();
        return Cover.hides(x - BLOCK, y - BLOCK, z - BLOCK, x + 1.0 + BLOCK, y + 1.0 + BLOCK, z + 1.0 + BLOCK);
    }
}
