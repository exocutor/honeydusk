package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// NeoForge has a second method of the name, the star takes both
@Mixin(ItemModelGenerator.class)
abstract class ItemModelGapMixin {
    private static final String CORNER = "Lorg/joml/Vector3f;set(FFF)Lorg/joml/Vector3f;";
    // how far a side grows each way, in sixteenths of a block
    private static final float GROW = 0.004f;
    private static final float MIDDLE = 8.0f;
    // whether the corner being laid out is the far one
    private static final ThreadLocal<boolean[]> FAR = ThreadLocal.withInitial(() -> new boolean[1]);

    private static float grown(float value) {
        if (!HoneyduskOptions.modelGapFix()) return value;
        return FAR.get()[0] ? value + GROW : value - GROW;
    }

    @ModifyArg(require = 0, method = "bakeSideFaces*", at = @At(value = "INVOKE", target = CORNER), index = 0)
    private static float honeydusk$across(float value) { return grown(value); }

    @ModifyArg(require = 0, method = "bakeSideFaces*", at = @At(value = "INVOKE", target = CORNER), index = 1)
    private static float honeydusk$up(float value) { return grown(value); }

    @ModifyArg(require = 0, method = "bakeSideFaces*", at = @At(value = "INVOKE", target = CORNER), index = 2)
    private static float honeydusk$deep(float value) {
        boolean far = value > MIDDLE;
        // the corner after a near one is its far one, and the other way round
        FAR.get()[0] = !far;
        if (!HoneyduskOptions.modelGapFix()) return value;
        return far ? value + GROW : value - GROW;
    }
}