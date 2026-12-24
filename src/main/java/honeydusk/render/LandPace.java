package honeydusk.render;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.util.Util;

// a tick of the server brings many chunks at once, they are read over several frames and in their order
public final class LandPace {
    // a packet waiting for the render thread
    public interface Waiting {
        Packet<?> honeydusk$packet();
    }

    private static final long LEAST_NANOS = 3_000_000L, LONGEST_NANOS = 50_000_000L;
    private static final int SHARE = 4;
    private static long begun, room, since, left, rested;
    private static boolean resting;

    private LandPace() {}

    public static void begin() {
        long now = Util.getNanos();
        room = Math.max(LEAST_NANOS, (now - begun) / SHARE);
        begun = now;
        if (resting) rested += now - left;
        resting = false;
    }

    // whether the packets from this one on wait for the next frame. Nothing waits longer than a tick or past the end of the connection
    public static boolean rests(Waiting next) {
        if (!(next.honeydusk$packet() instanceof ClientboundLevelChunkWithLightPacket)) return false;
        long now = Util.getNanos();
        if (now - begun < room || since != 0L && now - since > LONGEST_NANOS) return false;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.getConnection().isConnected()) return false;
        if (since == 0L) since = now;
        left = now;
        return resting = true;
    }

    public static void done() { since = 0L; }

    // chunks are waiting, so the frame has no time to give away
    public static boolean resting() { return resting; }

    // runs only while packets are read: the server sends as many chunks as the client says it can read
    public static long clock() { return Util.getNanos() - rested; }
}
