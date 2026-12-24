package honeydusk.packs.iris.pipeline.transform;

import java.util.LinkedHashMap;
import java.util.Map;

/** a map of a limited size that lets go of what was not asked for the longest */
public final class Cache<K, V> extends LinkedHashMap<K, V> {
	private final int limit;

	public Cache(int limit) {
		super(16, 0.75F, true);
		this.limit = limit;
	}

	@Override
	protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
		return this.size() > this.limit;
	}
}
