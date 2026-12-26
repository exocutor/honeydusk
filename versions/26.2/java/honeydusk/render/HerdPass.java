package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;

// opens a pass for a herd on the target its kind of thing is drawn to
final class HerdPass {
    private HerdPass() {}

    static RenderPipeline pipeline(PreparedRenderType prepared) { return prepared.pipeline(); }

    // null where the pipeline cannot be built
    static RenderPass open(RenderPass none, PreparedRenderType prepared, RenderPipeline pipeline) {
        if (!RenderSystem.getDevice().precompilePipeline(pipeline).isValid()) return null;
        var target = prepared.outputTarget().getRenderTarget();
        var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = !target.useDepth ? null : RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
        var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Honeydusk herd", color, Optional.empty(), depth, OptionalDouble.empty());
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", prepared.dynamicTransforms());
        for (var texture : prepared.textures()) pass.bindTexture(texture.name(), texture.textureView(), texture.sampler());
        return pass;
    }

    static void close(RenderPass pass) { pass.close(); }
}
