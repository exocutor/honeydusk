package honeydusk.render;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.util.Util;

// a tick of the server brings many chunks at once. Reading them, taking in their light and handing their blocks to the workers
// is spread over several frames, in order, and shares one part of each frame's time
public final class LandPace {
    // a packet waiting for the render thread
    public interface Waiting {
        Packet<?> honeydusk$packet();
    }

    private static final long LEAST_NANOS = 3_000_000L, LONGEST_NANOS = 50_000_000L;
    // what a stage gets even where those before it took all there was
    private static final long STAGE_NANOS = 1_500_000L;
    private static final int SHARE = 4;
    private static long begun, room, spent, since, left, rested;
    private static boolean resting;

    private LandPace() {}

    public static void begin() {
        long now = Util.getNanos();
        room = Math.max(LEAST_NANOS, (now - begun) / SHARE);
        begun = now;
        spent = 0L;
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
        spent = now - begun;
        return resting = true;
    }

    public static void done() {
        since = 0L;
        spent = Util.getNanos() - begun;
    }

    // how long the next stage may take
    public static long room() { return Math.max(STAGE_NANOS, room - spent); }

    public static void worked(long nanos) { spent += nanos; }

    // runs only while packets are read: the server sends as many chunks as the client says it can read
    public static long clock() { return Util.getNanos() - rested; }
}
