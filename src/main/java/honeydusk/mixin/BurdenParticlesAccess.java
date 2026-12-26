package honeydusk.mixin;

import honeydusk.burden.Ground;
import java.util.Map;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ParticleEngine.class)
abstract class BurdenParticlesAccess implements Ground.Groups {
    @Shadow @Final private Map<ParticleRenderType, ParticleGroup<?>> particles;

    @Override public Map<?, ParticleGroup<?>> honeydusk$groups() { return particles; }
}
