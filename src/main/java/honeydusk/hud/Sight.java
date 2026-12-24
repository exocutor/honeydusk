package honeydusk.hud;

import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

// what the player looks at, told by what can be seen of it
record Sight(Object key, String name, ItemStack picture, PlayerSkin face, int tint, Measure measure, float amount, float whole, ItemStack tool, Verdict verdict) {
    enum Measure { NONE, GROWTH, HEALTH }

    enum Verdict { NONE, GOOD, SLOW, USELESS }

    private static final IdentityHashMap<BlockState, ItemStack> TOOLS = new IdentityHashMap<>();
    private static ItemStack[][] kinds;

    // another world may count its tools differently
    static void forget() { TOOLS.clear(); }

    static Sight of(Minecraft game) {
        if (game.hitResult == null || game.hitResult.getType() == HitResult.Type.MISS) return null;
        if (game.hitResult instanceof EntityHitResult met) return of(game, met.getEntity());
        return game.hitResult instanceof BlockHitResult met ? of(game, met) : null;
    }

    private static Sight of(Minecraft game, Entity entity) {
        if (entity instanceof EnderDragonPart part) entity = part.parentMob;
        if (entity instanceof Interaction || entity.isInvisibleTo(game.player)) return null;
        String name = entity.getDisplayName().getString();
        if (entity instanceof AbstractClientPlayer other) {
            return tagShown(game.player, other) ? new Sight(entity, name, ItemStack.EMPTY, other.getSkin(), Signs.BLUE, Measure.NONE, 0.0f, 0.0f, ItemStack.EMPTY, Verdict.NONE) : null;
        }
        var picture = entity.getPickResult();
        if (picture == null) picture = ItemStack.EMPTY;
        boolean alive = entity instanceof LivingEntity && !(entity instanceof ArmorStand);
        float health = alive ? ((LivingEntity) entity).getHealth() : 0.0f, whole = alive ? ((LivingEntity) entity).getMaxHealth() : 0.0f;
        return new Sight(entity, name, picture, null, entity instanceof Enemy ? Signs.ROSE : alive ? Signs.PEACH : Signs.YELLOW,
                alive ? Measure.HEALTH : Measure.NONE, health, whole, ItemStack.EMPTY, Verdict.NONE);
    }

    // a server may hide the names of players, and then they stay hidden here
    private static boolean tagShown(Player own, Player other) {
        var team = other.getTeam();
        if (team == null) return true;
        return switch (team.getNameTagVisibility()) {
            case ALWAYS -> true;
            case NEVER -> false;
            case HIDE_FOR_OTHER_TEAMS -> team.isAlliedTo(own.getTeam());
            case HIDE_FOR_OWN_TEAM -> !team.isAlliedTo(own.getTeam());
        };
    }

    private static Sight of(Minecraft game, BlockHitResult met) {
        var pos = met.getBlockPos();
        var state = game.level.getBlockState(pos);
        if (state.isAir() || state.is(Blocks.BARRIER) || state.is(Blocks.LIGHT) || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.MOVING_PISTON)) return null;
        Block block = lookOf(state.getBlock());
        if (block != state.getBlock()) state = block.defaultBlockState();
        var picture = state.getCloneItemStack(game.level, pos, false);
        if (picture.isEmpty()) picture = new ItemStack(block.asItem());
        float grown = growth(state);
        var tool = ItemStack.EMPTY;
        var verdict = Verdict.NONE;
        if (game.gameMode.getPlayerMode() == GameType.SURVIVAL && state.getDestroySpeed(game.level, pos) > 0.0f) {
            tool = toolFor(state);
            if (!tool.isEmpty()) {
                var held = game.player.getMainHandItem();
                boolean drops = !state.requiresCorrectToolForDrops() || held.isCorrectToolForDrops(state), quick = held.getDestroySpeed(state) > 1.0f;
                verdict = !drops ? Verdict.USELESS : quick ? Verdict.GOOD : Verdict.SLOW;
                if (verdict == Verdict.GOOD) tool = held;
            }
        }
        return new Sight(block, block.getName().getString(), picture, null, grown >= 0.0f ? Signs.GREEN : Signs.BLUE,
                grown >= 0.0f ? Measure.GROWTH : Measure.NONE, grown, 1.0f, tool, verdict);
    }

    // a block that passes for another one is told as the one it looks like
    private static Block lookOf(Block block) {
        if (block instanceof InfestedBlock infested) return infested.getHostBlock();
        var bare = HoneycombItem.WAX_OFF_BY_BLOCK.get().get(block);
        return bare != null ? bare : block;
    }

    private static float growth(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock crop) return crop.getAge(state) / (float) crop.getMaxAge();
        if (!(block instanceof StemBlock || block instanceof NetherWartBlock || block instanceof CocoaBlock || block instanceof SweetBerryBushBlock || block instanceof PitcherCropBlock)) return -1.0f;
        for (var property : state.getProperties()) {
            if (!(property instanceof IntegerProperty age) || !age.getName().equals("age")) continue;
            int most = 1;
            for (int each : age.getPossibleValues()) most = Math.max(most, each);
            return state.getValue(age) / (float) most;
        }
        return -1.0f;
    }

    // the plainest tool that breaks the block well and leaves its drop, nothing when no tool helps
    private static ItemStack toolFor(BlockState state) {
        return TOOLS.computeIfAbsent(state, asked -> {
            if (kinds == null) {
                kinds = new ItemStack[][] {stacks(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE),
                        stacks(Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE), stacks(Items.WOODEN_SHOVEL, Items.STONE_SHOVEL, Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL),
                        stacks(Items.WOODEN_HOE, Items.STONE_HOE, Items.IRON_HOE, Items.DIAMOND_HOE), stacks(Items.SHEARS)};
            }
            ItemStack[] best = null;
            float quickest = 1.0f;
            for (var kind : kinds) {
                float speed = kind[0].getDestroySpeed(asked);
                if (speed <= quickest) continue;
                quickest = speed;
                best = kind;
            }
            if (best == null) return ItemStack.EMPTY;
            if (asked.requiresCorrectToolForDrops()) for (var tool : best) if (tool.isCorrectToolForDrops(asked)) return tool;
            return best[0];
        });
    }

    private static ItemStack[] stacks(Item... items) {
        var stacks = new ItemStack[items.length];
        for (int at = 0; at < items.length; at++) stacks[at] = new ItemStack(items[at]);
        return stacks;
    }

    float share() { return whole <= 0.0f ? 0.0f : amount / whole; }

    String told() {
        return switch (measure) {
            case GROWTH -> Math.round(amount * 100.0f) + "%";
            case HEALTH -> Mth.ceil(amount) + "/" + Mth.ceil(whole);
            case NONE -> "";
        };
    }
}
