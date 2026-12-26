package honeydusk.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import honeydusk.HoneyduskOptions;
import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import honeydusk.burden.Shares;
import honeydusk.burden.Written;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCString;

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
    // how long a thing at rest goes before it is posed again to see that it is still the same, in nanoseconds
    private static final long LOOK_AGAIN = 2_000_000_000L;
    // how far a corner may lie from where it was and still count as the same, in blocks
    private static final float SAME = 1.0f / 1024.0f;
    // blocks the camera goes from the point the poses are laid out from before they are laid out anew
    private static final double STRAY = 16.0;
    private static final Direction[] SIDES = Direction.values();
    private static final int BYTES = CubeVertices.VERTEX_BYTES;

    private static final class Pool {
        final RenderType type;
        // the vertices as they go to the game's buffer, and how many there is room for
        long memory;
        int room;
        // where the vertices in use end
        int end;
        // how many stretches are in use, and how many vertices these have room for
        int held, full;
        // stretches let go, by the room they have
        final Int2ObjectOpenHashMap<IntArrayList> spare = new Int2ObjectOpenHashMap<>();
        // the last frame the pool went to the screen
        int drawn = -1;
        // whose corners it holds, in the frames followed draw by draw
        Shares shares;

        Pool(RenderType type) { this.type = type; }

        int take(int vertices) {
            held++;
            full += vertices;
            IntArrayList fitting = spare.get(vertices);
            if (fitting != null && !fitting.isEmpty()) return fitting.removeInt(fitting.size() - 1);
            int first = end;
            end += vertices;
            if (end > room) {
                int wider = Math.max(end, Math.max(4096, room + room / 2));
                memory = MemoryUtil.nmemRealloc(memory, (long) wider * BYTES);
                MemoryUtil.memSet(memory + (long) room * BYTES, 0, (long) (wider - room) * BYTES);
                room = wider;
            }
            return first;
        }

        // whether most of what lies before the end has been let go
        boolean loose() { return end > 4096 && full * 2L < end; }

        void close() {
            if (memory != 0L) MemoryUtil.nmemFree(memory);
            memory = 0L;
        }
    }

    private static final class Slot {
        Pool pool;
        int first = -1, room, used;

        Slot(Pool pool) { this.pool = pool; }

        void release() {
            if (first < 0) return;
            MemoryUtil.memSet(pool.memory + (long) first * BYTES, 0, (long) used * BYTES);
            pool.full -= room;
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

    // a model, an item or a block held back from the game while its thing is being taken down
    private static final class Part {
        SubmitNodeCollection home;
        PoseStack.Pose pose;
        Model<Object> model;
        Object state;
        RenderType type;
        TextureAtlasSprite sprite;
        ItemDisplayContext context;
        int[] tints;
        List<BakedQuad> quads;
        List<BlockStateModelPart> blocks;
        int light, overlay, color;
    }

    private static final class Kept {
        // the creature or the block it is the pose of
        Object body;
        // its shadows, handed to the frame again while the pose is kept
        final IntArrayList orders = new IntArrayList();
        final ArrayList<Matrix4f> shadows = new ArrayList<>();
        final ArrayList<Float> radii = new ArrayList<>();
        final ArrayList<List<EntityRenderState.ShadowPiece>> pieces = new ArrayList<>();
        // the models, items and blocks of the pose being taken down
        final ArrayList<Part> parts = new ArrayList<>();
        // the stretches the pose is written into, and how many of them the pose has filled
        final ArrayList<Slot> slots = new ArrayList<>();
        int filled;
        long posedAt;
        // the creature's tick its glow was last asked at, and the answer
        int glowAt = -1;
        boolean glowing;
        // the camera's place the shadows are laid out from
        double camX, camY, camZ;
        // the last frame the thing went into, and the last it was asked to keep its pose in
        int frame = -1, asked = -1;
        // whether the thing is all solid models, items and shadows, so that it can be kept
        boolean fit;
        // what its look hangs on while it stands still, and whether this pose is only to see that it does
        AtRest.Look look;
        boolean checked;

        void release() {
            for (Slot slot : slots) slot.release();
            slots.clear();
            checked = false;
            filled = 0;
            orders.clear();
            shadows.clear();
            radii.clear();
            pieces.clear();
        }
    }

    private static final Int2ObjectOpenHashMap<Kept> CREATURES = new Int2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<Kept> BLOCKS = new Long2ObjectOpenHashMap<>();
    // the thing each state of this frame was worked out from
    private static final IdentityHashMap<Object, Kept> POSED = new IdentityHashMap<>();
    // the things that keep their poses in this frame
    private static final ArrayList<Kept> AGAIN = new ArrayList<>();
    // the stretches of one pool in the order they lie
    private static final ArrayList<Slot> LYING = new ArrayList<>();
    // the pools, by the order their materials are drawn in
    private static final Int2ObjectAVLTreeMap<IdentityHashMap<RenderType, Pool>> POOLS = new Int2ObjectAVLTreeMap<>();
    private static final IdentityHashMap<SubmitNodeCollection, Integer> ORDERS = new IdentityHashMap<>();
    private static final PoseSink SINK = new PoseSink();
    private static final QuadInstance QUAD = new QuadInstance();
    private static final PoseStack STACK = new PoseStack();
    private static SubmitNodeStorage storage;
    private static boolean drawable, thick, stale, passing;
    private static Kept taking;
    private static Object world;
    private static int frame, made;
    private static int trial, goal, held;
    private static long now = System.nanoTime(), steadyNanos = 16_000_000L, restUntil = now, rest = FIRST_REST;
    private static double camX, camY, camZ, baseX, baseY, baseZ;

    private EntityPace() {}

    public static boolean keeps(Entity entity, double eyeX, double eyeY, double eyeZ) {
        if (!HoneyduskOptions.creaturePace() || thick || storage == null) return false;
        double dx = entity.getX() - eyeX, dy = entity.getY() - eyeY, dz = entity.getZ() - eyeZ, apart = dx * dx + dy * dy + dz * dz;
        // the cheap questions first: whether a pose is kept for it at all, and whether it stands far enough off
        Kept kept = CREATURES.get(entity.getId());
        if (kept == null || !kept.fit || kept.frame != frame || kept.look == null && apart < CLOSE * CLOSE || !paced(entity, kept)) return false;
        if (kept.look != null) return rests(kept, entity.getId());
        return keeps(kept, apart, entity.getId());
    }

    public static boolean keeps(BlockEntity block, Object breaking, boolean near) {
        if (!HoneyduskOptions.creaturePace() || thick || storage == null || breaking != null || !near) return false;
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
        again(kept);
        return true;
    }

    private static void again(Kept kept) {
        if (kept.asked == frame) return;
        kept.asked = frame;
        AGAIN.add(kept);
    }

    private static boolean keeps(Kept kept, double apart, int turn) {
        if (kept == null || !kept.fit || kept.frame != frame || apart < CLOSE * CLOSE) return false;
        long keep = apart < FAR * FAR ? NEAR_KEEP : FAR_KEEP;
        int turns = (int) Math.min(64L, keep / Math.max(1L, steadyNanos));
        if (trial > 0 && apart >= FAR * FAR) turns = Math.max(turns, goal);
        if (turns < 2 || Math.floorMod(frame + turn, turns) == 0 || now - kept.posedAt > keep * 2L) return false;
        again(kept);
        return true;
    }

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
        if (!HoneyduskOptions.creaturePace() || thick) return;
        Kept kept = CREATURES.get(entity.getId());
        if (!paced(entity, kept)) return;
        if (kept == null) CREATURES.put(entity.getId(), kept = new Kept());
        kept.body = entity;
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
        made = 0;
        thick = Minecraft.getInstance().getCameraEntity() instanceof LivingEntity viewer && (viewer.isEyeInFluid(FluidTags.WATER) || viewer.isEyeInFluid(FluidTags.LAVA)
                || viewer.isInPowderSnow || viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS));
        if (Math.abs(x - baseX) > STRAY || Math.abs(y - baseY) > STRAY || Math.abs(z - baseZ) > STRAY) rebase(Math.floor(x), Math.floor(y), Math.floor(z));
    }

    private static void rebase(double x, double y, double z) {
        float dx = (float) (baseX - x), dy = (float) (baseY - y), dz = (float) (baseZ - z);
        for (var pools : POOLS.values()) {
            for (Pool pool : pools.values()) {
                for (long at = pool.memory, end = at + (long) pool.end * BYTES; at < end; at += BYTES) {
                    MemoryUtil.memPutFloat(at, MemoryUtil.memGetFloat(at) + dx);
                    MemoryUtil.memPutFloat(at + 4L, MemoryUtil.memGetFloat(at + 4L) + dy);
                    MemoryUtil.memPutFloat(at + 8L, MemoryUtil.memGetFloat(at + 8L) + dz);
                }
            }
        }
        baseX = x;
        baseY = y;
        baseZ = z;
    }

    public static void take(Object state) {
        if (storage == null) return;
        Kept kept = POSED.get(state);
        if (kept == null) return;
        kept.orders.clear();
        kept.shadows.clear();
        kept.radii.clear();
        kept.pieces.clear();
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
            made++;
            for (Part part : kept.parts) write(kept, part);
            // a thing posed with fewer parts than before gives the stretches it no longer fills back
            while (kept.slots.size() > kept.filled) kept.slots.remove(kept.slots.size() - 1).release();
            kept.checked = false;
        } else {
            kept.look = null;
            // the game draws the thing itself
            passing = true;
            try {
                for (Part part : kept.parts) {
                    STACK.pushPose();
                    STACK.last().set(part.pose);
                    if (part.model != null) part.home.submitModel(part.model, part.state, STACK, part.type, part.light, part.overlay, part.color, part.sprite, 0, null);
                    else if (part.blocks != null) part.home.submitBlockModel(STACK, part.type, part.blocks, part.tints, part.light, part.overlay, 0);
                    else part.home.submitItem(STACK, part.context, part.light, part.overlay, 0, part.tints, part.quads, ItemStackRenderState.FoilType.NONE);
                    STACK.popPose();
                }
            } finally {
                passing = false;
            }
            kept.release();
        }
        kept.parts.clear();
    }

    private static boolean pooled(RenderType type) {
        return !type.hasBlending() && type.format().getVertexSize() == BYTES && type.mode() == VertexFormat.Mode.QUADS;
    }

    // true when the model was taken, so that the game leaves it out of the frame
    @SuppressWarnings("unchecked")
    public static boolean model(SubmitNodeCollection home, Model<?> model, Object state, PoseStack stack, RenderType type, int light, int overlay, int color,
                                TextureAtlasSprite sprite, int outline, Object breaking) {
        Kept kept = taking;
        if (kept == null || passing || !kept.fit) return false;
        if (outline != 0 || breaking != null || !pooled(type)) {
            kept.fit = false;
            return false;
        }
        Part part = new Part();
        part.home = home;
        part.pose = stack.last().copy();
        part.model = (Model<Object>) model;
        part.state = state;
        part.type = type;
        part.sprite = sprite;
        part.light = light;
        part.overlay = overlay;
        part.color = color;
        kept.parts.add(part);
        return true;
    }

    public static boolean item(SubmitNodeCollection home, PoseStack stack, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
                               List<BakedQuad> quads, ItemStackRenderState.FoilType foil) {
        Kept kept = taking;
        if (kept == null || passing || !kept.fit) return false;
        boolean plain = outline == 0 && foil == ItemStackRenderState.FoilType.NONE;
        if (plain) for (BakedQuad quad : quads) if (!pooled(quad.materialInfo().itemRenderType())) plain = false;
        if (!plain) {
            kept.fit = false;
            return false;
        }
        Part part = new Part();
        part.home = home;
        part.pose = stack.last().copy();
        part.context = context;
        part.tints = tints;
        part.quads = quads;
        part.light = light;
        part.overlay = overlay;
        kept.parts.add(part);
        return true;
    }

    public static boolean block(SubmitNodeCollection home, PoseStack stack, RenderType type, List<BlockStateModelPart> blocks, int[] tints, int light, int overlay, int outline) {
        Kept kept = taking;
        if (kept == null || passing || !kept.fit) return false;
        if (outline != 0 || !pooled(type)) {
            kept.fit = false;
            return false;
        }
        Part part = new Part();
        part.home = home;
        part.pose = stack.last().copy();
        part.type = type;
        part.blocks = blocks;
        part.tints = tints;
        part.light = light;
        part.overlay = overlay;
        kept.parts.add(part);
        return true;
    }

    public static void shadow(SubmitNodeCollection home, PoseStack stack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
        Kept kept = taking;
        if (kept == null || passing || !kept.fit) return;
        kept.orders.add(order(home));
        kept.shadows.add(new Matrix4f(stack.last().pose()));
        kept.radii.add(radius);
        kept.pieces.add(pieces);
    }

    // anything else a thing hands to the frame is beyond keeping
    public static void other() {
        Kept kept = taking;
        if (kept != null && !passing) kept.fit = false;
    }

    private static int order(SubmitNodeCollection home) {
        Integer order = ORDERS.get(home);
        if (order == null) {
            ORDERS.clear();
            for (var entry : storage.getSubmitsPerOrder().int2ObjectEntrySet()) ORDERS.put(entry.getValue(), entry.getIntKey());
            order = ORDERS.get(home);
        }
        return order == null ? 0 : order;
    }

    private static void write(Kept kept, Part part) {
        int order = order(part.home);
        if (part.model != null) {
            SINK.clear();
            STACK.pushPose();
            STACK.last().set(part.pose);
            part.model.setupAnim(part.state);
            part.model.renderToBuffer(STACK, part.sprite == null ? SINK : part.sprite.wrap(SINK), part.light, part.overlay, part.color);
            STACK.popPose();
            put(kept, order, part.type, SINK);
            return;
        }
        QUAD.setLightCoords(part.light);
        QUAD.setOverlayCoords(part.overlay);
        if (part.blocks != null) {
            SINK.clear();
            for (BlockStateModelPart block : part.blocks) {
                for (Direction side : SIDES) block(part, block.getQuads(side));
                block(part, block.getQuads(null));
            }
            put(kept, order, part.type, SINK);
            return;
        }
        RenderType run = null;
        SINK.clear();
        for (BakedQuad quad : part.quads) {
            var material = quad.materialInfo();
            RenderType type = material.itemRenderType();
            if (type != run) {
                if (run != null) put(kept, order, run, SINK);
                SINK.clear();
                run = type;
            }
            int tint = material.tintIndex();
            QUAD.setColor(material.isTinted() && tint >= 0 && tint < part.tints.length ? part.tints[tint] : -1);
            SINK.putBakedQuad(part.pose, quad, QUAD);
        }
        if (run != null) put(kept, order, run, SINK);
    }

    private static void block(Part part, List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            int tint = quad.materialInfo().tintIndex();
            QUAD.setColor(tint != -1 && tint < part.tints.length ? part.tints[tint] : -1);
            SINK.putBakedQuad(part.pose, quad, QUAD);
        }
    }

    private static void put(Kept kept, int order, RenderType type, PoseSink sink) {
        Pool pool = POOLS.computeIfAbsent(order, key -> new IdentityHashMap<>()).computeIfAbsent(type, Pool::new);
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
        long to = pool.memory + (long) slot.first * BYTES;
        float dx = (float) (camX - baseX), dy = (float) (camY - baseY), dz = (float) (camZ - baseZ);
        if (kept.checked && kept.look != null && !same(sink.address(), to, vertices, slot.used, dx, dy, dz)) {
            AtRest.restless(kept.look);
            kept.look = null;
        }
        for (long from = sink.address(), at = to, end = to + (long) vertices * BYTES; at < end; at += BYTES, from += BYTES) {
            MemoryUtil.memPutFloat(at, MemoryUtil.memGetFloat(from) + dx);
            MemoryUtil.memPutFloat(at + 4L, MemoryUtil.memGetFloat(from + 4L) + dy);
            MemoryUtil.memPutFloat(at + 8L, MemoryUtil.memGetFloat(from + 8L) + dz);
            MemoryUtil.memPutLong(at + 12L, MemoryUtil.memGetLong(from + 12L));
            MemoryUtil.memPutLong(at + 20L, MemoryUtil.memGetLong(from + 20L));
            MemoryUtil.memPutLong(at + 28L, MemoryUtil.memGetLong(from + 28L));
        }
        if (vertices < slot.used) MemoryUtil.memSet(to + (long) vertices * BYTES, 0, (long) (slot.used - vertices) * BYTES);
        slot.used = vertices;
    }

    private static boolean same(long from, long at, int vertices, int before, float dx, float dy, float dz) {
        if (vertices != before) return false;
        for (int vertex = 0; vertex < vertices; vertex++, from += BYTES, at += BYTES) {
            if (Math.abs(MemoryUtil.memGetFloat(from) + dx - MemoryUtil.memGetFloat(at)) > SAME || Math.abs(MemoryUtil.memGetFloat(from + 4L) + dy - MemoryUtil.memGetFloat(at + 4L)) > SAME
                    || Math.abs(MemoryUtil.memGetFloat(from + 8L) + dz - MemoryUtil.memGetFloat(at + 8L)) > SAME || MemoryUtil.memGetLong(from + 12L) != MemoryUtil.memGetLong(at + 12L)
                    || MemoryUtil.memGetLong(from + 20L) != MemoryUtil.memGetLong(at + 20L) || MemoryUtil.memGetInt(from + 32L) != MemoryUtil.memGetInt(at + 32L)) return false;
        }
        return true;
    }

    public static void again() {
        if (storage == null) return;
        passing = true;
        boolean followed = Ledger.fine;
        try {
            for (int at = 0, count = AGAIN.size(); at < count; at++) {
                Kept kept = AGAIN.get(at);
                if (followed) Ledger.goOver(kept.body);
                float dx = (float) (kept.camX - camX), dy = (float) (kept.camY - camY), dz = (float) (kept.camZ - camZ);
                kept.camX = camX;
                kept.camY = camY;
                kept.camZ = camZ;
                kept.frame = frame + 1;
                for (int n = 0, shadows = kept.shadows.size(); n < shadows; n++) {
                    Matrix4f pose = kept.shadows.get(n);
                    if (dx != 0.0f || dy != 0.0f || dz != 0.0f) pose.translateLocal(dx, dy, dz);
                    STACK.pushPose();
                    STACK.last().pose().set(pose);
                    storage.order(kept.orders.getInt(n)).submitShadow(STACK, kept.radii.get(n), kept.pieces.get(n));
                    STACK.popPose();
                }
            }
        } finally {
            passing = false;
        }
        if (followed) Ledger.turn(Ledger.SHARED);
        FrameStats.posesMade = made;
        FrameStats.posesKept = AGAIN.size();
        AGAIN.clear();
        POSED.clear();
        ORDERS.clear();
        frame++;
        // a thing that did not go into this frame leaves the pools
        sweep(CREATURES.values().iterator());
        sweep(BLOCKS.values().iterator());
        if (followed) follow();
        long time = System.nanoTime();
        long frameNanos = Math.max(100_000L, Math.min(100_000_000L, time - now));
        // one long frame among short ones says little about the next
        steadyNanos += (Math.min(frameNanos, steadyNanos * 2L) - steadyNanos) / (trial > 0 ? 4L : 16L);
        now = time;
        attempt();
        drawable = true;
    }

    // tells the ledger how many parts each thing has in the frame, and the pools whose corners they draw
    private static void follow() {
        var before = Ledger.turn(Ledger.OWN);
        boolean shares = CardClock.fine();
        for (var byType : POOLS.values()) for (Pool pool : byType.values()) pool.shares = shares ? new Shares() : null;
        for (Kept kept : CREATURES.values()) follow(kept, shares);
        for (Kept kept : BLOCKS.values()) follow(kept, shares);
        Ledger.turn(before);
    }

    private static void follow(Kept kept, boolean shares) {
        if (kept.frame != frame || kept.filled == 0) return;
        Ledger.stands(kept.body, kept.filled);
        for (int at = 0; at < kept.filled; at++) Ledger.sends(kept.body, kept.slots.get(at).used);
        if (!shares) return;
        for (int at = 0; at < kept.filled; at++) {
            Slot slot = kept.slots.get(at);
            if (slot.first >= 0 && slot.used > 0 && slot.pool.shares != null) slot.pool.shares.add(Ledger.of(kept.body), slot.used);
        }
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

    // the kept poses of one order, right after the game's own solid models of that order
    public static void draw(SubmitNodeCollection home, MultiBufferSource buffers) {
        if (!drawable || storage == null) return;
        var pools = POOLS.get(order(home));
        if (pools == null) return;
        if (Ledger.fine) Written.copies();
        for (Pool pool : pools.values()) draw(pool, buffers);
        if (Ledger.fine) Written.copiesOver();
    }

    // the poses whose order the game had nothing of its own for
    public static void drawRest(MultiBufferSource buffers) {
        if (!drawable) return;
        drawable = false;
        if (storage == null) return;
        if (Ledger.fine) Written.copies();
        for (var pools : POOLS.values()) for (Pool pool : pools.values()) draw(pool, buffers);
        if (Ledger.fine) deal();
        ORDERS.clear();
    }

    // the copying is dealt out by the corners each thing has in the pools
    private static void deal() {
        Ledger.turn(Ledger.OWN);
        double all = 0.0;
        for (Kept kept : CREATURES.values()) all += pooled(kept);
        for (Kept kept : BLOCKS.values()) all += pooled(kept);
        for (Kept kept : CREATURES.values()) if (pooled(kept) > 0) Written.takes(kept.body, pooled(kept) / all);
        for (Kept kept : BLOCKS.values()) if (pooled(kept) > 0) Written.takes(kept.body, pooled(kept) / all);
        Written.dealt();
        Ledger.turn(Ledger.SHARED);
    }

    private static int pooled(Kept kept) {
        int corners = 0;
        if (kept.frame == frame) for (int at = 0; at < kept.filled; at++) if (kept.slots.get(at).first >= 0) corners += kept.slots.get(at).used;
        return corners;
    }

    // a pool is copied up to its end, so what a crowd has left behind is closed up once it has gone
    private static void tighten(Pool pool) {
        lying(pool, CREATURES.values());
        lying(pool, BLOCKS.values());
        LYING.sort(Comparator.comparingInt(slot -> slot.first));
        int to = 0;
        for (Slot slot : LYING) {
            if (to < slot.first) LibCString.nmemmove(pool.memory + (long) to * BYTES, pool.memory + (long) slot.first * BYTES, (long) slot.room * BYTES);
            slot.first = to;
            to += slot.room;
        }
        MemoryUtil.memSet(pool.memory + (long) to * BYTES, 0, (long) (pool.end - to) * BYTES);
        pool.end = to;
        pool.spare.clear();
        LYING.clear();
    }

    private static void lying(Pool pool, Iterable<Kept> all) {
        for (Kept kept : all) for (Slot slot : kept.slots) if (slot.pool == pool && slot.first >= 0) LYING.add(slot);
    }

    private static void draw(Pool pool, MultiBufferSource buffers) {
        if (pool.drawn == frame || pool.end == 0) return;
        pool.drawn = frame;
        if (pool.loose()) tighten(pool);
        VertexConsumer buffer = buffers.getBuffer(pool.type);
        if (CardClock.fine()) Written.copied(pool.shares, buffer);
        float dx = (float) (baseX - camX), dy = (float) (baseY - camY), dz = (float) (baseZ - camZ);
        long to = buffer instanceof CubeVertices direct ? direct.honeydusk$reserve(pool.end) : 0L;
        if (to != 0L) {
            MemoryUtil.memCopy(pool.memory, to, (long) pool.end * BYTES);
            for (long at = to, end = to + (long) pool.end * BYTES; at < end; at += BYTES) {
                MemoryUtil.memPutFloat(at, MemoryUtil.memGetFloat(at) + dx);
                MemoryUtil.memPutFloat(at + 4L, MemoryUtil.memGetFloat(at + 4L) + dy);
                MemoryUtil.memPutFloat(at + 8L, MemoryUtil.memGetFloat(at + 8L) + dz);
            }
            return;
        }
        for (long at = pool.memory, end = at + (long) pool.end * BYTES; at < end; at += BYTES) {
            int color = MemoryUtil.memGetInt(at + 12L);
            int argb = color & 0xFF00FF00 | (color & 0xFF) << 16 | color >>> 16 & 0xFF;
            buffer.addVertex(MemoryUtil.memGetFloat(at) + dx, MemoryUtil.memGetFloat(at + 4L) + dy, MemoryUtil.memGetFloat(at + 8L) + dz, argb,
                    MemoryUtil.memGetFloat(at + 16L), MemoryUtil.memGetFloat(at + 20L), MemoryUtil.memGetInt(at + 24L), MemoryUtil.memGetInt(at + 28L),
                    MemoryUtil.memGetByte(at + 32L) / 127.0f, MemoryUtil.memGetByte(at + 33L) / 127.0f, MemoryUtil.memGetByte(at + 34L) / 127.0f);
        }
    }

    private static void clear() {
        for (var byType : POOLS.values()) for (Pool pool : byType.values()) pool.close();
        POOLS.clear();
        AtRest.forget();
        CREATURES.clear();
        BLOCKS.clear();
        AGAIN.clear();
        POSED.clear();
        ORDERS.clear();
        taking = null;
        drawable = false;
    }
}
