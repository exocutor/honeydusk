package honeydusk;

import com.mojang.blaze3d.platform.InputConstants;
import honeydusk.visuals.Zoom;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Keys {
    // Honeydusk's own heading in the controls screen
    private static final KeyMapping.Category OWN = KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("honeydusk", "keys"));
    private static KeyMapping shaders, zoom, catEyes;

    private Keys() {}

    public static KeyMapping[] all() {
        if (shaders == null) {
            shaders = new KeyMapping("key.honeydusk.shaders", InputConstants.KEY_F8, OWN);
            zoom = new KeyMapping("key.honeydusk.zoom", InputConstants.KEY_C, OWN);
            catEyes = new KeyMapping("key.honeydusk.cat_eyes", InputConstants.KEY_G, OWN);
        }
        return new KeyMapping[] {shaders, zoom, catEyes};
    }

    public static String switchKey() { return shaders == null ? "" : shaders.getTranslatedKeyMessage().getString(); }

    public static boolean zooming() { return zoom != null && zoom.isDown(); }

    public static void tick(Minecraft game) {
        if (shaders == null) return;
        Zoom.tick(game);
        boolean glanced = false;
        while (catEyes.consumeClick()) glanced = !glanced;
        if (glanced && game.player != null) {
            boolean lit = !HoneyduskOptions.get("cat-eyes");
            HoneyduskOptions.set("cat-eyes", lit);
            HoneyduskOptions.save();
            tell(game, lit ? "honeydusk.cat_eyes.on" : "honeydusk.cat_eyes.off");
        }
        boolean pressed = false;
        while (shaders.consumeClick()) pressed = !pressed;
        var player = game.player;
        if (!pressed || player == null) return;
        boolean on = !HoneyduskOptions.visuals();
        HoneyduskOptions.set("visuals", on);
        HoneyduskOptions.save();
        // what the visuals put into the land's meshes goes in or out as the land is meshed again
        game.levelExtractor.allChanged();
        tell(game, on ? "honeydusk.visuals.on" : "honeydusk.visuals.off");
    }

    private static void tell(Minecraft game, String words) {
        var player = game.player;
        Component text = Component.literal(Words.say(words));
        player.sendOverlayMessage(text);
    }
}
