package honeydusk.photo;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

// a camera that flies near the player, slides along blocks and finds its way home
final class PhotoCamera {
    static final double REACH = 8.0;
    private static final double SIZE = 0.4, STRIDE = 0.1, CRUMB = 0.3;

    // where the game's own camera stands, and the player's eyes
    private Vec3 home, eyes;
    private float homeYaw, homePitch;

    private Vec3 place, speed = Vec3.ZERO;
    private float yaw, pitch, yawGoal, pitchGoal;
    // the places flown through, so the way back leads around what the way out led around
    private final List<Vec3> crumbs = new ArrayList<>();

    private List<Vec3> route = List.of();
    private float routeAge, routeTime;
    private float fromYaw, fromPitch, toYaw, toPitch;
    private boolean homeward;

    PhotoCamera(Vec3 home, float homeYaw, float homePitch, Vec3 eyes) {
        home(home, homeYaw, homePitch, eyes);
        place = home;
        yaw = yawGoal = Mth.wrapDegrees(homeYaw);
        pitch = pitchGoal = homePitch;
        crumbs.add(home);
    }

    void home(Vec3 place, float yaw, float pitch, Vec3 eyes) {
        this.home = place;
        this.homeYaw = yaw;
        this.homePitch = pitch;
        this.eyes = eyes;
    }

    // how much of the glide is behind, from 0 to 1 with a soft start and a soft end
    float glided() {
        if (routeAge >= routeTime) return 1.0f;
        float t = routeAge / routeTime;
        return t * t * t * (t * (t * 6.0f - 15.0f) + 10.0f);
    }

    boolean gliding() { return routeAge < routeTime; }

    Vec3 place() {
        if (!gliding()) return homeward ? home : place;
        double whole = 0.0;
        for (int at = 1; at < route.size(); at++) whole += point(at).distanceTo(point(at - 1));
        double left = whole * glided();
        for (int at = 1; at < route.size(); at++) {
            double part = point(at).distanceTo(point(at - 1));
            if (left <= part || at == route.size() - 1) return part < 1.0e-6 ? point(at) : point(at - 1).lerp(point(at), Math.min(1.0, left / part));
            left -= part;
        }
        return point(route.size() - 1);
    }

    private Vec3 point(int at) { return homeward && at == route.size() - 1 ? home : route.get(at); }

    float yaw() { return gliding() ? fromYaw + (goalYaw() - fromYaw) * glided() : homeward ? homeYaw : yaw; }

    float pitch() { return gliding() ? fromPitch + ((homeward ? homePitch : toPitch) - fromPitch) * glided() : homeward ? homePitch : pitch; }

    private float goalYaw() { return homeward ? fromYaw + Mth.wrapDegrees(homeYaw - fromYaw) : toYaw; }

    void advance(float seconds) {
        if (gliding()) {
            routeAge += seconds;
            if (!gliding() && !homeward) {
                yaw = yawGoal = toYaw;
                pitch = pitchGoal = toPitch;
            }
            return;
        }
        float share = 1.0f - (float) Math.exp(-seconds * 15.0f);
        yaw += (yawGoal - yaw) * share;
        pitch += (pitchGoal - pitch) * share;
    }

    void turn(float byYaw, float byPitch) {
        if (gliding()) return;
        yawGoal += byYaw;
        pitchGoal = Math.clamp(pitchGoal + byPitch, -90.0f, 90.0f);
    }

    // flies on, the shares run from -1 to 1
    void fly(float ahead, float aside, float up, boolean fast, float seconds) {
        if (gliding()) return;
        double turned = Math.toRadians(yaw), sin = Math.sin(turned), cos = Math.cos(turned);
        var wish = new Vec3(-sin * ahead - cos * aside, up, cos * ahead - sin * aside);
        if (wish.lengthSqr() > 1.0) wish = wish.normalize();
        speed = speed.lerp(wish.scale(fast ? 6.0 : 2.4), 1.0 - Math.exp(-seconds * 6.0));
        if (speed.lengthSqr() < 1.0e-5) {
            speed = Vec3.ZERO;
            return;
        }
        var way = speed.scale(seconds);
        int strides = Math.max(1, (int) Math.ceil(way.length() / STRIDE));
        var stride = way.scale(1.0 / strides);
        for (int each = 0; each < strides; each++) {
            step(new Vec3(stride.x, 0.0, 0.0));
            step(new Vec3(0.0, stride.y, 0.0));
            step(new Vec3(0.0, 0.0, stride.z));
        }
        drop();
    }

