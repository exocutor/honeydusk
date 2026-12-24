package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import honeydusk.render.SpriteVertices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

// what lives at a lamp: embers that lean with the gusts, and on mild dry nights moths that come out of the dark, circle, sit down on it and leave at dawn
public final class Lamps {
    private static final int FLAME = 0, SOUL = 1, COALS = 2, SOUL_COALS = 3, LIGHT = 4;
    private static final int KEPT = 96, MOTHS = 14, EACH = 2;
    // the sections round the viewer are looked through one a tick
    private static final int SECTIONS = 27;
    private static final double EMBERS = 20.0, REACH = 22.0;
    // the weakest light that draws moths
    private static final int DIMMEST = 9;

    private static long[] lamps = new long[KEPT], found = new long[KEPT];
    private static byte[] kinds = new byte[KEPT], foundKinds = new byte[KEPT];
    private static boolean[] outside = new boolean[KEPT], foundOutside = new boolean[KEPT];
    private static int count, foundCount, looked;

    private static final int FREE = 0, FLIES = 1, SITS = 2, LEAVES = 3;
    private static final int[] doing = new int[MOTHS], since = new int[MOTHS], until = new int[MOTHS], light = new int[MOTHS];
    private static final long[] lamp = new long[MOTHS];
    private static final double[] x = new double[MOTHS], y = new double[MOTHS], z = new double[MOTHS], wasX = new double[MOTHS], wasY = new double[MOTHS], wasZ = new double[MOTHS];
    private static final float[] vx = new float[MOTHS], vy = new float[MOTHS], vz = new float[MOTHS], heading = new float[MOTHS], wasHeading = new float[MOTHS], round = new float[MOTHS], wide = new float[MOTHS];
    // the inner and the outer half of a wing, and the body
    private static final int[] INNER = {0x94795A, 0x7C746A, 0x805636}, OUTER = {0xBCA27C, 0xA29A8C, 0xAC7E52}, BODY = {0x54442F, 0x403C36, 0x3C281A};
    private static int moths;
    private static long asked = Long.MIN_VALUE;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private Lamps() {}

    static void clear() {
        count = foundCount = looked = moths = 0;
        asked = Long.MIN_VALUE;
        java.util.Arrays.fill(doing, FREE);
    }

    static boolean any() { return moths > 0; }

    static int most() { return moths * 6; }

    static void tick(Minecraft game, ClientLevel level) {
        var viewer = game.getCameraEntity();
        if (!HoneyduskOptions.lampLife() || viewer == null) {
            if (count > 0 || moths > 0) clear();
            return;
        }
        look(level, viewer);
        embers(level, viewer);
        moths(level, viewer);
    }

    private static int kind(BlockState state) {
        if (state.getBlock() instanceof TorchBlock) return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("soul") ? SOUL : FLAME;
        if (state.getBlock() instanceof CampfireBlock) return !state.getValue(CampfireBlock.LIT) ? -1 : BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("soul") ? SOUL_COALS : COALS;
        return state.getLightEmission() >= DIMMEST && state.getFluidState().isEmpty() ? LIGHT : -1;
    }

    private static void look(ClientLevel level, Entity viewer) {
        int chunkX = (Mth.floor(viewer.getX()) >> 4) + looked % 3 - 1, chunkZ = (Mth.floor(viewer.getZ()) >> 4) + looked / 3 % 3 - 1, sectionY = (Mth.floor(viewer.getEyeY()) >> 4) + looked / 9 - 1;
        var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        int index = chunk == null ? -1 : chunk.getSectionIndexFromSectionY(sectionY);
        if (index >= 0 && index < chunk.getSectionsCount()) {
            var blocks = chunk.getSection(index);
            if (!blocks.hasOnlyAir() && blocks.getStates().maybeHas(state -> state.getLightEmission() >= DIMMEST)) {
                for (int at = 0; at < 4096 && foundCount < KEPT; at++) {
                    var state = blocks.getBlockState(at & 15, at >> 8, at >> 4 & 15);
                    if (state.getLightEmission() < DIMMEST) continue;
                    int kind = kind(state);
                    if (kind < 0) continue;
                    int bx = chunkX * 16 + (at & 15), by = sectionY * 16 + (at >> 8), bz = chunkZ * 16 + (at >> 4 & 15);
                    found[foundCount] = BlockPos.asLong(bx, by, bz);
                    foundKinds[foundCount] = (byte) kind;
                    foundOutside[foundCount++] = open(level, bx, by, bz);
                }
            }
        }
        if (++looked < SECTIONS) return;
        looked = 0;
        var lampsBefore = lamps;
        var kindsBefore = kinds;
        var outsideBefore = outside;
        lamps = found;
        kinds = foundKinds;
        outside = foundOutside;
        found = lampsBefore;
        foundKinds = kindsBefore;
        foundOutside = outsideBefore;
        count = foundCount;
        foundCount = 0;
    }

