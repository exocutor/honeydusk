package honeydusk.mixin;

import honeydusk.gui.WindowPop;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// a creature shown in a window is drawn past the pose, so its frame grows with the window by itself
@Mixin(GuiGraphicsExtractor.class)
abstract class WindowFigureMixin {
    @ModifyVariable(require = 0, method = "entity", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float honeydusk$size(float size) { return WindowPop.size(size); }

    @ModifyVariable(require = 0, method = "entity", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int honeydusk$left(int x) { return WindowPop.x(x); }

    @ModifyVariable(require = 0, method = "entity", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int honeydusk$top(int y) { return WindowPop.y(y); }

    @ModifyVariable(require = 0, method = "entity", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int honeydusk$right(int x) { return WindowPop.x(x); }

    @ModifyVariable(require = 0, method = "entity", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private int honeydusk$bottom(int y) { return WindowPop.y(y); }
}
