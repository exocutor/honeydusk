package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

// blocks and items come apart into bits of their own picture, and every matter does it its own way: stone in chips, wood in splinters, glass in panes
public final class Crumbs {
    private static final int[][] CHIPS = {{1, 1, 1}, {1, 1, 1}, {2, 1, 1}, {2, 2, 1}, {3, 2, 2}}, SPLINTERS = {{3, 1, 1}, {3, 1, 1}, {1, 3, 1}, {2, 1, 1}, {1, 1, 1}}, GRAINS = {{1, 1, 1}, {1, 1, 1}, {1, 1, 1}, {2, 1, 1}, {2, 2, 1}},
            PANES = {{3, 3, 1}, {2, 3, 1}, {2, 2, 1}, {1, 3, 1}, {1, 1, 1}}, BLADES = {{1, 3, 1}, {1, 2, 1}, {1, 1, 1}}, FLUFF = {{1, 1, 1}, {2, 1, 1}, {2, 2, 1}}, LUMPS = {{2, 2, 2}, {1, 1, 1}, {3, 3, 2}};

    // how heavy its bits are, how much of its speed one keeps a tick and in a hop, how the wind takes it, how it turns, how hard it is thrown, how long it lies and how many a whole block gives
    private enum Matter {
        STONE(0.046f, 0.985f, 0.32f, 0.0f, 0.5f, 0.17f, 76, 34, CHIPS), METAL(0.052f, 0.985f, 0.46f, 0.0f, 0.6f, 0.17f, 70, 26, CHIPS), WOOD(0.042f, 0.98f, 0.3f, 0.0f, 0.6f, 0.18f, 76, 32, SPLINTERS),
        LOOSE(0.05f, 0.96f, 0.04f, 0.0f, 0.2f, 0.07f, 64, 46, GRAINS), GLASS(0.05f, 0.988f, 0.42f, 0.0f, 0.7f, 0.19f, 64, 28, PANES), LEAF(0.012f, 0.92f, 0.0f, 1.0f, 0.4f, 0.1f, 60, 12, FLUFF),
        PLANT(0.014f, 0.91f, 0.0f, 0.8f, 0.4f, 0.1f, 46, 14, BLADES), SNOW(0.018f, 0.93f, 0.0f, 0.55f, 0.2f, 0.11f, 38, 44, GRAINS), WOOL(0.013f, 0.91f, 0.1f, 0.7f, 0.3f, 0.12f, 60, 28, FLUFF),
        SLIME(0.045f, 0.985f, 0.78f, 0.0f, 0.5f, 0.17f, 80, 24, LUMPS);

        final float weight, drag, bounce, airy, spin, thrown;
        final int life, count;
        final int[][] sizes;

        Matter(float weight, float drag, float bounce, float airy, float spin, float thrown, int life, int count, int[][] sizes) {
            this.weight = weight;
            this.drag = drag;
            this.bounce = bounce;
            this.airy = airy;
            this.spin = spin;
            this.thrown = thrown;
            this.life = life;
            this.count = count;
            this.sizes = sizes;
        }
    }

    // how far off bits are thrown at all, and from where on only half of them
    private static final double FAR = 40.0, HALF = 18.0;
    private static final Reference2ObjectOpenHashMap<Block, Matter> MATTERS = new Reference2ObjectOpenHashMap<>();
    private static final ItemStackRenderState ITEM = new ItemStackRenderState();
    // items land and are taken by the hundred now and then, only so many a tick throw bits
    private static final int EACH_TICK = 5;
    private static final float SHADE = 0.84f;
    private static final int PLAIN = 0xF6F6F6;
    // a pixel of a held item against one of the world
    private static final float HELD = 0.42f;
    private static long tick;
    private static int thisTick;

    private Crumbs() {}

    private static Matter matter(BlockState state) {
        var matter = MATTERS.get(state.getBlock());
        if (matter == null) MATTERS.put(state.getBlock(), matter = read(state));
        return matter;
    }

