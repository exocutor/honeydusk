package honeydusk.mixin;

import honeydusk.gui.ParentScreen;
import honeydusk.gui.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
abstract class GuiMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen honeydusk$settings(Screen screen) {
        if (!(screen instanceof VideoSettingsScreen) || SettingsScreen.openingGameSettings) return screen;
        return new SettingsScreen((Object) screen instanceof ParentScreen opened ? opened.honeydusk$parent() : null);
    }
}