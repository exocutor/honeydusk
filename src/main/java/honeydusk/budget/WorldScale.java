package honeydusk.budget;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import honeydusk.HoneyduskOptions;
import honeydusk.IrisPacks;
import honeydusk.mixin.TargetAccess;
import honeydusk.photo.PhotoMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;

// draws the world on a smaller image and brings it up to the screen's before the hand and the interface
public final class WorldScale {
    public static final Identifier EFFECT = Identifier.fromNamespaceAndPath("honeydusk", "world_scale");
    private static final String WORLD = "honeydusk:world";
    private static final Identifier WORLD_TARGET = Identifier.parse(WORLD);
    private static final Set<Identifier> TARGETS = Set.of(PostChain.MAIN_TARGET_ID, WORLD_TARGET);

    private static RenderTarget small;
    private static boolean drawing;
    private static boolean entered = true;

    private WorldScale() {}

    public static String chain() {
        return "{\"targets\":{},\"passes\":[{\"vertex_shader\":\"" + honeydusk.visuals.PostShaders.QUAD + "\",\"fragment_shader\":\"honeydusk:post/upscale\",\"inputs\":["
                + "{\"sampler_name\":\"World\",\"target\":\"" + WORLD + "\",\"bilinear\":true}],\"output\":\"minecraft:main\"}]}";
    }

    // what part of the screen's width and height the world is drawn at
    static float share() {
        if (Meter.running()) return Meter.share();
        if (!HoneyduskOptions.worldScale() || PhotoMode.on()) return 1.0f;
        return HoneyduskOptions.keepFrames() ? Steady.world() : HoneyduskOptions.worldShare();
    }

    // the next frame is the first of a world
    public static void enter() { entered = true; }

    // the game's own effects over the finished picture read its depth at full size, so with one of them the world stays at full size as well.
    // a pack of iris holds on to the depth it finds, and it may look for it in the first frame of a world
    public static void begin(boolean effects) {
        float share = share();
        boolean first = entered;
        entered = false;
        if (share > 0.995f || effects || first || IrisPacks.drawing()) {
            if (small != null && !HoneyduskOptions.worldScale() && !Meter.running()) {
                small.destroyBuffers();
                small = null;
            }
            return;
        }
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        int width = Math.max(16, Math.round(main.width * share)), height = Math.max(16, Math.round(main.height * share));
        if (small == null) small = WorldImage.make(width, height);
        else if (small.width != width || small.height != height) small.resize(width, height);
        swap(main, small);
        WorldImage.clear(main);
        drawing = true;
    }

    public static void finish(GraphicsResourceAllocator pool) {
        if (!drawing) return;
        drawing = false;
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        swap(main, small);
        var chain = Minecraft.getInstance().getShaderManager().getPostChain(EFFECT, TARGETS);
        if (chain == null) return;
        var frame = new FrameGraphBuilder();
        var targets = new Targets();
        targets.held.put(PostChain.MAIN_TARGET_ID, frame.importExternal("main", main));
        targets.held.put(WORLD_TARGET, frame.importExternal("world", small));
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
