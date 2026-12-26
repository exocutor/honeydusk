package honeydusk.burden;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.mixin.BurdenVerticesAccess;

// follows who writes how many corners into the buffers of the game
public final class Written {
    // the copying of kept poses, until each of them gets its part of it
    private static final Thing COPIES = new Thing("copies");

    private static BufferBuilder last;
    // whoever was at work as the buffers of others were drawn out
    private static Thing asked;
    // whether the things of a phase are all written and wait to be drawn
    private static boolean whole;

    private Written() {}

    private static int corners(BufferBuilder buffer) { return buffer == null ? 0 : ((BurdenVerticesAccess) buffer).honeydusk$written(); }

    // whoever is at work writes into this buffer from here on
    public static void into(VertexConsumer buffer) {
        var next = buffer instanceof BufferBuilder builder ? builder : null;
        Shares.written(last, corners(last), next, corners(next), Ledger.owner());
        last = next;
    }

    // nothing more goes into it, the card draws it now
    public static void drawn(BufferBuilder buffer) {
        if (buffer == last) into(null);
        CardClock.turn(Shares.of(buffer));
    }

    // a buffer goes up and is drawn for all that wrote into it, not for the one that asks for the next
    public static void draws() {
        if (Ledger.owner().kind != null || Ledger.owner() == COPIES) asked = Ledger.turn(Ledger.SHARED);
    }

    public static void drew() {
        if (asked != null) Ledger.turn(asked);
        asked = null;
    }

    public static void whole() { whole = true; }

    // the buffers were drawn out, what the card does next belongs to no thing
    public static void over() {
        if (!whole) return;
        whole = false;
        if (!Ledger.on) return;
        CardClock.turn(Ledger.REST);
        Ledger.turn(Ledger.REST);
    }

    // the pools are copied from here on, and up to there
    public static void copies() { Ledger.turn(COPIES); }

    public static void copiesOver() { Ledger.turn(Ledger.SHARED); }

    // a thing takes its part of the copying
    public static void takes(Object body, double part) { Ledger.of(body).drawn += (long) (COPIES.drawn * part); }

    public static void dealt() { COPIES.drawn = COPIES.turns = 0; }

    // corners copied in from a pool, with whoever they belong to
    public static void copied(Shares pool, VertexConsumer buffer) {
        into(null);
        if (pool != null && buffer instanceof Shares.Holder holder && holder.honeydusk$shares() != null) holder.honeydusk$shares().add(pool);
    }
}
