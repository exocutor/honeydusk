package honeydusk.render;

import com.mojang.renderpearl.api.commands.RenderPass;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

// the faces of a cloud layer lie tile by tile, and only the tiles in view are drawn
public final class CloudTiles {
    // cells along a tile's side
    private static final int EXTRUDED = 32, FLAT = 16;
    private static final int FACE_BYTES = 3, FACE_INDICES = 6;
    // how the cloud shader reads a face: its side in the low bits, then these
    private static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5, INSIDE = 16, LIT_AS_TOP = 32, ODD_Z = 64, ODD_X = 128;
    // marks a floor or a top whose cell looks out of its cloud towards the light
    private static final int OUTLINE = 8;
    // which neighbours of a cell on the cloud map are empty
    private static final int OPEN_WEST = 1, OPEN_SOUTH = 2, OPEN_EAST = 4, OPEN_NORTH = 8;
    // whether a pass takes more than one draw, else one runs from the first tile in view to the last
    private static final boolean MANY_DRAWS = true;
    // a stroke, a cell's side or a hanging floor reaches this many blocks past its tile at most
    private static final float MARGIN = 7.0f;

    private record Tile(int x, int z) {}

    private static final Matrix4f projection = new Matrix4f();
    private static final Matrix4f seen = new Matrix4f();

    private int span, radius = -1;
    private boolean flat;
    private boolean east;
    private int[] tileX, tileZ, starts;

    // whether the light stands on the other side than when the faces were laid
    public boolean turned(boolean lightEast) {
        boolean was = east;
        east = lightEast;
        return was != lightEast;
    }

    public static void projection(Matrix4fc level) { projection.set(level); }

    // puts every cell within the radius down once, so that no cell comes before one that hides it
    public void lay(int radiusCells, boolean flatCells, ByteBuffer faces, long[] map, int width, int height, int middleX, int middleZ, String side) {
        boolean bottoms = !side.equals("ABOVE_CLOUDS"), tops = !side.equals("BELOW_CLOUDS");
        if (radiusCells != radius || flatCells != flat) plan(radiusCells, flatCells);
        for (int tile = 0; tile < tileX.length; tile++) {
            starts[tile] = faces.position() / FACE_BYTES;
            int stepX = tileX[tile] < 0 ? -1 : 1, stepZ = tileZ[tile] < 0 ? -1 : 1;
            int nearX = tileX[tile] * span + (stepX < 0 ? span - 1 : 0), nearZ = tileZ[tile] * span + (stepZ < 0 ? span - 1 : 0);
            for (int alongX = 0; alongX < span; alongX++) {
                int x = nearX + alongX * stepX, column = Math.floorMod(middleX + x, width);
                for (int alongZ = 0; alongZ < span; alongZ++) {
                    int z = nearZ + alongZ * stepZ;
                    if (x * x + z * z > radius * radius) break;
                    long cell = map[column + Math.floorMod(middleZ + z, height) * width];
                    if (cell == 0L) continue;
                    if (flat) {
                        face(faces, x, z, DOWN | LIT_AS_TOP);
                        continue;
                    }
                    int outline = (cell & (east ? OPEN_EAST : OPEN_WEST)) != 0L ? OUTLINE : 0;
                    if (tops) face(faces, x, z, UP | outline);
                    if (bottoms) face(faces, x, z, DOWN | outline);
                    // only the sides turned to the viewer
                    if (z > 0 && (cell & OPEN_NORTH) != 0L) face(faces, x, z, NORTH);
                    if (z < 0 && (cell & OPEN_SOUTH) != 0L) face(faces, x, z, SOUTH);
                    if (x > 0 && (cell & OPEN_WEST) != 0L) face(faces, x, z, WEST);
                    if (x < 0 && (cell & OPEN_EAST) != 0L) face(faces, x, z, EAST);
                    if (Math.abs(x) <= 1 && Math.abs(z) <= 1) for (int each = DOWN; each <= EAST; each++) face(faces, x, z, each | INSIDE);
                }
            }
        }
        starts[tileX.length] = faces.position() / FACE_BYTES;
    }

