package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;

public final class Ambience {
    private static final Random RANDOM = new Random();
    private static final int RADIUS = 16;
    private static final int TRIES = 8;
    // petal tint: white, as the petal pictures carry their own two pinks, and the rare paler one
    private static final float[] PETAL = {1.0f, 1.0f, 1.0f}, PALE = {1.0f, 0.94f, 0.96f};
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    // the level looked at last tick, and the names of its biomes
    private static ClientLevel seen;
    private static final it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<Biome, String> NAMES = new it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<>();

    private Ambience() {}

    private static String biome(ClientLevel level, BlockPos pos) {
        var holder = level.getBiome(pos);
        String name = NAMES.get(holder.value());
        if (name == null) NAMES.put(holder.value(), name = holder.unwrapKey().map(key -> key.identifier().getPath()).orElse(""));
        return name;
    }

    public static void tick(Minecraft game) {
        var level = game.level;
        var viewer = game.getCameraEntity();
        if (level != seen) {
            seen = level;
            ORES.clear();
            PORTALS.clear();
            CHORUS.clear();
            CROWNS.clear();
            NAMES.clear();
            Walkers.clear();
            Whirls.clear();
            java.util.Arrays.fill(ventLeft, 0);
        }
        if (level == null || viewer == null) {
            if (Decals.watch(null)) forget();
            return;
        }
        if (game.isPaused()) return;
        if (Decals.watch(level)) forget();
        if (!level.tickRateManager().runsNormally()) return;
        if (HoneyduskOptions.wavingPlants() || Decals.leaves()) Walkers.tick(level, viewer);
        else Walkers.clear();
        boolean overworld = Atmosphere.outdoors(level);
        float rain = level.canHaveWeather() ? Math.max(level.getRainLevel(1.0f), Rainfall.asked(level)) : 0.0f;
        Decals.tick(viewer, rain, Wind.x(level), Wind.z(level));
        SeaGlow.tick(level, viewer, rain);
        Halos.tick(level, viewer);
        Drifts.tick(level, viewer);
        if (overworld) Whirls.tick(level, viewer, rain);
        if (overworld && rain <= 0.2f && HoneyduskOptions.fallingLeaves()) crowns(level, viewer);
        vents(level);
        float drops = Storm.drops(level, rain);
        Rainfall.tick(level, viewer, drops);
        Splashes.tick(level, viewer, drops);
        falls(level, viewer);
        strikes(level, viewer);
        // the amount asked for is how many times a tick the air is filled, a part of a time by chance
        float amount = HoneyduskOptions.ambienceAmount() * honeydusk.budget.Steady.sprites();
        int times = (int) amount + (RANDOM.nextFloat() < amount - (int) amount ? 1 : 0);
        for (int time = 0; time < times; time++) fill(level, viewer, overworld, rain);
    }

    // every world is met dry, with nothing found in it yet
    private static void forget() {
        FALLS.clear();
        ORES.clear();
        PORTALS.clear();
        STRUCK.clear();
        Rainfall.forget();
        Splashes.forget();
        SeaGlow.forget();
    }

    private static void fill(ClientLevel level, Entity viewer, boolean overworld, float rain) {
        motes(level, viewer, overworld, rain);
        if (!overworld) return;
        mist(level, viewer, rain);
        Seeds.tick(level, viewer, rain);
        litter(level, viewer);
        petals(level, viewer);
        if (HoneyduskOptions.fallingLeaves() && rain <= 0.2f) {
            for (int attempt = 0; attempt < TRIES; attempt++) {
                fallingLeaf(level, viewer, Mth.floor(viewer.getX()) + RANDOM.nextInt(RADIUS * 2) - RADIUS,
                        Mth.floor(viewer.getZ()) + RANDOM.nextInt(RADIUS * 2) - RADIUS);
            }
        }
    }

    // the feet of the waterfalls noticed around the viewer, as packed block positions
    private static final it.unimi.dsi.fastutil.longs.LongArrayList FALLS = new it.unimi.dsi.fastutil.longs.LongArrayList();

    private static boolean fallFoot(ClientLevel level, int x, int y, int z) {
        var here = level.getFluidState(POS.set(x, y, z));
        if (!here.is(FluidTags.WATER) || !level.getFluidState(POS.set(x, y + 1, z)).is(FluidTags.WATER)) return false;
        // the column above must be falling water, not the body of a lake
        if (level.getFluidState(POS.set(x, y + 1, z)).isSource() || !level.getFluidState(POS.set(x, y + 2, z)).is(FluidTags.WATER)
                && level.getFluidState(POS.set(x, y + 1, z)).getOwnHeight() > 0.85f && here.isSource()) return false;
        var under = level.getBlockState(POS.set(x, y - 1, z));
        return under.getFluidState().isSource() || under.isCollisionShapeFullBlock(level, POS) || here.isSource();
    }

    // the four ways out of a column, as steps along x and z
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static int openSides(ClientLevel level, int x, int y, int z) {
        int beside = level.getFluidState(POS.set(x, y, z)).isSource() ? y + 1 : y, open = 0;
        for (int side = 0; side < SIDES.length; side++) {
            var state = level.getBlockState(POS.set(x + SIDES[side][0], beside, z + SIDES[side][1]));
            // open air, or water that runs off with nothing falling into it
            if (!state.isCollisionShapeFullBlock(level, POS) && level.getFluidState(POS.above()).isEmpty()) open |= 1 << side;
        }
        return open;
    }

