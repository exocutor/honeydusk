package honeydusk.hud;

import honeydusk.Words;
import honeydusk.burden.Burden;
import honeydusk.burden.Marks;
import honeydusk.gui.Plate;
import honeydusk.gui.Type;
import honeydusk.visuals.FrameCamera;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Vector4f;

// a plate over each place that weighs something. The heavier one keeps its spot, the others make way
final class BurdenLabels {
    private static final int FULL = 22, SMALL = 13, LIP = 2, GAP = 13, APART = 3, EDGE = 4;
    // how far the spot a label points to stays from anything else
    private static final float FOOT = 6.0f;
    // further than this in one frame is no way to go in sight
    private static final float LEAP = 26.0f;
    // the part of the free screen that plates may take
    private static final double ROOM = 0.17;
    private static final Vector4f POINT = new Vector4f();
    private static final ArrayList<float[]> TAKEN = new ArrayList<>();
    private static final ArrayList<Marks.Mark> ORDER = new ArrayList<>();
    // how many of the taken spots are not labels
    private static int fixed;

    private static final class Label {
        boolean full, placed, seen;
        // how far it has unfolded
        final Soft.Presence come = new Soft.Presence(0.26f, 0.13f);
        float wide, tall;
        // the spot it points to, and how far its middle was moved from where it would like to be
        float x, y, dx, dy;
        // how far the spot itself had to go to come out from under the list
        float asideX, asideY;
        float left, top;
        String name = "", count = "", cost = "";
        int towards = -1;
    }

    private BurdenLabels() {}

    static void draw(GuiGraphicsExtractor graphics, Space space, float seconds, int listBottom) {
        FrameCamera.look(Minecraft.getInstance());
        ORDER.clear();
        ORDER.addAll(Marks.ALL);
        ORDER.sort((one, other) -> Integer.compare(one.rank, other.rank));
        TAKEN.clear();
        double free = (double) space.wide * space.tall;
        if (listBottom > 0) {
            taken(0, 0, BurdenList.across(space) + 1, listBottom);
            free -= (double) BurdenList.across(space) * listBottom;
        }
        space.taken(BurdenLabels::taken);
        fixed = TAKEN.size();
        double room = free * ROOM;
        for (var mark : ORDER) {
            if (mark.label == null) mark.label = new Label();
            var label = (Label) mark.label;
            label.seen = space.open && Burden.on() && aim(mark, label, space);
            if (label.seen) room -= words(mark, label, room);
            place(mark, label, space, seconds);
            if (label.come.step(label.seen && label.placed && mark.shown > 0.4f, seconds) > 0.0f && label.placed) {
                taken(label.left, label.top, label.left + label.wide, label.top + label.tall + LIP);
                taken(label.x - 4.0f, label.y - 4.0f, label.x + 4.0f, label.y + 4.0f);
            }
        }
        float scale = Minecraft.getInstance().getWindow().getGuiScale();
        for (int at = ORDER.size() - 1; at >= 0; at--) lead(graphics, ORDER.get(at), (Label) ORDER.get(at).label, scale);
        for (int at = ORDER.size() - 1; at >= 0; at--) plate(graphics, ORDER.get(at), (Label) ORDER.get(at).label, scale);
    }

    private static void taken(float left, float top, float right, float bottom) { TAKEN.add(new float[] {left, top, right, bottom}); }

    // finds the spot on the screen: over the middle of the place, or over what is in view of it
    private static boolean aim(Marks.Mark mark, Label label, Space space) {
        float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        int behind = 0;
        for (int corner = 0; corner < 8; corner++) {
            FrameCamera.project(mark.box[(corner & 1) * 3], mark.box[1 + (corner >> 1 & 1) * 3], mark.box[2 + (corner >> 2) * 3], POINT);
            if (POINT.w < 0.05f) {
                behind++;
                continue;
            }
            float x = (POINT.x / POINT.w * 0.5f + 0.5f) * space.wide, y = (0.5f - POINT.y / POINT.w * 0.5f) * space.tall;
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }
        if (behind == 8) return false;
        // dense land is known by whole sections, its blocks seldom reach their top
        double height = mark.dense ? (mark.box[1] + mark.box[4]) / 2.0 : mark.box[4];
        FrameCamera.project((mark.box[0] + mark.box[3]) / 2.0, height, (mark.box[2] + mark.box[5]) / 2.0, POINT);
        if (POINT.w < 0.05f) return false;
        float x = (POINT.x / POINT.w * 0.5f + 0.5f) * space.wide, y = (0.5f - POINT.y / POINT.w * 0.5f) * space.tall;
        if (behind > 0) {
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }
        if (right < 4.0f || left > space.wide - 4.0f || bottom < 4.0f || top > space.tall - 4.0f) return false;
        left = Math.max(FOOT, left);
        top = Math.max(FOOT, top);
        right = Math.min(space.wide - FOOT, right);
        bottom = Math.min(space.tall - FOOT, bottom);
        label.x = Soft.hold(x, left, right);
        label.y = Soft.hold(y, top, bottom);
        float seenX = label.x, seenY = label.y;
        for (int at = 0; at < fixed; at++) if (!clear(label, TAKEN.get(at), left, top, right, bottom)) return false;
        float asideX = label.x - seenX, asideY = label.y - seenY;
        // out on another side of it: folds up here and opens there
        if (Math.abs(asideX - label.asideX) + Math.abs(asideY - label.asideY) > LEAP) label.come.at = 0.0f;
        label.asideX = asideX;
        label.asideY = asideY;
        return true;
    }

