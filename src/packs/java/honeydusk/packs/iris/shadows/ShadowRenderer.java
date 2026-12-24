package honeydusk.packs.iris.shadows;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import honeydusk.packs.PackState;
import honeydusk.packs.land.LightLand;
import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gl.GLDebug;
import honeydusk.packs.iris.gl.IrisRenderSystem;
import honeydusk.packs.iris.gui.debug.IrisDebugEntry;
import honeydusk.packs.iris.gui.option.IrisVideoSettings;
import honeydusk.packs.iris.mixin.LevelRendererAccessor;
import honeydusk.packs.iris.pipeline.IrisRenderingPipeline;
import honeydusk.packs.iris.pipeline.WorldRenderingPhase;
import honeydusk.packs.iris.shaderpack.programs.ProgramSource;
import honeydusk.packs.iris.shaderpack.properties.PackDirectives;
import honeydusk.packs.iris.shaderpack.properties.PackShadowDirectives;
import honeydusk.packs.iris.shaderpack.properties.ShadowCullState;
import honeydusk.packs.iris.shadows.frustum.BoxCuller;
import honeydusk.packs.iris.shadows.frustum.CullEverythingFrustum;
import honeydusk.packs.iris.shadows.frustum.FrustumHolder;
import honeydusk.packs.iris.shadows.frustum.advanced.AdvancedShadowCullingFrustum;
import honeydusk.packs.iris.shadows.frustum.advanced.SafeZoneCullingFrustum;
import honeydusk.packs.iris.shadows.frustum.fallback.BoxCullingFrustum;
import honeydusk.packs.iris.shadows.frustum.fallback.NonCullingFrustum;
import honeydusk.packs.iris.uniforms.CameraUniforms;
import honeydusk.packs.iris.uniforms.CapturedRenderingState;
import honeydusk.packs.iris.uniforms.CelestialUniforms;
import honeydusk.packs.iris.uniforms.custom.CustomUniforms;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugFact;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;

public class ShadowRenderer {
	public static final DebugGroup DEBUG_GROUP = DebugGroup.Builder.titled("Shadow Debug").build();
	public static int RESOLUTION;
	public static boolean ACTIVE = false;
	public static List<BlockEntity> visibleBlockEntities;
	public static int renderDistance;
	public static Matrix4f MODELVIEW;
	public static Matrix4f PROJECTION;

	public static Frustum FRUSTUM;
	private final float halfPlaneLength;
	private final float nearPlane;
	private final float farPlane;
	private final float voxelDistance;
	private final float renderDistanceMultiplier;
	private final float entityShadowDistanceMultiplier;
	private final int resolution;
	private final float intervalSize;
	private final Float fov;
	private final ShadowRenderTargets targets;
	private final ShadowCullState packCullingState;
	private final ShadowCompositeRenderer compositeRenderer;
	private final boolean shouldRenderTerrain;
	private final boolean shouldRenderTranslucent;
	private final boolean shouldRenderEntities;
	private final boolean shouldRenderPlayer;
	private final boolean shouldRenderBlockEntities;
	private final float sunPathRotation;
	private final RenderBuffers buffers;
	private final String debugStringOverall;
	private final boolean separateHardwareSamplers;
	private final boolean shouldRenderLightBlockEntities;
	private final IrisRenderingPipeline pipeline;
	private final LevelRenderState levelRenderState;
	private final SubmitNodeStorage submitNodeStorage;
	private final FeatureRenderDispatcher featureRenderDispatcher;
	private boolean packHasVoxelization;
	private FrustumHolder terrainFrustumHolder;
	private FrustumHolder entityFrustumHolder;
	private String debugStringTerrain = "(unavailable)";
	private int renderedShadowEntities = 0;
	private int renderedShadowBlockEntities = 0;

