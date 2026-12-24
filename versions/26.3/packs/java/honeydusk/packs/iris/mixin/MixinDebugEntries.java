package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.gui.debug.IrisDebugEntry;
import honeydusk.packs.iris.gui.debug.IrisTrueDebugEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugScreenEntries.class)
public abstract class MixinDebugEntries {
	@Shadow
	public static Identifier register(Identifier Identifier, DebugScreenEntry debugScreenEntry) {
		return null;
	}

	@Inject(method = "<clinit>", at = @At(value = "RETURN"))
	private static void onInit(CallbackInfo ci) {
		register(Identifier.fromNamespaceAndPath("honeydusk_packs", "iris"), new IrisDebugEntry());
		register(Identifier.fromNamespaceAndPath("honeydusk_packs", "debug"), new IrisTrueDebugEntry());
	}
}
