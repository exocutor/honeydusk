package honeydusk.packs.start;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import honeydusk.packs.iris.pipeline.programs.ShaderKey;
import honeydusk.render.Draw;
import org.jspecify.annotations.Nullable;

// which of the pack's programs draws what Honeydusk itself puts into the world
public final class OwnDraws {
    private OwnDraws() {}

    // drops, ripples and marks on the ground are made like the game's particles, everything else of Honeydusk's own rests while a pack draws
    public static @Nullable ShaderKey program(RenderPipeline pipeline) {
        return Draw.made().contains(pipeline) && pipeline.getVertexFormatBinding(0) == DefaultVertexFormat.PARTICLE ? ShaderKey.SPRITES : null;
    }
}
