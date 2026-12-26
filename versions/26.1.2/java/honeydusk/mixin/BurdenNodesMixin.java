package honeydusk.mixin;

import honeydusk.burden.Bearer;
import honeydusk.burden.Ledger;
import honeydusk.burden.Thing;
import net.minecraft.client.renderer.SubmitNodeStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Unique;

@Mixin({SubmitNodeStorage.BlockModelSubmit.class, SubmitNodeStorage.CustomGeometrySubmit.class, SubmitNodeStorage.FlameSubmit.class, SubmitNodeStorage.ItemSubmit.class, SubmitNodeStorage.LeashSubmit.class,
        SubmitNodeStorage.ModelPartSubmit.class, SubmitNodeStorage.ModelSubmit.class, SubmitNodeStorage.MovingBlockSubmit.class, SubmitNodeStorage.NameTagSubmit.class, SubmitNodeStorage.ShadowSubmit.class,
        SubmitNodeStorage.TextSubmit.class})
abstract class BurdenNodesMixin implements Bearer {
    @Unique private Thing honeydusk$thing;

    @Override public Thing honeydusk$thing() { return honeydusk$thing; }

    @Override public void honeydusk$thing(Thing thing) { honeydusk$thing = thing; }

    @Inject(require = 0, method = "<init>", at = @At("RETURN"))
    private void honeydusk$note(CallbackInfo info) { if (Ledger.fine) Ledger.note(this); }
}
