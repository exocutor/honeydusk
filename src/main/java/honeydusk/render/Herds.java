package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import honeydusk.burden.CardClock;
import honeydusk.burden.Shares;
import honeydusk.burden.Thing;
import honeydusk.mixin.ModelPartAccess;
import honeydusk.shader.HerdShader;

// creatures the graphics card poses: the boxes of a model lie in a buffer once, a creature gives where its parts stand,
// and one draw brings all that share a model and a texture
public final class Herds {
    private static final VertexFormat CORNER = VertexFormat.builder(0).addAttribute("Corner", GpuFormat.RGB32_FLOAT).addAttribute("Part", GpuFormat.R32_SINT)
            .addAttribute("UV0", GpuFormat.RG32_FLOAT).build();
    private static final VertexFormat BEING = VertexFormat.builder(1).addAttribute("Place", GpuFormat.RGBA32_FLOAT).addAttribute("Color", GpuFormat.RGBA8_UNORM)
            .addAttribute("UV1", GpuFormat.RG16_SINT).addAttribute("UV2", GpuFormat.RG16_SINT).build();
    private static final BindGroupLayout POSES = BindGroupLayout.builder().withUniform("Poses", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_FLOAT).build();
    private static final int CORNER_BYTES = 24, BEING_BYTES = 28, TEXEL_BYTES = 16, PART_TEXELS = 4, PART_BYTES = PART_TEXELS * TEXEL_BYTES;
    // the texels any card can read from one buffer
    private static final int PAGE = 65536;
    // a model with more parts than this is posed by the processor, and so are all once so many models are known
    private static final int MOST_PARTS = 1024, MOST_SHAPES = 4096;
    // frames without a creature after which a herd is let go
    private static final int FORGET = 600;
    // how far a corner may lie from where the game puts it, in blocks
    private static final float SAME = 1.0f / 4096.0f;

    // a part of a model, the row its boxes are placed by or -1, and the rows of all that hangs on it
    private record Limb(ModelPart part, int row, int from, int to, Limb[] below) {}

    // the boxes of a model as the card holds them
    private static final class Shape {
        Limb root;
        // how many parts have boxes, none for a model the processor poses
        int rows;
        int first, corners;
        boolean checked;
        final ArrayList<Herd> herds = new ArrayList<>();
    }

    // creatures of one herd whose parts stand in the same page
    private static final class Crowd {
        final int page;
        long memory;
        int room, count;
        GpuBufferSlice sent;

        Crowd(int page) { this.page = page; }
    }

    static final class Herd {
        final Shape shape;
        final RenderType type;
        final RenderPipeline pipeline;
        final int order;
        final ArrayList<Crowd> crowds = new ArrayList<>(2);
        PreparedRenderType prepared;
        // whose creatures it holds, asked for only while the card's time is looked into
        Shares shares;
        int count, idle;

        Herd(Shape shape, RenderType type, RenderPipeline pipeline, int order) {
            this.shape = shape;
            this.type = type;
            this.pipeline = pipeline;
            this.order = order;
        }
    }

    // one model of one creature
    static final class Being {
        private Herd herd;
        private int page, first = -1, texels, color, overlay, light;

        // how much of it goes up to the card in a frame, with its pose or without
        int sent(boolean posed) { return BEING_BYTES + (posed ? texels * TEXEL_BYTES : 0); }

        void release() {
            if (first < 0) return;
            PAGES.get(page).give(first, texels);
            first = -1;
        }

        private void take(int needed) {
            if (first >= 0 && texels == needed) return;
            release();
            texels = needed;
            for (page = 0; page < PAGES.size(); page++) if ((first = PAGES.get(page).take(needed)) >= 0) return;
            PAGES.add(new Stretches("Honeydusk poses", TEXEL_BYTES, GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER, 4096, PAGE));
            first = PAGES.get(page).take(needed);
        }
    }