    private static void falls(ClientLevel level, Entity viewer) {
        if (!HoneyduskOptions.waterfallFoam()) return;
        int vx = Mth.floor(viewer.getX()), vy = Mth.floor(viewer.getEyeY()), vz = Mth.floor(viewer.getZ());
        // a few columns around are looked down each tick, top to bottom, for water that lands
        for (int attempt = 0; attempt < 24; attempt++) {
            int x = vx + RANDOM.nextInt(41) - 20, z = vz + RANDOM.nextInt(41) - 20;
            for (int y = vy + 8; y >= vy - 12; y--) {
                if (level.getFluidState(POS.set(x, y, z)).isEmpty() || !fallFoot(level, x, y, z)) continue;
                if (openSides(level, x, y, z) == 0) break;
                long place = BlockPos.asLong(x, y, z);
                if (!FALLS.contains(place)) {
                    if (FALLS.size() >= 96) FALLS.removeLong(RANDOM.nextInt(FALLS.size()));
                    FALLS.add(place);
                }
                break;
            }
        }
        for (int burst = 0; burst < 12 && !FALLS.isEmpty(); burst++) {
            int at = RANDOM.nextInt(FALLS.size());
            long place = FALLS.getLong(at);
            int x = BlockPos.getX(place), y = BlockPos.getY(place), z = BlockPos.getZ(place);
            int open = fallFoot(level, x, y, z) && Mth.lengthSquared(x - vx, z - vz) <= 900.0 ? openSides(level, x, y, z) : 0;
            if (open == 0) {
                FALLS.removeLong(at);
                continue;
            }
            int layer = level.getFluidState(POS.set(x, y, z)).isSource() || !level.getFluidState(POS.set(x, y - 1, z)).isSource() ? y : y - 1;
            double cx = x + 0.5, cz = z + 0.5;
            // out through one of the open sides, a little to either hand of straight out
            int side = RANDOM.nextInt(SIDES.length);
            while ((open & 1 << side) == 0) side = (side + 1) % SIDES.length;
            double angle = Math.atan2(SIDES[side][1], SIDES[side][0]) + (RANDOM.nextDouble() - 0.5) * 2.0, out = 0.2 + RANDOM.nextDouble() * 0.5;
            float outX = (float) Math.cos(angle), outZ = (float) Math.sin(angle);
            // nothing starts inside the rock beside the fall
            if (level.getBlockState(POS.set(Mth.floor(cx + outX * 0.9), layer + 1, Mth.floor(cz + outZ * 0.9))).isSolidRender()
                    || level.getBlockState(POS.set(Mth.floor(cx + outX * out), layer + 1, Mth.floor(cz + outZ * out))).isSolidRender()) continue;
            double surface = Slope.at(level, cx + outX * 0.8, layer, cz + outZ * 0.8);
            boolean wet = level.getFluidState(POS.set(Mth.floor(cx + outX), layer, Mth.floor(cz + outZ))).is(FluidTags.WATER);
            Decals.puff(cx + outX * out, surface, cz + outZ * out, 0.4f + RANDOM.nextFloat() * 0.3f, 14 + RANDOM.nextInt(12), outX * 0.03f, outZ * 0.03f);
            if (RANDOM.nextInt(2) == 0) {
                Decals.drop(cx + Math.cos(angle) * 0.3, surface + 0.15, cz + Math.sin(angle) * 0.3, surface, (float) (Math.cos(angle) * 0.07),
                        0.12f + RANDOM.nextFloat() * 0.14f, (float) (Math.sin(angle) * 0.07), RANDOM.nextInt(3) == 0 ? 1 : 0, 0.86f, 0.95f, 1.0f, Decals.lightAt(cx + outX * 0.7, surface, cz + outZ * 0.7), false);
            }
            if (wet && RANDOM.nextInt(10) == 0) Decals.follow(Decals.ring(cx + outX * 0.3, surface + 0.012, cz + outZ * 0.3, 0.9f, 2.8f, 36, 0.6f), layer);
            if (wet && RANDOM.nextInt(14) == 0) {
                // foam goes out with the current and comes apart on its way
                int foam = Decals.foam(cx + outX * 0.8, surface + 0.012, cz + outZ * 0.8, 0.6f + RANDOM.nextFloat() * 0.35f, 50 + RANDOM.nextInt(40), 0.85f);
                Decals.drift(foam, outX * 0.06f, outZ * 0.06f);
                Decals.turn(foam, RANDOM.nextInt(4));
                Decals.follow(foam, layer);
            }
            if (wet && RANDOM.nextInt(11) == 0) {
                Decals.follow(Decals.fleck(cx + outX * 0.9, surface + 0.014, cz + outZ * 0.9, 0.7f + RANDOM.nextFloat() * 0.4f, 40 + RANDOM.nextInt(30), outX * 0.07f, outZ * 0.07f), layer);
            }
            if (RANDOM.nextInt(22) == 0 && Decals.room(Decals.MOTE)) {
                // the breath of cool mist that hangs over the foot
                Decals.mote(Decals.CELL_GLOW, cx + outX * 0.5, surface + 0.4, cz + outZ * 0.5, outX * 0.012f, 0.012f, outZ * 0.012f, 1.3f + RANDOM.nextFloat() * 0.9f,
                        50 + RANDOM.nextInt(40), 0.9f, 0.95f, 1.0f, 0.14f, false, 0.0f);
            }
        }
    }

    // the ores noticed around the viewer, as packed block positions
    private static final it.unimi.dsi.fastutil.longs.LongArrayList ORES = new it.unimi.dsi.fastutil.longs.LongArrayList();

    // the lightning bolts that have already struck, by entity id
    private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet STRUCK = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

    private static void strikes(ClientLevel level, Entity viewer) {
        if (!HoneyduskOptions.lightningFlash() || level.getThunderLevel(1.0f) <= 0.0f) return;
        for (var entity : level.entitiesForRendering()) {
            if (!(entity instanceof net.minecraft.world.entity.LightningBolt) || entity.tickCount > 4 || entity.distanceToSqr(viewer) > 96.0 * 96.0) continue;
            if (!STRUCK.add(entity.getId())) continue;
            if (STRUCK.size() > 64) {
                STRUCK.clear();
                STRUCK.add(entity.getId());
            }
            double x = entity.getX(), y = entity.getY(), z = entity.getZ();
            for (int spark = 0; spark < 22; spark++) {
                float angle = spark / 22.0f * Mth.TWO_PI + RANDOM.nextFloat() * 0.4f;
                float out = 0.12f + RANDOM.nextFloat() * 0.22f;
                Decals.speck(x, y + 0.2, z, y, Mth.cos(angle) * out, 0.25f + RANDOM.nextFloat() * 0.35f, Mth.sin(angle) * out, 0.08f + RANDOM.nextFloat() * 0.07f);
            }
            for (int mote = 0; mote < 8; mote++) {
                Decals.mote(Decals.CELL_GLOW, x + (RANDOM.nextDouble() - 0.5) * 2.0, y + 0.3 + RANDOM.nextDouble() * 2.5, z + (RANDOM.nextDouble() - 0.5) * 2.0,
                        (RANDOM.nextFloat() - 0.5f) * 0.03f, 0.02f + RANDOM.nextFloat() * 0.03f, (RANDOM.nextFloat() - 0.5f) * 0.03f, 0.2f + RANDOM.nextFloat() * 0.15f,
                        24 + RANDOM.nextInt(20), 0.7f, 0.86f, 1.0f, 1.0f, true, 0.5f);
            }
            Decals.ring(x, y + 0.012, z, 0.8f, 6.0f, 16, 0.8f);
            // the scorch: a wide soft dark patch with smaller, darker ones scattered over it
            Decals.add(Decals.FOAM, Decals.CELL_GLOW, x, y + 0.014, z, 5.0f, 5.4f, 2400, 0.04f, 0.036f, 0.032f, 1.0f);
            for (int patch = 0; patch < 5; patch++) {
                float size = 1.6f + RANDOM.nextFloat() * 1.4f;
                Decals.add(Decals.FOAM, Decals.CELL_GLOW, x + (RANDOM.nextDouble() - 0.5) * 2.6, y + 0.016 + patch * 0.001, z + (RANDOM.nextDouble() - 0.5) * 2.6,
                        size, size * 1.05f, 2400, 0.03f, 0.027f, 0.024f, 1.0f);
            }
        }
    }

    // the portal blocks noticed around the viewer, as packed block positions
    private static final it.unimi.dsi.fastutil.longs.LongArrayList PORTALS = new it.unimi.dsi.fastutil.longs.LongArrayList();
    private static final it.unimi.dsi.fastutil.longs.LongArrayList CHORUS = new it.unimi.dsi.fastutil.longs.LongArrayList();

