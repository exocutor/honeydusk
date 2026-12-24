package honeydusk.budget;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;

// one frame as the measuring and the steering see it
public final class Budget {
    private Budget() {}

    public static void begin() {
        if (Meter.running()) {
            var slot = Meter.next();
            if (Meter.running()) Timing.begin(slot);
        } else if (HoneyduskOptions.keepFrames() && Minecraft.getInstance().level != null) {
            Timing.begin(null);
        } else {
            Timing.stop();
            Steady.rest();
        }
    }

    public static void end() {
        if (Timing.on()) Timing.end(Meter.running() ? Meter::take : Steady::take);
    }
}
