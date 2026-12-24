package honeydusk.packs.start;

import honeydusk.Platform;
import honeydusk.packs.PackState;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

// lets the mixins of the shader packs in only when the switch is on and no other mod does the same work
public final class PacksPlugin implements IMixinConfigPlugin {
    private static GameOpening opening;

    @Override
    public void onLoad(String mixins) {
        if (PackState.running || PackState.OTHER || !wanted()) return;
        try (var list = new BufferedReader(new InputStreamReader(
                PacksPlugin.class.getResourceAsStream("/honeydusk/packs/game.open"), StandardCharsets.UTF_8))) {
            opening = new GameOpening(list);
            PackState.running = true;
        } catch (IOException unreadable) {
            throw new java.io.UncheckedIOException(unreadable);
        }
    }

    // the mod itself has not started yet here, so its settings are read from their file
    private static boolean wanted() {
        String value = System.getProperty("honeydusk.shader-packs");
        if (value == null) {
            Path file = (Platform.NEOFORGE ? NeoForge.config() : Fabric.config()).resolve("honeydusk.properties");
            if (!Files.isRegularFile(file)) return false;
            var settings = new Properties();
            try (var text = Files.newBufferedReader(file)) {
                settings.load(text);
            } catch (IOException | IllegalArgumentException unreadable) {
                return false;
            }
            value = settings.getProperty("shader-packs", "false");
        }
        return "true".equalsIgnoreCase(value.strip());
    }

    private static final class Fabric {
        static Path config() { return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir(); }
    }

    private static final class NeoForge {
        static Path config() { return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get(); }
    }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        return PackState.running;
    }

    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (opening != null) opening.open(node);
    }

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public void acceptTargets(Set<String> mine, Set<String> others) {}

    // the list of mixins is made when the mod is built
    @Override
    public List<String> getMixins() {
        if (!PackState.running) return null;
        try (var list = new BufferedReader(new InputStreamReader(
                PacksPlugin.class.getResourceAsStream("/honeydusk/packs/mixins"), StandardCharsets.UTF_8))) {
            return list.lines().filter(mixin -> Platform.NEOFORGE || !mixin.startsWith("forge.")).toList();
        } catch (IOException unreadable) {
            throw new java.io.UncheckedIOException(unreadable);
        }
    }

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
