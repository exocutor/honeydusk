package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import java.util.Optional;

// a pipeline like another one in all but a word its shaders know
public final class PipelineCopy {
    private PipelineCopy() {}

    // whether it draws the land
    public static boolean land(RenderPipeline pipeline) { return pipeline.getShaders().get(ShaderType.VERTEX).getPath().equals("core/terrain"); }

    static RenderPipeline with(RenderPipeline from, String flag, String suffix) {
        var builder = RenderPipeline.builder().withLocation(from.getLocation().withSuffix(suffix)).withPolygonMode(from.getPolygonMode()).withCull(from.isCull())
                .withPrimitiveTopology(from.getPrimitiveTopology()).withDepthStencilState(Optional.ofNullable(from.getDepthStencilState()))
                .withVertexShader(from.getShaders().get(ShaderType.VERTEX)).withFragmentShader(from.getShaders().get(ShaderType.FRAGMENT)).withPushConstantSize(from.pushConstantSize());
        defines(builder, from);
        builder.withShaderDefine(flag);
        from.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        var targets = from.getColorTargetStates();
        for (int at = 0; at < targets.size(); at++) {
            if (targets.get(at) == null) builder.withUnusedColorTargetState(at);
            else builder.withColorTargetState(at, targets.get(at));
        }
        var formats = from.getVertexFormatBindings();
        for (int at = 0; at < formats.size(); at++) if (formats.get(at) != null) builder.withVertexBinding(at, formats.get(at));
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
