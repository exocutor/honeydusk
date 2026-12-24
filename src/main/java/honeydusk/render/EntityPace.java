package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.feature.BlockModelFeatureRenderer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class EntityPace {
    // nearer than this, in blocks, a creature is posed in every frame
    private static final double CLOSE = 6.0;
    // beyond this, in blocks, a creature is posed at the slower pace
    private static final double FAR = 16.0;
    // the longest a pose is kept, in nanoseconds: within the far distance, and beyond it. a frame of a 60 hertz screen fits twice into the longer one
    private static final long NEAR_KEEP = 1_000_000_000L / 58L;
    private static final long FAR_KEEP = 1_000_000_000L / 29L;
    // longer kept poses make the frames of a crowd shorter, and shorter frames let poses be kept longer: one step more is tried for this many frames
    private static final int TRIAL = 16;
    // how long goes by before the next try, twice as long each time
    private static final long FIRST_REST = 1_000_000_000L, LONGEST_REST = 8_000_000_000L;
    // fewer creatures than this do not make a frame long
    private static final int CROWD = 100;
    // frames a creature may stay out of the frame before it is forgotten
    private static final int FORGET = 120;
    // the bytes of one vertex as a pose is taken down
    private static final int BYTES = CubeVertices.VERTEX_BYTES;
    // blocks the camera goes from the point the poses are laid out from before they are laid out anew
    private static final double STRAY = 16.0;
    // how long a thing at rest goes before it is posed again to see that it is still the same, in nanoseconds
    private static final long LOOK_AGAIN = 2_000_000_000L;
    // how far a corner may lie from where it was and still count as the same, in blocks
    private static final float SAME = 1.0f / 1024.0f;
    // the bytes of one vertex of written text: place, colour, texture place, light in one order or the other
    private static final int TEXT_BYTES = 28;
    private static final Direction[] SIDES = Direction.values();

    private static final class Pool {
        final RenderType type;
        final boolean text;
        final int bytes;
        // the vertices as the buffer holds them, and how many there is room for
        long memory;
        int room;
        // where the vertices in use end
        int end;
        // how many stretches are in use
        int held;
        GpuBuffer buffer;
        int bufferRoom;
        // stretches of vertices changed since the buffer was written: first and end of each
        final IntArrayList changed = new IntArrayList();
        // stretches let go, by the room they have
        final Int2ObjectOpenHashMap<IntArrayList> spare = new Int2ObjectOpenHashMap<>();
        PreparedRenderType prepared;

        Pool(RenderType type) {
            this.type = type;
            bytes = type.format().getVertexSize();
            text = bytes == TEXT_BYTES;
        }

        void changed(int from, int to) {
            int last = changed.size() - 1;
            if (last > 0 && changed.getInt(last) == from) changed.set(last, to);
            else {
                changed.add(from);
                changed.add(to);
            }
        }

        int take(int vertices) {
            held++;
            IntArrayList fitting = spare.get(vertices);
            if (fitting != null && !fitting.isEmpty()) return fitting.removeInt(fitting.size() - 1);
            int first = end;
            end += vertices;
            if (end > room) {
                int wider = Math.max(end, Math.max(4096, room + room / 2));
                memory = MemoryUtil.nmemRealloc(memory, (long) wider * bytes);
                MemoryUtil.memSet(memory + (long) room * bytes, 0, (long) (wider - room) * bytes);
                room = wider;
            }
            return first;
        }

        void empty(int first, int vertices) {
            if (vertices <= 0) return;
            MemoryUtil.memSet(memory + (long) first * bytes, 0, (long) vertices * bytes);
            changed(first, first + vertices);
        }

        void close() {
            if (memory != 0L) MemoryUtil.nmemFree(memory);
            if (buffer != null) buffer.close();
            memory = 0L;
            buffer = null;
        }
    }

    public static final class Slot {
        Pool pool;
        int first = -1, room, used;

        Slot(Pool pool) { this.pool = pool; }

        void release() {
            if (first < 0) return;
            pool.empty(first, used);
            if (--pool.held == 0) {
                pool.end = 0;
                pool.spare.clear();
            } else {
                pool.spare.computeIfAbsent(room, size -> new IntArrayList()).add(first);
            }
            first = -1;
            used = 0;
        }
    }

    public interface Paced {
        Share honeydusk$share();

        void honeydusk$share(Share share);
    }

    public static final class Share {
        final Kept kept;
        final int order;

        Share(Kept kept, int order) {
            this.kept = kept;
            this.order = order;
        }
    }

    private static final class Kept {
        // its shadow, and text the game draws in a phase of its own, handed to the frame again while the pose is kept
        final ArrayList<FeatureRenderPhase<?>> phases = new ArrayList<>();
        final ArrayList<SubmitNode> nodes = new ArrayList<>();
        // the models, items and blocks of the pose being taken down
        final ArrayList<SubmitNode> parts = new ArrayList<>();
        // the stretches the pose is written into, and how many of them the pose has filled
        final ArrayList<Slot> slots = new ArrayList<>();
        int filled;
        long posedAt;
        // the creature's tick its glow was last asked at, and the answer
        int glowAt = -1;
        boolean glowing;
        // the camera's place the shadow is laid out from
        double camX, camY, camZ;
        // the last frame the thing went into
        int frame = -1;
        // whether the thing is all models, items, blocks, written text and a shadow, so that it can be kept
        boolean fit;
        // what its look hangs on while it stands still, and whether this pose is only to see that it does
        AtRest.Look look;
        boolean checked;

        void release() {
            for (Slot slot : slots) slot.release();
            slots.clear();
            checked = false;
            filled = 0;
            nodes.clear();
            phases.clear();
        }
    }

    private static final Int2ObjectOpenHashMap<Kept> CREATURES = new Int2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<Kept> BLOCKS = new Long2ObjectOpenHashMap<>();
    // the thing each state of this frame was worked out from
    private static final IdentityHashMap<Object, Kept> POSED = new IdentityHashMap<>();
    // the things that keep their poses in this frame, and those posed anew
    private static final ArrayList<Kept> AGAIN = new ArrayList<>(), ANEW = new ArrayList<>();
    // the pools, by the order their materials are drawn in
    private static final Int2ObjectAVLTreeMap<IdentityHashMap<RenderType, Pool>> POOLS = new Int2ObjectAVLTreeMap<>();
    // the order of each phase that draws solid things
    private static final IdentityHashMap<FeatureRenderPhase<?>, Integer> SOLID = new IdentityHashMap<>();
    private static final PoseSink SINK = new PoseSink();
    private static final QuadInstance QUAD = new QuadInstance();
    private static SubmitNodeStorage storage;
    private static boolean ordersRead, pending, drawable, thick, stale;
    private static Kept taking;
    private static Object world;
    private static int frame, trial, goal, held;
    private static long now = System.nanoTime(), frameNanos = 16_000_000L, steadyNanos = 16_000_000L, restUntil = now, rest = FIRST_REST;
    private static double camX, camY, camZ, baseX, baseY, baseZ;

    private EntityPace() {}

    public static boolean keeps(Entity entity, double eyeX, double eyeY, double eyeZ) {
        if (!HoneyduskOptions.creaturePace() || thick) return false;
        double dx = entity.getX() - eyeX, dy = entity.getY() - eyeY, dz = entity.getZ() - eyeZ, apart = dx * dx + dy * dy + dz * dz;
        // the cheap questions first: whether a pose is kept for it at all, and whether it stands far enough off
        Kept kept = CREATURES.get(entity.getId());
        if (kept == null || !kept.fit || kept.frame != frame || !paced(entity, kept)) return false;
        if (kept.look != null) return rests(kept, entity.getId());
        return apart >= CLOSE * CLOSE && keeps(kept, apart, entity.getId());
    }

    public static boolean keeps(BlockEntity block, Object breaking, boolean near) {
        if (!HoneyduskOptions.creaturePace() || thick || breaking != null || !near) return false;
        BlockPos at = block.getBlockPos();
        Kept kept = BLOCKS.get(at.asLong());
        if (kept != null && kept.fit && kept.frame == frame && kept.look != null) return rests(kept, at.hashCode());
        double dx = at.getX() + 0.5 - camX, dy = at.getY() + 0.5 - camY, dz = at.getZ() + 0.5 - camZ;
        return keeps(kept, dx * dx + dy * dy + dz * dz, at.hashCode());
    }

    // a thing at rest keeps its mesh at any distance, and is posed now and then to see that nothing unknown moves it
    private static boolean rests(Kept kept, int turn) {
        if (!kept.look.same()) {
            kept.look = null;
            kept.checked = false;
            return false;
        }
        if (now - kept.posedAt > LOOK_AGAIN + (turn & 63) * (LOOK_AGAIN >> 6)) {
            kept.checked = true;
            return false;
        }
        AGAIN.add(kept);
        return true;
    }

    private static boolean keeps(Kept kept, double apart, int turn) {
        if (kept == null || !kept.fit || kept.frame != frame || apart < CLOSE * CLOSE) return false;
        long keep = apart < FAR * FAR ? NEAR_KEEP : FAR_KEEP;
        int turns = (int) Math.min(64L, keep / Math.max(1L, steadyNanos));
        if (trial > 0 && apart >= FAR * FAR) turns = Math.max(turns, goal);
        if (turns < 2 || Math.floorMod(frame + turn, turns) == 0 || now - kept.posedAt > keep * 2L) return false;
        AGAIN.add(kept);
        return true;
    }

    private static boolean paced(Entity entity) { return paced(entity, null); }

    private static boolean paced(Entity entity, Kept kept) {
        if (entity instanceof LivingEntity living) {
            if (entity instanceof Player || living.hurtTime > 0 || living.deathTime > 0) return false;
        } else if (!(entity instanceof ItemEntity) && !(entity instanceof ItemFrame)) {
            return false;
        }
        if (entity == Minecraft.getInstance().getCameraEntity()) return false;
        if (kept == null) return !entity.isCurrentlyGlowing();
        // whether it glows is asked once a tick, the answer is not cheap
        if (kept.glowAt != entity.tickCount) {
            kept.glowAt = entity.tickCount;
            kept.glowing = entity.isCurrentlyGlowing();
        }
        return !kept.glowing;
    }

    public static void posed(Entity entity, Object state) {
        if (!HoneyduskOptions.creaturePace() || thick || !paced(entity)) return;
        Kept kept = CREATURES.get(entity.getId());
        if (kept == null) CREATURES.put(entity.getId(), kept = new Kept());
        if (kept.look == null && entity instanceof ItemFrame frame) kept.look = AtRest.of(frame, state);
        POSED.put(state, kept);
    }

    public static void posed(BlockEntity block, Object state, Object breaking) {
        if (!HoneyduskOptions.creaturePace() || thick || breaking != null || state == null) return;
        long at = block.getBlockPos().asLong();
        Kept kept = BLOCKS.get(at);
        if (kept == null) BLOCKS.put(at, kept = new Kept());
        if (kept.look == null) kept.look = AtRest.of(block);
        POSED.put(state, kept);
    }

    public static void letGo() {
        stale = true;
        world = null;
    }

    public static void begin(Object nodes, double x, double y, double z) {
        if (!HoneyduskOptions.creaturePace()) {
            if (!CREATURES.isEmpty() || !BLOCKS.isEmpty() || !POOLS.isEmpty()) clear();
            storage = null;
            return;
        }
        Object level = Minecraft.getInstance().level;
        if (level != world || nodes != storage || stale) {
            stale = false;
            world = level;
            storage = nodes instanceof SubmitNodeStorage store ? store : null;
            clear();
        }
        camX = x;
        camY = y;
        camZ = z;
        ordersRead = false;
        thick = Minecraft.getInstance().getCameraEntity() instanceof LivingEntity viewer && (viewer.isEyeInFluid(FluidTags.WATER) || viewer.isEyeInFluid(FluidTags.LAVA)
                || viewer.isInPowderSnow || viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS));
        if (Math.abs(x - baseX) > STRAY || Math.abs(y - baseY) > STRAY || Math.abs(z - baseZ) > STRAY) rebase(Math.floor(x), Math.floor(y), Math.floor(z));
    }

    private static void rebase(double x, double y, double z) {
        float dx = (float) (baseX - x), dy = (float) (baseY - y), dz = (float) (baseZ - z);
        for (var pools : POOLS.values()) {
            for (Pool pool : pools.values()) {
                if (pool.end == 0) continue;
                shift(pool.memory, pool.end, pool.bytes, dx, dy, dz);
                pool.changed.clear();
                pool.changed(0, pool.end);
            }
        }
        baseX = x;
        baseY = y;
        baseZ = z;
    }

    private static void shift(long at, int vertices, int bytes, float dx, float dy, float dz) {
        for (long end = at + (long) vertices * bytes; at < end; at += bytes) {
            MemoryUtil.memPutFloat(at, MemoryUtil.memGetFloat(at) + dx);
            MemoryUtil.memPutFloat(at + 4L, MemoryUtil.memGetFloat(at + 4L) + dy);
            MemoryUtil.memPutFloat(at + 8L, MemoryUtil.memGetFloat(at + 8L) + dz);
        }
    }

    public static void take(Object state) {
        if (storage == null) return;
        Kept kept = POSED.get(state);
        if (kept == null) return;
        kept.nodes.clear();
        kept.phases.clear();
        kept.parts.clear();
        kept.filled = 0;
        kept.posedAt = now;
        kept.camX = camX;
        kept.camY = camY;
        kept.camZ = camZ;
        kept.frame = frame + 1;
        kept.fit = true;
        taking = kept;
    }

    public static void taken() {
        Kept kept = taking;
        if (kept == null) return;
        taking = null;
        if (kept.parts.isEmpty()) kept.fit = false;
        if (kept.fit) {
            ANEW.add(kept);
        } else {
            // the game draws the thing itself
            for (SubmitNode node : kept.parts) ((Paced) node).honeydusk$share(null);
            kept.look = null;
            kept.release();
        }
        kept.parts.clear();
    }

    public static void note(FeatureRenderPhase<?> phase, SubmitNode node) {
        Kept kept = taking;
        if (kept == null || !kept.fit) return;
        boolean text = node instanceof TextFeatureRenderer.Submit submit && PosedText.plain(submit);
        if (node instanceof ShadowFeatureRenderer.Submit shadow && shadow.pose() instanceof Matrix4f || text && order(phase) == Integer.MIN_VALUE) {
            kept.phases.add(phase);
            kept.nodes.add(node);
            return;
        }
        if (node instanceof ModelFeatureRenderer.Submit<?> model && model.sheetedDecalPose() == null && pooled(model.renderType())
                || node instanceof ItemFeatureRenderer.Submit item && item.outlineColor() == 0 && item.foilType() == ItemStackRenderState.FoilType.NONE && pooled(item)
                || node instanceof BlockModelFeatureRenderer.Submit block && block.sheetedDecalPose() == null && pooled(block.renderType())
                || text) {
            int order = order(phase);
            if (order != Integer.MIN_VALUE) {
                kept.parts.add(node);
                ((Paced) node).honeydusk$share(new Share(kept, order));
                return;
            }
        }
        kept.fit = false;
    }

    private static boolean pooled(RenderType type) {
        return type.format().getVertexSize() == CubeVertices.VERTEX_BYTES && type.primitiveTopology() == PrimitiveTopology.QUADS;
    }

    private static boolean pooled(ItemFeatureRenderer.Submit item) {
        for (BakedQuad quad : item.quads()) if (!pooled(quad.materialInfo().itemRenderType())) return false;
        return true;
    }

    private static int order(FeatureRenderPhase<?> phase) {
        Integer order = SOLID.get(phase);
        if (order == null && !ordersRead) {
            ordersRead = true;
            SOLID.clear();
            for (var entry : storage.getSubmitsPerOrder().int2ObjectEntrySet()) SOLID.put(((SubmitNodeCollection) entry.getValue()).solid, entry.getIntKey());
            order = SOLID.get(phase);
        }
        return order == null ? Integer.MIN_VALUE : order;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void again() {
        if (storage == null) return;
        FrameStats.posesKept = AGAIN.size();
        for (int at = 0, count = AGAIN.size(); at < count; at++) {
            Kept kept = AGAIN.get(at);
            float dx = (float) (kept.camX - camX), dy = (float) (kept.camY - camY), dz = (float) (kept.camZ - camZ);
            kept.camX = camX;
            kept.camY = camY;
            kept.camZ = camZ;
            kept.frame = frame + 1;
            for (int n = 0, nodes = kept.nodes.size(); n < nodes; n++) {
                SubmitNode node = kept.nodes.get(n);
                if (dx != 0.0f || dy != 0.0f || dz != 0.0f) pose(node).translateLocal(dx, dy, dz);
                ((FeatureRenderPhase) kept.phases.get(n)).submit(node);
            }
        }
        AGAIN.clear();
        POSED.clear();
        frame++;
        // a thing that did not go into this frame leaves the buffers
        sweep(CREATURES.values().iterator());
        sweep(BLOCKS.values().iterator());
        long time = System.nanoTime();
        frameNanos = Math.max(100_000L, Math.min(100_000_000L, time - now));
        // one long frame among short ones says little about the next
        steadyNanos += (Math.min(frameNanos, steadyNanos * 2L) - steadyNanos) / (trial > 0 ? 4L : 16L);
        now = time;
        attempt();
        pending = true;
    }

    private static Matrix4f pose(SubmitNode node) {
        return (Matrix4f) (node instanceof TextFeatureRenderer.Submit text ? text.pose() : ((ShadowFeatureRenderer.Submit) node).pose());
    }

    private static void attempt() {
        int turns = (int) Math.min(64L, FAR_KEEP / steadyNanos);
        if (trial > 0) {
            if (turns >= goal) {
                trial = 0;
                restUntil = now;
            } else if (--trial == 0) {
                restUntil = now + rest;
                rest = Math.min(rest * 2L, LONGEST_REST);
            }
        } else {
            // a hitch has thrown the crowd back, the way up starts at once
            if (turns < held && held > 1) {
                restUntil = now;
                rest = FIRST_REST;
            }
            if (turns > 0 && now >= restUntil && FrameStats.posesMade >= CROWD) {
                goal = turns + 1;
                trial = TRIAL;
            }
        }
        held = turns;
    }

    private static void sweep(java.util.Iterator<Kept> each) {
        while (each.hasNext()) {
            Kept kept = each.next();
            if (kept.frame == frame) continue;
            if (!kept.slots.isEmpty()) kept.release();
            if (frame - kept.frame > FORGET) each.remove();
        }
    }

    // a part went to the game after all, so the thing is posed in every frame
    static void unfit(Share share) { share.kept.fit = false; }

    public static Share share(Object node) { return ((Paced) node).honeydusk$share(); }

    public static PoseSink sink() {
        SINK.clear();
        return SINK;
    }

    public static void item(ItemFeatureRenderer.Submit item, Share share) {
        QUAD.setLightCoords(item.lightCoords());
        QUAD.setOverlayCoords(item.overlayCoords());
        int[] tints = item.tintLayers();
        RenderType run = null;
        SINK.clear();
        for (BakedQuad quad : item.quads()) {
            var material = quad.materialInfo();
            RenderType type = material.itemRenderType();
            if (type != run) {
                if (run != null) put(share, run, SINK);
                SINK.clear();
                run = type;
            }
            int tint = material.tintIndex();
            QUAD.setColor(material.isTinted() && tint >= 0 && tint < tints.length ? tints[tint] : -1);
            SINK.putBakedQuad(item.pose(), quad, QUAD);
        }
        if (run != null) put(share, run, SINK);
    }

    public static void block(BlockModelFeatureRenderer.Submit block, Share share) {
        QUAD.setLightCoords(block.lightCoords());
        QUAD.setOverlayCoords(block.overlayCoords());
        SINK.clear();
        for (BlockStateModelPart part : block.modelParts()) {
            for (Direction side : SIDES) block(block, part.getQuads(side));
            block(block, part.getQuads(null));
        }
        put(share, block.renderType(), SINK);
    }

    private static void block(BlockModelFeatureRenderer.Submit block, List<BakedQuad> quads) {
        int[] tints = block.tintLayers();
        for (BakedQuad quad : quads) {
            int tint = quad.materialInfo().tintIndex();
            QUAD.setColor(tint != -1 && tint < tints.length ? ARGB.multiply(block.tintColor(), tints[tint]) : block.tintColor());
            SINK.putBakedQuad(block.pose(), quad, QUAD);
        }
    }

    public static void put(Share share, RenderType type, PoseSink sink) {
        Kept kept = share.kept;
        Pool pool = POOLS.computeIfAbsent(share.order, key -> new IdentityHashMap<>()).computeIfAbsent(type, Pool::new);
        Slot slot;
        if (kept.filled < kept.slots.size()) {
            slot = kept.slots.get(kept.filled);
            if (slot.pool != pool) {
                slot.release();
                slot = new Slot(pool);
                kept.slots.set(kept.filled, slot);
            }
        } else {
            slot = new Slot(pool);
            kept.slots.add(slot);
        }
        kept.filled++;
        int vertices = sink.vertices();
        if (slot.first < 0 || vertices > slot.room) {
            slot.release();
            if (vertices == 0) return;
            slot.first = pool.take(vertices);
            slot.room = vertices;
        }
        long to = pool.memory + (long) slot.first * pool.bytes;
        float dx = (float) (camX - baseX), dy = (float) (camY - baseY), dz = (float) (camZ - baseZ);
        if (kept.checked && kept.look != null && !same(sink.address(), to, vertices, slot.used, pool, dx, dy, dz)) {
            AtRest.restless(kept.look);
            kept.look = null;
        }
        if (pool.text) PosedText.write(sink.address(), to, vertices, pool.type.format(), dx, dy, dz);
        else for (long from = sink.address(), at = to, end = to + (long) vertices * BYTES; at < end; at += BYTES, from += BYTES) {
            MemoryUtil.memPutFloat(at, MemoryUtil.memGetFloat(from) + dx);
            MemoryUtil.memPutFloat(at + 4L, MemoryUtil.memGetFloat(from + 4L) + dy);
            MemoryUtil.memPutFloat(at + 8L, MemoryUtil.memGetFloat(from + 8L) + dz);
            MemoryUtil.memPutLong(at + 12L, MemoryUtil.memGetLong(from + 12L));
            MemoryUtil.memPutLong(at + 20L, MemoryUtil.memGetLong(from + 20L));
            MemoryUtil.memPutLong(at + 28L, MemoryUtil.memGetLong(from + 28L));
        }
        if (vertices < slot.used) MemoryUtil.memSet(to + (long) vertices * pool.bytes, 0, (long) (slot.used - vertices) * pool.bytes);
        pool.changed(slot.first, slot.first + Math.max(vertices, slot.used));
        slot.used = vertices;
    }

    private static boolean same(long from, long at, int vertices, int before, Pool pool, float dx, float dy, float dz) {
        if (vertices != before) return false;
        for (int vertex = 0; vertex < vertices; vertex++, from += BYTES, at += pool.bytes) {
            if (Math.abs(MemoryUtil.memGetFloat(from) + dx - MemoryUtil.memGetFloat(at)) > SAME || Math.abs(MemoryUtil.memGetFloat(from + 4L) + dy - MemoryUtil.memGetFloat(at + 4L)) > SAME
                    || Math.abs(MemoryUtil.memGetFloat(from + 8L) + dz - MemoryUtil.memGetFloat(at + 8L)) > SAME) return false;
            if (pool.text ? !PosedText.same(from, at, pool.type.format()) : (MemoryUtil.memGetLong(from + 12L) != MemoryUtil.memGetLong(at + 12L) || MemoryUtil.memGetLong(from + 20L) != MemoryUtil.memGetLong(at + 20L)
                    || MemoryUtil.memGetLong(from + 28L) != MemoryUtil.memGetLong(at + 28L))) return false;
        }
        return true;
    }

    public static void ready() {
        if (!pending) return;
        pending = false;
        drawable = false;
        // a thing posed anew with fewer parts than before gives the stretches it no longer fills back
        for (Kept kept : ANEW) {
            kept.checked = false;
            while (kept.slots.size() > kept.filled) kept.slots.remove(kept.slots.size() - 1).release();
        }
        FrameStats.posesMade = ANEW.size();
        ANEW.clear();
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        var modelView = RenderSystem.getModelViewStack();
        for (var byType : POOLS.values()) {
            for (Pool pool : byType.values()) {
                pool.prepared = null;
                if (pool.end == 0) continue;
                if (pool.buffer == null || pool.bufferRoom < pool.room) {
                    if (pool.buffer != null) pool.buffer.close();
                    pool.buffer = RenderSystem.getDevice().createBuffer(() -> "Honeydusk posed things", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, (long) pool.room * pool.bytes);
                    pool.bufferRoom = pool.room;
                    pool.changed.clear();
                    pool.changed(0, pool.end);
                }
                // where most of a pool has changed, one wide write costs less than many small ones
                if (pool.changed.size() > 2) {
                    int from = pool.end, to = 0, sum = 0;
                    for (int at = 0; at < pool.changed.size(); at += 2) {
                        from = Math.min(from, pool.changed.getInt(at));
                        to = Math.max(to, pool.changed.getInt(at + 1));
                        sum += pool.changed.getInt(at + 1) - pool.changed.getInt(at);
                    }
                    if (sum * 2 > to - from) {
                        pool.changed.clear();
                        pool.changed.add(from);
                        pool.changed.add(to);
                    }
                }
                for (int at = 0; at < pool.changed.size(); at += 2) {
                    int from = pool.changed.getInt(at), to = pool.changed.getInt(at + 1);
                    encoder.writeToBuffer(pool.buffer.slice((long) from * pool.bytes, (long) (to - from) * pool.bytes),
                            MemoryUtil.memByteBuffer(pool.memory + (long) from * pool.bytes, (to - from) * pool.bytes));
                }
                pool.changed.clear();
                RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(pool.end / 4 * 6);
                modelView.pushMatrix();
                modelView.translate((float) (baseX - camX), (float) (baseY - camY), (float) (baseZ - camZ));
                pool.prepared = pool.type.prepare();
                modelView.popMatrix();
                drawable = true;
            }
        }
    }

    public static void draw(RenderPass pass) {
        if (!drawable) return;
        drawable = false;
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        for (var byType : POOLS.values()) {
            // what is written stands on the boards, so it comes after them
            for (int turn = 0; turn < 2; turn++) {
                for (Pool pool : byType.values()) {
                    if (pool.prepared == null || pool.text != (turn == 1)) continue;
                    pool.prepared.drawFromBuffer(new StagedVertexBuffer.ExecuteInfo(pool.buffer, null, indices.type(), 0, 0, pool.end / 4 * 6, PrimitiveTopology.QUADS), pass);
                    pool.prepared = null;
                }
            }
        }
    }

    private static void clear() {
        for (var byType : POOLS.values()) for (Pool pool : byType.values()) pool.close();
        POOLS.clear();
        AtRest.forget();
        CREATURES.clear();
        BLOCKS.clear();
        AGAIN.clear();
        ANEW.clear();
        POSED.clear();
        SOLID.clear();
        taking = null;
        pending = false;
        drawable = false;
    }
}