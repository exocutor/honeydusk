package honeydusk.hud;

import honeydusk.HoneyduskOptions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;

// a picture at the foot of an item's tooltip, where it leaves the lines of servers and packs as they were laid out
public interface Peek extends TooltipComponent, ClientTooltipComponent {
    static Peek of(ItemStack stack) {
        if (HoneyduskOptions.peekFood()) {
            var food = stack.get(DataComponents.FOOD);
            if (food != null) return new FoodPeek(food);
        }
        if (HoneyduskOptions.peekMap()) {
            var id = stack.get(DataComponents.MAP_ID);
            var level = Minecraft.getInstance().level;
            // a map is known once it was in the player's own hands
            var map = id == null || level == null ? null : MapItem.getSavedData(id, level);
            if (map != null) return new MapPeek(id, map);
        }
        return null;
    }

    static List<ClientTooltipComponent> last(List<ClientTooltipComponent> parts) {
        Peek peek = null;
        boolean fed = false;
        for (var part : parts) {
            if (part instanceof Peek found) peek = found;
            // AppleSkin's own rows of hunger and saturation
            else fed |= part.getClass().getName().startsWith("squeek.appleskin.");
        }
        if (peek == null) return parts;
        var ordered = new ArrayList<>(parts);
        ordered.remove(peek);
        if (!fed || !(peek instanceof FoodPeek)) ordered.add(peek);
        return ordered;
    }
}
