package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.stream.Stream;
import honeydusk.HoneyduskOptions;
import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import honeydusk.burden.Shares;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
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
import net.minecraft.util.Mth;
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
    // about what a corner takes, to weigh poses against corners
    private static final double CORNER_BYTES = 32.0;
    private static final Direction[] SIDES = Direction.values();

    private static final class Pool {
        final RenderType type;
        final boolean text;
        final int bytes;
        final Stretches vertices;
        // written anew in every frame from the camera's own place, the very numbers the game would hand over
        final boolean fresh;
        PreparedRenderType prepared;
        // whose corners it holds, asked for only while the card's time is looked into
        Shares shares;

        Pool(RenderType type, boolean fresh) {
            this.type = type;
            this.fresh = fresh;
            bytes = type.format().getVertexSize();
            text = bytes == TEXT_BYTES;
            vertices = new Stretches("Honeydusk posed things", bytes, GpuBuffer.USAGE_VERTEX, 4096, Integer.MAX_VALUE / bytes);
        }
    }

    public static final class Slot {
        Pool pool;
        int first = -1, room, used;

        Slot(Pool pool) { this.pool = pool; }

        void release() {
            if (first < 0) return;
            pool.vertices.empty(first, used);
            pool.vertices.give(first, room);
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
        // the creature or the block itself
        Object body;
        // its shadow, and text the game draws in a phase of its own, handed to the frame again while the pose is kept
        final ArrayList<FeatureRenderPhase<?>> phases = new ArrayList<>();
        final ArrayList<SubmitNode> nodes = new ArrayList<>();
        // the models, items and blocks of the pose being taken down
        final ArrayList<SubmitNode> parts = new ArrayList<>();
        // the stretches the pose is written into, and how many of them the pose has filled
        final ArrayList<Slot> slots = new ArrayList<>();
        int filled;
        // the models of it the card poses, and how many of them this pose has
        final ArrayList<Herds.Being> beings = new ArrayList<>();
        int seated;
        // where the camera was as the pose was taken down, and at the one before
        double eyeX, eyeY, eyeZ, eyeBeforeX, eyeBeforeY, eyeBeforeZ;
        // where the creature itself was, and how far it has gone since
        double x, y, z, wentX, wentY, wentZ;
        long posedAt;
        // the creature's tick its glow was last asked at, and the answer
        int glowAt = -1;
        boolean glowing;
        // the camera's place the shadow is laid out from
        double camX, camY, camZ;
        // the last frame the thing went into
        int frame = -1;
        // whether all of it the game draws among the solid things is models, items, blocks and written text, so that it can be drawn here
        boolean whole;
        // whether there is nothing else to it but a shadow, so that it can be kept
        boolean fit;
        // whether a layer of it is one the card does not pose. Eyes and trims lie in the very sides of the body, all of them have to be placed by the same sums
        boolean mixed;
        // what its look hangs on while it stands still, and whether this pose is only to see that it does
        AtRest.Look look;
        boolean checked;

        void release() {
            for (Slot slot : slots) slot.release();
            slots.clear();
            for (Herds.Being being : beings) being.release();
            beings.clear();
            checked = false;
            filled = seated = 0;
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
    // those of the first that are drawn in the frame being readied
    private static final ArrayList<Kept> STANDING = new ArrayList<>();
    // the stretches of one pool in the order they lie
    private static final ArrayList<Slot> LYING = new ArrayList<>();
    // all of them by how far off they stand, in rings of this many blocks
    private static final double RING = 2.0;
    private static final List<ArrayList<Kept>> RINGS = Stream.generate(() -> new ArrayList<Kept>()).limit(64).toList();
    // the pools, by the order their materials are drawn in
    private static final Int2ObjectAVLTreeMap<IdentityHashMap<Object, Pool>> POOLS = new Int2ObjectAVLTreeMap<>();
    // the order of each phase that draws solid things, and the phases that draw after them
    private static final IdentityHashMap<FeatureRenderPhase<?>, Integer> SOLID = new IdentityHashMap<>();
    private static final IdentityHashMap<FeatureRenderPhase<?>, Integer> LATER = new IdentityHashMap<>();
    // what is drawn after all orders of the solid things has its own order counted from here
    private static final int AFTER = 1 << 24;
    private static final PoseSink SINK = new PoseSink();
    private static final QuadInstance QUAD = new QuadInstance();
    private static SubmitNodeStorage storage;
    private static boolean ordersRead, pending, drawable, thick, stale;
    private static Kept taking;
    private static Object world;
    private static int frame, trial, goal, held;
    private static long now = System.nanoTime(), frameNanos = 16_000_000L, steadyNanos = 16_000_000L, restUntil = now, rest = FIRST_REST;
    private static double camX, camY, camZ, baseX, baseY, baseZ;
    // how far the frame is between two ticks, or below zero while the ticks stand still
    private static float between;
    private static int betweenFrame = -1;

    private EntityPace() {}

    public static boolean keeps(Entity entity, double eyeX, double eyeY, double eyeZ) {
        if (!HoneyduskOptions.creaturePace() || thick) return false;
        double dx = entity.getX() - eyeX, dy = entity.getY() - eyeY, dz = entity.getZ() - eyeZ, apart = dx * dx + dy * dy + dz * dz;
        // the cheap questions first: whether a pose is kept for it at all, and whether it stands far enough off
        Kept kept = CREATURES.get(entity.getId());
        if (kept == null || !kept.fit || kept.frame != frame || !paced(entity, kept)) return false;
        if (kept.look != null) return rests(kept, entity.getId());
        if (apart < CLOSE * CLOSE || !keeps(kept, apart, entity.getId())) return false;
        // what is all posed by the card goes on along its way while its limbs wait
        if (kept.filled == 0 && between() >= 0.0f) {
            kept.wentX = Mth.lerp(between, entity.xOld, entity.getX()) - kept.x;
            kept.wentY = Mth.lerp(between, entity.yOld, entity.getY()) - kept.y;
            kept.wentZ = Mth.lerp(between, entity.zOld, entity.getZ()) - kept.z;
        }
        return true;
    }

    private static float between() {
        if (betweenFrame != frame) {
            betweenFrame = frame;
            var game = Minecraft.getInstance();
            between = game.level != null && game.level.tickRateManager().runsNormally() ? game.getDeltaTracker().getGameTimeDeltaPartialTick(true) : -1.0f;
        }
        return between;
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

    private static boolean paced(Entity entity, Kept kept) {
        if (entity instanceof LivingEntity living) {
            if (entity instanceof Player || living.hurtTime > 0 || living.deathTime > 0) return false;
        } else if (!(entity instanceof ItemEntity) && !(entity instanceof ItemFrame)) {
            return false;
        }
        if (entity == Minecraft.getInstance().getCameraEntity()) return false;
        // whether it glows is asked once a tick, the answer is not cheap
        if (kept.glowAt != entity.tickCount) {
            kept.glowAt = entity.tickCount;
            kept.glowing = entity.isCurrentlyGlowing();
        }
        return !kept.glowing;
    }

    public static void posed(Entity entity, EntityRenderState state) {
        if (!HoneyduskOptions.creaturePace() || thick) return;
        Kept kept = CREATURES.get(entity.getId());
        if (kept == null) CREATURES.put(entity.getId(), kept = new Kept());
        kept.body = entity;
        kept.x = state.x;
        kept.y = state.y;
        kept.z = state.z;
        // the light may have eased on since the last tick, a look taken at a check holds what the pose is lit by
        if ((kept.look == null || kept.checked) && entity instanceof ItemFrame frame) kept.look = AtRest.of(frame, state);
        POSED.put(state, kept);
    }

    public static void posed(BlockEntity block, Object state, Object breaking) {
        if (!HoneyduskOptions.creaturePace() || thick || breaking != null || state == null) return;
        long at = block.getBlockPos().asLong();
        Kept kept = BLOCKS.get(at);
        if (kept == null) BLOCKS.put(at, kept = new Kept());
        kept.body = block;
        if (kept.look == null || kept.checked) kept.look = AtRest.of(block);
        kept.x = block.getBlockPos().getX() + 0.5;
        kept.y = block.getBlockPos().getY() + 0.5;
        kept.z = block.getBlockPos().getZ() + 0.5;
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
                if (pool.vertices.end == 0 || pool.fresh) continue;
                shift(pool.vertices.memory, pool.vertices.end, pool.bytes, dx, dy, dz);
                pool.vertices.changedAll();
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
        kept.filled = kept.seated = 0;
        kept.eyeBeforeX = kept.eyeX;
        kept.eyeBeforeY = kept.eyeY;
        kept.eyeBeforeZ = kept.eyeZ;
        kept.eyeX = camX;
        kept.eyeY = camY;
        kept.eyeZ = camZ;
        kept.wentX = kept.wentY = kept.wentZ = 0.0;
        kept.posedAt = now;
        kept.camX = camX;
        kept.camY = camY;
        kept.camZ = camZ;
        kept.frame = frame + 1;
        kept.fit = kept.whole = true;
        kept.mixed = false;
        taking = kept;
    }

    public static void taken() {
        Kept kept = taking;
        if (kept == null) return;
        taking = null;
        if (kept.parts.isEmpty()) kept.fit = kept.whole = false;
        if (kept.whole) {
            if (kept.mixed) blendedToGame(kept);
            ANEW.add(kept);
        } else {
            // the game draws the thing itself
            for (SubmitNode node : kept.parts) ((Paced) node).honeydusk$share(null);
            kept.look = null;
            kept.release();
        }
        kept.parts.clear();
    }

    private static void blendedToGame(Kept kept) {
        for (SubmitNode node : kept.parts) {
            if (((Paced) node).honeydusk$share().order < AFTER / 2) continue;
            ((Paced) node).honeydusk$share(null);
            kept.fit = false;
        }
    }

    public static void note(FeatureRenderPhase<?> phase, SubmitNode node) {
        Kept kept = taking;
        if (kept == null || !kept.whole) return;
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
            if (order == Integer.MIN_VALUE && whole(node)) order = LATER.getOrDefault(phase, Integer.MIN_VALUE);
            if (order != Integer.MIN_VALUE) {
                if (!carded(node)) kept.mixed = true;
                kept.parts.add(node);
                ((Paced) node).honeydusk$share(new Share(kept, order));
                return;
            }
        }
        kept.fit = false;
        if (node instanceof ModelFeatureRenderer.Submit<?> submit && !submit.renderType().isOutline()) kept.mixed = true;
        // what the game draws later on comes after the solid parts either way
        if (order(phase) != Integer.MIN_VALUE || !LATER.containsKey(phase)) kept.whole = false;
    }

    private static boolean carded(SubmitNode node) {
        return !(node instanceof ModelFeatureRenderer.Submit<?> submit) || submit.uvMapping() == null && Herds.takes(submit.renderType());
    }

    // whether the game blends the model although it hides all behind it
    private static boolean whole(SubmitNode node) {
        return node instanceof ModelFeatureRenderer.Submit<?> submit && submit.uvMapping() == null && ARGB.alpha(submit.tintedColor()) == 255 && Herds.able()
                && WholeTextures.of(submit.renderType(), now);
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
            LATER.clear();
            for (var entry : storage.getSubmitsPerOrder().int2ObjectEntrySet()) {
                var phases = (SubmitNodeCollection) entry.getValue();
                SOLID.put(phases.solid, entry.getIntKey());
                for (var later : phases.allPhases()) if (later != phases.solid) LATER.put(later, Integer.MIN_VALUE);
                // with the game's finer blending all that is half seen shares one phase and is weighed together
                if ((Object) phases.translucentModels != phases.shadows) LATER.put(phases.translucentModels, AFTER + entry.getIntKey());
            }
            order = SOLID.get(phase);
        }
        return order == null ? Integer.MIN_VALUE : order;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void again() {
        if (storage == null) return;
        FrameStats.posesKept = AGAIN.size();
        boolean followed = Ledger.fine;
        for (int at = 0, count = AGAIN.size(); at < count; at++) {
            Kept kept = AGAIN.get(at);
            if (followed) Ledger.goOver(kept.body);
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
        if (followed) Ledger.turn(Ledger.SHARED);
        STANDING.clear();
        STANDING.addAll(AGAIN);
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
            if (!kept.slots.isEmpty() || !kept.beings.isEmpty()) kept.release();
            if (frame - kept.frame > FORGET) each.remove();
        }
    }

    // a part went to the game after all, so the thing is posed in every frame
    static void unfit(Share share) { share.kept.fit = false; }

    // whether the card poses this model
    public static boolean herd(Share share, RenderType type, Model<?> model, PoseStack poses, int light, int overlay, int color) {
        Kept kept = share.kept;
        var herd = kept.mixed ? null : Herds.of(share.order, type, model.root());
        if (herd == null) return false;
        if (kept.seated == kept.beings.size()) kept.beings.add(new Herds.Being());
        var being = kept.beings.get(kept.seated);
        boolean checked = kept.checked && kept.look != null;
        float[] before = checked ? Herds.kept(being) : null;
        if (!Herds.pose(being, herd, model, poses, light, overlay, color)) return false;
        kept.seated++;
        POOLS.computeIfAbsent(share.order, key -> new IdentityHashMap<>());
        if (checked && !Herds.same(being, before, (float) (kept.eyeBeforeX - camX), (float) (kept.eyeBeforeY - camY), (float) (kept.eyeBeforeZ - camZ))) {
            AtRest.restless(kept.look);
            kept.look = null;
        }
        return true;
    }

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
        var pools = POOLS.computeIfAbsent(share.order, key -> new IdentityHashMap<>());
        Pool pool = pools.computeIfAbsent(type, key -> new Pool(type, false));
        // a layer the game draws may lie in the very sides of this one, eyes and glints do
        if (!kept.fit) pool = pools.computeIfAbsent(pool, key -> new Pool(type, true));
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
            slot.first = pool.vertices.take(vertices);
            slot.room = vertices;
        }
        long to = pool.vertices.at(slot.first);
        float dx = pool.fresh ? 0.0f : (float) (camX - baseX), dy = pool.fresh ? 0.0f : (float) (camY - baseY), dz = pool.fresh ? 0.0f : (float) (camZ - baseZ);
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
        pool.vertices.changed(slot.first, slot.first + Math.max(vertices, slot.used));
        slot.used = vertices;
    }

    // whether a pose came out as it was, in whatever light
    private static boolean same(long from, long at, int vertices, int before, Pool pool, float dx, float dy, float dz) {
        if (vertices != before) return false;
        for (int vertex = 0; vertex < vertices; vertex++, from += BYTES, at += pool.bytes) {
            if (Math.abs(MemoryUtil.memGetFloat(from) + dx - MemoryUtil.memGetFloat(at)) > SAME || Math.abs(MemoryUtil.memGetFloat(from + 4L) + dy - MemoryUtil.memGetFloat(at + 4L)) > SAME
                    || Math.abs(MemoryUtil.memGetFloat(from + 8L) + dz - MemoryUtil.memGetFloat(at + 8L)) > SAME) return false;
            if (pool.text ? !PosedText.same(from, at, pool.type.format()) : (MemoryUtil.memGetLong(from + 12L) != MemoryUtil.memGetLong(at + 12L) || MemoryUtil.memGetLong(from + 20L) != MemoryUtil.memGetLong(at + 20L)
                    || MemoryUtil.memGetInt(from + 32L) != MemoryUtil.memGetInt(at + 32L))) return false;
        }
        return true;
    }

    public static void ready() {
        if (!pending) return;
        pending = false;
        Herds.start();
        Shares sent = Ledger.fine ? follow() : null;
        for (Kept kept : STANDING) ring(kept);
        STANDING.clear();
        // a thing posed anew with fewer parts than before gives the stretches it no longer fills back
        for (Kept kept : ANEW) {
            kept.checked = false;
            while (kept.slots.size() > kept.filled) kept.slots.remove(kept.slots.size() - 1).release();
            while (kept.beings.size() > kept.seated) kept.beings.remove(kept.beings.size() - 1).release();
            ring(kept);
        }
        // the nearest go first, so that the card leaves out what stands behind them
        for (var ring : RINGS) {
            for (Kept kept : ring) stand(kept);
            ring.clear();
        }
        FrameStats.posesMade = ANEW.size();
        ANEW.clear();
        Object before = CardClock.turn(sent == null ? Ledger.THINGS : sent);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        drawable = Herds.send(encoder);
        var modelView = RenderSystem.getModelViewStack();
        for (var byType : POOLS.values()) {
            for (Pool pool : byType.values()) {
                pool.prepared = null;
                if (pool.vertices.end == 0) continue;
                if (pool.vertices.loose()) tighten(pool);
                pool.vertices.send(encoder);
                RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(pool.vertices.end / 4 * 6);
                modelView.pushMatrix();
                if (!pool.fresh) modelView.translate((float) (baseX - camX), (float) (baseY - camY), (float) (baseZ - camZ));
                pool.prepared = pool.type.prepare();
                modelView.popMatrix();
                drawable = true;
            }
        }
        CardClock.turn(before);
    }

    // the card goes through a pool up to its end, so what a crowd has left behind is closed up once it has gone
    private static void tighten(Pool pool) {
        lying(pool, CREATURES.values());
        lying(pool, BLOCKS.values());
        LYING.sort(Comparator.comparingInt(slot -> slot.first));
        int to = 0;
        for (Slot slot : LYING) {
            pool.vertices.move(slot.first, to, slot.room);
            slot.first = to;
            to += slot.room;
        }
        pool.vertices.tightened(to);
        LYING.clear();
    }

    private static void lying(Pool pool, Iterable<Kept> all) {
        for (Kept kept : all) for (Slot slot : kept.slots) if (slot.pool == pool && slot.first >= 0) LYING.add(slot);
    }

    // how many bytes of the frame's uploads belong to each thing
    private static Shares sent() {
        var sent = new Shares();
        for (Kept kept : STANDING) sent(sent, kept, false);
        for (Kept kept : ANEW) sent(sent, kept, true);
        return sent;
    }

    private static void sent(Shares sent, Kept kept, boolean posed) {
        double bytes = 0.0;
        for (int at = 0; at < kept.seated; at++) bytes += kept.beings.get(at).sent(posed);
        for (int at = 0; at < kept.filled && posed; at++) bytes += kept.slots.get(at).used * (double) kept.slots.get(at).pool.bytes;
        sent.weigh(Ledger.of(kept.body), bytes);
        Ledger.sends(kept.body, bytes / CORNER_BYTES);
    }

    // tells the ledger how many parts each thing has in the frame and what of it goes up, and the pools whose corners they draw
    private static Shares follow() {
        var before = Ledger.turn(Ledger.OWN);
        boolean shares = CardClock.fine();
        for (var byType : POOLS.values()) for (Pool pool : byType.values()) pool.shares = shares ? new Shares() : null;
        for (Kept kept : STANDING) follow(kept, shares);
        for (Kept kept : ANEW) follow(kept, shares);
        var sent = sent();
        Ledger.turn(before);
        return sent;
    }

    private static void follow(Kept kept, boolean shares) {
        Ledger.stands(kept.body, kept.filled + kept.seated);
        if (!shares) return;
        for (int at = 0; at < kept.filled; at++) {
            Slot slot = kept.slots.get(at);
            if (slot.first >= 0 && slot.used > 0 && slot.pool.shares != null) slot.pool.shares.add(Ledger.of(kept.body), slot.used);
        }
    }

    private static void ring(Kept kept) {
        if (kept.beings.isEmpty()) return;
        double dx = kept.x + kept.wentX - camX, dy = kept.y + kept.wentY - camY, dz = kept.z + kept.wentZ - camZ;
        RINGS.get(Math.min(RINGS.size() - 1, (int) (Math.sqrt(dx * dx + dy * dy + dz * dz) / RING))).add(kept);
    }

    private static void stand(Kept kept) {
        float x = (float) (kept.eyeX - camX + kept.wentX), y = (float) (kept.eyeY - camY + kept.wentY), z = (float) (kept.eyeZ - camZ + kept.wentZ);
        boolean shares = CardClock.fine();
        for (int at = 0, count = kept.beings.size(); at < count; at++) {
            Herds.place(kept.beings.get(at), x, y, z);
            if (shares) Herds.share(kept.beings.get(at), Ledger.of(kept.body));
        }
    }

    public static void draw(RenderPass pass) {
        if (!drawable) return;
        drawable = false;
        if (Ledger.on) Ledger.things(pass);
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        for (var layer : POOLS.int2ObjectEntrySet()) {
            var byType = layer.getValue();
            Herds.draw(pass, layer.getIntKey());
            // what is written stands on the boards, so it comes after them
            for (int turn = 0; turn < 2; turn++) {
                for (Pool pool : byType.values()) {
                    if (pool.prepared == null || pool.text != (turn == 1)) continue;
                    if (CardClock.fine() && pool.shares != null) CardClock.turn(pool.shares);
                    pool.prepared.drawFromBuffer(new StagedVertexBuffer.ExecuteInfo(pool.vertices.buffer, null, indices.type(), 0, 0, pool.vertices.end / 4 * 6, PrimitiveTopology.QUADS), pass);
                    pool.prepared = null;
                }
            }
        }
        if (Ledger.on) Ledger.thingsDone(pass);
    }

    private static void clear() {
        for (var byType : POOLS.values()) for (Pool pool : byType.values()) pool.vertices.close();
        POOLS.clear();
        Herds.clear();
        AtRest.forget();
        WholeTextures.forget();
        CREATURES.clear();
        BLOCKS.clear();
        AGAIN.clear();
        ANEW.clear();
        STANDING.clear();
        for (var ring : RINGS) ring.clear();
        POSED.clear();
        SOLID.clear();
        LATER.clear();
        taking = null;
        pending = false;
        drawable = false;
    }
}