package honeydusk.packs.iris.shadows.frustum;

// says which chunk sections a shadow frustum lets through, in blocks of the world
public interface SectionFilter {
	// models may reach out of their section
	double MARGIN = 1.125;

	boolean sees(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);

	default boolean seesSection(int x, int y, int z) {
		return this.sees(x - MARGIN, y - MARGIN, z - MARGIN, x + 16 + MARGIN, y + 16 + MARGIN, z + 16 + MARGIN);
	}
}
