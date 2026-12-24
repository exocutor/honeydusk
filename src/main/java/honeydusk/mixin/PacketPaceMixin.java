package honeydusk.mixin;

import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.network.PacketProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandPace;

// where another mod has the say already, this one stands aside
@Mixin(PacketProcessor.class)
abstract class PacketPaceMixin {
    // the game's own server has a processor as well
    @Unique private boolean honeydusk$client() { return (Object) this == Minecraft.getInstance().packetProcessor(); }

    @Inject(require = 1, method = "processQueuedPackets", at = @At("HEAD"))
    private void honeydusk$begin(CallbackInfo info) { if (honeydusk$client()) LandPace.begin(); }

    @Redirect(require = 0, method = "processQueuedPackets", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"))
    private boolean honeydusk$enough(Queue<?> packets) {
        var next = packets.peek();
        if (!honeydusk$client()) return next == null;
        // NeoForge queues payloads of its own among the packets
        if (next != null) return next instanceof LandPace.Waiting waiting && LandPace.rests(waiting);
        LandPace.done();
        return true;
    }
}
