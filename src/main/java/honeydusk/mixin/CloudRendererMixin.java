package honeydusk.mixin;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.HoneyduskOptions;
import honeydusk.visuals.Atmosphere;
import honeydusk.shader.CloudShader;
import honeydusk.visuals.CloudLayers;

@Mixin(CloudRenderer.class)
abstract class CloudRendererMixin implements CloudLayers.Layer {
    private static final String PREPARE = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V";
    private static final String APPLY = "apply(Ljava/util/Optional;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V";
    private static final String PUT = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(FFF)Lcom/mojang/blaze3d/buffers/Std140Builder;";
    // the game's own cell width in blocks, and how far north of the camera it reads the cloud map
    private static final float CELL = 12.0f;
    private static final double NORTH = 3.96;
    // the game's own drift each tick, in blocks
    private static final float SPEED = 0.03f;
    // how far out the stroke shows, in blocks
    private static final float STROKE_REACH = 640.0f;

    // the layer this renderer draws, none on the renderer of the main clouds
    @Unique private CloudLayers.Spec honeydusk$spec;
    // on the renderer of the main clouds: the renderers of the layers above, the highest first
    @Unique private CloudRenderer[] honeydusk$upper;
    @Unique private Optional<?> honeydusk$map;
    // whether the layers above were made ready for this frame
    @Unique private boolean honeydusk$layered;
    @Unique private int honeydusk$color;
    @Unique private float honeydusk$atX, honeydusk$atY, honeydusk$atZ, honeydusk$sizeX = CELL, honeydusk$sizeY = 4.0f, honeydusk$sizeZ = CELL;
    @Unique private GpuBuffer honeydusk$strokeInfo;
    @Unique private boolean honeydusk$strokeReady, honeydusk$stroke;
    @Unique private int honeydusk$cells = 1;

    @Shadow private int quadCount;

    @Shadow protected abstract void render(RenderPass pass, RenderPipeline pipeline);

    @Shadow public abstract void prepare(int color, CloudStatus status, float height, int range, Vec3 camera, long ticks, float partialTick);

    @Shadow public abstract void render(CloudStatus status, RenderPass pass);

    @Shadow public abstract void renderOit(CloudStatus status, OitStage stage, GpuTextureView depth, OitRenderPassProvider.Parameters parameters);

    @Shadow protected abstract void apply(Optional map, ResourceManager resources, ProfilerFiller profiler);

    @Shadow public abstract void endFrame();

    @Shadow public abstract void close();

    @Override
    public void honeydusk$spec(CloudLayers.Spec spec) { honeydusk$spec = spec; }

    @Override
    public void honeydusk$map(Optional<?> map, ResourceManager resources, ProfilerFiller profiler) { apply(map, resources, profiler); }

    @Inject(method = APPLY, at = @At("TAIL"))
    private void honeydusk$share(Optional map, ResourceManager resources, ProfilerFiller profiler, CallbackInfo info) {
        honeydusk$map = map;
        if (honeydusk$upper != null) for (var layer : honeydusk$upper) ((CloudLayers.Layer) layer).honeydusk$map(map, resources, profiler);
    }

