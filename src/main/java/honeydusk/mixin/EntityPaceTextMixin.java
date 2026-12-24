package honeydusk.mixin;

import honeydusk.render.EntityPace;
import honeydusk.render.PosedText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextFeatureRenderer.class)
abstract class EntityPaceTextMixin extends RenderTypeFeatureRenderer<TextFeatureRenderer.Submit> {
    @ModifyVariable(require = 1, method = "buildGroup", at = @At("HEAD"), argsOnly = true)
    private List<TextFeatureRenderer.Submit> honeydusk$write(List<TextFeatureRenderer.Submit> submits, FeatureFrameContext context) {
        ArrayList<TextFeatureRenderer.Submit> others = null;
        for (int at = 0, count = submits.size(); at < count; at++) {
            var submit = submits.get(at);
            var share = EntityPace.share(submit);
            if (share == null) {
                if (others != null) others.add(submit);
                continue;
            }
            if (others == null) others = new ArrayList<>(submits.subList(0, at));
            PosedText.take(context.font(), submit, share, this::getVertexBuilder);
        }
        return others == null ? submits : others;
    }
}
