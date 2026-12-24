package honeydusk.render;

// this game has no draws whose count the graphics card can set, all land is drawn at once
final class LandSight {
    private LandSight() {}

    static boolean expected(int index, long place) { return true; }

    static int partings() { return 0; }
}