	public ShadowRenderer(IrisRenderingPipeline pipeline, ProgramSource shadow, PackDirectives directives,
		ShadowRenderTargets shadowRenderTargets, ShadowCompositeRenderer compositeRenderer, CustomUniforms customUniforms,
		boolean separateHardwareSamplers) {

		this.pipeline = pipeline;
		this.separateHardwareSamplers = separateHardwareSamplers;

		final PackShadowDirectives shadowDirectives = directives.getShadowDirectives();

		this.halfPlaneLength = shadowDirectives.getDistance();
		this.nearPlane = shadowDirectives.getNearPlane();
		this.farPlane = shadowDirectives.getFarPlane();

		this.voxelDistance = shadowDirectives.getVoxelDistance();
		this.renderDistanceMultiplier = shadowDirectives.getDistanceRenderMul();
		this.entityShadowDistanceMultiplier = shadowDirectives.getEntityShadowDistanceMul();
		this.resolution = shadowDirectives.getResolution();
		this.intervalSize = shadowDirectives.getIntervalSize();
		this.shouldRenderTerrain = shadowDirectives.shouldRenderTerrain();
		this.shouldRenderTranslucent = shadowDirectives.shouldRenderTranslucent();
		this.shouldRenderEntities = shadowDirectives.shouldRenderEntities();
		this.shouldRenderPlayer = shadowDirectives.shouldRenderPlayer();
		this.shouldRenderBlockEntities = shadowDirectives.shouldRenderBlockEntities();
		this.shouldRenderLightBlockEntities = shadowDirectives.shouldRenderLightBlockEntities();

		this.compositeRenderer = compositeRenderer;

		debugStringOverall = "half plane = " + halfPlaneLength + " meters @ " + resolution + "x" + resolution;

		this.terrainFrustumHolder = new FrustumHolder();
		this.entityFrustumHolder = new FrustumHolder();

		this.fov = shadowDirectives.getFov();
		this.targets = shadowRenderTargets;

		if (shadow != null) {
			// Assume that the shader pack is doing voxelization if a geometry shader is detected.
			// Also assume voxelization if image load / store is detected.
			this.packHasVoxelization = shadow.getGeometrySource().isPresent();
			this.packCullingState = shadowDirectives.getCullingState();
		} else {
			this.packHasVoxelization = false;
			this.packCullingState = ShadowCullState.DEFAULT;
		}

		this.sunPathRotation = directives.getSunPathRotation();

		int processors = Runtime.getRuntime().availableProcessors();
		this.buffers = new RenderBuffers(processors);

		levelRenderState = new LevelRenderState();
		submitNodeStorage = new SubmitNodeStorage();
		featureRenderDispatcher = new FeatureRenderDispatcher(buffers, Minecraft.getInstance().getModelManager(),
			Minecraft.getInstance().getAtlasManager(), Minecraft.getInstance().font,
			Minecraft.getInstance().gameRenderer.gameRenderState());
	}

	public static Matrix4f createShadowProjection(float halfPlaneLength, float nearPlane, float farPlane, Float fov) {
		if (fov != null) {
			// Legacy packs can request a perspective shadow projection.
			return ShadowMatrices.createPerspectiveMatrix(fov);
		}
		return ShadowMatrices.createOrthoMatrix(halfPlaneLength,
			Mth.equal(nearPlane, -1.0f) ? -Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 : nearPlane,
			Mth.equal(farPlane, -1.0f) ? Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 : farPlane);
	}

	public static PoseStack createShadowModelView(float sunPathRotation, float intervalSize, float nearPlane, float farPlane) {
		// Determine the camera position
		Vector3d cameraPos = CameraUniforms.getUnshiftedCameraPosition();

		double cameraX = cameraPos.x;
		double cameraY = cameraPos.y;
		double cameraZ = cameraPos.z;

		// Set up our modelview matrix stack
		PoseStack modelView = new PoseStack();
		ShadowMatrices.createModelViewMatrix(modelView, getShadowAngle(), intervalSize, sunPathRotation, cameraX, cameraY, cameraZ,
			nearPlane, farPlane);

		return modelView;
	}

	private static ClientLevel getLevel() {
		return Objects.requireNonNull(Minecraft.getInstance().level);
	}

	public static float getSunAngle(boolean sun) {
		float currentAngle = Minecraft.getInstance().gameRenderer.mainCamera().attributeProbe()
			.getValue(sun ? EnvironmentAttributes.SUN_ANGLE : EnvironmentAttributes.MOON_ANGLE,
				CapturedRenderingState.INSTANCE.getTickDelta());

		float c = currentAngle + 90.0f;

		if (c < 0) {
			c += 360;
		} else if (c > 360) {
			c -= 360;
		}

		return c;
	}

