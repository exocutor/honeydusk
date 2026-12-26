package honeydusk.light;

import com.mojang.blaze3d.buffers.Std140Builder;
import honeydusk.HoneyduskOptions;
import honeydusk.budget.Meter;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public final class PostLights {
    // lights one frame can hold
    public static final int MAX = 16;
    private static final int TRACKED = 48;
    // experience orbs that give light at one time
    private static final int MAX_ORBS = 3;
    private static final double RANGE_SQ = 56.0 * 56.0;
    // colour of each kind of light, brightest channel 1
    private static final float[][] HUES = {
        {1.0f, 0.93f, 0.82f}, {1.0f, 0.5f, 0.18f}, {1.0f, 0.74f, 0.42f}, {1.0f, 0.85f, 0.45f}, {1.0f, 0.25f, 0.2f},
        {0.7f, 0.4f, 1.0f}, {0.35f, 0.85f, 1.0f}, {1.0f, 0.55f, 0.25f}, {1.0f, 0.5f, 0.85f}, {0.5f, 1.0f, 0.55f}
    };
    private static final int WARM_WHITE = 0, LAVA = 1, FLAME = 2, GOLD = 3, RED = 4, VIOLET = 5, CYAN = 6, EMBER = 7, PINK = 8, GREEN = 9;
    private static final ConcurrentHashMap<Block, Byte> KINDS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<EntityType<?>, Integer> OWN = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Item, Integer> HELD = new ConcurrentHashMap<>();

    private static final int[] carrier = new int[TRACKED], kind = new int[TRACKED], level = new int[TRACKED];
    private static final double[] atX = new double[TRACKED], atY = new double[TRACKED], atZ = new double[TRACKED];
    private static final float[] shown = new float[TRACKED];
    private static final boolean[] seen = new boolean[TRACKED];
    private static final Entity[] who = new Entity[TRACKED];
    // how far each lies from the camera, squared
    private static final double[] away = new double[TRACKED];
    private static int tracked;
    private static long lastNanos;
    private static Object scannedWorld;
    private static long scannedTick = Long.MIN_VALUE;

    // what the frame takes: place from the camera and reach, then colour and how much light it adds
    private static final float[] place = new float[MAX * 4], color = new float[MAX * 4];
    private static int count;
    private static float reach;
    private static float hueStrength, carriedStrength;

    private PostLights() {}

    public static boolean active() {
        return HoneyduskOptions.shaders() && (HoneyduskOptions.dynamicLights() || HoneyduskOptions.coloredLight());
    }

    public static void forget() {
        java.util.Arrays.fill(who, null);
        tracked = 0;
        scannedWorld = null;
    }

    private static int kindOf(String name) {
        if (name.contains("lava")) return LAVA;
        if (name.contains("magma")) return EMBER;
        // the end portal's own stars are blue-green
        if (name.startsWith("end_portal") || name.contains("soul") || name.contains("sea_") || name.contains("conduit") || name.contains("beacon") || name.contains("sculk")
                || name.contains("glow_lichen") || name.contains("glow_squid") || name.contains("glow_ink") || name.contains("prismarine")
                || name.contains("allay") || name.contains("vex")) return CYAN;
        if (name.contains("verdant") || name.contains("experience") || name.contains("slime") || name.contains("firefly")) return GREEN;
        if (name.contains("pearlescent")) return PINK;
        if (name.contains("portal") || name.contains("gateway") || name.contains("amethyst") || name.contains("crying") || name.contains("respawn_anchor")
                || name.contains("enchanting") || name.contains("dragon") || name.contains("end_crystal") || name.contains("shulker_bullet")) return VIOLET;
        if (name.contains("redstone_lamp")) return FLAME;
        if (name.contains("redstone") || name.contains("repeater") || name.contains("comparator")) return RED;
        if (name.contains("glowstone") || name.contains("lamp") || name.contains("shroomlight") || name.contains("bulb") || name.contains("ochre")
                || name.contains("brewing") || name.contains("blaze") || name.contains("spectral")) return GOLD;
        if (name.contains("torch") || name.contains("fire") || name.contains("lantern") || name.contains("furnace") || name.contains("smoker")
                || name.contains("candle") || name.contains("tnt") || name.contains("creeper")) return FLAME;
        return WARM_WHITE;
    }

    public static float[] hue(Block block) {
        return HUES[KINDS.computeIfAbsent(block, each -> (byte) kindOf(BuiltInRegistries.BLOCK.getKey(each).getPath()))];
    }

    private static int own(Entity entity) { return OWN.computeIfAbsent(entity.getType(), PostLights::ownOf); }

    private static int ownOf(EntityType<?> type) {
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        int light = switch (name) {
            case "glow_squid" -> 9;
            case "blaze" -> 11;
            case "magma_cube" -> 8;
            case "allay", "vex" -> 6;
            case "experience_orb" -> 1;
            case "end_crystal" -> 13;
            case "tnt" -> 9;
            case "fireball", "small_fireball", "dragon_fireball" -> 12;
            case "firework_rocket" -> 11;
            case "lightning_bolt" -> 15;
            case "spectral_arrow" -> 7;
            case "wither", "wither_skull" -> 8;
            case "ender_dragon" -> 10;
            case "glow_item_frame" -> 5;
            case "shulker_bullet" -> 6;
            default -> 0;
        };
        return light == 0 ? 0 : kindOf(name) << 8 | light;
    }

    private static int carried(Entity entity) {
        int light = own(entity);
        if (entity.isOnFire() && (light & 255) < 14) light = FLAME << 8 | 14;
        if (entity instanceof LivingEntity living) {
            int main = stack(living.getMainHandItem()), off = stack(living.getOffhandItem());
            int held = (main & 255) >= (off & 255) ? main : off;
            if ((held & 255) > (light & 255)) light = held;
        } else if (entity instanceof ItemEntity dropped) {
            int lying = stack(dropped.getItem());
            if ((lying & 255) > (light & 255)) light = lying;
        }
        return light;
    }

    private static int stack(ItemStack stack) {
        return stack.isEmpty() ? 0 : HELD.computeIfAbsent(stack.getItem(), PostLights::heldOf);
    }

    private static int heldOf(Item item) {
        int light = HeldLight.of(item);
        return light <= 0 ? 0 : kindOf(BuiltInRegistries.ITEM.getKey(item).getPath()) << 8 | light;
    }

    public static void gather(Minecraft game, Vec3 camera, float partialTick, float sunlit) {
        count = 0;
        reach = 0.0f;
        var world = game.level;
        if (world == null || !active()) return;
        long now = honeydusk.Clock.nanos();
        float seconds = lastNanos == 0L ? 0.016f : Math.min(0.25f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        float up = seconds / 0.4f, down = seconds / 0.7f;
        hueStrength = (1.0f - 0.8f * sunlit) * HoneyduskOptions.lampStrength();
        carriedStrength = (1.0f - 0.7f * sunlit) * HoneyduskOptions.carriedStrength();

        long tick = world.getGameTime();
        if (scannedWorld != world || scannedTick != tick) {
            scannedWorld = world;
            scannedTick = tick;
            java.util.Arrays.fill(seen, 0, tracked, false);
            if (HoneyduskOptions.dynamicLights()) {
                int orbs = 0;
                for (Entity entity : world.entitiesForRendering()) {
                    int light = carried(entity);
                    if (light == 0 || entity.position().distanceToSqr(camera) > RANGE_SQ) continue;
                    // a burst of experience is one faint glow, not a lamp for every orb
                    if (entity instanceof ExperienceOrb && ++orbs > MAX_ORBS) continue;
                    int slot = -1;
                    for (int index = 0; index < tracked; index++) {
                        if (carrier[index] == entity.getId()) {
                            slot = index;
                            break;
                        }
                    }
                    if (slot < 0) {
                        if (tracked >= TRACKED) continue;
                        slot = tracked++;
                        carrier[slot] = entity.getId();
                        shown[slot] = 0.0f;
                    }
                    who[slot] = entity;
                    kind[slot] = light >> 8;
                    level[slot] = light & 255;
                    seen[slot] = true;
                }
            }
        }
        for (int slot = 0; slot < tracked; slot++) {
            var entity = who[slot];
            if (!seen[slot] || entity == null) continue;
            if (entity.isRemoved()) {
                seen[slot] = false;
                continue;
            }
            var at = entity.getPosition(partialTick);
            atX[slot] = at.x;
            atY[slot] = at.y + entity.getBbHeight() * 0.6;
            atZ[slot] = at.z;
        }
        for (int slot = 0; slot < tracked; slot++) {
            // a light that is going keeps its colour and reach to the end, only its strength falls
            shown[slot] = seen[slot] ? Math.min(1.0f, shown[slot] + up) : shown[slot] - down;
            if (!seen[slot] && shown[slot] <= 0.0f) {
                int last = --tracked;
                carrier[slot] = carrier[last];
                kind[slot] = kind[last];
                level[slot] = level[last];
                atX[slot] = atX[last];
                atY[slot] = atY[last];
                atZ[slot] = atZ[last];
                shown[slot] = shown[last];
                seen[slot] = seen[last];
                who[slot] = who[last];
                who[last] = null;
                slot--;
            }
        }
        // the lights nearest the camera, each fades with distance long before it could be crowded out
        for (int slot = 0; slot < tracked; slot++) away[slot] = Mth.lengthSquared(atX[slot] - camera.x, atY[slot] - camera.y, atZ[slot] - camera.z);
        for (int pick = 0; pick < MAX; pick++) {
            int best = -1;
            double bestDistance = Double.MAX_VALUE;
            for (int slot = 0; slot < tracked; slot++) {
                if (away[slot] < bestDistance) {
                    bestDistance = away[slot];
                    best = slot;
                }
            }
            if (best < 0) break;
            away[best] = Double.MAX_VALUE;
            var hue = HUES[kind[best]];
            float far = smooth(1.0f - Math.clamp(((float) Math.sqrt(bestDistance) - 40.0f) / 16.0f, 0.0f, 1.0f));
            int at = count * 4;
            place[at] = (float) (atX[best] - camera.x);
            place[at + 1] = (float) (atY[best] - camera.y);
            place[at + 2] = (float) (atZ[best] - camera.z);
            // even a faint light reaches a few blocks
            place[at + 3] = (3.0f + level[best] * 0.8f) * (0.5f + 0.5f * HoneyduskOptions.carriedStrength());
            color[at] = hue[0];
            color[at + 1] = hue[1];
            color[at + 2] = hue[2];
            color[at + 3] = smooth(shown[best]) * far * (0.35f + 0.65f * level[best] / 15.0f);
            reach = Math.max(reach, (float) Math.sqrt(bestDistance) + place[at + 3]);
            count++;
        }
    }

    private static float smooth(float share) {
        float clamped = Math.clamp(share, 0.0f, 1.0f);
        return clamped * clamped * (3.0f - 2.0f * clamped);
    }

    // a carried light flickers a little, each at its own moment
    private static float flicker(int index, float time) {
        if (!HoneyduskOptions.breathingLight()) return 1.0f;
        return (float) (1.0 - 0.07 * (1.0 + Math.sin(time * 9.0 + index * 2.4) * Math.sin(time * 5.3 + index)));
    }

    public static int count() { return count; }

    public static void write(Std140Builder block, float time) {
        block.putVec4(Meter.mutes("dynamic-lights") ? 0 : count, LightVolume.lit() && !Meter.mutes("colored-light") ? hueStrength : 0.0f, carriedStrength, reach * reach);
        for (int index = 0; index < MAX; index++) {
            int at = index * 4;
            if (index < count) block.putVec4(place[at], place[at + 1], place[at + 2], place[at + 3]);
            else block.putVec4(0.0f, 0.0f, 0.0f, 1.0f);
        }
        for (int index = 0; index < MAX; index++) {
            int at = index * 4;
            if (index < count) block.putVec4(color[at], color[at + 1], color[at + 2], color[at + 3] * flicker(index, time));
            else block.putVec4(0.0f, 0.0f, 0.0f, 0.0f);
        }
    }
}
