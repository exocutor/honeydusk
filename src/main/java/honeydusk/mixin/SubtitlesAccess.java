package honeydusk.mixin;

import java.util.List;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SubtitleOverlay.class)
public interface SubtitlesAccess {
    @Accessor("audibleSubtitles")
    List<?> honeydusk$audible();
}