	private static float getShadowAngle() {
		float shadowAngle = getSunAngle(CelestialUniforms.isDay());

		return shadowAngle / 360.0f;
	}

	public void setUsesImages(boolean usesImages) {
		this.packHasVoxelization = packHasVoxelization || usesImages;
	}

	private void generateMipmaps() {
		this.targets.generateMipmaps();
	}

	private FrustumHolder createShadowFrustum(float renderMultiplier, FrustumHolder holder) {
		// TODO: Cull entities / block entities with Advanced Frustum Culling even if voxelization is detected.
		String distanceInfo;
		String cullingInfo;
		if ((packCullingState == ShadowCullState.DEFAULT && packHasVoxelization) || packCullingState == ShadowCullState.DISTANCE) {
			double distance = halfPlaneLength * renderMultiplier;

			String reason;

			if (packCullingState == ShadowCullState.DISTANCE) {
				reason = "(set by shader pack)";
			} else /*if (packHasVoxelization)*/ {
				reason = "(voxelization detected)";
			}

			if (distance <= 0 || distance > Minecraft.getInstance().options.getEffectiveRenderDistance() * 16) {
				distanceInfo = "render distance = " + Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 + " blocks ";
				distanceInfo += Minecraft.getInstance()
					.isLocalServer() ? "(capped by normal render distance)" : "(capped by normal/server render distance)";
				cullingInfo = "disabled " + reason;
				return holder.setInfo(new NonCullingFrustum(), distanceInfo, cullingInfo);
			} else {
				distanceInfo = distance + " blocks (set by shader pack)";
				cullingInfo = "distance only " + reason;
				BoxCuller boxCuller = new BoxCuller(distance);
				holder.setInfo(new BoxCullingFrustum(boxCuller), distanceInfo, cullingInfo);
			}
		} else {
			BoxCuller boxCuller;

			boolean hasSafeZone = packCullingState == ShadowCullState.SAFE_ZONE;

			// Assume render multiplier is meant to be 1 if safe zone culling is on
			if (hasSafeZone && renderMultiplier < 0) {
				renderMultiplier = 1.0f;
			}

			double distance = (hasSafeZone ? voxelDistance : halfPlaneLength) * renderMultiplier;
			String setter = "(set by shader pack)";

			if (renderMultiplier < 0) {
				distance = IrisVideoSettings.shadowDistance * 16;
				setter = "(set by user)";
			}

			if (distance >= Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 && !hasSafeZone) {
				distanceInfo = "render distance = " + Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 + " blocks ";
				distanceInfo += Minecraft.getInstance()
					.isLocalServer() ? "(capped by normal render distance)" : "(capped by normal/server render distance)";
				boxCuller = null;
			} else {
				distanceInfo = distance + " blocks " + setter;

				if (distance == 0.0 && !hasSafeZone) {
					cullingInfo = "no shadows rendered";
					holder.setInfo(new CullEverythingFrustum(), distanceInfo, cullingInfo);
				}

				boxCuller = new BoxCuller(distance);
			}

			cullingInfo = (hasSafeZone ? "Safe Zone" : "Advanced") + " Frustum Culling enabled";

			Vector4f shadowLightPosition = new CelestialUniforms(sunPathRotation).getShadowLightPositionInWorldSpace();

			Vector3f shadowLightVectorFromOrigin = new Vector3f(shadowLightPosition.x(), shadowLightPosition.y(), shadowLightPosition.z());

			shadowLightVectorFromOrigin.normalize();

			Matrix4f projView = CapturedRenderingState.INSTANCE.getGbufferProjection().mul(
				CapturedRenderingState.INSTANCE.getGbufferModelView(), new Matrix4f());

			if (hasSafeZone) {
				return holder.setInfo(new SafeZoneCullingFrustum(projView, PROJECTION, shadowLightVectorFromOrigin, boxCuller,
					new BoxCuller(halfPlaneLength * renderMultiplier)), distanceInfo, cullingInfo);
			} else {
				return holder.setInfo(new AdvancedShadowCullingFrustum(projView, PROJECTION, shadowLightVectorFromOrigin, boxCuller),
					distanceInfo, cullingInfo);
			}
		}

		return holder;
	}