    private static final IdentityHashMap<ModelPart, Shape> SHAPES = new IdentityHashMap<>();
    private static final IdentityHashMap<RenderType, Optional<RenderPipeline>> TYPES = new IdentityHashMap<>();
    private static final IdentityHashMap<RenderPipeline, RenderPipeline> PIPELINES = new IdentityHashMap<>();
    private static final ArrayList<Herd> HERDS = new ArrayList<>();
    private static final ArrayList<Stretches> PAGES = new ArrayList<>();
    private static final Stretches CORNERS = new Stretches("Honeydusk model boxes", CORNER_BYTES, GpuBuffer.USAGE_VERTEX, 16384, 1 << 24);
    private static boolean broken;
    // one creature in each frame is held against what the game makes of it
    private static int posed, looked, frame;

    private Herds() {}

    static boolean able() { return !broken && HerdShader.known(); }

    static Herd of(int order, RenderType type, ModelPart root) {
        if (!able()) return null;
        Shape shape = SHAPES.get(root);
        if (shape == null) {
            if (SHAPES.size() >= MOST_SHAPES) return null;
            SHAPES.put(root, shape = read(root));
        }
        if (shape.rows == 0) return null;
        for (int at = 0; at < shape.herds.size(); at++) {
            Herd herd = shape.herds.get(at);
            if (herd.type == type && herd.order == order) return herd;
        }
        var pipeline = pipeline(type);
        if (pipeline == null) return null;
        var herd = new Herd(shape, type, pipeline, order);
        shape.herds.add(herd);
        HERDS.add(herd);
        return herd;
    }

    static boolean takes(RenderType type) { return able() && pipeline(type) != null; }

    private static RenderPipeline pipeline(RenderType type) {
        return TYPES.computeIfAbsent(type, asked -> Optional.ofNullable(posing(HerdPass.pipeline(asked.prepare())))).orElse(null);
    }

    // the pipeline that draws the same with the poses worked out on the card, null for one with a shader or vertices of another kind
    public static RenderPipeline posing(RenderPipeline pipeline) {
        if (pipeline == null || !PipelineCopy.vertexShader(pipeline).toString().equals("minecraft:core/entity") || pipeline.getPrimitiveTopology() != PrimitiveTopology.QUADS
                || !DefaultVertexFormat.ENTITY.equals(pipeline.getVertexFormatBinding(0))) return null;
        synchronized (PIPELINES) {
            return PIPELINES.computeIfAbsent(pipeline, from -> PipelineCopy.like(from, HerdShader.FLAG, "_herd").withBindGroupLayout(POSES).withVertexBinding(0, CORNER).withVertexBinding(1, BEING).build());
        }
    }

    // the pipelines the usual creatures need, to be built while the game loads so that no frame waits for them
    public static List<RenderPipeline> early(Iterable<RenderPipeline> game) {
        broken = false;
        var early = new ArrayList<RenderPipeline>();
        if (!HerdShader.known() || !HoneyduskOptions.creaturePace()) return early;
        for (var pipeline : game) {
            var posing = posing(pipeline);
            if (posing != null && (!PipelineCopy.blends(pipeline) || PipelineCopy.mixes(pipeline))) early.add(posing);
        }
        return early;
    }

    public static void unbuilt(RenderPipeline pipeline) {
        Honeydusk.LOG.warn("{} cannot be built, the processor poses the creatures", pipeline.getLocation());
        broken = true;
    }

