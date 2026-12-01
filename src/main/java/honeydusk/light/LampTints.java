package honeydusk.light;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import honeydusk.HoneyduskOptions;

public final class LampTints {
    public static boolean on() { return HoneyduskOptions.coloredLight() && !HoneyduskOptions.shaders(); }

    private static final int MOST = 96, EACH = 7;

    private static final class Found {
        final float[] lamps = new float[MOST * EACH];
        int count;
    }

    private static final ThreadLocal<Found> FOUND = ThreadLocal.withInitial(Found::new);

    private LampTints() {}

    public static void begin(SectionPos section) {
        var found = FOUND.get();
        found.count = 0;
        var level = Minecraft.getInstance().level;
        if (level == null || !on()) return;
        for (int chunkX = section.x() - 1; chunkX <= section.x() + 1; chunkX++) {
            for (int chunkZ = section.z() - 1; chunkZ <= section.z() + 1; chunkZ++) {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;
                for (int sectionY = section.y() - 1; sectionY <= section.y() + 1; sectionY++) {
                    int index = chunk.getSectionIndexFromSectionY(sectionY);
                    if (index < 0 || index >= chunk.getSectionsCount()) continue;
                    var blocks = chunk.getSection(index);
                    try {
                        if (blocks.hasOnlyAir() || !blocks.getStates().maybeHas(state -> state.getLightEmission() >= 4)) continue;
                        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                            var state = blocks.getBlockState(x, y, z);
                            int light = state.getLightEmission();
                            if (light < 4 || found.count == MOST) continue;
                            float[] hue = PostLights.hue(state.getBlock());
                            int at = found.count++ * EACH;
                            found.lamps[at] = chunkX * 16 + x + 0.5f;
                            found.lamps[at + 1] = sectionY * 16 + y + 0.5f;
                            found.lamps[at + 2] = chunkZ * 16 + z + 0.5f;
                            found.lamps[at + 3] = hue[0];
                            found.lamps[at + 4] = hue[1];
                            found.lamps[at + 5] = hue[2];
                            found.lamps[at + 6] = light;
                        }
                    } catch (RuntimeException changedUnderfoot) {
                    }
                }
            }
        }
    }

    public static void end() { FOUND.get().count = 0; }

    public static void tint(BlockPos block, BakedQuad quad, QuadInstance face) {
        var found = FOUND.get();
        if (found.count == 0) return;
        for (int corner = 0; corner < 4; corner++) {
            float lit = ((face.getLightCoords(corner) & 0xFFFF) >> 4) / 15.0f;
            if (lit <= 0.0f) continue;
            var place = quad.position(corner);
            float x = block.getX() + place.x(), y = block.getY() + place.y(), z = block.getZ() + place.z();
            float red = 0.0f, green = 0.0f, blue = 0.0f, reached = 0.0f;
            for (int at = 0; at < found.count * EACH; at += EACH) {
                float dx = found.lamps[at] - x, dy = found.lamps[at + 1] - y, dz = found.lamps[at + 2] - z, reach = found.lamps[at + 6];
                float apart = dx * dx + dy * dy + dz * dz;
                if (apart >= reach * reach) continue;
                float near = 1.0f - (float) Math.sqrt(apart) / reach;
                near *= near;
                red += found.lamps[at + 3] * near;
                green += found.lamps[at + 4] * near;
                blue += found.lamps[at + 5] * near;
                reached += near;
            }
            if (reached < 0.02f) continue;
            float most = Math.max(red, Math.max(green, blue));
            float share = 0.5f * Math.min(1.0f, reached * 1.3f) * lit;
            int r = Math.round(255.0f * (1.0f - share * (1.0f - red / most)));
            int g = Math.round(255.0f * (1.0f - share * (1.0f - green / most)));
            int b = Math.round(255.0f * (1.0f - share * (1.0f - blue / most)));
            face.setColor(corner, ARGB.multiply(face.getColor(corner), 0xFF000000 | r << 16 | g << 8 | b));
        }
    }
}