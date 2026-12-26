package honeydusk.mixin;

import honeydusk.gui.DebugInfo;
import net.minecraft.client.gui.components.debug.DebugEntryFps;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugEntryFps.class)
abstract class DebugFpsMixin {
    @Inject(method = "display", at = @At("TAIL"))
    private void honeydusk$lines(DebugScreenDisplayer displayer, Level level, LevelChunk clientChunk, LevelChunk serverChunk, CallbackInfo info) {
        if (!net.minecraft.client.Minecraft.getInstance().debugEntries.isOverlayVisible()) return;
        for (String line : DebugInfo.lines()) displayer.addLine(line);
    }
}