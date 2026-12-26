package honeydusk.mixin;

import java.util.Deque;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandPace;

// land is built once the light of all chunks around it is in, so a frame takes in as much light as it has time for,
// and counts on what that light costs once it is carried on
@Mixin(ClientLevel.class)
abstract class ChunkLightMixin {
    @Unique private static final double honeydusk$HEED = 0.25;
    @Shadow @Final private Deque<Runnable> lightUpdateQueue;
    @Unique private long honeydusk$begun, honeydusk$takenIn;
    @Unique private int honeydusk$count;
    // carrying light on costs so much for each update, on top of what it costs however few there are
    @Unique private double honeydusk$each, honeydusk$always;

    @Inject(require = 1, method = "pollLightUpdates", at = @At("HEAD"), cancellable = true)
    private void honeydusk$paced(CallbackInfo info) {
        honeydusk$begun = Util.getNanos();
        long room = LandPace.room();
        int count = 0;
        for (Runnable light; count == 0 || Util.getNanos() - honeydusk$begun + count * honeydusk$each < room; count++) {
            if ((light = lightUpdateQueue.poll()) == null) break;
            light.run();
        }
        honeydusk$count = count;
        honeydusk$takenIn = Util.getNanos();
        info.cancel();
    }

    @Inject(require = 1, method = "update", at = @At("RETURN"))
    private void honeydusk$carried(CallbackInfo info) {
        long now = Util.getNanos();
        if (honeydusk$count == 0) return;
        double took = now - honeydusk$takenIn;
        honeydusk$always = honeydusk$always == 0.0 ? took : Math.min(took, honeydusk$always + (took - honeydusk$always) * honeydusk$HEED / honeydusk$count);
        honeydusk$each += (Math.max(0.0, took - honeydusk$always) / honeydusk$count - honeydusk$each) * honeydusk$HEED;
        LandPace.worked(now - honeydusk$begun);
    }
}
