package honeydusk.mixin;

import honeydusk.gui.ParentScreen;
import honeydusk.gui.SettingsScreen;
import honeydusk.gui.SodiumSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen honeydusk$settings(Screen screen) {
        if (SettingsScreen.openingGameSettings) return screen;
        if (SodiumSettings.opensFromOptions(screen)) return new SettingsScreen(Minecraft.getInstance().gui.screen());
        if (!(screen instanceof VideoSettingsScreen)) return screen;
        return new SettingsScreen((Object) screen instanceof ParentScreen opened ? opened.honeydusk$parent() : null);
    }
}