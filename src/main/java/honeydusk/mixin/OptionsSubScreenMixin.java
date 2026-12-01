package honeydusk.mixin;

import honeydusk.gui.ParentScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(OptionsSubScreen.class)
abstract class OptionsSubScreenMixin implements ParentScreen {
    @Shadow @Final protected Screen lastScreen;

    @Override public Screen honeydusk$parent() { return lastScreen; }
}