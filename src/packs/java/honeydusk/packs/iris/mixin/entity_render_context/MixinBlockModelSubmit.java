package honeydusk.packs.iris.mixin.entity_render_context;

import honeydusk.packs.iris.mixinterface.ModelStorage;
import honeydusk.packs.iris.uniforms.CapturedRenderingState;
import honeydusk.packs.iris.vertices.ImmediateState;
import net.minecraft.client.renderer.feature.BlockModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockModelFeatureRenderer.Submit.class)
public class MixinBlockModelSubmit implements ModelStorage {
	@Unique
	private int entityId, beId, itemId;

	@Unique
	private boolean isRenderingBEs;

	@Override
	public void iris$capture() {
		entityId = CapturedRenderingState.INSTANCE.getCurrentRenderedEntity();
		beId = CapturedRenderingState.INSTANCE.getCurrentRenderedBlockEntity();
		itemId = CapturedRenderingState.INSTANCE.getCurrentRenderedItem();
		isRenderingBEs = ImmediateState.isRenderingBEs;
	}

	@Override
	public void iris$set() {
		CapturedRenderingState.INSTANCE.setCurrentEntity(entityId);
		CapturedRenderingState.INSTANCE.setCurrentBlockEntity(beId);
		CapturedRenderingState.INSTANCE.setCurrentRenderedItem(itemId);
	}

	@Override
	public boolean iris$wasBE() {
		return isRenderingBEs;
	}
}
