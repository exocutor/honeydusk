package honeydusk.render;

import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import honeydusk.IrisPacks;

// a look that goes into the land's meshes changes on the land that stands: every section keeps its mesh until the next one is ready
public final class LandAgain {
    private static boolean asked, whole = true, moved;
    private static Map<Identifier, TextureAtlasSprite> pictures;

    private LandAgain() {}

    public static void ask() { onLand(() -> Minecraft.getInstance().levelExtractor.allChanged()); }

    // the game has read its packs again and ends with asking for the land
    public static void read(Runnable end) {
        if (moved) end.run();
        else onLand(end);
        moved = false;
    }

    private static void onLand(Runnable change) {
        // a shader pack may have the land's buffers cut in another way
        asked = !IrisPacks.on();
        try {
            change.run();
        } finally {
            asked = false;
        }
    }

    // the block pictures have been laid out in their atlas. A mesh holds their places and fits for as long as none has moved
    public static void laid(Map<Identifier, TextureAtlasSprite> next) {
        moved |= pictures != null && !samePlaces(pictures, next);
        pictures = next;
    }

    private static boolean samePlaces(Map<Identifier, TextureAtlasSprite> some, Map<Identifier, TextureAtlasSprite> others) {
        if (some.size() != others.size()) return false;
        for (var entry : some.entrySet()) {
            var one = entry.getValue();
            var other = others.get(entry.getKey());
            if (other == null || one.getU0() != other.getU0() || one.getU1() != other.getU1() || one.getV0() != other.getV0() || one.getV1() != other.getV1()) return false;
        }
        return true;
    }

    // another world, another distance or pictures in other places start the land from nothing
    public static void called() { whole |= !asked; }

    public static boolean stays() {
        boolean stays = !whole;
        whole = false;
        return stays;
    }
}
