package honeydusk.mixin;

import com.mojang.blaze3d.buffers.Std140Builder;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.budget.WorldScale;
import honeydusk.light.DynamicLights;
import honeydusk.visuals.Gusts;
import honeydusk.visuals.SunShadows;

// the game's shared block of shader values carries the carried lights, the sun's shadows, the wind and the size of the world's picture at its end, where the land's shader reads them
@Mixin(GlobalSettingsUniform.class)
abstract class GlobalsLightMixin {
    @Unique private static Vec3 honeydusk$camera;

    @Redirect(method = {"<init>", "update"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;UBO_SIZE:I", opcode = 178))
    // the lights begin on a sixteen-byte step after the game's own values, as the block's layout puts them
    private int honeydusk$size() { return (GlobalSettingsUniform.UBO_SIZE + 15 & ~15) + DynamicLights.EXTRA_BYTES + SunShadows.EXTRA_BYTES + Gusts.EXTRA_BYTES + WorldScale.EXTRA_BYTES; }

    @ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
    private Vec3 honeydusk$camera(Vec3 camera) {
        honeydusk$camera = camera;
        return camera;
    }

    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;get()Ljava/nio/ByteBuffer;"))
    private ByteBuffer honeydusk$lights(Std140Builder block) {
        DynamicLights.write(block, honeydusk$camera);
        SunShadows.write(block, honeydusk$camera);
        Gusts.write(block, honeydusk$camera);
        WorldScale.write(block);
        return block.get();
    }
}
