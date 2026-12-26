package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import java.util.Optional;
import net.minecraft.resources.Identifier;

// a pipeline like another one in all but a word its shaders know
public final class PipelineCopy {
    private PipelineCopy() {}

    // whether it draws the land
    public static boolean land(RenderPipeline pipeline) { return vertexShader(pipeline).getPath().equals("core/terrain"); }

    static Identifier vertexShader(RenderPipeline pipeline) { return pipeline.getShaders().get(ShaderType.VERTEX); }

    static boolean blends(RenderPipeline pipeline) { return pipeline.getColorTargetStates().stream().anyMatch(target -> target != null && target.blendFunction().isPresent()); }

    // whether it lays its colour over the others by how much of it is seen, writes how far off it is and leaves out what is hardly seen
    static boolean mixes(RenderPipeline pipeline) {
        return pipeline.getDepthStencilState() != null && pipeline.getDepthStencilState().writeDepth() && pipeline.getShaderDefines().values().containsKey("ALPHA_CUTOUT")
                && pipeline.getColorTargetStates().stream().allMatch(target -> target != null && target.blendFunction().filter(BlendFunction.TRANSLUCENT::equals).isPresent());
    }

    static RenderPipeline with(RenderPipeline from, String flag, String suffix) {
        var builder = like(from, flag, suffix);
        var formats = from.getVertexFormatBindings();
        for (int at = 0; at < formats.size(); at++) if (formats.get(at) != null) builder.withVertexBinding(at, formats.get(at));
        return builder.build();
    }

    // all of it but the form of its vertices
    static RenderPipeline.Builder like(RenderPipeline from, String flag, String suffix) {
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
        return builder;
    }

    static void defines(RenderPipeline.Builder builder, RenderPipeline from) {
        from.getShaderDefines().flags().forEach(builder::withShaderDefine);
        from.getShaderDefines().values().forEach((name, value) -> {
            if (value.indexOf('.') < 0) builder.withShaderDefine(name, Integer.parseInt(value));
            else builder.withShaderDefine(name, Float.parseFloat(value));
        });
    }
}
