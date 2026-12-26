package honeydusk.mixin;

import java.util.function.Consumer;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.LandAgain;

@Mixin(LoadingOverlay.class)
abstract class PacksReadMixin {
    @Redirect(require = 0, method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V", ordinal = 0))
    private void honeydusk$end(Consumer<Object> end, Object fault) { LandAgain.read(() -> end.accept(fault)); }
}
