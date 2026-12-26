package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;

// readies the pass of the solid things for a herd
final class HerdPass {
    private HerdPass() {}

    static RenderPipeline pipeline(PreparedRenderType prepared) { return prepared.pipelineProvider().apply(null); }

    // null where the pipeline cannot be built
    static RenderPass open(RenderPass pass, PreparedRenderType prepared, RenderPipeline pipeline) {
        var compiled = RenderSystem.getCompiledPipelineNullable(pipeline, pass.activeSubpass());
        if (compiled == null) return null;
        pass.setPipeline(compiled);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", prepared.dynamicTransforms());
        for (var texture : prepared.textures()) pass.setUniform(texture.name(), texture.textureView(), texture.sampler());
        return pass;
    }

    static void close(RenderPass pass) {}
}
