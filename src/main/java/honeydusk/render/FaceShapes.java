package honeydusk.render;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.resources.model.geometry.BakedQuad;

// the face shapes a section holds, each with its number. A shape comes round again as the same object, so it is known by that before it is compared
public final class FaceShapes extends Object2IntOpenHashMap<BakedQuad> {
    private BakedQuad[] met = new BakedQuad[128];
    private int[] numbers = new int[128];
    private int count;

    @Override
    public int putIfAbsent(BakedQuad shape, int number) {
        int mask = met.length - 1, slot = slot(shape, mask);
        for (; met[slot] != null; slot = slot + 1 & mask) if (met[slot] == shape) return numbers[slot];
        int known = super.putIfAbsent(shape, number);
        met[slot] = shape;
        numbers[slot] = known == defaultReturnValue() ? number : known;
        if (++count * 2 > met.length) grow();
        return known;
    }

    private void grow() {
        var shapes = met;
        int[] old = numbers;
        met = new BakedQuad[shapes.length * 2];
        numbers = new int[met.length];
        int mask = met.length - 1;
        for (int each = 0; each < shapes.length; each++) {
            if (shapes[each] == null) continue;
            int slot = slot(shapes[each], mask);
            while (met[slot] != null) slot = slot + 1 & mask;
            met[slot] = shapes[each];
            numbers[slot] = old[each];
        }
    }

    private static int slot(BakedQuad shape, int mask) {
        int code = System.identityHashCode(shape) * 0x9E3779B9;
        return (code ^ code >>> 16) & mask;
    }
}
