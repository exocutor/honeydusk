package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.BufferBuilder;
import honeydusk.packs.land.LandFormat;
import honeydusk.packs.land.LandMarks;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Notes which block the faces of a section come from while they are built. It runs ahead of whatever else works on the finished faces.
 */
@Mixin(value = SectionCompiler.class, priority = 900)
public class SectionCompilerMixin {
	@Inject(method = "compile*", at = @At("HEAD"))
	private void packs$begin(CallbackInfoReturnable<SectionCompiler.Results> cir) {
		if (LandFormat.marked()) {
			LandMarks.mine().begin();
		}
	}

	@WrapOperation(method = "compile*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState packs$block(RenderSectionRegion region, BlockPos pos, Operation<BlockState> original) {
		var state = original.call(region, pos);
		var marks = LandMarks.mine();
		if (marks.building()) {
			marks.block(pos, state);
		}
		return state;
	}

	@WrapOperation(method = "compile*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"))
	private void packs$liquid(FluidRenderer renderer, BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output,
		BlockState state, FluidState fluid, Operation<Void> original) {
		var marks = LandMarks.mine();
		if (!marks.building()) {
			original.call(renderer, level, pos, output, state, fluid);
			return;
		}
		marks.liquid(true);
		original.call(renderer, level, pos, output, state, fluid);
		marks.liquid(false);
	}

	@ModifyVariable(method = "getOrBeginLayer", at = @At("HEAD"), argsOnly = true)
	private ChunkSectionLayer packs$layer(ChunkSectionLayer own) {
		return LandMarks.mine().layer(own);
	}

	@Inject(method = "getOrBeginLayer", at = @At("RETURN"))
	private void packs$faces(CallbackInfoReturnable<BufferBuilder> cir, @Local(argsOnly = true) ChunkSectionLayer layer) {
		LandMarks.mine().faces(layer, cir.getReturnValue());
	}

	@Inject(method = "compile*", at = @At("RETURN"))
	private void packs$write(CallbackInfoReturnable<SectionCompiler.Results> cir) {
		var marks = LandMarks.mine();
		if (marks.building()) {
			marks.write(cir.getReturnValue().renderedLayers);
			marks.end();
		}
	}
}
