package honeydusk.render;

import honeydusk.visuals.BodyShadows;
import honeydusk.visuals.Lids;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CopperGolemStatueBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

// things that stand still, and what their look hangs on: as long as that is the same, their mesh is too
public final class AtRest {
    // kinds that came out different with nothing known to have changed, they are posed at the usual pace
    private static final Set<Object> RESTLESS = Collections.newSetFromMap(new IdentityHashMap<>());

    private AtRest() {}

    public abstract static class Look {
        private int stamp = LightSpots.stamp();

        // whether the thing still looks the way it did
        final boolean same() {
            if (!sameNow()) return false;
            if (stamp == LightSpots.stamp()) return true;
            if (!sameInWorld()) return false;
            stamp = LightSpots.stamp();
            return true;
        }

        // what may change between two ticks
        abstract boolean sameNow();

        // what changes with a tick, a block or the light
        abstract boolean sameInWorld();

        abstract Object kind();
    }

    public static void restless(Look look) { RESTLESS.add(look.kind()); }

    public static void forget() { RESTLESS.clear(); }

    private static final class Block extends Look {
        final BlockEntity block;
        final ClientLevel level;
        final BlockPos other;
        final BlockState state, otherState;
        final int light, otherLight;
        final Object first, second;

        Block(BlockEntity block, ClientLevel level) {
            this.block = block;
            this.level = level;
            state = block.getBlockState();
            other = other(block, state);
            otherState = other == null ? null : level.getBlockState(other);
            light = shown(block.getBlockPos());
            otherLight = other == null ? 0 : light(other);
            first = first(block);
            second = second(block);
        }

        private int light(BlockPos at) { return LightSpots.at(level, at.getX(), at.getY(), at.getZ()); }

        // the light it is drawn in, the shade of the land taken off
        private int shown(BlockPos at) { return BodyShadows.shaded(light(at), at); }

        @Override
        boolean sameNow() {
            return !(block instanceof BellBlockEntity bell && bell.shaking) && (!(block instanceof SignBlockEntity) || first(block) == first && second(block) == second);
        }

        @Override
        boolean sameInWorld() {
            return block.getBlockState() == state && still(block) && shown(block.getBlockPos()) == light
                    && (other == null || level.getBlockState(other) == otherState && light(other) == otherLight && still(level.getBlockEntity(other)))
                    && Objects.equals(first(block), first) && Objects.equals(second(block), second);
        }

        @Override
        Object kind() { return block.getType(); }
    }

    // the other half of a double chest
    private static BlockPos other(BlockEntity block, BlockState state) {
        if (!(block instanceof ChestBlockEntity) || !state.hasProperty(ChestBlock.TYPE) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        Direction towards = ChestBlock.getConnectedDirection(state);
        return block.getBlockPos().relative(towards);
    }

    private static Object first(BlockEntity block) {
        if (block instanceof SignBlockEntity sign) return sign.getText(SignTextSlot.FRONT);
        if (block instanceof SkullBlockEntity skull) return skull.getAnimation(0.0f);
        if (block instanceof ShulkerBoxBlockEntity box) return box.getProgress(0.0f);
        return block instanceof DecoratedPotBlockEntity pot ? pot.getDecorations() : null;
    }

    private static Object second(BlockEntity block) {
        return block instanceof SignBlockEntity sign ? sign.getText(SignTextSlot.BACK) : null;
    }

    private static boolean still(BlockEntity block) {
        // the lid swings on for a while after the game has it shut
        if (block instanceof LidBlockEntity lid) return lid.getOpenNess(0.0f) == 0.0f && lid.getOpenNess(1.0f) == 0.0f && Lids.still(block.getBlockPos());
        if (block instanceof SkullBlockEntity skull) return skull.getOwnerProfile() == null && skull.getAnimation(0.0f) == skull.getAnimation(1.0f);
        if (block instanceof ShulkerBoxBlockEntity box) return box.getProgress(0.0f) == box.getProgress(1.0f);
        if (block instanceof BellBlockEntity bell) return !bell.shaking;
        if (block instanceof DecoratedPotBlockEntity pot) {
            return pot.lastWobbleStyle == null || pot.getLevel() == null || pot.getLevel().getGameTime() - pot.wobbleStartedAtTick > pot.lastWobbleStyle.duration + 1;
        }
        // glowing letters change their edge with distance
        if (block instanceof SignBlockEntity sign) return !glows(sign.getText(SignTextSlot.FRONT)) && !glows(sign.getText(SignTextSlot.BACK));
        return block != null;
    }

    private static boolean glows(SignText text) { return text != null && text.hasGlowingText(); }

    // only the game's own kinds are known to stand still
    private static boolean known(Class<?> kind) {
        return kind == ChestBlockEntity.class || kind == TrappedChestBlockEntity.class || kind == EnderChestBlockEntity.class || kind == SignBlockEntity.class
                || kind == HangingSignBlockEntity.class || kind == SkullBlockEntity.class || kind == ShulkerBoxBlockEntity.class || kind == DecoratedPotBlockEntity.class
                || kind == BellBlockEntity.class || kind == LecternBlockEntity.class || kind == CopperGolemStatueBlockEntity.class;
    }

    public static Look of(BlockEntity block) {
        if (!known(block.getClass()) || RESTLESS.contains(block.getType()) || !(block.getLevel() instanceof ClientLevel level) || !still(block)) return null;
        var look = new Block(block, level);
        return look.other == null || look.otherState.getBlock() == look.state.getBlock() && still(level.getBlockEntity(look.other)) ? look : null;
    }

    private static final class Frame extends Look {
        final ItemFrame frame;
        final ItemStack item;
        final Direction direction;
        final int rotation, light;
        final boolean unseen;
        final Object model;
        final double x, y, z;

        Frame(ItemFrame frame, Object model) {
            this.frame = frame;
            this.model = model;
            item = frame.getItem();
            direction = frame.getDirection();
            rotation = frame.getRotation();
            unseen = frame.isInvisible();
            light = light(frame);
            x = frame.getX();
            y = frame.getY();
            z = frame.getZ();
        }

        @Override
        boolean sameNow() {
            return frame.getItem() == item && frame.getRotation() == rotation && Minecraft.getInstance().getEntityRenderDispatcher().crosshairPickEntity != frame;
        }

        @Override
        boolean sameInWorld() {
            return light(frame) == light && !frame.displayFireAnimation() && frame.getDirection() == direction && frame.isInvisible() == unseen && frame.getX() == x && frame.getY() == y && frame.getZ() == z
                    && Objects.equals(model(frame), model);
        }

        @Override
        Object kind() { return frame.getType(); }
    }

    private static int light(ItemFrame frame) {
        var game = Minecraft.getInstance();
        return game.getEntityRenderDispatcher().getPackedLightCoords(frame, game.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    // which model the item shows now: a clock's hand and a compass's needle move with the ticks
    private static Object model(ItemFrame frame) {
        var item = new TrackingItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForNonLiving(item, frame.getItem(), ItemDisplayContext.FIXED, frame);
        return item.getModelIdentity();
    }

    public static Look of(ItemFrame frame, Object state) {
        if (RESTLESS.contains(frame.getType()) || !(state instanceof ItemFrameRenderState shown) || shown.mapId != null || shown.nameTag != null) return null;
        return new Frame(frame, model(frame));
    }
}
