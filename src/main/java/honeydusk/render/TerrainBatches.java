package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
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
import honeydusk.visuals.Zoom;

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
        // per layer, where its mesh lies in the buffer and how many faces it has
        private final long[] offsets = new long[LAYERS.length];
        private final int[] faces = new int[LAYERS.length];
        private int maxSharedIndices;
        private boolean complete = true;

        private Plan(int key) { this.key = key; }
    }

    // what stands behind each row of the list of sections, for the card to hold it against the picture
    static final class Rows {
        // a new list and a new list of translucent draws each have a number of their own
        int stamp, sheerStamp;
        final IntArrayList boxes = new IntArrayList(), index = new IntArrayList();
        final LongArrayList place = new LongArrayList();
        // the rows drawn before the card is asked
        final java.util.BitSet first = new java.util.BitSet();

        private void add(net.minecraft.core.BlockPos origin, long bounds, int index, boolean first) {
            if (first) this.first.set(this.index.size());
            boxes.add(origin.getX());
            boxes.add(origin.getY());
            boxes.add(origin.getZ());
            boxes.add((int) bounds);
            this.index.add(index);
            place.add(origin.asLong());
        }
    }

    private static Rows rows = new Rows();
    private static int stamps;

    static Rows rows() { return rows; }

    private static final class Frame {
        SectionRenderDispatcher dispatcher;
        int blockX, blockY, blockZ;
        long fog;
        double detailReach, canopyReach, nearReach;
        boolean faceCulling, translucentFaces, ordered;
        long[] hidden;
        int count;
        RenderSection[] seen;
        SectionMesh[] meshes;
        int[] sheer, sheerPlace;
        ChunkSectionInfo[] sections;
        int drawnSections;
        // per opaque layer, the draw groups handed to the game
        final Object[][] groups = new Object[LAYERS.length][], behind = new Object[LAYERS.length][];
        Rows rows;
        boolean parted;
        int partings;
        int maxSharedIndices;
        long signature;
        int meshChanges, listings;
        long cover;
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

    // nothing of a world is held once it is left
    public static void forget() {
        keptFrame = null;
        seenNow = new RenderSection[0];
        meshesNow = new SectionMesh[0];
        HOLDERS.clear();
        holdersOf = -1;
    }

    private static boolean again(Frame frame, SectionRenderDispatcher dispatcher, List<RenderSection> visible, int blockX, int blockY, int blockZ,
            double detailReach, double canopyReach, double nearReach, boolean faceCulling, boolean translucentFaces, boolean ordered, long[] hidden, boolean parted) {
        if (frame == null || frame.parted != parted || parted && frame.partings != LandSight.partings() || frame.dispatcher != dispatcher || frame.count != visible.size() || frame.blockX != blockX || frame.blockY != blockY
                || frame.blockZ != blockZ || frame.fog != FogReach.stamp() || frame.detailReach != detailReach || frame.canopyReach != canopyReach || frame.nearReach != nearReach
                || frame.faceCulling != faceCulling || frame.translucentFaces != translucentFaces || frame.ordered != ordered || frame.hidden != hidden || frame.cover != Cover.stamp()) {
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

    // changes with the list of sections and with their faces
    static long land() { return (long) listings << 32 | MESH_CHANGES.get() & 0xFFFFFFFFL; }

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
            Map<ChunkSectionLayer, List<G>> groups, Map<ChunkSectionLayer, List<G>> behind, GroupFactory<G> factory) {
        sections.addAll(new Lent<>(frame.sections));
        rows = frame.rows;
        var batches = (LayerBatches<G>[]) new LayerBatches<?>[LAYERS.length];
        for (int slot = 0; slot < LAYERS.length; slot++) {
            if (frame.groups[slot] != null) ((List) groups.get(LAYERS[slot])).addAll(new Lent<>(frame.groups[slot]));
            if (frame.behind[slot] != null) ((List) behind.get(LAYERS[slot])).addAll(new Lent<>(frame.behind[slot]));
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
            boolean far = FarLand.beyond(origin, frame.blockX, frame.blockY, frame.blockZ, frame.nearReach);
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
                layerBatches.far = far;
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
        frame.rows.sheerStamp = ++stamps;
        frame.sheerX = camera.x;
        frame.sheerY = camera.y;
        frame.sheerZ = camera.z;
        frame.sheerWrites = writes;
        frame.sheerMaxSharedIndices = maxSharedIndices;
        GroundOcclusion.frame(frame.signature);
        return maxSharedIndices;
    }

    private static int viewKey(float cameraX, float cameraY, float cameraZ, boolean details, boolean canopies) {
        return Math.clamp(Mth.floor(cameraX), -3, FaceCulling.BUCKETS) + 3
                | Math.clamp(Mth.floor(cameraY), -3, FaceCulling.BUCKETS) + 3 << 5
                | Math.clamp(Mth.floor(cameraZ), -3, FaceCulling.BUCKETS) + 3 << 10
                | (details ? 1 << 15 : 0) | (canopies ? 1 << 16 : 0);
    }

    @FunctionalInterface
    public interface GroupFactory<G> {
        G create(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws, boolean far);
    }

    public static <G> int extract(SectionRenderDispatcher dispatcher, List<RenderSection> visible,
            double fadeSeconds, boolean orderedTranslucency, List<ChunkSectionInfo> sections,
            Map<ChunkSectionLayer, List<G>> groups, GroupFactory<G> factory) {
        return extract(dispatcher, visible, fadeSeconds, orderedTranslucency, sections, groups, null, factory);
    }

    // with a second set of groups the solid draws of sections that have not been in sight lately go there
    static <G> int extract(SectionRenderDispatcher dispatcher, List<RenderSection> visible,
            double fadeSeconds, boolean orderedTranslucency, List<ChunkSectionInfo> sections,
            Map<ChunkSectionLayer, List<G>> groups, Map<ChunkSectionLayer, List<G>> behind, GroupFactory<G> factory) {
        if (behind != null) {
            rows = new Rows();
            rows.stamp = rows.sheerStamp = ++stamps;
        }
        boolean translucentFaces = HoneyduskOptions.translucentFaceCulling() && orderedTranslucency;
        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        if (translucentFaces) TranslucentFaces.camera(camera.x, camera.y, camera.z);
        else TranslucentFaces.unknown();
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
        @SuppressWarnings("unchecked")
        var behindBatches = (LayerBatches<G>[]) new LayerBatches<?>[LAYERS.length];
        int maxSharedIndices = 0;
        boolean faceCulling = HoneyduskOptions.faceCulling();
        double detailReach = reach(HoneyduskOptions.detailCulling(), DETAIL_PIXELS);
        double canopyReach = reach(HoneyduskOptions.farLeafCulling(), CANOPY_PIXELS);
        double nearReach = FarLand.reachSquared();
        boolean covering = Cover.ready();
        var hidden = covering ? null : GroundOcclusion.hidden(camera.x, camera.y, camera.z);
        var collector = covering ? null : GroundOcclusion.collector(camera.x, camera.y, camera.z);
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
            if (keeping && again(keptFrame, dispatcher, visible, blockX, blockY, blockZ, detailReach, canopyReach, nearReach, faceCulling, translucentFaces,
                    orderedTranslucency, hidden, behind != null)) {
                FrameStats.terrainKept = true;
                FrameStats.sectionsDrawn = keptFrame.drawnSections;
                return replay(keptFrame, dispatcher, camera, sections, groups, behind, factory);
            }
            FrameStats.terrainKept = false;
            if (seenNow.length < visible.size()) {
                seenNow = new RenderSection[visible.size() + 256];
                meshesNow = new SectionMesh[visible.size() + 256];
            }
            double covered = hidden == null ? 0.0 : GroundOcclusion.reach(visible, camera.x, camera.y, camera.z);
            int drawnSections = 0;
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
                if (hidden != null && index < hidden.length && hidden[index] == place && GroundOcclusion.apart(origin, camera.x, camera.y, camera.z) < covered) continue;
                if (covering && !Cover.shows(renderSection)) continue;
                float cameraX = (float) (camera.x - origin.getX());
                float cameraY = (float) (camera.y - origin.getY());
                float cameraZ = (float) (camera.z - origin.getZ());
                float middleX = blockX + 0.5f - origin.getX(), middleY = blockY + 0.5f - origin.getY(), middleZ = blockZ + 0.5f - origin.getZ();
                if (FogReach.hides(middleX, middleY, middleZ, bounds)) continue;
                boolean first = behind == null || LandSight.expected(index, place), far = FarLand.beyond(origin, blockX, blockY, blockZ, nearReach);
                int sectionIndex = sections.size();
                boolean drawn = false;
                var kept = mesh instanceof FaceCulling.Access access ? access : null;
                var order = faceCulling && kept != null ? kept.honeydusk$groups() : null;
                double distanceSquared = Mth.lengthSquared(middleX - 8.0, middleY - 8.0, middleZ - 8.0);
                boolean details = distanceSquared < detailReach * detailReach;
                boolean canopies = distanceSquared < canopyReach * canopyReach;
                if (translucentFaces) resort(renderSection, mesh, cameraX, cameraY, cameraZ);
                boolean translucent = false;
                int sheerIndex = sectionIndex;
                float visibility = renderSection.getVisibility(now, fadeMillis);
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
                        var side = first ? batches : behindBatches;
                        var planned = side[slot];
                        if (planned == null) {
                            planned = new LayerBatches<>(slot, layer, false, (first ? groups : behind).get(layer), factory);
                            side[slot] = planned;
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
                        planned.far = far;
                        planned.addPlanned(plan.vertex[slot], draws);
                        drawn = true;
                        if (Places.EACH_LAYER) {
                            sections.add(Places.of(origin, visibility, layer, plan.offsets[slot], plan.faces[slot]));
                            if (behind != null) rows.add(origin, bounds, index, first);
                            sectionIndex++;
                        }
                        continue;
                    }
                    var draw = kept != null && !layer.translucent() ? kept.honeydusk$opaqueDraw(slot) : mesh.getSectionDraw(layer);
                    if (draw == null) continue;
                    translucent |= layer.translucent();
                    var side = first || layer.translucent() ? batches : behindBatches;
                    var layerBatches = side[slot];
                    if (layerBatches == null) {
                        layerBatches = new LayerBatches<>(slot, layer, orderedTranslucency && layer.translucent(),
                                (side == batches ? groups : behind).get(layer), factory);
                        side[slot] = layerBatches;
                    }
                    layerBatches.far = far;
                    boolean planning = fresh != null && !layer.translucent();
                    if (planning) layerBatches.recording = new IntArrayList(8);
                    int groupBase = layer.ordinal() * FaceCulling.GROUPS;
                    boolean grouped = order != null && !draw.hasCustomIndexBuffer() && !layer.translucent()
                            && order.totals()[layer.ordinal()] * 6 == draw.indexCount();
                    if (layerBatches.addMesh(dispatcher, mesh, draw, sectionIndex, grouped ? order : null, groupBase,
                            cameraX, cameraY, cameraZ, details, canopies)) {
                        drawn = true;
                        if (layer.translucent()) sheerIndex = sectionIndex;
                        if (Places.EACH_LAYER) {
                            sections.add(Places.of(origin, visibility, layer, layerBatches.meshOffset, draw.indexCount() / 6));
                            if (behind != null) rows.add(origin, bounds, index, first);
                            sectionIndex++;
                        }
                        if (!draw.hasCustomIndexBuffer()) maxSharedIndices = Math.max(maxSharedIndices, draw.indexCount());
                        if (planning) {
                            fresh.ranges[slot] = layerBatches.recording.toIntArray();
                            fresh.vertex[slot] = layerBatches.recordedVertex;
                            fresh.offsets[slot] = layerBatches.meshOffset;
                            fresh.faces[slot] = draw.indexCount() / 6;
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
                    drawnSections++;
                    settled &= visibility == renderSection.getVisibility(now + fadeMillis + 1000L, fadeMillis);
                    if (translucent) {
                        sheer.add(section);
                        sheerPlace.add(sheerIndex);
                    }
                    if (!Places.EACH_LAYER) {
                        sections.add(Places.of(origin, visibility, null, 0L, 0));
                        if (behind != null) rows.add(origin, bounds, index, first);
                    }
                } else if (translucent) {
                    settled = false;
                }
            }
            FrameStats.sectionsDrawn = drawnSections;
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
                frame.nearReach = nearReach;
                frame.faceCulling = faceCulling;
                frame.translucentFaces = translucentFaces;
                frame.ordered = orderedTranslucency;
                frame.hidden = hidden;
                frame.cover = Cover.stamp();
                frame.count = visible.size();
                frame.seen = Arrays.copyOf(seenNow, frame.count);
                frame.meshes = Arrays.copyOf(meshesNow, frame.count);
                frame.sheer = sheer.toIntArray();
                frame.sheerPlace = sheerPlace.toIntArray();
                frame.sections = sections.toArray(new ChunkSectionInfo[0]);
                frame.drawnSections = drawnSections;
                for (int slot = 0; slot < LAYERS.length; slot++) {
                    if (!LAYERS[slot].translucent() && !groups.get(LAYERS[slot]).isEmpty()) frame.groups[slot] = groups.get(LAYERS[slot]).toArray();
                    if (behind != null && !behind.get(LAYERS[slot]).isEmpty()) frame.behind[slot] = behind.get(LAYERS[slot]).toArray();
                }
                frame.rows = rows;
                frame.parted = behind != null;
                frame.partings = LandSight.partings();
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

    // the faces turned toward a light far away in this direction, of sections that need not be in sight
    public static <G> int casters(SectionRenderDispatcher dispatcher, List<RenderSection> from, double lightX, double lightY, double lightZ,
            List<ChunkSectionInfo> sections, Map<ChunkSectionLayer, List<G>> groups, GroupFactory<G> factory) {
        if (dispatcher == null) return 0;
        @SuppressWarnings("unchecked")
        var batches = (LayerBatches<G>[]) new LayerBatches<?>[LAYERS.length];
        float x = (float) (lightX * 10000.0), y = (float) (lightY * 10000.0), z = (float) (lightZ * 10000.0);
        int maxSharedIndices = 0;
        dispatcher.lock();
        try {
            for (int each = 0; each < from.size(); each++) {
                var renderSection = from.get(each);
                var mesh = renderSection.getSectionMesh();
                var kept = mesh instanceof FaceCulling.Access access ? access : null;
                var order = kept != null ? kept.honeydusk$groups() : null;
                int sectionIndex = sections.size();
                boolean drawn = false;
                for (int slot = 0; slot < LAYERS.length; slot++) {
                    var layer = LAYERS[slot];
                    if (layer.translucent()) continue;
                    var draw = kept != null ? kept.honeydusk$opaqueDraw(slot) : mesh.getSectionDraw(layer);
                    if (draw == null) continue;
                    if (batches[slot] == null) batches[slot] = new LayerBatches<>(slot, layer, false, groups.get(layer), factory);
                    boolean grouped = order != null && !draw.hasCustomIndexBuffer() && order.totals()[layer.ordinal()] * 6 == draw.indexCount();
                    if (!batches[slot].addMesh(dispatcher, mesh, draw, sectionIndex, grouped ? order : null, layer.ordinal() * FaceCulling.GROUPS,
                            x, y, z, true, true)) {
                        honeydusk.visuals.SunShadows.waiting();
                        continue;
                    }
                    drawn = true;
                    if (!draw.hasCustomIndexBuffer()) maxSharedIndices = Math.max(maxSharedIndices, draw.indexCount());
                    if (Places.EACH_LAYER) {
                        sections.add(Places.of(renderSection.getRenderOrigin(), 1.0f, layer, batches[slot].meshOffset, draw.indexCount() / 6));
                        sectionIndex++;
                    }
                }
                if (drawn && !Places.EACH_LAYER) sections.add(Places.of(renderSection.getRenderOrigin(), 1.0f, null, 0L, 0));
            }
            return maxSharedIndices;
        } finally {
            dispatcher.unlock();
        }
    }

    private static double reach(boolean culling, double pixels) {
        var game = Minecraft.getInstance();
        if (!culling || game.player == null || game.player.isScoping()) return Double.MAX_VALUE;
        double halfFov = Math.toRadians(game.options.fov().get() * Zoom.field()) * 0.5;
        return game.getWindow().getHeight() / (2.0 * Math.tan(halfFov) * pixels * honeydusk.budget.Steady.far());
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

    private static final class LayerBatches<G> {
        private final int slot;
        private final ChunkSectionLayer layer;
        private final boolean ordered;
        private final List<G> output;
        private final GroupFactory<G> factory;
        private Map<GpuBuffer, List<Batch>> byVertex;
        private Batch last;
        private int runStart, runEnd;
        // whether the section being added lies beyond all that touches near land
        private boolean far;
        private IntArrayList recording;
        private GpuBuffer recordedVertex;
        // where the mesh drawn last lies in its buffer
        private long meshOffset;

        LayerBatches(int slot, ChunkSectionLayer layer, boolean ordered, List<G> output, GroupFactory<G> factory) {
            this.slot = slot;
            this.layer = layer;
            this.ordered = ordered;
            this.output = output;
            this.factory = factory;
        }

        boolean addMesh(SectionRenderDispatcher dispatcher, SectionMesh mesh, SectionMesh.SectionDraw draw, int section,
                        FaceCulling.Groups order, int groupBase, float cameraX, float cameraY, float cameraZ, boolean details,
                        boolean canopies) {
            IndexType type = draw.hasCustomIndexBuffer() ? draw.indexType() : null;
            var slice = dispatcher.getRenderSectionSlice(mesh, layer);
            if (slice == null || type != null && slice.indexBuffer() == null) return false;
            meshOffset = slice.vertexBufferOffset();
            if (order != null) {
                addGroups(slice.vertexBuffer(), order, groupBase, cameraX, cameraY, cameraZ, details, canopies, section);
            } else {
                add(slice.vertexBuffer(), 0, type == null ? null : slice.indexBuffer(),
                        slice.indexBufferOffset(), type, draw.indexCount(), section);
            }
            return true;
        }

        private void addGroups(GpuBuffer vertex, FaceCulling.Groups order, int groupBase,
                               float cameraX, float cameraY, float cameraZ, boolean details, boolean canopies, int section) {
            int quad = 0;
            runStart = runEnd = 0;
            for (int group = 0; group < FaceCulling.GROUPS; group++) {
                int count = order.counts()[groupBase + group];
                if (count == 0) continue;
                int[] starts = order.starts()[groupBase + group];
                if (group == FaceCulling.UNASSIGNED) {
                    if (details) extend(vertex, quad, quad + count, section);
                } else {
                    float camera = group == FaceCulling.UP || group == FaceCulling.DOWN ? cameraY
                            : group == FaceCulling.EAST || group == FaceCulling.WEST ? cameraX : cameraZ;
                    // the plane buckets on the camera's side of this direction, and one more, as the wind moves leaves out of their plane
                    // and the steps of a walk move the eye
                    int first = 0, end = FaceCulling.BUCKETS;
                    if (FaceCulling.positive(group)) end = Math.min(end, Mth.floor(camera) + 3);
                    else first = Math.max(first, Mth.floor(camera));
                    if (end > first) {
                        if (starts == null) {
                            extend(vertex, quad, quad + count, section);
                        } else {
                            extend(vertex, quad + starts[first], quad + starts[end], section);
                            if (canopies) {
                                extend(vertex, quad + starts[FaceCulling.BUCKETS + first],
                                        quad + starts[FaceCulling.BUCKETS + end], section);
                            }
                        }
                    }
                }
                quad += count;
            }
            extend(vertex, Integer.MAX_VALUE, Integer.MAX_VALUE, section);
        }

        private void extend(GpuBuffer vertex, int from, int to, int section) {
            if (to <= from && from != Integer.MAX_VALUE) return;
            if (runEnd > runStart && runEnd != from) {
                add(vertex, runStart, null, 0, null, (runEnd - runStart) * 6, section);
                runStart = runEnd;
            }
            if (from == Integer.MAX_VALUE) return;
            if (runEnd == runStart) runStart = from;
            runEnd = to;
        }

        // a draw of so many indices that begins at a face of the mesh drawn last
        private void add(GpuBuffer vertex, int face, GpuBuffer index, long indexOffset, IndexType type,
                         int count, int section) {
            if (COUNT_QUADS) {
                drawnQuads[slot] += count / 6;
                drawnCalls++;
            }
            int firstVertex = Places.vertex(layer, meshOffset, face);
            if (recording != null) {
                recording.add(firstVertex);
                recording.add(count);
                recordedVertex = vertex;
            }
            int firstIndex = type == null ? 0 : (int) (indexOffset / type.bytes);
            batch(vertex, index, type).draws.add(new IndexedDraw(count, 1, firstIndex, firstVertex, section));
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
            if (last != null && last.vertex == vertex && last.matches(index, type, far)) return last;
            if (!ordered && last != null && byVertex == null) {
                byVertex = new IdentityHashMap<>(4);
                var first = new ArrayList<Batch>();
                first.add(last);
                byVertex.put(last.vertex, first);
            }
            List<Batch> candidates = byVertex == null ? null : byVertex.computeIfAbsent(vertex, ignored -> new ArrayList<>());
            if (candidates != null) {
                for (var candidate : candidates) {
                    if (candidate.matches(index, type, far)) {
                        last = candidate;
                        return last;
                    }
                }
            }
            last = new Batch(vertex, index, type, new ArrayList<>(), far);
            if (candidates != null) candidates.add(last);
            output.add(factory.create(vertex, index, type, last.draws, far));
            return last;
        }
    }

    private record Batch(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws, boolean far) {
        boolean matches(GpuBuffer otherIndex, IndexType otherType, boolean otherFar) {
            return index == otherIndex && type == otherType && far == otherFar;
        }
    }
}
