package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.platform.IrisPlatformHelpers;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(DebugScreenEntryList.class)
public class MixinDebugScreenEntriesList {
	@Shadow
	@Final
	private Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> allStatuses;


	@Inject(method = "rebuildCurrentList", at = @At("HEAD"))
	private void iris$addEntries(CallbackInfo ci) {
		this.allStatuses.putIfAbsent(ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, Identifier.fromNamespaceAndPath("honeydusk_packs", "iris")),
			DebugScreenEntryStatus.IN_OVERLAY);

		if (IrisPlatformHelpers.getInstance().isDevelopmentEnvironment()) {
			this.allStatuses.putIfAbsent(ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, Identifier.fromNamespaceAndPath("honeydusk_packs", "debug")),
				DebugScreenEntryStatus.IN_OVERLAY);
		}
	}
}

