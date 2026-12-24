package honeydusk.render;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.util.ARGB;

// the shade and colour of a face corner by corner: the game keeps one colour for the face and a brightness for each corner,
// a lamp's tint goes beside them, five bits of red, six of green and five of blue taken away at each corner
public final class Corners {
    public interface Tinted {
        long honeydusk$tints();

        void honeydusk$tints(long tints);
    }

    private Corners() {}

    public static int color(QuadInstance face, int corner) { return ARGB.scaleRGB(face.getColor(), face.getBrightness(corner)); }

    // how bright a corner is, 0 to 255
    public static int shade(QuadInstance face, int corner) { return face.getBrightness(corner); }

    public static void darken(QuadInstance face, int corner, float share) {
        face.setBrightness(corner, (short) Math.round(face.getBrightness(corner) * share));
    }

    public static void untinted(QuadInstance face) { ((Tinted) face).honeydusk$tints(0L); }

    // multiplies a corner by a colour, each part 0 to 255
    public static void tint(QuadInstance face, int corner, int red, int green, int blue) {
        long lost = (255 - red) * 31 / 255 << 11 | (255 - green) * 63 / 255 << 5 | (255 - blue) * 31 / 255;
        var tinted = (Tinted) face;
        tinted.honeydusk$tints(tinted.honeydusk$tints() & ~(0xFFFFL << corner * 16) | lost << corner * 16);
    }
}
