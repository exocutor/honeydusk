package honeydusk.burden;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

// the steps of a world of one's own, which are taken beside the picture and make the world late, not the frame long
public final class Ticks {
    // how much of what was seen is left with each look, and from which part of a step on a place is named
    private static final double KEPT = 0.85, WORTH = 0.15;
    // another place takes over the name when it was met so much more often
    private static final double PASS = 1.25;

    private static final class Spot {
        final Kind kind;
        double met, x, z;

        Spot(Kind kind) { this.kind = kind; }
    }

    // what the server has at work, written by its thread and looked at once a frame
    public static volatile Object busy;
    public static boolean asked;
    // whether steps take too long, and how long they take and may take in milliseconds
    public static boolean late;
    public static double length, limit;
    // the place met most often, nothing while none stands out
    public static String words = "";
    public static double cost, share, x, z;

    private static final Map<Kind, Long2ObjectOpenHashMap<Spot>> SPOTS = new IdentityHashMap<>();
    private static double looks;
    private static Spot named;

    private Ticks() {}

    static void forget() {
        asked = late = false;
        busy = null;
        words = "";
        named = null;
        looks = 0.0;
        SPOTS.clear();
    }

    static void look() {
        looks++;
        Object body = busy;
        if (body == null) return;
        double atX, atY, atZ;
        Kind kind;
        if (body instanceof Entity entity) {
            kind = Kind.of(entity);
            atX = entity.getX();
            atY = entity.getY();
            atZ = entity.getZ();
        } else {
            BlockPos pos = body instanceof BlockEntity block ? block.getBlockPos() : (BlockPos) body;
            kind = body instanceof BlockEntity ? Kind.of(body) : Kind.UPDATES;
            atX = pos.getX() + 0.5;
            atY = pos.getY();
            atZ = pos.getZ() + 0.5;
        }
        var spots = SPOTS.computeIfAbsent(kind, made -> new Long2ObjectOpenHashMap<>());
        long key = SectionPos.asLong(BlockPos.containing(atX, atY, atZ));
        var spot = spots.get(key);
        if (spot == null) spots.put(key, spot = new Spot(kind));
        spot.met++;
        spot.x += (atX - spot.x) / Math.min(16.0, spot.met);
        spot.z += (atZ - spot.z) / Math.min(16.0, spot.met);
    }

    static void sort() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            if (late || asked) forget();
            return;
        }
        length = server.getAverageTickTimeNanos() / 1.0e6;
        limit = server.tickRateManager().nanosecondsPerTick() / 1.0e6;
        late = length > limit * (late ? 0.94 : 1.0);
        asked = length > limit * 0.85;
        if (!asked) {
            forget();
            return;
        }
        Spot most = null;
        double best = 0.0, held = 0.0;
        for (var spots : SPOTS.values()) {
            for (var entry : spots.long2ObjectEntrySet()) {
                double met = around(spots, entry.getLongKey());
                if (entry.getValue() == named) held = met;
                if (met <= best) continue;
                best = met;
                most = entry.getValue();
            }
        }
        if (held * PASS >= best) {
            best = held;
        } else {
            named = most;
        }
        share = looks > 0.0 ? best / looks : 0.0;
        boolean stands = named != null && looks > 40.0 && share >= WORTH;
        words = stands ? named.kind.words() : "";
        if (stands) {
            cost = share * length;
            middle();
        }
        looks *= KEPT;
        for (var spots : SPOTS.values()) {
            spots.values().removeIf(spot -> (spot.met *= KEPT) < 0.05);
        }
    }

    // where the middle of the named place is, all the sections around it taken together
    private static void middle() {
        var spots = SPOTS.get(named.kind);
        double met = 0.0, sumX = 0.0, sumZ = 0.0;
        for (Spot spot : spots.values()) {
            if (Math.abs(spot.x - named.x) > 32.0 || Math.abs(spot.z - named.z) > 32.0) continue;
            met += spot.met;
            sumX += spot.x * spot.met;
            sumZ += spot.z * spot.met;
        }
        if (met == 0.0) return;
        x = sumX / met;
        z = sumZ / met;
    }

    // a farm may lie across several sections
    private static double around(Long2ObjectOpenHashMap<Spot> spots, long section) {
        double met = 0.0;
        for (int side = 0; side < 27; side++) {
            var spot = spots.get(SectionPos.offset(section, side % 3 - 1, side / 3 % 3 - 1, side / 9 - 1));
            if (spot != null) met += spot.met;
        }
        return met;
    }
}
