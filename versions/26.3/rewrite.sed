s/com\.mojang\.blaze3d\.pipeline\.RenderPipeline\b/com.mojang.renderpearl.api.pipeline.RenderPipeline/g
s/com\.mojang\.blaze3d\.pipeline\.ShaderSource\b/com.mojang.renderpearl.api.pipeline.ShaderSource/g
s#com/mojang/blaze3d/pipeline/RenderPipeline\b#com/mojang/renderpearl/api/pipeline/RenderPipeline#g
s#com/mojang/blaze3d/pipeline/ShaderSource\b#com/mojang/renderpearl/api/pipeline/ShaderSource#g
s/com\.mojang\.blaze3d\.vertex\.VertexFormat\b/com.mojang.renderpearl.api.vertex.VertexFormat/g
s/RenderSystem\.getCompiledPipeline(pipeline, pass\.activeSubpass())/RenderSystem.getCompiledPipeline(pipeline)/
s/(Lnet\/minecraft\/client\/gui\/GuiPipeline;Lnet/(Lcom\/mojang\/renderpearl\/api\/pipeline\/RenderPipeline;Lnet/
s/GuiPipeline pipeline, Identifier/com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, Identifier/
s/public GuiPipeline pipeline()/public com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline()/
s/import net\.minecraft\.client\.gui\.GuiPipeline;/import net.minecraft.client.renderer.RenderPipelines;/
s/GuiPipeline\.TEXTURED/RenderPipelines.GUI_TEXTURED/g
s/import net\.minecraft\.client\.renderer\.pipeline\.RenderPipelines;/import net.minecraft.client.renderer.RenderPipelines;/
/import net\.minecraft\.client\.renderer\.SkyRenderer;/{N;s/.*\n\(import net\.minecraft\.client\.renderer\.RenderPipelines;\)/\1/;s/.*\nimport net\.minecraft\.client\.renderer\.pipeline\.RenderPipelines;/import net.minecraft.client.renderer.RenderPipelines;/}
s/RenderPipelines\.sky(new RenderPipelines\.SkyParameters(SkyRenderer\.SkyElement\.STARS))/RenderPipelines.STARS/
s/public void extractBackground(GuiGraphicsExtractor graphics) {}/public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {}/
s/public void extractRenderState(GuiGraphicsExtractor graphics) {/public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {/
/^        int mouseX = graphics\.mouseX(), mouseY = graphics\.mouseY();$/d
s/super\.extractRenderState(graphics);/super.extractRenderState(graphics, mouseX, mouseY, 0.0f);/
s/honeydusk$notice(GuiGraphicsExtractor graphics, CallbackInfo info)/honeydusk$notice(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo info)/
s/honeydusk$\(panel\|open\|opened\)(GuiGraphicsExtractor graphics, CallbackInfo info)/honeydusk$\1(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial, CallbackInfo info)/
s/honeydusk$bind(GlStateManager state, int target, int framebuffer)/honeydusk$bind(int target, int framebuffer)/
s/getTexture(TextureAtlas\.LOCATION_BLOCKS)\.textureView()/getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView()/
s/) state\._glBindFramebuffer/) GlStateManager._glBindFramebuffer/
/@Shadow @Final private GlStateManager stateManager;/d
s/stateManager\._glBindFramebuffer/GlStateManager._glBindFramebuffer/
s/SimpleSoundInstance\.forUI(event, pitch, volume)/SimpleSoundInstance.forUI(event.value(), pitch, volume)/
s/@Inject(method = "prepare", at = @At("HEAD"))/@Inject(method = "render", at = @At("HEAD"))/
s/honeydusk$prepare(SkyRenderState state, CallbackInfo info)/honeydusk$prepare(com.mojang.renderpearl.api.buffers.GpuBufferSlice fog, SkyRenderState state, CallbackInfo info)/
s/core\/screentriangle/core\/screenquad/g
s/honeydusk$hud\([A-Z][a-z]*\)(GuiGraphicsExtractor graphics, CallbackInfo info)/honeydusk$hud\1(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo info)/
s/honeydusk$rolled(GuiGraphicsExtractor graphics, CallbackInfo info)/honeydusk$rolled(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo info)/
s/packet\.itemId(), packet\.playerId(), packet\.amount()/packet.getItemId(), packet.getPlayerId(), packet.getAmount()/
s/"renderSkyOccluder"/"renderDarkDisc"/
s/return Minecraft\.getInstance()\.options\.improvedFog()\.get();/return false;/
s/RenderSystem\.getCompiledPipelineNullable(pipeline, pass\.activeSubpass())/RenderSystem.getCompiledPipelineNullable(pipeline)/
s/\.pipelineProvider()\.apply(null)/.pipeline()/
s/(ChunkSectionsToRender land, ChunkSectionsToRender\.ImprovedFogTextures fog, FeatureRenderDispatcher\.PreparedFrame features, RenderPass pass, boolean waterMask, CallbackInfo info)/(ChunkSectionsToRender land, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, CallbackInfo info)/
