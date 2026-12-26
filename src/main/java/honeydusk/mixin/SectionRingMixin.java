package honeydusk.mixin;

import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// a step into the next chunk moves the columns it leaves behind, all the others stand where they are and are not looked at
@Mixin(RotatingSectionStorage.class)
abstract class SectionRingMixin {
    @Shadow @Final private int radius, minY, sectionGridSizeY, sectionGridSizeXZ;
    @Shadow private SectionPos centerSectionPos;
    @Unique private RotatingSectionStorage.Value[] honeydusk$places;

    @Inject(require = 0, method = "repositionCenter", at = @At("HEAD"), cancellable = true)
    private void honeydusk$step(SectionPos center, CallbackInfoReturnable<Boolean> moved) {
        if (center.equals(centerSectionPos)) return;
        if (honeydusk$places == null) {
            var self = (RotatingSectionStorage<?>) (Object) this;
            var places = new RotatingSectionStorage.Value[self.size()];
            int[] at = {0};
            self.forEach(place -> places[at[0]++] = place);
            honeydusk$places = places;
        }
        int wide = sectionGridSizeXZ, high = sectionGridSizeY, lowX = center.x() - radius, lowZ = center.z() - radius;
        for (int gridZ = 0; gridZ < wide; gridZ++) {
            int z = lowZ + Math.floorMod(gridZ - lowZ, wide);
            for (int gridX = 0; gridX < wide; gridX++) {
                int x = lowX + Math.floorMod(gridX - lowX, wide);
                if (honeydusk$places[gridZ * high * wide + gridX].getSectionNode() == SectionPos.asLong(x, minY, z)) continue;
                for (int gridY = 0; gridY < high; gridY++) honeydusk$places[(gridZ * high + gridY) * wide + gridX].setSectionNode(SectionPos.asLong(x, minY + gridY, z));
            }
        }
        centerSectionPos = center;
        moved.setReturnValue(true);
    }
}
