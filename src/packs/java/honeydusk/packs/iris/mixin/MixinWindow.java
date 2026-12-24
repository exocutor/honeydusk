package honeydusk.packs.iris.mixin;

import com.mojang.renderpearl.backend.opengl.GlBackend;
import honeydusk.packs.iris.Iris;
import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(value = GlBackend.class, priority = 1010)
public class MixinWindow {
	@Inject(method = "createWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_CreateWindow(Ljava/lang/CharSequence;IIJ)J"))
	private void iris$enableDebugContext(String title, int width, int height, long flags, CallbackInfoReturnable<Long> cir) {
		if (Iris.getIrisConfig().areDebugOptionsEnabled()) {
			SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_DEBUG_FLAG, 1);
			SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_NO_ERROR, 0);
			Iris.logger.info("OpenGL debug context activated.");
		}
	}
}
