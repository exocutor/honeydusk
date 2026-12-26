package honeydusk.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import honeydusk.HoneyduskOptions;
import honeydusk.light.PostLights;
import honeydusk.render.FrameDelay;
import honeydusk.render.FrameStats;
import honeydusk.visuals.Decals;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DebugInfo {
    // what a line begins with to be written in running colours, it takes no room in the line
    public static final String SHIMMER = "§r§r";
    // how long each of the last frames took, in nanoseconds, round and round
    private static final long[] FRAMES = new long[240];
    private static int frame;
    private static long last;

    private DebugInfo() {}

    public static List<String> lines() {
        long now = System.nanoTime();
        if (last != 0L && now - last < 1_000_000_000L) FRAMES[frame++ % FRAMES.length] = now - last;
        last = now;
        var lines = new ArrayList<String>();
        lines.add(SHIMMER + "Honeydusk 1.2.0 on " + RenderSystem.getDevice().getDeviceInfo().backendName());
        // the frames of about the last second: the usual one, and the slowest
        long sum = 0L, slowest = 0L, spent = 0L;
        int counted = 0;
        for (int back = 1; back <= FRAMES.length && spent < 1_000_000_000L; back++) {
            long took = FRAMES[Math.floorMod(frame - back, FRAMES.length)];
            if (took == 0L) break;
            sum += took;
            spent += took;
            slowest = Math.max(slowest, took);
            counted++;
        }
        if (counted > 0) {
            lines.add(String.format(Locale.ROOT, "Frame %.1f ms, slowest of the last second %.1f ms", sum / (double) counted / 1.0e6, slowest / 1.0e6));
        }
        double[] delay = FrameDelay.lately();
        if (delay != null) {
            lines.add(String.format(Locale.ROOT, "Input to picture %.1f ms, slowest of the last second %.1f ms", delay[0], delay[1])
                    + on(HoneyduskOptions.quickResponse(), ", quick response"));
        }
        String shaders = !HoneyduskOptions.shaders() ? "no shaders" : (HoneyduskOptions.fastShaders() ? "fast shaders" : "full shaders"
                + on(HoneyduskOptions.bloom(), ", bloom") + on(HoneyduskOptions.lightShafts(), ", shafts") + on(HoneyduskOptions.depthOfField(), ", focus")
                + on(HoneyduskOptions.antialiasing(), ", smoothing")) + on(HoneyduskOptions.ambientOcclusion(), ", creases")
                + on(HoneyduskOptions.cloudShadows(), ", cloud shadows")
                + on(HoneyduskOptions.sunShadows(), ", sun shadows");
        lines.add(HoneyduskOptions.visuals() ? SettingsScreen.lookName() + " look, " + shaders : "Sweet Visuals are off");
        if (FrameStats.sectionsInSight > 0) {
            lines.add("Terrain " + FrameStats.sectionsDrawn + " sections drawn of " + FrameStats.sectionsInSight + " in sight"
                    + on(FrameStats.terrainKept, ", list kept") + on(HoneyduskOptions.groundOcclusion(), ", caves culled")
                    + on(HoneyduskOptions.landSight() && FrameStats.sectionsCovered + FrameStats.sectionsHidden > 0, ", " + (FrameStats.sectionsCovered + FrameStats.sectionsHidden) + " behind nearer land"));
        }
        String creatures = FrameStats.posesKept + FrameStats.posesMade > 0
                ? "Creatures " + FrameStats.posesMade + " posed of " + (FrameStats.posesKept + FrameStats.posesMade) + ", " : "";
        lines.add((creatures.isEmpty() ? "Lights " : creatures + "lights ") + PostLights.count() + " of " + PostLights.MAX + ", sprites " + Decals.live());
        String held = honeydusk.budget.Steady.line();
        if (held != null) lines.add(held);
        return lines;
    }

    private static String on(boolean enabled, String text) { return enabled ? text : ""; }
}
