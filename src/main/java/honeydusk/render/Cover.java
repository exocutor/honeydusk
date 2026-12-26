package honeydusk.render;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import honeydusk.HoneyduskOptions;

// a small picture of the solid land about the camera, drawn by the processor. whatever lies behind it is not drawn.
// it is a cube's six sides, each a square of tiles. a slab that faces a side is a plain rectangle on it, all of one depth.
// a picture holds for every place the eye can reach from where it was drawn, a turn of the head only adds the land that comes into view
public final class Cover {
    public interface Mark {
        // the picture in which a section was last in sight
        int honeydusk$shown();

        void honeydusk$shown(int picture);

        // the pass in which it was last looked at
        int honeydusk$looked();

        void honeydusk$looked(int pass);

        // the pass after which it last got a mesh
        int honeydusk$meshed();

        // the count of changes when a block in it or right beside it last changed
        int honeydusk$changed();

        void honeydusk$changed(int change);

        // the walk that has been to all sections a look at this one can pass through
        int honeydusk$sound();

        void honeydusk$sound(int walk);
    }

    // a side has 8 by 8 cells of 8 by 8 tiles of 8 by 8 pixels
    private static final int CELLS = 8, CELL_SIDE = CELLS * CELLS, TILES = 64, SIDE = TILES * TILES, SIZE = TILES * 8;
    // pixels to a block one block away
    private static final float FOCAL = SIZE * 0.5f;
    private static final float OPEN = Float.MAX_VALUE;
    // how far the camera may go before a new picture is drawn
    private static final double ROAM = 0.2;
    // how much farther land has to be drawn for a new picture
    private static final double MORE = 16.0;
    // that, and 0.11 blocks by which the view bobs. seen aslant it moves an edge against the land behind it by so much
    private static final float EYE = 0.44f;
    // the game's walk finds all land in sight up to so many sections away. farther off it only tries one way to each section, and may miss some
    private static final int EXACT = 3;
    // what is nearer than this is always drawn
    private static final float NEAR = 4.0f;
    private static final float ROUNDING = 0.02f;
    // the wind moves what stands in a section by up to so much, near the camera
    private static final float WIND = 0.6f, STILL = 0.02f, WINDY = 64.0f;
    // pictures for which a section stays drawn once it was in sight, so that the list of sections is made anew less often
    private static final int KEPT = 4;
    // by side and cell, and by side and tile: the depth behind which all of it is hidden. for a tile's pixels hidden so far also which those are and the farthest depth
    private static final float[] CELL = new float[6 * CELL_SIDE], WHOLE = new float[6 * SIDE], SOME = new float[6 * SIDE];
    private static final long[] MASK = new long[6 * SIDE];
    private static final float[] LOW = new float[3], HIGH = new float[3], AT = new float[3];
    private static final BlockPos.MutableBlockPos PLACE = new BlockPos.MutableBlockPos();

    private static int picture, first;
    private static volatile int pass;
    // for each section of the list, the picture it was last in sight in before this one
    private static int[] before = new int[0];
    private static boolean ready, broken;
    // changes with the set of sections that are drawn
    private static long stamp;
    // the list and the meshes that were looked at
    private static long land;
    private static ClientLevel world;
    // how far slabs were drawn
    private static double reached;
    // the walk behind the list, and the section it set out from
    private static int walk, homeX, homeY, homeZ;
    private static ViewArea area;
    // where the picture was drawn from
    private static double eyeX, eyeY, eyeZ;

    private Cover() {}

    static boolean on() { return HoneyduskOptions.cover(); }

    static boolean ready() { return ready; }

    public static int pass() { return pass; }

    static long stamp() { return ready ? stamp : 0L; }

