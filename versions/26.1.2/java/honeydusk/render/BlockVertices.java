package honeydusk.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

public record BlockVertices(int stride, int position, int color, int light) {
    public static BlockVertices of(VertexFormat format) {
        int position = offset(format, VertexFormatElement.POSITION, VertexFormatElement.Type.FLOAT, 3);
        if (position < 0) return null;
        return new BlockVertices(format.getVertexSize(), position,
                offset(format, VertexFormatElement.COLOR, VertexFormatElement.Type.UBYTE, 4),
                offset(format, VertexFormatElement.UV2, VertexFormatElement.Type.SHORT, 2));
    }

    private static int offset(VertexFormat format, VertexFormatElement element, VertexFormatElement.Type type, int count) {
        return format.contains(element) && element.type() == type && element.count() == count ? format.getOffset(element) : -1;
    }
}