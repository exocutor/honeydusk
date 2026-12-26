package honeydusk.render;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import honeydusk.HoneyduskOptions;

public final class SeenSections {
    public interface Mark {
        int honeydusk$listing();

        void honeydusk$listing(int listing);
    }

    private static int listing;
    private static final BlockPos.MutableBlockPos PLACE = new BlockPos.MutableBlockPos();
    // what each section said this frame, by a slot its position picks: finding a section in the view area costs more than this
    private static final int SLOTS = 1024;
    private static final long[] KEYS = new long[SLOTS];
    private static final int[] STAMPS = new int[SLOTS];
    private static final boolean[] SHOWS = new boolean[SLOTS];

    private SeenSections() {}

    public static void listed(List<RenderSection> visible) {
        listing++;
        for (int at = 0; at < visible.size(); at++) ((Mark) (Object) visible.get(at)).honeydusk$listing(listing);
    }

    public static boolean hides(Entity entity) {
        if (listing == 0 || !HoneyduskOptions.groundOcclusion()) return false;
        var area = Minecraft.getInstance().levelRenderer.viewArea();
        if (area == null) return false;
        // most creatures stand in a section drawn this frame, which settles it before the box is looked at
        if (shows(area, SectionPos.blockToSectionCoord(entity.getBlockX()), SectionPos.blockToSectionCoord(entity.getBlockY()),
                SectionPos.blockToSectionCoord(entity.getBlockZ()))) return false;
        var box = entity.getBoundingBox();
        int lowX = Mth.floor(box.minX - 0.5) >> 4, highX = Mth.floor(box.maxX + 0.5) >> 4;
        int lowY = Mth.floor(box.minY - 0.5) >> 4, highY = Mth.floor(box.maxY + 0.5) >> 4;
        int lowZ = Mth.floor(box.minZ - 0.5) >> 4, highZ = Mth.floor(box.maxZ + 0.5) >> 4;
        if ((highX - lowX + 1) * (highY - lowY + 1) * (highZ - lowZ + 1) > 8) return false;
        for (int x = lowX; x <= highX; x++) {
            for (int y = lowY; y <= highY; y++) {
                for (int z = lowZ; z <= highZ; z++) {
                    if (shows(area, x, y, z)) return false;
                }
            }
        }
        return !entity.isCurrentlyGlowing() && !reaches(entity);
    }

    // drawn past its own box, or with a name that shows through the land
    static boolean reaches(Entity entity) {
        return entity instanceof Player || entity.isCustomNameVisible() || entity instanceof LightningBolt || entity instanceof FishingHook
                || entity instanceof EnderDragon || entity instanceof Display || entity instanceof EndCrystal crystal && crystal.getBeamTarget() != null
                || entity instanceof Guardian guardian && guardian.hasActiveAttackTarget() || entity instanceof Leashable leashed && leashed.getLeashHolder() != null
                || carriesFigure(entity);
    }

    private static boolean carriesFigure(Entity entity) {
        if (entity instanceof LivingEntity living) return figure(living.getItemBySlot(EquipmentSlot.HEAD)) || figure(living.getMainHandItem()) || figure(living.getOffhandItem());
        return entity instanceof ItemEntity dropped ? figure(dropped.getItem()) : entity instanceof ItemFrame frame && figure(frame.getItem());
    }

    // whether an item takes its model from a resource pack, which can be of any size. servers build large creatures and furniture out of such items
    static boolean figure(ItemStack stack) {
        return !stack.isEmpty() && (stack.has(DataComponents.CUSTOM_MODEL_DATA)
                || !Objects.equals(stack.get(DataComponents.ITEM_MODEL), stack.getPrototype().get(DataComponents.ITEM_MODEL)));
    }

    // a section shows what is in it when it was drawn this frame, holds no ground, or is not known at all
    private static boolean shows(ViewArea area, int x, int y, int z) {
        long key = SectionPos.asLong(x, y, z);
        int slot = (int) (key ^ key >>> 21 ^ key >>> 42) & SLOTS - 1;
        if (STAMPS[slot] == listing && KEYS[slot] == key) return SHOWS[slot];
        var section = area.getRenderSectionAt(PLACE.set(x << 4, y << 4, z << 4));
        boolean shows = section == null || ((Mark) (Object) section).honeydusk$listing() == listing || !section.getSectionMesh().hasRenderableLayers();
        KEYS[slot] = key;
        STAMPS[slot] = listing;
        SHOWS[slot] = shows;
        return shows;
    }
}