    // finds the sections of the list that are in sight in a frame
    public static void look(Camera camera, List<RenderSection> listed) {
        var game = Minecraft.getInstance();
        var eye = camera.position();
        boolean holds = ready && !broken && world == game.level && Mth.lengthSquared(eye.x - eyeX, eye.y - eyeY, eye.z - eyeZ) <= ROAM * ROAM;
        ready = false;
        if (!on() || game.level == null || listed.isEmpty() || !Listing.fits(eye.x, eye.y, eye.z) || within(game, eye.x, eye.y, eye.z)) {
            FrameStats.sectionsCovered = 0;
            return;
        }
        long now = TerrainBatches.land();
        if (holds && land == now) {
            ready = true;
            return;
        }
        // a slab hides by the face of the land before it, which has to be drawn. two of its sides reach a block out of its section
        double reach = Math.min(1.0e6, Listing.drawn(listed, eye.x, eye.y, eye.z) - 1.5);
        // land that is drawn by now far beyond what the picture was made of is worth another one
        holds &= reach >= reached && reach <= reached + MORE;
        // another walk may have left out land the picture was made of
        int walked = Listing.walked();
        holds &= walked == walk;
        walk = walked;
        area = Minecraft.getInstance().levelRenderer.viewArea();
        pass++;
        if (!holds) begin(game.level, eye.x, eye.y, eye.z, reach);
        land = now;
        int size = listed.size(), hidden = 0;
        if (before.length < size) before = new int[size + 1024];
        for (int at = 0; at < size; at++) {
            var section = listed.get(at);
            var mark = (Mark) (Object) section;
            if (looked(mark)) continue;
            mark.honeydusk$looked(pass);
            before[at] = mark.honeydusk$shown();
            if (!seen(section)) continue;
            mark.honeydusk$shown(picture);
            if (section.getSectionMesh() instanceof Slabs.Access solid && Slabs.hold(solid.honeydusk$slabs(), mark.honeydusk$changed())) {
                boolean far = far(section.getRenderOrigin());
                if (!far || sound(section)) draw(section.getRenderOrigin(), solid.honeydusk$slabs(), far);
            }
        }
        long set = 1L;
        for (int at = 0; at < size; at++) {
            var section = listed.get(at);
            var mark = (Mark) (Object) section;
            // what the land drawn after it hides is found the second time
            if (!holds && mark.honeydusk$shown() == picture && !seen(section)) mark.honeydusk$shown(before[at]);
            if (shows(section)) set = set * 31L + section.index;
            else hidden++;
        }
        stamp = set;
        FrameStats.sectionsCovered = hidden;
        ready = true;
    }

    private static void begin(ClientLevel level, double x, double y, double z, double reach) {
        picture++;
        first = pass;
        broken = false;
        world = level;
        eyeX = x;
        eyeY = y;
        eyeZ = z;
        homeX = Mth.floor(x) >> 4;
        homeY = Mth.floor(y) >> 4;
        homeZ = Mth.floor(z) >> 4;
        // the way that is drawn shrinks a little as the camera goes on
        reached = reach >= 1.0e6 ? reach : reach - 1.0;
        clear();
    }

    private static void clear() {
        Arrays.fill(CELL, OPEN);
        Arrays.fill(WHOLE, OPEN);
        Arrays.fill(MASK, 0L);
    }

    // a block in a section or right beside it has changed
    public static void changed(int sectionX, int sectionY, int sectionZ) {
        int change = Slabs.changed();
        var area = Minecraft.getInstance().levelRenderer.viewArea();
        if (area == null) return;
        var section = area.getRenderSectionAt(PLACE.set(sectionX << 4, sectionY << 4, sectionZ << 4));
        if (section == null) return;
        var mark = (Mark) (Object) section;
        mark.honeydusk$changed(change);
        if (mark.honeydusk$looked() >= first && mark.honeydusk$shown() == picture) broken = true;
    }

    // whether a section was looked at for this picture with the mesh it has
    private static boolean looked(Mark mark) {
        int looked = mark.honeydusk$looked();
        return looked >= first && mark.honeydusk$meshed() < looked;
    }

    // whether a section of the list is drawn
    static boolean shows(RenderSection section) {
        var mark = (Mark) (Object) section;
        int shown = mark.honeydusk$shown();
        return shown == picture || shown / KEPT == picture / KEPT || !looked(mark);
    }

    // whether a box in the world lies wholly behind solid land. what throws light, has an outline or a name to read is not asked about
    public static boolean hides(double lowX, double lowY, double lowZ, double highX, double highY, double highZ) {
        if (!ready) return false;
        LOW[0] = (float) (lowX - eyeX) - STILL;
        LOW[1] = (float) (lowY - eyeY) - STILL;
        LOW[2] = (float) (lowZ - eyeZ) - STILL;
        HIGH[0] = (float) (highX - eyeX) + STILL;
        HIGH[1] = (float) (highY - eyeY) + STILL;
        HIGH[2] = (float) (highZ - eyeZ) + STILL;
        return !open();
    }

