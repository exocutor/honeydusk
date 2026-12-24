package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.Optional;

// a pipeline like another one in all but a word its shaders know
public final class PipelineCopy {
    private PipelineCopy() {}

    // whether it draws the land
    public static boolean land(RenderPipeline pipeline) { return pipeline.getVertexShader().getPath().equals("core/terrain"); }

    static RenderPipeline with(RenderPipeline from, String flag, String suffix) {
        var builder = RenderPipeline.builder().withLocation(from.getLocation().withSuffix(suffix)).withPolygonMode(from.getPolygonMode()).withCull(from.isCull())
                .withPrimitiveTopology(from.getPrimitiveTopology()).withDepthStencilState(Optional.ofNullable(from.getDepthStencilState()))
                .withVertexShader(from.getVertexShader()).withFragmentShader(from.getFragmentShader());
        defines(builder, from);
        builder.withShaderDefine(flag);
        from.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        var targets = from.getColorTargetStates();
        for (int at = 0; at < targets.length; at++) {
            if (targets[at] == null) builder.withUnusedColorTargetState(at);
            else builder.withColorTargetState(at, targets[at]);
        }
        var formats = from.getVertexFormatBindings();
        for (int at = 0; at < formats.length; at++) if (formats[at] != null) builder.withVertexBinding(at, formats[at]);
        return builder.build();
    }

    static void defines(RenderPipeline.Builder builder, RenderPipeline from) {
        from.getShaderDefines().flags().forEach(builder::withShaderDefine);
        from.getShaderDefines().values().forEach((name, value) -> {
            if (value.indexOf('.') < 0) builder.withShaderDefine(name, Integer.parseInt(value));
            else builder.withShaderDefine(name, Float.parseFloat(value));
        });
    }
}
