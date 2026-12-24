package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;

// what bodies do to water: fall in, wade, row over it and come out dripping
public final class Splashes {
    private static final Random RANDOM = new Random();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    // how many bodies close to the viewer stir the water at once
    private static final int MOVERS = 256;
    private static final double LIFT = 0.012;
    // the entities that were in water a tick ago, and the ones that are now
    private static IntOpenHashSet wet = new IntOpenHashSet(), nowWet = new IntOpenHashSet();
    // the bright colour of the water last asked about
    private static float red = 0.7f, green = 0.85f, blue = 1.0f;
    // which way the splash being made leans: with what fell in, and a little with the wind
    private static float leanX, leanZ;

    private Splashes() {}

    static void forget() {
        wet.clear();
        nowWet.clear();
        java.util.Arrays.fill(laterDue, 0L);
        java.util.Arrays.fill(soakedLeft, 0);
    }

    static void tick(ClientLevel level, Entity viewer, float rain) {
        sendLater();
        movers(level, viewer, rain);
        var dry = wet;
        wet = nowWet;
        nowWet = dry;
    }

    // the water of that place as light shines through it when it is thrown up
    static void hue(ClientLevel level, double x, double y, double z) {
        POS.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        int water = level.getBiome(POS).value().getWaterColor(), murk = HoneyduskOptions.waterMurk() ? WaterMurk.at(POS) : 0;
        float thick = (murk >>> 24) / 255.0f;
        float r = Mth.lerp(thick, water >> 16 & 255, murk >> 16 & 255), g = Mth.lerp(thick, water >> 8 & 255, murk >> 8 & 255), b = Mth.lerp(thick, water & 255, murk & 255);
        float most = Math.max(40.0f, Math.max(r, Math.max(g, b)));
        red = 0.3f + 0.7f * r / most;
        green = 0.3f + 0.7f * g / most;
        blue = 0.3f + 0.7f * b / most;
    }

    private static void lean(Level level, double stepX, double stepZ) {
        double x = stepX * 1.3 + Wind.x(level) * 0.22, z = stepZ * 1.3 + Wind.z(level) * 0.22, much = Math.max(1.0, Math.sqrt(x * x + z * z) / 0.6);
        leanX = (float) (x / much);
        leanZ = (float) (z / much);
    }

    private static void movers(ClientLevel level, Entity viewer, float rain) {
        boolean ripples = HoneyduskOptions.waterRipples(), wake = HoneyduskOptions.boatWake(), splashes = HoneyduskOptions.splashes(), rained = Rainfall.falls(level) && rain > 0.2f;
        nowWet.clear();
        if (!ripples && !wake && !splashes && !rained) return;
        int near = 0;
        for (var entity : level.entitiesForRendering()) {
            if (rained && entity instanceof LightningBolt && entity.tickCount <= 2) Decals.flare();
            double dx = entity.getX() - viewer.getX(), dz = entity.getZ() - viewer.getZ();
            if (dx * dx + dz * dz > 1024.0 || Math.abs(entity.getY() - viewer.getY()) > 24.0) continue;
            if (entity.isSpectator()) continue;
            if (++near > MOVERS) break;
            if (entity instanceof AbstractBoat) {
                if (wake) boat(level, entity);
                continue;
            }
            int id = entity.getId();
            // a falling block never asks what it falls through
            boolean in = entity.isInWater() || entity instanceof FallingBlockEntity && level.getFluidState(entity.blockPosition()).is(FluidTags.WATER);
            if (in) {
                if (splashes && entity.tickCount > 1 && !wet.contains(id)) enter(level, entity);
                nowWet.add(id);
                if (ripples) wade(entity);
            } else if (entity instanceof LivingEntity) {
                if (splashes && wet.contains(id)) leave(level, entity);
                if (rained && (entity.tickCount + id) % 3 == 0 && (entity != viewer || !Minecraft.getInstance().options.getCameraType().isFirstPerson())) Rainfall.onto(level, entity, rain);
            }
        }
        if (splashes) runOff(level);
    }

