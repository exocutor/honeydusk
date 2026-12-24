package honeydusk.render;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.util.ARGB;

// the shade and colour of a face corner by corner, the game keeps them together as one colour for each corner
public final class Corners {
    private Corners() {}

    public static int color(QuadInstance face, int corner) { return face.getColor(corner); }

    // how bright a corner is, 0 to 255
    public static int shade(QuadInstance face, int corner) { return face.getColor(corner) >> 8 & 255; }

    public static void darken(QuadInstance face, int corner, float share) {
        int color = face.getColor(corner);
        face.setColor(corner, color & 0xFF000000 | Math.round((color >> 16 & 255) * share) << 16
                | Math.round((color >> 8 & 255) * share) << 8 | Math.round((color & 255) * share));
    }

    public static void untinted(QuadInstance face) {}

    // multiplies a corner by a colour, each part 0 to 255
    public static void tint(QuadInstance face, int corner, int red, int green, int blue) {
        face.setColor(corner, ARGB.multiply(face.getColor(corner), 0xFF000000 | red << 16 | green << 8 | blue));
    }
}
