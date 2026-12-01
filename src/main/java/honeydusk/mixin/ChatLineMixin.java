package honeydusk.mixin;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.ChatArrival;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
abstract class ChatLineMixin {
    @Inject(require = 0, method = "accept", at = @At("HEAD"))
    private void honeydusk$line(GuiMessage.Line line, int index, float alpha, CallbackInfo info) { ChatArrival.line(line.addedTime()); }
}