    public static boolean hides(AABB box) { return hides(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }

    // from inside a block, or close enough to one to look past its face, land has no front
    private static boolean within(Minecraft game, double eyeX, double eyeY, double eyeZ) {
        double by = 0.25;
        for (int x = Mth.floor(eyeX - by); x <= Mth.floor(eyeX + by); x++) {
            for (int y = Mth.floor(eyeY - by); y <= Mth.floor(eyeY + by); y++) {
                for (int z = Mth.floor(eyeZ - by); z <= Mth.floor(eyeZ + by); z++) {
                    if (game.level.getBlockState(PLACE.set(x, y, z)).isSolidRender()) return true;
                }
            }
        }
        return false;
    }

    private static boolean seen(RenderSection section) {
        var origin = section.getRenderOrigin();
        long bounds = section.getSectionMesh() instanceof SectionBounds.Access measured ? measured.honeydusk$bounds() : SectionBounds.WHOLE;
        float x = (float) (origin.getX() - eyeX), y = (float) (origin.getY() - eyeY), z = (float) (origin.getZ() - eyeZ);
        float moves = Mth.lengthSquared(x + 8.0f, y + 8.0f, z + 8.0f) < WINDY * WINDY ? WIND : STILL;
        LOW[0] = x + SectionBounds.side(bounds, 0) - moves;
        LOW[1] = y + SectionBounds.side(bounds, 1) - moves;
        LOW[2] = z + SectionBounds.side(bounds, 2) - moves;
        HIGH[0] = x + SectionBounds.side(bounds, 3) + moves;
        HIGH[1] = y + SectionBounds.side(bounds, 4) + moves;
        HIGH[2] = z + SectionBounds.side(bounds, 5) + moves;
        return open();
    }

    private static boolean far(BlockPos origin) { return apart(origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4) > EXACT; }

    private static int apart(int x, int y, int z) { return Math.max(Math.abs(x - homeX), Math.max(Math.abs(y - homeY), Math.abs(z - homeZ))); }

    // whether the walk has been to every section between here and there. land it missed is not drawn, and what stands behind it hides nothing
    private static boolean sound(RenderSection section) {
        var mark = (Mark) (Object) section;
        if (mark.honeydusk$sound() == walk) return true;
        var origin = section.getRenderOrigin();
        int x = (origin.getX() >> 4) - homeX, y = (origin.getY() >> 4) - homeY, z = (origin.getZ() >> 4) - homeZ;
        int byX = Math.abs(x), byY = Math.abs(y), byZ = Math.abs(z), way = Math.max(byX, Math.max(byY, byZ));
        for (int step = way; step >= EXACT; step--) {
            // the share of the way at which a line from section to section can be in this layer
            double from = (step - 1.0) / way, to = Math.min(1.0, (step + 1.0) / way);
            int lowX = byX == way ? step * Integer.signum(x) : low(x, from, to), highX = byX == way ? lowX : high(x, from, to);
            int lowY = byX != way && byY == way ? step * Integer.signum(y) : low(y, from, to), highY = byX != way && byY == way ? lowY : high(y, from, to);
            boolean along = byX != way && byY != way;
            int lowZ = along ? step * Integer.signum(z) : low(z, from, to), highZ = along ? lowZ : high(z, from, to);
            for (int atY = lowY; atY <= highY; atY++) {
                for (int atZ = lowZ; atZ <= highZ; atZ++) {
                    for (int atX = lowX; atX <= highX; atX++) if (missed(homeX + atX, homeY + atY, homeZ + atZ)) return false;
                }
            }
        }
        mark.honeydusk$sound(walk);
        return true;
    }

    private static int low(int by, double from, double to) { return (int) Math.floor(by * (by < 0 ? to : from) + 1.0e-6); }

    private static int high(int by, double from, double to) { return (int) Math.ceil(by * (by < 0 ? from : to) - 1.0e-6); }

    private static boolean missed(int x, int y, int z) {
        if (apart(x, y, z) <= EXACT) return false;
        var section = area.getRenderSectionAt(PLACE.set(x << 4, y << 4, z << 4));
        return section != null && ((Listing.Section) (Object) section).honeydusk$walked() != walk;
    }

    // whether a rectangle may reach a block into the section beside its own
    private static boolean beside(BlockPos origin, int axis, int by) {
        var section = area.getRenderSectionAt(PLACE.set(origin.getX() + (axis == 0 ? by : 0), origin.getY() + (axis == 1 ? by : 0), origin.getZ() + (axis == 2 ? by : 0)));
        return section != null && (!far(section.getRenderOrigin()) || sound(section));
    }

    private static void draw(BlockPos origin, int[] slabs, boolean far) {
        AT[0] = (float) (origin.getX() - eyeX);
        AT[1] = (float) (origin.getY() - eyeY);
        AT[2] = (float) (origin.getZ() - eyeZ);
        float x = Math.max(Math.abs(AT[0]), Math.abs(AT[0] + 16.0f)), y = Math.max(Math.abs(AT[1]), Math.abs(AT[1] + 16.0f)), z = Math.max(Math.abs(AT[2]), Math.abs(AT[2] + 16.0f));
        if (reached < 0.0 || x * x + y * y + z * z > reached * reached) return;
        for (int each = 1; each < slabs.length; each++) {
            int slab = slabs[each];
            int axis = Slabs.axis(slab), b = axis == 2 ? 0 : axis + 1, c = axis == 0 ? 2 : axis - 1;
            float place = AT[axis] + Slabs.layer(slab), depth = place > 0.0f ? place : -place - 1.0f;
            if (depth < 1.0f) continue;
            float scale = FOCAL / depth;
            int lowB = Slabs.lowB(slab), highB = Slabs.highB(slab), lowC = Slabs.lowC(slab), highC = Slabs.highC(slab);
            if (far) {
                if (lowB < 0 && !beside(origin, b, -1)) lowB = 0;
                if (highB > 16 && !beside(origin, b, 16)) highB = 16;
                if (lowC < 0 && !beside(origin, c, -1)) lowC = 0;
                if (highC > 16 && !beside(origin, c, 16)) highC = 16;
            }
            int fromB = (int) Math.ceil((AT[b] + lowB + EYE) * scale + FOCAL + ROUNDING), toB = (int) Math.floor((AT[b] + highB - EYE) * scale + FOCAL - ROUNDING);
            int fromC = (int) Math.ceil((AT[c] + lowC + EYE) * scale + FOCAL + ROUNDING), toC = (int) Math.floor((AT[c] + highC - EYE) * scale + FOCAL - ROUNDING);
            fill(axis * 2 + (place > 0.0f ? 1 : 0), Math.max(0, fromB), Math.min(SIZE, toB), Math.max(0, fromC), Math.min(SIZE, toC), depth);
        }
    }

    // the pixels of a tile from one column to another and from one row to another
    private static long pixels(int fromB, int toB, int fromC, int toC) {
        long row = (0xFF >>> 8 - (toB - fromB)) << fromB;
        long rows = toC - fromC == 8 ? -1L : (1L << (toC - fromC) * 8) - 1L << fromC * 8;
        return row * 0x0101010101010101L & rows;
    }

    private static void fill(int side, int fromB, int toB, int fromC, int toC, float depth) {
        if (fromB >= toB || fromC >= toC) return;
        for (int cellC = fromC >> 6; cellC <= toC - 1 >> 6; cellC++) {
            int lowC = Math.max(fromC, cellC << 6), highC = Math.min(toC, cellC + 1 << 6);
            for (int cellB = fromB >> 6; cellB <= toB - 1 >> 6; cellB++) {
                int cell = side * CELL_SIDE + cellC * CELLS + cellB;
                if (CELL[cell] <= depth) continue;
                int lowB = Math.max(fromB, cellB << 6), highB = Math.min(toB, cellB + 1 << 6);
                if (highB - lowB == 64 && highC - lowC == 64) CELL[cell] = depth;
                else tiles(side * SIDE, lowB, highB, lowC, highC, depth);
            }
        }
    }

    private static void tiles(int side, int fromB, int toB, int fromC, int toC, float depth) {
        int firstB = fromB >> 3, lastB = toB - 1 >> 3;
        for (int c = fromC >> 3; c <= toC - 1 >> 3; c++) {
            int lowC = Math.max(fromC - c * 8, 0), highC = Math.min(toC - c * 8, 8);
            for (int b = firstB, at = side + c * TILES + b; b <= lastB; b++, at++) {
                if (WHOLE[at] <= depth) continue;
                int lowB = Math.max(fromB - b * 8, 0), highB = Math.min(toB - b * 8, 8);
                if (highB - lowB == 8 && highC - lowC == 8) WHOLE[at] = depth;
                else add(at, pixels(lowB, highB, lowC, highC), depth);
            }
        }
    }

    private static void add(int at, long pixels, float depth) {
        long mask = MASK[at];
        float farthest = mask == 0L ? depth : Math.max(SOME[at], depth);
        mask |= pixels;
        if (mask == -1L) {
            WHOLE[at] = Math.min(WHOLE[at], farthest);
            mask = 0L;
        }
        MASK[at] = mask;
        SOME[at] = farthest;
    }

    // whether any pixel the box between LOW and HIGH may touch is not hidden by something nearer
    private static boolean open() {
        if (LOW[0] < NEAR && HIGH[0] > -NEAR && LOW[1] < NEAR && HIGH[1] > -NEAR && LOW[2] < NEAR && HIGH[2] > -NEAR) return true;
        for (int axis = 0; axis < 3; axis++) {
            int b = axis == 2 ? 0 : axis + 1, c = axis == 0 ? 2 : axis - 1;
            if (HIGH[axis] > 0.0f && open(axis * 2 + 1, Math.max(0.0f, LOW[axis]), HIGH[axis], b, c)) return true;
            if (LOW[axis] < 0.0f && open(axis * 2, Math.max(0.0f, -HIGH[axis]), -LOW[axis], b, c)) return true;
        }
        return false;
    }

    private static boolean open(int side, float near, float far, int b, int c) {
        float nearest = 1.0f / Math.max(near, 1.0e-3f), farthest = 1.0f / far;
        float lowB = LOW[b] * (LOW[b] < 0.0f ? nearest : farthest), highB = HIGH[b] * (HIGH[b] > 0.0f ? nearest : farthest);
        if (lowB > 1.0f || highB < -1.0f) return false;
        float lowC = LOW[c] * (LOW[c] < 0.0f ? nearest : farthest), highC = HIGH[c] * (HIGH[c] > 0.0f ? nearest : farthest);
        if (lowC > 1.0f || highC < -1.0f) return false;
        int fromB = Math.max(0, (int) Math.floor(Math.max(lowB, -1.0f) * FOCAL + FOCAL - ROUNDING)), toB = Math.min(SIZE, (int) Math.ceil(Math.min(highB, 1.0f) * FOCAL + FOCAL + ROUNDING));
        int fromC = Math.max(0, (int) Math.floor(Math.max(lowC, -1.0f) * FOCAL + FOCAL - ROUNDING)), toC = Math.min(SIZE, (int) Math.ceil(Math.min(highC, 1.0f) * FOCAL + FOCAL + ROUNDING));
        for (int cellC = fromC >> 6; cellC <= toC - 1 >> 6; cellC++) {
            for (int cellB = fromB >> 6; cellB <= toB - 1 >> 6; cellB++) {
                if (CELL[side * CELL_SIDE + cellC * CELLS + cellB] > near && open(side * SIDE, Math.max(fromB, cellB << 6), Math.min(toB, cellB + 1 << 6),
                        Math.max(fromC, cellC << 6), Math.min(toC, cellC + 1 << 6), near)) return true;
            }
        }
        return false;
    }

    private static boolean open(int side, int fromB, int toB, int fromC, int toC, float near) {
        int firstB = fromB >> 3, lastB = toB - 1 >> 3;
        for (int rowC = fromC >> 3; rowC <= toC - 1 >> 3; rowC++) {
            for (int column = firstB, at = side + rowC * TILES + column; column <= lastB; column++, at++) {
                if (WHOLE[at] <= near) continue;
                long mask = MASK[at];
                if (mask == 0L || SOME[at] > near) return true;
                long asked = pixels(Math.max(fromB - column * 8, 0), Math.min(toB - column * 8, 8), Math.max(fromC - rowC * 8, 0), Math.min(toC - rowC * 8, 8));
                if ((asked & ~mask) != 0L) return true;
            }
        }
        return false;
    }
}
