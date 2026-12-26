package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// a step into the next chunk moves the columns it leaves behind, all the others stand where they are and are not looked at
@Mixin(ViewArea.class)
abstract class SectionRingMixin {
    @Shadow @Final protected LevelRenderer levelRenderer;
    @Shadow @Final protected Level level;
    @Shadow protected int sectionGridSizeX, sectionGridSizeY, sectionGridSizeZ;
    @Shadow private int viewDistance;
    @Shadow private SectionPos cameraSectionPos;
    @Shadow public RenderSection[] sections;

    @Inject(require = 0, method = "repositionCamera", at = @At("HEAD"), cancellable = true)
    private void honeydusk$step(SectionPos center, CallbackInfo info) {
        int wide = sectionGridSizeX, high = sectionGridSizeY, minY = level.getMinSectionY(), lowX = center.x() - viewDistance, lowZ = center.z() - viewDistance;
        for (int gridZ = 0; gridZ < sectionGridSizeZ; gridZ++) {
            int z = lowZ + Math.floorMod(gridZ - lowZ, sectionGridSizeZ);
            for (int gridX = 0; gridX < wide; gridX++) {
                int x = lowX + Math.floorMod(gridX - lowX, wide);
                if (sections[gridZ * high * wide + gridX].getSectionNode() == SectionPos.asLong(x, minY, z)) continue;
                for (int gridY = 0; gridY < high; gridY++) sections[(gridZ * high + gridY) * wide + gridX].setSectionNode(SectionPos.asLong(x, minY + gridY, z));
            }
        }
        cameraSectionPos = center;
        levelRenderer.getSectionOcclusionGraph().invalidate();
        info.cancel();
    }
}
