package honeydusk.packs.iris.vertices;

import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * A vector of up to four parts between -1 and 1 in one int, a signed byte each, x in the lowest.
 */
public class NormI8 {
	public static int pack(Vector3f vector) {
		return pack(vector.x(), vector.y(), vector.z(), 0.0f);
	}

	public static int pack(Vector3f vector, float w) {
		return pack(vector.x(), vector.y(), vector.z(), w);
	}

	public static int pack(float x, float y, float z, float w) {
		return part(x) | part(y) << 8 | part(z) << 16 | part(w) << 24;
	}

	private static int part(float value) {
		return (int) (value * 127.0f) & 0xFF;
	}

	private static float value(int packed, int shift) {
		return (byte) (packed >> shift) / 127.0f;
	}

	public static float unpackX(int packed) {
		return value(packed, 0);
	}

	public static float unpackY(int packed) {
		return value(packed, 8);
	}

	public static float unpackZ(int packed) {
		return value(packed, 16);
	}

	public static float unpackW(int packed) {
		return value(packed, 24);
	}

	public static Vector4fc unpack4(int packed) {
		return new Vector4f(unpackX(packed), unpackY(packed), unpackZ(packed), unpackW(packed));
	}
}
