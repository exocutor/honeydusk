package honeydusk.photo;

// the numbers the photo shaders are given, see photo.glsl for what each holds
public final class PhotoTone {
    public final float[] values = new float[20];
    private int filter, before;
    private float turned = 1.0f;

    // false when the picture would come out as it went in
    public boolean gather(float share, float aspect) {
        int chosen = PhotoLook.FILTER.value();
        if (chosen != filter) {
            before = turned > 0.5f ? filter : before;
            filter = chosen;
            turned = 0.0f;
        }
        if (!PhotoShot.exposing()) turned = Math.min(1.0f, turned + PhotoMode.seconds() * 4.0f);
        float blur = PhotoLook.BLUR.eased() / 100.0f * share, strength = PhotoLook.STRENGTH.eased() / 100.0f * share;
        float vignette = PhotoLook.VIGNETTE.eased() / 100.0f * share, grain = PhotoLook.GRAIN.eased() / 100.0f * share;
        float exposure = PhotoLook.EXPOSURE.eased() / 10.0f * share, warmth = PhotoLook.WARMTH.eased() / 100.0f * share;
        float contrast = PhotoLook.CONTRAST.eased() / 100.0f * share, colour = PhotoLook.COLOUR.eased() / 100.0f * share;
        float still = Math.abs(blur) + vignette + grain + Math.abs(exposure) + Math.abs(warmth) + Math.abs(contrast) + Math.abs(colour);
        if (filter == before && turned < 1.0f) turned = 1.0f;
        if (still < 0.001f && (filter == PhotoLook.NO_FILTER && turned >= 1.0f || strength < 0.001f)) return false;
        float focus = PhotoLook.focusBlocks();
        // a lens set to something far has less to blur
        slot(0, focus, 0.034f * blur * Math.min(1.0f, 1.25f / (1.0f + focus / 14.0f)), aspect, 0.0f);
        slot(1, (float) Math.pow(2.0, exposure), warmth, contrast, colour);
        slot(2, before, filter, turned, strength);
        slot(3, vignette, grain, Math.floorMod(System.nanoTime() / 70_000_000L, 97L), 0.0f);
        float[] kept = PhotoFrame.kept(aspect);
        slot(4, kept[0], kept[1], kept[2], kept[3]);
        return true;
    }

    private void slot(int at, float x, float y, float z, float w) {
        values[at * 4] = x;
        values[at * 4 + 1] = y;
        values[at * 4 + 2] = z;
        values[at * 4 + 3] = w;
    }
}
