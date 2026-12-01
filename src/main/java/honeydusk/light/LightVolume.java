package honeydusk.light;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import honeydusk.HoneyduskOptions;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public final class LightVolume {
    // cells along x and z, and along y, blocks to a cell
    public static final int ACROSS = 64, UP = 32, CELL = 2;
    // the layers lie in the texture eight to a row
    public static final int WIDTH = ACROSS * 8, HEIGHT = ACROSS * (UP / 8);
    public static final String INPUT = "honeydusk:light_volume";
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("honeydusk", "textures/effect/light_volume.png");
    private static final int TICKS_BETWEEN = 6;
    // lamps closer together than this many blocks count as one at their middle
    private static final int CLUSTER = 4;

    private static ClientLevel world;
    private static int sinceScan = TICKS_BETWEEN;
    // the picture of the cells last worked out, waiting to be put into the texture
    private static volatile NativeImage ready;
    // the lamps a look around has found, waiting for the game's thread
    private static volatile Long2ObjectOpenHashMap<float[]> found;
    // the middle cell of the look around under way
    private static int middleX, middleY, middleZ;
    private static volatile boolean working;
    // whether the last look around found any lamp at all, with none, the frame has no colours to read
    private static volatile boolean lit;
    private static Texture texture;
    private static final NativeImage[] images = new NativeImage[2];
    private static int turn;

    private LightVolume() {}

    private static final class Texture extends AbstractTexture {
        Texture() {
            var device = RenderSystem.getDevice();
            texture = device.createTexture(() -> "Honeydusk light volume", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
                    GpuFormat.RGBA8_UNORM, WIDTH, HEIGHT, 1, 1);
            textureView = device.createTextureView(texture);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    public static boolean on() { return HoneyduskOptions.shaders() && HoneyduskOptions.coloredLight(); }

    public static boolean lit() { return on() && lit; }

    private static boolean lamp(BlockState state) { return state.getLightEmission() >= 4; }

    private record Held(net.minecraft.world.level.chunk.LevelChunkSection section, int chunkX, int sectionY, int chunkZ) {}

    public static void tick(Minecraft game) {
        var level = game.level;
        var viewer = game.getCameraEntity();
        if (level != world) {
            world = level;
            lit = false;
            found = null;
            working = false;
            sinceScan = TICKS_BETWEEN;
        }
        if (level == null || viewer == null || !on()) return;
        var lamps = found;
        if (lamps != null) {
            found = null;
            finish(lamps);
            return;
        }
        if (working || ++sinceScan < TICKS_BETWEEN) return;
        sinceScan = 0;
        int centerX = Mth.floor(viewer.getX()), centerY = Mth.floor(viewer.getEyeY()), centerZ = Mth.floor(viewer.getZ());
        int reachAcross = ACROSS * CELL / 2 + 16, reachUp = UP * CELL / 2 + 16;
        int lowY = Math.max(level.getMinY(), centerY - reachUp), highY = Math.min(level.getMaxY(), centerY + reachUp);
        var sections = new java.util.ArrayList<Held>();
        for (int chunkX = centerX - reachAcross >> 4; chunkX <= centerX + reachAcross >> 4; chunkX++) {
            for (int chunkZ = centerZ - reachAcross >> 4; chunkZ <= centerZ + reachAcross >> 4; chunkZ++) {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;
                for (int sectionY = lowY >> 4; sectionY <= highY >> 4; sectionY++) {
                    var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sectionY));
                    if (!section.hasOnlyAir()) sections.add(new Held(section, chunkX, sectionY, chunkZ));
                }
            }
        }
        middleX = Math.floorDiv(centerX, CELL);
        middleY = Math.floorDiv(centerY, CELL);
        middleZ = Math.floorDiv(centerZ, CELL);
        working = true;
        CompletableFuture.runAsync(() -> {
            try {
                found = scan(sections);
            } catch (RuntimeException changedUnderfoot) {
                working = false;
            }
        });
    }

    private static Long2ObjectOpenHashMap<float[]> scan(java.util.List<Held> sections) {
        var lamps = new Long2ObjectOpenHashMap<float[]>();
        for (var held : sections) {
            var section = held.section;
            if (!section.getStates().maybeHas(LightVolume::lamp)) continue;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        var state = section.getBlockState(x, y, z);
                        int light = state.getLightEmission();
                        if (light < 4) continue;
                        int worldX = held.chunkX * 16 + x, worldY = held.sectionY * 16 + y, worldZ = held.chunkZ * 16 + z;
                        long cell = (long) (Math.floorDiv(worldX, CLUSTER) & 0xFFFFF) << 40 | (long) (Math.floorDiv(worldY, CLUSTER) & 0xFFFFF) << 20
                                | (long) (Math.floorDiv(worldZ, CLUSTER) & 0xFFFFF);
                        var lamp = lamps.get(cell);
                        if (lamp == null) lamps.put(cell, lamp = new float[9]);
                        lamp[0] += worldX + 0.5f;
                        lamp[1] += worldY + 0.5f;
                        lamp[2] += worldZ + 0.5f;
                        lamp[3] = Math.max(lamp[3], light);
                        lamp[7] += 1.0f;
                        if (state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
                            lamp[8] += 1.0f;
                        } else {
                            var hue = PostLights.hue(state.getBlock());
                            lamp[4] += hue[0];
                            lamp[5] += hue[1];
                            lamp[6] += hue[2];
                        }
                    }
                }
            }
        }
        return lamps;
    }

    private static void finish(Long2ObjectOpenHashMap<float[]> found) {
        lit = !found.isEmpty();
        var place = new net.minecraft.core.BlockPos.MutableBlockPos();
        var lamps = new float[found.size() * 7];
        int at = 0;
        for (var lamp : found.values()) {
            float share = 1.0f / lamp[7];
            float x = lamp[0] * share, y = lamp[1] * share, z = lamp[2] * share;
            if (lamp[8] > 0.0f) {
                // lava lights in the hue of its biome, found once for each cluster of it
                int lava = honeydusk.visuals.BiomeTints.lavaHue(place.set(Mth.floor(x), Mth.floor(y), Mth.floor(z)));
                float most = Math.max(1, Math.max(lava >> 16 & 255, Math.max(lava >> 8 & 255, lava & 255)));
                lamp[4] += lamp[8] * (lava >> 16 & 255) / most;
                lamp[5] += lamp[8] * (lava >> 8 & 255) / most;
                lamp[6] += lamp[8] * (lava & 255) / most;
            }
            lamps[at++] = x;
            lamps[at++] = y;
            lamps[at++] = z;
            // lamps side by side reach a little further than one
            lamps[at++] = lamp[3] + Math.min(3.0f, (float) Math.sqrt(lamp[7]) - 1.0f);
            lamps[at++] = lamp[4] * share;
            lamps[at++] = lamp[5] * share;
            lamps[at++] = lamp[6] * share;
        }
        int cellX = middleX, cellY = middleY, cellZ = middleZ;
        var into = images[turn ^= 1];
        CompletableFuture.runAsync(() -> {
            try {
                int[] pixels = cells(lamps, cellX, cellY, cellZ);
                if (into != null) {
                    for (int y = 0; y < HEIGHT; y++) {
                        for (int x = 0; x < WIDTH; x++) into.setPixel(x, y, pixels[y * WIDTH + x]);
                    }
                    ready = into;
                }
            } finally {
                working = false;
            }
        });
    }
    private static int[] cells(float[] lamps, int middleX, int middleY, int middleZ) {
        int count = ACROSS * UP * ACROSS;
        float[] red = new float[count], green = new float[count], blue = new float[count], weight = new float[count];
        for (int at = 0; at < lamps.length; at += 7) {
            float x = lamps[at], y = lamps[at + 1], z = lamps[at + 2], reach = lamps[at + 3];
            int span = (int) Math.ceil(reach / CELL);
            int lampX = Mth.floor(x / CELL), lampY = Mth.floor(y / CELL), lampZ = Mth.floor(z / CELL);
            for (int cy = Math.max(lampY - span, middleY - UP / 2); cy <= Math.min(lampY + span, middleY + UP / 2 - 1); cy++) {
                float dy = cy * CELL + 1.0f - y;
                for (int cz = Math.max(lampZ - span, middleZ - ACROSS / 2); cz <= Math.min(lampZ + span, middleZ + ACROSS / 2 - 1); cz++) {
                    float dz = cz * CELL + 1.0f - z;
                    for (int cx = Math.max(lampX - span, middleX - ACROSS / 2); cx <= Math.min(lampX + span, middleX + ACROSS / 2 - 1); cx++) {
                        float dx = cx * CELL + 1.0f - x;
                        float near = 1.0f - (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / reach;
                        if (near <= 0.0f) continue;
                        near *= near;
                        int index = ((cy & UP - 1) * ACROSS + (cz & ACROSS - 1)) * ACROSS + (cx & ACROSS - 1);
                        red[index] += lamps[at + 4] * near;
                        green[index] += lamps[at + 5] * near;
                        blue[index] += lamps[at + 6] * near;
                        weight[index] += near;
                    }
                }
            }
        }
        int[] pixels = new int[WIDTH * HEIGHT];
        for (int layer = 0; layer < UP; layer++) {
            int left = layer % 8 * ACROSS, top = layer / 8 * ACROSS;
            for (int z = 0; z < ACROSS; z++) {
                for (int x = 0; x < ACROSS; x++) {
                    int index = (layer * ACROSS + z) * ACROSS + x;
                    float sum = weight[index];
                    if (sum <= 0.0f) continue;
                    float high = Math.max(red[index], Math.max(green[index], blue[index]));
                    // the mixed colour at full brightness, and how much light arrives
                    pixels[(top + z) * WIDTH + left + x] = Math.round(Math.min(1.0f, sum * 1.4f) * 255.0f) << 24 | Math.round(red[index] / high * 255.0f) << 16
                            | Math.round(green[index] / high * 255.0f) << 8 | Math.round(blue[index] / high * 255.0f);
                }
            }
        }
        return pixels;
    }

    public static void prepare() {
        if (texture != null) return;
        texture = new Texture();
        images[0] = new NativeImage(NativeImage.Format.RGBA, WIDTH, HEIGHT, true);
        images[1] = new NativeImage(NativeImage.Format.RGBA, WIDTH, HEIGHT, true);
        Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
    }

    public static void frame() {
        var image = ready;
        if (image == null || texture == null) return;
        ready = null;
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getTexture(), image);
    }
}
