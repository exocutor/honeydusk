package honeydusk.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.HoneyduskOptions;

// the players' heads in the tab list: as the game decides by the server, always, or never
@Mixin(PlayerTabOverlay.class)
abstract class TabHeadsMixin {
    @Redirect(method = "extractRenderState", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isLocalServer()Z"))
    private boolean honeydusk$headsAtHome(Minecraft game) { return HoneyduskOptions.tabHeads(game.isLocalServer()); }

    @Redirect(method = "extractRenderState", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z"))
    private boolean honeydusk$headsOnline(Connection connection) { return HoneyduskOptions.tabHeads(connection.isEncrypted()); }
}