    private static void enter(ClientLevel level, Entity entity) {
        double fell = entity.yo - entity.getY();
        double surface = Double.NaN;
        int bx = Mth.floor(entity.getX()), by = Mth.floor(entity.getY()), bz = Mth.floor(entity.getZ());
        // what flies fast is well below the surface by the time it is noticed
        for (int up = 0; up <= (int) Math.min(4.0, Math.max(0.0, fell) + 1.0) && Double.isNaN(surface); up += 2) surface = Decals.surface(bx, by + up, bz);
        if (Double.isNaN(surface)) return;
        double stepX = entity.getX() - entity.xo, stepZ = entity.getZ() - entity.zo;
        float force = (float) (Math.max(0.0, fell) + 0.35 * Math.sqrt(stepX * stepX + stepZ * stepZ));
        if (force < 0.06f) return;
        double back = fell > 0.01 ? Math.clamp((surface - entity.getY()) / fell, 0.0, 1.0) : 0.0;
        float wide = entity instanceof Projectile ? 0.2f : Math.max(0.2f, entity.getBbWidth()), hard = Math.min(1.5f, (force - 0.04f) * 1.15f);
        double x = entity.getX() - stepX * back, z = entity.getZ() - stepZ * back;
        hue(level, x, surface, z);
        lean(level, stepX, stepZ);
        splash(x, surface, z, wide, hard);
    }

    private static void leave(ClientLevel level, Entity entity) {
        soak(entity);
        double rise = entity.getY() - entity.yo;
        double surface = Decals.surface(Mth.floor(entity.getX()), Mth.floor(entity.getY()) - 1, Mth.floor(entity.getZ()));
        if (rise < 0.12 || Double.isNaN(surface)) return;
        // it breaks out through the surface and draws a skirt of water up with it
        hue(level, entity.getX(), surface, entity.getZ());
        lean(level, entity.getX() - entity.xo, entity.getZ() - entity.zo);
        float wide = Math.max(0.3f, entity.getBbWidth());
        crown(wide > 0.8f ? 1 : 0, entity.getX(), surface - 0.03, entity.getZ(), wide * 0.55f, 0.8f, 9);
        shed(entity.getX(), surface + 0.15, entity.getZ(), surface, wide * 0.45f, 6 + (int) (wide * 8.0f), 0.03f, 0.14f + (float) rise * 0.3f, 1);
        Decals.ring(entity.getX(), surface + LIFT, entity.getZ(), wide * 0.8f, wide + 1.3f, 32, 0.9f);
    }

    private static void crown(int size, double x, double y, double z, float radius, float stretch, int lifetime) {
        Decals.lean(Decals.crown(size, x, y, z, radius, stretch, lifetime, red, green, blue), leanX, leanZ);
    }

    // a small crown in the colour of the water, halfway to white
    private static void burst(double x, double y, double z, float scale, int lifetime, float a, int lit) {
        Decals.burst(x, y, z, scale, lifetime, a, lit, true, Mth.lerp(0.5f, red, 1.0f), Mth.lerp(0.5f, green, 1.0f), Mth.lerp(0.5f, blue, 1.0f));
    }

