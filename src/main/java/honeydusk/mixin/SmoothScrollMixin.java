package honeydusk.mixin;

import honeydusk.Clock;
import honeydusk.HoneyduskOptions;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// the wheel sends a list to a place and the list glides there
@Mixin(AbstractScrollArea.class)
abstract class SmoothScrollMixin {
    @Shadow private double scrollAmount;
    @Unique private double honeydusk$goal = Double.NaN;
    @Unique private boolean honeydusk$gliding;
    @Unique private long honeydusk$last;
    // when the list last drew its bar, one that draws a bar of its own is left alone
    @Unique private long honeydusk$drawn;

    @Shadow public abstract void setScrollAmount(double amount);
    @Shadow public abstract int maxScrollAmount();
    @Shadow protected abstract boolean scrollable();
    @Shadow protected abstract double scrollRate();

    @Inject(require = 0, method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void honeydusk$wheel(double x, double y, double across, double down, CallbackInfoReturnable<Boolean> info) {
        if (!HoneyduskOptions.smoothScroll() || !scrollable() || Clock.nanos() - honeydusk$drawn > 200_000_000L) return;
        double from = Double.isNaN(honeydusk$goal) ? scrollAmount : honeydusk$goal;
        if (Double.isNaN(honeydusk$goal)) honeydusk$last = Clock.nanos();
        honeydusk$goal = Math.max(0.0, Math.min(maxScrollAmount(), from - down * scrollRate()));
        info.setReturnValue(true);
    }

    @Inject(require = 0, method = "extractScrollbar", at = @At("HEAD"))
    private void honeydusk$rolled(GuiGraphicsExtractor graphics, CallbackInfo info) {
        long now = Clock.nanos();
        honeydusk$drawn = now;
        if (Double.isNaN(honeydusk$goal)) return;
        double passed = Math.max(0.0, Math.min(0.1, (now - honeydusk$last) / 1.0e9)), goal = Math.min(honeydusk$goal, maxScrollAmount());
        honeydusk$last = now;
        double next = goal + (scrollAmount - goal) * Math.exp(-passed * 15.0);
        boolean there = Math.abs(goal - next) < 0.3;
        honeydusk$gliding = true;
        setScrollAmount(there ? goal : next);
        honeydusk$gliding = false;
        if (there) honeydusk$goal = Double.NaN;
    }

    // a drag of the bar or a jump to an entry takes over from the glide
    @Inject(require = 0, method = "setScrollAmount", at = @At("HEAD"))
    private void honeydusk$moved(double amount, CallbackInfo info) {
        if (!honeydusk$gliding && amount != scrollAmount) honeydusk$goal = Double.NaN;
    }
}
