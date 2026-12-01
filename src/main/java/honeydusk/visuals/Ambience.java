package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

public final class Ambience {
    private static final Random RANDOM = new Random();
    private static final int RADIUS = 16;
    private static final int TRIES = 8;
    private static final int ENTITY_SCAN = 256;
    // petal tint: white, as the petal pictures carry their own two pinks, and the rare paler one
    private static final float[] PETAL = {1.0f, 1.0f, 1.0f}, PALE = {1.0f, 0.94f, 0.96f};
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    // the entities that were in water a tick ago, and the ones that are now
    private static it.unimi.dsi.fastutil.ints.IntOpenHashSet wet = new it.unimi.dsi.fastutil.ints.IntOpenHashSet(),
            nowWet = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

    // a rain asked for by hand falls for this many ticks
    private static final int ASKED_RAIN = 600;
    private static long rainAsked = Long.MIN_VALUE / 2;

    private Ambience() {}

    public static void tick(Minecraft game) {
        var level = game.level;
        var viewer = game.getCameraEntity();
        if (level == null || viewer == null) {
            Decals.watch(null);
            return;
        }
        if (game.isPaused()) return;
        Decals.watch(level);
        boolean overworld = level.dimension() == Level.OVERWORLD;
        float rain = overworld ? Math.max(level.getRainLevel(1.0f), askedRain(level)) : 0.0f;
        Decals.tick(viewer, rain, Wind.x(level), Wind.z(level));
        Halos.tick(level, viewer);
        if (overworld) rain(level, viewer, rain);
        sendLater();
        movers(level, viewer);
        falls(level, viewer);
        strikes(level, viewer);
        var dry = wet;
        wet = nowWet;
        nowWet = dry;
        // the amount asked for is how many times a tick the air is filled, a part of a time by chance
        float amount = HoneyduskOptions.ambienceAmount();
        int times = (int) amount + (RANDOM.nextFloat() < amount - (int) amount ? 1 : 0);
        for (int time = 0; time < times; time++) fill(level, viewer, overworld, rain);
    }

    private static void fill(ClientLevel level, Entity viewer, boolean overworld, float rain) {
        motes(level, viewer, overworld, rain);
        if (!overworld) return;
        mist(level, viewer, rain);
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
        if (!here.getType().isSame(Fluids.WATER) || !level.getFluidState(POS.set(x, y + 1, z)).getType().isSame(Fluids.WATER)) return false;
        // the column above must be falling water, not the body of a lake
        if (level.getFluidState(POS.set(x, y + 1, z)).isSource() || !level.getFluidState(POS.set(x, y + 2, z)).getType().isSame(Fluids.WATER)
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
            if (state.getFluidState().isEmpty() && !state.isCollisionShapeFullBlock(level, POS)) open |= 1 << side;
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
            double surface = level.getFluidState(POS.set(x, y, z)).isSource() ? y + 0.9 : level.getFluidState(POS.set(x, y - 1, z)).isSource() ? y - 0.1 : y + 0.1;
            double cx = x + 0.5, cz = z + 0.5;
            // out through one of the open sides, a little to either hand of straight out
            int side = RANDOM.nextInt(SIDES.length);
            while ((open & 1 << side) == 0) side = (side + 1) % SIDES.length;
            double angle = Math.atan2(SIDES[side][1], SIDES[side][0]) + (RANDOM.nextDouble() - 0.5) * 2.0, out = 0.2 + RANDOM.nextDouble() * 0.5;
            Decals.puff(cx + Math.cos(angle) * out, surface, cz + Math.sin(angle) * out, 0.45f + RANDOM.nextFloat() * 0.5f, 16 + RANDOM.nextInt(16),
                    (float) (Math.cos(angle) * 0.025), (float) (Math.sin(angle) * 0.025));
            if (RANDOM.nextInt(2) == 0) {
                Decals.speck(cx + Math.cos(angle) * 0.3, surface + 0.15, cz + Math.sin(angle) * 0.3, surface, (float) (Math.cos(angle) * 0.07),
                        0.12f + RANDOM.nextFloat() * 0.14f, (float) (Math.sin(angle) * 0.07), 0.06f + RANDOM.nextFloat() * 0.05f);
            }
            if (RANDOM.nextInt(12) == 0) Decals.ring(cx, surface + 0.012, cz, 0.9f, 2.6f, 34, 0.45f);
            if (RANDOM.nextInt(6) == 0) {
                float size = 0.5f + RANDOM.nextFloat() * 0.4f;
                int foam = Decals.add(Decals.FOAM, Decals.CELL_FOAM + RANDOM.nextInt(2), cx + Math.cos(angle) * 0.9, surface + 0.012, cz + Math.sin(angle) * 0.9,
                        size, size * 1.5f, 70 + RANDOM.nextInt(40), 1.0f, 1.0f, 1.0f, 0.85f);
                Decals.drift(foam, (float) (Math.cos(angle) * 0.02), (float) (Math.sin(angle) * 0.02));
                Decals.turn(foam, RANDOM.nextInt(4));
            }
        }
    }

    // the ores noticed around the viewer, as packed block positions
    private static final it.unimi.dsi.fastutil.longs.LongArrayList ORES = new it.unimi.dsi.fastutil.longs.LongArrayList();

