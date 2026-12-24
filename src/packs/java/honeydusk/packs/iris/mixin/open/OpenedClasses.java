package honeydusk.packs.iris.mixin.open;

import org.spongepowered.asm.mixin.Mixin;

/**
 * Touches every class of the game that the packs reach into, so that the plugin can lift the access by the list in game.open.
 */
@Mixin(targets = {
	"com.mojang.blaze3d.platform.NativeImage",
	"com.mojang.blaze3d.vertex.PoseStack$Pose",
	"com.mojang.renderpearl.backend.opengl.GlBuffer",
	"com.mojang.renderpearl.backend.opengl.GlCommandEncoder",
	"com.mojang.renderpearl.backend.opengl.GlDevice",
	"com.mojang.renderpearl.backend.opengl.GlProgram",
	"com.mojang.renderpearl.backend.opengl.GlRenderPass",
	"com.mojang.renderpearl.backend.opengl.GlRenderPipeline",
	"com.mojang.renderpearl.backend.opengl.GlSampler",
	"com.mojang.renderpearl.backend.opengl.GlStateManager$BlendState",
	"com.mojang.renderpearl.backend.opengl.GlStateManager$BooleanState",
	"com.mojang.renderpearl.backend.opengl.GlStateManager$DepthState",
	"com.mojang.renderpearl.backend.opengl.GlStateManager$TextureState",
	"com.mojang.renderpearl.backend.opengl.GlTexture",
	"com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder",
	"net.minecraft.client.OptionInstance",
	"net.minecraft.client.gui.components.AbstractSelectionList$Entry",
	"net.minecraft.client.particle.ItemPickupParticleGroup$State",
	"net.minecraft.client.renderer.LevelRenderer",
	"net.minecraft.client.renderer.ViewArea",
	"net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState",
	"net.minecraft.client.renderer.rendertype.RenderType",
	"net.minecraft.client.renderer.texture.SpriteContents$AnimatedTexture",
	"net.minecraft.client.renderer.texture.SpriteContents$FrameInfo",
	"net.minecraft.client.renderer.texture.Stitcher$Holder",
	"net.minecraft.client.renderer.texture.TextureAtlasSprite",
	"net.minecraft.core.RegistryAccess$RegistryEntry",
	"net.minecraft.world.level.biome.Biome$ClimateSettings"
})
public class OpenedClasses {
}