    // takes the spot out from under the list or the chat, to the nearest side where the place can still be seen
    private static boolean clear(Label label, float[] over, float left, float top, float right, float bottom) {
        float[] to = {over[0] - FOOT, over[2] + FOOT, over[1] - FOOT, over[3] + FOOT};
        if (label.x <= to[0] || label.x >= to[1] || label.y <= to[2] || label.y >= to[3]) return true;
        int best = -1;
        float way = Float.MAX_VALUE;
        for (int side = 0; side < 4; side++) {
            float far = Math.abs(to[side] - (side < 2 ? label.x : label.y));
            if (far >= way || to[side] < (side < 2 ? left : top) || to[side] > (side < 2 ? right : bottom)) continue;
            way = far;
            best = side;
        }
        if (best < 0) return false;
        if (best < 2) label.x = to[best];
        else label.y = to[best];
        return true;
    }

    // picks the words and the size, and tells how much of the screen that takes
    private static double words(Marks.Mark mark, Label label, double room) {
        boolean fine = BurdenView.fine();
        label.name = mark.words;
        label.count = mark.count > 1 ? BurdenView.count(mark.count) : "";
        label.cost = BurdenView.told(mark.cost, fine);
        float name = Type.BODY.width(label.name), count = Type.BODY.width(label.count), unit = Type.BODY.width(BurdenView.unit());
        float about = mark.about ? Type.BODY.width(Words.say("honeydusk.burden.about")) + 4 : 0.0f;
        float full = 25 + Math.max(name, count) + 7 + Math.max(Type.TITLE.width(label.cost) + unit + 1, 0) + about + 6;
        float small = 5 + name + (count > 0 ? count + 4 : 0) + 9 + about + Type.BODY.width(label.cost) + 3 + unit + 5;
        double slack = label.full ? 1.25 : 1.0;
        label.full = mark.rank < 5 && room * slack >= full * FULL * 1.6 && mark.share > (label.full ? 0.03 : 0.04);
        label.wide = (float) Math.ceil(label.full ? full : small);
        label.tall = label.full ? FULL : SMALL;
        double takes = label.wide * label.tall;
        if (!label.full && room < takes * (label.come.at > 0.0f ? 0.8 : 1.0)) label.seen = false;
        return label.seen ? takes : 0.0;
    }

    private static void place(Marks.Mark mark, Label label, Space space, float seconds) {
        if (!label.seen) return;
        float back = (float) Math.exp(-7.0f * seconds), homeX = label.x, homeY = label.y - GAP - label.tall / 2.0f;
        boolean fresh = label.come.at <= 0.0f;
        float dx = fresh ? 0.0f : label.dx * back, dy = fresh ? 0.0f : label.dy * back;
        float left = homeX + dx - label.wide / 2.0f, top = homeY + dy - label.tall / 2.0f;
        boolean clear = false;
        for (int round = 0; round < 12 && !clear; round++) {
            left = Soft.hold(left, EDGE, space.wide - EDGE - label.wide);
            top = Soft.hold(top, EDGE, space.tall - EDGE - LIP - label.tall);
            clear = true;
            for (float[] other : TAKEN) {
                float toLeft = left + label.wide + APART - other[0], toRight = other[2] + APART - left, up = top + label.tall + LIP + APART - other[1], down = other[3] + APART - top;
                if (toLeft <= 0.01f || toRight <= 0.01f || up <= 0.01f || down <= 0.01f) continue;
                clear = false;
                // out by the shortest way that stays on the screen, the way it went before a little sooner
                float[] ways = {toLeft, toRight, up, down};
                if (other[0] - APART - label.wide < EDGE) ways[0] += 10000.0f;
                if (other[2] + APART + label.wide > space.wide - EDGE) ways[1] += 10000.0f;
                if (other[1] - APART - LIP - label.tall < EDGE) ways[2] += 10000.0f;
                if (other[3] + APART + label.tall + LIP > space.tall - EDGE) ways[3] += 10000.0f;
                if (label.towards >= 0) ways[label.towards] *= 0.6f;
                int best = 0;
                for (int way = 1; way < 4; way++) if (ways[way] < ways[best]) best = way;
                label.towards = best;
                if (best == 0) left = other[0] - APART - label.wide;
                else if (best == 1) left = other[2] + APART;
                else if (best == 2) top = other[1] - APART - LIP - label.tall;
                else top = other[3] + APART;
                break;
            }
        }
        float movedX = left + label.wide / 2.0f - homeX, movedY = top + label.tall / 2.0f - homeY;
        // too far for one step: it folds up here and opens there
        boolean leaps = !fresh && Math.abs(movedX - label.dx) + Math.abs(movedY - label.dy) > LEAP;
        if (!clear || Math.abs(movedX) + Math.abs(movedY) > 150.0f) {
            label.placed = false;
            return;
        }
        if (leaps) label.come.at = 0.0f;
        label.placed = true;
        label.dx = movedX;
        label.dy = movedY;
        label.left = left;
        label.top = top;
    }

