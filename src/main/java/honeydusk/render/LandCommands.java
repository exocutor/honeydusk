package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

// draw commands as they were listed, and the same with those of unseen sections emptied by the graphics card
final class LandCommands {
    static final int WORDS = 5, ACROSS = 256, BYTES = WORDS * 4;

    static final RenderPipeline FILTER = LandPasses.pipeline("commands", GpuFormat.R32_UINT, Map.of("ROW", ACROSS * WORDS, "SECTIONS", LandSight.SECTIONS),
            BindGroupLayout.builder().withUniform("Commands", UniformType.TEXEL_BUFFER, GpuFormat.R32_UINT).build(), LandPasses.pictures("Seen"));

    private final LandTable listed;
    private final long[] from = new long[ChunkSectionLayer.values().length];
    private GpuTexture words;
    private GpuTextureView wordsView;
    private GpuBuffer chosen;
    private int count;

    LandCommands(String name) {
        listed = new LandTable(name, GpuBuffer.USAGE_INDIRECT_PARAMETERS | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER);
    }

    // the layers one after another, each in the order it is drawn in. gives whether anything was written
    boolean write(int stamp, Map<ChunkSectionLayer, List<DrawGroups.Group>> groups, boolean translucent, boolean backward) {
        count = 0;
        for (var layer : ChunkSectionLayer.values()) {
            if (layer.translucent() != translucent) continue;
            from[layer.ordinal()] = (long) count * BYTES;
            for (var group : groups.get(layer)) count += group.draws().size();
        }
        return listed.write(stamp, count * BYTES, data -> {
            for (var layer : ChunkSectionLayer.values()) {
                if (layer.translucent() != translucent) continue;
                var each = groups.get(layer);
                for (int at = 0; at < each.size(); at++) {
                    var draws = each.get(backward ? each.size() - 1 - at : at).draws();
                    for (int draw = 0; draw < draws.size(); draw++) draws.get(backward ? draws.size() - 1 - draw : draw).write(data);
                }
            }
        });
    }

    GpuBufferSlice listed() { return listed.slice(); }

    long from(ChunkSectionLayer layer) { return from[layer.ordinal()]; }

    // only good for the frame in which the card has gone over them
    GpuBuffer chosen() { return chosen; }

    void choose(CommandEncoder encoder, GpuTextureView seen) {
        if (count == 0) return;
        int lines = (count + ACROSS - 1) / ACROSS;
        if (words == null || words.getHeight(0) < lines) {
            if (words != null) {
                wordsView.close();
                words.close();
                chosen.close();
            }
            words = LandPasses.texture("commands", GpuFormat.R32_UINT, ACROSS * WORDS, Math.max(16, lines * 3 / 2));
            wordsView = RenderSystem.getDevice().createTextureView(words);
            chosen = Draw.buffer("Honeydusk land commands in sight", GpuBuffer.USAGE_INDIRECT_PARAMETERS | GpuBuffer.USAGE_COPY_DST, words.getHeight(0) * ACROSS * BYTES);
        }
        try (var pass = LandPasses.open(encoder, FILTER, wordsView, ACROSS * WORDS, lines)) {
            pass.setUniform("Commands", listed.slice());
            Draw.texture(pass, "Seen", seen, false);
            pass.draw(3, 1, 0, 0);
        }
        LandPasses.copy(encoder, words, chosen, ACROSS * WORDS, lines);
    }

    boolean empty() { return count == 0; }
}
