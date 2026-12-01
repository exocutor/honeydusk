package honeydusk.light;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.ItemStack;
import honeydusk.HoneyduskOptions;
import honeydusk.render.GroundOcclusion;

public final class DynamicLights {
    // blocks from a source at which its light has faded out
    private static final float REACH = 7.5f;
    // largest squared block distance a source still lights
    private static final int MAX_D2 = 56;
    // how far around a source its light can change a block face
    private static final int SPAN = 9;
    private static final int MAX_SOURCES = 24;
    private static final double RANGE_SQ = 48.0 * 48.0;
    private static final int REBUILDS_PER_TICK = 6;
    private static final int QUEUE_SIZE = 256;
    private static final int[] EMPTY = new int[0];
    // light of a source of each level at each squared distance
    private static final byte[][] FALLOFF = new byte[16][MAX_D2 + 1];
    private static volatile int[] sources = EMPTY;
    private static final int[] gathered = new int[MAX_SOURCES * 4];
    private static final long[] queue = new long[QUEUE_SIZE];
    private static int queueStart;
    private static int queueCount;
    private static ClientLevel world;

    static {
        for (int level = 0; level < 16; level++) {
            for (int distance = 0; distance <= MAX_D2; distance++) {
                FALLOFF[level][distance] = (byte) Math.max(0, Math.round(level * (1.0f - distance / (REACH * REACH))));
            }
        }
    }

    private DynamicLights() {}

    public static void tick(Minecraft game) {
        var level = game.level;
        var player = game.player;
        if (level != world) {
            world = level;
            sources = EMPTY;
            queueCount = 0;
        }
        if (level == null || player == null) return;
        int count = 0;
        boolean meshed = HoneyduskOptions.dynamicLights();
        meshed &= !PostLights.active();
        if (meshed) {
            for (Entity entity : level.entitiesForRendering()) {
                if (count >= MAX_SOURCES) break;
                if (entity.distanceToSqr(player) > RANGE_SQ) continue;
                int light = lightOf(entity);
                if (light <= 0) continue;
                gathered[count * 4] = Mth.floor(entity.getX());
                gathered[count * 4 + 1] = Mth.floor(entity.getY() + entity.getBbHeight() * 0.6);
                gathered[count * 4 + 2] = Mth.floor(entity.getZ());
                gathered[count * 4 + 3] = light;
                count++;
            }
        }
        int[] current = sources;
        if (changed(current, count)) {
            for (int at = 0; at < current.length; at += 4) {
                if (!contains(gathered, count * 4, current, at)) enqueue(level, current[at], current[at + 1], current[at + 2]);
            }
            for (int at = 0; at < count * 4; at += 4) {
                if (!contains(current, current.length, gathered, at)) enqueue(level, gathered[at], gathered[at + 1], gathered[at + 2]);
            }
            int[] published = count == 0 ? EMPTY : new int[count * 4];
            System.arraycopy(gathered, 0, published, 0, count * 4);
            sources = published;
        }
        for (int rebuilt = 0; rebuilt < REBUILDS_PER_TICK && queueCount > 0; rebuilt++) {
            long section = queue[queueStart];
            queueStart = (queueStart + 1) % QUEUE_SIZE;
            queueCount--;
            GroundOcclusion.unchangedBlocks = true;
            game.levelExtractor.setSectionDirty((int) (section >> 40 & 0xFFFFFL) << 12 >> 12,
                    (int) (section >> 20 & 0xFFFFFL) << 12 >> 12, (int) (section & 0xFFFFFL) << 12 >> 12);
            GroundOcclusion.unchangedBlocks = false;
        }
    }

    private static boolean changed(int[] current, int count) {
        if (current.length != count * 4) return true;
        for (int at = 0; at < current.length; at++) {
            if (current[at] != gathered[at]) return true;
        }
        return false;
    }

    private static boolean contains(int[] list, int length, int[] of, int at) {
        for (int index = 0; index < length; index += 4) {
            if (list[index] == of[at] && list[index + 1] == of[at + 1] && list[index + 2] == of[at + 2]
                    && list[index + 3] == of[at + 3]) return true;
        }
        return false;
    }

    private static void enqueue(ClientLevel level, int x, int y, int z) {
        int low = Math.max(level.getMinY(), y - SPAN) >> 4;
        int high = Math.min(level.getMaxY(), y + SPAN) >> 4;
        for (int sectionX = x - SPAN >> 4; sectionX <= x + SPAN >> 4; sectionX++) {
            for (int sectionY = low; sectionY <= high; sectionY++) {
                for (int sectionZ = z - SPAN >> 4; sectionZ <= z + SPAN >> 4; sectionZ++) {
                    long key = ((long) sectionX & 0xFFFFFL) << 40 | ((long) sectionY & 0xFFFFFL) << 20 | (long) sectionZ & 0xFFFFFL;
                    boolean queued = false;
                    for (int index = 0; index < queueCount; index++) {
                        if (queue[(queueStart + index) % QUEUE_SIZE] == key) {
                            queued = true;
                            break;
                        }
                    }
                    if (!queued && queueCount < QUEUE_SIZE) {
                        queue[(queueStart + queueCount) % QUEUE_SIZE] = key;
                        queueCount++;
                    }
                }
            }
        }
    }

    private static int lightOf(Entity entity) {
        if (entity.isOnFire()) return 14;
        if (entity instanceof LivingEntity living) {
            int held = Math.max(stackLight(living.getMainHandItem()), stackLight(living.getOffhandItem()));
            return entity instanceof Blaze ? Math.max(10, held) : held;
        }
        if (entity instanceof ItemEntity dropped) return stackLight(dropped.getItem());
        return entity instanceof AbstractHurtingProjectile ? 12 : 0;
    }

    private static int stackLight(ItemStack stack) { return stack.isEmpty() ? 0 : HeldLight.of(stack.getItem()); }

    public static int raise(int coords, BlockPos pos) {
        int[] current = sources;
        if (current.length == 0) return coords;
        int stored = LightCoordsUtil.block(coords);
        if (stored >= 15) return coords;
        int light = stored;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (int at = 0; at < current.length; at += 4) {
            int dx = x - current[at], dy = y - current[at + 1], dz = z - current[at + 2];
            int distance = dx * dx + dy * dy + dz * dz;
            if (distance <= MAX_D2) {
                int carried = FALLOFF[current[at + 3] & 15][distance];
                if (carried > light) light = carried;
            }
        }
        return light == stored ? coords : LightCoordsUtil.pack(light, LightCoordsUtil.sky(coords));
    }
}