    private static float even(float value, float scale) { return Math.round(value * scale) / scale; }

    // the line of dots from a place to its label
    private static void lead(GuiGraphicsExtractor graphics, Marks.Mark mark, Label label, float scale) {
        float come = Soft.ease(label.come.at);
        if (come <= 0.0f) return;
        // a plate that lies over its spot needs no line to it
        if (label.x > label.left - 5.0f && label.x < label.left + label.wide + 5.0f && label.y > label.top - 5.0f && label.y < label.top + label.tall + LIP + 5.0f) return;
        int tint = BurdenView.tint(mark.heat);
        float toX = Soft.hold(label.x, label.left + 5.0f, label.left + label.wide - 5.0f), toY = Soft.hold(label.y, label.top + 2.0f, label.top + label.tall + LIP);
        float long_ = (float) Math.hypot(toX - label.x, toY - label.y);
        var pose = graphics.pose();
        for (float at = 5.0f; at < long_ * come; at += 4.0f) {
            float x = label.x + (toX - label.x) * at / long_, y = label.y + (toY - label.y) * at / long_;
            pose.pushMatrix();
            pose.translate(even(x, scale), even(y, scale));
            graphics.fill(-1, 0, 1, 2, Signs.INK);
            graphics.fill(-1, -1, 1, 1, tint);
            pose.popMatrix();
        }
        pose.pushMatrix();
        pose.translate(even(label.x, scale), even(label.y, scale));
        int size = Math.round(3.0f * come);
        graphics.fill(-size - 1, -size, size + 1, size, Signs.INK);
        graphics.fill(-size, -size - 1, size, size + 1, Signs.INK);
        graphics.fill(-size, -size, size, size, tint);
        if (size == 3) graphics.fill(-1, -1, 1, 1, Signs.INK);
        pose.popMatrix();
    }

    private static void plate(GuiGraphicsExtractor graphics, Marks.Mark mark, Label label, float scale) {
        if (label.come.at <= 0.0f) return;
        int tint = BurdenView.tint(mark.heat), dark = Plate.toward(tint, Signs.INK, 0.22f), wide = Math.round(label.wide), tall = Math.round(label.tall);
        // it opens from the middle to both sides
        int half = Math.round(wide / 2.0f * Math.min(1.0f, 0.1f + 0.9f * Soft.ease(label.come.at)));
        int left = wide / 2 - half, right = wide - wide / 2 + half;
        right = Math.min(wide, right);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(even(label.left, scale), even(label.top, scale));
        Signs.plate(graphics, left, 0, right, tall, tint);
        if (right - left > 6) {
            graphics.enableScissor(left + 1, 1, right - 1, tall - 1);
            String unit = BurdenView.unit(), about = mark.about ? Words.say("honeydusk.burden.about") : "";
            float units = Type.BODY.width(unit), cost = (label.full ? Type.TITLE : Type.BODY).width(label.cost), before = mark.about ? Type.BODY.width(about) + 4 : 0.0f;
            if (label.full) {
                Signs.window(graphics, 2, 2, 20, 20, Signs.GROUND);
                graphics.item(mark.picture, 3, 3);
                boolean counted = !label.count.isEmpty();
                Type.BODY.draw(graphics, label.name, 25, counted ? 3 : 7, Signs.INK);
                if (counted) Type.BODY.draw(graphics, label.count, 25, 12, Plate.toward(Signs.INK, tint, 0.3f));
                int split = Math.round(wide - 6 - units - 1 - cost - before - 4);
                graphics.fill(split, 1, wide - 1, tall - 1, dark);
                if (mark.about) Type.BODY.draw(graphics, about, split + 4, 11, Signs.INK);
                Type.TITLE.draw(graphics, label.cost, split + 4 + before, 4, Signs.INK);
                Type.BODY.draw(graphics, unit, wide - 5 - units, 11, Signs.INK);
            } else {
                float pen = 5 + Type.BODY.draw(graphics, label.name, 5, 3, Signs.INK);
                if (!label.count.isEmpty()) Type.BODY.draw(graphics, label.count, pen + 3, 3, Plate.toward(Signs.INK, tint, 0.3f));
                int split = Math.round(wide - 5 - units - 3 - cost - before - 4);
                graphics.fill(split, 1, wide - 1, tall - 1, dark);
                if (mark.about) Type.BODY.draw(graphics, about, split + 4, 3, Signs.INK);
                Type.BODY.draw(graphics, label.cost, split + 4 + before, 3, Signs.INK);
                Type.BODY.draw(graphics, unit, wide - 4 - units, 3, Signs.INK);
            }
            graphics.disableScissor();
        }
        pose.popMatrix();
    }
}
