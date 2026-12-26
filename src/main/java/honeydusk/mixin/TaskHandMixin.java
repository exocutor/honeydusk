package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.TaskInbox;

@Mixin(SectionRenderDispatcher.class)
abstract class TaskHandMixin {
    @Redirect(require = 1, method = "schedule", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionTaskDynamicQueue;add"))
    private void honeydusk$hand(@Coerce Object queue, @Coerce Object task) { ((TaskInbox) queue).honeydusk$hand(task); }
}
