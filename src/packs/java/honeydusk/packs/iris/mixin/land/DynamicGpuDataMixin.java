package honeydusk.packs.iris.mixin.land;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import honeydusk.packs.PackState;
import honeydusk.packs.iris.vulkan.LandDraws;
import net.minecraft.client.renderer.DynamicGpuData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(DynamicGpuData.class)
abstract class DynamicGpuDataMixin {
	@Inject(method = "reset", at = @At("HEAD"))
	private void iris$forgetDraws(CallbackInfo ci) {
		LandDraws.clear();
	}

	@Inject(method = "writeChunkSectionCommands", at = @At("RETURN"))
	private void iris$keepDraws(List<List<DynamicGpuData.IndexedDraw>> draws, CallbackInfoReturnable<GpuBufferSlice[]> cir) {
		if (PackState.drawing) {
			LandDraws.written(draws, cir.getReturnValue());
		}
	}
}
