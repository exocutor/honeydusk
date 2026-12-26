package honeydusk.mixin;

import honeydusk.burden.Bearer;
import honeydusk.burden.Thing;
import net.minecraft.client.renderer.feature.BlockModelFeatureRenderer;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.feature.FlameFeatureRenderer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.LeashFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.MovingBlockFeatureRenderer;
import net.minecraft.client.renderer.feature.QuadParticleFeatureRenderer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({BlockModelFeatureRenderer.Submit.class, CustomFeatureRenderer.Submit.class, FlameFeatureRenderer.Submit.class, ItemFeatureRenderer.Submit.class, LeashFeatureRenderer.Submit.class,
        ModelFeatureRenderer.Submit.class, MovingBlockFeatureRenderer.Submit.class, QuadParticleFeatureRenderer.Submit.class, ShadowFeatureRenderer.Submit.class, TextFeatureRenderer.Submit.class})
abstract class BurdenNodesMixin implements Bearer {
    @Unique private Thing honeydusk$thing;

    @Override public Thing honeydusk$thing() { return honeydusk$thing; }

    @Override public void honeydusk$thing(Thing thing) { honeydusk$thing = thing; }
}
