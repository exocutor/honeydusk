package honeydusk.packs.start;

import honeydusk.packs.PackState;
import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gui.screen.ShaderPackScreen;
import honeydusk.packs.land.LightLand;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;

// puts packs on and off for the rest of the mod
public final class PackRunner implements PackState.Runner {
    private String trouble;

    @Override
    public List<String> names() {
        try {
            return Iris.getShaderpacksDirectoryManager().enumerate();
        } catch (IOException unreadable) {
            Iris.logger.error("Could not look into the folder of the packs", unreadable);
            return List.of();
        }
    }

    @Override
    public String worn() {
        var config = Iris.getIrisConfig();
        return config == null || !config.areShadersEnabled() ? null : config.getShaderPackName().orElse(null);
    }

    @Override
    public void wear(String name) {
        var config = Iris.getIrisConfig();
        if (name != null) config.setShaderPackName(name);
        config.setShadersEnabled(name != null);
        trouble = null;
        try {
            config.save();
            Iris.reload();
        } catch (IOException | RuntimeException failed) {
            trouble = failed.getMessage() == null ? failed.toString() : failed.getMessage();
            Iris.logger.error("Could not put on the pack " + name, failed);
        }
    }

    @Override
    public Screen settings(Screen parent) { return worn() == null ? null : new ShaderPackScreen(parent); }

    @Override
    public Path folder() { return Iris.getShaderpacksDirectory(); }

    @Override
    public String trouble() { return trouble != null || PackState.drawing ? trouble : Iris.getFailure(); }

    @Override
    public ObjectArrayList<RenderSection> withUnbuilt(ObjectArrayList<RenderSection> visible) { return LightLand.withUnbuilt(visible); }
}
