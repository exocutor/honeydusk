package honeydusk;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

// leaves out what works on the game's own sections, faces and creature batches where Sodium has its own
public final class Mixins implements IMixinConfigPlugin {
    private static final Set<String> LAND = Set.of("BakedQuadWriteMixin", "BlocksBesideFabricMixin", "BufferBuilderMixin", "ChunkArrivalMixin", "CompileOrderMixin", "CompiledSectionMeshMixin",
            "CoverBlockMixin", "CoverMixin", "DoorCompileMixin", "EntityCullMixin", "FaceShapesMixin", "FarLandMixin", "FluidMurkMixin", "FluidRendererMixin", "FluidShoreMixin", "IndexedDrawMixin",
            "LampSectionMixin", "LampTintMixin", "LandAgainMixin", "LandAskedMixin", "LandLockMixin", "LandPipelineMixin", "LandStepMixin", "LayerPipelineMixin", "LevelRendererMixin",
            "LightCacheMixin", "MeshOrderMixin", "MeshedBlocksMixin", "ModelBlockRendererMixin", "ModelCubeMixin", "PacksReadMixin", "PicturesLaidMixin", "RegionStatesMixin", "RegionTakenMixin",
            "RenderSectionMarkMixin", "SectionBlocksMixin", "SectionCompilerMixin", "SectionDirtyMixin", "SectionDirtyStateMixin", "SectionFaceMixin", "SectionLetGoMixin", "SectionLookMixin",
            "SectionOrderMixin", "SectionResultsMixin", "SectionRingMixin", "SectionSightMixin", "SectionWalkMixin", "SectionWalkNodesMixin", "SectionWalkPaceMixin", "SectionWalkStateMixin",
            "SectionWalkStopsMixin", "SkyUnseenMixin", "SortStateMixin", "StagingWaitMixin", "SunMapMixin", "TaskHandMixin", "TaskInboxMixin",
            "TerrainClockMixin", "TerrainPipelineMixin", "TerrainSunMixin", "VisibleListMixin", "VisibleSectionsMixin");

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        if (!Platform.SODIUM) return !name.equals("DoorBesideSodiumMixin") && (Platform.INDIGO || !name.equals("BlocksBesideFabricMixin"));
        return !LAND.contains(name) && !name.startsWith("EntityPace");
    }

    @Override public void onLoad(String mixinPackage) {}

    @Override public String getRefMapperConfig() { return null; }

    @Override public void acceptTargets(Set<String> own, Set<String> others) {}

    @Override public List<String> getMixins() { return null; }

    @Override public void preApply(String target, ClassNode type, String mixin, IMixinInfo info) {}

    @Override public void postApply(String target, ClassNode type, String mixin, IMixinInfo info) {}
}
