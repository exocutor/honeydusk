package honeydusk;

import com.mojang.blaze3d.platform.InputConstants;
import honeydusk.render.LandAgain;
import honeydusk.visuals.Zoom;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class Keys {
    // Honeydusk's own heading in the controls screen
    private static final KeyMapping.Category OWN = KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("honeydusk", "keys"));
    private static KeyMapping shaders, zoom, catEyes, photo, frames;

    private Keys() {}

    public static KeyMapping[] all() {
        if (shaders == null) {
            shaders = new KeyMapping("key.honeydusk.shaders", InputConstants.KEY_F8, OWN);
            zoom = new KeyMapping("key.honeydusk.zoom", InputConstants.KEY_C, OWN);
            catEyes = new KeyMapping("key.honeydusk.cat_eyes", InputConstants.UNKNOWN.getValue(), OWN);
            photo = new KeyMapping("key.honeydusk.photo", InputConstants.KEY_F7, OWN);
            frames = new KeyMapping("key.honeydusk.frames", InputConstants.UNKNOWN.getValue(), OWN);
        }
        return new KeyMapping[] {shaders, zoom, catEyes, photo, frames};
    }

    public static String switchKey() { return shaders == null ? "" : shaders.getTranslatedKeyMessage().getString(); }

    public static String photoKey() { return photo == null ? "F7" : photo.getTranslatedKeyMessage().getString(); }

    public static boolean zooming() { return zoom != null && zoom.isDown(); }

    public static boolean photo(net.minecraft.client.input.KeyEvent event) { return photo != null && photo.matches(event); }

    public static void tick(Minecraft game) {
        if (shaders == null) return;
        Zoom.tick(game);
        boolean glanced = false;
        while (catEyes.consumeClick()) glanced = !glanced;
        if (glanced && game.player != null) {
            boolean lit = !HoneyduskOptions.get("cat-eyes");
            HoneyduskOptions.set("cat-eyes", lit);
            HoneyduskOptions.save();
            honeydusk.gui.Notice.show(Words.say("key.honeydusk.cat_eyes"), lit);
        }
        boolean framed = false;
        while (photo.consumeClick()) framed = true;
        if (framed && game.player != null) honeydusk.photo.PhotoMode.press(game);
        boolean asked = false;
        while (frames.consumeClick()) asked = !asked;
        if (asked && game.player != null) honeydusk.burden.Burden.show(!honeydusk.burden.Burden.on());
        boolean pressed = false;
        while (shaders.consumeClick()) pressed = !pressed;
        var player = game.player;
        if (!pressed || player == null) return;
        boolean on = !HoneyduskOptions.visuals();
        HoneyduskOptions.set("visuals", on);
        HoneyduskOptions.save();
        // what the visuals put into the land's meshes goes in or out as the land is meshed again
        LandAgain.ask();
        honeydusk.gui.Notice.show(Words.say("honeydusk.screen.visuals"), on);
    }
}
