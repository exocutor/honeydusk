package honeydusk.budget;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import honeydusk.HoneyduskOptions;
import honeydusk.IrisPacks;
import honeydusk.mixin.TargetAccess;
import honeydusk.photo.PhotoMode;
import honeydusk.visuals.PostShaders;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

// draws the world on a smaller image, a little shifted every frame, and gathers its detail over the frames at the screen's size before the hand and the interface
public final class WorldScale {
    public static final Identifier EFFECT = own("world_scale");
    public static final int EXTRA_BYTES = 16;
    // this frame's small picture and the last one's, the way between them, and what was gathered up to the last frame and with this one
    private static final Identifier WORLD = own("world"), BEFORE = own("before"), WAY = own("way"), PAST = own("past"), GATHERED = own("gathered");
    private static final Set<Identifier> TARGETS = Set.of(PostChain.MAIN_TARGET_ID, WORLD, BEFORE, WAY, PAST, GATHERED);

    private static final RenderTarget[] small = new RenderTarget[2], gathered = new RenderTarget[2];
    private static RenderTarget way;
    private static int turn;
    private static boolean planned, drawing, drawn;
    private static float share = 1.0f;
    private static boolean entered = true, shaded;

    private WorldScale() {}

    private static Identifier own(String name) { return Identifier.fromNamespaceAndPath("honeydusk", name); }

    public static String chain() {
        var json = new StringBuilder("{\"targets\":{},\"passes\":[");
        String past = PostShaders.block(WorldPast.BLOCK, WorldPast.SLOTS);
        PostShaders.pass(json, "way", WAY.toString(), past, input("World", WORLD, false), input("WorldDepth", WORLD, true), input("Before", BEFORE, false), input("BeforeDepth", BEFORE, true));
        PostShaders.pass(json, "gather", GATHERED.toString(), past, input("World", WORLD, false), input("Way", WAY, false), input("Past", PAST, false));
        PostShaders.pass(json, "show", PostChain.MAIN_TARGET_ID.toString(), past, input("Past", GATHERED, false));
        json.setLength(json.length() - 1);
        return json.append("]}").toString();
    }

    private static String input(String sampler, Identifier target, boolean depth) {
        return "{\"sampler_name\":\"" + sampler + "\",\"target\":\"" + target + "\"," + (depth ? "\"use_depth_buffer\":true}" : "\"bilinear\":true}");
    }

    // whether a pass of this shader writes numbers finer than a colour's
    public static boolean fine(Identifier output) { return output.equals(WAY) || output.equals(GATHERED); }

    public static boolean shared(GpuBuffer buffer) { return buffer == WorldPast.buffer; }

    // what part of the screen's width and height the world is drawn at
    static float share() {
        if (Meter.running()) return Meter.share();
        if (!HoneyduskOptions.worldScale() || PhotoMode.on()) return 1.0f;
        return HoneyduskOptions.keepFrames() ? Steady.world() : HoneyduskOptions.worldShare();
    }

    // the next frame is the first of a world
    public static void enter() { entered = true; }

    // the shared values of the frame are written before the world is drawn, so its size is settled first.
    // a shader pack may look for the depth in the first frame of a world and holds on to it
    public static void plan() {
        share = share();
        planned = share < 0.995f && !entered && !shaded && Minecraft.getInstance().level != null && HoneyduskOptions.heldBy("world-scale") == null && !IrisPacks.drawing();
        entered = false;
    }

    // whether the world is drawn small and gathered in this frame
    public static boolean gathering() { return planned; }

    // how much coarser the land's pictures would be read than at full size, and whether the land marks what stays in place
    public static void write(Std140Builder block) { block.putVec4(planned ? share : 1.0f, planned ? 1.0f : 0.0f, 0.0f, 0.0f); }

    // the game's own effects over the finished picture read its depth at full size, so with one of them the world stays at full size as well
    public static void begin(boolean effects) {
        shaded = effects;
        if (!planned || effects) {
            drawn = false;
            if (!HoneyduskOptions.worldScale() && !Meter.running()) free();
            return;
        }
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        turn ^= 1;
        int width = Math.max(16, Math.round(main.width * share)), height = Math.max(16, Math.round(main.height * share));
        small[turn] = fit(small[turn], width, height, false);
        swap(main, small[turn]);
        WorldImage.clear(main);
        drawing = true;
    }

