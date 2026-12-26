s/pass\.setUniform(name, view, sampler)/pass.bindTexture(name, view, sampler)/
s/sky\.skyColor != null/true/
s/sky\.sunriseAndSunsetColor == null/false/g
s/sky\.sunriseAndSunsetColor\.x()/net.minecraft.util.ARGB.redFloat(sky.sunriseAndSunsetColor)/g
s/sky\.sunriseAndSunsetColor\.y()/net.minecraft.util.ARGB.greenFloat(sky.sunriseAndSunsetColor)/g
s/sky\.sunriseAndSunsetColor\.z()/net.minecraft.util.ARGB.blueFloat(sky.sunriseAndSunsetColor)/g
s/sky\.sunriseAndSunsetColor\.w()/net.minecraft.util.ARGB.alphaFloat(sky.sunriseAndSunsetColor)/g
s/RenderSystem\.getCompiledPipeline(\([^()]*\))/\1/
s/\.setUniform("Sampler/.bindTexture("Sampler/
s/sky\.skyColor\.x()/net.minecraft.util.ARGB.redFloat(sky.skyColor)/g
s/sky\.skyColor\.y()/net.minecraft.util.ARGB.greenFloat(sky.skyColor)/g
s/sky\.skyColor\.z()/net.minecraft.util.ARGB.blueFloat(sky.skyColor)/g
s/com\.mojang\.renderpearl\.api\.buffers\.GpuBuffer\b/com.mojang.blaze3d.buffers.GpuBuffer/g
s/com\.mojang\.renderpearl\.api\.buffers\.GpuBufferSlice\b/com.mojang.blaze3d.buffers.GpuBufferSlice/g
s/com\.mojang\.renderpearl\.api\.commands\.RenderPass\b/com.mojang.blaze3d.systems.RenderPass/g
s/com\.mojang\.renderpearl\.api\.GpuFormat\b/com.mojang.blaze3d.GpuFormat/g
s/com\.mojang\.renderpearl\.api\.pipeline\.BlendFunction\b/com.mojang.blaze3d.pipeline.BlendFunction/g
s/com\.mojang\.renderpearl\.api\.pipeline\.ColorTargetState\b/com.mojang.blaze3d.pipeline.ColorTargetState/g
s/com\.mojang\.renderpearl\.api\.pipeline\.CompareOp\b/com.mojang.blaze3d.platform.CompareOp/g
s/com\.mojang\.renderpearl\.api\.pipeline\.DepthStencilState\b/com.mojang.blaze3d.pipeline.DepthStencilState/g
s/com\.mojang\.renderpearl\.api\.pipeline\.IndexType\b/com.mojang.blaze3d.IndexType/g
s/com\.mojang\.renderpearl\.api\.pipeline\.PrimitiveTopology\b/com.mojang.blaze3d.PrimitiveTopology/g
s/com\.mojang\.renderpearl\.api\.pipeline\.RenderPipeline\b/com.mojang.blaze3d.pipeline.RenderPipeline/g
s/com\.mojang\.renderpearl\.api\.pipeline\.ShaderType\b/com.mojang.blaze3d.shaders.ShaderType/g
s/com\.mojang\.renderpearl\.backend\.vulkan\.VulkanBackend\b/com.mojang.blaze3d.vulkan.VulkanBackend/g
s/com\.mojang\.renderpearl\.api\.textures\.FilterMode\b/com.mojang.blaze3d.textures.FilterMode/g
s/com\.mojang\.renderpearl\.api\.textures\.GpuTexture\b/com.mojang.blaze3d.textures.GpuTexture/g
s/com\.mojang\.renderpearl\.api\.textures\.GpuTextureView\b/com.mojang.blaze3d.textures.GpuTextureView/g
s/com\.mojang\.renderpearl\.api\.vertex\.VertexFormat\b/com.mojang.blaze3d.vertex.VertexFormat/g
s/com\.mojang\.renderpearl\.api\.pipeline\.BlendFactor\b/com.mojang.blaze3d.platform.BlendFactor/g
s/com\.mojang\.renderpearl\.backend\.opengl/com.mojang.blaze3d.opengl/g
s/uploader\.setUniform("ChunkSection"/uploader.upload("ChunkSection"/
s#Lcom/mojang/renderpearl/api/device/GpuDevice;#Lcom/mojang/blaze3d/systems/GpuDevice;#g
s#com/mojang/renderpearl/backend/opengl#com/mojang/blaze3d/opengl#g
s/import net\.minecraft\.client\.renderer\.DynamicGpuData\.IndexedDraw;/import honeydusk.render.IndexedDraw;/
s/import net\.minecraft\.client\.renderer\.DynamicGpuData\.ChunkSectionInfo;/import honeydusk.render.ChunkSectionInfo;/
s/Util\.toMillis(fadeSeconds)/0L/
s/getVisibility(\(.*\), fadeMillis)/getVisibility(\1)/
s/layer\.pipeline(false)/layer.pipeline()/
s/isEntityVisible(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDDFJ)Z/isEntityVisible(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDD)Z/
s/double z, float partialTicks, long fade)/double z)/
s/double z, float partialTicks, long fade, CallbackInfoReturnable/double z, CallbackInfoReturnable/
s/isEntityVisible(entity, frustum, x, y, z, partialTicks, fade)/isEntityVisible(entity, frustum, x, y, z)/
s/shouldRender(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDDF)Z/shouldRender(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDD)Z/
s/Frustum frustum, double x, double y, double z, float partialTicks) {/Frustum frustum, double x, double y, double z) {/
s/shouldRender(entity, frustum, x, y, z, partialTicks)/shouldRender(entity, frustum, x, y, z)/
s/Lnet\/minecraft\/client\/renderer\/texture\/UvMapping;I)V/Lnet\/minecraft\/client\/renderer\/texture\/TextureAtlasSprite;ILnet\/minecraft\/client\/renderer\/feature\/ModelFeatureRenderer$CrumblingOverlay;)V/
s/UvMapping sprite, int outline\([),]\)/TextureAtlasSprite sprite, int outline, net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay crumbling\1/
s/light, overlay, color, sprite, outline);/light, overlay, color, sprite, outline, crumbling);/
s/renderer\.texture\.UvMapping;/renderer.texture.TextureAtlasSprite;/
s/submit\.uvMapping()/submit.sprite()/g
/^    @Override$/{N;/setUv3/d}
s/IILnet\/minecraft\/resources\/Identifier;Z)V"))/IILnet\/minecraft\/resources\/Identifier;)V"))/
s/setTooltipForNextFrame(font, lines, image, x, y, style, focused)/setTooltipForNextFrame(font, lines, image, x, y, style)/
s/(graphics, font, lines, image, stack, x, y, style, focused)/(graphics, font, lines, image, stack, x, y, style)/
s/int\.class, int\.class, Identifier\.class, boolean\.class)/int.class, int.class, Identifier.class)/
s/^\( *\)Identifier style, boolean focused) {/\1Identifier style) { boolean focused = false;/
s/ExecuteInfo(pool\.vertices\.buffer, null, indices\.type(), 0, 0, pool\.vertices\.end \/ 4 \* 6, PrimitiveTopology\.QUADS), pass)/ExecuteInfo(pool.vertices.buffer, indices.getBuffer(pool.vertices.end \/ 4 * 6), indices.type(), 0, 0, pool.vertices.end \/ 4 * 6))/
s/SpriteGetter;I)V"))/SpriteGetter;ILnet\/minecraft\/client\/renderer\/feature\/ModelFeatureRenderer$CrumblingOverlay;)V"))/
/method = "executeSolid"/,/^    }$/d
s/method = "setupDraw"/method = "trySetup"/
s/\bpose\.rotate(Axis\.\([XYZ]P\), \(.*\));$/pose.mulPose(Axis.\1.rotation(\2));/
s#Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;#Lcom/mojang/blaze3d/pipeline/RenderPipeline;#g
s/com\.mojang\.blaze3d\.Blaze3D\.openPath(/net.minecraft.util.Util.getPlatform().openPath(/
s/^\( *\)renderer\.render();/\1renderer.render(delta, true);/
s#Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;#Lcom/mojang/blaze3d/buffers/GpuBufferSlice;#g
s#com/mojang/renderpearl/api/pipeline/RenderPipeline\$Builder#com/mojang/blaze3d/pipeline/RenderPipeline$Builder#g
s/((ItemQuads) given\[6\])\.all()/(java.util.List<BakedQuad>) given[6]/
/import net\.minecraft\.client\.resources\.model\.geometry\.ItemQuads;/d
s/MANY_DRAWS = true/MANY_DRAWS = false/
s/getText(SignTextSlot\.FRONT)/getFrontText()/g
s/getText(SignTextSlot\.BACK)/getBackText()/g
/import net\.minecraft\.world\.level\.block\.entity\.SignTextSlot;/d
s/private static TextFeatureRenderer\.Content\.Text written(.*/private static TextFeatureRenderer.Submit written(TextFeatureRenderer.Submit submit) { return submit; }/
s/com\.mojang\.renderpearl\.api\.commands\.GpuFence\b/com.mojang.blaze3d.buffers.GpuFence/g
s/com\.mojang\.renderpearl\.api\.commands\.GpuQueryPool\b/com.mojang.blaze3d.systems.GpuQueryPool/g
s#Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V#Lcom/mojang/blaze3d/systems/CommandEncoder;submit()V#g
s#pollEvents(Lcom/mojang/blaze3d/platform/SDLEventHandler;)V#pollEvents()V#
s#Lcom/mojang/renderpearl/api/device/GpuSurface;#Lcom/mojang/blaze3d/systems/GpuSurface;#g
s/com\.mojang\.renderpearl\.api\.pipeline\.BindGroupLayout\b/com.mojang.blaze3d.pipeline.BindGroupLayout/g
s/com\.mojang\.renderpearl\.api\.pipeline\.UniformType\b/com.mojang.blaze3d.shaders.UniformType/g
s/com\.mojang\.renderpearl\.api\.commands\.CommandEncoder\b/com.mojang.blaze3d.systems.CommandEncoder/g
s/honeydusk$box(Entity entity, float partialTicks)/honeydusk$box(Entity entity)/
s/honeydusk$box(entity, 1\.0f)/honeydusk$box(entity)/
s/^@Mixin({BlockModelFeatureRenderer\.Submit\.class, /&net.minecraft.client.renderer.feature.NameTagFeatureRenderer.Submit.class, /
s/ROUGH = false/ROUGH = true/
