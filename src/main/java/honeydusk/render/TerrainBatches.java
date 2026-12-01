package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;

public final class TerrainBatches {
    private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
    private static final double DETAIL_PIXELS = 3.0;
    private static final double CANOPY_PIXELS = 6.0;
    private static final boolean COUNT_QUADS = Boolean.getBoolean("honeydusk.count-quads");
    private static long drawnCalls;
    private static final long[] drawnQuads = new long[LAYERS.length];
    private static int countedFrames;
    private static boolean rasteriserKnown;

    private TerrainBatches() {}

    public static final class Plan {
        private final int key;
        private final GpuBuffer[] vertex = new GpuBuffer[LAYERS.length];
        // per layer, pairs of first vertex and index count, null where the layer has nothing uploaded
        private final int[][] ranges = new int[LAYERS.length][];
        private final IndexedDraw[][] draws = new IndexedDraw[LAYERS.length][];
        private final int[] drawsSection = new int[LAYERS.length];
        private int maxSharedIndices;
        private boolean complete = true;

        private Plan(int key) { this.key = key; }
    }

    private static final class Frame {
        SectionRenderDispatcher dispatcher;
        int blockX, blockY, blockZ;
        long fog;
        double detailReach, canopyReach;
        boolean faceCulling, translucentFaces, ordered;
        long[] hidden;
        int count;
        RenderSection[] seen;
        SectionMesh[] meshes;
        int[] sheer, sheerPlace;
        ChunkSectionInfo[] sections;
        // per opaque layer, the draw groups handed to the game
        final Object[][] groups = new Object[LAYERS.length][];
        int maxSharedIndices;
        long signature;
        int meshChanges, listings;
        final Object[][] sheerGroups = new Object[LAYERS.length][];
        double sheerX, sheerY, sheerZ;
        int sheerWrites = -1, sheerMaxSharedIndices;
    }

    private static final class Lent<T> extends java.util.AbstractList<T> {
        private final Object[] kept;

        Lent(Object[] kept) { this.kept = kept; }

        @Override @SuppressWarnings("unchecked") public T get(int index) { return (T) kept[index]; }

        @Override public int size() { return kept.length; }

        @Override public Object[] toArray() { return kept; }
    }

    private static Frame keptFrame;
    private static RenderSection[] seenNow = new RenderSection[0];
    private static SectionMesh[] meshesNow = new SectionMesh[0];

    private static boolean again(Frame frame, SectionRenderDispatcher dispatcher, List<RenderSection> visible, int blockX, int blockY, int blockZ,
            double detailReach, double canopyReach, boolean faceCulling, boolean translucentFaces, boolean ordered, long[] hidden) {
        if (frame == null || frame.dispatcher != dispatcher || frame.count != visible.size() || frame.blockX != blockX || frame.blockY != blockY
                || frame.blockZ != blockZ || frame.fog != FogReach.stamp() || frame.detailReach != detailReach || frame.canopyReach != canopyReach
                || frame.faceCulling != faceCulling || frame.translucentFaces != translucentFaces || frame.ordered != ordered || frame.hidden != hidden) {
            return false;
        }
        // the same sections are in sight with the same meshes for as long as neither has been touched
        return frame.listings == listings && frame.meshChanges == MESH_CHANGES.get();
    }

    private static final java.util.concurrent.atomic.AtomicInteger MESH_CHANGES = new java.util.concurrent.atomic.AtomicInteger();
    private static int listings;

    private static final java.util.concurrent.atomic.AtomicInteger BUFFER_WRITES = new java.util.concurrent.atomic.AtomicInteger();

    public static void bufferWritten() { BUFFER_WRITES.incrementAndGet(); }

    public static void meshChanged() { MESH_CHANGES.incrementAndGet(); }

    public static void listChanged() { listings++; }

    private static final it.unimi.dsi.fastutil.objects.ObjectArrayList<RenderSection> HOLDERS = new it.unimi.dsi.fastutil.objects.ObjectArrayList<>();
    private static int holdersListings = -1, holdersMeshChanges = -1, holdersOf = -1;

