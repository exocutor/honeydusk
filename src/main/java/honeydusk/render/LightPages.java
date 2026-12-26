package honeydusk.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import java.util.Arrays;
import net.minecraft.world.level.chunk.DataLayer;

// the light of all sections, in pages of two by two chunks. The game hands the other threads a copy each time any light has changed:
// a copy shares the pages, and a page is copied when it is next written to
public final class LightPages extends Long2ObjectOpenHashMap<DataLayer> {
    private static final int SIDE_BITS = 6, SIDE = (1 << SIDE_BITS) - 1, PAGES = 1 << 2 * SIDE_BITS, FIRST = 64;

    private final Long2ObjectOpenHashMap<DataLayer>[] pages;
    private final boolean[] own = new boolean[PAGES];
    private int count;

    @SuppressWarnings("unchecked")
    public LightPages() { this(new Long2ObjectOpenHashMap[PAGES], 0); }

    private LightPages(Long2ObjectOpenHashMap<DataLayer>[] pages, int count) {
        super(0);
        this.pages = pages;
        this.count = count;
    }

    private static int page(long section) { return (int) (section >>> 43) & SIDE | ((int) (section >>> 21) & SIDE) << SIDE_BITS; }

    private Long2ObjectOpenHashMap<DataLayer> written(int at) {
        var page = pages[at];
        if (own[at]) return page;
        own[at] = true;
        return pages[at] = page == null ? new Long2ObjectOpenHashMap<>(FIRST) : page.clone();
    }

    @Override
    public DataLayer get(long section) {
        var page = pages[page(section)];
        return page == null ? null : page.get(section);
    }

    @Override
    public boolean containsKey(long section) {
        var page = pages[page(section)];
        return page != null && page.containsKey(section);
    }

    @Override
    public DataLayer put(long section, DataLayer light) {
        var before = written(page(section)).put(section, light);
        if (before == null) count++;
        return before;
    }

    @Override
    public DataLayer remove(long section) {
        int at = page(section);
        if (!containsKey(section)) return null;
        var page = written(at);
        var before = page.remove(section);
        count--;
        if (page.isEmpty()) {
            pages[at] = null;
            own[at] = false;
        }
        return before;
    }

    @Override
    public LightPages clone() {
        Arrays.fill(own, false);
        return new LightPages(pages.clone(), count);
    }

    @Override
    public void clear() {
        Arrays.fill(pages, null);
        Arrays.fill(own, false);
        count = 0;
    }

    @Override
    public int size() { return count; }

    @Override
    public boolean isEmpty() { return count == 0; }

    private Long2ObjectOpenHashMap<DataLayer> whole() {
        var whole = new Long2ObjectOpenHashMap<DataLayer>(count);
        for (var page : pages) if (page != null) whole.putAll(page);
        return whole;
    }

    // to look through, the game itself never does
    @Override
    public Long2ObjectMap.FastEntrySet<DataLayer> long2ObjectEntrySet() { return whole().long2ObjectEntrySet(); }

    @Override
    public LongSet keySet() { return whole().keySet(); }

    @Override
    public ObjectCollection<DataLayer> values() { return whole().values(); }
}
