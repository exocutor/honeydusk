package honeydusk;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Set;

// what this game goes without. a switch that cannot work for it stands in the settings locked, with a note that says what is missing,
// and one that does less for it stays free and only has the note
public final class Lacks {
    // the switches that work through Vulkan alone, by their keys
    private static final Set<String> VULKAN = Set.of();
    // the switches that work anywhere and do more through Vulkan
    private static final Set<String> MORE_WITH_VULKAN = Set.of("land-sight");
    private static final boolean HAS_VULKAN = present("com/mojang/renderpearl/backend/vulkan") || present("com/mojang/blaze3d/vulkan");

    private Lacks() {}

    // what a switch lacks, or null. the words for it are honeydusk.lacks.<what>
    public static String of(String key) { return VULKAN.contains(key) ? missing() : null; }

    // what a switch would do more with, or null. the words for it are honeydusk.partly.<what>, and with .about the longer ones
    public static String partly(String key) { return MORE_WITH_VULKAN.contains(key) ? missing() : null; }

    private static String missing() {
        if (!HAS_VULKAN) return "version";
        // options are read before the game has opened its device
        if (RenderSystem.tryGetDevice() == null) return null;
        return RenderSystem.getDevice().getDeviceInfo().backendName().equals("Vulkan") ? null : "vulkan";
    }

    private static boolean present(String folder) { return Lacks.class.getClassLoader().getResource(folder + "/VulkanDevice.class") != null; }
}
