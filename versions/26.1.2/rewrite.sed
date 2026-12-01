s/game\.levelExtractor\.setSectionDirty/game.levelRenderer.setSectionDirty/
s/minecraft\.gui\.setScreen/minecraft.setScreen/
s/\.levelExtractor\.allChanged/.levelRenderer.allChanged/
s/getDevice()\.getDeviceInfo()\.backendName()/getDevice().getBackendName()/
s/LightCoordsUtil\.getLightCoords(/net.minecraft.client.renderer.LevelRenderer.getLightCoords(/
s/gameRenderer\.mainCamera()/gameRenderer.getMainCamera()/
s/gameRenderer\.gameRenderState()/gameRenderer.getGameRenderState()/
s/getDevice()\.getDeviceInfo()\.isZZeroToOne()/getDevice().isZZeroToOne()/
s/com\.mojang\.blaze3d\.GpuFormat/com.mojang.blaze3d.textures.TextureFormat/
s/GpuFormat\.RGBA8_UNORM/TextureFormat.RGBA8/
s/Minecraft\.getInstance()\.gameRenderer\.mainRenderTarget()/Minecraft.getInstance().getMainRenderTarget()/
s/\bentityFormat\b/fullFormat/g
s/\bblockFormat\b/fastFormat/g
s/com\.mojang\.blaze3d\.IndexType\b/com.mojang.blaze3d.vertex.VertexFormat.IndexType/g
s/renderSection\.resortTransparency()/renderSection.resortTransparency(net.minecraft.client.Minecraft.getInstance().levelRenderer.getSectionRenderDispatcher())/
s/getDevice()\.getDeviceInfo()\.name()/getDevice().getRenderer()/
s/getVertexFormatBinding(0)\.getVertexSize()/getVertexFormat().getVertexSize()/
s/Minecraft\.getInstance()\.levelRenderer\.viewArea()/((honeydusk.mixin.LevelRendererAccess) Minecraft.getInstance().levelRenderer).honeydusk$viewArea()/
s/level\.getPrecipitationAt(place)/level.getBiome(place).value().getPrecipitationAt(place, level.getSeaLevel())/
s/area\.getRenderSectionAt(/((honeydusk.mixin.ViewAreaAccess) area).honeydusk$sectionAt(/
/method = "writeSortedIndexBuffer"/,/^    }$/d
s/target = "Lorg\/lwjgl\/opengl\/GL33C;glTexBuffer(III)V"/target = "Lorg\/lwjgl\/opengl\/GL31;glTexBuffer(III)V"/
s/^\( *\)FrameStats\.sectionsInSight = visible\.size();/\1dispatcher.uploadGlobalGeomBuffersToGPU();\n\1FrameStats.sectionsInSight = visible.size();/
