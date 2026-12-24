package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gl.shader.ShaderCompileException;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class MixinClientPacketListener {
	@Inject(method = "handleLogin", at = @At("TAIL"))
	private void iris$tellWhatFailed(ClientboundLoginPacket a, CallbackInfo ci) {
		if (Minecraft.getInstance().player == null) {
			return;
		}

		Iris.getStoredError().ifPresent(e -> Minecraft.getInstance().player.sendSystemMessage(
			Component.translatable(e instanceof ShaderCompileException ? "iris.load.failure.shader" : "iris.load.failure.generic").append(
				Component.literal("Copy Info").withStyle(arg -> arg.withUnderlined(true).withColor(ChatFormatting.BLUE)
					.withClickEvent(new ClickEvent.CopyToClipboard(e.getMessage()))
					.withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.copy.click")))))));
	}
}
