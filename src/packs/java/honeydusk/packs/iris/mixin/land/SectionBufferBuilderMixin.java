package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import honeydusk.packs.land.LandMarks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionBufferBuilder.class)
public class SectionBufferBuilderMixin {
	// the second long of the method is where the face lies, the first is the light it is given
	@Inject(method = "addQuad(Lnet/minecraft/client/resources/model/geometry/BakedQuad;FFFIIJ)V", at = @At("TAIL"))
	private void packs$mark(CallbackInfo ci, @Local(ordinal = 1) long face) {
		var marks = LandMarks.mine();
		if (marks.building()) {
			marks.write(face);
		}
	}
}
