package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;

// a little whirlwind that picks fallen leaves up from the ground, carries them round and lets them down again
public final class Whirls {
    private static final Random RANDOM = new Random();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    // how wide and how high it reaches in blocks, and how many ticks it takes to gather and to die down
    private static final float WIDE = 2.4f, HIGH = 3.6f, GATHERS = 30.0f, DIES = 50.0f;
    // one comes up about this many ticks after the last, and sooner in a stronger wind
    private static final int BETWEEN = 900;
    private static double x, y, z;
    private static int age, life, rest = BETWEEN / 3;
    private static float spin;

    private Whirls() {}

    static void clear() { life = 0; }

    // sets one going a few blocks ahead of the viewer, with leaves for it to take
    public static boolean test(ClientLevel level, Entity viewer) {
        float yaw = viewer.getYRot() * Mth.DEG_TO_RAD;
        double at = viewer.getX() - Mth.sin(yaw) * 5.0, on = viewer.getZ() + Mth.cos(yaw) * 5.0;
        if (!begin(level, at, on, viewer.getY())) return false;
        int tint = level.getBiome(POS.set(Mth.floor(x), Mth.floor(y), Mth.floor(z))).value().getFoliageColor();
        for (int leaf = 0; leaf < 26; leaf++) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI, out = Mth.sqrt(RANDOM.nextFloat()) * WIDE, dry = RANDOM.nextFloat() * 0.7f;
            Decals.turn(Decals.add(Decals.PETAL, Decals.CELL_LEAF, x + Mth.cos(angle) * out, y + 0.012, z + Mth.sin(angle) * out, 1.0f, 1.0f, 600,
                    Mth.lerp(dry, (tint >> 16 & 255) / 255.0f, 0.62f), Mth.lerp(dry, (tint >> 8 & 255) / 255.0f, 0.42f), Mth.lerp(dry, (tint & 255) / 255.0f, 0.2f), 1.0f), leaf);
        }
        return true;
    }

    private static boolean begin(ClientLevel level, double px, double pz, double near) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(px), Mth.floor(pz));
        if (Math.abs(top - near) > 6.0 || !level.getFluidState(POS.set(Mth.floor(px), top - 1, Mth.floor(pz))).isEmpty()) return false;
        x = px;
        y = top;
        z = pz;
        age = 0;
        life = 130 + RANDOM.nextInt(90);
        spin = RANDOM.nextBoolean() ? 1.0f : -1.0f;
        rest = BETWEEN / 2 + RANDOM.nextInt(BETWEEN);
        return true;
    }

    static void tick(ClientLevel level, Entity viewer, float rain) {
        if (life == 0) {
            if (rest > 0) rest -= Wind.strength(level) > 0.4f ? 2 : 1;
            else if (rain < 0.1f && HoneyduskOptions.leafLitter()) {
                // it comes up where leaves lie, in a gust
                int leaf = Decals.pick(Decals.PETAL, RANDOM);
                if (leaf >= 0 && Decals.loose(leaf) && Gusts.at(Decals.x(leaf), Decals.z(leaf)) > 0.4f) begin(level, Decals.x(leaf), Decals.z(leaf), viewer.getY());
            }
            return;
        }
        if (++age >= life) {
            life = 0;
            return;
        }
        float power = Math.min(1.0f, Math.min(age / GATHERS, (life - age) / DIES)), windX = Wind.x(level), windZ = Wind.z(level);
        // it wanders with the wind, a little this way and that
        double nextX = x + windX * 0.09 + Mth.sin(age * 0.06f) * 0.03, nextZ = z + windZ * 0.09 + Mth.cos(age * 0.047f) * 0.03;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(nextX), Mth.floor(nextZ));
        if (Math.abs(top - y) > 1.5) life = Math.min(life, age + (int) (DIES * power) + 1);
        else {
            x = nextX;
            z = nextZ;
            y += (top - y) * 0.2;
        }
        for (int slot = 0; slot < Decals.most(); slot++) {
            if (!Decals.loose(slot)) continue;
            double offX = Decals.x(slot) - x, offZ = Decals.z(slot) - z, up = Decals.y(slot) - y;
            double away = Math.sqrt(offX * offX + offZ * offZ);
            if (away > WIDE || up < -1.0 || up > HIGH + 1.5) continue;
            float held = power * (float) (1.0 - away / WIDE * 0.5);
            if (!Decals.flying(slot)) {
                // the leaves on the ground let go one after another
                if (RANDOM.nextFloat() < held * 0.07f) Decals.loft(slot, 0.0f, 0.16f + RANDOM.nextFloat() * 0.08f, 0.0f);
                continue;
            }
            // round the middle, drawn to a ring that widens upwards, and up until the top of it
            float round = 0.26f * held * spin, ring = 0.5f + (float) Math.max(0.0, up) * 0.32f, near = (float) Math.max(0.15, away);
            float pull = (ring - near) * 0.06f * held;
            Decals.steer(slot, (float) (-offZ / near) * round + (float) (offX / near) * pull + windX * 0.09f, (float) (offX / near) * round + (float) (offZ / near) * pull + windZ * 0.09f,
                    held * 0.012f * (float) Math.max(-0.5, 1.0 - up / (HIGH * (0.55 + (slot & 7) * 0.07))), 0.3f * held);
        }
    }
}
