package honeydusk.mixin;

import honeydusk.hud.PickupNotes;
import honeydusk.visuals.Crumbs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class PickupMixin {
    // the packet comes by twice, the first time off the game's own thread
    @Inject(require = 0, method = "handleTakeItemEntity", at = @At("HEAD"))
    private void honeydusk$taken(ClientboundTakeItemEntityPacket packet, CallbackInfo info) {
        if (!Minecraft.getInstance().isSameThread()) return;
        PickupNotes.taken(packet.itemId(), packet.playerId(), packet.amount());
        Crumbs.taken(packet.itemId(), packet.playerId(), packet.amount());
    }
}
