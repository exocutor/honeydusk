package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(SubmitNodeCollection.class)
abstract class EntityPaceCollectMixin {
    @Inject(require = 1, method = "submitModel", at = @At("HEAD"), cancellable = true)
    private void honeydusk$model(Model<?> model, Object state, PoseStack stack, RenderType type, int light, int overlay, int color, TextureAtlasSprite sprite,
                                 int outline, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfo info) {
        if (EntityPace.model((SubmitNodeCollection) (Object) this, model, state, stack, type, light, overlay, color, sprite, outline, breaking)) info.cancel();
    }

    @Inject(require = 1, method = "submitItem", at = @At("HEAD"), cancellable = true)
    private void honeydusk$item(PoseStack stack, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads,
                                ItemStackRenderState.FoilType foil, CallbackInfo info) {
        if (EntityPace.item((SubmitNodeCollection) (Object) this, stack, context, light, overlay, outline, tints, quads, foil)) info.cancel();
    }

    @Inject(require = 1, method = "submitBlockModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;Ljava/util/List;[IIII)V", at = @At("HEAD"), cancellable = true)
    private void honeydusk$block(PoseStack stack, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline, CallbackInfo info) {
        if (EntityPace.block((SubmitNodeCollection) (Object) this, stack, type, parts, tints, light, overlay, outline)) info.cancel();
    }

    @Inject(require = 1, method = "submitShadow", at = @At("HEAD"))
    private void honeydusk$shadow(PoseStack stack, float radius, List<EntityRenderState.ShadowPiece> pieces, CallbackInfo info) {
        EntityPace.shadow((SubmitNodeCollection) (Object) this, stack, radius, pieces);
    }

    @Inject(require = 1, method = {"submitNameTag", "submitText", "submitFlame", "submitLeash", "submitModelPart", "submitMovingBlock",
            "submitBreakingBlockModel", "submitCustomGeometry", "submitParticleGroup"}, at = @At("HEAD"))
    private void honeydusk$other(CallbackInfo info) {
        EntityPace.other();
    }
}