    // how a splash grows with the width of what fell in and with how hard it fell: from a blip to a wall of water
    static void splash(double x, double surface, double z, float wide, float hard) {
        float reach = wide * (0.55f + 0.6f * hard) * HoneyduskOptions.splashSize();
        int lit = Decals.lightAt(x, surface, z);
        double top = surface + LIFT;
        if (reach < 0.3f) {
            burst(x, surface, z, 0.9f + hard * 0.4f, 8, 1.0f, lit);
            Decals.ringlet(x, top, z, 0.15f, 1.1f + hard * 0.4f, 20, 0.95f);
            later(4, RINGED, x, top, z, 0.15f, 0.9f + hard * 0.4f, 20, 0.6f);
            shed(x, surface + 0.06, z, surface, 0.06f, 3 + (int) (hard * 5.0f), 0.03f + 0.03f * hard, 0.14f + hard * 0.13f, 0);
            return;
        }
        int size = reach < 0.62f ? 0 : reach < 1.2f ? 1 : 2;
        float radius = Math.clamp(reach * 0.72f, 0.27f + size * 0.22f, 0.4f + size * 0.6f), stretch = Math.clamp(0.72f + hard * 0.4f, 0.75f, 1.15f), full = size + Math.min(1.0f, hard);
        crown(size, x, surface - 0.03, z, radius, stretch, 8 + size * 5 + (int) (hard * 3.0f));
        // the first hard spray flies low and wide, then the rim lets go of its drops as it climbs
        shed(x, surface + 0.08, z, surface, radius * 0.8f, (int) (5 + full * 7.0f), 0.09f + full * 0.03f, 0.1f + full * 0.035f, 0);
        for (int wave = 1; wave <= 1 + size; wave++) {
            int slot = later(wave * 2, SHED, x, surface, z, radius * (0.95f + wave * 0.06f), 0.15f + full * 0.055f - wave * 0.015f, (int) (3 + full * 6.0f), size);
            if (slot >= 0) laterHigh[slot] = wave * 0.3f * stretch;
        }
        if (size > 0 && hard > 0.3f) {
            later(6 + size, COLUMN, x, surface - 0.03, z, 0.75f + 0.25f * Math.min(1.0f, hard), size - 1, 15 + size * 4, 1.0f);
            // and comes down again in the middle
            later(20 + size * 5, PLOP, x, surface, z, 0.26f + size * 0.05f, size, 0, 1.0f);
        }
        if (size == 2) {
            // a heavy body sends a second, lower wall after the first
            later(4, SKIRT, x, surface - 0.03, z, radius * 1.45f, 0.7f, 13, 1.0f);
        }
        later(size == 0 ? 3 : 4, FROTHED, x, top, z, Math.max(0, size - 1), 0.0f, 34 + size * 18, size == 0 ? 0.5f : 0.75f);
        Decals.ring(x, top, z, radius * 1.7f, radius * 2.0f + 1.0f + hard + size * 0.5f, 32 + size * 6, 1.0f);
        later(5, RINGED, x, top, z, radius, radius * 2.0f + 0.7f + hard + size * 0.4f, 32 + size * 4, 0.8f);
    }

    // drops leaving a circle of that radius all round, up and outwards; the heaviest weight they may have is told
    private static void shed(double x, double y, double z, double surface, float radius, int drops, float out, float up, int heaviest) {
        int lit = Decals.lightAt(x, y, z);
        float turn = RANDOM.nextFloat() * Mth.TWO_PI;
        for (int index = 0; index < drops; index++) {
            float angle = turn + (index + RANDOM.nextFloat() * 0.8f) / drops * Mth.TWO_PI, cos = Mth.cos(angle), sin = Mth.sin(angle), speed = out * (0.6f + RANDOM.nextFloat() * 0.8f);
            int weight = heaviest == 0 ? 0 : Math.min(heaviest, RANDOM.nextInt(heaviest + 2));
            // some are foam-white, the others show the water they are made of
            float white = RANDOM.nextInt(3) == 0 ? 0.85f : 0.25f + RANDOM.nextFloat() * 0.3f;
            // those thrown the way it leans fly farther
            float toward = 1.0f + 0.8f * (cos * leanX + sin * leanZ);
            Decals.drop(x + cos * radius, y, z + sin * radius, surface, cos * speed * toward + leanX * 0.05f, up * (0.65f + RANDOM.nextFloat() * 0.6f), sin * speed * toward + leanZ * 0.05f, weight,
                    Mth.lerp(white, red, 1.0f), Mth.lerp(white, green, 1.0f), Mth.lerp(white, blue, 1.0f), lit, false);
        }
    }

    // what waits its turn after a splash, with the colour of its water
    private static final int RINGED = 0, COLUMN = 1, FROTHED = 2, SHED = 3, PLOP = 4, SKIRT = 5;
    private static final int LATER = 72;
    private static final long[] laterDue = new long[LATER];
    private static final double[] laterX = new double[LATER], laterY = new double[LATER], laterZ = new double[LATER];
    private static final float[] laterFrom = new float[LATER], laterTo = new float[LATER], laterAlpha = new float[LATER];
    private static final float[] laterRed = new float[LATER], laterGreen = new float[LATER], laterBlue = new float[LATER], laterLeanX = new float[LATER], laterLeanZ = new float[LATER];
    // how high above the water drops are let go
    private static final float[] laterHigh = new float[LATER];
    private static final int[] laterLife = new int[LATER], laterWhat = new int[LATER];
    private static long clock;