    private static void face(ByteBuffer faces, int x, int z, int kind) {
        faces.put((byte) (x >> 1)).put((byte) (z >> 1)).put((byte) (kind | ((x & 1) != 0 ? ODD_X : 0) | ((z & 1) != 0 ? ODD_Z : 0)));
    }

    private void plan(int radiusCells, boolean flatCells) {
        radius = radiusCells;
        flat = flatCells;
        span = flat ? FLAT : EXTRUDED;
        var tiles = new ArrayList<Tile>();
        int reach = radius / span + 1;
        for (int x = -reach; x < reach; x++) {
            for (int z = -reach; z < reach; z++) {
                int nearX = away(x) * span, nearZ = away(z) * span;
                if (nearX * nearX + nearZ * nearZ <= radius * radius) tiles.add(new Tile(x, z));
            }
        }
        // flat cells hide nothing of each other, laid out around the viewer the ones in view lie together
        tiles.sort(flat ? Comparator.comparingDouble(tile -> Math.atan2(tile.z + 0.5, tile.x + 0.5))
                : Comparator.<Tile>comparingInt(tile -> away(tile.x) + away(tile.z)).thenComparingInt(tile -> (tile.x < 0 ? 1 : 0) + (tile.z < 0 ? 2 : 0))
                .thenComparingInt(tile -> tile.x));
        tileX = tiles.stream().mapToInt(Tile::x).toArray();
        tileZ = tiles.stream().mapToInt(Tile::z).toArray();
        starts = new int[tiles.size() + 1];
    }

    // whole tiles between this one and the viewer's column, which belongs to tile 0
    private static int away(int tile) { return tile < 0 ? -tile - 1 : tile; }

    // draws the tiles in view that come within the reach, for a layer at a place from the camera
    public void draw(RenderPass pass, Matrix4fc modelView, float x, float y, float z, float cellX, float cellY, float cellZ, float reach) {
        if (SkySight.cloudless()) return;
        projection.mul(modelView, seen);
        int first = 0, end = 0;
        for (int tile = 0; tile < tileX.length; tile++) {
            if (starts[tile] == starts[tile + 1] || !inView(x + (tileX[tile] + 0.5f) * span * cellX, y + cellY * 0.5f, z + (tileZ[tile] + 0.5f) * span * cellZ,
                    span * cellX * 0.5f + MARGIN, cellY * 0.5f + MARGIN, span * cellZ * 0.5f + MARGIN, reach)) continue;
            if (end == 0 || MANY_DRAWS && starts[tile] != end) {
                if (end > first) Draw.indexed(pass, first * FACE_INDICES, (end - first) * FACE_INDICES);
                first = starts[tile];
            }
            end = starts[tile + 1];
        }
        if (end > first) Draw.indexed(pass, first * FACE_INDICES, (end - first) * FACE_INDICES);
    }

    private static boolean inView(float x, float y, float z, float halfX, float halfY, float halfZ, float reach) {
        float nearX = Math.max(0.0f, Math.abs(x) - halfX), nearZ = Math.max(0.0f, Math.abs(z) - halfZ);
        if (nearX * nearX + nearZ * nearZ > reach * reach) return false;
        // the four sides of the view, each with the corner of the box that lies furthest inside it
        for (int side = 0; side < 4; side++) {
            float sign = (side & 1) == 0 ? 1.0f : -1.0f;
            boolean across = side < 2;
            float a = seen.m03() + sign * (across ? seen.m00() : seen.m01()), b = seen.m13() + sign * (across ? seen.m10() : seen.m11());
            float c = seen.m23() + sign * (across ? seen.m20() : seen.m21()), d = seen.m33() + sign * (across ? seen.m30() : seen.m31());
            if (a * x + b * y + c * z + d + Math.abs(a) * halfX + Math.abs(b) * halfY + Math.abs(c) * halfZ < 0.0f) return false;
        }
        return true;
    }
}
