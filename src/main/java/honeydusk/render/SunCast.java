package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4f;

// draws the land as the light sees it into a map of depths, with the game's own buffers and the land's own shader
public final class SunCast {
    private static final BindGroupLayout SEAT = BindGroupLayout.builder().withUniform(SunMap.SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform(SunMap.BODY_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final ChunkSectionLayer[] LAYERS = {ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT};
    private static final RenderPipeline[] PIPELINES = new RenderPipeline[4];
    private static RenderPipeline body;
    private static GpuBufferSlice plain;
    private static boolean casting, together;

    private SunCast() {}

    // whether the land is being drawn for the light and not for the eye
    public static boolean casting() { return casting; }

    // gives a pipeline of the land a place for the map
    public static void seat(RenderPipeline.Builder builder) { builder.withBindGroupLayout(SEAT); }

    public static void draw(LevelRenderer renderer, SectionRenderDispatcher dispatcher, int slot, int size, Matrix4f light, boolean first) {
        var target = SunMap.target(slot, size);
        var projection = plain();
        casting = true;
        together = renderer.isChunkRenderingUsingMultiDrawIndirect();
        try {
            var land = together ? renderer.prepareChunkRendersIndirect(light, false) : renderer.prepareChunkRenders(light, false);
            var game = Minecraft.getInstance();
            var atlas = game.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
            try (var pass = open(target, size, first)) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("Projection", projection);
                land.renderLayers(LAYERS, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST), pass, atlas, game.gameRenderer.lightmap(),
                        null, false, null, false);
            }
        } finally {
            casting = false;
        }
    }

    // the pipeline a layer of the land is cast with
    public static RenderPipeline pipeline(ChunkSectionLayer layer) {
        boolean cutout = layer != ChunkSectionLayer.SOLID;
        int which = (cutout ? 1 : 0) + (together ? 2 : 0);
        if (PIPELINES[which] == null) PIPELINES[which] = build(cutout, together);
        return PIPELINES[which];
    }

    private static RenderPipeline build(boolean cutout, boolean together) {
        int texel = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();
        int face = ChunkSectionLayer.SOLID.vertexBufferFaceSize(), baked = ChunkSectionLayer.SOLID.vertexBufferBakedFaceSize();
        var builder = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.FOG).withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER2).withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.TERRAIN_INFO)
                .withPrimitiveTopology(PrimitiveTopology.QUADS).withDepthStencilState(DepthStencilState.DEFAULT).withCull(false)
                .withVertexShader("core/terrain").withFragmentShader("core/terrain")
                .withShaderDefine("PER_FACE_INCREMENT", face / texel).withShaderDefine("PER_BAKED_FACE_INCREMENT", baked / texel)
                .withShaderDefine("PER_BAKED_FACE_VERTEX_INCREMENT", baked / 4 / texel).withShaderDefine("HONEYDUSK_SUN_MAP")
                .withLocation("pipeline/honeydusk_sun_map" + (cutout ? "_cutout" : "") + (together ? "_multi_draw" : ""));
        if (cutout) builder.withShaderDefine("ALPHA_CUTOUT", 0.5f);
        if (together) builder.withVertexBinding(0, DefaultVertexFormat.CHUNK_DATA_INSTANCED).withShaderDefine("MULTIDRAW_TERRAIN");
        else builder.withBindGroupLayout(BindGroupLayouts.CHUNK_SECTION);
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
        var into = RenderPassDescriptor.builder(() -> "Honeydusk sun map", RenderPassLayouts.DEPTH_ONLY);
        if (clear) into.withAttachment(target, 0.0f);
        else into.withAttachment(target);
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(into.build());
    }

    private static RenderPipeline bodyPipeline() {
        return RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.FOG)
                .withVertexBinding(0, DefaultVertexFormat.POSITION).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT).withCull(false).withVertexShader("core/position").withFragmentShader("core/position")
                .withLocation("pipeline/honeydusk_body_map").build();
    }
}
