package honeydusk.render;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

// what the game's list of sections in sight can be trusted for. a walk from the camera finds them, always away from it,
// so what the walk has not reached lies farther off than the chunk that stopped it
public final class Listing {
    // where a walk set out, the chunks it could not enter because they were not loaded, the sections whose new mesh
    // has a way through that it still has to take, and all it has been to
    public record Walk(double x, double y, double z, LongSet stopped, BlockingQueue<RenderSection> opened, List<RenderSection> reached) {}

    // a finished walk with its place, and whether the list still lacks sections it has found since
    public interface Graph {
        Walk honeydusk$walk();

        boolean honeydusk$behind();
    }

    public interface State { Walk honeydusk$walk(); }

    public interface Section {
        // whether the mesh a section was given last lets a walk go on to where the one before it did not
        boolean honeydusk$opens();

        // the number of the walk that has been there
        int honeydusk$walked();

        void honeydusk$walked(int walk);
    }

    // a list from a walk that set out farther from the camera than this belongs to another place
    private static final double APART = 16.0;
    private static final Direction[] SIDES = Direction.values();
    private static final Walk NOWHERE = new Walk(Double.NaN, Double.NaN, Double.NaN, LongSets.EMPTY_SET, new LinkedBlockingQueue<>(), List.of());
    private static final ThreadLocal<LongSet> STOPPED = new ThreadLocal<>();
    // the chunks that stopped the walk when the list was made
    private static final LongArrayList MISSING = new LongArrayList();
    // the sections the walk has gone on from since then
    private static final List<RenderSection> FOUND = new ArrayList<>();

    private static volatile double fromX = Double.NaN, fromY = Double.NaN, fromZ = Double.NaN;
    private static Graph graph;
    private static volatile Walk listed = NOWHERE, begun = NOWHERE;
    // the walk whose sections carry the number, how many of them do, and how many it had been to when the list was made
    private static Walk numbered = NOWHERE;
    private static int number, carrying, reached;

    private Listing() {}

    public static void setsOut() {
        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        fromX = camera.x;
        fromY = camera.y;
        fromZ = camera.z;
    }

    // a walk's chunks are handed on to the state that holds them, on one thread
    public static void stopping(LongSet chunks) { STOPPED.set(chunks); }

    public static Walk begun(List<RenderSection> reached) {
        var stopped = STOPPED.get();
        STOPPED.remove();
        return begun = stopped == null || reached == null ? NOWHERE : new Walk(fromX, fromY, fromZ, stopped, new LinkedBlockingQueue<>(), reached);
    }

    public static boolean opens(SectionMesh before, SectionMesh after) {
        for (var from : SIDES) for (var to : SIDES) if (after.facesCanSeeEachother(from, to) && !before.facesCanSeeEachother(from, to)) return true;
        return false;
    }

    // a section waits for every walk that may have passed it already
    public static void opened(RenderSection section, Walk current) {
        var next = begun;
        var shown = listed;
        if (current != null && current != NOWHERE) current.opened.add(section);
        if (next != current && next != NOWHERE) next.opened.add(section);
        if (shown != current && shown != next && shown != NOWHERE) shown.opened.add(section);
    }

    // the walk has gone on from the first so many of them, what it found there is still to come into the list
    public static void wentOn(Walk walk, int sections) {
        for (int each = 0; each < sections; each++) {
            var section = walk.opened.poll();
            if (section != null && walk == listed) FOUND.add(section);
        }
    }

    // the list was made from this walk, or from none that is known
    public static void listed(Graph current, Walk walk) {
        graph = current;
        listed = walk == null ? NOWHERE : walk;
        remember();
    }

    private static void remember() {
        FOUND.clear();
        MISSING.clear();
        MISSING.addAll(listed.stopped);
        reached = listed.reached.size();
    }

    // the number that every section carries which the walk behind the list has been to
    static int walked() {
        if (numbered != listed) {
            numbered = listed;
            carrying = 0;
            number++;
        }
        for (; carrying < reached; carrying++) ((Section) (Object) numbered.reached.get(carrying)).honeydusk$walked(number);
        return number;
    }

    static double moved(double x, double y, double z) { return Math.sqrt(Mth.lengthSquared(x - listed.x, y - listed.y, z - listed.z)); }

    // whether the list was made for the very section the camera is in, a walk from the next one may take other ways
    static boolean fits(double x, double y, double z) { return listed != NOWHERE && same(x, listed.x) && same(y, listed.y) && same(z, listed.z); }

    private static boolean same(double one, double other) { return Mth.floor(one) >> 4 == Mth.floor(other) >> 4; }

    // whether the list was made for a place near the camera
    static boolean follows(double x, double y, double z) { return moved(x, y, z) <= APART; }

    // how far from the camera all land in the way is drawn. from there on it may still have holes
    static double drawn(List<RenderSection> visible, double x, double y, double z) {
        if (graph != null && graph.honeydusk$walk() == listed && !graph.honeydusk$behind()) remember();
        double nearest = Double.MAX_VALUE;
        for (int at = 0; at < MISSING.size(); at++) {
            long chunk = MISSING.getLong(at);
            double byX = off(x - ChunkPos.getX(chunk) * 16), byZ = off(z - ChunkPos.getZ(chunk) * 16);
            nearest = Math.min(nearest, byX * byX + byZ * byZ);
        }
        for (var section : listed.opened) nearest = Math.min(nearest, apart(section, x, y, z));
        for (int at = 0; at < FOUND.size(); at++) nearest = Math.min(nearest, apart(FOUND.get(at), x, y, z));
        for (int at = 0; at < visible.size(); at++) {
            var section = visible.get(at);
            if (section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED) nearest = Math.min(nearest, apart(section, x, y, z));
        }
        // the walk went away from where it set out, the camera has gone on since
        return nearest == Double.MAX_VALUE ? nearest : Math.max(0.0, Math.sqrt(nearest) - 2.0 * moved(x, y, z));
    }

    private static double apart(RenderSection section, double x, double y, double z) {
        var origin = section.getRenderOrigin();
        return Mth.lengthSquared(off(x - origin.getX()), off(y - origin.getY()), off(z - origin.getZ()));
    }

    // how far a coordinate lies outside sixteen blocks
    private static double off(double inside) { return inside < 0.0 ? -inside : Math.max(0.0, inside - 16.0); }
}
