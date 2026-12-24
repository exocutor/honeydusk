package honeydusk.mixin;

import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import honeydusk.render.LandPace;

@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
abstract class WaitingPacketMixin implements LandPace.Waiting {
    @Shadow @Final private Packet<?> packet;

    @Override
    public Packet<?> honeydusk$packet() { return packet; }
}
