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
                .withVertexFormat(from.getVertexFormat(), from.getVertexFormatMode()).withDepthStencilState(Optional.ofNullable(from.getDepthStencilState()))
                .withColorTargetState(from.getColorTargetState()).withVertexShader(from.getVertexShader()).withFragmentShader(from.getFragmentShader());
        from.getShaderDefines().flags().forEach(builder::withShaderDefine);
        from.getShaderDefines().values().forEach((name, value) -> {
            if (value.indexOf('.') < 0) builder.withShaderDefine(name, Integer.parseInt(value));
            else builder.withShaderDefine(name, Float.parseFloat(value));
        });
        builder.withShaderDefine(flag);
        // far land is past the maps of the shadows
        from.getSamplers().stream().filter(name -> !name.startsWith("Honeydusk")).forEach(builder::withSampler);
        from.getUniforms().forEach(uniform -> {
            if (uniform.textureFormat() == null) builder.withUniform(uniform.name(), uniform.type());
            else builder.withUniform(uniform.name(), uniform.type(), uniform.textureFormat());
        });
        return builder.build();
    }
}
