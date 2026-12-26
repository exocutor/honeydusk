package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;

// the graphics card holds every section of the land against the depth of what was drawn first in this very frame,
// and only those that reach in front of it are drawn after
public final class LandSight {
    // the rows of the tables on the card
    static final int SECTIONS = 256;
    // frames a section is still drawn first after it was last in sight
    private static final int KEPT = 12;
    // frames between two times the list is parted again while nothing else has changed it
    private static final int PARTED = 12;
    private static final int LEVELS = 4;
    // asking the card costs about as much as drawing so many hidden sections, and so many more for each million pixels of the picture
    private static final int WORTH = 60, WORTH_A_MILLION = 65;
    // where fewer are hidden everything is drawn at once and the card is asked again after so many frames
    private static final int RESTED = 40;

    private static final BindGroupLayout NEARER = LandPasses.pictures("Nearer");
    private static final RenderPipeline FARTHEST_OF_FOUR = LandPasses.pipeline("farthest_4", GpuFormat.R32_FLOAT, Map.of("STEP", 4), NEARER);
    private static final RenderPipeline FARTHEST_OF_TWO = LandPasses.pipeline("farthest_2", GpuFormat.R32_FLOAT, Map.of("STEP", 2), NEARER);
    private static final RenderPipeline SIGHT = LandPasses.pipeline("sight", GpuFormat.R8_UINT, Map.of("ROW", SECTIONS), BindGroupLayouts.GLOBALS, BindGroupLayouts.PROJECTION,
            BindGroupLayout.builder().withUniform(LandPasses.VIEW, UniformType.UNIFORM_BUFFER).withUniform("Boxes", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_SINT).build(),
            LandPasses.pictures("Depth", "Far0", "Far1", "Far2", "Far3"));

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

    private static final LandTable BOXES = new LandTable("boxes", GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER);
    private static final GpuTexture[] FAR = new GpuTexture[LEVELS];
    private static final GpuTextureView[] FAR_VIEWS = new GpuTextureView[LEVELS];
    private static GpuTexture verdicts;
    private static GpuTextureView verdictsView;
    private static final Answer[] ANSWERS = {new Answer(), new Answer(), new Answer(), new Answer()};

    private static TerrainBatches.Rows rows;

    private LandSight() {}

    public static List<RenderPipeline> pipelines() { return List.of(FARTHEST_OF_FOUR, FARTHEST_OF_TWO, SIGHT, LandCommands.FILTER); }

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

    // before the land of a frame is listed
    static void next() {
        frame++;
        hear();
    }

    static boolean asks() { return !resting || frame - askedFrame >= RESTED; }

    // whether the commands were gone over and what is behind the depth of the picture so far is empty in them
    static boolean judge(TerrainBatches.Rows listed, GpuTextureView depth, GpuBufferSlice view, LandCommands... commands) {
        askedFrame = frame;
        rows = listed;
        try {
            var encoder = RenderSystem.getDevice().createCommandEncoder();
            ask(encoder, depth, view, commands);
            LandPasses.cut(encoder);
            return true;
        } catch (RuntimeException failure) {
            broken = true;
            Honeydusk.LOG.warn("The graphics card does not choose the land it draws: {}", failure.toString());
            return false;
        }
    }

    private static void ask(CommandEncoder encoder, GpuTextureView depth, GpuBufferSlice view, LandCommands... commands) {
        int count = rows.boxes.size() / 4, lines = (count + SECTIONS - 1) / SECTIONS;
        BOXES.write(rows.stamp, rows.boxes.size() * 4, into -> into.asIntBuffer().put(rows.boxes.elements(), 0, rows.boxes.size()));
        measure(encoder, depth);
        if (verdicts == null || verdicts.getHeight(0) < lines) {
            if (verdicts != null) {
                verdictsView.close();
                verdicts.close();
            }
            verdicts = LandPasses.texture("in sight", GpuFormat.R8_UINT, SECTIONS, Math.max(32, lines * 3 / 2));
            verdictsView = RenderSystem.getDevice().createTextureView(verdicts);
        }
        try (var pass = LandPasses.open(encoder, SIGHT, verdictsView, SECTIONS, lines)) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform(LandPasses.VIEW, view);
            pass.setUniform("Boxes", BOXES.slice());
            Draw.texture(pass, "Depth", depth, false);
            for (int level = 0; level < LEVELS; level++) Draw.texture(pass, "Far" + level, FAR_VIEWS[level], false);
            pass.draw(3, 1, 0, 0);
        }
        for (var each : commands) each.choose(encoder, verdictsView);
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
                FAR[level] = LandPasses.texture("depth " + level, GpuFormat.R32_FLOAT, w, h);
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
}
