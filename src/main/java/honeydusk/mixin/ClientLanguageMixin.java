package honeydusk.mixin;

import honeydusk.Words;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
    @Inject(method = "getOrDefault", at = @At("HEAD"), cancellable = true)
    private void honeydusk$words(String key, String fallback, CallbackInfoReturnable<String> text) {
        if (!key.startsWith("key.honeydusk.") && !key.startsWith("key.category.honeydusk.") && !key.startsWith("honeydusk.")) return;
        String words = Words.find(key);
        if (words != null) text.setReturnValue(words);
    }
}