    private static int later(int ticks, int what, double x, double y, double z, float from, float to, int lifetime, float alpha) {
        for (int slot = 0; slot < LATER; slot++) {
            if (laterDue[slot] > 0L) continue;
            laterDue[slot] = clock + ticks;
            laterWhat[slot] = what;
            laterX[slot] = x;
            laterY[slot] = y;
            laterZ[slot] = z;
            laterFrom[slot] = from;
            laterTo[slot] = to;
            laterLife[slot] = lifetime;
            laterAlpha[slot] = alpha;
            laterRed[slot] = red;
            laterGreen[slot] = green;
            laterBlue[slot] = blue;
            laterLeanX[slot] = leanX;
            laterLeanZ[slot] = leanZ;
            laterHigh[slot] = 0.0f;
            return slot;
        }
        return -1;
    }

    private static void sendLater() {
        clock++;
        for (int slot = 0; slot < LATER; slot++) {
            if (laterDue[slot] == 0L || laterDue[slot] > clock) continue;
            laterDue[slot] = 0L;
            double x = laterX[slot], y = laterY[slot], z = laterZ[slot];
            float from = laterFrom[slot], to = laterTo[slot];
            int lasts = laterLife[slot];
            red = laterRed[slot];
            green = laterGreen[slot];
            blue = laterBlue[slot];
            leanX = laterLeanX[slot];
            leanZ = laterLeanZ[slot];
            switch (laterWhat[slot]) {
                case COLUMN -> Decals.column((int) to, x, y, z, from, lasts, red, green, blue);
                case FROTHED -> Decals.froth(x, y, z, (int) from, lasts, laterAlpha[slot]);
                case SHED -> shed(x, y + laterHigh[slot], z, y, from, lasts, 0.05f + from * 0.03f, to, (int) laterAlpha[slot]);
                case SKIRT -> crown(1, x, y, z, from, to, lasts);
                case PLOP -> {
                    crown(0, x, y - 0.03, z, from, 0.8f, 10);
                    shed(x, y + 0.1, z, y, from * 0.7f, 5 + (int) to * 3, 0.04f, 0.2f, 1);
                    Decals.ring(x, y + LIFT, z, 0.3f, 1.8f + to * 0.7f, 36, 0.9f);
                    later(5, RINGED, x, y + LIFT, z, 0.3f, 1.3f + to * 0.6f, 32, 0.6f);
                }
                default -> Decals.ring(x, y, z, from, to, lasts, laterAlpha[slot]);
            }
        }
    }

    public static boolean test(Minecraft game) {
        if (game.level == null || game.player == null || !(game.player.pick(12.0, 1.0f, true) instanceof net.minecraft.world.phys.BlockHitResult hit)) return false;
        var pos = hit.getBlockPos();
        double surface = Decals.surface(pos.getX(), pos.getY(), pos.getZ());
        if (Double.isNaN(surface)) return false;
        var at = hit.getLocation();
        hue(game.level, at.x, surface, at.z);
        lean(game.level, 0.0, 0.0);
        // the farther off, the heavier the body that seems to have fallen in
        splash(at.x, surface, at.z, at.distanceTo(game.player.getEyePosition()) < 5.0 ? 0.8f : 1.4f, 1.0f);
        return true;
    }

    // the bodies still dripping, by entity id, and for how many more ticks
    private static final int SOAKED = 24, DRIPS = 90;
    private static final int[] soaked = new int[SOAKED], soakedLeft = new int[SOAKED];

    private static void soak(Entity entity) {
        int free = 0;
        for (int slot = 0; slot < SOAKED; slot++) {
            if (soakedLeft[slot] > 0 && soaked[slot] == entity.getId()) {
                free = slot;
                break;
            }
            if (soakedLeft[slot] < soakedLeft[free]) free = slot;
        }
        soaked[free] = entity.getId();
        soakedLeft[free] = DRIPS;
    }

