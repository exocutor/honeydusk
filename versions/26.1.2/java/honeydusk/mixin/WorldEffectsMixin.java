package honeydusk.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.light.LightVolume;
import honeydusk.visuals.Decals;
import honeydusk.budget.Timing;
import honeydusk.budget.WorldScale;
import honeydusk.burden.Ledger;
import honeydusk.burden.Marks;
import honeydusk.visuals.HeatPass;
import honeydusk.visuals.PhotoPass;
import honeydusk.visuals.PostShaders;

@Mixin(LevelRenderer.class)
abstract class WorldEffectsMixin {
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void honeydusk$sprites(GraphicsResourceAllocator allocator, DeltaTracker delta, boolean outline, CameraRenderState camera, Matrix4fc modelView,
                                   GpuBufferSlice fog, Vector4f fogColor, boolean sky, ChunkSectionsToRender sections, CallbackInfo info) {
        Ledger.effects();
        Decals.prepare();
        var target = Minecraft.getInstance().getMainRenderTarget();
        var transforms = RenderSystem.getModelViewStack();
        transforms.pushMatrix();
        transforms.mul(modelView);
        RenderSystem.setShaderFog(fog);
        Decals.place();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Honeydusk sprites", target.getColorTextureView(),
                OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            Decals.render(pass);
        }
        transforms.popMatrix();
        Timing.gauge(allocator);
        honeydusk$visuals(target, allocator);
        PhotoPass.run(target, allocator);
        if (Marks.visible()) {
            Ledger.own();
            HeatPass.run(target, allocator);
            Ledger.effects();
        }
        WorldScale.finish(allocator);
        Ledger.effectsDone();
    }

    @Unique
    private static void honeydusk$visuals(RenderTarget target, GraphicsResourceAllocator allocator) {
        if (!PostShaders.wanted()) return;
        PostShaders.prepare();
        var chain = Minecraft.getInstance().getShaderManager().getPostChain(PostShaders.effect(), LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) return;
        PostShaders.feed(chain);
        Timing.process(chain, target, allocator);
    }
}