    // a lamp stands outside when the sky reaches it or the air beside it
    private static boolean open(ClientLevel level, int bx, int by, int bz) {
        return Shards.open(level, bx, by, bz) || Shards.open(level, bx, by + 1, bz) || Shards.open(level, bx + 1, by, bz) || Shards.open(level, bx - 1, by, bz)
                || Shards.open(level, bx, by, bz + 1) || Shards.open(level, bx, by, bz - 1);
    }

    private static void embers(ClientLevel level, Entity viewer) {
        var random = Shards.RANDOM;
        for (int at = 0; at < count; at++) {
            if (kinds[at] == LIGHT) continue;
            int bx = BlockPos.getX(lamps[at]), by = BlockPos.getY(lamps[at]), bz = BlockPos.getZ(lamps[at]);
            if (viewer.distanceToSqr(bx + 0.5, by + 0.5, bz + 0.5) > EMBERS * EMBERS) continue;
            boolean coals = kinds[at] >= COALS;
            float gust = outside[at] ? Gusts.at(bx + 0.5, bz + 0.5) : 0.0f;
            if (random.nextFloat() > (coals ? 0.09f : 0.03f) + 0.4f * gust * gust * gust) continue;
            var state = level.getBlockState(POS.set(bx, by, bz));
            if (kind(state) == kinds[at]) ember(bx, by, bz, state, kinds[at], outside[at]);
        }
    }

    private static void ember(int bx, int by, int bz, BlockState state, int kind, boolean open) {
        var random = Shards.RANDOM;
        double px = bx + 0.5, py = by + 0.66, pz = bz + 0.5;
        if (kind >= COALS) {
            px += (random.nextDouble() - 0.5) * 0.5;
            pz += (random.nextDouble() - 0.5) * 0.5;
            py = by + 0.45;
        } else if (state.getBlock() instanceof WallTorchBlock) {
            var facing = state.getValue(WallTorchBlock.FACING);
            px -= facing.getStepX() * 0.27;
            pz -= facing.getStepZ() * 0.27;
            py += 0.22;
        }
        ember(px, py, pz, kind >= COALS ? 0.05 : 0.025, kind == SOUL || kind == SOUL_COALS, open);
    }

    static void ember(double px, double py, double pz, double up, boolean soul, boolean open) {
        var random = Shards.RANDOM;
        Decals.sheet();
        int slot = Shards.add(Decals.SHEET, px, py, pz, 0.8f, 0.8f, 0.8f, Decals.WHITE_U, Decals.WHITE_V, Decals.WHITE_U, Decals.WHITE_V, 0xFFFFFF, LightCoordsUtil.FULL_BRIGHT);
        if (slot < 0) return;
        Shards.moves(slot, -0.0016f, 0.95f, 0.1f, 1.0f, 26 + random.nextInt(26));
        Shards.tumbles(slot, 0.3f);
        Shards.open(slot, open);
        Shards.glows(slot, soul);
        Shards.push(slot, 0.0, up + random.nextDouble() * 0.02, 0.0);
        Shards.pushSome(slot, 0.03, 0.01);
    }

    // a torch flares up as it is set down. Whether it did, in place of crumbs
    static boolean placed(ClientLevel level, BlockPos pos, BlockState state) {
        int kind = kind(state);
        if (!HoneyduskOptions.lampLife() || kind < 0 || kind == LIGHT) return false;
        boolean open = open(level, pos.getX(), pos.getY(), pos.getZ());
        for (int at = Shards.some(9); at > 0; at--) ember(pos.getX(), pos.getY(), pos.getZ(), state, kind, open);
        if (count < KEPT) {
            lamps[count] = pos.asLong();
            kinds[count] = (byte) kind;
            outside[count++] = open;
        }
        return true;
    }

    // and spills its glow as it breaks
    static void broken(ClientLevel level, BlockPos pos, BlockState state, boolean open) {
        int kind = kind(state);
        if (!HoneyduskOptions.lampLife() || kind < 0 || kind == LIGHT) return;
        var random = Shards.RANDOM;
        for (int at = Shards.some(8); at > 0; at--) ember(pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.2, pos.getY() + 0.6, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.2, 0.0, kind == SOUL || kind == SOUL_COALS, open);
    }

