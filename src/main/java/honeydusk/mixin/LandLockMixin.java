package honeydusk.mixin;

import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.LandLock;

@Mixin(SectionRenderDispatcher.class)
abstract class LandLockMixin {
    @Redirect(require = 1, method = "<init>", at = @At(value = "NEW", target = "java/util/concurrent/locks/ReentrantLock"))
    private ReentrantLock honeydusk$lock() { return new LandLock(); }
}
