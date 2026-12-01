package honeydusk.mixin;

import com.mojang.blaze3d.platform.cursor.CursorType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CursorType.class)
public interface CursorTypeInvoker {
    @Invoker("<init>")
    static CursorType honeydusk$make(String name, long handle) { throw new AssertionError(); }
}