    private void step(Vec3 stride) {
        if (stride.lengthSqr() == 0.0) return;
        var next = place.add(stride);
        var out = next.subtract(eyes);
        // the edge of the reach is a ball the camera slides along
        if (out.lengthSqr() > REACH * REACH) next = eyes.add(out.normalize().scale(REACH));
        if ((free(next) || !free(place)) && allowed(next)) place = next;
        else speed = new Vec3(stride.x != 0.0 ? 0.0 : speed.x, stride.y != 0.0 ? 0.0 : speed.y, stride.z != 0.0 ? 0.0 : speed.z);
    }

    private void drop() {
        if (place.distanceToSqr(crumbs.get(crumbs.size() - 1)) < CRUMB * CRUMB) return;
        // a loop is cut short where it closes
        for (int at = 0; at < crumbs.size() - 1; at++) {
            if (crumbs.get(at).distanceToSqr(place) < CRUMB * CRUMB) {
                crumbs.subList(at + 1, crumbs.size()).clear();
                return;
            }
        }
        crumbs.add(place);
    }

    void go(int where, float seconds) {
        double turned = Math.toRadians(homeYaw), sin = Math.sin(turned), cos = Math.cos(turned);
        var ahead = new Vec3(-sin, 0.0, cos);
        var right = new Vec3(-cos, 0.0, -sin);
        Vec3 goal = home;
        float goalYaw = homeYaw, goalPitch = homePitch;
        if (where != PhotoLook.EYES) {
            boolean front = where == PhotoLook.FRONT;
            double away = front ? 3.4 : -3.2, best = -1.0;
            for (double[] spot : front ? new double[][] {{-0.4, 0.05}, {0.4, 0.05}, {0.0, 0.6}} : new double[][] {{1.1, 0.4}, {-1.1, 0.4}, {0.0, 0.9}, {0.0, 1.6}}) {
                var wanted = eyes.add(ahead.scale(away)).add(right.scale(spot[0])).add(0.0, spot[1], 0.0);
                var reached = along(eyes, wanted);
                double far = reached.distanceTo(eyes) / wanted.distanceTo(eyes);
                if (far > best + 0.08) {
                    best = far;
                    goal = reached;
                }
            }
            if (front) {
                goalYaw += 180.0f;
                goalPitch = 3.0f;
            } else {
                goalPitch = Math.clamp(homePitch, -20.0f, 14.0f);
            }
        }
        glide(goal, goalYaw, goalPitch, seconds);
    }

    private void glide(Vec3 goal, float goalYaw, float goalPitch, float seconds) {
        fromYaw = yaw;
        fromPitch = pitch;
        toYaw = fromYaw + Mth.wrapDegrees(goalYaw - fromYaw);
        toPitch = goalPitch;
        var swung = place.distanceTo(home) < 0.3 ? swing(goal) : null;
        var around = swung != null ? null : around(place, goal);
        if (swung != null) {
            route = swung;
        } else if (around != null) {
            route = around;
            float swing = Mth.wrapDegrees(bearing(goal) - bearing(place)), turn = toYaw - fromYaw;
            if (Math.abs(turn) > 90.0f && turn * swing < 0.0f) toYaw -= Math.signum(turn) * 360.0f;
        } else if (clear(place, goal)) {
            route = List.of(place, goal);
        } else {
            var way = wayHome();
            way.add(goal);
            route = way;
            crumbs.subList(1, crumbs.size()).clear();
        }
        speed = Vec3.ZERO;
        homeward = false;
        place = goal;
        for (int at = 1; at < route.size(); at++) {
            var from = route.get(at - 1);
            int pieces = Math.max(1, (int) (from.distanceTo(route.get(at)) / CRUMB));
            for (int piece = 1; piece <= pieces; piece++) {
                place = from.lerp(route.get(at), piece / (double) pieces);
                drop();
            }
        }
        place = goal;
        routeAge = 0.0f;
        routeTime = seconds;
    }

    // back to where the game's own camera stands
    void leave(float seconds) {
        var from = place();
        fromYaw = yaw();
        fromPitch = pitch();
        place = from;
        var swung = swing(place);
        route = swung != null ? swung.reversed() : wayHome();
        homeward = true;
        routeAge = 0.0f;
        routeTime = seconds;
    }