    private static Shape read(ModelPart root) {
        var shape = new Shape();
        var corners = new ArrayList<Object[]>();
        int[] rows = {0};
        shape.root = limb(root, rows, corners);
        if (shape.root == null || rows[0] == 0 || rows[0] > MOST_PARTS) return shape;
        shape.corners = corners.size();
        shape.first = CORNERS.take(shape.corners);
        if (shape.first < 0) return shape;
        shape.rows = rows[0];
        long at = CORNERS.at(shape.first);
        for (Object[] corner : corners) {
            var vertex = (ModelPart.Vertex) corner[0];
            MemoryUtil.memPutFloat(at, vertex.worldX());
            MemoryUtil.memPutFloat(at + 4L, vertex.worldY());
            MemoryUtil.memPutFloat(at + 8L, vertex.worldZ());
            MemoryUtil.memPutInt(at + 12L, (Integer) corner[1]);
            MemoryUtil.memPutFloat(at + 16L, vertex.u());
            MemoryUtil.memPutFloat(at + 20L, vertex.v());
            at += CORNER_BYTES;
        }
        CORNERS.changed(shape.first, shape.first + shape.corners);
        return shape;
    }

    // null where a part is not one of the game's own kind
    private static Limb limb(ModelPart part, int[] rows, List<Object[]> corners) {
        if (part.getClass() != ModelPart.class) return null;
        var access = (ModelPartAccess) (Object) part;
        int from = rows[0], row = -1;
        if (!access.honeydusk$cubes().isEmpty()) {
            row = rows[0]++;
            for (var cube : access.honeydusk$cubes()) {
                if (cube.getClass() != ModelPart.Cube.class) return null;
                for (var polygon : cube.polygons) {
                    int side = side(polygon.normal());
                    if (side < 0 || polygon.vertices().length != 4) return null;
                    for (var vertex : polygon.vertices()) corners.add(new Object[]{vertex, row | side << 16});
                }
            }
        }
        var below = new ArrayList<Limb>();
        for (ModelPart child : access.honeydusk$children().values()) {
            Limb limb = limb(child, rows, corners);
            if (limb == null) return null;
            if (limb.to > limb.from) below.add(limb);
        }
        return new Limb(part, row, from, rows[0], below.toArray(new Limb[0]));
    }

    // the axis a side of a box looks along, twice, and one more for the way against it
    private static int side(Vector3fc normal) {
        float x = normal.x(), y = normal.y(), z = normal.z();
        if (Math.abs(x) + Math.abs(y) + Math.abs(z) != 1.0f) return -1;
        return Math.abs(x) == 1.0f ? x < 0.0f ? 1 : 0 : Math.abs(y) == 1.0f ? y < 0.0f ? 3 : 2 : Math.abs(z) == 1.0f ? z < 0.0f ? 5 : 4 : -1;
    }

    // takes down where the parts of a model stand, false where the card would show something else than the game does
    static boolean pose(Being being, Herd herd, Model<?> model, PoseStack poses, int light, int overlay, int color) {
        Shape shape = herd.shape;
        being.take(shape.rows * PART_TEXELS);
        being.herd = herd;
        being.color = color & 0xFF00FF00 | color << 16 & 0xFF0000 | color >> 16 & 0xFF;
        being.light = light;
        being.overlay = overlay;
        Stretches page = PAGES.get(being.page);
        long table = page.at(being.first);
        PartPoses.root(poses.last());
        stand(shape.root, 1, table);
        page.changed(being.first, being.first + being.texels);
        if (posed++ != looked && shape.checked) return true;
        if (same(being, table, model, poses, light, overlay, color)) {
            shape.checked = true;
            return true;
        }
        Honeydusk.LOG.info("{} is not drawn the way the game draws its models, the processor poses it", model.getClass().getName());
        shape.rows = 0;
        return false;
    }

    private static void stand(Limb limb, int depth, long table) {
        ModelPart part = limb.part;
        if (!part.visible) {
            fold(table, limb.from, limb.to);
            return;
        }
        PartPoses.step(depth, part);
        if (limb.row >= 0) {
            if (part.skipDraw) fold(table, limb.row, limb.row + 1);
            else PartPoses.write(depth, table + (long) limb.row * PART_BYTES);
        }
        for (Limb each : limb.below) stand(each, depth + 1, table);
    }

