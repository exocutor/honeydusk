package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.platform.IrisPlatformHelpers;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(DebugScreenEntryList.class)
public class MixinDebugScreenEntriesList {
	@Shadow
	private Map<Identifier, DebugScreenEntryStatus> allStatuses;


	@Inject(method = "rebuildCurrentList", at = @At("HEAD"))
	private void iris$addEntries(CallbackInfo ci) {
		if (!this.allStatuses.containsKey(Identifier.fromNamespaceAndPath("honeydusk_packs", "iris"))) {
			this.allStatuses.put(Identifier.fromNamespaceAndPath("honeydusk_packs", "iris"), DebugScreenEntryStatus.IN_OVERLAY);
		}

		if (IrisPlatformHelpers.getInstance().isDevelopmentEnvironment() && !this.allStatuses.containsKey(
			Identifier.fromNamespaceAndPath("honeydusk_packs", "debug"))) {
			this.allStatuses.put(Identifier.fromNamespaceAndPath("honeydusk_packs", "debug"), DebugScreenEntryStatus.IN_OVERLAY);
		}
	}
}

