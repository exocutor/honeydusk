package honeydusk.light;

import com.mojang.blaze3d.vertex.QuadInstance;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Corners;

public final class CornerShade {
    private CornerShade() {}

    public static boolean on() { return HoneyduskOptions.ambientOcclusion() && !HoneyduskOptions.shaders(); }

    public static void deepen(QuadInstance face) {
        int brightest = 0;
        for (int corner = 0; corner < 4; corner++) brightest = Math.max(brightest, Corners.shade(face, corner));
        if (brightest == 0) return;
        for (int corner = 0; corner < 4; corner++) {
            int shade = Corners.shade(face, corner);
            if (shade >= brightest) continue;
            Corners.darken(face, corner, 0.5f + 0.5f * shade / brightest);
        }
    }
}