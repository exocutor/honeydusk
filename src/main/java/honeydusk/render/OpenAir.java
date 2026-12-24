package honeydusk.render;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class OpenAir {
    private static final int SLOTS = 256;
    // the widest box that is looked at, in blocks
    private static final int WIDE = 4;
    private static final double EDGE = 1.0e-7;
    private static final long[] KEYS = new long[SLOTS];
    private static final int[] STAMPS = new int[SLOTS];
    private static final byte[] KINDS = new byte[SLOTS];
    private static final LevelChunkSection[] SECTIONS = new LevelChunkSection[SLOTS];
    // nothing in it stops anything, only its blocks inside the box can, or a block outside the box can too
    private static final byte EMPTY = 0, PLAIN = 1, REACHING = 2;

    private OpenAir() {}

    // whether a box moved so far meets nothing but air, so that the game would find nothing to stop it
    public static boolean free(Level level, AABB box, Vec3 way) {
        int lowX = Mth.floor(Math.min(box.minX, box.minX + way.x) - EDGE), highX = Mth.floor(Math.max(box.maxX, box.maxX + way.x) + EDGE);
        int lowY = Mth.floor(Math.min(box.minY, box.minY + way.y) - EDGE), highY = Mth.floor(Math.max(box.maxY, box.maxY + way.y) + EDGE);
        int lowZ = Mth.floor(Math.min(box.minZ, box.minZ + way.z) - EDGE), highZ = Mth.floor(Math.max(box.maxZ, box.maxZ + way.z) + EDGE);
        if (highX - lowX >= WIDE || highY - lowY >= WIDE || highZ - lowZ >= WIDE) return false;
        // a tall block such as a fence reaches out of its own place, so the sections one block around are asked too
        for (int x = lowX - 1 >> 4; x <= highX + 1 >> 4; x++) {
            for (int z = lowZ - 1 >> 4; z <= highZ + 1 >> 4; z++) {
                for (int y = lowY - 1 >> 4; y <= highY + 1 >> 4; y++) {
                    int slot = slot(level, x, y, z), kind = KINDS[slot];
                    if (kind == EMPTY) continue;
                    if (kind == REACHING) return false;
                    var section = SECTIONS[slot];
                    int fromX = Math.max(lowX, x << 4), toX = Math.min(highX, (x << 4) + 15);
                    int fromY = Math.max(lowY, y << 4), toY = Math.min(highY, (y << 4) + 15);
                    int fromZ = Math.max(lowZ, z << 4), toZ = Math.min(highZ, (z << 4) + 15);
                    for (int blockY = fromY; blockY <= toY; blockY++) {
                        for (int blockZ = fromZ; blockZ <= toZ; blockZ++) {
                            for (int blockX = fromX; blockX <= toX; blockX++) {
                                if (!section.getBlockState(blockX & 15, blockY & 15, blockZ & 15).isAir()) return false;
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    private static int slot(Level level, int x, int y, int z) {
        long key = SectionPos.asLong(x, y, z);
        int slot = (x * 31 + z) * 31 + y & SLOTS - 1;
        if (STAMPS[slot] == LightSpots.stamp() && KEYS[slot] == key) return slot;
        KEYS[slot] = key;
        STAMPS[slot] = LightSpots.stamp();
        SECTIONS[slot] = null;
        KINDS[slot] = EMPTY;
        var chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
        int index = chunk == null ? -1 : chunk.getSectionIndexFromSectionY(y);
        if (index < 0 || index >= chunk.getSectionsCount()) return slot;
        var section = chunk.getSection(index);
        if (section.hasOnlyAir()) return slot;
        SECTIONS[slot] = section;
        KINDS[slot] = section.maybeHas(OpenAir::reaches) ? REACHING : PLAIN;
        return slot;
    }

    private static boolean reaches(BlockState state) { return state.hasLargeCollisionShape() || state.is(Blocks.MOVING_PISTON); }
}