    // light runs over a vein: its ores glint one after another, each at a pixel of the gem itself
    private static void twinkle(ClientLevel level, int vx, int vy, int vz) {
        int at = RANDOM.nextInt(ORES.size());
        long place = ORES.getLong(at);
        int x = BlockPos.getX(place), y = BlockPos.getY(place), z = BlockPos.getZ(place);
        var state = level.getBlockState(POS.set(x, y, z));
        var gem = state.isAir() ? null : Gems.of(state.getBlock());
        if (gem == null || Mth.lengthSquared(x - vx, y - vy, z - vz) > 400.0) ORES.removeLong(at);
        else glint(level, gem, x, y, z, state.isCollisionShapeFullBlock(level, POS), 0);
    }

    private static void sweep(ClientLevel level, int vx, int vy, int vz) {
        int at = RANDOM.nextInt(ORES.size());
        long place = ORES.getLong(at);
        int fromX = BlockPos.getX(place), fromY = BlockPos.getY(place), fromZ = BlockPos.getZ(place);
        if (Mth.lengthSquared(fromX - vx, fromY - vy, fromZ - vz) > 400.0) {
            ORES.removeLong(at);
            return;
        }
        var kind = level.getBlockState(POS.set(fromX, fromY, fromZ)).getBlock();
        float angle = RANDOM.nextFloat() * Mth.TWO_PI, runX = Mth.cos(angle), runZ = Mth.sin(angle);
        for (int each = ORES.size() - 1; each >= 0; each--) {
            place = ORES.getLong(each);
            int x = BlockPos.getX(place), y = BlockPos.getY(place), z = BlockPos.getZ(place);
            if (Math.abs(x - fromX) > 4 || Math.abs(y - fromY) > 4 || Math.abs(z - fromZ) > 4) continue;
            var state = level.getBlockState(POS.set(x, y, z));
            var gem = state.isAir() ? null : Gems.of(state.getBlock());
            if (gem == null) {
                ORES.removeLong(each);
                continue;
            }
            if (state.getBlock() != kind) continue;
            int after = Math.round(((x - fromX) * runX + (z - fromZ) * runZ + (y - fromY) * 0.6f + 5.0f) * 1.6f) + RANDOM.nextInt(3);
            glint(level, gem, x, y, z, state.isCollisionShapeFullBlock(level, POS), after);
            if (RANDOM.nextInt(3) == 0) glint(level, gem, x, y, z, state.isCollisionShapeFullBlock(level, POS), after + 4 + RANDOM.nextInt(5));
        }
    }

    private static final net.minecraft.core.Direction[] FACES = net.minecraft.core.Direction.values();

