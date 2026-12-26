package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCString;

// memory handed out in stretches of equal items, with a buffer on the card that follows what is written into it
final class Stretches {
    private final String name;
    private final int bytes, usage, least, most;
    long memory;
    private int room;
    // where the items in use end, how many stretches are in use and how many items these have
    int end;
    private int held, full;
    GpuBuffer buffer;
    private int bufferRoom;
    // items changed since the buffer was written: first and end of each run
    private final IntArrayList changed = new IntArrayList();
    // stretches let go, by the room they have
    private final Int2ObjectOpenHashMap<IntArrayList> spare = new Int2ObjectOpenHashMap<>();

    Stretches(String name, int bytes, int usage, int least, int most) {
        this.name = name;
        this.bytes = bytes;
        this.usage = usage;
        this.least = least;
        this.most = most;
    }

    long at(int item) { return memory + (long) item * bytes; }

    void changed(int from, int to) {
        int last = changed.size() - 1;
        if (last > 0 && changed.getInt(last) == from) {
            changed.set(last, to);
        } else {
            changed.add(from);
            changed.add(to);
        }
    }

    // the first item of a stretch, or -1 where no more fits
    int take(int items) {
        IntArrayList fitting = spare.get(items);
        if (fitting != null && !fitting.isEmpty()) {
            held++;
            full += items;
            return fitting.removeInt(fitting.size() - 1);
        }
        if (items > most - end) return -1;
        held++;
        full += items;
        int first = end;
        end += items;
        if (end > room) {
            int wider = Math.min(most, Math.max(end, Math.max(least, room + room / 2)));
            memory = MemoryUtil.nmemRealloc(memory, (long) wider * bytes);
            MemoryUtil.memSet(at(room), 0, (long) (wider - room) * bytes);
            room = wider;
        }
        return first;
    }

    void give(int first, int items) {
        full -= items;
        if (--held == 0) {
            end = 0;
            spare.clear();
        } else {
            spare.computeIfAbsent(items, size -> new IntArrayList()).add(first);
        }
    }

    // whether most of what lies before the end has been let go
    boolean loose() { return end > least && full * 2L < end; }

    // closes the gaps: move every stretch in use in the order they lie, then close
    void move(int first, int to, int items) {
        if (to < first) LibCString.nmemmove(at(to), at(first), (long) items * bytes);
    }

    void tightened(int to) {
        MemoryUtil.memSet(at(to), 0, (long) (end - to) * bytes);
        end = to;
        spare.clear();
        changedAll();
    }

    void empty(int first, int items) {
        if (items <= 0) return;
        MemoryUtil.memSet(at(first), 0, (long) items * bytes);
        changed(first, first + items);
    }

    void changedAll() {
        changed.clear();
        changed(0, end);
    }

    void send(CommandEncoder encoder) {
        if (buffer == null || bufferRoom < room) {
            if (buffer != null) buffer.close();
            buffer = RenderSystem.getDevice().createBuffer(() -> name, usage | GpuBuffer.USAGE_COPY_DST, (long) room * bytes);
            bufferRoom = room;
            changedAll();
        }
        // where most of it has changed, one wide write costs less than many small ones
        if (changed.size() > 2) {
            int from = end, to = 0, sum = 0;
            for (int at = 0; at < changed.size(); at += 2) {
                from = Math.min(from, changed.getInt(at));
                to = Math.max(to, changed.getInt(at + 1));
                sum += changed.getInt(at + 1) - changed.getInt(at);
            }
            if (sum * 2 > to - from) {
                changed.clear();
                changed.add(from);
                changed.add(to);
            }
        }
        for (int at = 0; at < changed.size(); at += 2) {
            int from = changed.getInt(at), to = changed.getInt(at + 1);
            encoder.writeToBuffer(buffer.slice((long) from * bytes, (long) (to - from) * bytes), MemoryUtil.memByteBuffer(at(from), (to - from) * bytes));
        }
        changed.clear();
    }

    void close() {
        if (memory != 0L) MemoryUtil.nmemFree(memory);
        if (buffer != null) buffer.close();
        memory = 0L;
        buffer = null;
        room = bufferRoom = end = held = full = 0;
        spare.clear();
        changed.clear();
    }
}