    public static it.unimi.dsi.fastutil.objects.ObjectArrayList<RenderSection> withBlockEntities(
            it.unimi.dsi.fastutil.objects.ObjectArrayList<RenderSection> visible) {
        int meshChanges = MESH_CHANGES.get();
        if (holdersListings != listings || holdersMeshChanges != meshChanges || holdersOf != visible.size()) {
            HOLDERS.clear();
            for (int at = 0; at < visible.size(); at++) {
                var section = visible.get(at);
                if (!section.getSectionMesh().getRenderableBlockEntities().isEmpty()) HOLDERS.add(section);
            }
            holdersListings = listings;
            holdersMeshChanges = meshChanges;
            holdersOf = visible.size();
        }
        return HOLDERS;
    }

    private static void resort(RenderSection renderSection, SectionMesh mesh, float cameraX, float cameraY, float cameraZ) {
        if (mesh instanceof CompiledSectionMesh compiled
                && (Object) compiled.getTransparencyState() instanceof TranslucentFaces.Sorted sorted
                && sorted.honeydusk$facings() != null
                && sorted.honeydusk$leftOut() != TranslucentFaces.awayFrom(cameraX, cameraY, cameraZ)
                && !renderSection.transparencyResortingScheduled()) {
            renderSection.resortTransparency();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <G> int replay(Frame frame, SectionRenderDispatcher dispatcher, net.minecraft.world.phys.Vec3 camera, List<ChunkSectionInfo> sections,
            Map<ChunkSectionLayer, List<G>> groups, GroupFactory<G> factory) {
        sections.addAll(new Lent<>(frame.sections));
        var batches = (LayerBatches<G>[]) new LayerBatches<?>[LAYERS.length];
        for (int slot = 0; slot < LAYERS.length; slot++) {
            if (frame.groups[slot] != null) ((List) groups.get(LAYERS[slot])).addAll(new Lent<>(frame.groups[slot]));
        }
        int writes = BUFFER_WRITES.get();
        if (frame.sheerWrites == writes && frame.sheerX == camera.x && frame.sheerY == camera.y && frame.sheerZ == camera.z) {
            for (int slot = 0; slot < LAYERS.length; slot++) {
                if (frame.sheerGroups[slot] != null) ((List) groups.get(LAYERS[slot])).addAll(new Lent<>(frame.sheerGroups[slot]));
            }
            GroundOcclusion.frame(frame.signature);
            return frame.sheerMaxSharedIndices;
        }
        int maxSharedIndices = frame.maxSharedIndices;
        for (int each = 0; each < frame.sheer.length; each++) {
            var renderSection = frame.seen[frame.sheer[each]];
            var mesh = frame.meshes[frame.sheer[each]];
            var origin = renderSection.getRenderOrigin();
            float cameraX = (float) (camera.x - origin.getX()), cameraY = (float) (camera.y - origin.getY()), cameraZ = (float) (camera.z - origin.getZ());
            if (frame.translucentFaces) resort(renderSection, mesh, cameraX, cameraY, cameraZ);
            for (int slot = 0; slot < LAYERS.length; slot++) {
                var layer = LAYERS[slot];
                if (!layer.translucent()) continue;
                var draw = mesh.getSectionDraw(layer);
                if (draw == null) continue;
                var layerBatches = batches[slot];
                if (layerBatches == null) {
                    layerBatches = new LayerBatches<>(slot, layer, frame.ordered, groups.get(layer), factory);
                    batches[slot] = layerBatches;
                }
                if (layerBatches.addMesh(dispatcher, mesh, draw, frame.sheerPlace[each], null, 0, cameraX, cameraY, cameraZ, true, true)
                        && !draw.hasCustomIndexBuffer()) {
                    maxSharedIndices = Math.max(maxSharedIndices, draw.indexCount());
                }
            }
        }
        for (int slot = 0; slot < LAYERS.length; slot++) {
            if (!LAYERS[slot].translucent()) continue;
            var gathered = groups.get(LAYERS[slot]);
            frame.sheerGroups[slot] = gathered.isEmpty() ? null : gathered.toArray();
        }
        frame.sheerX = camera.x;
        frame.sheerY = camera.y;
        frame.sheerZ = camera.z;
        frame.sheerWrites = writes;
        frame.sheerMaxSharedIndices = maxSharedIndices;
        GroundOcclusion.frame(frame.signature);
        return maxSharedIndices;
    }

    private static int viewKey(float cameraX, float cameraY, float cameraZ, boolean details, boolean canopies) {
        return Math.clamp(Mth.floor(cameraX), -2, FaceCulling.BUCKETS) + 2
                | Math.clamp(Mth.floor(cameraY), -2, FaceCulling.BUCKETS) + 2 << 5
                | Math.clamp(Mth.floor(cameraZ), -2, FaceCulling.BUCKETS) + 2 << 10
                | (details ? 1 << 15 : 0) | (canopies ? 1 << 16 : 0);
    }

    @FunctionalInterface
    public interface GroupFactory<G> {
        G create(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws);
    }

    public static <G> int extract(SectionRenderDispatcher dispatcher, List<RenderSection> visible,
            double fadeSeconds, boolean orderedTranslucency, List<ChunkSectionInfo> sections,
            Map<ChunkSectionLayer, List<G>> groups, GroupFactory<G> factory) {
        if (dispatcher == null || visible.isEmpty()) {
            keptFrame = null;
            return 0;
        }
        if (!rasteriserKnown) {
            String device = RenderSystem.getDevice().getDeviceInfo().name().toLowerCase(Locale.ROOT);
            FogReach.softwareRasteriser(device.contains("llvmpipe") || device.contains("softpipe") || device.contains("lavapipe")
                    || device.contains("swiftshader") || device.contains("software"));
            rasteriserKnown = true;
        }
        @SuppressWarnings("unchecked")
        var batches = (LayerBatches<G>[]) new LayerBatches<?>[LAYERS.length];
        int maxSharedIndices = 0;
        boolean faceCulling = HoneyduskOptions.faceCulling();
        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double detailReach = reach(HoneyduskOptions.detailCulling(), DETAIL_PIXELS);
        double canopyReach = reach(HoneyduskOptions.farLeafCulling(), CANOPY_PIXELS);
        boolean translucentFaces = HoneyduskOptions.translucentFaceCulling() && orderedTranslucency;
        if (translucentFaces) TranslucentFaces.camera(camera.x, camera.y, camera.z);
        var hidden = GroundOcclusion.hidden();
        var collector = GroundOcclusion.collector(camera.x, camera.y, camera.z);
        long signature = 0;
        int blockX = Mth.floor(camera.x), blockY = Mth.floor(camera.y), blockZ = Mth.floor(camera.z);
        boolean keeping = collector == null && !COUNT_QUADS && sections.isEmpty();
        for (int slot = 0; keeping && slot < LAYERS.length; slot++) keeping = groups.get(LAYERS[slot]).isEmpty();
        boolean settled = true;
        int meshChanges = MESH_CHANGES.get();
        var sheer = new IntArrayList();
        var sheerPlace = new IntArrayList();
        dispatcher.lock();
        try {
            FrameStats.sectionsInSight = visible.size();
            if (keeping && again(keptFrame, dispatcher, visible, blockX, blockY, blockZ, detailReach, canopyReach, faceCulling, translucentFaces,
                    orderedTranslucency, hidden)) {
                FrameStats.terrainKept = true;
                FrameStats.sectionsDrawn = keptFrame.sections.length;
                return replay(keptFrame, dispatcher, camera, sections, groups, factory);
            }
            FrameStats.terrainKept = false;
            if (seenNow.length < visible.size()) {
                seenNow = new RenderSection[visible.size() + 256];
                meshesNow = new SectionMesh[visible.size() + 256];
            }
            long fadeMillis = Util.toMillis(fadeSeconds);
            long now = Util.getMillis();
            for (int section = 0; section < visible.size(); section++) {
                var renderSection = visible.get(section);
                var origin = renderSection.getRenderOrigin();
                long place = origin.asLong();
                var mesh = renderSection.getSectionMesh();
                seenNow[section] = renderSection;
                meshesNow[section] = mesh;
                long bounds = mesh instanceof SectionBounds.Access measured ? measured.honeydusk$bounds() : SectionBounds.WHOLE;
                signature += (place * 31 + 1) * (bounds + 7);
                int index = renderSection.index;
                if (collector != null) {
                    collector.add(place);
                    collector.add(bounds);
                    collector.add(index);
                }
                if (hidden != null && index < hidden.length && hidden[index] == place) continue;
                float cameraX = (float) (camera.x - origin.getX());
                float cameraY = (float) (camera.y - origin.getY());
                float cameraZ = (float) (camera.z - origin.getZ());
                float middleX = blockX + 0.5f - origin.getX(), middleY = blockY + 0.5f - origin.getY(), middleZ = blockZ + 0.5f - origin.getZ();
                if (FogReach.hides(middleX, middleY, middleZ, bounds)) continue;
                int sectionIndex = sections.size();
                boolean drawn = false;
                var kept = mesh instanceof FaceCulling.Access access ? access : null;
                var order = faceCulling && kept != null ? kept.honeydusk$groups() : null;
                double distanceSquared = Mth.lengthSquared(middleX - 8.0, middleY - 8.0, middleZ - 8.0);
                boolean details = distanceSquared < detailReach * detailReach;
                boolean canopies = distanceSquared < canopyReach * canopyReach;
                if (translucentFaces) resort(renderSection, mesh, cameraX, cameraY, cameraZ);
                boolean translucent = false;
                Plan plan = null, fresh = null;
                if (order != null) {
                    int key = viewKey(cameraX, cameraY, cameraZ, details, canopies);
                    plan = kept.honeydusk$plan();
                    if (plan == null || plan.key != key) {
                        plan = null;
                        fresh = new Plan(key);
                    }
                }
                for (int slot = 0; slot < LAYERS.length; slot++) {
                    var layer = LAYERS[slot];
                    if (plan != null && !layer.translucent()) {
                        int[] ranges = plan.ranges[slot];
                        if (ranges == null || ranges.length == 0) continue;
                        var planned = batches[slot];
                        if (planned == null) {
                            planned = new LayerBatches<>(slot, layer, false, groups.get(layer), factory);
                            batches[slot] = planned;
                        }
                        var draws = plan.draws[slot];
                        if (draws == null || plan.drawsSection[slot] != sectionIndex) {
                            draws = new IndexedDraw[ranges.length / 2];
                            for (int range = 0; range < ranges.length; range += 2) {
                                draws[range / 2] = new IndexedDraw(ranges[range + 1], 1, 0, ranges[range], sectionIndex);
                            }
                            plan.draws[slot] = draws;
                            plan.drawsSection[slot] = sectionIndex;
                        }
                        planned.addPlanned(plan.vertex[slot], draws);
                        drawn = true;
                        continue;
                    }
                    var draw = kept != null && !layer.translucent() ? kept.honeydusk$opaqueDraw(slot) : mesh.getSectionDraw(layer);
                    if (draw == null) continue;
                    translucent |= layer.translucent();
                    var layerBatches = batches[slot];
                    if (layerBatches == null) {
                        layerBatches = new LayerBatches<>(slot, layer, orderedTranslucency && layer.translucent(), groups.get(layer), factory);
                        batches[slot] = layerBatches;
                    }
                    boolean planning = fresh != null && !layer.translucent();
                    if (planning) layerBatches.recording = new IntArrayList(8);
                    int groupBase = layer.ordinal() * FaceCulling.GROUPS;
                    boolean grouped = order != null && !draw.hasCustomIndexBuffer() && !layer.translucent()
                            && order.totals()[layer.ordinal()] * 6 == draw.indexCount();
                    if (layerBatches.addMesh(dispatcher, mesh, draw, sectionIndex, grouped ? order : null, groupBase,
                            cameraX, cameraY, cameraZ, details, canopies)) {
                        drawn = true;
                        if (!draw.hasCustomIndexBuffer()) maxSharedIndices = Math.max(maxSharedIndices, draw.indexCount());
                        if (planning) {
                            fresh.ranges[slot] = layerBatches.recording.toIntArray();
                            fresh.vertex[slot] = layerBatches.recordedVertex;
                            if (!draw.hasCustomIndexBuffer()) fresh.maxSharedIndices = Math.max(fresh.maxSharedIndices, draw.indexCount());
                        }
                    } else {
                        settled = false;
                        if (planning) fresh.complete = false;
                    }
                    layerBatches.recording = null;
                }
                if (plan != null) maxSharedIndices = Math.max(maxSharedIndices, plan.maxSharedIndices);
                else if (fresh != null && fresh.complete) kept.honeydusk$plan(fresh);
                if (drawn) {
                    var visibility = renderSection.getVisibility(now, fadeMillis);
                    settled &= visibility == renderSection.getVisibility(now + fadeMillis + 1000L, fadeMillis);
                    if (translucent) {
                        sheer.add(section);
                        sheerPlace.add(sectionIndex);
                    }
                    sections.add(new ChunkSectionInfo(origin.getX(), origin.getY(), origin.getZ(), visibility));
                } else if (translucent) {
                    settled = false;
                }
            }
            FrameStats.sectionsDrawn = sections.size();
            GroundOcclusion.frame(signature);
            if (collector != null) GroundOcclusion.trace(collector, camera.x, camera.y, camera.z, signature);
            if (COUNT_QUADS) reportQuads();
            keptFrame = null;
            if (keeping && settled) {
                var frame = new Frame();
                frame.dispatcher = dispatcher;
                frame.blockX = blockX;
                frame.blockY = blockY;
                frame.blockZ = blockZ;
                frame.fog = FogReach.stamp();
                frame.detailReach = detailReach;
                frame.canopyReach = canopyReach;
                frame.faceCulling = faceCulling;
                frame.translucentFaces = translucentFaces;
                frame.ordered = orderedTranslucency;
                frame.hidden = hidden;
                frame.count = visible.size();
                frame.seen = Arrays.copyOf(seenNow, frame.count);
                frame.meshes = Arrays.copyOf(meshesNow, frame.count);
                frame.sheer = sheer.toIntArray();
                frame.sheerPlace = sheerPlace.toIntArray();
                frame.sections = sections.toArray(new ChunkSectionInfo[0]);
                for (int slot = 0; slot < LAYERS.length; slot++) {
                    if (!LAYERS[slot].translucent() && !groups.get(LAYERS[slot]).isEmpty()) frame.groups[slot] = groups.get(LAYERS[slot]).toArray();
                }
                frame.maxSharedIndices = maxSharedIndices;
                frame.signature = signature;
                frame.meshChanges = meshChanges;
                frame.listings = listings;
                keptFrame = frame;
            }
            return maxSharedIndices;
        } finally {
            dispatcher.unlock();
        }
    }

    private static double reach(boolean culling, double pixels) {
        var game = Minecraft.getInstance();
        if (!culling || game.player == null || game.player.isScoping()) return Double.MAX_VALUE;
        double halfFov = Math.toRadians(game.options.fov().get()) * 0.5;
        return game.getWindow().getHeight() / (2.0 * Math.tan(halfFov) * pixels);
    }

    private static void reportQuads() {
        if (++countedFrames < 200) return;
        var text = new StringBuilder("Quads drawn per frame:");
        for (int slot = 0; slot < LAYERS.length; slot++) text.append(' ').append(LAYERS[slot]).append(' ').append(drawnQuads[slot] / countedFrames);
        Honeydusk.LOG.info(text.append(" draws ").append(drawnCalls / countedFrames).toString());
        drawnCalls = 0;
        Arrays.fill(drawnQuads, 0);
        countedFrames = 0;
    }

    // the bytes a vertex of each layer takes, found once
    private static final int[] VERTEX_SIZES = new int[LAYERS.length];

    private static final class LayerBatches<G> {
        private final int slot;
        private final ChunkSectionLayer layer;
        private final boolean ordered;
        private final List<G> output;
        private final GroupFactory<G> factory;
        private final int vertexSize;
        private Map<GpuBuffer, List<Batch>> byVertex;
        private Batch last;
        private int runStart, runEnd;
        private IntArrayList recording;
        private GpuBuffer recordedVertex;

        LayerBatches(int slot, ChunkSectionLayer layer, boolean ordered, List<G> output, GroupFactory<G> factory) {
            this.slot = slot;
            this.layer = layer;
            this.ordered = ordered;
            this.output = output;
            this.factory = factory;
            if (VERTEX_SIZES[slot] == 0) VERTEX_SIZES[slot] = layer.pipeline(false).getVertexFormatBinding(0).getVertexSize();
            vertexSize = VERTEX_SIZES[slot];
        }

        boolean addMesh(SectionRenderDispatcher dispatcher, SectionMesh mesh, SectionMesh.SectionDraw draw, int section,
                        FaceCulling.Groups order, int groupBase, float cameraX, float cameraY, float cameraZ, boolean details,
                        boolean canopies) {
            IndexType type = draw.hasCustomIndexBuffer() ? draw.indexType() : null;
            var slice = dispatcher.getRenderSectionSlice(mesh, layer);
            if (slice == null || type != null && slice.indexBuffer() == null) return false;
            if (order != null) {
                addGroups(slice.vertexBuffer(), slice.vertexBufferOffset(), order, groupBase, cameraX, cameraY, cameraZ, details, canopies, section);
            } else {
                add(slice.vertexBuffer(), slice.vertexBufferOffset(), type == null ? null : slice.indexBuffer(),
                        slice.indexBufferOffset(), type, draw.indexCount(), section);
            }
            return true;
        }

        private void addGroups(GpuBuffer vertex, long vertexOffset, FaceCulling.Groups order, int groupBase,
                               float cameraX, float cameraY, float cameraZ, boolean details, boolean canopies, int section) {
            long quadBytes = 4L * vertexSize;
            int quad = 0;
            runStart = runEnd = 0;
            for (int group = 0; group < FaceCulling.GROUPS; group++) {
                int count = order.counts()[groupBase + group];
                if (count == 0) continue;
                int[] starts = order.starts()[groupBase + group];
                if (group == FaceCulling.UNASSIGNED) {
                    if (details) extend(vertex, vertexOffset, quadBytes, quad, quad + count, section);
                } else {
                    float camera = group == FaceCulling.UP || group == FaceCulling.DOWN ? cameraY
                            : group == FaceCulling.EAST || group == FaceCulling.WEST ? cameraX : cameraZ;
                    // the plane buckets on the camera's side of this direction
                    int first = 0, end = FaceCulling.BUCKETS;
                    if (FaceCulling.positive(group)) end = Math.min(end, Mth.floor(camera + 1.0f) + 1);
                    else first = Math.max(first, Mth.floor(camera) + 1);
                    if (end > first) {
                        if (starts == null) {
                            extend(vertex, vertexOffset, quadBytes, quad, quad + count, section);
                        } else {
                            extend(vertex, vertexOffset, quadBytes, quad + starts[first], quad + starts[end], section);
                            if (canopies) {
                                extend(vertex, vertexOffset, quadBytes, quad + starts[FaceCulling.BUCKETS + first],
                                        quad + starts[FaceCulling.BUCKETS + end], section);
                            }
                        }
                    }
                }
                quad += count;
            }
            extend(vertex, vertexOffset, quadBytes, Integer.MAX_VALUE, Integer.MAX_VALUE, section);
        }

        private void extend(GpuBuffer vertex, long vertexOffset, long quadBytes, int from, int to, int section) {
            if (to <= from && from != Integer.MAX_VALUE) return;
            if (runEnd > runStart && runEnd != from) {
                add(vertex, vertexOffset + runStart * quadBytes, null, 0, null, (runEnd - runStart) * 6, section);
                runStart = runEnd;
            }
            if (from == Integer.MAX_VALUE) return;
            if (runEnd == runStart) runStart = from;
            runEnd = to;
        }

        private void add(GpuBuffer vertex, long vertexOffset, GpuBuffer index, long indexOffset, IndexType type,
                         int count, int section) {
            if (COUNT_QUADS) {
                drawnQuads[slot] += count / 6;
                drawnCalls++;
            }
            if (recording != null) {
                recording.add((int) (vertexOffset / vertexSize));
                recording.add(count);
                recordedVertex = vertex;
            }
            int firstIndex = type == null ? 0 : (int) (indexOffset / type.bytes);
            batch(vertex, index, type).draws.add(new IndexedDraw(count, 1, firstIndex, (int) (vertexOffset / vertexSize), section));
        }

        void addPlanned(GpuBuffer vertex, IndexedDraw[] draws) {
            var into = batch(vertex, null, null).draws;
            for (var draw : draws) {
                if (COUNT_QUADS) {
                    drawnQuads[slot] += draw.indexCount() / 6;
                    drawnCalls++;
                }
                into.add(draw);
            }
        }

        private Batch batch(GpuBuffer vertex, GpuBuffer index, IndexType type) {
            if (last != null && last.vertex == vertex && last.matches(index, type)) return last;
            if (!ordered && last != null && byVertex == null) {
                byVertex = new IdentityHashMap<>(4);
                var first = new ArrayList<Batch>();
                first.add(last);
                byVertex.put(last.vertex, first);
            }
            List<Batch> candidates = byVertex == null ? null : byVertex.computeIfAbsent(vertex, ignored -> new ArrayList<>());
            if (candidates != null) {
                for (var candidate : candidates) {
                    if (candidate.matches(index, type)) {
                        last = candidate;
                        return last;
                    }
                }
            }
            last = new Batch(vertex, index, type, new ArrayList<>());
            if (candidates != null) candidates.add(last);
            output.add(factory.create(vertex, index, type, last.draws));
            return last;
        }
    }

    private record Batch(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws) {
        boolean matches(GpuBuffer otherIndex, IndexType otherType) {
            return index == otherIndex && type == otherType;
        }
    }
}
