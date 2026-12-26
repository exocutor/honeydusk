package honeydusk.burden;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

// things of one sort that stand together
final class Place {
    // the kinds found here, the costliest first
    final List<Kind> kinds = new ArrayList<>(4);
    Kind.Family family;
    int count;
    // milliseconds a frame
    double processor, card;
    double minX, minY, minZ, maxX, maxY, maxZ, x, y, z;
    final ArrayList<Thing> things = new ArrayList<>();

    String words() {
        if (kinds.isEmpty()) return "";
        return kinds.size() == 1 ? kinds.get(0).words() : kinds.get(0).words() + " + " + kinds.get(1).words();
    }

    ItemStack picture() { return kinds.isEmpty() ? ItemStack.EMPTY : kinds.get(0).picture; }

    // whether its figures are worked out from how much of it there is

    // goes on as this place with what was found anew
    void take(Place found) {
        kinds.clear();
        kinds.addAll(found.kinds);
        family = found.family;
        count = found.count;
        processor = found.processor;
        card = found.card;
        minX = found.minX;
        minY = found.minY;
        minZ = found.minZ;
        maxX = found.maxX;
        maxY = found.maxY;
        maxZ = found.maxZ;
        x = found.x;
        y = found.y;
        z = found.z;
        things.clear();
        things.addAll(found.things);
    }

    double cost(boolean onCard) { return onCard ? card : processor; }
}
