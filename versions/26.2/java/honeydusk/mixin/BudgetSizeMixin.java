package honeydusk.mixin;

import honeydusk.budget.Steady;
import honeydusk.visuals.PostShaders;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// the images the shaders work on in between are as large as the frame rate allows
@Mixin(PostChain.class)
abstract class BudgetSizeMixin {
    @Unique private boolean honeydusk$world;

    @Inject(method = "load", at = @At("RETURN"))
    private static void honeydusk$named(PostChainConfig config, TextureManager textures, Set<Identifier> targets, Identifier id, Projection projection, ProjectionMatrixBuffer buffer,
                                        CallbackInfoReturnable<PostChain> made) {
        ((BudgetSizeMixin) (Object) made.getReturnValue()).honeydusk$world = PostShaders.world(id);
    }

    @Redirect(method = "addToFrame", at = @At(value = "INVOKE", target = "Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object honeydusk$size(Optional<?> own, Object screen) {
        if (own.isEmpty()) return screen;
        return Steady.size() < 1.0f && own.get() instanceof Integer pixels && honeydusk$world ? (Object) Math.max(16, Math.round(pixels * Steady.size())) : own.get();
    }
}