    // the lightning bolts that have already struck, by entity id
    private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet STRUCK = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

    private static void strikes(ClientLevel level, Entity viewer) {
        if (!HoneyduskOptions.lightningFlash()) return;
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

    private static int oreTint(String name) {
        if (!name.endsWith("_ore") && !name.equals("ancient_debris") && !name.contains("amethyst_cluster") && !name.startsWith("raw_")) return -1;
        if (name.contains("diamond")) return 0x8CF4FF;
        if (name.contains("emerald")) return 0x6CFF9C;
        if (name.contains("gold")) return 0xFFE06C;
        if (name.contains("redstone")) return 0xFF5A4C;
        if (name.contains("lapis")) return 0x6C8CFF;
        if (name.contains("copper")) return 0xFFA070;
        if (name.contains("iron")) return 0xFFD8B8;
        if (name.contains("quartz")) return 0xFFF4EC;
        if (name.contains("amethyst")) return 0xC89CFF;
        if (name.contains("debris")) return 0xFFB480;
        return name.contains("coal") ? 0xC8C8D0 : 0xFFFFFF;
    }

    private static boolean open(ClientLevel level, int x, int y, int z) {
        var state = level.getBlockState(POS.set(x, y, z));
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, POS).isEmpty();
    }

    private static void motes(ClientLevel level, Entity viewer, boolean overworld, float rain) {
        if (!Decals.room(Decals.MOTE)) return;
        int vx = Mth.floor(viewer.getX()), vy = Mth.floor(viewer.getEyeY()), vz = Mth.floor(viewer.getZ());
        String here = level.getBiome(POS.set(vx, vy, vz)).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        float deep = Atmosphere.underground();
        if (HoneyduskOptions.caveDust() && overworld && deep > 0.4f) {
            for (int attempt = 0; attempt < 2; attempt++) {
                double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 20.0, y = viewer.getEyeY() + (RANDOM.nextDouble() - 0.5) * 8.0,
                        z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 20.0;
                if (!open(level, Mth.floor(x), Mth.floor(y), Mth.floor(z))) continue;
                boolean sculk = here.contains("deep_dark");
                if (sculk) Decals.mote(Decals.CELL_GLOW, x, y, z, 0.0f, 0.008f, 0.0f, 0.16f, 140 + RANDOM.nextInt(60), 0.45f, 0.95f, 0.9f, 0.7f, true, 0.12f);
                else Decals.mote(Decals.CELL_DUST, x, y, z, 0.002f, -0.003f, 0.001f, 0.22f, 160 + RANDOM.nextInt(80), 0.8f, 0.76f, 0.68f, 0.45f, false, 0.0f);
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
                        Decals.mote(Decals.CELL_GLOW, x + 0.2 + RANDOM.nextDouble() * 0.6, y + 0.9, z + 0.2 + RANDOM.nextDouble() * 0.6, (RANDOM.nextFloat() - 0.5f) * 0.008f,
                                0.014f + RANDOM.nextFloat() * 0.014f, (RANDOM.nextFloat() - 0.5f) * 0.008f, 0.16f + RANDOM.nextFloat() * 0.1f, 70 + RANDOM.nextInt(50),
                                0.36f, 0.92f, 0.96f, 0.85f, true, 0.2f);
                    }
                } else if (RANDOM.nextInt(3) != 0) {
                    double top = state.is(Blocks.SCULK_VEIN) ? y + 0.08 : y + 1.03;
                    Decals.mote(Decals.CELL_SPARK, x + RANDOM.nextDouble(), top, z + RANDOM.nextDouble(), 0.0f, 0.0f, 0.0f, 0.14f + RANDOM.nextFloat() * 0.12f,
                            30 + RANDOM.nextInt(30), 0.3f, 0.86f, 0.94f, 0.9f, true, 0.0f);
                }
            }
        }
        if (HoneyduskOptions.lavaBubbles()) {
            for (int attempt = 0; attempt < 10 && Decals.room(Decals.CUBE); attempt++) {
                int x = vx + RANDOM.nextInt(25) - 12, z = vz + RANDOM.nextInt(25) - 12, y = vy + RANDOM.nextInt(9) - 6;
                var lava = level.getFluidState(POS.set(x, y, z));
                if (!lava.getType().isSame(Fluids.LAVA) || !open(level, x, y + 1, z)) continue;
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
                if (!water.isSource() || !water.getType().isSame(Fluids.WATER) || !open(level, x, y + 1, z)) continue;
                var biome = level.getBiome(POS).value();
                if (!WaterMurk.marsh(biome)) continue;
                int tint = WaterMurk.at(POS);
                float r = (tint >> 16 & 255) / 255.0f, g = (tint >> 8 & 255) / 255.0f, b = (tint & 255) / 255.0f;
                double px = x + 0.15 + RANDOM.nextDouble() * 0.7, pz = z + 0.15 + RANDOM.nextDouble() * 0.7, surface = y + water.getOwnHeight();
                if (RANDOM.nextInt(3) != 0) {
                    // a slow bubble of marsh gas, a shade lighter than the murk it rises from
                    if (Decals.room(Decals.CUBE)) {
                        Decals.marshBubble(px, surface, pz, 0.16f + RANDOM.nextFloat() * 0.2f, 46 + RANDOM.nextInt(40), r * 0.9f + 0.12f, g * 0.9f + 0.13f, b * 0.9f + 0.07f);
                    }
                } else {
                    // a patch of scum that spreads slowly and drifts
                    float size = 0.7f + RANDOM.nextFloat() * 0.7f;
                    double angle = RANDOM.nextDouble() * Math.PI * 2.0;
                    int scum = Decals.add(Decals.FOAM, Decals.CELL_FOAM + RANDOM.nextInt(2), px, surface + 0.012, pz, size, size * 1.35f, 220 + RANDOM.nextInt(140),
                            r * 0.8f + 0.12f, g + 0.16f, b * 0.6f + 0.04f, 0.7f);
                    Decals.drift(scum, (float) (Math.cos(angle) * 0.004), (float) (Math.sin(angle) * 0.004));
                    Decals.turn(scum, RANDOM.nextInt(4));
                }
            }
        }
        if (HoneyduskOptions.endMotes() && level.dimension() == Level.END) {
            // pale violet motes hang over the islands, and petals drift down from chorus plants
            double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 28.0, y = viewer.getEyeY() + (RANDOM.nextDouble() - 0.4) * 12.0,
                    z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 28.0;
            if (open(level, Mth.floor(x), Mth.floor(y), Mth.floor(z))) {
                Decals.mote(Decals.CELL_GLOW, x, y, z, 0.004f, 0.003f, -0.003f, 0.16f, 160 + RANDOM.nextInt(100), 0.74f, 0.6f, 1.0f, 0.75f, true, 0.07f);
            }
            for (int attempt = 0; attempt < 24; attempt++) {
                int bx = vx + RANDOM.nextInt(25) - 12, by = vy + RANDOM.nextInt(17) - 6, bz = vz + RANDOM.nextInt(25) - 12;
                var state = level.getBlockState(POS.set(bx, by, bz));
                if (!state.is(Blocks.CHORUS_FLOWER) && !state.is(Blocks.CHORUS_PLANT)) continue;
                Decals.mote(bx + RANDOM.nextDouble(), by - 0.1, bz + RANDOM.nextDouble(), (RANDOM.nextFloat() - 0.5f) * 0.012f, -0.012f,
                        (RANDOM.nextFloat() - 0.5f) * 0.012f, 0.07f, 90 + RANDOM.nextInt(60), 0.92f, 0.62f, 0.95f, 0.9f, false, 0.0f);
                break;
            }
        }
        if (HoneyduskOptions.shiningOres()) {
            for (int attempt = 0; attempt < 160; attempt++) {
                int x = vx + RANDOM.nextInt(21) - 10, y = vy + RANDOM.nextInt(13) - 6, z = vz + RANDOM.nextInt(21) - 10;
                var state = level.getBlockState(POS.set(x, y, z));
                if (state.isAir() || oreTint(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()) < 0) continue;
                long place = BlockPos.asLong(x, y, z);
                if (!ORES.contains(place)) {
                    if (ORES.size() >= 192) ORES.removeLong(RANDOM.nextInt(ORES.size()));
                    ORES.add(place);
                }
            }
            int glints = Math.min(8, (int) (ORES.size() / 14.0f + RANDOM.nextFloat()));
            for (int glint = 0; glint < glints && !ORES.isEmpty() && Decals.room(Decals.MOTE); glint++) {
                int at = RANDOM.nextInt(ORES.size());
                long place = ORES.getLong(at);
                int x = BlockPos.getX(place), y = BlockPos.getY(place), z = BlockPos.getZ(place);
                var state = level.getBlockState(POS.set(x, y, z));
                int tint = state.isAir() ? -1 : oreTint(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
                if (tint < 0 || Mth.lengthSquared(x - vx, y - vy, z - vz) > 400.0) {
                    ORES.removeLong(at);
                    continue;
                }
                // one of the faces that stand open, begun at a random one
                var sides = net.minecraft.core.Direction.values();
                net.minecraft.core.Direction side = null;
                for (int turn = RANDOM.nextInt(6), tried = 0; tried < 6 && side == null; tried++) {
                    var one = sides[(turn + tried) % 6];
                    if (open(level, x + one.getStepX(), y + one.getStepY(), z + one.getStepZ())) side = one;
                }
                if (side == null) continue;
                POS.set(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
                if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, POS) > 12 && Atmosphere.sunHeight() > 0.1f) continue;
                double px = x + 0.5 + side.getStepX() * 0.53 + (side.getStepX() == 0 ? RANDOM.nextDouble() - 0.5 : 0.0) * 0.8;
                double py = y + 0.5 + side.getStepY() * 0.53 + (side.getStepY() == 0 ? RANDOM.nextDouble() - 0.5 : 0.0) * 0.8;
                double pz = z + 0.5 + side.getStepZ() * 0.53 + (side.getStepZ() == 0 ? RANDOM.nextDouble() - 0.5 : 0.0) * 0.8;
                float red = (tint >> 16 & 255) / 255.0f, green = (tint >> 8 & 255) / 255.0f, blue = (tint & 255) / 255.0f;
                int lasts = 22 + RANDOM.nextInt(20);
                Decals.mote(Decals.CELL_SPARK, px, py, pz, 0.0f, 0.0f, 0.0f, 0.8f + RANDOM.nextFloat() * 0.6f, lasts, red, green, blue, 1.0f, true, 0.0f);
                if (Decals.room(Decals.MOTE)) Decals.mote(Decals.CELL_GLOW, px, py, pz, 0.0f, 0.0f, 0.0f, 1.1f, lasts, red, green, blue, 0.4f, true, 0.0f);
            }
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
                    // violet motes are drawn in from the air around, to vanish at the portal
                    double fromX = (RANDOM.nextDouble() - 0.5) * 4.5, fromY = (RANDOM.nextDouble() - 0.5) * 3.0, fromZ = (RANDOM.nextDouble() - 0.5) * 4.5;
                    int life = 30 + RANDOM.nextInt(24);
                    Decals.mote(Decals.CELL_GLOW, x + 0.5 + fromX, y + 0.5 + fromY, z + 0.5 + fromZ, (float) (-fromX / life), (float) (-fromY / life),
                            (float) (-fromZ / life), 0.12f + RANDOM.nextFloat() * 0.1f, life, 0.72f, 0.34f, 1.0f, 0.9f, true, 0.0f);
                } else if (end) {
                    // pale sparks rise out of the dark of the portal, twinkling as they go
                    Decals.mote(Decals.CELL_SPARK, x + RANDOM.nextDouble(), y + 0.8, z + RANDOM.nextDouble(), 0.0f, 0.012f + RANDOM.nextFloat() * 0.02f, 0.0f,
                            0.16f + RANDOM.nextFloat() * 0.12f, 50 + RANDOM.nextInt(40), 0.62f, 0.96f, 0.86f, 0.95f, true, 0.09f);
                } else {
                    // a gateway sheds slow magenta motes all around
                    Decals.mote(Decals.CELL_GLOW, x + 0.5 + (RANDOM.nextDouble() - 0.5) * 1.4, y + 0.5 + (RANDOM.nextDouble() - 0.5) * 1.4,
                            z + 0.5 + (RANDOM.nextDouble() - 0.5) * 1.4, (RANDOM.nextFloat() - 0.5f) * 0.03f, (RANDOM.nextFloat() - 0.5f) * 0.03f,
                            (RANDOM.nextFloat() - 0.5f) * 0.03f, 0.14f, 60 + RANDOM.nextInt(40), 1.0f, 0.42f, 0.92f, 0.85f, true, 0.06f);
                }
            }
        }
        if (!overworld || deep > 0.5f) return;
        boolean night = Atmosphere.sunHeight() < -0.1f;
        if (HoneyduskOptions.fireflies() && night && rain < 0.2f && RANDOM.nextInt(2) == 0) {
            int x = vx + RANDOM.nextInt(33) - 16, z = vz + RANDOM.nextInt(33) - 16;
            String biome = level.getBiome(POS.set(x, vy, z)).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
            boolean lively = biome.contains("swamp") || biome.contains("jungle") || biome.contains("lush");
            if (lively || (biome.contains("forest") || biome.contains("meadow") || biome.contains("taiga")) && RANDOM.nextInt(3) == 0) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(top - viewer.getY()) < 12.0) {
                    Decals.mote(Decals.CELL_GLOW, x + RANDOM.nextDouble(), top + 0.4 + RANDOM.nextDouble() * 2.2, z + RANDOM.nextDouble(), (RANDOM.nextFloat() - 0.5f) * 0.02f,
                            (RANDOM.nextFloat() - 0.5f) * 0.006f, (RANDOM.nextFloat() - 0.5f) * 0.02f, 0.2f, 140 + RANDOM.nextInt(100), 0.8f, 1.0f, 0.35f, 1.0f, true,
                            0.18f + RANDOM.nextFloat() * 0.1f);
                }
            }
        }
        if (HoneyduskOptions.sandstorms() && (here.contains("desert") || here.contains("badlands"))) {
            float storm = Math.max(0.0f, Wind.strength(level) - 0.3f) * 1.4f + rain * 1.6f;
            int grains = (int) (storm * 10.0f + RANDOM.nextFloat());
            float windX = Wind.x(level), windZ = Wind.z(level);
            for (int grain = 0; grain < grains && Decals.room(Decals.MOTE); grain++) {
                double x = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 28.0 - windX * 6.0, z = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 28.0 - windZ * 6.0;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
                double y = top + 0.1 + RANDOM.nextDouble() * RANDOM.nextDouble() * 6.0;
                if (Math.abs(y - viewer.getEyeY()) > 10.0) continue;
                Decals.mote(x, y, z, windX * 0.3f, 0.004f, windZ * 0.3f, 0.05f + RANDOM.nextFloat() * 0.05f, 30 + RANDOM.nextInt(30), 0.95f, 0.84f, 0.62f,
                        0.55f + 0.3f * Math.min(1.0f, storm), false, 0.0f);
            }
        }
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
        if (state.is(Blocks.AZALEA_LEAVES) || state.is(Blocks.FLOWERING_AZALEA_LEAVES)) return 0x6C9A3E;
        if (state.is(Blocks.PALE_OAK_LEAVES)) return 0xB9BDB4;
        return level.getBiome(pos).value().getFoliageColor() & 0xFFFFFF;
    }

    private static void fallingLeaf(ClientLevel level, Entity viewer, int x, int z) {
        int y = Mth.floor(viewer.getY()) + RANDOM.nextInt(14) - 2;
        var state = level.getBlockState(POS.set(x, y, z));
        if (!state.is(BlockTags.LEAVES) || !level.getBlockState(POS.set(x, y - 1, z)).isAir()) return;
        double px = x + RANDOM.nextDouble(), pz = z + RANDOM.nextDouble();
        if (petalCrown(state)) {
            if (RANDOM.nextInt(3) == 0) {
                Decals.falling(px, y - 0.1, pz, RANDOM.nextInt(3) == 0 ? Decals.CELL_PETAL : Decals.CELL_PETALS, 1.0f, 1.0f, 1.0f);
            }
        } else if (RANDOM.nextInt(6) == 0) {
            int tint = leafTint(level, state, POS.set(x, y, z));
            Decals.falling(px, y - 0.1, pz, Decals.CELL_LEAF, (tint >> 16 & 255) / 255.0f, (tint >> 8 & 255) / 255.0f, (tint & 255) / 255.0f);
        }
    }

    private static void petals(ClientLevel level, Entity viewer) {
        if (!HoneyduskOptions.floatingPetals()) return;
        if (RANDOM.nextInt(10) == 0) {
            int floating = Decals.pick(Decals.PETAL, RANDOM);
            if (floating >= 0 && Decals.surfaceAt(Decals.x(floating), Decals.y(floating), Decals.z(floating))) {
                Decals.ring(Decals.x(floating), Decals.y(floating), Decals.z(floating), 0.4f, 1.6f, 32, 0.4f);
            }
        }
        for (int attempt = 0; attempt < 2 && Decals.room(Decals.PETAL); attempt++) {
            int x = Mth.floor(viewer.getX()) + RANDOM.nextInt(29) - 14;
            int z = Mth.floor(viewer.getZ()) + RANDOM.nextInt(29) - 14;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - viewer.getY()) > 16.0 || !level.getFluidState(POS.set(x, top - 1, z)).getType().isSame(Fluids.WATER)) continue;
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

    private static void movers(ClientLevel level, Entity viewer) {
        boolean ripples = HoneyduskOptions.waterRipples(), wake = HoneyduskOptions.boatWake();
        if (!ripples && !wake && !HoneyduskOptions.splashes()) return;
        nowWet.clear();
        int scanned = 0;
        for (var entity : level.entitiesForRendering()) {
            if (++scanned > ENTITY_SCAN) break;
            double dx = entity.getX() - viewer.getX(), dz = entity.getZ() - viewer.getZ();
            if (dx * dx + dz * dz > 1024.0 || Math.abs(entity.getY() - viewer.getY()) > 24.0) continue;
            if (entity instanceof AbstractBoat) {
                if (wake) boat(entity);
            } else if (entity.isInWater()) {
                if (HoneyduskOptions.splashes() && !wet.contains(entity.getId())) splash(entity);
                nowWet.add(entity.getId());
                if (ripples) wade(entity);
            }
        }
    }

    private static void splash(Entity entity) {
        var box = entity.getBoundingBox();
        double surface = Decals.surface(Mth.floor(entity.getX()), Mth.floor(box.minY), Mth.floor(entity.getZ()));
        double fall = entity.yo - entity.getY();
        if (Double.isNaN(surface) || fall < 0.08) return;
        splashAt(entity.getX(), surface + 0.012, entity.getZ(), Math.max(0.4f, entity.getBbWidth()), (float) Math.min(1.0, fall * 2.2));
    }

    private static void splashAt(double x, double surface, double z, float wide, float hard) {
        int crown = 8 + (int) (hard * 10.0f);
        for (int index = 0; index < crown; index++) {
            float angle = index / (float) crown * Mth.TWO_PI + RANDOM.nextFloat() * 0.4f;
            float cos = Mth.cos(angle), sin = Mth.sin(angle), out = 0.035f + RANDOM.nextFloat() * 0.035f + hard * 0.02f;
            Decals.jet(x + cos * wide * 0.55, surface, z + sin * wide * 0.55, 0.24f + RANDOM.nextFloat() * 0.2f + hard * 0.1f, 22,
                    cos * out, 0.12f + hard * 0.1f + RANDOM.nextFloat() * 0.05f, sin * out);
        }
        int column = 3 + (int) (hard * 5.0f);
        for (int index = 0; index < column; index++) {
            Decals.jet(x + (RANDOM.nextDouble() - 0.5) * wide * 0.3, surface, z + (RANDOM.nextDouble() - 0.5) * wide * 0.3,
                    0.3f + RANDOM.nextFloat() * 0.22f + hard * 0.12f, 30, (RANDOM.nextFloat() - 0.5f) * 0.02f,
                    0.16f + hard * 0.2f * (index + 1) / column + RANDOM.nextFloat() * 0.04f, (RANDOM.nextFloat() - 0.5f) * 0.02f);
        }
        int drops = 8 + (int) (hard * 16.0f);
        for (int index = 0; index < drops; index++) {
            float angle = index / (float) drops * Mth.TWO_PI + RANDOM.nextFloat() * 0.5f;
            float cos = Mth.cos(angle), sin = Mth.sin(angle), speed = 0.05f + hard * 0.09f + RANDOM.nextFloat() * 0.05f;
            Decals.speck(x + cos * wide * 0.5, surface + 0.1, z + sin * wide * 0.5, surface, cos * speed,
                    0.16f + hard * 0.14f + RANDOM.nextFloat() * 0.1f, sin * speed, 0.05f + RANDOM.nextFloat() * 0.04f);
        }
        // the rings follow one another out, the later ones are sent as their turn comes
        Decals.ring(x, surface, z, wide * 0.6f, wide + 1.4f + hard * 1.6f, 34, 0.7f);
        later(5, x, surface, z, wide * 0.5f, wide + 1.1f + hard * 1.3f, 32, 0.55f);
        later(11, x, surface, z, wide * 0.4f, wide + 0.8f + hard, 30, 0.4f);
        int foam = Decals.add(Decals.FOAM, Decals.CELL_FOAM + RANDOM.nextInt(2), x, surface, z, wide + 0.3f, wide + 1.1f + hard, 70, 1.0f, 1.0f, 1.0f, 0.9f);
        Decals.turn(foam, RANDOM.nextInt(4));
        for (int blob = 0; blob < 3; blob++) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI, size = 0.35f + RANDOM.nextFloat() * 0.3f;
            int drifting = Decals.add(Decals.FOAM, Decals.CELL_FOAM + RANDOM.nextInt(2), x + Mth.cos(angle) * wide * 0.6, surface, z + Mth.sin(angle) * wide * 0.6,
                    size, size * 1.5f, 70 + RANDOM.nextInt(40), 1.0f, 1.0f, 1.0f, 0.85f);
            Decals.drift(drifting, Mth.cos(angle) * 0.018f, Mth.sin(angle) * 0.018f);
            Decals.turn(drifting, RANDOM.nextInt(4));
        }
    }

    private static final int LATER = 24;
    private static final long[] laterDue = new long[LATER];
    private static final double[] laterX = new double[LATER], laterY = new double[LATER], laterZ = new double[LATER];
    private static final float[] laterFrom = new float[LATER], laterTo = new float[LATER], laterAlpha = new float[LATER];
    private static final int[] laterLife = new int[LATER];
    private static long clock;

    private static void later(int ticks, double x, double y, double z, float from, float to, int lifetime, float alpha) {
        for (int slot = 0; slot < LATER; slot++) {
            if (laterDue[slot] > 0L) continue;
            laterDue[slot] = clock + ticks;
            laterX[slot] = x;
            laterY[slot] = y;
            laterZ[slot] = z;
            laterFrom[slot] = from;
            laterTo[slot] = to;
            laterLife[slot] = lifetime;
            laterAlpha[slot] = alpha;
            return;
        }
    }

    private static void sendLater() {
        clock++;
        for (int slot = 0; slot < LATER; slot++) {
            if (laterDue[slot] == 0L || laterDue[slot] > clock) continue;
            laterDue[slot] = 0L;
            Decals.ring(laterX[slot], laterY[slot], laterZ[slot], laterFrom[slot], laterTo[slot], laterLife[slot], laterAlpha[slot]);
        }
    }

    public static boolean testSplash(Minecraft game) {
        if (game.player == null || !(game.player.pick(12.0, 1.0f, true) instanceof net.minecraft.world.phys.BlockHitResult hit)) return false;
        var pos = hit.getBlockPos();
        double surface = Decals.surface(pos.getX(), pos.getY(), pos.getZ());
        if (Double.isNaN(surface)) return false;
        splashAt(pos.getX() + 0.5, surface + 0.012, pos.getZ() + 0.5, 0.9f, 1.0f);
        return true;
    }
    private static void wade(Entity entity) {
        var box = entity.getBoundingBox();
        double surface = Decals.surface(Mth.floor(entity.getX()), Mth.floor(box.minY), Mth.floor(entity.getZ()));
        if (Double.isNaN(surface) || surface < box.minY - 0.1 || surface > box.maxY + 0.2) return;
        surface += 0.012;
        double stepX = entity.getX() - entity.xo, stepZ = entity.getZ() - entity.zo;
        double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
        int beat = entity.tickCount + entity.getId();
        float width = Math.max(0.4f, entity.getBbWidth());
        if (step > 0.03) {
            double ax = stepX / step, az = stepZ / step, sx = -az, sz = ax;
            // a swimmer going at a good pace draws a fainter, narrower V than a boat
            if (step > 0.08 && HoneyduskOptions.boatWake()) Wake.trace(entity.getId(), entity.getX(), surface, entity.getZ(), ax, az, width * 0.45, step, 0.6f);
            if (beat % 5 == 0) {
                Decals.ring(entity.getX(), surface, entity.getZ(), width * 0.8f, width + 1.6f, 30, 0.65f);
                later(3, entity.getX(), surface, entity.getZ(), width * 0.5f, width + 0.9f, 24, 0.4f);
            }
            if (beat % 2 == 0) {
                double side = (RANDOM.nextDouble() - 0.5) * width * 0.9;
                float size = 0.35f + RANDOM.nextFloat() * 0.2f;
                int foam = Decals.add(Decals.FOAM, Decals.CELL_FOAM + RANDOM.nextInt(2), entity.getX() - ax * width * 0.6 + sx * side, surface,
                        entity.getZ() - az * width * 0.6 + sz * side, size, size * 1.3f, 60 + RANDOM.nextInt(30), 1.0f, 1.0f, 1.0f, 0.85f);
                Decals.drift(foam, (float) (sx * side * 0.02), (float) (sz * side * 0.02));
                Decals.turn(foam, RANDOM.nextInt(4));
            }
            if (beat % 3 == 0) {
                double side = RANDOM.nextBoolean() ? 1.0 : -1.0;
                Decals.puff(entity.getX() + sx * side * width * 0.5, surface, entity.getZ() + sz * side * width * 0.5,
                        0.15f + RANDOM.nextFloat() * 0.15f, 12 + RANDOM.nextInt(8), (float) (sx * side * 0.01), (float) (sz * side * 0.01));
            }
        } else if (beat % 26 == 0) {
            // a body at rest breathes a slow ring out now and then
            Decals.ring(entity.getX(), surface, entity.getZ(), width * 0.7f, width + 1.3f, 40, 0.45f);
        }
    }

    private static void boat(Entity boat) {
        double stepX = boat.getX() - boat.xo, stepZ = boat.getZ() - boat.zo;
        double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
        if (step < 0.04) return;
        double surface = Decals.surface(Mth.floor(boat.getX()), Mth.floor(boat.getY()), Mth.floor(boat.getZ()));
        if (Double.isNaN(surface) || Math.abs(surface - boat.getY()) > 1.2) return;
        surface += 0.012;
        double ax = stepX / step, az = stepZ / step, sx = -az, sz = ax;
        float speed = (float) Math.min(1.0, step * 5.0);
        int puffs = 3 + (int) (speed * 5.0f);
        for (int index = 0; index < puffs; index++) {
            double along, side;
            if (RANDOM.nextInt(3) == 0) {
                // behind the stern
                along = -0.8 - RANDOM.nextDouble() * 0.6;
                side = RANDOM.nextDouble() - 0.5;
            } else {
                // along a side of the hull
                along = -0.7 + RANDOM.nextDouble() * 1.3;
                side = (RANDOM.nextBoolean() ? 1.0 : -1.0) * (0.5 + RANDOM.nextDouble() * 0.3);
            }
            // churned along with the hull for a moment, so the puffs heap up around it
            float size = (0.25f + RANDOM.nextFloat() * 0.3f) * (0.6f + 0.4f * speed);
            Decals.puff(boat.getX() + ax * along + sx * side, surface, boat.getZ() + az * along + sz * side, size, 10 + RANDOM.nextInt(10),
                    (float) (sx * side * 0.04 + stepX * 0.55), (float) (sz * side * 0.04 + stepZ * 0.55));
        }
        // a smaller puff now and then left behind along the wake
        if (RANDOM.nextFloat() < 0.3f + speed * 0.5f) {
            double side = (RANDOM.nextBoolean() ? 1.0 : -1.0) * (0.3 + RANDOM.nextDouble() * 0.4);
            Decals.puff(boat.getX() - ax + sx * side, surface, boat.getZ() - az + sz * side, 0.15f + RANDOM.nextFloat() * 0.15f,
                    24 + RANDOM.nextInt(16), (float) (sx * side * 0.05), (float) (sz * side * 0.05));
        }
        int specks = 1 + (int) (speed * 2.0f);
        for (int index = 0; index < specks; index++) {
            double side = RANDOM.nextBoolean() ? 1.0 : -1.0, out = 0.04 + RANDOM.nextDouble() * 0.05;
            Decals.speck(boat.getX() + ax * 0.9 + sx * side * 0.35, surface + 0.1, boat.getZ() + az * 0.9 + sz * side * 0.35, surface,
                    (float) (sx * side * out + stepX * 0.6), 0.1f + RANDOM.nextFloat() * 0.12f * speed, (float) (sz * side * out + stepZ * 0.6),
                    0.07f + RANDOM.nextFloat() * 0.04f);
        }
        if ((boat.tickCount & 1) == 0) {
            double side = (RANDOM.nextDouble() - 0.5) * 0.8;
            float size = 0.5f + RANDOM.nextFloat() * 0.3f;
            int foam = Decals.add(Decals.FOAM, Decals.CELL_FOAM + RANDOM.nextInt(2), boat.getX() - ax * 1.1 + sx * side, surface,
                    boat.getZ() - az * 1.1 + sz * side, size, size * 1.4f, 80 + RANDOM.nextInt(40), 1.0f, 1.0f, 1.0f, 0.9f);
            Decals.drift(foam, (float) (sx * side * 0.02), (float) (sz * side * 0.02));
            Decals.turn(foam, RANDOM.nextInt(4));
        }
        Wake.trace(boat.getId(), boat.getX() - ax * 0.7, surface, boat.getZ() - az * 0.7, ax, az, 0.6, step, 1.0f);
        if ((boat.tickCount & 7) == 0) Decals.ring(boat.getX() - ax * 0.9, surface, boat.getZ() - az * 0.9, 1.0f, 2.5f, 36, 0.6f * speed);
    }

    public static void testRain(Level level) { rainAsked = level.getGameTime(); }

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
        float sun = Mth.clamp(Atmosphere.sunHeight() * 4.0f + 0.3f, 0.0f, 1.0f);
        float red = 0.78f + 0.22f * sun, green = 0.84f + 0.12f * sun, blue = 1.0f - 0.1f * sun;
        for (int attempt = 0; attempt < 4 && Decals.room(Decals.MOTE); attempt++) {
            if (RANDOM.nextFloat() > 0.12f + thick * 0.22f) continue;
            int x = Mth.floor(viewer.getX()) + RANDOM.nextInt(72) - 36, z = Mth.floor(viewer.getZ()) + RANDOM.nextInt(72) - 36;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (Math.abs(top - viewer.getY()) > 20.0) continue;
            boolean water = level.getFluidState(POS.set(x, top - 1, z)).getType().isSame(Fluids.WATER);
            // over water everywhere, over land only where it lies low, and thinner
            if (!water && (top > level.getSeaLevel() + 3 || RANDOM.nextInt(3) != 0)) continue;
            // a bank lies on the surface, its lower part sunk out of sight, so its foot is level
            float wide = 11.0f + RANDOM.nextFloat() * 9.0f, tall = 2.6f + RANDOM.nextFloat() * 2.2f;
            Decals.bank(x + RANDOM.nextDouble(), top + tall * 0.22 + RANDOM.nextDouble() * 0.5, z + RANDOM.nextDouble(), windX, 0.0004f, windZ, wide, tall,
                    300 + RANDOM.nextInt(200), red, green, blue, (0.11f + RANDOM.nextFloat() * 0.07f) * (0.35f + 0.65f * thick));
        }
    }

    private static float askedRain(Level level) {
        double asked = level.getGameTime() - rainAsked;
        return asked >= 0.0 && asked < ASKED_RAIN ? (float) Mth.clamp(Math.min(asked / 60.0, (ASKED_RAIN - asked) / 80.0), 0.0, 1.0) : 0.0f;
    }

    private static void rain(ClientLevel level, Entity viewer, float rain) {
        if (rain < 0.05f || !HoneyduskOptions.slantedRain()) return;
        int streaks = (int) (rain * (170.0f + 80.0f * level.getThunderLevel(1.0f)) + RANDOM.nextFloat());
        // the slant follows the wind and swings with slow gusts, the whole fall leaning together
        float time = level.getGameTime();
        float gust = 0.55f + 0.2f * Mth.sin(time * 0.043f) + 0.1f * Mth.sin(time * 0.117f + 1.3f);
        float windX = Wind.x(level) * gust, windZ = Wind.z(level) * gust;
        for (int index = 0; index < streaks && Decals.room(Decals.STREAK); index++) {
            double px = viewer.getX() + (RANDOM.nextDouble() - 0.5) * 38.0, pz = viewer.getZ() + (RANDOM.nextDouble() - 0.5) * 38.0;
            double py = viewer.getY() - 2.0 + RANDOM.nextDouble() * 16.0;
            // none falls right before the eyes, where a streak would cross half the view
            double near = Mth.lengthSquared(px - viewer.getX(), pz - viewer.getZ());
            if (near < 4.0) continue;
            int x = Mth.floor(px), z = Mth.floor(pz);
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (top >= py - 0.5 || py - top > 40.0) continue;
            if (level.getBiome(POS.set(x, top, z)).value().getPrecipitationAt(POS, level.getSeaLevel()) != Biome.Precipitation.RAIN) continue;
            var state = level.getBlockState(POS.set(x, top - 1, z));
            var fluid = state.getFluidState();
            double ground = top;
            int leaves = 0;
            if (fluid.getType().isSame(Fluids.WATER)) {
                ground = top - 1 + fluid.getHeight(level, POS);
                leaves = Decals.RAIN_RING;
            } else if (fluid.isEmpty()) {
                var shape = state.getCollisionShape(level, POS);
                if (!shape.isEmpty()) ground = top - 1 + shape.max(net.minecraft.core.Direction.Axis.Y);
                leaves = Decals.SPLASH;
            }
            float dx = windX + (RANDOM.nextFloat() - 0.5f) * 0.05f, dz = windZ + (RANDOM.nextFloat() - 0.5f) * 0.05f;
            float dy = -1.2f - RANDOM.nextFloat() * 0.35f;
            double ticks = (py - ground) / -dy;
            // as wide as it is far, so near and far streaks alike show as thin lines
            float wide = Mth.clamp((float) Math.sqrt(near) * 0.0045f, 0.014f, 0.085f) * (0.8f + RANDOM.nextFloat() * 0.4f);
            Decals.streak(px - dx * ticks, py, pz - dz * ticks, dx, dy, dz, ground, leaves, 1.3f + RANDOM.nextFloat() * 1.5f, wide, 0.6f + RANDOM.nextFloat() * 0.35f);
        }
    }
}
