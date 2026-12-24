package honeydusk.packs.iris.pbr.format;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public class TextureFormatRegistry {
	public static final TextureFormatRegistry INSTANCE = new TextureFormatRegistry();

	static {
		INSTANCE.register("lab-pbr", LabPBRTextureFormat::new);
	}

	private final Map<String, TextureFormat.Factory> factoryMap = new HashMap<>();

	public void register(String name, TextureFormat.Factory factory) {
		factoryMap.put(name, factory);
	}

	public TextureFormat.@Nullable Factory getFactory(String name) {
		return factoryMap.get(name);
	}
}