	// i do not feel like wrapping everything right now...
	public void renderShadows(LevelRendererAccessor levelRenderer, Camera playerCamera, CameraRenderState renderState) {
		boolean wasRenderingShadows = ACTIVE;
		try {
			this.renderShadowPass(levelRenderer, playerCamera, renderState, wasRenderingShadows);
		} finally {
			ACTIVE = wasRenderingShadows;
		}
	}

	private void renderShadowPass(LevelRendererAccessor levelRenderer, Camera playerCamera, CameraRenderState renderState,
		boolean wasRenderingShadows) {
		if (IrisVideoSettings.getOverriddenShadowDistance(IrisVideoSettings.shadowDistance) == 0) {
			return;
		}

		GpuSampler theSampler = RenderSystem.getSamplerCache()
			.getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, true);
		playerCamera.extractRenderState(levelRenderState.cameraRenderState, Minecraft.getInstance().getDeltaTracker());

		ProfilerFiller profiler = Profiler.get();

		profiler.popPush("shadows");
		ACTIVE = true;
		RESOLUTION = resolution;

		renderDistance = (int) ((halfPlaneLength * renderDistanceMultiplier) / 16);

		if (renderDistanceMultiplier < 0) {
			renderDistance = IrisVideoSettings.shadowDistance;
		}


		visibleBlockEntities = new ArrayList<>();

		// NB: We store the previous player buffers in order to be able to allow mods rendering entities in the shadow pass (Flywheel) to
		// use the shadow buffers instead.
		RenderBuffers playerBuffers = levelRenderer.getRenderBuffers();
		levelRenderer.setRenderBuffers(buffers);

		visibleBlockEntities = new ArrayList<>();

		// Create our camera
		PoseStack modelView = createShadowModelView(this.sunPathRotation, this.intervalSize, nearPlane, farPlane);
		MODELVIEW = new Matrix4f(modelView.last().pose());
		Matrix4f cameraViewRotation = new Matrix4f(levelRenderState.cameraRenderState.viewRotationMatrix);
		Matrix4f cameraProjection = new Matrix4f(levelRenderState.cameraRenderState.projectionMatrix);
		levelRenderState.cameraRenderState.viewRotationMatrix = MODELVIEW;

		RenderSystem.getModelViewStack().pushMatrix();
		RenderSystem.getModelViewStack().set(MODELVIEW);

		Matrix4f shadowProjection = createShadowProjection(this.halfPlaneLength, this.nearPlane, this.farPlane, this.fov);
		levelRenderState.cameraRenderState.projectionMatrix = shadowProjection;

		IrisRenderSystem.setShadowProjection(shadowProjection);

		PROJECTION = shadowProjection;

		profiler.push("terrain_setup");

		if (levelRenderer instanceof CullingDataCache) {
			((CullingDataCache) levelRenderer).saveState();
		}

		profiler.push("initialize frustum");

		terrainFrustumHolder = createShadowFrustum(renderDistanceMultiplier, terrainFrustumHolder);

		FRUSTUM = terrainFrustumHolder.getFrustum();

		// Determine the player camera position
		Vector3d cameraPos = CameraUniforms.getUnshiftedCameraPosition();

		double cameraX = cameraPos.x();
		double cameraY = cameraPos.y();
		double cameraZ = cameraPos.z();

		// Center the frustum on the player camera position
		terrainFrustumHolder.getFrustum().prepare(cameraX, cameraY, cameraZ);

		profiler.pop();

