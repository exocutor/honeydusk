package honeydusk.mixin;

import honeydusk.burden.Ground;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleGroup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ParticleGroup.class)
abstract class BurdenParticleGroupAccess implements Ground.Particles {
    @Shadow @Final protected Queue<? extends Particle> particles;

    @Override public Queue<? extends Particle> honeydusk$particles() { return particles; }
}