    private List<Vec3> wayHome() {
        var way = new ArrayList<Vec3>();
        way.add(place);
        var at = place;
        for (int left = crumbs.size(); left > 0; ) {
            int next = left - 1;
            for (int each = 0; each < left; each++) {
                if (clear(at, crumbs.get(each))) {
                    next = each;
                    break;
                }
            }
            at = crumbs.get(next);
            way.add(at);
            left = next;
        }
        return way;
    }

    // the way from the eyes to a place behind the figure, over a shoulder so that the head comes into view from the side
    private List<Vec3> swing(Vec3 far) {
        float behind = Mth.wrapDegrees(bearing(far) - homeYaw);
        if (Math.abs(behind) < 110.0f || home.distanceTo(eyes) > 0.5) return null;
        double away = Math.hypot(far.x - home.x, far.z - home.z);
        for (float side = Math.signum(behind), tries = 0; tries < 2; tries++, side = -side) {
            float start = 80.0f * side, sweep = (Math.signum(behind) == side ? behind : behind + 360.0f * side) - start;
            var way = new ArrayList<Vec3>();
            way.add(home);
            boolean open = true;
            for (int each = 1; each <= 24 && open; each++) {
                double part = each / 24.0, angle = Math.toRadians(homeYaw + start + sweep * part), out = away * part;
                var spot = each == 24 ? far : new Vec3(home.x - Math.sin(angle) * out, home.y + (far.y - home.y) * part, home.z + Math.cos(angle) * out);
                open = clear(way.get(way.size() - 1), spot) && (each == 24 || free(spot));
                way.add(spot);
            }
            if (open) return way;
        }
        return null;
    }

    private float bearing(Vec3 spot) { return (float) Math.toDegrees(Math.atan2(-(spot.x - eyes.x), spot.z - eyes.z)); }

    // the way around the figure, when the straight one leads through it
    private List<Vec3> around(Vec3 from, Vec3 to) {
        var line = to.subtract(from);
        double share = Math.clamp(eyes.subtract(from).dot(line) / Math.max(1.0e-6, line.lengthSqr()), 0.0, 1.0);
        if (share <= 0.02 || share >= 0.98 || from.add(line.scale(share)).distanceTo(eyes) > 1.1) return null;
        float start = bearing(from), swing = Mth.wrapDegrees(bearing(to) - start);
        for (float sweep : new float[] {swing, swing - Math.signum(swing) * 360.0f}) {
            var way = new ArrayList<Vec3>();
            double near = Math.hypot(from.x - eyes.x, from.z - eyes.z), far = Math.hypot(to.x - eyes.x, to.z - eyes.z);
            boolean open = true;
            for (int each = 0; each <= 24 && open; each++) {
                double part = each / 24.0, angle = Math.toRadians(start + sweep * part), away = near + (far - near) * part;
                var spot = new Vec3(eyes.x - Math.sin(angle) * away, from.y + (to.y - from.y) * part, eyes.z + Math.cos(angle) * away);
                open = way.isEmpty() || clear(way.get(way.size() - 1), spot);
                way.add(spot);
            }
            if (open) return way;
        }
        return null;
    }

    private static boolean free(Vec3 spot) {
        var level = Minecraft.getInstance().level;
        return level != null && level.noBlockCollision(null, AABB.ofSize(spot, SIZE, SIZE, SIZE));
    }

    // among other players the camera sees no further than the eyes could
    private boolean allowed(Vec3 spot) {
        var game = Minecraft.getInstance();
        var server = game.getSingleplayerServer();
        if (server != null && !server.isPublished()) return true;
        return game.level.clip(new ClipContext(eyes, spot, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, game.player)).getType() == HitResult.Type.MISS;
    }

    private Vec3 along(Vec3 from, Vec3 to) {
        int strides = Math.max(1, (int) Math.ceil(from.distanceTo(to) / STRIDE));
        var reached = from;
        for (int each = 1; each <= strides; each++) {
            var next = from.lerp(to, each / (double) strides);
            if (!free(next) || !allowed(next)) break;
            reached = next;
        }
        return reached;
    }

    private static boolean clear(Vec3 from, Vec3 to) {
        int strides = Math.max(1, (int) Math.ceil(from.distanceTo(to) / STRIDE));
        for (int each = 1; each < strides; each++) if (!free(from.lerp(to, each / (double) strides))) return false;
        return true;
    }
}
