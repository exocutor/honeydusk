package honeydusk.mixin;

import com.google.common.collect.ImmutableMap;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import java.io.IOException;
import java.util.HashMap;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.Honeydusk;
import honeydusk.shader.AirShader;
import honeydusk.budget.Meter;
import honeydusk.budget.WorldScale;
import honeydusk.visuals.Decals;
import honeydusk.visuals.HeatPass;
import honeydusk.visuals.PhotoPass;
import honeydusk.visuals.PostShaders;

@Mixin(ShaderManager.class)
abstract class VisualsShadersMixin {
    @Shadow
    private static void loadShader(Identifier file, Resource resource, ShaderType type, ImmutableMap.Builder sources) {
        throw new AssertionError();
    }

    @Shadow
    private static void loadPostChain(Identifier file, Resource resource, ImmutableMap.Builder chains) {
        throw new AssertionError();
    }

    @Inject(method = "loadConfigs", at = @At("RETURN"), cancellable = true)
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void honeydusk$visuals(ResourceManager manager, CallbackInfoReturnable<ShaderManager.Configs> configs) {
        var loaded = configs.getReturnValue();
        try {
            String quad = loaded.getShader(Identifier.withDefaultNamespace("core/screentriangle"), ShaderType.VERTEX);
            boolean places = quad == null || quad.contains("layout(location");
            ImmutableMap.Builder sources = ImmutableMap.builder();
            for (String shader : PostShaders.SHADERS) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/post/" + shader + ".fsh"),
                        PostShaders.resource(PostShaders.source(shader, places)), ShaderType.FRAGMENT, sources);
            }
            for (String shader : AirShader.SKIES) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/" + shader + ".fsh"), PostShaders.resource(AirShader.sky(shader, true, places)), ShaderType.FRAGMENT, sources);
            }
            loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/" + AirShader.SKY + ".vsh"), PostShaders.resource(AirShader.sky(AirShader.SKY, false, places)), ShaderType.VERTEX, sources);
            String particle = loaded.getShader(Identifier.withDefaultNamespace("core/particle"), ShaderType.FRAGMENT);
            if (particle != null) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/core/sprite.fsh"), PostShaders.resource(Decals.spriteSource(particle)),
                        ShaderType.FRAGMENT, sources);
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
            var allSources = new HashMap(loaded.shaderSources());
            allSources.putAll(sources.build());
            var allChains = new HashMap(loaded.postChains());
            allChains.putAll(chains.build());
            configs.setReturnValue(new ShaderManager.Configs(allSources, loaded.includeSources(), allChains));
        } catch (IOException | RuntimeException failure) {
            Honeydusk.LOG.warn("Honeydusk's shaders could not be loaded: {}", failure.toString());
        }
    }
}