    private static void runOff(ClientLevel level) {
        for (int slot = 0; slot < SOAKED; slot++) {
            if (soakedLeft[slot] == 0) continue;
            var entity = level.getEntity(soaked[slot]);
            float share = soakedLeft[slot]-- / (float) DRIPS;
            if (entity == null || nowWet.contains(soaked[slot])) {
                soakedLeft[slot] = 0;
                continue;
            }
            var box = entity.getBoundingBox();
            float drops = share * share * (0.6f + entity.getBbWidth() * entity.getBbHeight() * 2.2f);
            for (int drop = Math.min(8, (int) (drops + RANDOM.nextFloat())); drop > 0; drop--) {
                // water gathers at the lower edges of a body
                boolean along = RANDOM.nextBoolean();
                double across = 0.1 + RANDOM.nextDouble() * 0.8, side = RANDOM.nextBoolean() ? 0.02 : 0.98;
                double x = Mth.lerp(along ? across : side, box.minX, box.maxX), z = Mth.lerp(along ? side : across, box.minZ, box.maxZ);
                double y = box.minY + entity.getBbHeight() * (0.15 + RANDOM.nextDouble() * RANDOM.nextDouble() * 0.75), ground = ground(level, x, box.minY, z);
                if (Double.isNaN(ground)) continue;
                Decals.drop(x, y, z, ground, (float) (entity.getX() - entity.xo) * 0.5f, 0.0f, (float) (entity.getZ() - entity.zo) * 0.5f, RANDOM.nextInt(5) == 0 ? 1 : 0, 0.8f, 0.92f, 1.0f,
                        Decals.lightAt(x, y, z), true);
            }
        }
    }

