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
import honeydusk.visuals.Decals;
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
            String quad = loaded.getShader(Identifier.withDefaultNamespace("core/screenquad"), ShaderType.VERTEX);
            boolean places = quad == null || quad.contains("layout(location");
            ImmutableMap.Builder sources = ImmutableMap.builder();
            for (String shader : PostShaders.SHADERS) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/post/" + shader + ".fsh"),
                        PostShaders.resource(PostShaders.source(shader, places)), ShaderType.FRAGMENT, sources);
            }
            String particle = loaded.getShader(Identifier.withDefaultNamespace("core/particle"), ShaderType.FRAGMENT);
            if (particle != null) {
                loadShader(Identifier.fromNamespaceAndPath("honeydusk", "shaders/core/sprite.fsh"), PostShaders.resource(Decals.spriteSource(particle)),
                        ShaderType.FRAGMENT, sources);
            }
            ImmutableMap.Builder chains = ImmutableMap.builder();
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/visuals.json"), PostShaders.resource(PostShaders.chain(false)), chains);
            loadPostChain(Identifier.fromNamespaceAndPath("honeydusk", "post_effect/visuals_fast.json"), PostShaders.resource(PostShaders.chain(true)), chains);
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