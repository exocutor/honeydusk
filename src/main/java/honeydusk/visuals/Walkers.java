package honeydusk.visuals;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

// the living things close to the viewer, the viewer first, looked up once a tick for all that gives way to them
final class Walkers {
    private static final int MOST = 24;
    private static final double REACH = 16.0, HEIGHT = 8.0;
    private static final Entity[] near = new Entity[MOST];
    private static int count;

    private Walkers() {}

    static void clear() {
        java.util.Arrays.fill(near, 0, count, null);
        count = 0;
    }

    static void tick(ClientLevel level, Entity viewer) {
        clear();
        near[count++] = viewer;
        for (var entity : level.entitiesForRendering()) {
            if (count >= MOST) break;
            if (entity != viewer && entity instanceof LivingEntity && Math.abs(entity.getX() - viewer.getX()) < REACH && Math.abs(entity.getZ() - viewer.getZ()) < REACH
                    && Math.abs(entity.getY() - viewer.getY()) < HEIGHT) near[count++] = entity;
        }
    }

    static int count() { return count; }

    static Entity at(int index) { return near[index]; }
}
