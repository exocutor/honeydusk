package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.List;

public final class EarlyShaders {
    private EarlyShaders() {}

    // the classes that make pipelines of their own as they load
    private static final String[] OWNERS = {"honeydusk.visuals.Decals", "honeydusk.visuals.NightLights", "honeydusk.visuals.NightSky", "honeydusk.visuals.SkyDome", "honeydusk.visuals.EndSky", "honeydusk.visuals.Shards"};

    public static List<RenderPipeline> own() {
        for (String owner : OWNERS) {
            try {
                Class.forName(owner, true, EarlyShaders.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError absent) {
                // a build without that class has no pipeline of its to compile
            }
        }
        return Draw.made();
    }
}
