package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class Lids {
    private static final class Lid {
        boolean opening;
        long since;
        float from, told;
    }

    private static final Long2ObjectOpenHashMap<Lid> LIDS = new Long2ObjectOpenHashMap<>();
    private static float swung, stood = 1.0f;
    // the chest opened for a trial, and when it is to be shut again, in nanoseconds, 0 with none
    private static BlockPos tried;
    private static long shutAt;

    private Lids() {}

    public static boolean on() { return HoneyduskOptions.lidSwing(); }

    public static void swing(BlockPos pos, float told, Direction facing, boolean ender) {
        long now = honeydusk.Clock.nanos();
        if (tried != null && now > shutAt) {
            var level = Minecraft.getInstance().level;
            if (level != null) level.blockEvent(tried, level.getBlockState(tried).getBlock(), 1, 0);
            tried = null;
        }
        long key = pos.asLong();
        var lid = LIDS.get(key);
        if (lid == null) {
            // a chest that stands shut, or is first seen standing open, has nothing to swing
            if (told <= 0.0f || told >= 1.0f) {
                swung = told;
                stood = 1.0f;
                return;
            }
            if (LIDS.size() > 512) LIDS.clear();
            lid = new Lid();
            lid.opening = true;
            lid.since = now;
            LIDS.put(key, lid);
            puff(pos, facing, ender);
        } else if (told > lid.told && !lid.opening || told < lid.told && lid.opening) {
            lid.from = place(lid, now);
            lid.opening = !lid.opening;
            lid.since = now;
            if (lid.opening) puff(pos, facing, ender);
        }
        lid.told = told;
        float seconds = (now - lid.since) / 1.0e9f * HoneyduskOptions.lidSpeed();
        swung = place(lid, now);
        if (lid.opening) {
            // the chest hops as the lid is thrown up
            stood = 1.0f + 0.07f * (float) (Math.exp(-seconds * 9.0f) * Math.sin(seconds * 22.0f));
        } else {
            // and is pressed down for a moment as the lid lands on it
            float landed = seconds - 0.19f;
            stood = landed > 0.0f ? 1.0f - 0.05f * (float) (Math.exp(-landed * 12.0f) * Math.sin(landed * 26.0f)) : 1.0f;
            if (told <= 0.0f && seconds > 1.0f) LIDS.remove(key);
        }
    }

    private static float place(Lid lid, long now) {
        float seconds = (now - lid.since) / 1.0e9f * HoneyduskOptions.lidSpeed();
        if (lid.opening) {
            double swing = Math.exp(-seconds * 7.0) * (Math.cos(seconds * 13.0) + 7.0 / 13.0 * Math.sin(seconds * 13.0));
            return 1.0f + (lid.from - 1.0f) * (float) swing;
        }
        return Math.abs(lid.from * (float) (Math.exp(-seconds * 9.0) * (Math.cos(seconds * 12.0) + 0.75 * Math.sin(seconds * 12.0))));
    }

    public static float swung() { return swung; }

    public static float stood() { return stood; }

    public static boolean still(BlockPos pos) { return !LIDS.containsKey(pos.asLong()); }

    private static void puff(BlockPos pos, Direction facing, boolean ender) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var random = level.getRandom();
        for (int mote = Shards.some(ender ? 10 : 14); mote > 0; mote--) {
            // along the gap, a little inside the front edge
            double along = random.nextDouble() * 0.7 - 0.35, out = 0.36;
            double x = pos.getX() + 0.5 + facing.getStepX() * out + facing.getStepZ() * along;
            double z = pos.getZ() + 0.5 + facing.getStepZ() * out + facing.getStepX() * along;
            double dx = facing.getStepX() * 0.02 + (random.nextDouble() - 0.5) * 0.02, dz = facing.getStepZ() * 0.02 + (random.nextDouble() - 0.5) * 0.02;
            if (ender) level.addParticle(ParticleTypes.REVERSE_PORTAL, x, pos.getY() + 0.62, z, dx, 0.06, dz);
            else Shards.speck(level, x, pos.getY() + 0.64, z, dx * 2.0, 0.02 + random.nextDouble() * 0.05, dz * 2.0);
        }
    }

    public static void changed(BlockPos pos, BlockState before, BlockState after) {
        if (!on() || !(after.getBlock() instanceof BarrelBlock) || before.getBlock() != after.getBlock()) return;
        if (!after.getValue(BarrelBlock.OPEN) || before.getValue(BarrelBlock.OPEN)) return;
        breathe(pos, after.getValue(BarrelBlock.FACING));
    }

    private static void breathe(BlockPos pos, Direction facing) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var random = level.getRandom();
        for (int mote = Shards.some(14); mote > 0; mote--) {
            double x = pos.getX() + 0.5 + facing.getStepX() * 0.55 + (facing.getStepX() == 0 ? random.nextDouble() * 0.6 - 0.3 : 0.0);
            double y = pos.getY() + 0.5 + facing.getStepY() * 0.55 + (facing.getStepY() == 0 ? random.nextDouble() * 0.6 - 0.3 : 0.0);
            double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.55 + (facing.getStepZ() == 0 ? random.nextDouble() * 0.6 - 0.3 : 0.0);
            double out = 0.03 + random.nextDouble() * 0.05;
            Shards.speck(level, x, y, z, facing.getStepX() * out, facing.getStepY() * out + 0.01, facing.getStepZ() * out);
        }
    }

    public static boolean test(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof BarrelBlock) {
            breathe(pos, state.getValue(BarrelBlock.FACING));
            return true;
        }
        if (!(level.getBlockEntity(pos) instanceof LidBlockEntity)) return false;
        level.blockEvent(pos, state.getBlock(), 1, 1);
        tried = pos.immutable();
        shutAt = honeydusk.Clock.nanos() + 2_500_000_000L;
        return true;
    }
}
