package honeydusk.render;

public final class FrameStats {
    // the sections of terrain in sight, and those of them that were drawn
    public static int sectionsInSight, sectionsDrawn;
    // the sections found behind solid land before anything was drawn
    public static int sectionsCovered;
    // the sections the graphics card has last found behind nearer land
    public static int sectionsHidden;
    // whether the terrain's list of draws was taken over from the frame before
    public static boolean terrainKept;
    // the creatures and block entities that kept their poses, and those posed anew
    public static int posesKept, posesMade;

    private FrameStats() {}
}
