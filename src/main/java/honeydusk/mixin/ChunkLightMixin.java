package honeydusk.mixin;

import java.util.Deque;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandPace;

// land is built once the light of all chunks around it is in, so a frame takes in as much light as it has time for
@Mixin(ClientLevel.class)
abstract class ChunkLightMixin {
    @Unique private static final long honeydusk$ROOM_NANOS = 2_000_000L;
    @Shadow @Final private Deque<Runnable> lightUpdateQueue;

    @Inject(require = 1, method = "pollLightUpdates", at = @At("RETURN"))
    private void honeydusk$more(CallbackInfo info) {
        if (LandPace.resting()) return;
        long end = System.nanoTime() + honeydusk$ROOM_NANOS;
        for (Runnable light; System.nanoTime() < end && (light = lightUpdateQueue.poll()) != null; ) light.run();
    }
}
