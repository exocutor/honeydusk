package honeydusk.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.light.LightVolume;
import honeydusk.visuals.PostShaders;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow @Final private List<PostChain> appliedPostEffects;

    @ModifyVariable(method = "preparePostEffects", at = @At("HEAD"), argsOnly = true)
    private List<Identifier> honeydusk$request(List<Identifier> requested) {
        boolean wanted = PostShaders.wanted() && !PostShaders.BEFORE_HAND;
        if (wanted) honeydusk.visuals.PostShaders.prepare();
        Identifier effect = PostShaders.effect();
        if (wanted == requested.contains(effect)) return requested;
        // the game's list may be a fixed one, so the effect goes into a list of its own
        var effects = new ArrayList<>(requested);
        if (wanted) effects.add(0, effect);
        else effects.remove(effect);
        return effects;
    }

    @Inject(method = "applyPostEffects", at = @At("HEAD"))
    private void honeydusk$frame(CallbackInfo info) {
        for (var chain : appliedPostEffects) {
            if (PostShaders.ours(chain.id())) PostShaders.feed(chain);
        }
    }
}