    private static void glint(ClientLevel level, Gems.Gem gem, int x, int y, int z, boolean whole, int after) {
        // one of the faces that stand open, begun at a random one
        net.minecraft.core.Direction side = null;
        for (int turn = RANDOM.nextInt(6), tried = 0; tried < 6 && side == null; tried++) {
            var one = FACES[(turn + tried) % 6];
            if (open(level, x + one.getStepX(), y + one.getStepY(), z + one.getStepZ())) side = one;
        }
        if (side == null) return;
        POS.set(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
        if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, POS) > 12 && Atmosphere.sunHeight() > 0.1f) return;
        int lasts = 13 + RANDOM.nextInt(5);
        if (!whole || gem.places().length == 0) {
            Decals.glint(x + 0.25 + RANDOM.nextDouble() * 0.5, y + 0.2 + RANDOM.nextDouble() * 0.5, z + 0.25 + RANDOM.nextDouble() * 0.5, after, lasts, gem.red(), gem.green(), gem.blue());
            return;
        }
        // from the pixel of the picture to its place on that face
        int pixel = gem.places()[RANDOM.nextInt(gem.places().length)] & 255;
        double across = ((pixel & 15) + 0.5) / 16.0, down = ((pixel >> 4) + 0.5) / 16.0;
        double px = x, py = y + 1.0 - down, pz = z;
        switch (side) {
            case NORTH -> px += 1.0 - across;
            case SOUTH -> {
                px += across;
                pz += 1.0;
            }
            case WEST -> pz += across;
            case EAST -> {
                px += 1.0;
                pz += 1.0 - across;
            }
            case UP -> {
                px += across;
                py = y + 1.0;
                pz += down;
            }
            case DOWN -> {
                px += across;
                py = y;
                pz += 1.0 - down;
            }
        }
        Decals.glint(px + side.getStepX() * 0.01, py + side.getStepY() * 0.01, pz + side.getStepZ() * 0.01, after, lasts, gem.red(), gem.green(), gem.blue());
    }

    private static boolean open(ClientLevel level, int x, int y, int z) {
        var state = level.getBlockState(POS.set(x, y, z));
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, POS).isEmpty();
    }

    // spots of a marsh's bed that breathe out: where, how many bubbles are left to each, and the ticks to its next one
    private static final int VENTS = 6;
    private static final double[] ventX = new double[VENTS], ventY = new double[VENTS], ventZ = new double[VENTS];
    private static final int[] ventLeft = new int[VENTS], ventWait = new int[VENTS], ventTint = new int[VENTS];

    private static float marshy(float part, float lighter) { return Math.min(1.0f, part * 0.9f + lighter); }

    private static void vent(double x, double y, double z, int tint) {
        for (int at = 0; at < VENTS; at++) {
            if (ventLeft[at] > 0) continue;
            ventX[at] = x;
            ventY[at] = y;
            ventZ[at] = z;
            ventTint[at] = tint;
            ventLeft[at] = 5 + RANDOM.nextInt(8);
            ventWait[at] = 0;
            return;
        }
    }

    // small bubbles come first, the great one in the middle, and small ones after it
    private static void vents(ClientLevel level) {
        for (int at = 0; at < VENTS; at++) {
            if (ventLeft[at] == 0 || --ventWait[at] > 0) continue;
            ventLeft[at]--;
            ventWait[at] = 5 + RANDOM.nextInt(11);
            double x = ventX[at] + (RANDOM.nextDouble() - 0.5) * 0.7, z = ventZ[at] + (RANDOM.nextDouble() - 0.5) * 0.7;
            int bx = Mth.floor(x), by = Mth.floor(ventY[at]), bz = Mth.floor(z);
            if (!level.getFluidState(POS.set(bx, by, bz)).isSource() || !open(level, bx, by + 1, bz) || !Decals.room(Decals.CUBE)) continue;
            boolean great = ventLeft[at] == 3;
            float size = great ? 0.4f + RANDOM.nextFloat() * 0.12f : 0.12f + RANDOM.nextFloat() * 0.16f;
            int tint = ventTint[at];
            Decals.marshBubble(x, ventY[at], z, size, great ? 34 : 18 + RANDOM.nextInt(14), marshy((tint >> 16 & 255) / 255.0f, 0.18f), marshy((tint >> 8 & 255) / 255.0f, 0.2f), marshy((tint & 255) / 255.0f, 0.1f));
        }
    }

    private static void motes(ClientLevel level, Entity viewer, boolean overworld, float rain) {
        if (!Decals.room(Decals.MOTE)) return;
        int vx = Mth.floor(viewer.getX()), vy = Mth.floor(viewer.getEyeY()), vz = Mth.floor(viewer.getZ());
        String here = biome(level, POS.set(vx, vy, vz));
        float deep = Atmosphere.underground();
        if (HoneyduskOptions.caveDust() && overworld && deep > 0.4f) {
            for (int attempt = 0; attempt < 7 && Decals.room(Decals.MOTE); attempt++) {
                double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 20.0, y = viewer.getEyeY() + (RANDOM.nextDouble() - 0.5) * 8.0,
                        z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 20.0;
                if (!open(level, Mth.floor(x), Mth.floor(y), Mth.floor(z))) continue;
                boolean sculk = here.contains("deep_dark");
                if (sculk && attempt < 2) Decals.sparkle(x, y, z, 0.0f, 0.008f, 0.0f, 0.7f, 140 + RANDOM.nextInt(60), 0.4f, 0.95f, 0.92f, 0.8f, 0.0f);
                // dust shows only where a lamp shines through it, and glints in its warm light
                int lamp = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, POS.set(Mth.floor(x), Mth.floor(y), Mth.floor(z)));
                if (sculk || lamp < 4) continue;
                float bright = lamp / 15.0f;
                Decals.mote(Decals.CELL_SPARK, x, y, z, 0.001f, (RANDOM.nextFloat() - 0.65f) * 0.004f, 0.001f, 0.16f + RANDOM.nextFloat() * 0.14f, 150 + RANDOM.nextInt(90), 1.0f, 0.84f, 0.6f,
                        0.15f + 0.6f * bright * bright, true, 0.03f + RANDOM.nextFloat() * 0.03f);
            }
        }
        if (HoneyduskOptions.caveDust()) {
            for (int attempt = 0; attempt < 40 && Decals.room(Decals.MOTE); attempt++) {
                int x = vx + RANDOM.nextInt(25) - 12, y = vy + RANDOM.nextInt(11) - 6, z = vz + RANDOM.nextInt(25) - 12;
                var state = level.getBlockState(POS.set(x, y, z));
                if (state.isAir()) continue;
                boolean wakeful = state.is(Blocks.SCULK_CATALYST) || state.is(Blocks.SCULK_SHRIEKER) || state.is(Blocks.SCULK_SENSOR)
                        || state.is(Blocks.CALIBRATED_SCULK_SENSOR);
                if (!wakeful && !state.is(Blocks.SCULK) && !state.is(Blocks.SCULK_VEIN) || !open(level, x, y + 1, z)) continue;
                if (level.getMaxLocalRawBrightness(POS.set(x, y + 1, z)) > 8) continue;
                if (wakeful) {
                    for (int wisp = 0; wisp < 3; wisp++) {
                        Decals.sparkle(x + 0.2 + RANDOM.nextDouble() * 0.6, y + 0.9, z + 0.2 + RANDOM.nextDouble() * 0.6, (RANDOM.nextFloat() - 0.5f) * 0.008f,
                                0.014f + RANDOM.nextFloat() * 0.014f, (RANDOM.nextFloat() - 0.5f) * 0.008f, 0.8f + RANDOM.nextFloat() * 0.3f, 70 + RANDOM.nextInt(50),
                                0.36f, 0.92f, 0.96f, 1.0f, 0.16f);
                    }
                } else if (RANDOM.nextInt(3) != 0) {
                    double top = state.is(Blocks.SCULK_VEIN) ? y + 0.08 : y + 1.03;
                    // the veins shine in waves, as if something under them drew breath
                    Decals.sparkle(x + RANDOM.nextDouble(), top, z + RANDOM.nextDouble(), 0.0f, 0.001f, 0.0f, 0.7f + RANDOM.nextFloat() * 0.3f, 80 + RANDOM.nextInt(60), 0.3f, 0.88f, 0.96f, 1.0f, 0.0f);
                }
            }
        }
        if (HoneyduskOptions.lavaBubbles()) {
            for (int attempt = 0; attempt < 10 && Decals.room(Decals.CUBE); attempt++) {
                int x = vx + RANDOM.nextInt(25) - 12, z = vz + RANDOM.nextInt(25) - 12, y = vy + RANDOM.nextInt(9) - 6;
                var lava = level.getFluidState(POS.set(x, y, z));
                if (!lava.is(FluidTags.LAVA) || !open(level, x, y + 1, z)) continue;
                // the bubble is the lava's own colour, in the hue of the biome it lies in
                int hue = BiomeTints.lavaHue(POS);
                Decals.bubble(x + 0.15 + RANDOM.nextDouble() * 0.7, y + lava.getOwnHeight(), z + 0.15 + RANDOM.nextDouble() * 0.7, 0.32f + RANDOM.nextFloat() * 0.36f,
                        22 + RANDOM.nextInt(20), (hue >> 16 & 255) / 255.0f, 0.8f * (hue >> 8 & 255) / 255.0f, 0.5f * (hue & 255) / 255.0f);
            }
        }
        if (HoneyduskOptions.marshLife()) {
            for (int attempt = 0; attempt < 6; attempt++) {
                int x = vx + RANDOM.nextInt(29) - 14, z = vz + RANDOM.nextInt(29) - 14, y = vy + RANDOM.nextInt(9) - 6;
                var water = level.getFluidState(POS.set(x, y, z));
                if (!water.isSource() || !water.is(FluidTags.WATER) || !open(level, x, y + 1, z)) continue;
                var biome = level.getBiome(POS).value();
                if (!WaterMurk.marsh(biome)) continue;
                int tint = WaterMurk.at(POS);
                float r = (tint >> 16 & 255) / 255.0f, g = (tint >> 8 & 255) / 255.0f, b = (tint & 255) / 255.0f;
                double px = x + 0.15 + RANDOM.nextDouble() * 0.7, pz = z + 0.15 + RANDOM.nextDouble() * 0.7, surface = y + water.getOwnHeight();
                int comes = RANDOM.nextInt(12);
                if (comes < 2) vent(px, surface, pz, tint);
                else if (comes < 7) {
                    // a slow bubble of marsh gas, a shade lighter than the murk it rises from
                    if (Decals.room(Decals.CUBE)) Decals.marshBubble(px, surface, pz, 0.1f + RANDOM.nextFloat() * 0.12f, 46 + RANDOM.nextInt(40), marshy(r, 0.14f), marshy(g, 0.15f), marshy(b, 0.08f));
                } else {
                    // a patch of scum that spreads slowly and drifts
                    double angle = RANDOM.nextDouble() * Math.PI * 2.0;
                    int scum = Decals.foam(px, surface + 0.012, pz, 0.5f + RANDOM.nextFloat() * 0.5f, 220 + RANDOM.nextInt(140), r * 0.8f + 0.12f, g + 0.16f, b * 0.6f + 0.04f, 0.6f);
                    Decals.drift(scum, (float) (Math.cos(angle) * 0.004), (float) (Math.sin(angle) * 0.004));
                    Decals.turn(scum, RANDOM.nextInt(4));
                }
            }
        }
        if (HoneyduskOptions.endMotes() && level.dimension() == Level.END) {
            // pale violet dust hangs over the islands and shines in waves, a few grains of it green as the eyes of the place
            for (int grain = 0; grain < 2 && Decals.room(Decals.MOTE); grain++) {
                double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 26.0, y = viewer.getEyeY() + (RANDOM.nextDouble() - 0.4) * 11.0,
                        z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 26.0;
                if (!open(level, Mth.floor(x), Mth.floor(y), Mth.floor(z))) continue;
                boolean pearl = RANDOM.nextInt(6) == 0;
                Decals.sparkle(x, y, z, 0.004f, 0.005f, -0.003f, 0.6f + RANDOM.nextFloat() * 0.4f, 200 + RANDOM.nextInt(140), pearl ? 0.6f : 0.86f, pearl ? 1.0f : 0.68f, pearl ? 0.86f : 1.0f, 1.0f, 0.0f);
            }
            // chorus plants are remembered as they come to notice, and shed their petals
            for (int attempt = 0; attempt < 32; attempt++) {
                int x = vx + RANDOM.nextInt(33) - 16, y = vy + RANDOM.nextInt(19) - 7, z = vz + RANDOM.nextInt(33) - 16;
                var state = level.getBlockState(POS.set(x, y, z));
                if (!state.is(Blocks.CHORUS_FLOWER) && !state.is(Blocks.CHORUS_PLANT)) continue;
                long place = BlockPos.asLong(x, y, z);
                if (!CHORUS.contains(place)) {
                    if (CHORUS.size() >= 96) CHORUS.removeLong(RANDOM.nextInt(CHORUS.size()));
                    CHORUS.add(place);
                }
            }
            if (!CHORUS.isEmpty() && RANDOM.nextFloat() < Math.min(0.3f, 0.05f + CHORUS.size() * 0.008f)) {
                int at = RANDOM.nextInt(CHORUS.size());
                long place = CHORUS.getLong(at);
                int x = BlockPos.getX(place), y = BlockPos.getY(place), z = BlockPos.getZ(place);
                var state = level.getBlockState(POS.set(x, y, z));
                if (!state.is(Blocks.CHORUS_FLOWER) && !state.is(Blocks.CHORUS_PLANT) || Mth.lengthSquared(x - vx, y - vy, z - vz) > 576.0) CHORUS.removeLong(at);
                else {
                    // off one of its sides, as another stem mostly stands below
                    double angle = RANDOM.nextDouble() * Math.PI * 2.0, px = x + 0.5 + Math.cos(angle) * 0.75, pz = z + 0.5 + Math.sin(angle) * 0.75;
                    if (open(level, Mth.floor(px), y, Mth.floor(pz))) Decals.falling(px, y + 0.5, pz, RANDOM.nextInt(3) == 0 ? Decals.CELL_PETAL : Decals.CELL_PETALS, 0.86f, 0.74f, 1.0f);
                }
            }
        }
        if (HoneyduskOptions.shiningOres()) {
            for (int attempt = 0; attempt < 160; attempt++) {
                int x = vx + RANDOM.nextInt(21) - 10, y = vy + RANDOM.nextInt(13) - 6, z = vz + RANDOM.nextInt(21) - 10;
                var state = level.getBlockState(POS.set(x, y, z));
                if (state.isAir() || Gems.of(state.getBlock()) == null) continue;
                long place = BlockPos.asLong(x, y, z);
                if (!ORES.contains(place)) {
                    if (ORES.size() >= 192) ORES.removeLong(RANDOM.nextInt(ORES.size()));
                    ORES.add(place);
                }
            }
            // single gems twinkle all the time, and now and then the light runs over a whole vein
            if (!ORES.isEmpty() && RANDOM.nextFloat() < Math.min(0.3f, ORES.size() * 0.014f)) twinkle(level, vx, vy, vz);
            if (!ORES.isEmpty() && RANDOM.nextFloat() < Math.min(0.09f, 0.03f + ORES.size() * 0.002f)) sweep(level, vx, vy, vz);
        }
        if (HoneyduskOptions.portalMotes()) {
            // portals come to notice as blocks around are looked over at random, and are remembered
            for (int attempt = 0; attempt < 32; attempt++) {
                int x = vx + RANDOM.nextInt(25) - 12, y = vy + RANDOM.nextInt(13) - 6, z = vz + RANDOM.nextInt(25) - 12;
                var state = level.getBlockState(POS.set(x, y, z));
                if (!state.is(Blocks.NETHER_PORTAL) && !state.is(Blocks.END_PORTAL) && !state.is(Blocks.END_GATEWAY)) continue;
                long place = BlockPos.asLong(x, y, z);
                if (!PORTALS.contains(place)) {
                    if (PORTALS.size() >= 96) PORTALS.removeLong(RANDOM.nextInt(PORTALS.size()));
                    PORTALS.add(place);
                }
            }
            for (int mote = 0; mote < 3 && !PORTALS.isEmpty() && Decals.room(Decals.MOTE); mote++) {
                int at = RANDOM.nextInt(PORTALS.size());
                long place = PORTALS.getLong(at);
                int x = BlockPos.getX(place), y = BlockPos.getY(place), z = BlockPos.getZ(place);
                var state = level.getBlockState(POS.set(x, y, z));
                boolean nether = state.is(Blocks.NETHER_PORTAL), end = state.is(Blocks.END_PORTAL);
                if (!nether && !end && !state.is(Blocks.END_GATEWAY) || Mth.lengthSquared(x - vx, y - vy, z - vz) > 576.0) {
                    PORTALS.removeLong(at);
                    continue;
                }
                if (nether) {
                    // violet motes are drawn in from the air around and go down the portal's middle like water down a drain
                    boolean alongX = state.getValue(net.minecraft.world.level.block.NetherPortalBlock.AXIS) == net.minecraft.core.Direction.Axis.X;
                    int stepX = alongX ? 1 : 0, stepZ = 1 - stepX, back = 0, on = 0, low = 0, high = 0;
                    while (back < 21 && level.getBlockState(POS.set(x - stepX * (back + 1), y, z - stepZ * (back + 1))).is(Blocks.NETHER_PORTAL)) back++;
                    while (on < 21 && level.getBlockState(POS.set(x + stepX * (on + 1), y, z + stepZ * (on + 1))).is(Blocks.NETHER_PORTAL)) on++;
                    while (low < 21 && level.getBlockState(POS.set(x, y - low - 1, z)).is(Blocks.NETHER_PORTAL)) low++;
                    while (high < 21 && level.getBlockState(POS.set(x, y + high + 1, z)).is(Blocks.NETHER_PORTAL)) high++;
                    float reach = 1.0f + Math.max(back + on, low + high) * 0.5f, angle = RANDOM.nextFloat() * Mth.TWO_PI, out = reach * (0.7f + RANDOM.nextFloat() * 0.7f), hue = RANDOM.nextFloat();
                    float before = (RANDOM.nextBoolean() ? 1.0f : -1.0f) * (0.35f + RANDOM.nextFloat() * 1.7f);
                    Decals.whirl(x + 0.5 + (on - back) * 0.5 * stepX, y + 0.5 + (high - low) * 0.5, z + 0.5 + (on - back) * 0.5 * stepZ, alongX, Mth.cos(angle) * out, Mth.sin(angle) * out, before,
                            0.6f + RANDOM.nextFloat() * 0.5f, 44 + RANDOM.nextInt(30), 0.7f + 0.3f * hue, 0.36f + 0.3f * hue, 1.0f);
                } else if (RANDOM.nextInt(4) != 0) {
                    continue;
                } else if (end) {
                    // pale sparks rise out of the dark of the portal, twinkling as they go
                    Decals.sparkle(x + RANDOM.nextDouble(), y + 0.8, z + RANDOM.nextDouble(), 0.0f, 0.006f + RANDOM.nextFloat() * 0.018f, 0.0f,
                            0.5f + RANDOM.nextFloat() * 0.5f, 60 + RANDOM.nextInt(60), 0.62f, 1.0f, 0.88f, 1.0f, 0.1f + RANDOM.nextFloat() * 0.12f);
                } else {
                    // a gateway sheds slow magenta motes all around
                    Decals.sparkle(x + 0.5 + (RANDOM.nextDouble() - 0.5) * 1.4, y + 0.5 + (RANDOM.nextDouble() - 0.5) * 1.4,
                            z + 0.5 + (RANDOM.nextDouble() - 0.5) * 1.4, (RANDOM.nextFloat() - 0.5f) * 0.03f, (RANDOM.nextFloat() - 0.5f) * 0.03f,
                            (RANDOM.nextFloat() - 0.5f) * 0.03f, 0.7f, 60 + RANDOM.nextInt(40), 1.0f, 0.5f, 0.94f, 1.0f, 0.1f);
                }
            }
        }
        if (!overworld || deep > 0.5f) return;
        boolean night = Atmosphere.sunHeight() < -0.1f;
        if (HoneyduskOptions.fireflies() && night && rain < 0.2f && RANDOM.nextInt(2) == 0) {
            int x = vx + RANDOM.nextInt(33) - 16, z = vz + RANDOM.nextInt(33) - 16;
            String biome = biome(level, POS.set(x, vy, z));
            boolean lively = biome.contains("swamp") || biome.contains("jungle") || biome.contains("lush");
            if (lively || (biome.contains("forest") || biome.contains("meadow") || biome.contains("taiga")) && RANDOM.nextInt(3) == 0) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(top - viewer.getY()) < 12.0) {
                    double y = top + 0.5 + RANDOM.nextDouble() * 2.2;
                    if (open(level, x, Mth.floor(y), z)) Decals.firefly(x + 0.5, y, z + 0.5, top, 240 + RANDOM.nextInt(200));
                }
            }
        }
        if (HoneyduskOptions.sandstorms() && (here.contains("desert") || here.contains("badlands"))) {
            boolean red = here.contains("badlands");
            blow(level, viewer, storm(level, rain), false, red ? 0.9f : 1.0f, red ? 0.55f : 0.93f, red ? 0.33f : 0.72f);
        }
        if (HoneyduskOptions.biomeAtmosphere() && snowy(here)) blow(level, viewer, storm(level, rain) * 0.7f, true, 0.88f, 0.94f, 1.0f);
    }

    // how hard the sand blows, from a light sweep over the ground to a storm of one and more
    static float storm(Level level, float rain) { return Math.max(0.0f, Wind.strength(level) - 0.3f) * 1.4f + rain * 1.2f; }

    private static boolean snowy(String biome) {
        return biome.contains("snowy") || biome.contains("frozen") || biome.contains("ice_spikes") || biome.contains("jagged") || biome.equals("grove");
    }

    // loose sand or snow that the wind carries low over the ground
    private static void blow(ClientLevel level, Entity viewer, float storm, boolean snow, float r, float g, float b) {
        if (storm <= 0.02f) return;
        float windX = Mth.cos(Wind.heading(level)), windZ = Mth.sin(Wind.heading(level));
        int color = Math.round(r * 255.0f) << 16 | Math.round(g * 255.0f) << 8 | Math.round(b * 255.0f);
        for (int ribbon = (int) (storm * 5.0f + 0.5f + RANDOM.nextFloat()); ribbon > 0 && Drifts.room(); ribbon--) {
            boolean aloft = RANDOM.nextFloat() < storm - 0.45f;
            double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 36.0 - windX * 6.0, z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 36.0 - windZ * 6.0;
            // the ground lets go of it where a gust passes
            float gust = Gusts.at(x, z);
            if (RANDOM.nextFloat() > 0.12f + gust + storm * 0.4f) continue;
            double top = looseTop(level, viewer, snow, x, z);
            if (Double.isNaN(top)) continue;
            double up = aloft ? 0.3 + RANDOM.nextDouble() * RANDOM.nextDouble() * (1.0 + storm * 4.0) : 0.0;
            Drifts.add(level, x, top + up, z, aloft, snow, (aloft ? 0.34f : 0.2f) + storm * 0.2f + gust * 0.12f, Math.min(1.0f, 0.55f + storm * 0.4f), color);
        }
        // snow snakes over the ground in low veils, bright ones and blue ones in turn
        for (int veil = snow ? (int) (storm * 4.0f + RANDOM.nextFloat()) : 0; veil > 0 && Decals.room(Decals.MOTE); veil--) {
            double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 40.0 - windX * 5.0, z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 40.0 - windZ * 5.0;
            double top = looseTop(level, viewer, true, x, z);
            if (Double.isNaN(top)) continue;
            float tall = 0.35f + RANDOM.nextFloat() * 0.5f, pale = RANDOM.nextInt(3) == 0 ? 0.76f : 1.0f, speed = 0.16f + storm * 0.16f + RANDOM.nextFloat() * 0.06f, wide = 2.2f + RANDOM.nextFloat() * 3.4f;
            if (Decals.barred(level, x, top + tall * 0.3, z, windX, windZ, wide * 0.5f + speed * Decals.DIES, 1.9)) continue;
            Decals.bank(x, top + tall * 0.3, z, windX * speed, 0.001f, windZ * speed, wide, tall, 34 + RANDOM.nextInt(30), r * pale, g * (pale + 1.0f) * 0.5f, b,
                    0.3f + 0.3f * Math.min(1.0f, storm));
        }
        if (storm > 0.35f && RANDOM.nextFloat() < storm * 0.6f && Decals.room(Decals.MOTE)) {
            // a wall of dust rolling by, its foot on the ground
            double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 60.0 - windX * 10.0, z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 60.0 - windZ * 10.0;
            double top = looseTop(level, viewer, snow, x, z);
            if (!Double.isNaN(top)) {
                float tall = 3.0f + RANDOM.nextFloat() * 4.0f;
                Decals.bank(x, top + tall * 0.25, z, windX * (0.12f + storm * 0.12f), 0.003f, windZ * (0.12f + storm * 0.12f), 9.0f + RANDOM.nextFloat() * 9.0f, tall,
                        70 + RANDOM.nextInt(50), r, g, b, 0.14f + 0.18f * Math.min(1.0f, storm));
            }
        }
    }

    // how high the ground lies there, or NaN where nothing on it is loose
    static double looseTop(ClientLevel level, Entity viewer, boolean snow, double x, double z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        if (snow) {
            if (Math.abs(top - viewer.getY()) > 10.0) return Double.NaN;
            var cover = level.getBlockState(POS.set(Mth.floor(x), top, Mth.floor(z)));
            if (cover.is(Blocks.SNOW)) return top + cover.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) * 0.125;
            var ground = level.getBlockState(POS.set(Mth.floor(x), top - 1, Mth.floor(z)));
            return ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.SNOW) || ground.is(Blocks.POWDER_SNOW) ? top : Double.NaN;
        }
        return Math.abs(top - viewer.getY()) > 10.0 || !level.getBlockState(POS.set(Mth.floor(x), top - 1, Mth.floor(z))).is(BlockTags.SAND)
                && !level.getBlockState(POS).is(BlockTags.TERRACOTTA) ? Double.NaN : top;
    }

    private static void litter(ClientLevel level, Entity viewer) {
        if (!HoneyduskOptions.leafLitter() || !Decals.room(Decals.PETAL) || RANDOM.nextInt(2) != 0) return;
        int x = Mth.floor(viewer.getX()) + RANDOM.nextInt(33) - 16, z = Mth.floor(viewer.getZ()) + RANDOM.nextInt(33) - 16;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(top - viewer.getY()) > 10.0 || !level.getBlockState(POS.set(x, top, z)).isAir()) return;
        var ground = level.getBlockState(POS.set(x, top - 1, z));
        if (!ground.getFluidState().isEmpty() || !ground.isCollisionShapeFullBlock(level, POS)) return;
        for (int y = top + 2; y < top + 9; y++) {
            var crown = level.getBlockState(POS.set(x, y, z));
            if (!crown.is(BlockTags.LEAVES)) continue;
            double px = x + 0.15 + RANDOM.nextDouble() * 0.7, pz = z + 0.15 + RANDOM.nextDouble() * 0.7;
            int slot;
            if (petalCrown(crown)) {
                slot = Decals.add(Decals.PETAL, RANDOM.nextInt(3) == 0 ? Decals.CELL_PETAL : Decals.CELL_PETALS, px, top + 0.012, pz, 1.0f, 1.0f,
                        700 + RANDOM.nextInt(280), 1.0f, 1.0f, 1.0f, 1.0f);
            } else {
                // a leaf on the ground has dried a little: its colour leans to brown
                int tint = leafTint(level, crown, POS.set(x, y, z));
                float dry = 0.25f + RANDOM.nextFloat() * 0.45f;
                slot = Decals.add(Decals.PETAL, Decals.CELL_LEAF, px, top + 0.012, pz, 1.0f, 1.0f, 700 + RANDOM.nextInt(280),
                        Mth.lerp(dry, (tint >> 16 & 255) / 255.0f, 0.62f), Mth.lerp(dry, (tint >> 8 & 255) / 255.0f, 0.42f), Mth.lerp(dry, (tint & 255) / 255.0f, 0.2f), 1.0f);
            }
            Decals.turn(slot, RANDOM.nextInt(4));
            return;
        }
    }

    private static boolean petalCrown(BlockState state) { return state.is(Blocks.CHERRY_LEAVES); }

    private static int leafTint(ClientLevel level, BlockState state, BlockPos pos) {
        if (state.is(Blocks.BIRCH_LEAVES)) return 0x80A755;
        if (state.is(Blocks.SPRUCE_LEAVES)) return 0x619961;
        if (state.is(Blocks.MANGROVE_LEAVES)) return 0x92C648;
        // a crown the game does not tint has its colour in its own picture
        if (Minecraft.getInstance().getBlockColors().getTintSource(state, 0) == null) return Cut.of(state).tone;
        return level.getBiome(pos).value().getFoliageColor() & 0xFFFFFF;
    }

    // a leaf or petal of this crown lets go here
    static void shed(ClientLevel level, net.minecraft.world.level.block.state.BlockState state, BlockPos pos, double px, double py, double pz) {
        int leaf;
        if (petalCrown(state)) leaf = Decals.falling(px, py, pz, RANDOM.nextInt(3) == 0 ? Decals.CELL_PETAL : Decals.CELL_PETALS, 1.0f, 1.0f, 1.0f);
        else {
            int tint = leafTint(level, state, pos);
            leaf = Decals.falling(px, py, pz, Decals.CELL_LEAF, (tint >> 16 & 255) / 280.0f, (tint >> 8 & 255) / 280.0f, (tint & 255) / 280.0f);
        }
        // inside a crown it is dark, the leaf takes the light from beside it
        if (leaf >= 0) Decals.lit(leaf, Shards.lightRound(level, pos));
    }

    // the undersides of the crowns round the viewer
    private static final it.unimi.dsi.fastutil.longs.LongArrayList CROWNS = new it.unimi.dsi.fastutil.longs.LongArrayList();
    private static final int MOST_CROWNS = 160, SHAKEN = 7;

    // when a gust goes through a wood its crowns let go of whole flights of leaves, one tree after another as it passes
    private static void crowns(ClientLevel level, Entity viewer) {
        int x = Mth.floor(viewer.getX()) + RANDOM.nextInt(33) - 16, z = Mth.floor(viewer.getZ()) + RANDOM.nextInt(33) - 16, y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        if (level.getBlockState(POS.set(x, y, z)).is(BlockTags.LEAVES)) {
            int foot = y - 12;
            do y--; while (y > foot && level.getBlockState(POS.set(x, y, z)).is(BlockTags.LEAVES));
            if (level.getBlockState(POS.set(x, y, z)).isAir()) {
                if (CROWNS.size() >= MOST_CROWNS) CROWNS.removeLong(RANDOM.nextInt(CROWNS.size()));
                CROWNS.add(BlockPos.asLong(x, y + 1, z));
            }
        }
        float hard = Math.min(1.0f, Wind.strength(level) * 1.8f);
        for (int tries = 0; tries < SHAKEN && !CROWNS.isEmpty(); tries++) {
            int at = RANDOM.nextInt(CROWNS.size());
            long place = CROWNS.getLong(at);
            x = BlockPos.getX(place);
            y = BlockPos.getY(place);
            z = BlockPos.getZ(place);
            float gust = Gusts.at(x + 0.5, z + 0.5);
            if (RANDOM.nextFloat() > gust * gust * 0.45f * hard) continue;
            var state = level.getBlockState(POS.set(x, y, z));
            if (!state.is(BlockTags.LEAVES) || Mth.lengthSquared(x - viewer.getX(), 0.0, z - viewer.getZ()) > 484.0) CROWNS.removeLong(at);
            else shed(level, state, POS.set(x, y, z), x + RANDOM.nextDouble(), y - 0.1, z + RANDOM.nextDouble());
        }
    }

    private static void fallingLeaf(ClientLevel level, Entity viewer, int x, int z) {
        int y = Mth.floor(viewer.getY()) + RANDOM.nextInt(14) - 2;
        var state = level.getBlockState(POS.set(x, y, z));
        if (!state.is(BlockTags.LEAVES) || !level.getBlockState(POS.set(x, y - 1, z)).isAir()) return;
        double px = x + RANDOM.nextDouble(), pz = z + RANDOM.nextDouble();
        // a crown lets go of a leaf now and then in still air, and of a whole flight of them when a gust shakes it
        float shaken = Gusts.at(px, pz) * Math.min(1.0f, Wind.strength(level) * 1.8f);
        if (petalCrown(state)) {
            if (RANDOM.nextFloat() < 0.2f + 0.8f * shaken) {
                Decals.falling(px, y - 0.1, pz, RANDOM.nextInt(3) == 0 ? Decals.CELL_PETAL : Decals.CELL_PETALS, 1.0f, 1.0f, 1.0f);
            }
        } else if (RANDOM.nextFloat() < 0.08f + 0.6f * shaken) {
            int tint = leafTint(level, state, POS.set(x, y, z));
            Decals.falling(px, y - 0.1, pz, Decals.CELL_LEAF, (tint >> 16 & 255) / 255.0f, (tint >> 8 & 255) / 255.0f, (tint & 255) / 255.0f);
        }
    }

    private static void petals(ClientLevel level, Entity viewer) {
        if (!HoneyduskOptions.floatingPetals()) return;
        if (RANDOM.nextInt(10) == 0) {
            int floating = Decals.pick(Decals.PETAL, RANDOM);
            if (floating >= 0 && Decals.surfaceAt(Decals.x(floating), Decals.y(floating), Decals.z(floating))) {
                Decals.ring(Decals.x(floating), Decals.y(floating), Decals.z(floating), 0.3f, 1.4f, 32, 0.5f);
            }
        }
        for (int attempt = 0; attempt < 2 && Decals.room(Decals.PETAL); attempt++) {
            int x = Mth.floor(viewer.getX()) + RANDOM.nextInt(29) - 14;
            int z = Mth.floor(viewer.getZ()) + RANDOM.nextInt(29) - 14;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - viewer.getY()) > 16.0 || !level.getFluidState(POS.set(x, top - 1, z)).is(FluidTags.WATER)) continue;
            BlockState crown = null;
            int crownX = x, crownY = top, crownZ = z;
            for (int look = 0; look < 3 && crown == null; look++) {
                int cx = x + (look == 0 ? 0 : RANDOM.nextInt(5) - 2), cz = z + (look == 0 ? 0 : RANDOM.nextInt(5) - 2);
                for (int cy = top; cy < top + 12; cy++) {
                    var state = level.getBlockState(POS.set(cx, cy, cz));
                    if (state.is(BlockTags.LEAVES)) {
                        crown = state;
                        crownX = cx;
                        crownY = cy;
                        crownZ = cz;
                        break;
                    }
                }
            }
            if (crown == null || !petalCrown(crown) && RANDOM.nextInt(3) != 0) continue;
            double surface = top - 1 + level.getFluidState(POS.set(x, top - 1, z)).getHeight(level, POS) + 0.012;
            int cell;
            float red, green, blue;
            if (petalCrown(crown)) {
                cell = RANDOM.nextInt(3) == 0 ? Decals.CELL_PETAL : Decals.CELL_PETALS;
                var tint = RANDOM.nextInt(6) == 0 ? PALE : PETAL;
                red = tint[0];
                green = tint[1];
                blue = tint[2];
            } else {
                cell = Decals.CELL_LEAF;
                int tint = leafTint(level, crown, POS.set(crownX, crownY, crownZ));
                red = (tint >> 16 & 255) / 255.0f;
                green = (tint >> 8 & 255) / 255.0f;
                blue = (tint & 255) / 255.0f;
            }
            double px = x + 0.15 + RANDOM.nextDouble() * 0.7, pz = z + 0.15 + RANDOM.nextDouble() * 0.7;
            int slot = Decals.add(Decals.PETAL, cell, px, surface, pz, 1.0f, 1.0f, 1200 + RANDOM.nextInt(1200), red, green, blue, 1.0f);
            Decals.turn(slot, RANDOM.nextInt(4));
            if (slot >= 0) Decals.ring(px, surface, pz, 0.3f, 1.5f, 30, 0.5f);
        }
    }

    private static long mistAsked = Long.MIN_VALUE / 2;

    public static void testMist(Level level) { mistAsked = level.getGameTime(); }

    private static void mist(ClientLevel level, Entity viewer, float rain) {
        if (!HoneyduskOptions.morningMist()) return;
        double asked = level.getGameTime() - mistAsked;
        float trial = asked >= 0.0 && asked < 1200.0 ? (float) Math.min(1.0, Math.min(asked / 40.0, (1200.0 - asked) / 200.0)) : 0.0f;
        float thick = Math.max(Atmosphere.morning(), trial) * (1.0f - Math.min(1.0f, rain * 2.0f));
        if (thick <= 0.02f) return;
        float windX = Wind.x(level) * 0.03f, windZ = Wind.z(level) * 0.03f;
        // blue-grey in the half light, warming to cream as the sun comes over the land
        float sun = Math.clamp(Atmosphere.sunHeight() * 4.0f + 0.3f, 0.0f, 1.0f);
        float red = 0.78f + 0.22f * sun, green = 0.84f + 0.12f * sun, blue = 1.0f - 0.1f * sun;
        for (int attempt = 0; attempt < 4 && Decals.room(Decals.MOTE); attempt++) {
            if (RANDOM.nextFloat() > 0.12f + thick * 0.22f) continue;
            int x = Mth.floor(viewer.getX()) + RANDOM.nextInt(72) - 36, z = Mth.floor(viewer.getZ()) + RANDOM.nextInt(72) - 36;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (Math.abs(top - viewer.getY()) > 20.0) continue;
            if (level.getBlockState(POS.set(x, top - 1, z)).is(BlockTags.LEAVES)) continue;
            boolean water = level.getFluidState(POS.set(x, top - 1, z)).is(FluidTags.WATER);
            // over water everywhere, over land only where it lies low, and thinner
            if (!water && (top > level.getSeaLevel() + 3 || RANDOM.nextInt(3) != 0)) continue;
            // a bank lies on the surface, its lower part sunk out of sight, so its foot is level
            float wide = 11.0f + RANDOM.nextFloat() * 9.0f, tall = 2.6f + RANDOM.nextFloat() * 2.2f;
            Decals.bank(x + RANDOM.nextDouble(), top + tall * 0.22 + RANDOM.nextDouble() * 0.5, z + RANDOM.nextDouble(), windX, 0.0004f, windZ, wide, tall,
                    300 + RANDOM.nextInt(200), red, green, blue, (0.11f + RANDOM.nextFloat() * 0.07f) * (0.35f + 0.65f * thick));
        }
    }
}
