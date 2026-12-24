package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;

// the land seen lately is drawn first, then the graphics card holds every other section against the depth of this very frame
// and draws those that reach in front of it
public final class LandSight {
    // the rows of the tables on the card
    private static final int SECTIONS = 256, COMMAND_WORDS = 5, COMMANDS = 256;
    // frames a section is still drawn first after it was last in sight
    private static final int KEPT = 12;
    // frames between two times the list is parted again while nothing else has changed it
    private static final int PARTED = 12;
    private static final int LEVELS = 4;
    // asking the card costs about as much as drawing so many hidden sections, and so many more for each million pixels of the picture
    private static final int WORTH = 60, WORTH_A_MILLION = 65;
    // where fewer are hidden everything is drawn at once and the card is asked again after so many frames
    private static final int RESTED = 40;

    record Group(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws, boolean far) {}

    private static final BindGroupLayout NEARER = BindGroupLayout.builder().withUniform("Nearer", UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final RenderPipeline FARTHEST_OF_FOUR = LandPasses.pipeline("farthest_4", GpuFormat.R32_FLOAT, Map.of("STEP", 4), NEARER);
    private static final RenderPipeline FARTHEST_OF_TWO = LandPasses.pipeline("farthest_2", GpuFormat.R32_FLOAT, Map.of("STEP", 2), NEARER);
    private static final RenderPipeline SIGHT = LandPasses.pipeline("sight", GpuFormat.R8_UINT, Map.of("ROW", SECTIONS), BindGroupLayouts.GLOBALS, BindGroupLayouts.PROJECTION,
            BindGroupLayout.builder().withUniform("TerrainUniform", UniformType.UNIFORM_BUFFER)
            .withUniform("Boxes", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_SINT).withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("Far0", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Far1", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("Far2", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Far3", UniformType.COMBINED_IMAGE_SAMPLER).build());
    private static final RenderPipeline FILTER = LandPasses.pipeline("commands", GpuFormat.R32_UINT, Map.of("ROW", COMMANDS * COMMAND_WORDS, "SECTIONS", SECTIONS),
            BindGroupLayout.builder().withUniform("Commands", UniformType.TEXEL_BUFFER, GpuFormat.R32_UINT).withUniform("Seen", UniformType.COMBINED_IMAGE_SAMPLER).build());

    private static boolean broken;
    private static int frame;
    // by a section's index, the section last found in sight there and when
    private static long[] seenPlace = new long[0];
    private static int[] seenFrame = new int[0];
    private static int partedFrame;
    private static boolean resting;
    private static int askedFrame;
    private static float pixels;
    private static int partings;

    private static final Table INFOS = new Table("sections", GpuBuffer.USAGE_VERTEX), BOXES = new Table("boxes", GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER);
    private static final Commands FIRST = new Commands("first"), BEHIND = new Commands("behind"), SHEER = new Commands("translucent");
    private static final GpuTexture[] FAR = new GpuTexture[LEVELS];
    private static final GpuTextureView[] FAR_VIEWS = new GpuTextureView[LEVELS];
    private static GpuTexture verdicts;
    private static GpuTextureView verdictsView;
    private static final Answer[] ANSWERS = {new Answer(), new Answer(), new Answer(), new Answer()};

    // filled and emptied again while a frame is prepared
    private static final List<ChunkSectionInfo> LISTED = new ArrayList<>();
    private static final EnumMap<ChunkSectionLayer, List<Group>> SHOWN = lists(), HIDDEN = lists();

    // the frame being drawn
    private static ChunkSectionsToRender first, behind;
    private static final EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> behindDraws = lists(), firstDraws = lists();
    private static GpuBufferSlice view;
    private static boolean splitting;
    private static TerrainBatches.Rows rows;

    private LandSight() {}

    public static List<RenderPipeline> pipelines() { return List.of(FARTHEST_OF_FOUR, FARTHEST_OF_TWO, SIGHT, FILTER); }

    public static String source(Identifier shader) {
        if (!shader.getNamespace().equals("honeydusk") || !shader.getPath().startsWith("land/")) return null;
        try (var text = LandSight.class.getResourceAsStream("/assets/honeydusk/shaders/" + shader.getPath() + ".fsh")) {
            return text == null ? null : new String(text.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException unread) {
            return null;
        }
    }

    public static boolean on() { return !broken && HoneyduskOptions.landSight() && RenderSystem.getDevice().getDeviceInfo().backendName().equals("Vulkan"); }

    static boolean expected(int index, long place) { return resting || known(index, place); }

    private static boolean known(int index, long place) {
        return index < seenPlace.length && seenPlace[index] == place && frame - seenFrame[index] <= KEPT;
    }

    static int partings() { return partings; }

    public static ChunkSectionsToRender prepare(Matrix4fc modelView, boolean ordered, SectionRenderDispatcher dispatcher, List<RenderSection> visible, double fadeSeconds) {
        frame++;
        hear();
        int longest = TerrainBatches.extract(dispatcher, visible, fadeSeconds, ordered, LISTED, SHOWN, HIDDEN, Group::new);
        rows = TerrainBatches.rows();
        INFOS.write(rows.stamp, LISTED.size() * DynamicGpuData.CHUNK_SECTION_UBO_SIZE, into -> {
            for (int at = 0; at < LISTED.size(); at++) LISTED.get(at).write(into.slice(at * DynamicGpuData.CHUNK_SECTION_UBO_SIZE, DynamicGpuData.CHUNK_SECTION_UBO_SIZE).order(ByteOrder.nativeOrder()));
        });
        empty(firstDraws);
        empty(behindDraws);
        boolean written = FIRST.write(rows.stamp, SHOWN, false, ordered, firstDraws);
        written |= BEHIND.write(rows.stamp, HIDDEN, false, ordered, behindDraws);
        written |= SHEER.write(rows.sheerStamp, SHOWN, true, ordered, firstDraws);
        // Mesa's Vulkan for Intel reads the draws of a whole command buffer before it runs the first of them
        if (written) LandPasses.cut(RenderSystem.getDevice().createCommandEncoder());
        var atlas = Picture.view(TextureAtlas.LOCATION_BLOCKS);
        view = RenderSystem.getDynamicUniforms().writeTerrainTransform(modelView, atlas.getWidth(0), atlas.getHeight(0));
        if (longest != 0) RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(longest);
        first = new ChunkSectionsToRender.DrawIndirect(view, firstDraws, longest, INFOS.slice());
        behind = new ChunkSectionsToRender.DrawIndirect(view, behindDraws, longest, INFOS.slice());
        splitting = !LISTED.isEmpty() && (!resting || frame - askedFrame >= RESTED);
        LISTED.clear();
        empty(SHOWN);
        empty(HIDDEN);
        return first;
    }

    private static <T> EnumMap<ChunkSectionLayer, List<T>> lists() {
        var lists = new EnumMap<ChunkSectionLayer, List<T>>(ChunkSectionLayer.class);
        for (var layer : ChunkSectionLayer.values()) lists.put(layer, new ArrayList<>());
        return lists;
    }

    private static <T> void empty(EnumMap<ChunkSectionLayer, List<T>> lists) {
        for (var list : lists.values()) list.clear();
    }

    // the main pass of a frame whose land is parted has to be one that can be left
    public static RenderPass opened(CommandEncoder encoder, RenderPassDescriptor descriptor, RenderPass pass) {
        if (!splitting) return pass;
        String name = descriptor.label().get();
        if (!name.equals("Main") && !name.equals("Solid")) return pass;
        splitting = false;
        return new SplitPass(encoder, descriptor, pass);
    }

    // called once the land seen lately is drawn, gives what is to be drawn after it
    public static ChunkSectionsToRender judged(ChunkSectionsToRender land, RenderPass pass) {
        if (land != first) return null;
        first = null;
        if (pass instanceof SplitPass split) {
            askedFrame = frame;
            split.leave();
            try {
                judge(split.attachment(1));
                LandPasses.cut(RenderSystem.getDevice().createCommandEncoder());
            } catch (RuntimeException failure) {
                broken = true;
                Honeydusk.LOG.warn("The graphics card does not choose the land it draws: {}", failure.toString());
            }
            split.enter();
        }
        return behind;
    }

    private static void judge(GpuTextureView depth) {
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        int count = rows.boxes.size() / 4, lines = (count + SECTIONS - 1) / SECTIONS;
        BOXES.write(rows.stamp, rows.boxes.size() * 4, into -> into.asIntBuffer().put(rows.boxes.elements(), 0, rows.boxes.size()));
        measure(encoder, depth);
        if (verdicts == null || verdicts.getHeight(0) < lines) {
            if (verdicts != null) {
                verdictsView.close();
                verdicts.close();
            }
            verdicts = texture("in sight", GpuFormat.R8_UINT, SECTIONS, Math.max(32, lines * 3 / 2));
            verdictsView = RenderSystem.getDevice().createTextureView(verdicts);
        }
        try (var pass = LandPasses.open(encoder, SIGHT, verdictsView, SECTIONS, lines)) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("TerrainUniform", view);
            pass.setUniform("Boxes", BOXES.slice());
            Draw.texture(pass, "Depth", depth, false);
            for (int level = 0; level < LEVELS; level++) Draw.texture(pass, "Far" + level, FAR_VIEWS[level], false);
            pass.draw(3, 1, 0, 0);
        }
        BEHIND.filter(encoder, behindDraws);
        SHEER.filter(encoder, firstDraws);
        for (var answer : ANSWERS) {
            if (answer.fence != null) continue;
            answer.ask(encoder, lines);
            break;
        }
    }

    // the farthest depth of ever larger squares of the picture
    private static void measure(CommandEncoder encoder, GpuTextureView depth) {
        pixels = (float) depth.getWidth(0) * depth.getHeight(0);
        int width = (depth.getWidth(0) + 3) / 4, height = (depth.getHeight(0) + 3) / 4;
        if (FAR[0] == null || FAR[0].getWidth(0) != width || FAR[0].getHeight(0) != height) {
            for (int level = 0, w = width, h = height; level < LEVELS; level++, w = (w + 1) / 2, h = (h + 1) / 2) {
                if (FAR[level] != null) {
                    FAR_VIEWS[level].close();
                    FAR[level].close();
                }
                FAR[level] = texture("land depth " + level, GpuFormat.R32_FLOAT, w, h);
                FAR_VIEWS[level] = RenderSystem.getDevice().createTextureView(FAR[level]);
            }
        }
        for (int level = 0; level < LEVELS; level++) {
            try (var pass = LandPasses.open(encoder, level == 0 ? FARTHEST_OF_FOUR : FARTHEST_OF_TWO, FAR_VIEWS[level], FAR[level].getWidth(0), FAR[level].getHeight(0))) {
                Draw.texture(pass, "Nearer", level == 0 ? depth : FAR_VIEWS[level - 1], false);
                pass.draw(3, 1, 0, 0);
            }
        }
    }

    private static GpuTexture texture(String name, GpuFormat format, int width, int height) {
        return RenderSystem.getDevice().createTexture(() -> "Honeydusk " + name,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC, format, width, height, 1, 1);
    }

    // takes in what the card has found by now, never waiting for it
    private static void hear() {
        int gone = 0, came = 0, hidden = 0;
        boolean heard = false;
        for (var answer : ANSWERS) {
            if (answer.fence == null || !answer.fence.awaitCompletion(0L)) continue;
            answer.fence.close();
            answer.fence = null;
            heard = true;
            var of = answer.rows;
            try (var mapped = answer.buffer.map(0L, (long) answer.lines * SECTIONS, true, false)) {
                var data = mapped.data();
                int unseen = 0;
                for (int row = 0; row < of.index.size(); row++) {
                    int index = of.index.getInt(row);
                    long place = of.place.getLong(row);
                    if (index >= seenPlace.length) {
                        seenPlace = Arrays.copyOf(seenPlace, index + 4096);
                        seenFrame = Arrays.copyOf(seenFrame, index + 4096);
                    }
                    boolean known = known(index, place);
                    if (data.get(row) == 0 && (row == 0 || of.index.getInt(row - 1) != index)) unseen++;
                    if (data.get(row) != 0) {
                        if (!known) came++;
                        seenPlace[index] = place;
                        seenFrame[index] = Math.max(seenFrame[index], answer.asked);
                    } else if (!known && of.first.get(row)) {
                        gone++;
                    }
                }
                FrameStats.sectionsHidden = unseen;
                hidden = unseen;
            }
        }
        // a little apart, so that a view on the edge does not go to and fro
        float least = WORTH + WORTH_A_MILLION * pixels / 1.0e6f;
        boolean rests = resting ? hidden < least * 1.3f : hidden < least;
        if (heard && rests != resting) {
            resting = rests;
            partedFrame = frame;
            partings++;
        } else if (heard && !resting && frame - partedFrame >= PARTED && (came > 0 || gone > 8)) {
            partedFrame = frame;
            partings++;
        }
    }

    private static final class Answer {
        GpuBuffer buffer;
        GpuFence fence;
        TerrainBatches.Rows rows;
        int lines, asked;

        void ask(CommandEncoder encoder, int lines) {
            long size = (long) lines * SECTIONS;
            if (buffer == null || buffer.size() < size) {
                if (buffer != null) buffer.close();
                buffer = Draw.buffer("Honeydusk land in sight", GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, (int) Math.max(8192, size * 3 / 2));
            }
            LandPasses.copy(encoder, verdicts, buffer, SECTIONS, lines);
            fence = encoder.createFence();
            rows = LandSight.rows;
            this.lines = lines;
            asked = frame;
        }
    }

    // a table that is written anew when its stamp has moved on, into the buffer that has rested longest
    private static class Table {
        private final String name;
        private final int usage;
        private final GpuBuffer[] buffers = new GpuBuffer[3];
        private ByteBuffer data = ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder());
        private int at, stamp = -1;
        private long size;

        Table(String name, int usage) {
            this.name = name;
            this.usage = usage;
        }

        GpuBufferSlice slice() { return buffers[at].slice(); }

        boolean write(int stamp, int bytes, java.util.function.Consumer<ByteBuffer> writer) {
            if (stamp == this.stamp && buffers[at] != null) return false;
            this.stamp = stamp;
            at = (at + 1) % buffers.length;
            if (data.capacity() < bytes) data = ByteBuffer.allocateDirect(bytes * 3 / 2).order(ByteOrder.nativeOrder());
            data.clear().limit(bytes);
            writer.accept(data);
            data.position(0).limit(bytes);
            size = bytes;
            if (buffers[at] == null || buffers[at].size() < bytes) {
                if (buffers[at] != null) buffers[at].close();
                // whole rows, the shaders read a table to the end of its last one
                int whole = COMMANDS * COMMAND_WORDS * 4;
                buffers[at] = Draw.buffer("Honeydusk land " + name, usage | GpuBuffer.USAGE_COPY_DST, (Math.max(bytes * 3 / 2, 1) + whole - 1) / whole * whole);
            }
            if (bytes > 0) RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffers[at].slice(0L, bytes), data);
            return true;
        }
    }

    // draw commands as they were listed, and the same with those of unseen sections emptied by the card
    private static final class Commands {
        private final Table listed;
        private GpuTexture words;
        private GpuTextureView wordsView;
        private GpuBuffer filtered;
        private int count;

        Commands(String name) {
            listed = new Table(name, GpuBuffer.USAGE_INDIRECT_PARAMETERS | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER);
        }

        boolean write(int stamp, Map<ChunkSectionLayer, List<Group>> groups, boolean translucent, boolean ordered,
                EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> into) {
            count = 0;
            for (var layer : ChunkSectionLayer.values()) {
                if (layer.translucent() != translucent) continue;
                for (var group : groups.get(layer)) count += group.draws.size();
            }
            boolean written = listed.write(stamp, count * COMMAND_WORDS * 4, data -> {
                for (var layer : ChunkSectionLayer.values()) {
                    if (layer.translucent() != translucent) continue;
                    var each = groups.get(layer);
                    boolean backward = translucent && ordered;
                    for (int at = 0; at < each.size(); at++) {
                        var draws = each.get(backward ? each.size() - 1 - at : at).draws;
                        for (int draw = 0; draw < draws.size(); draw++) draws.get(backward ? draws.size() - 1 - draw : draw).write(data);
                    }
                }
            });
            long from = 0L;
            for (var layer : ChunkSectionLayer.values()) {
                if (layer.translucent() != translucent) continue;
                var draws = into.get(layer);
                var each = groups.get(layer);
                for (int at = 0; at < each.size(); at++) {
                    var group = each.get(translucent && ordered ? each.size() - 1 - at : at);
                    long bytes = (long) group.draws.size() * COMMAND_WORDS * 4;
                    draws.add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(FarLand.slice(group.vertex, group.far), group.index == null ? null : group.index.slice(),
                            group.type, listed.slice().slice(from, bytes), group.draws.size()));
                    from += bytes;
                }
            }
            return written;
        }

        void filter(CommandEncoder encoder, EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> draws) {
            if (count == 0) return;
            int lines = (count + COMMANDS - 1) / COMMANDS;
            if (words == null || words.getHeight(0) < lines) {
                if (words != null) {
                    wordsView.close();
                    words.close();
                    filtered.close();
                }
                words = texture("land commands", GpuFormat.R32_UINT, COMMANDS * COMMAND_WORDS, Math.max(16, lines * 3 / 2));
                wordsView = RenderSystem.getDevice().createTextureView(words);
                filtered = Draw.buffer("Honeydusk land commands in sight", GpuBuffer.USAGE_INDIRECT_PARAMETERS | GpuBuffer.USAGE_COPY_DST,
                        words.getHeight(0) * COMMANDS * COMMAND_WORDS * 4);
            }
            try (var pass = LandPasses.open(encoder, FILTER, wordsView, COMMANDS * COMMAND_WORDS, lines)) {
                pass.setUniform("Commands", listed.slice());
                Draw.texture(pass, "Seen", verdictsView, false);
                pass.draw(3, 1, 0, 0);
            }
            LandPasses.copy(encoder, words, filtered, COMMANDS * COMMAND_WORDS, lines);
            var raw = listed.slice().buffer();
            for (var layer : draws.values()) {
                layer.replaceAll(draw -> draw.indirectCommandBuffer().buffer() != raw ? draw : new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                        draw.vertexBuffer(), draw.indexBuffer(), draw.indexType(),
                        filtered.slice(draw.indirectCommandBuffer().offset(), draw.indirectCommandBuffer().length()), draw.drawCount()));
            }
        }
    }
}
