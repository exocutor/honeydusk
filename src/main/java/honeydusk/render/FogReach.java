package honeydusk.render;

import net.minecraft.client.renderer.fog.FogData;
import honeydusk.HoneyduskOptions;
import honeydusk.visuals.EndSky;

public final class FogReach {
    // blocks kept past the fog's end, so its last sliver never pops
    private static final float MARGIN = 2.0f;
    private static volatile boolean softwareRasteriser;
    private static float environmentalEnd = Float.MAX_VALUE;
    private static float renderDistanceEnd = Float.MAX_VALUE;
    private static float closing, start;
    private static final float[] color = new float[3];

    private FogReach() {}

    public static void softwareRasteriser(boolean software) { softwareRasteriser = software; }

    public static float closing() { return closing; }

    // the haze of this frame: its colour and the distance it begins at
    public static float color(int part) { return color[part]; }

    public static float start() { return start; }

    public static long stamp() { return (long) Float.floatToIntBits(environmentalEnd) << 32 | Float.floatToIntBits(renderDistanceEnd) & 0xFFFFFFFFL; }

    public static void update(FogData fog) {
        float air = fog == null ? 0.0f : fog.environmentalEnd, edge = fog == null ? 0.0f : fog.renderDistanceEnd;
        closing = air > 1.0f && (edge <= 1.0f || air < edge) ? air : edge;
        start = fog == null ? 0.0f : Math.min(fog.environmentalStart, fog.renderDistanceStart);
        for (int part = 0; part < 3; part++) color[part] = fog == null || fog.color == null ? 0.0f : fog.color.get(part);
        // before the clouds of the End even land deep in the fog has an outline
        boolean opaque = fog != null && fog.color != null && fog.color.w() >= 0.999f
                && HoneyduskOptions.fogCulling(softwareRasteriser) && !EndSky.shownInFog();
        environmentalEnd = opaque && fog.environmentalEnd > 0.0f ? fog.environmentalEnd + MARGIN : Float.MAX_VALUE;
        renderDistanceEnd = opaque && fog.renderDistanceEnd > 0.0f ? fog.renderDistanceEnd + MARGIN : Float.MAX_VALUE;
    }

    public static boolean hides(float cameraX, float cameraY, float cameraZ, long bounds) {
        float x = apart(cameraX, SectionBounds.side(bounds, 0), SectionBounds.side(bounds, 3));
        float y = apart(cameraY, SectionBounds.side(bounds, 1), SectionBounds.side(bounds, 4));
        float z = apart(cameraZ, SectionBounds.side(bounds, 2), SectionBounds.side(bounds, 5));
        float flat = x * x + z * z;
        if (flat + y * y >= environmentalEnd * environmentalEnd) return true;
        return Math.max(flat, y * y) >= renderDistanceEnd * renderDistanceEnd;
    }

    private static float apart(float place, float low, float high) {
        return place < low ? low - place : Math.max(0.0f, place - high);
    }
}
