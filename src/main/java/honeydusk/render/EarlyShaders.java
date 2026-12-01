package honeydusk.render;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;

public final class EarlyShaders {
    private EarlyShaders() {}

    // the classes that make pipelines of their own as they load
    private static final String[] OWNERS = {"honeydusk.visuals.Decals", "honeydusk.visuals.NightLights", "honeydusk.visuals.NightSky"};

    public static List<RenderPipeline> with(List<RenderPipeline> games) {
        for (String owner : OWNERS) {
            try {
                Class.forName(owner, true, EarlyShaders.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError absent) {
                // a build without that class has no pipeline of its to compile
            }
        }
        var all = new ArrayList<>(games);
        for (var own : Draw.made()) if (!all.contains(own)) all.add(own);
        return all;
    }
}