    private static Matter read(BlockState state) {
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (state.getBlock() instanceof SlimeBlock || name.contains("honey_block")) return Matter.SLIME;
        if (state.is(BlockTags.LEAVES)) return Matter.LEAF;
        if (name.contains("glass") || name.contains("amethyst") || name.contains("sea_lantern") || state.is(BlockTags.ICE)) return Matter.GLASS;
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS) || name.contains("cobweb") || name.contains("sponge") || name.endsWith("_bed")) return Matter.WOOL;
        if (state.is(BlockTags.SNOW) || name.contains("snow")) return Matter.SNOW;
        if (state.getBlock() instanceof VegetationBlock || state.is(BlockTags.FLOWERS) || state.is(BlockTags.CROPS) || name.contains("vine") || name.contains("moss") || name.contains("hay") || name.contains("sugar_cane")) return Matter.PLANT;
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return Matter.LOOSE;
        boolean ore = name.endsWith("_ore") || name.startsWith("raw_");
        if (!ore && (name.contains("iron") || name.contains("gold") || name.contains("copper") || name.contains("netherite") || name.contains("anvil") || name.contains("chain") || name.contains("lantern") || name.contains("rail") || name.contains("bell") || name.contains("cauldron") || name.contains("hopper"))) return Matter.METAL;
        if (state.is(BlockTags.MINEABLE_WITH_AXE) || name.contains("torch") || name.contains("ladder") || name.contains("bamboo")) return Matter.WOOD;
        return state.is(BlockTags.MINEABLE_WITH_HOE) ? Matter.PLANT : Matter.STONE;
    }

    private static double away(ClientLevel level, double x, double y, double z) {
        var viewer = Minecraft.getInstance().getCameraEntity();
        return viewer == null ? Double.MAX_VALUE : viewer.distanceToSqr(x, y, z);
    }

    private static int hue(ClientLevel level, BlockPos pos, BlockState state) {
        var tint = Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
        if (tint == null) return PLAIN;
        int hue = tint.colorAsTerrainParticle(state, level, pos) & 0xFFFFFF;
        if (hue == 0xFFFFFF) return PLAIN;
        // green things shade themselves where they grow, loose bits get that shade in their colour
        return (int) ((hue >> 16 & 255) * SHADE) << 16 | (int) ((hue >> 8 & 255) * SHADE) << 8 | (int) ((hue & 255) * SHADE);
    }

    private static int bit(Matter matter, Cut cut, double x, double y, double z, int hue, int light, boolean open) {
        var random = Shards.RANDOM;
        int[] size = matter.sizes[random.nextInt(matter.sizes.length)];
        int slot = Shards.cut(cut, x, y, z, size[0], size[1], size[2], hue, light);
        if (slot < 0) return -1;
        Shards.moves(slot, matter.weight * (0.9f + random.nextFloat() * 0.2f), matter.drag, matter.bounce, matter.airy, matter.life - random.nextInt(matter.life / 3));
        Shards.anyhow(slot);
        Shards.tumbles(slot, matter.spin);
        Shards.open(slot, open);
        return slot;
    }

    // fine grains that hang in the air for a moment and go with the wind
    private static void dust(Cut cut, double x, double y, double z, double dx, double dy, double dz, int hue, int light, boolean open) {
        int slot = Shards.cut(cut, x, y, z, 1, 1, 1, hue, light);
        if (slot < 0) return;
        Shards.moves(slot, 0.0025f, 0.88f, 0.0f, 0.8f, 16 + Shards.RANDOM.nextInt(14));
        Shards.tumbles(slot, 0.25f);
        Shards.open(slot, open);
        Shards.push(slot, dx, dy, dz);
    }

    // a block goes to pieces. Whether that takes the place of the game's own bits
    public static boolean breaks(ClientLevel level, BlockPos pos, BlockState state) {
        if (!HoneyduskOptions.crumbs() || state.isAir() || !state.shouldSpawnTerrainParticles()) return false;
        double midX = pos.getX() + 0.5, midY = pos.getY() + 0.5, midZ = pos.getZ() + 0.5, away = away(level, midX, midY, midZ);
        if (away > FAR * FAR) return true;
        shatter(level, pos, state, away > HALF * HALF ? 0.5f : 1.0f);
        return true;
    }

    private static void shatter(ClientLevel level, BlockPos pos, BlockState state, float share) {
        var matter = matter(state);
        var cut = Cut.of(state);
        var random = Shards.RANDOM;
        var shape = state.getShape(level, pos);
        boolean none = shape.isEmpty();
        double lowX = none ? 0.0 : shape.min(Direction.Axis.X), lowY = none ? 0.0 : shape.min(Direction.Axis.Y), lowZ = none ? 0.0 : shape.min(Direction.Axis.Z);
        double wideX = (none ? 1.0 : shape.max(Direction.Axis.X)) - lowX, wideY = (none ? 1.0 : shape.max(Direction.Axis.Y)) - lowY, wideZ = (none ? 1.0 : shape.max(Direction.Axis.Z)) - lowZ;
        float volume = (float) Math.cbrt(wideX * wideY * wideZ);
        int hue = hue(level, pos, state), light = Shards.lightRound(level, pos), count = Shards.some(Math.max(4, Math.round(matter.count * share * Math.min(1.0f, volume * volume))));
        boolean open = Shards.open(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        for (int at = 0; at < count; at++) {
            double rx = random.nextDouble(), ry = random.nextDouble(), rz = random.nextDouble();
            int slot = bit(matter, cut, pos.getX() + lowX + wideX * (0.06 + rx * 0.88), pos.getY() + lowY + wideY * (0.06 + ry * 0.88), pos.getZ() + lowZ + wideZ * (0.06 + rz * 0.88), hue, light, open);
            if (slot < 0) break;
            // a heap of sand slumps where it stood, all else is thrown out from the middle
            Shards.push(slot, (rx - 0.5) * matter.thrown, matter == Matter.LOOSE ? ry * 0.03 : 0.04 + ry * matter.thrown * 0.75, (rz - 0.5) * matter.thrown);
        }
        if (matter == Matter.STONE || matter == Matter.LOOSE || matter == Matter.WOOD) {
            for (int at = Shards.some(matter == Matter.WOOD ? 5 : 11); at > 0; at--) {
                double angle = random.nextDouble() * Math.PI * 2.0, dx = Math.cos(angle), dz = Math.sin(angle);
                dust(cut, pos.getX() + 0.5 + dx * 0.4 * wideX, pos.getY() + lowY + random.nextDouble() * 0.5 * wideY, pos.getZ() + 0.5 + dz * 0.4 * wideZ, dx * 0.07, 0.02 + random.nextDouble() * 0.05, dz * 0.07, hue, light, open);
            }
        }
        if (state.is(Blocks.GRASS_BLOCK)) {
            var blades = Blocks.SHORT_GRASS.defaultBlockState();
            var green = Cut.of(blades);
            int tint = hue(level, pos, blades);
            for (int at = Shards.some(10); at > 0; at--) {
                int slot = bit(Matter.PLANT, green, pos.getX() + random.nextDouble(), pos.getY() + 0.97, pos.getZ() + random.nextDouble(), tint, light, open);
                Shards.pushSome(slot, 0.08, 0.1);
            }
        } else if (matter == Matter.LEAF) {
            for (int at = Shards.some(8); at > 0; at--) Ambience.shed(level, state, pos, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble());
        }
        Lamps.broken(level, pos, state, open);
    }

    // a tool strikes a block: chips spring from the very place it hits
    public static boolean chips(ClientLevel level, BlockPos pos, Direction side, BlockState state) {
        if (!HoneyduskOptions.crumbs()) return false;
        var random = Shards.RANDOM;
        double x, y, z;
        if (Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(pos)) {
            x = hit.getLocation().x;
            y = hit.getLocation().y;
            z = hit.getLocation().z;
        } else {
            x = pos.getX() + 0.5 + side.getStepX() * 0.5 + (side.getStepX() == 0 ? random.nextDouble() - 0.5 : 0.0);
            y = pos.getY() + 0.5 + side.getStepY() * 0.5 + (side.getStepY() == 0 ? random.nextDouble() - 0.5 : 0.0);
            z = pos.getZ() + 0.5 + side.getStepZ() * 0.5 + (side.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0.0);
        }
        if (away(level, x, y, z) > HALF * HALF) return true;
        x += side.getStepX() * 0.06;
        y += side.getStepY() * 0.06;
        z += side.getStepZ() * 0.06;
        var matter = matter(state);
        var cut = Cut.of(state);
        int hue = hue(level, pos, state), light = Shards.lightAt(level, x, y, z);
        boolean open = Shards.open(level, x, y, z);
        for (int at = Shards.some(1 + random.nextInt(2)); at > 0; at--) {
            int slot = Shards.cut(cut, x, y, z, 1, random.nextInt(3) == 0 ? 2 : 1, 1, hue, light);
            if (slot < 0) break;
            Shards.moves(slot, matter.weight, matter.drag, matter.bounce, matter.airy, 22 + random.nextInt(18));
            Shards.anyhow(slot);
            Shards.tumbles(slot, matter.spin);
            Shards.open(slot, open);
            double out = 0.05 + random.nextDouble() * 0.06;
            Shards.push(slot, side.getStepX() * out, side.getStepY() * out + 0.03, side.getStepZ() * out);
            Shards.pushSome(slot, 0.07, 0.04);
        }
        if ((matter == Matter.STONE || matter == Matter.LOOSE) && random.nextInt(3) == 0) dust(cut, x, y, z, side.getStepX() * 0.03, 0.01, side.getStepZ() * 0.03, hue, light, open);
        if (matter == Matter.LEAF && random.nextInt(6) == 0) Ambience.shed(level, state, pos, x, y, z);
        return true;
    }

    // a block set down presses crumbs and dust out all round where it touches what it stands on
    public static void placed(Level where, BlockPos pos, Direction face) {
        if (!(where instanceof ClientLevel level) || !HoneyduskOptions.crumbs()) return;
        var state = level.getBlockState(pos);
        if (state.isAir()) return;
        if (Lamps.placed(level, pos, state)) return;
        if (!state.shouldSpawnTerrainParticles()) return;
        var matter = matter(state);
        var cut = Cut.of(state);
        var random = Shards.RANDOM;
        var shape = state.getShape(level, pos);
        if (shape.isEmpty()) return;
        int hue = hue(level, pos, state), light = Shards.lightRound(level, pos), each = Shards.some(4);
        boolean open = Shards.open(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        for (int way = 0; way < 6; way++) {
            var out = Direction.from3DDataValue(way);
            if (out.getAxis() == face.getAxis()) continue;
            var beside = level.getBlockState(pos.relative(out));
            if (beside.isCollisionShapeFullBlock(level, pos.relative(out))) continue;
            double reach = out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(out.getAxis()) - 0.5 : 0.5 - shape.min(out.getAxis());
            for (int at = 0; at < each; at++) {
                double along = random.nextDouble() - 0.5, fast = 0.05 + random.nextDouble() * 0.06, up = 0.015 + random.nextDouble() * 0.035;
                // the third way, along the edge
                int ex = 1 - Math.abs(out.getStepX()) - Math.abs(face.getStepX()), ey = 1 - Math.abs(out.getStepY()) - Math.abs(face.getStepY()), ez = 1 - Math.abs(out.getStepZ()) - Math.abs(face.getStepZ());
                double x = pos.getX() + 0.5 - face.getStepX() * 0.46 + out.getStepX() * (reach + 0.04) + ex * along, y = pos.getY() + 0.5 - face.getStepY() * 0.46 + out.getStepY() * (reach + 0.04) + ey * along,
                        z = pos.getZ() + 0.5 - face.getStepZ() * 0.46 + out.getStepZ() * (reach + 0.04) + ez * along;
                double dx = out.getStepX() * fast + face.getStepX() * up, dy = out.getStepY() * fast + face.getStepY() * up, dz = out.getStepZ() * fast + face.getStepZ() * up;
                if (at % 2 == 0) {
                    dust(cut, x, y, z, dx * 1.2, dy * 1.2, dz * 1.2, hue, light, open);
                    continue;
                }
                int slot = Shards.cut(cut, x, y, z, 1, 1, 1, hue, light);
                if (slot < 0) return;
                Shards.moves(slot, matter.weight, matter.drag, matter.bounce, matter.airy, 24 + random.nextInt(16));
                Shards.anyhow(slot);
                Shards.tumbles(slot, matter.spin);
                Shards.open(slot, open);
                Shards.push(slot, dx, dy + 0.02, dz);
            }
        }
    }

    // a few bits jump from the ground where something hits it
    static void knock(ClientLevel level, double x, double y, double z, int count, double hard) {
        var pos = BlockPos.containing(x, y - 0.1, z);
        var state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || !state.shouldSpawnTerrainParticles()) return;
        var matter = matter(state);
        var cut = Cut.of(state);
        var random = Shards.RANDOM;
        int hue = hue(level, pos, state), light = Shards.lightAt(level, x, y + 0.1, z);
        boolean open = Shards.open(level, x, y + 0.1, z), grassy = state.is(Blocks.GRASS_BLOCK);
        var blades = grassy ? Cut.of(Blocks.SHORT_GRASS.defaultBlockState()) : cut;
        int green = grassy ? hue(level, pos, Blocks.SHORT_GRASS.defaultBlockState()) : hue;
        for (int at = 0; at < count; at++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            boolean blade = grassy && at % 3 != 0;
            int slot = Shards.cut(blade ? blades : cut, x + Math.cos(angle) * 0.16, y + 0.06, z + Math.sin(angle) * 0.16, 1, blade ? 2 : 1, 1, blade ? green : hue, light);
            if (slot < 0) return;
            Shards.moves(slot, matter.weight, matter.drag, matter.bounce, matter.airy, 26 + random.nextInt(14));
            Shards.anyhow(slot);
            Shards.tumbles(slot, matter.spin);
            Shards.open(slot, open);
            Shards.push(slot, Math.cos(angle) * hard, hard * (1.3 + random.nextDouble()), Math.sin(angle) * hard);
        }
    }

    // tufts of wool come off a sheep, in its own colour
    static void tufts(ClientLevel level, Sheep sheep, int count, double hard) {
        var wool = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(sheep.getColor().getSerializedName() + "_wool")).defaultBlockState();
        var cut = Cut.of(wool);
        var random = Shards.RANDOM;
        double wide = sheep.getBbWidth() * 0.5, x = sheep.getX(), y = sheep.getY() + (sheep.isDeadOrDying() ? 0.1 : 0.45), z = sheep.getZ(), tall = sheep.getBbHeight() * (sheep.isDeadOrDying() ? 0.5 : 0.45);
        int light = Shards.lightAt(level, x, sheep.getY() + 0.5, z);
        boolean open = Shards.open(level, x, sheep.getY() + 0.5, z);
        for (int at = Shards.some(count); at > 0; at--) {
            double dx = random.nextDouble() * 2.0 - 1.0, dz = random.nextDouble() * 2.0 - 1.0;
            int slot = bit(Matter.WOOL, cut, x + dx * wide, y + random.nextDouble() * tall, z + dz * wide, 0xFFFFFF, light, open);
            if (slot < 0) return;
            Shards.push(slot, dx * hard, hard * (0.3 + random.nextDouble()), dz * hard);
        }
    }

    private static boolean room(ClientLevel level) {
        if (level.getGameTime() != tick) {
            tick = level.getGameTime();
            thisTick = 0;
        }
        return ++thisTick <= EACH_TICK;
    }

    // where a dropped item comes to the ground
    static void landed(ItemEntity item) {
        if (!(item.level() instanceof ClientLevel level) || away(level, item.getX(), item.getY(), item.getZ()) > 196.0 || !room(level)) return;
        knock(level, item.getX(), item.getY(), item.getZ(), Shards.some(4), 0.05);
    }

    private static Cut cut(ClientLevel level, ItemStack stack) {
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(ITEM, stack, ItemDisplayContext.GROUND, level, null, 0);
        var picture = ITEM.pickParticleMaterial(level.getRandom());
        return picture == null ? null : Cut.of(picture.sprite());
    }

    // someone takes an item up: bits of its own colours leap after it to whoever took it
    public static void taken(int item, int who, int amount) {
        var level = Minecraft.getInstance().level;
        if (level == null || !RestingItems.on() || !(level.getEntity(item) instanceof ItemEntity taken) || level.getEntity(who) == null) return;
        if (away(level, taken.getX(), taken.getY(), taken.getZ()) > 256.0 || !room(level)) return;
        var cut = cut(level, taken.getItem());
        if (cut == null) return;
        Entity taker = level.getEntity(who);
        var random = Shards.RANDOM;
        int light = Shards.lightAt(level, taken.getX(), taken.getY() + 0.2, taken.getZ());
        for (int at = Shards.some(9); at > 0; at--) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int slot = Shards.cut(cut, taken.getX() + Math.cos(angle) * 0.12, taken.getY() + 0.1 + random.nextDouble() * 0.15, taken.getZ() + Math.sin(angle) * 0.12, 1, 1, 1, 0xFFFFFF, light);
            if (slot < 0) return;
            Shards.scaled(slot, 0.6f);
            Shards.moves(slot, 0.0f, 1.0f, 0.0f, 0.0f, 22);
            Shards.anyhow(slot);
            Shards.tumbles(slot, 0.6f);
            Shards.push(slot, Math.cos(angle) * 0.07, 0.1 + random.nextDouble() * 0.08, Math.sin(angle) * 0.07);
            Shards.follows(slot, taker);
        }
    }

    // someone eats, or a tool gives way in the hand. Whether that takes the place of the game's own bits
    public static boolean used(LivingEntity who, ItemStack stack, int count) {
        if (!(who.level() instanceof ClientLevel level) || !HoneyduskOptions.crumbs() || stack.isEmpty()) return false;
        if (away(level, who.getX(), who.getY(), who.getZ()) > HALF * HALF) return true;
        var cut = cut(level, stack);
        if (cut == null) return false;
        var random = Shards.RANDOM;
        var look = who.getLookAngle();
        double level2 = Math.max(1.0e-4, Math.sqrt(look.x * look.x + look.z * look.z)), rightX = -look.z / level2, rightZ = look.x / level2;
        boolean worn = stack.isDamageableItem();
        double ahead = worn ? 0.6 : 0.42, side = worn ? 0.3 : 0.0, below = worn ? 0.26 : 0.24;
        double x = who.getX() + look.x * ahead + rightX * side, y = who.getEyeY() + look.y * ahead - below, z = who.getZ() + look.z * ahead + rightZ * side;
        int light = Shards.lightAt(level, who.getX(), who.getEyeY(), who.getZ());
        var matter = worn ? Matter.METAL : Matter.LOOSE;
        for (int at = Shards.some(worn ? 18 : count); at > 0; at--) {
            int[] size = worn ? matter.sizes[random.nextInt(4)] : matter.sizes[random.nextInt(4)];
            int slot = Shards.cut(cut, x + (random.nextDouble() - 0.5) * 0.16, y + (random.nextDouble() - 0.5) * 0.1, z + (random.nextDouble() - 0.5) * 0.16, size[0], size[1], size[2], 0xFFFFFF, light);
            if (slot >= 0) Shards.scaled(slot, HELD);
            if (slot < 0) return true;
            Shards.moves(slot, matter.weight * 0.85f, matter.drag, worn ? matter.bounce : 0.2f, 0.0f, worn ? 60 : 26 + random.nextInt(18));
            Shards.anyhow(slot);
            Shards.tumbles(slot, 0.5f);
            Shards.push(slot, look.x * 0.05, 0.05 + random.nextDouble() * 0.07, look.z * 0.05);
            Shards.pushSome(slot, worn ? 0.16 : 0.09, 0.03);
        }
        return true;
    }

    // the block the player looks at throws its pieces and presses out dust as if it was just set down, and stays where it is
    public static boolean test(ClientLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.isAir()) return false;
        shatter(level, pos.relative(Direction.UP), state, 1.0f);
        placed(level, pos, Direction.UP);
        return true;
    }

    // what the player holds crumbles as if it was eaten or worn out
    public static boolean testHeld(LivingEntity who) { return !who.getMainHandItem().isEmpty() && used(who, who.getMainHandItem(), 16); }
}
