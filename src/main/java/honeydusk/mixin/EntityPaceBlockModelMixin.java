package honeydusk.mixin;

import honeydusk.render.EntityPace;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.feature.BlockModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockModelFeatureRenderer.class)
abstract class EntityPaceBlockModelMixin {
    @ModifyVariable(require = 1, method = "buildGroup", at = @At("HEAD"), argsOnly = true)
    private List<BlockModelFeatureRenderer.Submit> honeydusk$write(List<BlockModelFeatureRenderer.Submit> submits) {
        ArrayList<BlockModelFeatureRenderer.Submit> others = null;
        for (int at = 0, count = submits.size(); at < count; at++) {
            var submit = submits.get(at);
            var share = EntityPace.share(submit);
            if (share == null) {
                if (others != null) others.add(submit);
                continue;
            }
            if (others == null) others = new ArrayList<>(submits.subList(0, at));
            EntityPace.block(submit, share);
        }
        return others == null ? submits : others;
    }
}