    // parts out of sight fall together into a point
    private static void fold(long table, int from, int to) { MemoryUtil.memSet(table + (long) from * PART_BYTES, 0, (long) (to - from) * PART_BYTES); }

    private static boolean same(Being being, long table, Model<?> model, PoseStack poses, int light, int overlay, int color) {
        Shape shape = being.herd.shape;
        PoseSink sink = EntityPace.sink();
        model.renderToBuffer(poses, sink, light, overlay, color);
        long game = sink.address(), end = game + (long) sink.vertices() * PoseSink.VERTEX_BYTES;
        for (long corner = CORNERS.at(shape.first), last = corner + (long) shape.corners * CORNER_BYTES; corner < last; corner += CORNER_BYTES) {
            int where = MemoryUtil.memGetInt(corner + 12L);
            long row = table + (long) (where & 0xFFFF) * PART_BYTES;
            if (MemoryUtil.memGetFloat(row + 60L) == 0.0f) continue;
            if (game >= end) return false;
            float x = MemoryUtil.memGetFloat(corner), y = MemoryUtil.memGetFloat(corner + 4L), z = MemoryUtil.memGetFloat(corner + 8L);
            for (int axis = 0; axis < 3; axis++) {
                long at = row + axis * 16L;
                float place = MemoryUtil.memGetFloat(at) * x + MemoryUtil.memGetFloat(at + 4L) * y + MemoryUtil.memGetFloat(at + 8L) * z + MemoryUtil.memGetFloat(at + 12L);
                if (!(Math.abs(place - MemoryUtil.memGetFloat(game + axis * 4L)) <= SAME)) return false;
            }
            int facing = (int) MemoryUtil.memGetFloat(row + 48L + (where >> 17) * 4L), packed = MemoryUtil.memGetInt(game + 32L), way = (where & 0x10000) != 0 ? -1 : 1;
            for (int axis = 0; axis < 3; axis++) if (Math.abs(((facing >> axis * 8 & 255) - 128) * way - (byte) (packed >> axis * 8)) > 1) return false;
            if (MemoryUtil.memGetInt(game + 12L) != being.color || MemoryUtil.memGetLong(game + 16L) != MemoryUtil.memGetLong(corner + 16L)
                    || MemoryUtil.memGetInt(game + 24L) != overlay || MemoryUtil.memGetInt(game + 28L) != light) return false;
            game += PoseSink.VERTEX_BYTES;
        }
        return game == end;
    }

    // a pose set aside, to be held against the next one of the same thing
    static float[] kept(Being being) {
        if (being.first < 0) return null;
        var kept = new float[being.texels * 4];
        MemoryUtil.memFloatBuffer(PAGES.get(being.page).at(being.first), kept.length).get(kept);
        return kept;
    }

    // whether two poses of a thing put it in the same place, the later one seen from further along by so much
    static boolean same(Being being, float[] before, float dx, float dy, float dz) {
        if (before == null || before.length != being.texels * 4) return false;
        long now = PAGES.get(being.page).at(being.first);
        for (int at = 0, count = before.length; at < count; at++) {
            float moved = at % 16 == 3 ? dx : at % 16 == 7 ? dy : at % 16 == 11 ? dz : 0.0f;
            if (Math.abs(MemoryUtil.memGetFloat(now + at * 4L) - before[at] - moved) > (at % 16 < 12 ? SAME : 0.0f)) return false;
        }
        return true;
    }

    // a new frame, with no creature in it so far
    static void start() {
        for (Herd herd : HERDS) {
            herd.count = 0;
            herd.prepared = null;
            herd.shares = null;
            for (Crowd crowd : herd.crowds) crowd.count = 0;
        }
    }

