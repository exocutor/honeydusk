package honeydusk.light;

import com.mojang.blaze3d.vertex.QuadInstance;
import honeydusk.HoneyduskOptions;

public final class CornerShade {
    private CornerShade() {}

    public static boolean on() { return HoneyduskOptions.ambientOcclusion() && !HoneyduskOptions.shaders(); }

    public static void deepen(QuadInstance face) {
        int brightest = 0;
        for (int corner = 0; corner < 4; corner++) brightest = Math.max(brightest, face.getColor(corner) >> 8 & 255);
        if (brightest == 0) return;
        for (int corner = 0; corner < 4; corner++) {
            int color = face.getColor(corner), shade = color >> 8 & 255;
            if (shade >= brightest) continue;
            float share = shade / (float) brightest;
            float deeper = 0.5f + 0.5f * share;
            int red = Math.round((color >> 16 & 255) * deeper), green = Math.round(shade * deeper), blue = Math.round((color & 255) * deeper);
            face.setColor(corner, color & 0xFF000000 | red << 16 | green << 8 | blue);
        }
    }
}