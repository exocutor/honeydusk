package honeydusk.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.lighting.BlockLightSectionStorage;
import net.minecraft.world.level.lighting.SkyLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.LightPages;

@Mixin({BlockLightSectionStorage.class, SkyLightSectionStorage.class})
abstract class LightPagesMixin {
    @Redirect(require = 0, method = "<init>", at = @At(value = "NEW", target = "it/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap"))
    private static Long2ObjectOpenHashMap<?> honeydusk$pages() { return new LightPages(); }
}
