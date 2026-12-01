package honeydusk.render;

import java.util.IdentityHashMap;
import java.util.function.Supplier;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

public final class ItemBounds {
    public interface Layer {
        Supplier<Vector3fc[]> honeydusk$extents();

        Object honeydusk$transform();

        Matrix4fc honeydusk$local();
    }

    private record Kept(Object transform, boolean leftHand, AABB box) {}

    private static final IdentityHashMap<Vector3fc[], Kept> BOXES = new IdentityHashMap<>();

    private ItemBounds() {}

    public static Vector3fc[] corners(Object[] layers, int count) {
        if (count != 1 || !(layers[0] instanceof Layer layer) || (layer.honeydusk$local().properties() & Matrix4fc.PROPERTY_IDENTITY) == 0) return null;
        return layer.honeydusk$extents().get();
    }

    public static AABB kept(Vector3fc[] corners, Object[] layers, boolean leftHand) {
        var kept = BOXES.get(corners);
        return kept != null && kept.leftHand == leftHand && kept.transform == ((Layer) layers[0]).honeydusk$transform() ? kept.box : null;
    }

    public static void keep(Vector3fc[] corners, Object[] layers, boolean leftHand, AABB box) {
        if (BOXES.size() > 8192) BOXES.clear();
        BOXES.put(corners, new Kept(((Layer) layers[0]).honeydusk$transform(), leftHand, box));
    }
}