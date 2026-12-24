package honeydusk.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.FontDescription;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

// text on signs, taken down with the board it stands on
public final class PosedText {
    private static final Matrix4f POSE = new Matrix4f();

    private PosedText() {}

    // letters that change by themselves, pictures among them, an edge or a ground of their own are left to the game
    public static boolean plain(TextFeatureRenderer.Submit submit) {
        var text = written(submit);
        return text != null && text.outlineColor() == 0 && text.backgroundColor() == 0 && submit.displayMode() == Font.DisplayMode.POLYGON_OFFSET
                && submit.pose() instanceof Matrix4f && text.string().accept((at, style, letter) -> !style.isObfuscated() && style.getFont() instanceof FontDescription.Resource);
    }

    private static TextFeatureRenderer.Content.Text written(TextFeatureRenderer.Submit submit) { return submit.content() instanceof TextFeatureRenderer.Content.Text text ? text : null; }

    public static void take(Font font, TextFeatureRenderer.Submit submit, EntityPace.Share share, Function<RenderType, VertexConsumer> game) {
        var text = written(submit);
        var letters = new Letters(submit, share, game);
        POSE.set(submit.pose());
        font.prepareText(text.string(), text.x(), text.y(), text.color(), text.dropShadow(), false, 0).visit(letters);
        letters.close();
    }

    private static final class Letters implements Font.GlyphVisitor {
        private final TextFeatureRenderer.Submit submit;
        private final EntityPace.Share share;
        private final Function<RenderType, VertexConsumer> game;
        private RenderType run;
        private PoseSink sink;

        Letters(TextFeatureRenderer.Submit submit, EntityPace.Share share, Function<RenderType, VertexConsumer> game) {
            this.submit = submit;
            this.share = share;
            this.game = game;
        }

        @Override
        public void acceptRenderable(TextRenderable letter) {
            RenderType type = letter.renderType(submit.displayMode());
            // letters of another mod's making may have vertices of another kind
            if (!known(type)) {
                close();
                letter.render(POSE, game.apply(type), submit.lightCoords(), false);
                EntityPace.unfit(share);
                return;
            }
            if (type != run) {
                close();
                run = type;
                sink = EntityPace.sink();
            }
            letter.render(POSE, sink, submit.lightCoords(), false);
        }

        void close() {
            if (run != null) EntityPace.put(share, run, sink);
            run = null;
        }
    }

    private static boolean known(RenderType type) {
        var format = type.format();
        return (format == DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP || format == DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR) && type.primitiveTopology() == PrimitiveTopology.QUADS;
    }

    static boolean same(long from, long at, VertexFormat format) {
        boolean colorFirst = format == DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP;
        return MemoryUtil.memGetInt(at + (colorFirst ? 12L : 24L)) == MemoryUtil.memGetInt(from + 12L) && MemoryUtil.memGetLong(at + (colorFirst ? 16L : 12L)) == MemoryUtil.memGetLong(from + 16L)
                && MemoryUtil.memGetInt(at + (colorFirst ? 24L : 20L)) == MemoryUtil.memGetInt(from + 28L);
    }

    // from the way a pose is taken down into the order the text's format has
    static void write(long from, long at, int vertices, VertexFormat format, float dx, float dy, float dz) {
        boolean colorFirst = format == DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP;
        for (int vertex = 0; vertex < vertices; vertex++, from += CubeVertices.VERTEX_BYTES, at += format.getVertexSize()) {
            MemoryUtil.memPutFloat(at, MemoryUtil.memGetFloat(from) + dx);
            MemoryUtil.memPutFloat(at + 4L, MemoryUtil.memGetFloat(from + 4L) + dy);
            MemoryUtil.memPutFloat(at + 8L, MemoryUtil.memGetFloat(from + 8L) + dz);
            MemoryUtil.memPutInt(at + (colorFirst ? 12L : 24L), MemoryUtil.memGetInt(from + 12L));
            MemoryUtil.memPutLong(at + (colorFirst ? 16L : 12L), MemoryUtil.memGetLong(from + 16L));
            MemoryUtil.memPutInt(at + (colorFirst ? 24L : 20L), MemoryUtil.memGetInt(from + 28L));
        }
    }
}
