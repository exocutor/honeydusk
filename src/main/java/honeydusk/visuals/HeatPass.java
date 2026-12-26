package honeydusk.visuals;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import honeydusk.Clock;
import honeydusk.burden.Marks;
import honeydusk.packs.PackState;
import honeydusk.render.Draw;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.resources.Identifier;

// quiets the world and colours the places in it by what they take of the frame
public final class HeatPass {
    public static final Identifier EFFECT = Identifier.fromNamespaceAndPath("honeydusk", "heat");
    private static final String BLOCK = "HoneyduskHeat";
    private static final int SLOTS = 6 + 2 * Marks.MOST;
    // how far the view spreads as it comes in, in blocks
    private static final float FAR = 420.0f;
    // the room around a place, and under its feet so that the floor takes part
    private static final float ROOM = 0.13f, UNDER = 0.3f;

    static GpuBuffer buffer;
    private static ByteBuffer data;

    private HeatPass() {}

    public static String chain() {
        var json = new StringBuilder("{\"targets\":{\"").append(PostShaders.SCENE).append("\":{\"persistent\":true}},\"passes\":[");
        PostShaders.pass(json, "heat", PostShaders.MAIN, PostShaders.block(BLOCK, SLOTS), PostShaders.color("Scene", PostShaders.SCENE), PostShaders.depth("SceneDepth"));
        json.setLength(json.length() - 1);
        return json.append("]}").toString();
    }

    public static void run(RenderTarget target, GraphicsResourceAllocator allocator) {
        var game = Minecraft.getInstance();
        if (Marks.open <= 0.0f || game.level == null || PackState.drawing || !FrameCamera.read(game)) return;
        var chain = game.getShaderManager().getPostChain(EFFECT, LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) return;
        if (buffer == null) {
            data = ByteBuffer.allocateDirect(SLOTS * 16).order(ByteOrder.nativeOrder());
            buffer = Draw.buffer("Honeydusk heat", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SLOTS * 16);
        }
        var projection = FrameCamera.projection;
        var view = FrameCamera.view;
        var eye = FrameCamera.pos;
        double x = Math.floor(eye.x()), y = Math.floor(eye.y()), z = Math.floor(eye.z());
        int count = Math.min(Marks.MOST, Marks.ALL.size());
        data.clear();
        var block = Std140Builder.intoBuffer(data);
        block.putVec4(projection.m22(), projection.m32(), RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1.0f : 0.0f, projection.m32() > 0.0f ? 0.0f : 1.0f);
        float open = Marks.open;
        block.putVec4(projection.m00(), projection.m11(), open >= 1.0f ? 100000.0f : 1.0f + FAR * open * open * open, Math.clamp(open * 1.4f - 0.4f, 0.0f, 1.0f));
        block.putVec4(view.m00(), view.m10(), view.m20(), count);
        block.putVec4(view.m01(), view.m11(), view.m21(), (Clock.millis() % 1_000_000L) / 1000.0f);
        block.putVec4(view.m02(), view.m12(), view.m22(), 0.0f);
        block.putVec4((float) (eye.x() - x), (float) (eye.y() - y), (float) (eye.z() - z), 0.0f);
        for (int high = 0; high < 2; high++) {
            for (int each = 0; each < Marks.MOST; each++) {
                if (each >= count) {
                    block.putVec4(0.0f, 0.0f, 0.0f, 0.0f);
                    continue;
                }
                var mark = Marks.ALL.get(each);
                // a mark grows out of the middle of its place
                double grown = 1.0 - Math.pow(1.0 - mark.shown, 3.0), side = high == 0 ? -0.5 : 0.5;
                double wide = (mark.box[3] - mark.box[0] + 2.0 * ROOM) * grown, deep = (mark.box[5] - mark.box[2] + 2.0 * ROOM) * grown;
                block.putVec4((float) ((mark.box[0] + mark.box[3]) / 2.0 + wide * side - x), (float) (high == 0 ? mark.box[1] - UNDER - y : mark.box[4] + ROOM - y),
                        (float) ((mark.box[2] + mark.box[5]) / 2.0 + deep * side - z), high == 0 ? mark.heat : Math.min(1.0f, mark.shown * 2.0f));
            }
        }
        data.position(0).limit(SLOTS * 16);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
        PostShaders.share(chain, BLOCK, buffer);
        chain.process(target, allocator);
    }
}
