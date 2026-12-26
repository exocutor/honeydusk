package honeydusk.light;

import com.mojang.blaze3d.buffers.Std140Builder;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import honeydusk.HoneyduskOptions;
import honeydusk.render.FogReach;
import honeydusk.visuals.Atmosphere;

// light carried by players, creatures and things: the land takes it in its shader frame by frame, everything else when it is lit
public final class DynamicLights {
    // lights the land's shader takes, nearest first
    public static final int MAX = 16;
    // what the air and the lights add to the game's shared block of shader values: the light the haze takes and the haze itself, then a count and each light
    public static final int EXTRA_BYTES = 48 + 16 + MAX * 16;
    // blocks from a source at which its light has faded out, for what is lit on the processor
    private static final float REACH = 7.5f;
    private static final int MAX_D2 = 56;
    private static final int TRACKED = 48;
    private static final double RANGE_SQ = 56.0 * 56.0;
    // blocks from the camera over which a light grows weaker, down to nothing
    private static final float FAINT = 40.0f, GONE = 56.0f;
    // seconds a light takes to come up and to go out
    private static final float RISE = 0.25f, FALL = 0.45f;
    private static final int[] EMPTY = new int[0];
    // light of a source of each level at each squared distance
    private static final byte[][] FALLOFF = new byte[16][MAX_D2 + 1];
    private static volatile int[] sources = EMPTY;
    private static ClientLevel world;

    private static final Entity[] who = new Entity[TRACKED];
    private static final int[] level = new int[TRACKED];
    private static final float[] shown = new float[TRACKED];
    private static final boolean[] seen = new boolean[TRACKED];
    // the level each source has in this frame, eased in and out and weaker far off
    private static final float[] carried = new float[TRACKED];
    // what the frame takes, and how far each source lies from the camera, squared
    private static final float[] place = new float[MAX * 4];
    private static final double[] away = new double[TRACKED];
    private static int tracked;
    private static long lastNanos;
    private static float reached;

    static {
        for (int light = 0; light < 16; light++) {
            for (int distance = 0; distance <= MAX_D2; distance++) {
                FALLOFF[light][distance] = (byte) Math.max(0, Math.round(light * (1.0f - distance / (REACH * REACH))));
            }
        }
    }

    private DynamicLights() {}

