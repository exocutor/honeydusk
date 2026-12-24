package honeydusk.mixin;

import honeydusk.render.SkySight;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DataLayer.class)
abstract class DataLayerSkyMixin implements SkySight.Light {
    @Unique private int honeydusk$sky;

    @Override public int honeydusk$sky() { return honeydusk$sky; }

    @Override public void honeydusk$sky(int sky) { honeydusk$sky = sky; }
}
