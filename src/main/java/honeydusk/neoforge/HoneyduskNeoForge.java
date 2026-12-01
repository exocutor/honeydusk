package honeydusk.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import honeydusk.Honeydusk;

@Mod(value = "honeydusk", dist = Dist.CLIENT)
public final class HoneyduskNeoForge {
    public HoneyduskNeoForge() {
        Honeydusk.start(FMLPaths.CONFIGDIR.get());
    }
}