		LevelRenderer land = (LevelRenderer) levelRenderer;
		PackState.casting = true;
		try {
			LightLand.gather(land, terrainFrustumHolder.getFrustum());

			profiler.popPush("terrain");

			// Disable backface culling
			// This partially works around an issue where if the front face of a mountain isn't visible, it casts no
			// shadow.
			//
			// However, it only partially resolves issues of light leaking into caves.
			//
			// TODO: Better way of preventing light from leaking into places where it shouldn't

			ChunkSectionsToRender sections = LightLand.draws(land, MODELVIEW);

			var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getTexture().textureView();
			// Render all opaque terrain unless pack requests not to
			if (shouldRenderTerrain) {
				pipeline.setPhase(WorldRenderingPhase.TERRAIN_SOLID);
				try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder()
					.createRenderPass(() -> "Terrain", RenderPassLayouts.COLOR_DEPTH,
						Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(),
						Optional.empty(), Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView(),
						OptionalDouble.empty())) {
					RenderSystem.bindDefaultUniforms(renderPass);
					sections.renderGroup(ChunkSectionLayerGroup.OPAQUE, renderPass, theSampler, atlas, null, false, false);
				}
				pipeline.setPhase(WorldRenderingPhase.NONE);
			}

			pipeline.setPhase(WorldRenderingPhase.ENTITIES);

			profiler.popPush("entities");

			// Get the current tick delta. Normally this is the same as client.getTickDelta(), but when the game is paused,
			// it is set to a fixed value.
			final float tickDelta = CapturedRenderingState.INSTANCE.getTickDelta();

			// Create a constrained shadow frustum for entities to avoid rendering faraway entities in the shadow pass,
			// if the shader pack has requested it. Otherwise, use the same frustum as for terrain.
			boolean hasEntityFrustum = false;

			if (entityShadowDistanceMultiplier == 1.0F || entityShadowDistanceMultiplier < 0.0F) {
				entityFrustumHolder.setInfo(terrainFrustumHolder.getFrustum(), terrainFrustumHolder.getDistanceInfo(),
					terrainFrustumHolder.getCullingInfo());
			} else {
				hasEntityFrustum = true;
				entityFrustumHolder = createShadowFrustum(renderDistanceMultiplier * entityShadowDistanceMultiplier, entityFrustumHolder);
			}

			Frustum entityShadowFrustum = entityFrustumHolder.getFrustum();
			entityShadowFrustum.prepare(cameraX, cameraY, cameraZ);
			this.levelRenderState.reset();


			if (shouldRenderEntities) {
				extractVisibleEntities(playerCamera, entityFrustumHolder.getFrustum(), Minecraft.getInstance().getDeltaTracker(),
					levelRenderState);
			} else if (shouldRenderPlayer) {
				Player player = Minecraft.getInstance().player;

				float g = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
				if (!player.isSpectator() && !player.isInvisible()) {
					levelRenderState.entityRenderStates.add(Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(player, g));
				}

				if (player.getVehicle() != null) {
					levelRenderState.entityRenderStates.add(
						Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(player.getVehicle(), g));
				}
			}

			// Render nearby entities
			//
			// Note: We must use a separate BuilderBufferStorage object here, or else very weird things will happen during
			// rendering.

			EntityRenderDispatcher dispatcher = levelRenderer.getEntityRenderDispatcher();
			RenderSystem.getModelViewStack().identity();

			renderedShadowEntities = renderEntities(levelRenderer, dispatcher, modelView, tickDelta, entityShadowFrustum, cameraX, cameraY,
				cameraZ);

			profiler.popPush("build blockentities");

			if (shouldRenderBlockEntities || shouldRenderLightBlockEntities) {
				LightLand.extractBlockEntities(land, tickDelta, !shouldRenderBlockEntities, levelRenderState.blockEntityRenderStates);
			}

			renderedShadowBlockEntities = renderBlockEntities(levelRenderer, modelView, submitNodeStorage, levelRenderState, playerCamera);

			profiler.popPush("draw entities");