    public static void tick(Minecraft game) {
        var current = game.level;
        var player = game.player;
        if (current != world) {
            world = current;
            sources = EMPTY;
            tracked = 0;
            java.util.Arrays.fill(who, null);
        }
        if (current == null || player == null) return;
        java.util.Arrays.fill(seen, 0, tracked, false);
        int count = 0;
        int[] gathered = new int[TRACKED * 4];
        float strength = HoneyduskOptions.carriedStrength();
        if (HoneyduskOptions.dynamicLights()) {
            for (Entity entity : current.entitiesForRendering()) {
                double far = entity.distanceToSqr(player);
                if (far > RANGE_SQ) continue;
                int light = lightOf(entity);
                if (light <= 0) continue;
                light = Math.max(1, Math.round(light * strength));
                int slot = -1;
                for (int index = 0; index < tracked; index++) {
                    if (who[index] == entity) {
                        slot = index;
                        break;
                    }
                }
                if (slot < 0) {
                    if (tracked >= TRACKED) continue;
                    slot = tracked++;
                    who[slot] = entity;
                    shown[slot] = 0.0f;
                    carried[slot] = 0.0f;
                }
                level[slot] = light;
                seen[slot] = true;
                light = Math.round(Math.min(15, light) * near(far));
                if (light > 0 && count < TRACKED) {
                    gathered[count * 4] = Mth.floor(entity.getX());
                    gathered[count * 4 + 1] = Mth.floor(entity.getY() + entity.getBbHeight() * 0.6);
                    gathered[count * 4 + 2] = Mth.floor(entity.getZ());
                    gathered[count * 4 + 3] = light;
                    count++;
                }
            }
        }
        if (count > 0 || sources.length > 0) honeydusk.render.LightSpots.changed();
        sources = count == 0 ? EMPTY : java.util.Arrays.copyOf(gathered, count * 4);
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

    // how much of a light is left at this squared distance from the camera
    private static float near(double far) {
        float part = Math.clamp((GONE - (float) Math.sqrt(far)) / (GONE - FAINT), 0.0f, 1.0f);
        return part * part * (3.0f - 2.0f * part);
    }

    // the land's lights for this frame, each from the camera, with its level eased in and out
    public static void write(Std140Builder block, Vec3 camera) {
        long now = honeydusk.Clock.nanos();
        float seconds = lastNanos == 0L ? 0.016f : Math.min(0.25f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (int slot = 0; slot < tracked; slot++) {
            boolean here = seen[slot] && who[slot] != null && !who[slot].isRemoved();
            shown[slot] = here ? Math.min(1.0f, shown[slot] + seconds / RISE) : shown[slot] - seconds / FALL;
            if (shown[slot] <= 0.0f && !here) {
                int last = --tracked;
                who[slot] = who[last];
                level[slot] = level[last];
                shown[slot] = shown[last];
                carried[slot] = carried[last];
                seen[slot] = seen[last];
                who[last] = null;
                slot--;
            }
        }
        java.util.Arrays.fill(place, 0.0f);
        for (int slot = 0; slot < tracked && camera != null; slot++) {
            away[slot] = who[slot] == null ? Double.MAX_VALUE : who[slot].getPosition(partial).distanceToSqr(camera);
            carried[slot] = who[slot] == null ? 0.0f : level[slot] * shown[slot] * shown[slot] * (3.0f - 2.0f * shown[slot]) * near(away[slot]);
        }
        int count = 0;
        float reach = 0.0f;
        for (; count < MAX && camera != null; count++) {
            int best = -1;
            double nearest = Double.MAX_VALUE;
            for (int slot = 0; slot < tracked; slot++) {
                if (away[slot] < nearest) {
                    nearest = away[slot];
                    best = slot;
                }
            }
            if (best < 0) break;
            away[best] = Double.MAX_VALUE;
            var entity = who[best];
            var at = entity.getPosition(partial);
            place[count * 4] = (float) (at.x - camera.x);
            place[count * 4 + 1] = (float) (at.y + entity.getBbHeight() * 0.6 - camera.y);
            place[count * 4 + 2] = (float) (at.z - camera.z);
            place[count * 4 + 3] = carried[best];
            reach = Math.max(reach, Vector3f.length(place[count * 4], place[count * 4 + 1], place[count * 4 + 2]) + carried[best]);
        }
        float[] air = Atmosphere.airlight();
        block.putVec4(air[0], air[1], air[2], air[3]);
        block.putVec4(Atmosphere.opened(), Atmosphere.nightAir(), Atmosphere.auroraAir(), 0.0f);
        block.putVec4(FogReach.color(0), FogReach.color(1), FogReach.color(2), FogReach.start());
        if (honeydusk.budget.Meter.mutes("dynamic-lights")) count = 0;
        reached = count == 0 ? 0.0f : reach;
        block.putVec4(count, reach * reach, 0.0f, 0.0f);
        for (int index = 0; index < MAX; index++) block.putVec4(place[index * 4], place[index * 4 + 1], place[index * 4 + 2], place[index * 4 + 3]);
    }

    // how far off the land still takes the lights of this frame
    public static float reach() { return reached; }

    // a creature or a thing takes the light of the carried lights near it, measured from where it is drawn this frame
    public static int lightUp(int coords, Entity entity, float partial) {
        if (tracked == 0) return coords;
        int stored = LightCoordsUtil.block(coords);
        if (stored >= 15) return coords;
        double x = Mth.lerp(partial, entity.xo, entity.getX()), y = Mth.lerp(partial, entity.yo, entity.getY()) + entity.getBbHeight() * 0.5;
        double z = Mth.lerp(partial, entity.zo, entity.getZ());
        float light = stored;
        for (int slot = 0; slot < tracked; slot++) {
            var source = who[slot];
            if (source == null) continue;
            double far = Math.sqrt(Mth.lengthSquared(x - Mth.lerp(partial, source.xo, source.getX()),
                    y - (Mth.lerp(partial, source.yo, source.getY()) + source.getBbHeight() * 0.6), z - Mth.lerp(partial, source.zo, source.getZ())));
            light = Math.max(light, (float) (carried[slot] - far));
        }
        int raised = Math.min(15, Math.round(light));
        return raised <= stored ? coords : LightCoordsUtil.pack(raised, LightCoordsUtil.sky(coords));
    }

    // a block lit on the processor, a creature or a thing, takes the light of the sources near it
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