    // what a drop let go there comes down on: water, or the top of a block
    static double ground(ClientLevel level, double x, double y, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        for (int by = Mth.floor(y + 0.01), last = by - 6; by >= last; by--) {
            var state = level.getBlockState(POS.set(bx, by, bz));
            if (state.isAir()) continue;
            var fluid = state.getFluidState();
            if (fluid.is(FluidTags.WATER)) return by + fluid.getHeight(level, POS);
            var shape = state.getCollisionShape(level, POS);
            if (!shape.isEmpty()) return by + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private static void wade(Entity entity) {
        var box = entity.getBoundingBox();
        double surface = Decals.surface(Mth.floor(entity.getX()), Mth.floor(box.minY), Mth.floor(entity.getZ()));
        if (Double.isNaN(surface) || surface < box.minY - 0.1 || surface > box.maxY + 0.2) return;
        surface += LIFT;
        double stepX = entity.getX() - entity.xo, stepZ = entity.getZ() - entity.zo;
        double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
        int beat = entity.tickCount + entity.getId();
        float width = Math.max(0.4f, entity.getBbWidth());
        if (step > 0.03) {
            SeaGlow.stir(entity, surface, step, width);
            double ax = stepX / step, az = stepZ / step, sx = -az, sz = ax;
            // a swimmer going at a good pace draws a fainter, narrower V than a boat
            if (step > 0.08 && HoneyduskOptions.boatWake()) Wake.trace(entity.getId(), entity.getX(), surface, entity.getZ(), ax, az, width * 0.45, step, 0.6f);
            if (beat % 5 == 0) Decals.ring(entity.getX(), surface, entity.getZ(), width * 0.9f, width + 1.5f, 30, 0.85f);
            if (beat % 3 == 0) {
                double side = (RANDOM.nextDouble() - 0.5) * width;
                Decals.fleck(entity.getX() - ax * width * 0.6 + sx * side, surface + 0.002, entity.getZ() - az * width * 0.6 + sz * side, 0.4f + RANDOM.nextFloat() * 0.3f,
                        30 + RANDOM.nextInt(24), (float) (sx * side * 0.03), (float) (sz * side * 0.03));
            }
            if (beat % 2 == 0) {
                double side = RANDOM.nextBoolean() ? 1.0 : -1.0;
                Decals.drop(entity.getX() + ax * width * 0.4 + sx * side * width * 0.5, surface + 0.05, entity.getZ() + az * width * 0.4 + sz * side * width * 0.5, surface - LIFT,
                        (float) (sx * side * 0.03 + stepX * 0.5), 0.09f + RANDOM.nextFloat() * 0.07f, (float) (sz * side * 0.03 + stepZ * 0.5), 0, 0.85f, 0.94f, 1.0f,
                        Decals.lightAt(entity.getX(), surface, entity.getZ()), false);
            }
        } else if (beat % 34 == 0) {
            // a body at rest breathes a slow ring out now and then
            Decals.ring(entity.getX(), surface, entity.getZ(), width * 0.9f, width + 1.1f, 44, 0.6f);
        }
    }

    private static void boat(ClientLevel level, Entity boat) {
        double stepX = boat.getX() - boat.xo, stepZ = boat.getZ() - boat.zo;
        double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
        if (step < 0.04) return;
        double surface = Decals.surface(Mth.floor(boat.getX()), Mth.floor(boat.getY()), Mth.floor(boat.getZ()));
        if (Double.isNaN(surface) || Math.abs(surface - boat.getY()) > 1.2) return;
        surface += LIFT;
        double ax = stepX / step, az = stepZ / step, sx = -az, sz = ax;
        SeaGlow.stir(boat, surface, step, 1.4f);
        float speed = (float) Math.min(1.0, step * 3.4);
        // foam churned up behind the stern and, thinner, along the hull
        int puffs = 1 + (int) (speed * 4.0f);
        for (int index = 0; index < puffs; index++) {
            boolean behind = index != 0 || RANDOM.nextBoolean();
            double along = behind ? -0.85 - RANDOM.nextDouble() * 0.5 : -0.7 + RANDOM.nextDouble() * 1.2;
            double side = behind ? (RANDOM.nextDouble() - 0.5) * 1.1 : (RANDOM.nextBoolean() ? 1.0 : -1.0) * (0.66 + RANDOM.nextDouble() * 0.12);
            float size = (behind ? 0.36f + RANDOM.nextFloat() * 0.2f : 0.24f + RANDOM.nextFloat() * 0.12f) * (0.7f + 0.3f * speed);
            Decals.puff(boat.getX() + ax * along + sx * side, surface, boat.getZ() + az * along + sz * side, size, 9 + RANDOM.nextInt(9),
                    (float) (sx * side * 0.04 + stepX * 0.4), (float) (sz * side * 0.04 + stepZ * 0.4));
        }
        if (speed > 0.3f) {
            // the bow cuts a sheet of drops off to either hand, and it falls in an arc beside the hull
            int lit = Decals.lightAt(boat.getX(), surface, boat.getZ());
            if ((boat.tickCount & 7) == 0) hue(level, boat.getX(), surface - 0.1, boat.getZ());
            for (int drops = 2 + (int) (speed * 6.0f); drops > 0; drops--) {
                double side = (drops & 1) == 0 ? 1.0 : -1.0, out = 0.05 + RANDOM.nextDouble() * 0.09 * speed, along = 0.55 + RANDOM.nextDouble() * 0.35;
                float white = 0.3f + RANDOM.nextFloat() * 0.7f;
                Decals.drop(boat.getX() + ax * along + sx * side * 0.55, surface + 0.08, boat.getZ() + az * along + sz * side * 0.55, surface - LIFT, (float) (sx * side * out + stepX * 0.55),
                        (0.1f + RANDOM.nextFloat() * 0.13f) * (0.5f + 0.6f * speed), (float) (sz * side * out + stepZ * 0.55), RANDOM.nextInt(4) == 0 ? 1 : 0,
                        Mth.lerp(white, red, 1.0f), Mth.lerp(white, green, 1.0f), Mth.lerp(white, blue, 1.0f), lit, false);
            }
            for (int hand = -1; hand <= 1; hand += 2) {
                if (RANDOM.nextFloat() > speed) continue;
                burst(boat.getX() + ax * 0.75 + sx * hand * 0.62 + stepX, surface, boat.getZ() + az * 0.75 + sz * hand * 0.62 + stepZ, 0.8f + 0.4f * speed, 6, 0.9f, lit);
            }
        }
        if ((boat.tickCount & 1) == 0) {
            double side = (RANDOM.nextDouble() - 0.5) * 0.8;
            int foam = Decals.foam(boat.getX() - ax * 1.1 + sx * side, surface, boat.getZ() - az * 1.1 + sz * side, 0.4f + RANDOM.nextFloat() * 0.25f + 0.2f * speed, 60 + RANDOM.nextInt(40), 0.9f);
            Decals.drift(foam, (float) (sx * side * 0.03), (float) (sz * side * 0.03));
            Decals.turn(foam, RANDOM.nextInt(4));
        }
        Wake.trace(boat.getId(), boat.getX() - ax * 0.7, surface, boat.getZ() - az * 0.7, ax, az, 0.6, step, 1.0f);
        if ((boat.tickCount & 7) == 0) Decals.ring(boat.getX() - ax * 0.9, surface, boat.getZ() - az * 0.9, 1.0f, 2.5f, 36, 0.6f * speed);
    }

    // whether the game's own drops of a splash are left out, as a body makes its own here
    private static boolean own;

    public static void own(boolean now) { own = now; }

    public static boolean own() { return own && HoneyduskOptions.splashes(); }
}
