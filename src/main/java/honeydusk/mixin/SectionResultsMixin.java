package honeydusk.mixin;

import java.util.BitSet;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import honeydusk.render.FarLeaves;
import honeydusk.render.Slabs;

@Mixin(SectionCompiler.Results.class)
abstract class SectionResultsMixin implements FarLeaves.Marks, Slabs.Access {
    @Unique private BitSet[] honeydusk$farLeaves;
    @Unique private int[] honeydusk$slabs = {};

    @Override public int[] honeydusk$slabs() { return honeydusk$slabs; }

    @Override public void honeydusk$slabs(int[] slabs) { honeydusk$slabs = slabs; }

    @Override public BitSet honeydusk$farLeaves(int layer) {
        return honeydusk$farLeaves == null || layer >= honeydusk$farLeaves.length ? null : honeydusk$farLeaves[layer];
    }

    @Override public void honeydusk$farLeaves(int layer, BitSet quads) {
        if (honeydusk$farLeaves == null || layer >= honeydusk$farLeaves.length) {
            var grown = new BitSet[layer + 1];
            if (honeydusk$farLeaves != null) System.arraycopy(honeydusk$farLeaves, 0, grown, 0, honeydusk$farLeaves.length);
            honeydusk$farLeaves = grown;
        }
        honeydusk$farLeaves[layer] = quads;
    }
}