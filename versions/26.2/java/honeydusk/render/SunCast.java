package honeydusk.render;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.joml.Matrix4f;

// draws the land as the light sees it into a map of depths, with the game's own buffers and the land's own shader
public final class SunCast {
    private static final BindGroupLayout SEAT = BindGroupLayout.builder().withSampler(SunMap.SAMPLER).withSampler(SunMap.BODY_SAMPLER).build();
    private static RenderPipeline solid, cutout, body;
    private static GpuBufferSlice plain;

    private SunCast() {}

    // gives a pipeline of the land a place for the map
    public static void seat(RenderPipeline.Builder builder) { builder.withBindGroupLayout(SEAT); }

    public static void draw(LevelRenderer renderer, SectionRenderDispatcher dispatcher, int slot, int size, Matrix4f light, boolean first) {
        if (dispatcher == null) return;
        if (solid == null) {
            solid = build(false);
            cutout = build(true);
        }
        var target = SunMap.target(slot, size);
        var projection = plain();
        var land = DrawGroups.casters(dispatcher, light, Minecraft.getInstance().getTextureManager());
        try (var pass = open(target, size, first)) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("Projection", projection);
            DrawGroups.draw(land, pass, ChunkSectionLayer.SOLID, solid);
            DrawGroups.draw(land, pass, ChunkSectionLayer.CUTOUT, cutout);
        }
    }

    private static RenderPipeline build(boolean cutout) {
        var builder = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.FOG).withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.CHUNK_SECTION)
                .withVertexBinding(0, DefaultVertexFormat.BLOCK).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT).withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE)).withCull(false)
                .withVertexShader("core/terrain").withFragmentShader("core/terrain").withShaderDefine("HONEYDUSK_SUN_MAP")
                .withLocation("pipeline/honeydusk_sun_map" + (cutout ? "_cutout" : ""));
        if (cutout) builder.withShaderDefine("ALPHA_CUTOUT", 0.5f);
        return builder.build();
    }

    // draws what moves, given as the corners of its sides, into its own map
    public static void bodies(Matrix4f light, ByteBuffer corners, int size) {
        if (body == null) body = bodyPipeline();
        int side = 4 * DefaultVertexFormat.POSITION.getVertexSize(), quads = corners == null ? 0 : corners.remaining() / side;
        var buffer = quads == 0 ? null : SunMap.corners(corners);
        var transform = Draw.transform(light, 1.0f, 1.0f, 1.0f, 1.0f);
        var projection = plain();
        try (var pass = open(SunMap.target(SunMap.BODIES, size), size, true)) {
            if (quads == 0) return;
            Draw.begin(pass, body, transform);
            pass.setUniform("Projection", projection);
            Draw.quads(pass, buffer, side / 4, quads);
        }
    }

    private static GpuBufferSlice plain() {
        if (plain == null) plain = new ProjectionMatrixBuffer("Honeydusk sun map").getBuffer(new Matrix4f());
        return plain;
    }

    private static RenderPass open(GpuTextureView target, int size, boolean clear) {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(RenderPassDescriptor.create(() -> "Honeydusk sun map")
                .withColorAttachment(SunColour.of(size), Optional.empty()).withDepthAttachment(target, clear ? OptionalDouble.of(0.0) : OptionalDouble.empty()).withRenderArea(new RenderPass.RenderArea(0, 0, size, size)));
    }

    private static RenderPipeline bodyPipeline() {
        return RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.FOG)
                .withVertexBinding(0, DefaultVertexFormat.POSITION).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT).withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE)).withCull(false).withVertexShader("core/position").withFragmentShader("core/position")
                .withLocation("pipeline/honeydusk_body_map").build();
    }
}
