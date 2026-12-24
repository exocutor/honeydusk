package honeydusk.mixin;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.HoneyduskOptions;

// the players' heads in the tab list: as the game decides by the server, always, or never
@Mixin(PlayerTabOverlay.class)
abstract class TabHeadsMixin {
    @Redirect(method = "extractRenderState", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z"))
    private boolean honeydusk$heads(ClientPacketListener connection) { return HoneyduskOptions.tabHeads(connection.onlineMode()); }
}
