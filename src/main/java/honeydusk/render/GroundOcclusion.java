package honeydusk.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import honeydusk.HoneyduskOptions;

public final class GroundOcclusion {
    private static final int CELL = 4;
    private static final int CELLS = 16 / CELL;
    private static final int NO_GROUND = Integer.MIN_VALUE;
    private static final int CHUNKS_PER_TICK = 16;
    // blocks without solid ground under the surface height after which a column counts as open
    private static final int SEARCH_DEPTH = 64;
    // camera movement, in blocks, after which sight lines are traced again
    private static final double RETRACE_DISTANCE = 0.5;
    // no point of a box lies farther than this from the nearest one a sight line is traced to. ground that much smaller all round
    // hides the points between them as well, and still does for a camera moved by as much
    private static final double APART = 3.2;
    // the game's list of sections takes a moment to follow a jump
    private static final double JUMP = 16.0;
    private static final long FOLLOWING = 1000L;
    // twice the way from the middle of a section to the farthest corner its faces can reach
    private static final double SECTION = 32.0;
    private static final float[] TARGETS = targets();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        var thread = new Thread(task, "Honeydusk ground occlusion");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });

    private static final Long2ObjectOpenHashMap<int[]> ground = new Long2ObjectOpenHashMap<>();
    private static final LongOpenHashSet reading = new LongOpenHashSet();
    private static final ConcurrentLinkedQueue<Read> answers = new ConcurrentLinkedQueue<>();
    private static ClientLevel world;
    // counts the worlds seen, so cells read in one are not taken into the next
    private static int worldCount;

    private record Read(long chunk, int world, int[] cells) {}

    // what was hidden from a place
    private record Answer(long[] sections, double x, double y, double z) {}

    // set while Honeydusk itself marks sections for a rebuild that changes no blocks
    public static boolean unchangedBlocks;
    private static volatile boolean spectating;
    private static volatile int generation;
    private static volatile Answer hidden;
    private static volatile boolean tracing;
    private static double tracedX, tracedY, tracedZ;
    private static double lastX, lastY, lastZ;
    private static Object lastArea;
    private static long followed;
    private static int tracedGeneration = -1;
    private static long tracedSections;
    private static long frameSections;
    // filled on the render thread while nothing is traced, read by the worker while something is
    private static final LongArrayList LISTED = new LongArrayList(4096);
    // the worker's own: the ground about the camera by its cells, as it was read and as it hides
    private static int[] tops = new int[0], bottoms = new int[0];
    private static double[] low = new double[0], high = new double[0];

    private GroundOcclusion() {}

    private static float[] targets() {
        var points = new float[(8 + 90) * 3];
        int at = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int x = 0; x <= 16; x += 4) {
                for (int y = 16; y >= 0; y -= 4) {
                    for (int z = 0; z <= 16; z += 4) {
                        boolean corner = x % 16 == 0 && y % 16 == 0 && z % 16 == 0;
                        boolean surface = x % 16 == 0 || y % 16 == 0 || z % 16 == 0;
                        if (!surface || corner != (pass == 0)) continue;
                        points[at++] = x;
                        points[at++] = y;
                        points[at++] = z;
                    }
                }
            }
        }
        return points;
    }

    public static void tick(Minecraft game) {
        var level = game.level;
        if (level != world) {
            world = level;
            worldCount++;
            ground.clear();
            reading.clear();
            hidden = null;
            lastArea = null;
            generation++;
        }
        spectating = game.player != null && level != null && (game.player.isSpectator() || underGround(game));
        if (level == null || game.player == null || !HoneyduskOptions.groundOcclusion()) return;
        int centerX = game.player.chunkPosition().x();
        int centerZ = game.player.chunkPosition().z();
        int reach = game.options.getEffectiveRenderDistance() + 1;
        boolean taken = false;
        for (Read answer; (answer = answers.poll()) != null; ) {
            if (answer.world != worldCount || !reading.remove(answer.chunk) || answer.cells == null) continue;
            ground.put(answer.chunk, answer.cells);
            taken = true;
        }
        if (taken) generation++;
        int handed = 0, serial = worldCount;
        for (int ring = 0; ring <= reach && handed < CHUNKS_PER_TICK; ring++) {
            for (int dx = -ring; dx <= ring && handed < CHUNKS_PER_TICK; dx++) {
                int span = Math.abs(dx) == ring ? 1 : 2 * ring;
                for (int dz = -ring; dz <= ring && handed < CHUNKS_PER_TICK; dz += Math.max(1, span)) {
                    long key = ChunkPos.pack(centerX + dx, centerZ + dz);
                    if (ground.containsKey(key) || reading.contains(key)) continue;
                    var chunk = level.getChunkSource().getChunkNow(centerX + dx, centerZ + dz);
                    if (chunk == null) continue;
                    reading.add(key);
                    handed++;
                    WORKER.execute(() -> {
                        int[] cells = null;
                        try {
                            cells = read(chunk);
                        } catch (RuntimeException changedUnderfoot) {
                            // a section rebuilt its list of blocks while it was read
                        }
                        answers.add(new Read(key, serial, cells));
                    });
                }
            }
        }
    }

    public static void invalidate(int chunkX, int chunkZ) {
        if (unchangedBlocks) return;
        long key = ChunkPos.pack(chunkX, chunkZ);
        reading.remove(key);
        if (ground.remove(key) != null) {
            hidden = null;
            generation++;
        }
    }

    private static int[] read(LevelChunk chunk) {
        int[] cells = new int[CELLS * CELLS * 2];
        Arrays.fill(cells, 0, CELLS * CELLS, Integer.MAX_VALUE);
        Arrays.fill(cells, CELLS * CELLS, cells.length, Integer.MIN_VALUE);
        int floor = chunk.getMinY();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int cell = (x / CELL) * CELLS + z / CELL;
                if (cells[cell] == NO_GROUND) continue;
                int y = Math.min(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), chunk.getMaxY());
                int limit = Math.max(floor, y - SEARCH_DEPTH);
                while (y >= limit && !solid(chunk, x, y, z)) y--;
                if (y < limit) {
                    cells[cell] = NO_GROUND;
                    continue;
                }
                int top = y;
                while (y > floor && solid(chunk, x, y - 1, z)) y--;
                cells[cell] = Math.min(cells[cell], top);
                cells[CELLS * CELLS + cell] = Math.max(cells[CELLS * CELLS + cell], y);
            }
        }
        return cells;
    }

    private static boolean solid(LevelChunk chunk, int x, int y, int z) {
        var section = chunk.getSection(chunk.getSectionIndex(y));
        return !section.hasOnlyAir() && section.getBlockState(x, y & 15, z).isSolidRender();
    }

    private static boolean underGround(Minecraft game) {
        var viewer = game.getCameraEntity();
        if (viewer == null) return false;
        int x = Mth.floor(viewer.getX()), z = Mth.floor(viewer.getZ());
        return viewer.getEyeY() < game.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1.0;
    }

    public static long[] hidden(double cameraX, double cameraY, double cameraZ) {
        long now = Util.getMillis();
        Object area = Minecraft.getInstance().levelRenderer.viewArea();
        if (area != lastArea || Mth.lengthSquared(cameraX - lastX, cameraY - lastY, cameraZ - lastZ) > JUMP * JUMP) followed = now + FOLLOWING;
        lastArea = area;
        lastX = cameraX;
        lastY = cameraY;
        lastZ = cameraZ;
        if (now < followed) return null;
        var answer = hidden;
        if (answer == null || spectating || !HoneyduskOptions.groundOcclusion()) return null;
        if (Mth.lengthSquared(cameraX - answer.x, cameraY - answer.y, cameraZ - answer.z) >= APART * APART) return null;
        // from inside a block the ground around it is seen through
        var level = Minecraft.getInstance().level;
        return level == null || level.getBlockState(BlockPos.containing(cameraX, cameraY, cameraZ)).isSolidRender() ? null : answer.sections;
    }

    // the square of how far away a section's middle may be to be left out. ground is known before it is drawn,
    // and what covers a section is nearer than the section itself
    public static double reach(List<RenderSection> visible, double cameraX, double cameraY, double cameraZ) {
        double nearest = Double.MAX_VALUE;
        for (int at = 0; at < visible.size(); at++) {
            var section = visible.get(at);
            if (section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED) nearest = Math.min(nearest, apart(section.getRenderOrigin(), cameraX, cameraY, cameraZ));
        }
        double reach = Math.sqrt(nearest) - SECTION;
        return reach > 0.0 ? reach * reach : 0.0;
    }

    public static double apart(BlockPos origin, double cameraX, double cameraY, double cameraZ) {
        return Mth.lengthSquared(origin.getX() + 8 - cameraX, origin.getY() + 8 - cameraY, origin.getZ() + 8 - cameraZ);
    }

    // what an index holds when its section is in sight
    public static final long IN_SIGHT = Long.MIN_VALUE;

    public static LongArrayList collector(double cameraX, double cameraY, double cameraZ) {
        if (!HoneyduskOptions.groundOcclusion() || spectating || tracing || ground.isEmpty()) return null;
        boolean moved = Mth.lengthSquared(cameraX - tracedX, cameraY - tracedY, cameraZ - tracedZ)
                > RETRACE_DISTANCE * RETRACE_DISTANCE;
        if (!moved && tracedGeneration == generation && tracedSections == frameSections && hidden != null) return null;
        LISTED.clear();
        return LISTED;
    }

    public static void frame(long sections) { frameSections = sections; }

    public static void trace(LongArrayList sections, double cameraX, double cameraY, double cameraZ, long signature) {
        if (sections.isEmpty()) return;
        int minX = Mth.floor(cameraX) >> 4, maxX = minX, minZ = Mth.floor(cameraZ) >> 4, maxZ = minZ;
        for (int index = 0; index < sections.size(); index += 3) {
            long origin = sections.getLong(index);
            int chunkX = BlockPos.getX(origin) >> 4, chunkZ = BlockPos.getZ(origin) >> 4;
            minX = Math.min(minX, chunkX);
            maxX = Math.max(maxX, chunkX);
            minZ = Math.min(minZ, chunkZ);
            maxZ = Math.max(maxZ, chunkZ);
        }
        int wide = maxX - minX + 1, deep = maxZ - minZ + 1;
        int[][] chunks = new int[wide * deep][];
        for (int chunkX = minX, chunk = 0; chunkX <= maxX; chunkX++) {
            for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) chunks[chunk++] = ground.get(ChunkPos.pack(chunkX, chunkZ));
        }
        tracedX = cameraX;
        tracedY = cameraY;
        tracedZ = cameraZ;
        tracedGeneration = generation;
        tracedSections = signature;
        tracing = true;
        var trace = new Trace(sections, cameraX, cameraY, cameraZ, minX * 16, minZ * 16, wide * CELLS, deep * CELLS, chunks);
        int traced = tracedGeneration;
        WORKER.execute(() -> {
            try {
                var answer = new Answer(trace.run(), cameraX, cameraY, cameraZ);
                if (traced == generation) hidden = answer;
            } finally {
                tracing = false;
            }
        });
    }

    private record Trace(LongArrayList sections, double cameraX, double cameraY, double cameraZ, int originX, int originZ,
                         int width, int depth, int[][] chunks) {
        long[] run() {
            int size = 0;
            for (int index = 2; index < sections.size(); index += 3) size = Math.max(size, (int) sections.getLong(index) + 1);
            long[] answer = new long[size];
            Arrays.fill(answer, IN_SIGHT);
            int cells = width * depth;
            if (tops.length < cells) {
                tops = new int[cells];
                bottoms = new int[cells];
                low = new double[cells];
                high = new double[cells];
            }
            lay();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < depth; z++) {
                    int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
                    for (int dx = -1; dx <= 1 && top != NO_GROUND; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = x + dx, nz = z + dz;
                            boolean inside = nx >= 0 && nz >= 0 && nx < width && nz < depth;
                            top = Math.min(top, inside ? tops[nx * depth + nz] : NO_GROUND);
                            if (inside) bottom = Math.max(bottom, bottoms[nx * depth + nz]);
                        }
                    }
                    // solid from the foot of its lowest block to the top of its highest
                    int at = x * depth + z;
                    boolean ground = top != NO_GROUND && top + 1 - APART > bottom + APART;
                    high[at] = ground ? top + 1 - APART : NO_GROUND;
                    low[at] = ground ? bottom + APART : Double.MAX_VALUE;
                }
            }
            int cameraCellX = Mth.floor((cameraX - originX) / CELL), cameraCellZ = Mth.floor((cameraZ - originZ) / CELL);
            if (cameraCellX >= 0 && cameraCellZ >= 0 && cameraCellX < width && cameraCellZ < depth) {
                int at = cameraCellX * depth + cameraCellZ;
                if (high[at] != NO_GROUND && cameraY < high[at] && cameraY > low[at]) return answer;
            }
            for (int index = 0; index < sections.size(); index += 3) {
                long origin = sections.getLong(index), bounds = sections.getLong(index + 1);
                // the targets, laid out over a whole section, are fitted to the box the geometry fills
                float x = BlockPos.getX(origin) + SectionBounds.side(bounds, 0), spanX = (SectionBounds.side(bounds, 3) - SectionBounds.side(bounds, 0)) / 16.0f;
                float y = BlockPos.getY(origin) + SectionBounds.side(bounds, 1), spanY = (SectionBounds.side(bounds, 4) - SectionBounds.side(bounds, 1)) / 16.0f;
                float z = BlockPos.getZ(origin) + SectionBounds.side(bounds, 2), spanZ = (SectionBounds.side(bounds, 5) - SectionBounds.side(bounds, 2)) / 16.0f;
                boolean seen = cameraX > x - APART && cameraX < x + spanX * 16.0f + APART && cameraY > y - APART && cameraY < y + spanY * 16.0f + APART
                        && cameraZ > z - APART && cameraZ < z + spanZ * 16.0f + APART;
                for (int target = 0; target < TARGETS.length && !seen; target += 3) {
                    seen = !blocked(x + TARGETS[target] * spanX, y + TARGETS[target + 1] * spanY, z + TARGETS[target + 2] * spanZ, low, high);
                }
                if (!seen) answer[(int) sections.getLong(index + 2)] = origin;
            }
            return answer;
        }

        private void lay() {
            Arrays.fill(tops, 0, width * depth, NO_GROUND);
            for (int chunk = 0; chunk < chunks.length; chunk++) {
                int[] cells = chunks[chunk];
                if (cells == null) continue;
                int first = chunk / (depth / CELLS) * CELLS * depth + chunk % (depth / CELLS) * CELLS;
                for (int x = 0; x < CELLS; x++) {
                    System.arraycopy(cells, x * CELLS, tops, first + x * depth, CELLS);
                    System.arraycopy(cells, CELLS * CELLS + x * CELLS, bottoms, first + x * depth, CELLS);
                }
            }
        }

        private boolean blocked(double x, double y, double z, double[] low, double[] high) {
            double startX = (cameraX - originX) / CELL, startZ = (cameraZ - originZ) / CELL;
            double runX = (x - cameraX) / CELL, runZ = (z - cameraZ) / CELL, rise = y - cameraY;
            int cellX = Mth.floor(startX), cellZ = Mth.floor(startZ);
            int stepX = runX > 0 ? 1 : -1, stepZ = runZ > 0 ? 1 : -1;
            double nextX = runX == 0 ? Double.MAX_VALUE : (cellX + (runX > 0 ? 1 : 0) - startX) / runX;
            double nextZ = runZ == 0 ? Double.MAX_VALUE : (cellZ + (runZ > 0 ? 1 : 0) - startZ) / runZ;
            double acrossX = runX == 0 ? Double.MAX_VALUE : Math.abs(1.0 / runX);
            double acrossZ = runZ == 0 ? Double.MAX_VALUE : Math.abs(1.0 / runZ);
            double end = 1.0;
            double from = 0.0;
            while (true) {
                double to = Math.min(Math.min(nextX, nextZ), end);
                if (cellX >= 0 && cellZ >= 0 && cellX < width && cellZ < depth) {
                    int at = cellX * depth + cellZ;
                    double top = high[at];
                    if (top != NO_GROUND) {
                        double enter = cameraY + rise * from, leave = cameraY + rise * to;
                        if (Math.min(enter, leave) < top && Math.max(enter, leave) > low[at]) return true;
                    }
                }
                if (to >= end) return false;
                if (nextX < nextZ) {
                    cellX += stepX;
                    nextX += acrossX;
                } else {
                    cellZ += stepZ;
                    nextZ += acrossZ;
                }
                from = to;
            }
        }
    }
}