    @ModifyVariable(method = PREPARE, at = @At("HEAD"), argsOnly = true)
    private Vec3 honeydusk$layers(Vec3 camera, int color, CloudStatus status, float height, int range, Vec3 sameCamera, long ticks, float partialTick) {
        if (honeydusk$spec != null) return camera;
        honeydusk$layered = CloudLayers.on();
        honeydusk.visuals.CloudShadows.note(camera.x + (ticks % 1228800L + (double) partialTick) * SPEED + (honeydusk$layered ? CloudLayers.ahead(ticks + (double) partialTick, SPEED) : 0.0), camera.z + NORTH, height);
        if (!honeydusk$layered) return camera;
        if (honeydusk$upper == null || honeydusk$upper.length != CloudLayers.upper().length) {
            if (honeydusk$upper != null) for (var layer : honeydusk$upper) layer.close();
            honeydusk$upper = new CloudRenderer[CloudLayers.upper().length];
            for (int index = 0; index < honeydusk$upper.length; index++) {
                var layer = new CloudRenderer();
                ((CloudLayers.Layer) layer).honeydusk$spec(CloudLayers.upper()[index]);
                if (honeydusk$map != null) {
                    ((CloudLayers.Layer) layer).honeydusk$map(honeydusk$map, Minecraft.getInstance().getResourceManager(), Profiler.get());
                }
                honeydusk$upper[index] = layer;
            }
        }
        double time = CloudLayers.time(ticks + (double) partialTick);
        for (int index = 0; index < honeydusk$upper.length; index++) {
            var spec = CloudLayers.upper()[index];
            double x = ((camera.x + time * spec.speed()) / spec.cell() + spec.shiftX()) * CELL;
            double z = ((camera.z + time * spec.drift()) / spec.cell() + 0.33 + spec.shiftZ()) * CELL - NORTH;
            honeydusk$upper[index].prepare(color, CloudStatus.FAST, height + spec.lift(),
                    Mth.clamp(Math.round(range * CELL / spec.cell()), 1, Mth.ceil(CloudShader.REACH / 16.0f * CELL / spec.cell())),
                    new Vec3(x, camera.y, z), 0L, 0.0f);
        }
        return new Vec3(camera.x + CloudLayers.ahead(ticks + (double) partialTick, SPEED), camera.y, camera.z);
    }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;vector4fFromARGB32(I)Lorg/joml/Vector4f;"))
    private int honeydusk$color(int color) {
        honeydusk$color = CloudLayers.on() ? Atmosphere.cloudColor(color, honeydusk$spec == null ? 1.0f : honeydusk$spec.alpha()) : color;
        return honeydusk$color;
    }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = PUT, ordinal = 0), index = 0)
    private float honeydusk$offsetX(float offset) { return honeydusk$atX = honeydusk$spec == null ? offset : offset * honeydusk$spec.cell() / CELL; }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = PUT, ordinal = 0), index = 1)
    private float honeydusk$offsetY(float offset) { return honeydusk$atY = offset; }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = PUT, ordinal = 0), index = 2)
    private float honeydusk$offsetZ(float offset) { return honeydusk$atZ = honeydusk$spec == null ? offset : offset * honeydusk$spec.cell() / CELL; }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = PUT, ordinal = 1), index = 0)
    private float honeydusk$cellX(float size) { return honeydusk$sizeX = honeydusk$spec == null ? size : honeydusk$spec.cell(); }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = PUT, ordinal = 1), index = 1)
    private float honeydusk$cellY(float size) { return honeydusk$sizeY = honeydusk$spec == null ? size : honeydusk$spec.depth(); }

    @ModifyArg(method = PREPARE, at = @At(value = "INVOKE", target = PUT, ordinal = 1), index = 2)
    private float honeydusk$cellZ(float size) { return honeydusk$sizeZ = honeydusk$spec == null ? size : -honeydusk$spec.cell(); }

    @Inject(method = PREPARE, at = @At("TAIL"))
    private void honeydusk$prepareStroke(int color, CloudStatus status, float height, int range, Vec3 camera, long ticks, float partialTick,
                                         CallbackInfo info) {
        honeydusk$strokeReady = false;
        honeydusk$cells = Math.max(1, Mth.ceil(range * 16 / CELL));
        if (!HoneyduskOptions.cloudStroke() || status != CloudStatus.FANCY || quadCount == 0) return;
        if (honeydusk$strokeInfo == null) {
            honeydusk$strokeInfo = RenderSystem.getDevice().createBuffer(() -> "Honeydusk cloud stroke", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 48L);
        }
        var data = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder());
        Std140Builder.intoBuffer(data).putVec4(ARGB.vector4fFromARGB32(Atmosphere.cloudStroke(honeydusk$color)))
                .putVec3(honeydusk$atX, honeydusk$atY, honeydusk$atZ).putVec3(honeydusk$sizeX, -honeydusk$sizeY, honeydusk$sizeZ);
        data.position(0).limit(48);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(honeydusk$strokeInfo.slice(), data);
        honeydusk$strokeReady = true;
    }

    @ModifyArg(method = "render(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V",
            at = @At(value = "INVOKE", ordinal = 0, target = "Lcom/mojang/renderpearl/api/commands/RenderPass;"
                    + "setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V"), index = 1)
    private GpuBuffer honeydusk$strokeValues(GpuBuffer info) { return honeydusk$stroke ? honeydusk$strokeInfo : info; }

    @ModifyArg(method = "render(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"), index = 0)
    private int honeydusk$strokeReach(int indices) {
        if (!honeydusk$stroke) return indices;
        float near = (STROKE_REACH / CELL + 3.0f) / honeydusk$cells;
        return near >= 1.0f ? indices : Math.max(6, (int) (indices / 6 * Math.min(1.0f, near * near * 1.15f)) * 6);
    }

    @Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("HEAD"))
    private void honeydusk$renderUpper(CloudStatus status, RenderPass pass, CallbackInfo info) {
        if (honeydusk$spec == null && honeydusk$layered && honeydusk$upper != null) for (var layer : honeydusk$upper) layer.render(CloudStatus.FAST, pass);
        if (honeydusk$strokeReady && status == CloudStatus.FANCY && quadCount > 0) {
            // the stroke goes in with its layer: a line along the layer's silhouette
            honeydusk$stroke = true;
            RenderSystem.bindDefaultUniforms(pass);
            render(pass, RenderPipelines.CLOUDS);
            honeydusk$stroke = false;
        }
    }

    @Inject(method = "renderOit", at = @At("HEAD"))
    private void honeydusk$renderUpperOit(CloudStatus status, OitStage stage, GpuTextureView depth, OitRenderPassProvider.Parameters parameters,
                                        CallbackInfo info) {
        if (honeydusk$spec == null && honeydusk$layered && honeydusk$upper != null) {
            for (var layer : honeydusk$upper) layer.renderOit(CloudStatus.FAST, stage, depth, parameters);
        }
    }

    @Inject(method = "endFrame", at = @At("HEAD"))
    private void honeydusk$endUpper(CallbackInfo info) {
        if (honeydusk$upper != null) for (var layer : honeydusk$upper) layer.endFrame();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void honeydusk$closeUpper(CallbackInfo info) {
        if (honeydusk$upper != null) for (var layer : honeydusk$upper) layer.close();
        if (honeydusk$strokeInfo != null) {
            honeydusk$strokeInfo.close();
            honeydusk$strokeInfo = null;
            honeydusk$strokeReady = false;
        }
    }
}
