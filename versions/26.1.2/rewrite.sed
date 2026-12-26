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
s/if (draws instanceof SectionRuns runs) runs\.draw(pass, index, type, land\.chunkSectionInfos());/if (!draws.isEmpty()) pass.drawMultipleIndexed(draws, index, type, List.of("ChunkSection"), land.chunkSectionInfos());/
/method = "writeSortedIndexBuffer"/,/^    }$/d
s/target = "Lorg\/lwjgl\/opengl\/GL33C;glTexBuffer(III)V"/target = "Lorg\/lwjgl\/opengl\/GL31;glTexBuffer(III)V"/
s/^\( *\)FrameStats\.sectionsInSight = visible\.size();/\1dispatcher.uploadGlobalGeomBuffersToGPU();\n\1FrameStats.sectionsInSight = visible.size();/
s/collector\.submitMovingBlock(pose, moving, 0)/collector.submitMovingBlock(pose, moving)/
s/game\.gui\.screen()/game.screen/g
s/game\.gui\.setScreen/game.setScreen/g
s/game\.gui\.hud\.isHidden()/game.options.hideGui/g
s/game\.gui\.hud\.toggle()/game.options.hideGui = !game.options.hideGui/g
s/^\( *\)renderer\.update(delta);/\1renderer.update(delta, true);/
s/import net\.minecraft\.client\.gui\.Hud;/import net.minecraft.client.gui.Gui;/
s/@Mixin(Hud\.class)/@Mixin(Gui.class)/
s/\.gui\.screen()/.screen/
s/\.gui\.toastManager()/.getToastManager()/
s/import net\.minecraft\.client\.renderer\.chunk\.SectionCopy;/import org.spongepowered.asm.mixin.injection.Coerce;/
s/honeydusk\$once(SectionCopy section/honeydusk$once(@Coerce Object section/
s/section\.getBlockState(pos)/((SectionCopyAccess) section).honeydusk$state(pos)/g
s/GpuFormat\.D32_FLOAT/TextureFormat.DEPTH32/
s/com\.mojang\.blaze3d\.PrimitiveTopology;/com.mojang.blaze3d.vertex.VertexFormat;/
s/getSequentialBuffer(PrimitiveTopology\.QUADS)/getSequentialBuffer(VertexFormat.Mode.QUADS)/
s/collideBoundingBox(Lnet\/minecraft\/world\/phys\/shapes\/CollisionContext;/collideBoundingBox(Lnet\/minecraft\/world\/entity\/Entity;/
s/honeydusk\$way(CollisionContext source/honeydusk$way(Entity source/
s#Lcom/mojang/blaze3d/systems/CommandEncoder;submit()V#Lcom/mojang/blaze3d/systems/RenderSystem;flipFrame(Lcom/mojang/blaze3d/TracyFrameCapture;)V#g
s/game\.gui\.overlay()/game.getOverlay()/g
s/minecraft\.gui\.overlay()/minecraft.getOverlay()/
s/method = "render", ordinal = 1, argsOnly = true/method = "renderLevel", ordinal = 1, argsOnly = true/
s/RenderSection\$CompileTask"/RenderSection$RebuildTask"/
/^import honeydusk\.shader\.HerdShader;$/d
s/HerdShader\.source(name, \(BodyFog\.source(name, Glint\.source(name, text))\))/\1/
s/SectionTaskDynamicQueue/CompileTaskDynamicQueue/g
s/sectionsWaitingForChunkLoads/chunksWaitingForNeighbors/g
s/levelRenderer\.visibleSections()/levelRenderer.getVisibleSections()/
s/target = "Lnet\/minecraft\/client\/gui\/Gui;extractRenderState(Lnet\/minecraft\/client\/DeltaTracker;ZZ)V"/target = "Lnet\/minecraft\/client\/gui\/Gui;extractRenderState(Lnet\/minecraft\/client\/gui\/GuiGraphicsExtractor;Lnet\/minecraft\/client\/DeltaTracker;)V"/g
s/method = "extract", at = @At(value = "INVOKE"/method = "extractGui", at = @At(value = "INVOKE"/
s/target = "Lnet\/minecraft\/client\/gui\/render\/GuiRenderer;render()V"/target = "Lnet\/minecraft\/client\/gui\/render\/GuiRenderer;render(Lcom\/mojang\/blaze3d\/buffers\/GpuBufferSlice;)V"/
s/method = {"compileAsync", "compileSync"}/method = {"rebuildSectionAsync", "compileSync"}/
