package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.List;
import net.minecraft.resources.Identifier;

// this game has no Vulkan and no draws whose count the graphics card can set, all land is drawn at once
public final class LandSight {
    private LandSight() {}

    public static List<RenderPipeline> pipelines() { return List.of(); }

    public static String source(Identifier shader) { return null; }

    public static boolean on() { return false; }

    static boolean expected(int index, long place) { return true; }

    static int partings() { return 0; }
}
