package honeydusk.packs.iris.pipeline;

import honeydusk.packs.PackState;
import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.shaderpack.materialmap.NamespacedId;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import honeydusk.packs.iris.uniforms.SystemTimeUniforms;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public class PipelineManager {
	private final Function<NamespacedId, WorldRenderingPipeline> pipelineFactory;
	private final Map<NamespacedId, WorldRenderingPipeline> pipelinesPerDimension = new HashMap<>();
	private WorldRenderingPipeline pipeline = new VanillaRenderingPipeline();

	public PipelineManager(Function<NamespacedId, WorldRenderingPipeline> pipelineFactory) {
		this.pipelineFactory = pipelineFactory;
	}

	public WorldRenderingPipeline preparePipeline(NamespacedId currentDimension) {
		if (!pipelinesPerDimension.containsKey(currentDimension)) {
			SystemTimeUniforms.COUNTER.reset();
			SystemTimeUniforms.TIMER.reset();

			Iris.logger.info("Creating pipeline for dimension {}", currentDimension);
			pipeline = pipelineFactory.apply(currentDimension);
			pipelinesPerDimension.put(currentDimension, pipeline);

			if (WorldRenderingSettings.INSTANCE.isReloadRequired()) {
				if (Minecraft.getInstance().levelExtractor != null) {
					Minecraft.getInstance().levelExtractor.allChanged();
					// the land of this frame may still be laid out the other way
					Minecraft.getInstance().levelRenderer.clearVisibleSections();
				}

				WorldRenderingSettings.INSTANCE.clearReloadRequired();
			}
		} else {
			pipeline = pipelinesPerDimension.get(currentDimension);
		}

		PackState.drawing = pipeline instanceof IrisRenderingPipeline;
		return pipeline;
	}

	@Nullable
	public WorldRenderingPipeline getPipelineNullable() {
		return pipeline;
	}

	public Optional<WorldRenderingPipeline> getPipeline() {
		return Optional.ofNullable(pipeline);
	}

	/**
	 * Destroys all the current pipelines.
	 *
	 * <p>This method is <b>EXTREMELY DANGEROUS!</b> It is a huge potential source of hard-to-trace inconsistencies
	 * in program state. You must make sure that you <i>immediately</i> re-prepare the pipeline after destroying
	 * it to prevent the program from falling into an inconsistent state.</p>
	 *
	 * <p>In particular, </p>
	 *
	 * @see <a href="https://github.com/IrisShaders/Iris/issues/1330">this GitHub issue</a>
	 */
	public void destroyPipeline() {
		pipelinesPerDimension.forEach((dimensionId, pipeline) -> {
			Iris.logger.info("Destroying pipeline {}", dimensionId);
			Iris.getRenderBackend().resetBindings();
			pipeline.destroy();
		});

		pipelinesPerDimension.clear();
		pipeline = null;
		PackState.drawing = false;
	}

}