    static void place(Being being, float x, float y, float z) {
        Herd herd = being.herd;
        Crowd crowd = null;
        for (int at = 0; at < herd.crowds.size(); at++) if (herd.crowds.get(at).page == being.page) crowd = herd.crowds.get(at);
        if (crowd == null) herd.crowds.add(crowd = new Crowd(being.page));
        if (crowd.count == crowd.room) {
            crowd.room = Math.max(16, crowd.room * 2);
            crowd.memory = MemoryUtil.nmemRealloc(crowd.memory, (long) crowd.room * BEING_BYTES);
        }
        long at = crowd.memory + (long) crowd.count++ * BEING_BYTES;
        herd.count++;
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4L, y);
        MemoryUtil.memPutFloat(at + 8L, z);
        MemoryUtil.memPutFloat(at + 12L, being.first);
        MemoryUtil.memPutInt(at + 16L, being.color);
        MemoryUtil.memPutInt(at + 20L, being.overlay);
        MemoryUtil.memPutInt(at + 24L, being.light);
    }

    static void share(Being being, Thing thing) {
        Herd herd = being.herd;
        if (herd.shares == null) herd.shares = new Shares();
        herd.shares.add(thing, herd.shape.corners);
    }

    static boolean send(CommandEncoder encoder) {
        looked = posed == 0 ? 0 : Math.floorMod(++frame * 7919, posed);
        posed = 0;
        var bytes = new ArrayList<ByteBuffer>();
        var crowds = new ArrayList<Crowd>();
        int corners = 0;
        for (var each = HERDS.iterator(); each.hasNext(); ) {
            Herd herd = each.next();
            if (herd.count == 0) {
                if (++herd.idle > FORGET) {
                    each.remove();
                    herd.shape.herds.remove(herd);
                    free(herd);
                }
                continue;
            }
            herd.idle = 0;
            corners = Math.max(corners, herd.shape.corners);
            for (Crowd crowd : herd.crowds) {
                if (crowd.count == 0) continue;
                bytes.add(MemoryUtil.memByteBuffer(crowd.memory, crowd.count * BEING_BYTES));
                crowds.add(crowd);
            }
            herd.prepared = herd.type.prepare();
        }
        if (crowds.isEmpty()) return false;
        CORNERS.send(encoder);
        for (Stretches page : PAGES) if (page.end > 0) page.send(encoder);
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(corners / 4 * 6);
        var sent = encoder.transientMemory().multiUploadGpu(bytes, 4L, GpuBuffer.USAGE_VERTEX);
        for (int at = 0; at < crowds.size(); at++) crowds.get(at).sent = sent.get(at);
        return true;
    }

    static void draw(RenderPass pass, int order) {
        for (Herd herd : HERDS) {
            if (herd.order != order || herd.prepared == null) continue;
            if (herd.shares != null) CardClock.turn(herd.shares);
            draw(pass, herd);
            herd.prepared = null;
        }
    }

    private static void draw(RenderPass solid, Herd herd) {
        var pass = HerdPass.open(solid, herd.prepared, herd.pipeline);
        if (pass == null) {
            unbuilt(herd.pipeline);
            return;
        }
        int indexCount = herd.shape.corners / 4 * 6;
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setVertexBuffer(0, CORNERS.buffer.slice());
        pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type());
        for (Crowd crowd : herd.crowds) {
            if (crowd.count == 0) continue;
            pass.setUniform("Poses", PAGES.get(crowd.page).buffer.slice());
            pass.setVertexBuffer(1, crowd.sent);
            pass.drawIndexed(indexCount, crowd.count, 0, herd.shape.first, 0);
        }
        HerdPass.close(pass);
    }

    private static void free(Herd herd) {
        for (Crowd crowd : herd.crowds) if (crowd.memory != 0L) MemoryUtil.nmemFree(crowd.memory);
        herd.crowds.clear();
    }

    static void clear() {
        for (Herd herd : HERDS) free(herd);
        for (Stretches page : PAGES) page.close();
        HERDS.clear();
        PAGES.clear();
        SHAPES.clear();
        TYPES.clear();
        CORNERS.close();
    }
}