    private static RenderTarget fit(RenderTarget target, int width, int height, boolean fine) {
        if (target != null && target.width == width && target.height == height) return target;
        if (target != null) target.destroyBuffers();
        return fine ? WorldImage.fine(width, height) : WorldImage.make(width, height);
    }

    private static void free() {
        if (way == null) return;
        for (var target : new RenderTarget[] {small[0], small[1], gathered[0], gathered[1], way}) if (target != null) target.destroyBuffers();
        small[0] = small[1] = gathered[0] = gathered[1] = way = null;
    }

    // the matrix the land and all in it is drawn with, everything else reckons with the camera's own
    public static Matrix4f projection(Matrix4f projection) {
        if (!drawing) return projection;
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        return WorldPast.shifted(projection, main.width, main.height, share);
    }

    // a frame that broke off before its end gives the screen its own image back
    public static void settle() {
        if (!drawing) return;
        drawing = drawn = false;
        swap(Minecraft.getInstance().gameRenderer.mainRenderTarget(), small[turn]);
    }

    public static void finish(GraphicsResourceAllocator pool) {
        if (!drawing) return;
        drawing = false;
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        swap(main, small[turn]);
        var chain = Minecraft.getInstance().getShaderManager().getPostChain(EFFECT, TARGETS);
        if (chain == null) return;
        var past = gathered[turn ^ 1];
        if (!drawn || past == null || past.width != main.width || past.height != main.height || small[turn ^ 1] == null) WorldPast.forget();
        drawn = true;
        small[turn ^ 1] = small[turn ^ 1] == null ? WorldImage.make(small[turn].width, small[turn].height) : small[turn ^ 1];
        way = fit(way, small[turn].width, small[turn].height, true);
        for (int each = 0; each < 2; each++) gathered[each] = fit(gathered[each], main.width, main.height, true);
        WorldPast.write(main, small[turn]);
        PostShaders.share(chain, WorldPast.BLOCK, WorldPast.buffer);
        var frame = new FrameGraphBuilder();
        var targets = new Targets();
        targets.held.put(PostChain.MAIN_TARGET_ID, frame.importExternal("main", main));
        targets.held.put(WORLD, frame.importExternal("world", small[turn]));
        targets.held.put(BEFORE, frame.importExternal("before", small[turn ^ 1]));
        targets.held.put(WAY, frame.importExternal("way", way));
        targets.held.put(PAST, frame.importExternal("past", gathered[turn ^ 1]));
        targets.held.put(GATHERED, frame.importExternal("gathered", gathered[turn]));
        chain.addToFrame(frame, main.width, main.height, targets);
        frame.execute(pool);
    }

    // the two images change places within the targets, so whatever asks for the main one draws into the other
    private static void swap(RenderTarget one, RenderTarget other) {
        int width = one.width, height = one.height;
        one.width = other.width;
        one.height = other.height;
        other.width = width;
        other.height = height;
        var first = (TargetAccess) one;
        var second = (TargetAccess) other;
        var color = one.getColorTexture();
        var colorView = one.getColorTextureView();
        var depth = one.getDepthTexture();
        var depthView = one.getDepthTextureView();
        first.honeydusk$color(other.getColorTexture());
        first.honeydusk$colorView(other.getColorTextureView());
        first.honeydusk$depth(other.getDepthTexture());
        first.honeydusk$depthView(other.getDepthTextureView());
        second.honeydusk$color(color);
        second.honeydusk$colorView(colorView);
        second.honeydusk$depth(depth);
        second.honeydusk$depthView(depthView);
    }

    private static final class Targets implements PostChain.TargetBundle {
        final Map<Identifier, ResourceHandle<RenderTarget>> held = new HashMap<>();

        @Override public void replace(Identifier id, ResourceHandle<RenderTarget> handle) { held.put(id, handle); }

        @Override public ResourceHandle<RenderTarget> get(Identifier id) { return held.get(id); }
    }
}
