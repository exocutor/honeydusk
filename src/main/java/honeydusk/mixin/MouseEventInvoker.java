package honeydusk.mixin;

import com.mojang.blaze3d.platform.SDLEventHandler;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SDLEventHandler.class)
public interface MouseEventInvoker {
    @Invoker("handleMouseMotionEvent")
    void honeydusk$moved(SDL_Event event);
}
