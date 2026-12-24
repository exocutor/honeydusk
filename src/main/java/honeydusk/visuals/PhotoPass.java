package honeydusk.visuals;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import honeydusk.photo.PhotoMode;
import honeydusk.photo.PhotoTone;
import honeydusk.render.Draw;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;

// the lens and the darkroom of photo mode: a blur that keeps the focus sharp, then light, colour and grain over the whole picture
public final class PhotoPass {
    public static final Identifier EFFECT = Identifier.fromNamespaceAndPath("honeydusk", "photo");
    private static final String BLOCK = "HoneyduskPhoto";
    private static final int SLOTS = 6;

    private static final PhotoTone TONE = new PhotoTone();
    static GpuBuffer buffer;
    private static ByteBuffer data;

    private PhotoPass() {}

    public static String chain() {
        var json = new StringBuilder("{\"targets\":{\"pf\":{\"width\":1280,\"height\":720,\"persistent\":true},\"pb\":{\"width\":1280,\"height\":720,\"persistent\":true},\"")
                .append(PostShaders.SCENE).append("\":{\"persistent\":true}},\"passes\":[");
        PostShaders.pass(json, "photofocus", "pf", block(), PostShaders.color("Scene", PostShaders.MAIN), PostShaders.depth("SceneDepth"));
        PostShaders.pass(json, "photobokeh", "pb", block(), PostShaders.color("In", "pf"));
        PostShaders.pass(json, "photolook", PostShaders.MAIN, block(), PostShaders.color("Scene", PostShaders.SCENE), PostShaders.color("Soft", "pb"));
        json.setLength(json.length() - 1);
        return json.append("]}").toString();
    }

    private static String block() { return PostShaders.block(BLOCK, SLOTS); }

    private static PostChain chainNow() { return Minecraft.getInstance().getShaderManager().getPostChain(EFFECT, LevelTargetBundle.MAIN_TARGETS); }

    // made before the camera moves, so its making does not break the glide
    public static void ready() { chainNow(); }

    public static void run(RenderTarget target, GraphicsResourceAllocator allocator) {
        if (!PhotoMode.on()) return;
        var projection = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.projectionMatrix;
        if (projection == null || !TONE.gather(PhotoMode.share(), target.width / (float) target.height)) return;
        var chain = chainNow();
        if (chain == null) return;
        if (buffer == null) {
            data = ByteBuffer.allocateDirect(SLOTS * 16).order(ByteOrder.nativeOrder());
            buffer = Draw.buffer("Honeydusk photo", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SLOTS * 16);
        }
        data.clear();
        var block = Std140Builder.intoBuffer(data);
        block.putVec4(projection.m22(), projection.m32(), RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1.0f : 0.0f, projection.m32() > 0.0f ? 0.0f : 1.0f);
        for (int slot = 0; slot < SLOTS - 1; slot++) block.putVec4(TONE.values[slot * 4], TONE.values[slot * 4 + 1], TONE.values[slot * 4 + 2], TONE.values[slot * 4 + 3]);
        data.position(0).limit(SLOTS * 16);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
        PostShaders.share(chain, BLOCK, buffer);
        chain.process(target, allocator);
    }
}