    private static boolean night(ClientLevel level) {
        if (level.getGameTime() < asked) return true;
        return Atmosphere.outdoors(level) && Atmosphere.sunHeight() < 0.0f && level.getRainLevel(1.0f) < 0.2f;
    }

    private static void moths(ClientLevel level, Entity viewer) {
        boolean night = night(level);
        long now = level.getGameTime();
        if (night && count > 0 && moths < MOTHS && now % 12 == 0) {
            int at = Shards.RANDOM.nextInt(count);
            comes(level, viewer, at, 6.0);
        }
        if (moths == 0) return;
        for (int moth = 0; moth < MOTHS; moth++) if (doing[moth] != FREE) flutter(level, viewer, moth, night, now);
    }

    private static void comes(ClientLevel level, Entity viewer, int at, double far) {
        var random = Shards.RANDOM;
        int bx = BlockPos.getX(lamps[at]), by = BlockPos.getY(lamps[at]), bz = BlockPos.getZ(lamps[at]), here = 0, free = -1;
        boolean sent = level.getGameTime() < asked;
        if (!outside[at] && !sent || viewer.distanceToSqr(bx + 0.5, by + 0.5, bz + 0.5) > REACH * REACH) return;
        for (int moth = 0; moth < MOTHS; moth++) {
            if (doing[moth] == FREE) free = moth;
            else if (lamp[moth] == lamps[at]) here++;
        }
        if (here >= EACH || free < 0) return;
        if (!sent && level.getBiome(POS.set(bx, by, bz)).value().getBaseTemperature() < 0.2f) return;
        double angle = random.nextDouble() * Math.PI * 2.0, px = bx + 0.5 + Math.cos(angle) * far, py = by + 0.8 + random.nextDouble() * 1.8, pz = bz + 0.5 + Math.sin(angle) * far;
        if (!clear(level, px, py, pz)) return;
        doing[free] = FLIES;
        moths++;
        lamp[free] = lamps[at];
        x[free] = wasX[free] = px;
        y[free] = wasY[free] = py;
        z[free] = wasZ[free] = pz;
        vx[free] = vy[free] = vz[free] = 0.0f;
        heading[free] = wasHeading[free] = (float) angle;
        round[free] = random.nextFloat() * Mth.TWO_PI;
        wide[free] = random.nextBoolean() ? 1.0f : -1.0f;
        since[free] = 0;
        until[free] = 90 + random.nextInt(160);
        light[free] = Shards.lightAt(level, px, py, pz);
    }

