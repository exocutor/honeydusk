package honeydusk.mixin;

import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.FaceCulling;
import honeydusk.render.SectionBounds;
import honeydusk.render.Slabs;
import honeydusk.render.TerrainBatches;

@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements FaceCulling.Access, SectionBounds.Access, Slabs.Access {
    @Shadow @Final private Map<ChunkSectionLayer, SectionMesh.SectionDraw> draws;
    @Unique private SectionMesh.SectionDraw[] honeydusk$opaqueDraws;
    @Unique private FaceCulling.Groups honeydusk$groups;
    @Unique private long honeydusk$bounds = SectionBounds.WHOLE;
    @Unique private TerrainBatches.Plan honeydusk$plan;
    @Unique private int[] honeydusk$slabs;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void honeydusk$group(TranslucencyPointOfView pointOfView, SectionCompiler.Results results, long started, CallbackInfo info) {
        honeydusk$bounds = SectionBounds.of(results);
        honeydusk$slabs = ((Slabs.Access) (Object) results).honeydusk$slabs();
        var layers = ChunkSectionLayer.values();
        honeydusk$opaqueDraws = new SectionMesh.SectionDraw[layers.length];
        for (var layer : layers) {
            if (!layer.translucent()) honeydusk$opaqueDraws[layer.ordinal()] = draws.get(layer);
        }
        honeydusk$groups = FaceCulling.group(results);
    }

    @Override public FaceCulling.Groups honeydusk$groups() { return honeydusk$groups; }

    @Override public SectionMesh.SectionDraw honeydusk$opaqueDraw(int layer) { return honeydusk$opaqueDraws[layer]; }

    @Override public TerrainBatches.Plan honeydusk$plan() { return honeydusk$plan; }

    @Override public void honeydusk$plan(TerrainBatches.Plan plan) { honeydusk$plan = plan; }

    @Override public int[] honeydusk$slabs() { return honeydusk$slabs; }

    @Override public void honeydusk$slabs(int[] slabs) { honeydusk$slabs = slabs; }

    @Override public long honeydusk$bounds() { return honeydusk$bounds; }
}
