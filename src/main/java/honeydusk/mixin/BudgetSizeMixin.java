package honeydusk.mixin;

import honeydusk.budget.Steady;
import honeydusk.visuals.PostShaders;
import java.util.Optional;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// the images the shaders work on in between are as large as the frame rate allows
@Mixin(PostChain.class)
abstract class BudgetSizeMixin {
    @Shadow @Final private Identifier id;

    @Redirect(method = "addToFrame", at = @At(value = "INVOKE", target = "Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object honeydusk$size(Optional<?> own, Object screen) {
        if (own.isEmpty()) return screen;
        return Steady.size() < 1.0f && own.get() instanceof Integer pixels && PostShaders.world(id) ? (Object) Math.max(16, Math.round(pixels * Steady.size())) : own.get();
    }
}
