package honeydusk.packs.iris.layer;

import honeydusk.packs.iris.shaderpack.materialmap.NamespacedId;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import honeydusk.packs.iris.uniforms.CapturedRenderingState;

public class LightningRenderStateShard implements RenderingWrapper {
	public static final LightningRenderStateShard INSTANCE = new LightningRenderStateShard();
	private static final NamespacedId LIGHT = new NamespacedId("minecraft", "lightning_bolt");
	private static int backupValue = 0;

	public LightningRenderStateShard() {

	}

	@Override
	public void setup() {
		if (WorldRenderingSettings.INSTANCE.getEntityIds() != null) {
			backupValue = CapturedRenderingState.INSTANCE.getCurrentRenderedEntity();
			CapturedRenderingState.INSTANCE.setCurrentEntity(WorldRenderingSettings.INSTANCE.getEntityIds().applyAsInt(LIGHT));
			GbufferPrograms.runFallbackEntityListener();
		}
	}

	@Override
	public void clear() {
		if (WorldRenderingSettings.INSTANCE.getEntityIds() != null) {
			CapturedRenderingState.INSTANCE.setCurrentEntity(backupValue);
			backupValue = 0;
			GbufferPrograms.runFallbackEntityListener();
		}
	}
}
