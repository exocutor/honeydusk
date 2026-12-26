package honeydusk.burden;

import honeydusk.Words;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

// what things of one sort are called, and which others they may share a place with
final class Kind {
    enum Family { CREATURES, FITTINGS, LOOSE, PARTICLES, CHANGES, LAND }

    final Family family;
    // things of the kind in cells of this many blocks that touch each other stand together
    final double cell;
    private final String key;
    // the game's own name for one of them
    private final java.util.function.Supplier<String> own;
    // an item that stands for the kind
    final ItemStack picture;

    // blocks the server steps by themselves, which only ever make the world late
    static final Kind UPDATES = plain(Family.CHANGES, "updates", 16.0, Items.REDSTONE);
    static final Kind PARTICLES = plain(Family.PARTICLES, "particles", 4.0, Items.BLAZE_POWDER), CHANGES = plain(Family.CHANGES, "changes", 16.0, Items.REDSTONE), LAND = plain(Family.LAND, "land", 16.0, Items.GRASS_BLOCK);

    private static final Map<Object, Kind> KNOWN = new HashMap<>();
    private static final Map<String, Kind> NAMED = new HashMap<>();

    private Kind(Family family, String key, double cell, ItemStack picture, java.util.function.Supplier<String> own) {
        this.family = family;
        this.cell = cell;
        this.picture = picture;
        this.key = key;
        this.own = own;
    }

    static Kind of(Object body) {
        Object type = body instanceof Entity entity ? entity.getType() : ((BlockEntity) body).getType();
        Kind kind = KNOWN.get(type);
        if (kind == null) KNOWN.put(type, kind = body instanceof Entity entity ? of(entity) : of((BlockEntity) body));
        return kind;
    }

    private static Kind of(Entity entity) {
        var id = EntityType.getKey(entity.getType());
        String path = id.getPath();
        boolean game = id.getNamespace().equals("minecraft");
        boolean fitting = entity instanceof ArmorStand || path.equals("item_frame") || path.equals("glow_item_frame") || path.equals("painting") || path.equals("leash_knot")
                || path.endsWith("_display") || path.equals("end_crystal");
        if (game && path.equals("glow_item_frame")) path = "item_frame";
        if (game && (path.endsWith("boat") || path.endsWith("raft"))) path = "boat";
        if (game && path.endsWith("minecart")) path = "minecart";
        Family family = fitting ? Family.FITTINGS : entity instanceof LivingEntity ? Family.CREATURES : Family.LOOSE;
        return named(family, id.getNamespace() + "." + path, picture(entity, path), () -> entity.getType().getDescription().getString());
    }

    private static Kind of(BlockEntity block) {
        var id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(block.getType());
        if (id == null) return named(Family.FITTINGS, "block", new ItemStack(block.getBlockState().getBlock()), () -> block.getBlockState().getBlock().getName().getString());
        String path = id.getPath();
        if (id.getNamespace().equals("minecraft") && path.equals("trapped_chest")) path = "chest";
        return named(Family.FITTINGS, id.getNamespace() + "." + path, new ItemStack(block.getBlockState().getBlock()), () -> block.getBlockState().getBlock().getName().getString());
    }

    private static ItemStack picture(Entity entity, String path) {
        if (path.equals("player")) return new ItemStack(Items.PLAYER_HEAD);
        if (path.equals("item_frame")) return new ItemStack(Items.ITEM_FRAME);
        return entity instanceof ItemEntity dropped ? dropped.getItem().copy() : entity.getPickResult();
    }

    private static Kind named(Family family, String key, ItemStack picture, java.util.function.Supplier<String> own) {
        return NAMED.computeIfAbsent(key, made -> new Kind(family, key, 4.0, picture == null ? ItemStack.EMPTY : picture, own));
    }

    private static Kind plain(Family family, String key, double cell, net.minecraft.world.item.Item picture) {
        return new Kind(family, key, cell, new ItemStack(picture), () -> Words.say("honeydusk.burden.kind." + key));
    }

    // many of them in English and Russian, one of them by the game's word in any other language
    String words() {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        String many = language.startsWith("en_") || language.startsWith("ru_") ? Words.find("honeydusk.burden.kind." + key) : null;
        return many != null ? many : own.get();
    }

    @Override public String toString() { return key; }
}