    private static boolean clear(ClientLevel level, double px, double py, double pz) {
        var state = level.getBlockState(POS.set(Mth.floor(px), Mth.floor(py), Mth.floor(pz)));
        return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, POS).isEmpty();
    }

    private static void flutter(ClientLevel level, Entity viewer, int moth, boolean night, long now) {
        var random = Shards.RANDOM;
        int age = ++since[moth];
        wasX[moth] = x[moth];
        wasY[moth] = y[moth];
        wasZ[moth] = z[moth];
        wasHeading[moth] = heading[moth];
        double midX = BlockPos.getX(lamp[moth]) + 0.5, midY = BlockPos.getY(lamp[moth]) + 0.6, midZ = BlockPos.getZ(lamp[moth]) + 0.5;
        boolean gone = (now + moth) % 20 == 0 && level.getBlockState(POS.set(BlockPos.getX(lamp[moth]), BlockPos.getY(lamp[moth]), BlockPos.getZ(lamp[moth]))).getLightEmission() < DIMMEST;
        if (doing[moth] != LEAVES && (!night || gone || viewer.distanceToSqr(midX, midY, midZ) > 40.0 * 40.0)) {
            doing[moth] = LEAVES;
            age = since[moth] = 0;
            until[moth] = 50;
        }
        // a hand or a head too near scares it up
        double nearX = x[moth] - viewer.getX(), nearY = y[moth] - viewer.getEyeY(), nearZ = z[moth] - viewer.getZ(), near = nearX * nearX + nearY * nearY + nearZ * nearZ;
        if (doing[moth] == SITS) {
            if (age < until[moth] && near > 2.2) return;
            doing[moth] = FLIES;
            since[moth] = 20;
            until[moth] = 90 + random.nextInt(160);
            vy[moth] = 0.08f;
        }
        double toX, toY, toZ;
        if (doing[moth] == LEAVES) {
            if (age >= until[moth]) {
                doing[moth] = FREE;
                moths--;
                return;
            }
            toX = x[moth] + Mth.cos(round[moth]) * 3.0;
            toY = y[moth] + 1.6;
            toZ = z[moth] + Mth.sin(round[moth]) * 3.0;
        } else if (age > until[moth]) {
            // it has made up its mind to touch the light
            toX = midX;
            toY = midY + 0.1;
            toZ = midZ;
            if (Mth.lengthSquared(toX - x[moth], toY - y[moth], toZ - z[moth]) < 0.12 || age > until[moth] + 60) {
                sit(level, moth, midX, midZ);
                return;
            }
        } else {
            round[moth] += wide[moth] * (0.1f + 0.05f * Mth.sin(age * 0.07f + moth));
            float ring = 0.55f + 0.25f * Mth.sin(age * 0.05f + moth * 2.0f);
            toX = midX + Mth.cos(round[moth]) * ring;
            toY = midY + 0.12 + 0.3 * Mth.sin(age * 0.11f + moth);
            toZ = midZ + Mth.sin(round[moth]) * ring;
        }
        // it never flies straight: every few ticks it is thrown off its way
        float pull = 0.022f, jolt = age % 3 == 0 ? 0.075f : 0.02f;
        vx[moth] = vx[moth] * 0.84f + (float) Math.clamp((toX - x[moth]) * pull, -0.035, 0.035) + (random.nextFloat() - 0.5f) * jolt;
        vy[moth] = vy[moth] * 0.8f + (float) Math.clamp((toY - y[moth]) * pull * 1.6, -0.03, 0.03) + (random.nextFloat() - 0.45f) * jolt;
        vz[moth] = vz[moth] * 0.84f + (float) Math.clamp((toZ - z[moth]) * pull, -0.035, 0.035) + (random.nextFloat() - 0.5f) * jolt;
        if (near < 2.2) {
            float away = 0.05f / Math.max(0.3f, (float) Math.sqrt(near));
            vx[moth] += (float) nearX * away;
            vy[moth] += 0.02f;
            vz[moth] += (float) nearZ * away;
        }
        double nx = x[moth] + vx[moth], ny = y[moth] + vy[moth], nz = z[moth] + vz[moth];
        if (Mth.floor(nx) != Mth.floor(x[moth]) || Mth.floor(ny) != Mth.floor(y[moth]) || Mth.floor(nz) != Mth.floor(z[moth])) {
            if (!clear(level, nx, ny, nz)) {
                vx[moth] *= -0.8f;
                vy[moth] = 0.04f;
                vz[moth] *= -0.8f;
                return;
            }
            light[moth] = Shards.lightAt(level, nx, ny, nz);
        }
        x[moth] = nx;
        y[moth] = ny;
        z[moth] = nz;
        float turn = (float) Math.atan2(vz[moth], vx[moth]) - heading[moth];
        turn -= Math.round(turn / Mth.TWO_PI) * Mth.TWO_PI;
        heading[moth] += turn * 0.45f;
    }

    // on top of the lamp, a little off its middle
    private static void sit(ClientLevel level, int moth, double midX, double midZ) {
        var random = Shards.RANDOM;
        var state = level.getBlockState(POS.set(BlockPos.getX(lamp[moth]), BlockPos.getY(lamp[moth]), BlockPos.getZ(lamp[moth])));
        var shape = state.getShape(level, POS);
        // a bare flame is no place to sit on
        if (shape.isEmpty() || kind(state) != LIGHT || !clear(level, midX, BlockPos.getY(lamp[moth]) + 1.1, midZ) && shape.max(Direction.Axis.Y) > 0.99) {
            since[moth] = 0;
            until[moth] = 60 + random.nextInt(120);
            vx[moth] = -vx[moth] * 2.0f;
            vy[moth] = 0.1f;
            vz[moth] = -vz[moth] * 2.0f;
            return;
        }
        double reach = (shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X)) * 0.3;
        x[moth] = midX + (random.nextDouble() - 0.5) * reach;
        z[moth] = midZ + (random.nextDouble() - 0.5) * reach;
        y[moth] = BlockPos.getY(lamp[moth]) + shape.max(Direction.Axis.Y) + 0.035;
        light[moth] = LightCoordsUtil.FULL_BRIGHT;
        doing[moth] = SITS;
        since[moth] = 0;
        until[moth] = 50 + random.nextInt(110);
    }

    static int build(SpriteVertices sprites, double eyeX, double eyeY, double eyeZ, float partial) {
        if (moths == 0) return 0;
        int quads = 0;
        for (int moth = 0; moth < MOTHS; moth++) {
            if (doing[moth] == FREE) continue;
            float lived = since[moth] + partial, scale = doing[moth] == LEAVES ? Math.clamp((until[moth] - lived) / 16.0f, 0.0f, 1.0f) : doing[moth] == FLIES ? Math.min(1.0f, lived / 8.0f) : 1.0f;
            if (scale <= 0.05f) continue;
            float px = (float) (Mth.lerp(partial, wasX[moth], x[moth]) - eyeX), py = (float) (Mth.lerp(partial, wasY[moth], y[moth]) - eyeY), pz = (float) (Mth.lerp(partial, wasZ[moth], z[moth]) - eyeZ);
            float way = Mth.lerp(partial, wasHeading[moth], heading[moth]), fx = Mth.cos(way), fz = Mth.sin(way), one = Shards.PIXEL * 0.5f * scale;
            boolean sits = doing[moth] == SITS;
            // in the air the wings beat, on the lamp they stand together and open a little now and then
            float beat = sits ? 1.15f + 0.3f * Mth.sin(lived * 0.13f + moth) : 0.25f + 1.0f * Mth.sin(lived * 1.9f + moth * 2.0f), out = Mth.cos(beat), up = Mth.sin(beat);
            int look = moth % INNER.length, lit = light[moth];
            quad(sprites, px, py, pz, fx, fz, -1.6f * one, 1.4f * one, -0.5f * one, 0.0f, 0.5f * one, 0.0f, BODY[look], lit);
            quad(sprites, px, py, pz, fx, fz, -1.6f * one, 1.4f * one, 0.0f, -0.5f * one, 0.0f, 0.5f * one, BODY[look], lit);
            for (int side = -1; side <= 1; side += 2) {
                quad(sprites, px, py, pz, fx, fz, -1.5f * one, 1.0f * one, 0.3f * one * side, 0.0f, (0.3f + 1.4f * out) * one * side, 1.4f * up * one, INNER[look], lit);
                quad(sprites, px, py, pz, fx, fz, -1.0f * one, 1.5f * one, (0.3f + 1.4f * out) * one * side, 1.4f * up * one, (0.3f + 2.6f * out) * one * side, 2.6f * up * one, OUTER[look], lit);
            }
            quads += 6;
        }
        return quads;
    }

    // a flat piece from here to there along the way it flies, and from one place beside it to another
    private static void quad(SpriteVertices sprites, float px, float py, float pz, float fx, float fz, float from, float to, float side0, float up0, float side1, float up1, int hue, int lit) {
        int color = 0xFF000000 | hue;
        sprites.put(px + fx * from - fz * side0, py + up0, pz + fz * from + fx * side0, Decals.WHITE_U, Decals.WHITE_V, color, lit);
        sprites.put(px + fx * from - fz * side1, py + up1, pz + fz * from + fx * side1, Decals.WHITE_U, Decals.WHITE_V, color, lit);
        sprites.put(px + fx * to - fz * side1, py + up1, pz + fz * to + fx * side1, Decals.WHITE_U, Decals.WHITE_V, color, lit);
        sprites.put(px + fx * to - fz * side0, py + up0, pz + fz * to + fx * side0, Decals.WHITE_U, Decals.WHITE_V, color, lit);
    }

    // moths come to the nearest lamp whatever the hour, and its flame throws embers
    public static boolean test(ClientLevel level) {
        var viewer = Minecraft.getInstance().getCameraEntity();
        int best = -1;
        double nearest = REACH * REACH;
        for (int at = 0; at < count; at++) {
            double away = viewer.distanceToSqr(BlockPos.getX(lamps[at]) + 0.5, BlockPos.getY(lamps[at]) + 0.5, BlockPos.getZ(lamps[at]) + 0.5);
            if (away >= nearest) continue;
            nearest = away;
            best = at;
        }
        if (best < 0) return false;
        asked = level.getGameTime() + 1200L;
        for (int tries = 0; tries < 24; tries++) comes(level, viewer, best, 2.5);
        int bx = BlockPos.getX(lamps[best]), by = BlockPos.getY(lamps[best]), bz = BlockPos.getZ(lamps[best]);
        if (kinds[best] != LIGHT) for (int at = 0; at < 8; at++) ember(bx, by, bz, level.getBlockState(POS.set(bx, by, bz)), kinds[best], outside[best]);
        return true;
    }
}
