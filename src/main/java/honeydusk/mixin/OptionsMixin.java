package honeydusk.mixin;

import honeydusk.Keys;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class OptionsMixin {
    @Shadow @Final @Mutable public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void honeydusk$keys(CallbackInfo info) {
        var own = Keys.all();
        if (Arrays.asList(keyMappings).contains(own[0])) return;
        var all = Arrays.copyOf(keyMappings, keyMappings.length + own.length);
        System.arraycopy(own, 0, all, keyMappings.length, own.length);
        keyMappings = all;
    }
}