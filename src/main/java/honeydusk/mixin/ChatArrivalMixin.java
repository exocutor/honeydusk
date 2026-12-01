package honeydusk.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.ChatArrival;

@Mixin(ChatComponent.class)
abstract class ChatArrivalMixin {
    @Inject(require = 0, method = "addMessage", at = @At("HEAD"))
    private void honeydusk$taking(CallbackInfo info) { ChatArrival.taking(true); }

    @Inject(require = 0, method = "addMessage", at = @At("RETURN"))
    private void honeydusk$taken(CallbackInfo info) { ChatArrival.taking(false); }

    @Inject(require = 0, method = "addMessageToDisplayQueue", at = @At("HEAD"))
    private void honeydusk$arrived(GuiMessage message, CallbackInfo info) { ChatArrival.arrived(message.addedTime()); }
}
