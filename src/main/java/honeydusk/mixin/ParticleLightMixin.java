package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import honeydusk.render.LightSpots;
import honeydusk.render.OpenAir;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Particle.class)
abstract class ParticleLightMixin {
    @Shadow @Final protected ClientLevel level;
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;

    @Inject(require = 0, method = "getLightCoords", at = @At("HEAD"), cancellable = true)
    private void honeydusk$light(float partialTicks, CallbackInfoReturnable<Integer> info) {
        if (!HoneyduskOptions.terrainBatching()) return;
        info.setReturnValue(LightSpots.at(level, x, y, z));
    }

    @Redirect(require = 0, method = "move", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;collideBoundingBox(Lnet/minecraft/world/phys/shapes/CollisionContext;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 honeydusk$way(CollisionContext source, Vec3 way, AABB box, Level level, List<VoxelShape> others) {
        return HoneyduskOptions.terrainBatching() && OpenAir.free(level, box, way) ? way : Entity.collideBoundingBox(source, way, box, level, others);
    }
}
