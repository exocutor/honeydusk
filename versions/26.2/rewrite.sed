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
s/com\.mojang\.renderpearl\.api\.textures\.FilterMode\b/com.mojang.blaze3d.textures.FilterMode/g
s/com\.mojang\.renderpearl\.api\.textures\.GpuTexture\b/com.mojang.blaze3d.textures.GpuTexture/g
s/com\.mojang\.renderpearl\.api\.textures\.GpuTextureView\b/com.mojang.blaze3d.textures.GpuTextureView/g
s/com\.mojang\.renderpearl\.api\.vertex\.VertexFormat\b/com.mojang.blaze3d.vertex.VertexFormat/g
s/com\.mojang\.renderpearl\.api\.pipeline\.BlendFactor\b/com.mojang.blaze3d.platform.BlendFactor/g
s/com\.mojang\.renderpearl\.backend\.opengl/com.mojang.blaze3d.opengl/g
s#com/mojang/renderpearl/backend/opengl#com/mojang/blaze3d/opengl#g
s/import net\.minecraft\.client\.renderer\.DynamicGpuData\.IndexedDraw;/import honeydusk.render.IndexedDraw;/
s/import net\.minecraft\.client\.renderer\.DynamicGpuData\.ChunkSectionInfo;/import honeydusk.render.ChunkSectionInfo;/
s/Util\.toMillis(fadeSeconds)/0L/
s/getVisibility(\(.*\), fadeMillis)/getVisibility(\1)/
s/layer\.pipeline(false)/layer.pipeline()/
s/isEntityVisible(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDDFJ)Z/isEntityVisible(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDD)Z/
s/double z, float partialTicks, long fade)/double z)/
s/isEntityVisible(entity, frustum, x, y, z, partialTicks, fade)/isEntityVisible(entity, frustum, x, y, z)/
s/shouldRender(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDDF)Z/shouldRender(Lnet\/minecraft\/world\/entity\/Entity;Lnet\/minecraft\/client\/renderer\/culling\/Frustum;DDD)Z/
s/Frustum frustum, double x, double y, double z, float partialTicks) {/Frustum frustum, double x, double y, double z) {/
s/shouldRender(entity, frustum, x, y, z, partialTicks)/shouldRender(entity, frustum, x, y, z)/
s/Lnet\/minecraft\/client\/renderer\/texture\/UvMapping;I)V/Lnet\/minecraft\/client\/renderer\/texture\/TextureAtlasSprite;ILnet\/minecraft\/client\/renderer\/feature\/ModelFeatureRenderer$CrumblingOverlay;)V/
s/UvMapping sprite, int outline)/TextureAtlasSprite sprite, int outline, net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay crumbling)/
s/light, overlay, color, sprite, outline);/light, overlay, color, sprite, outline, crumbling);/
s/renderer\.texture\.UvMapping;/renderer.texture.TextureAtlasSprite;/
s/submit\.uvMapping()/submit.sprite()/g
/^    @Override$/{N;/setUv3/d}
s/IILnet\/minecraft\/resources\/Identifier;Z)V"))/IILnet\/minecraft\/resources\/Identifier;)V"))/
s/setTooltipForNextFrame(font, lines, image, x, y, style, focused)/setTooltipForNextFrame(font, lines, image, x, y, style)/
s/^\( *\)Identifier style, boolean focused) {/\1Identifier style) { boolean focused = false;/
s/ExecuteInfo(pool\.buffer, null, indices\.type(), 0, 0, pool\.end \/ 4 \* 6, PrimitiveTopology\.QUADS), pass)/ExecuteInfo(pool.buffer, indices.getBuffer(pool.end \/ 4 * 6), indices.type(), 0, 0, pool.end \/ 4 * 6))/
s/SpriteGetter;I)V"))/SpriteGetter;ILnet\/minecraft\/client\/renderer\/feature\/ModelFeatureRenderer$CrumblingOverlay;)V"))/
/method = "executeSolid"/,/^    }$/d
s/method = "setupDraw"/method = "trySetup"/
s/\bpose\.rotate(Axis\.\([XYZ]P\), \(.*\));$/pose.mulPose(Axis.\1.rotation(\2));/
