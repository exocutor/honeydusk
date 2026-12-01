package honeydusk.render;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;

public record BlockVertices(int stride, int position, int color, int light) {
    public static BlockVertices of(VertexFormat format) {
        int position = offset(format, "Position", GpuFormat.RGB32_FLOAT);
        if (position < 0) return null;
        return new BlockVertices(format.getVertexSize(), position, offset(format, "Color", GpuFormat.RGBA8_UNORM),
                offset(format, "UV2", GpuFormat.RG16_SINT));
    }

    private static int offset(VertexFormat format, String name, GpuFormat form) {
        if (!format.contains(name)) return -1;
        var element = format.getElement(name);
        return element.format() == form ? element.offset() : -1;
    }
}