			var frame = featureRenderDispatcher.prepareFrame(submitNodeStorage);
			try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder()
				.createRenderPass(() -> "Terrain", RenderPassLayouts.COLOR_DEPTH,
					Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(),
					Optional.empty(), Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView(),
					OptionalDouble.empty())) {
				RenderSystem.bindDefaultUniforms(renderPass);
				FeatureRenderDispatcher.renderAllFeatures(renderPass, frame);
			}
			frame.close();
			buffers.endFrame();

			copyPreTranslucentDepth(levelRenderer);

			RenderSystem.getModelViewStack().set(MODELVIEW);

			profiler.popPush("translucent terrain");
			pipeline.setPhase(WorldRenderingPhase.NONE);

			// TODO: Prevent these calls from scheduling translucent sorting...
			// It doesn't matter a ton, since this just means that they won't be sorted in the normal rendering pass.
			// Just something to watch out for, however...
			if (shouldRenderTranslucent) {
				pipeline.setPhase(WorldRenderingPhase.TERRAIN_TRANSLUCENT);
				try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder()
					.createRenderPass(() -> "Terrain", RenderPassLayouts.COLOR_DEPTH,
						Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(),
						Optional.empty(), Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView(),
						OptionalDouble.empty())) {
					RenderSystem.bindDefaultUniforms(renderPass);
					sections.renderGroup(ChunkSectionLayerGroup.TRANSLUCENT, renderPass, theSampler, atlas, null, false, false);
				}
				pipeline.setPhase(WorldRenderingPhase.NONE);
			}
		} finally {
			PackState.casting = false;
		}

		IrisRenderSystem.restorePlayerProjection();

		debugStringTerrain = LightLand.statistics();

		profiler.popPush("generate mipmaps");

		generateMipmaps();

		profiler.popPush("restore gl state");

		// Restore the old viewport

		if (levelRenderer instanceof CullingDataCache) {
			((CullingDataCache) levelRenderer).restoreState();
		}

		pipeline.removePhaseIfNeeded();

		GLDebug.pushGroup(901, "shadowcomp");
		compositeRenderer.renderAll();
		GLDebug.popGroup();

		levelRenderer.setRenderBuffers(playerBuffers);

		visibleBlockEntities = null;
		ACTIVE = wasRenderingShadows;

		levelRenderState.cameraRenderState.viewRotationMatrix = cameraViewRotation;
		levelRenderState.cameraRenderState.projectionMatrix = cameraProjection;

		RenderSystem.getModelViewStack().popMatrix();

		profiler.pop();
		profiler.popPush("updatechunks");
	}

	private int renderBlockEntities(LevelRendererAccessor levelRenderer, PoseStack modelView, SubmitNodeStorage submitNodeStorage,
		LevelRenderState levelRenderState, Camera camera) {
		Vec3 vec3 = camera.position();
		PoseStack poseStack = modelView;
		double d = vec3.x();
		double e = vec3.y();
		double f = vec3.z();

		int i = 0;

		for (BlockEntityRenderState blockEntityRenderState : levelRenderState.blockEntityRenderStates) {
			BlockPos blockPos = blockEntityRenderState.blockPos;
			poseStack.pushPose();
			poseStack.translate(blockPos.getX() - d, blockPos.getY() - e, blockPos.getZ() - f);
			Minecraft.getInstance().getBlockEntityRenderDispatcher()
				.submit(blockEntityRenderState, poseStack, submitNodeStorage, levelRenderState.cameraRenderState);
			poseStack.popPose();
			i++;
		}

		return i;
	}

	private int renderEntities(LevelRendererAccessor levelRenderer, EntityRenderDispatcher dispatcher, PoseStack modelView, float tickDelta,
		Frustum frustum, double cameraX, double cameraY, double cameraZ) {
		Profiler.get().push("cull");

		for (EntityRenderState entityRenderState : levelRenderState.entityRenderStates) {
			Minecraft.getInstance().getEntityRenderDispatcher()
				.submit(entityRenderState, levelRenderState.cameraRenderState, entityRenderState.x - cameraX, entityRenderState.y - cameraY,
					entityRenderState.z - cameraZ, modelView, submitNodeStorage);
		}

		Profiler.get().pop();

		return levelRenderState.entityRenderStates.size();
	}

	private void extractVisibleEntities(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState levelRenderState) {
		Vec3 vec3 = camera.position();
		double d = vec3.x();
		double e = vec3.y();
		double f = vec3.z();
		TickRateManager tickRateManager = Minecraft.getInstance().level.tickRateManager();
		Entity.setViewScale(Math.clamp((double) Minecraft.getInstance().options.getEffectiveRenderDistance() / (double) 8.0F, 1.0F,
			2.5F) * Minecraft.getInstance().options.entityDistanceScaling().get());

		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (entity instanceof AbstractClientPlayer acp && acp.isSpectator()) {
				continue;
			}

			float partialTicks = deltaTracker.getGameTimeDeltaPartialTick(!tickRateManager.isEntityFrozen(entity));
			if (Minecraft.getInstance().getEntityRenderDispatcher()
				.shouldRender(entity, frustum, d, e, f, partialTicks) || entity.hasIndirectPassenger(
				Minecraft.getInstance().player)) {
				BlockPos blockPos = entity.blockPosition();
				if ((Minecraft.getInstance().level.isOutsideBuildHeight(
					blockPos.getY()) || Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(blockPos, 0))) {
					if (entity.tickCount == 0) {
						entity.xOld = entity.getX();
						entity.yOld = entity.getY();
						entity.zOld = entity.getZ();
					}

					EntityRenderState entityRenderState = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(entity, partialTicks);
					levelRenderState.entityRenderStates.add(entityRenderState);
				}
			}
		}

	}

	private void copyPreTranslucentDepth(LevelRendererAccessor levelRenderer) {
		Profiler.get().popPush("translucent depth copy");

		targets.copyPreTranslucentDepth();
	}

	public void addDebugText(DebugScreenDisplayer messages) {
		if (IrisVideoSettings.getOverriddenShadowDistance(IrisVideoSettings.shadowDistance) == 0) {
			messages.addToGroup(DEBUG_GROUP, "[" + Iris.MODNAME + "] Shadow Maps: off, shadow distance 0");
			return;
		}

		messages.addFactToGroup(IrisDebugEntry.GROUP_SHADOW, "Rendered Entities", f -> f.value(renderedShadowEntities));
		messages.addFactToGroup(IrisDebugEntry.GROUP_SHADOW, "Rendered Block Entities", f -> f.value(renderedShadowBlockEntities));
		if (Iris.getIrisConfig().areDebugOptionsEnabled()) {
			//messages.addToGroup(DEBUG_GROUP, "[" + Iris.MODNAME + "] Shadow Maps: " + debugStringOverall);
			//messages.addToGroup(DEBUG_GROUP,
			//	"[" + Iris.MODNAME + "] Shadow Distance Terrain: " + terrainFrustumHolder.getDistanceInfo() + " Entity: " + entityFrustumHolder.getDistanceInfo());
			//messages.addToGroup(DEBUG_GROUP,
			//	"[" + Iris.MODNAME + "] Shadow Culling Terrain: " + terrainFrustumHolder.getCullingInfo() + " Entity: " + entityFrustumHolder.getCullingInfo());
			//messages.addToGroup(DEBUG_GROUP, "[" + Iris.MODNAME + "] Shadow Projection: " + getProjectionInfo());
			//messages.addToGroup(DEBUG_GROUP,
			//	"[" + Iris.MODNAME + "] Shadow Terrain: " + debugStringTerrain + (shouldRenderTerrain ? "" : " (no terrain) ") + (shouldRenderTranslucent ? "" : "(no translucent)"));
			//messages.addToGroup(DEBUG_GROUP, "[" + Iris.MODNAME + "] Shadow Entities: " + getEntitiesDebugString());
			//messages.addToGroup(DEBUG_GROUP, "[" + Iris.MODNAME + "] Shadow Block Entities: " + getBlockEntitiesDebugString());
		} else {
			//messages.addToGroup(IrisDebugEntry.GROUP_SHADOW, "Shadow info: " + debugStringTerrain);
		}
	}

	private String getProjectionInfo() {
		return "Near: " + nearPlane + " Far: " + farPlane + " distance " + halfPlaneLength;
	}

	private String getEntitiesDebugString() {
		return (shouldRenderEntities || shouldRenderPlayer) ? (renderedShadowEntities + "/" + (Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getEntityCount())) : "disabled by pack";
	}

	private String getBlockEntitiesDebugString() {
		return (shouldRenderBlockEntities || shouldRenderLightBlockEntities) ? renderedShadowBlockEntities + "" : "disabled by pack"; // TODO: + "/" + MinecraftClient.getInstance().world.blockEntities.size();
	}

	public void destroy() {
		LightLand.forget();
		this.featureRenderDispatcher.close();
		this.buffers.close();
	}

	private record MipmapPass(int texture, int targetFilteringMode) {


	}
}
