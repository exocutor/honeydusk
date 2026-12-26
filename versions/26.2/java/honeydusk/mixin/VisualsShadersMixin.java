package honeydusk.mixin;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderType;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.Honeydusk;
import honeydusk.shader.AirShader;
import honeydusk.budget.Meter;
import honeydusk.budget.WorldScale;
import honeydusk.render.LandSight;
import honeydusk.visuals.Decals;
import honeydusk.visuals.HeatPass;
import honeydusk.visuals.PhotoPass;
import honeydusk.visuals.PostShaders;

@Mixin(ShaderManager.class)
abstract class VisualsShadersMixin {
    @Shadow
    private static void loadShader(Identifier file, Resource resource, ShaderType type, Map<Identifier, Resource> files, ImmutableMap.Builder sources) {
        throw new AssertionError();
    }

    @Shadow
    private static void loadPostChain(Identifier file, Resource resource, ImmutableMap.Builder chains) {
        throw new AssertionError();
    }

    @Inject(method = "prepare(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)"
            + "Lnet/minecraft/client/renderer/ShaderManager$Configs;", at = @At("RETURN"), cancellable = true)
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void honeydusk$sprites(ResourceManager manager, ProfilerFiller profiler, CallbackInfoReturnable<ShaderManager.Configs> configs) {
        var loaded = configs.getReturnValue();
        try {
            // the game's particle shader as it was read in, with what it includes already written out
            String particle = null;
            for (Object each : ((Map) loaded.shaderSources()).entrySet()) {
                var entry = (Map.Entry) each;
                String name = String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT);
                if (name.contains("core/particle") && name.contains("fragment")) particle = (String) entry.getValue();
            }
            ImmutableMap.Builder sources = ImmutableMap.builder();
            if (particle != null) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/core/sprite.fsh"), PostShaders.resource(Decals.spriteSource(particle)),
                        ShaderType.FRAGMENT, Map.of(), sources);
            }
            for (String shader : PostShaders.SHADERS) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/post/" + shader + ".fsh"),
                        PostShaders.resource(PostShaders.source(shader, false)), ShaderType.FRAGMENT, Map.of(), sources);
            }
            for (String shader : AirShader.SKIES) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/" + shader + ".fsh"), PostShaders.resource(AirShader.sky(shader, true, false)), ShaderType.FRAGMENT, Map.of(), sources);
            }
            loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/" + AirShader.SKY + ".vsh"), PostShaders.resource(AirShader.sky(AirShader.SKY, false, false)), ShaderType.VERTEX, Map.of(), sources);
            if (PostShaders.QUAD.startsWith("honeydusk:")) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/post/quad.vsh"), PostShaders.resource(PostShaders.quadSource()),
                        ShaderType.VERTEX, Map.of(), sources);
            }
            // the passes over the land read blocks the game keeps in files of their own
            var blocks = manager.listResources("shaders/include", file -> file.getPath().endsWith(".glsl"));
            for (var shader : LandSight.pipelines().stream().map(RenderPipeline::getFragmentShader).distinct().toList()) {
                String text = LandSight.source(shader).replace("#include", "#moj_import").replace("terrainglobals", "dynamictransforms");
                loadShader(shader.withPath(path -> "shaders/" + path + ".fsh"), PostShaders.resource(text), ShaderType.FRAGMENT, blocks, sources);
            }
            ImmutableMap.Builder chains = ImmutableMap.builder();
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/visuals.json"), PostShaders.resource(PostShaders.chain(false)), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/visuals_fast.json"), PostShaders.resource(PostShaders.chain(true)), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/heat.json"), PostShaders.resource(HeatPass.chain()), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/photo.json"), PostShaders.resource(PhotoPass.chain()), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/measure.json"), PostShaders.resource(Meter.chain(false)), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/measure_fast.json"), PostShaders.resource(Meter.chain(true)), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/gauge.json"), PostShaders.resource(Meter.gaugeChain()), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/world_scale.json"), PostShaders.resource(WorldScale.chain()), chains);
            var allChains = new HashMap(loaded.postChains());
            allChains.putAll(chains.build());
            var allSources = new HashMap(loaded.shaderSources());
            allSources.putAll(sources.build());
            configs.setReturnValue(new ShaderManager.Configs(allSources, allChains));
        } catch (IOException | RuntimeException failure) {
            Honeydusk.LOG.warn("Honeydusk's shaders could not be loaded: {}", failure.toString());
        }
    }
}