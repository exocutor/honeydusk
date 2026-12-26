package honeydusk.burden;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// gathers things into places and frames into figures
final class Places {
    // a thing not met for so many frames is out of the world
    private static final long FORGET = 600L;
    // how much of the smaller of two places lies in the other when both are one, and when they stay one
    private static final double SHARED = 0.55, STILL_SHARED = 0.3;

    static List<Place> all = List.of();
    static final Figures figures = new Figures();

    private Places() {}

    static void forget() { all = List.of(); }

    static void sort() {
        Ledger.ALL.removeIf(thing -> thing.gone() || Ledger.number - thing.met > FORGET);
        figures.read();
        for (Thing thing : Ledger.ALL) thing.stand();
        var things = new ArrayList<Thing>(Ledger.ALL);
        Ground.look(things);
        int count = things.size();
        int[] root = new int[count];
        for (int at = 0; at < count; at++) root[at] = at;
        var cells = new IdentityHashMap<Kind, Long2IntOpenHashMap>();
        for (int at = 0; at < count; at++) {
            Thing thing = things.get(at);
            var held = cells.computeIfAbsent(thing.kind, made -> {
                var map = new Long2IntOpenHashMap();
                map.defaultReturnValue(-1);
                return map;
            });
            long key = cell(thing, 0, 0, 0);
            int first = held.get(key);
            if (first < 0) held.put(key, at);
            else join(root, first, at);
        }
        for (var held : cells.values()) {
            for (var entry : held.long2IntEntrySet()) {
                Thing thing = things.get(entry.getIntValue());
                for (int side = 14; side < 27; side++) {
                    int other = held.get(cell(thing, side % 3 - 1, side / 3 % 3 - 1, side / 9 - 1));
                    if (other >= 0) join(root, entry.getIntValue(), other);
                }
            }
        }
        var groups = new HashMap<Integer, Place>();
        for (int at = 0; at < count; at++) {
            Thing thing = things.get(at);
            var place = groups.computeIfAbsent(find(root, at), made -> new Place());
            if (place.things.isEmpty()) {
                place.family = thing.kind.family;
                place.kinds.add(thing.kind);
            }
            place.things.add(thing);
        }
        var found = new ArrayList<>(groups.values());
        for (Place place : found) measure(place);
        found.sort(Comparator.comparingDouble((Place place) -> -Math.max(place.processor, place.card)));
        merge(found);
        all = settle(found);
        Marks.sorted();
        Burden.sorted();
    }

    private static long cell(Thing thing, int dx, int dy, int dz) {
        long x = (long) Math.floor(thing.x / thing.kind.cell) + dx, y = (long) Math.floor(thing.y / thing.kind.cell) + dy, z = (long) Math.floor(thing.z / thing.kind.cell) + dz;
        return x & 0xFFFFFFL | (z & 0xFFFFFFL) << 24 | (y & 0xFFFFL) << 48;
    }

    private static int find(int[] root, int at) {
        while (root[at] != at) at = root[at] = root[root[at]];
        return at;
    }

    private static void join(int[] root, int one, int other) { root[find(root, one)] = find(root, other); }

    private static void measure(Place place) {
        place.count = 0;
        place.processor = place.card = 0.0;
        place.minX = place.minY = place.minZ = Double.MAX_VALUE;
        place.maxX = place.maxY = place.maxZ = -Double.MAX_VALUE;
        place.x = place.y = place.z = 0.0;
        int stands = place.things.size();
        for (Thing thing : place.things) {
            place.count += thing.many;
            place.processor += figures.processor(thing);
            place.card += figures.card(thing);
            place.minX = Math.min(place.minX, thing.x - thing.wide / 2.0);
            place.minY = Math.min(place.minY, thing.y);
            place.minZ = Math.min(place.minZ, thing.z - thing.wide / 2.0);
            place.maxX = Math.max(place.maxX, thing.x + thing.wide / 2.0);
            place.maxY = Math.max(place.maxY, thing.y + thing.tall);
            place.maxZ = Math.max(place.maxZ, thing.z + thing.wide / 2.0);
            place.x += thing.x / stands;
            place.y += (thing.y + thing.tall / 2.0) / stands;
            place.z += thing.z / stands;
        }
    }

    // places of one family that fill the same room are one
    private static void merge(ArrayList<Place> found) {
        int most = Math.min(found.size(), 48);
        for (int one = 0; one < most; one++) {
            Place big = found.get(one);
            for (int other = found.size() - 1; big != null && other > one; other--) {
                Place small = found.get(other);
                if (small == null || small.family != big.family) continue;
                boolean before = big.things.get(0).place != null && big.things.get(0).place == small.things.get(0).place;
                if (common(big, small) < (before ? STILL_SHARED : SHARED)) continue;
                big.things.addAll(small.things);
                for (Kind kind : small.kinds) if (!big.kinds.contains(kind)) big.kinds.add(kind);
                measure(big);
                found.set(other, null);
            }
        }
        found.removeIf(java.util.Objects::isNull);
        for (Place place : found) {
            if (place.kinds.size() < 2) continue;
            var cost = new IdentityHashMap<Kind, Double>();
            for (Thing thing : place.things) cost.merge(thing.kind, 1.0e-6 + figures.cost(thing), Double::sum);
            place.kinds.sort(Comparator.comparingDouble(kind -> -cost.getOrDefault(kind, 0.0)));
        }
    }

    // the part of the smaller place's room that lies within the larger one
    private static double common(Place one, Place other) {
        double x = over(one.minX, one.maxX, other.minX, other.maxX), y = over(one.minY, one.maxY, other.minY, other.maxY), z = over(one.minZ, one.maxZ, other.minZ, other.maxZ);
        return x * y * z;
    }

    private static double over(double from, double to, double otherFrom, double otherTo) {
        double margin = 0.5, least = Math.min(to - from, otherTo - otherFrom) + margin * 2.0;
        return Math.max(0.0, Math.min(to, otherTo) - Math.max(from, otherFrom) + margin * 2.0) / least;
    }

    // a place keeps itself for as long as most of what it holds was in it before
    private static List<Place> settle(ArrayList<Place> found) {
        var taken = new IdentityHashMap<Place, Boolean>();
        var kept = new ArrayList<Place>(found.size());
        for (Place place : found) {
            Map<Place, Integer> votes = new IdentityHashMap<>();
            for (Thing thing : place.things) if (thing.place != null && !taken.containsKey(thing.place)) votes.merge(thing.place, 1, Integer::sum);
            Place before = null;
            int most = 0;
            for (var vote : votes.entrySet()) {
                if (vote.getValue() <= most) continue;
                most = vote.getValue();
                before = vote.getKey();
            }
            if (before != null) {
                before.take(place);
                place = before;
                taken.put(before, true);
            }
            kept.add(place);
        }
        for (Place place : kept) for (Thing thing : place.things) thing.place = place;
        return kept;
    }
}
