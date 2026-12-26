package honeydusk.gui;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.burden.Ledger;
import honeydusk.burden.Thing;
import honeydusk.mixin.GraphicsAccess;
import honeydusk.render.Picture;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fc;

// gathers fills, letters and pictures into as few elements as their order allows, the game weighs every element against all that lie under it
// an element is handed over as it is begun and filled until the frame is drawn, a fresh one is begun only where a part would come to lie over what was drawn since
public final class Canvas extends GuiGraphicsExtractor {
    // how many parts the first element of the last frame held, which is by far the largest, so the next one rarely has to grow
    private static int roomy = 64;

    private final GuiGraphicsExtractor game;
    private final GuiRenderState state;
    private final List<Cut> cuts = new ArrayList<>();
    private final Identifier letters = Type.sheet();
    private final ScreenRectangle window;
    // what fills and letters go to, and the last picture
    private Sheet ink, drawn;
    // the pictures and texts drawn since the ink was begun, each as left, top, right and bottom
    private float[] over = new float[256];
    private int overs, begun;
    private Cut cut;
    // whom the time these parts take is booked to, nobody when null
    private final Thing booked;

    public Canvas(GuiGraphicsExtractor game, int mouseX, int mouseY) { this(game, mouseX, mouseY, null); }

    public Canvas(GuiGraphicsExtractor game, int mouseX, int mouseY, Thing booked) {
        super(Minecraft.getInstance(), ((GraphicsAccess) game).honeydusk$state(), mouseX, mouseY);
        this.game = game;
        this.booked = booked;
        state = ((GraphicsAccess) game).honeydusk$state();
        window = new ScreenRectangle(0, 0, guiWidth(), guiHeight());
        pose().set(game.pose());
    }

    // ends what was begun, so whatever is drawn past the canvas keeps its place between what came before and what comes after
    public void settle() {
        if (ink != null && begun == 1) roomy = Math.max(64, ink.count / 4);
        ink = drawn = null;
        overs = 0;
    }

    private boolean covered(float left, float top, float right, float bottom) {
        for (int at = 0; at < overs * 4; at += 4) if (left < over[at + 2] && right > over[at] && top < over[at + 3] && bottom > over[at + 1]) return true;
        return false;
    }

    private void cover(float left, float top, float right, float bottom) {
        if (overs * 4 == over.length) over = Arrays.copyOf(over, over.length * 2);
        over[overs * 4] = left;
        over[overs * 4 + 1] = top;
        over[overs * 4 + 2] = right;
        over[overs * 4 + 3] = bottom;
        overs++;
    }

    @Override
    public void fill(int left, int top, int right, int bottom, int color) { fill((float) left, (float) top, (float) right, (float) bottom, color, color); }

    @Override
    public void fillGradient(int left, int top, int right, int bottom, int upper, int lower) { fill((float) left, (float) top, (float) right, (float) bottom, upper, lower); }

    // a fill whose edges may lie between the units
    public void fill(float left, float top, float right, float bottom, int upper, int lower) {
        if ((upper | lower) >>> 24 == 0) return;
        if (letters == null) {
            settle();
            super.fillGradient(Math.round(left), Math.round(top), Math.round(right), Math.round(bottom), upper, lower);
            return;
        }
        float ink = Type.ink();
        part(letters, Math.min(left, right), Math.min(top, bottom), Math.max(left, right), Math.max(top, bottom), ink, 0.5f, ink, 0.5f, upper, lower);
    }

    @Override public void blit(GuiPipeline pipeline, Identifier texture, int x, int y, float u, float v, int wide, int tall, int across, int down, int sheetWide, int sheetTall, int color) {
        if (pipeline != GuiPipeline.TEXTURED) {
            settle();
            super.blit(pipeline, texture, x, y, u, v, wide, tall, across, down, sheetWide, sheetTall, color);
            return;
        }
        if (color >>> 24 != 0) part(texture, x, y, x + wide, y + tall, u / sheetWide, v / sheetTall, (u + across) / sheetWide, (v + down) / sheetTall, color, color);
    }

    @Override
    public void text(Font font, String text, int x, int y, int color, boolean shadow) {
        super.text(font, text, x, y, color, shadow);
        drawn = null;
        var pose = pose();
        float x0 = x - 1, y0 = y - 2, x1 = x + Type.BODY.width(text) + 2, y1 = y + 11, a = pose.m00(), b = pose.m01(), c = pose.m10(), d = pose.m11();
        float left = Math.min(0.0f, a * (x1 - x0)) + Math.min(0.0f, c * (y1 - y0)), right = Math.max(0.0f, a * (x1 - x0)) + Math.max(0.0f, c * (y1 - y0));
        float top = Math.min(0.0f, b * (x1 - x0)) + Math.min(0.0f, d * (y1 - y0)), bottom = Math.max(0.0f, b * (x1 - x0)) + Math.max(0.0f, d * (y1 - y0));
        float fromX = a * x0 + c * y0 + pose.m20(), fromY = b * x0 + d * y0 + pose.m21();
        cover(fromX + left, fromY + top, fromX + right, fromY + bottom);
    }

    @Override
    public void nextStratum() {
        settle();
        super.nextStratum();
    }

    @Override
    public void requestCursor(CursorType cursor) { game.requestCursor(cursor); }

    @Override
    public void enableScissor(int left, int top, int right, int bottom) {
        super.enableScissor(left, top, right, bottom);
        cuts.add(cut = new Cut(cut, pose(), left, top, right, bottom));
    }

    @Override
    public void disableScissor() {
        super.disableScissor();
        cuts.remove(cuts.size() - 1);
        cut = cuts.isEmpty() ? null : cuts.get(cuts.size() - 1);
    }

    private static boolean straight(Matrix3x2fc pose) { return pose.m01() == 0.0f && pose.m10() == 0.0f && pose.m00() > 0.0f && pose.m11() > 0.0f; }

    // what may be drawn on: the box it lies in, and its slanted sides where it was opened on a turned or leaning card
    private static final class Cut {
        float left, top, right, bottom;
        // each side as x, y and distance, what is inside comes out at zero or above
        float[] sides = {};

        Cut(Cut outer, Matrix3x2fc pose, float x0, float y0, float x1, float y1) {
            float[] corner = {x0, y0, x0, y1, x1, y1, x1, y0};
            for (int each = 0; each < 8; each += 2) {
                float x = corner[each], y = corner[each + 1];
                corner[each] = pose.m00() * x + pose.m10() * y + pose.m20();
                corner[each + 1] = pose.m01() * x + pose.m11() * y + pose.m21();
            }
            left = Math.min(Math.min(corner[0], corner[2]), Math.min(corner[4], corner[6]));
            right = Math.max(Math.max(corner[0], corner[2]), Math.max(corner[4], corner[6]));
            top = Math.min(Math.min(corner[1], corner[3]), Math.min(corner[5], corner[7]));
            bottom = Math.max(Math.max(corner[1], corner[3]), Math.max(corner[5], corner[7]));
            if (outer != null) {
                left = Math.max(left, outer.left);
                top = Math.max(top, outer.top);
                right = Math.min(right, outer.right);
                bottom = Math.min(bottom, outer.bottom);
                sides = outer.sides;
            }
            if (straight(pose)) return;
            int first = sides.length;
            sides = Arrays.copyOf(sides, first + 12);
            for (int each = 0; each < 4; each++) {
                float x = corner[each * 2], y = corner[each * 2 + 1], overX = corner[(each * 2 + 2) % 8] - x, overY = corner[(each * 2 + 3) % 8] - y;
                sides[first + each * 3] = overY;
                sides[first + each * 3 + 1] = -overX;
                sides[first + each * 3 + 2] = overX * y - overY * x;
            }
        }
    }

    // a part being cut: the place of each corner, its place on the texture and how far down the part it lies
    private float[] shape = new float[5 * 32], spare = new float[5 * 32];

    private int trim(int corners, float acrossX, float acrossY, float away) {
        int kept = 0;
        float[] next = spare;
        for (int each = 0; each < corners; each++) {
            int at = each * 5, then = (each + 1) % corners * 5;
            float here = shape[at] * acrossX + shape[at + 1] * acrossY + away, there = shape[then] * acrossX + shape[then + 1] * acrossY + away;
            if (here >= 0.0f) System.arraycopy(shape, at, next, kept++ * 5, 5);
            if (here >= 0.0f == there >= 0.0f) continue;
            float share = here / (here - there);
            for (int value = 0; value < 5; value++) next[kept * 5 + value] = shape[at + value] + (shape[then + value] - shape[at + value]) * share;
            kept++;
        }
        spare = shape;
        shape = next;
        return kept;
    }

    private void corner(int which, float x, float y, float u, float v, float down) {
        int at = which * 5;
        shape[at] = x;
        shape[at + 1] = y;
        shape[at + 2] = u;
        shape[at + 3] = v;
        shape[at + 4] = down;
    }

    private void part(Identifier texture, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int upper, int lower) {
        var pose = pose();
        float a = pose.m00(), b = pose.m01(), c = pose.m10(), d = pose.m11(), x = pose.m20(), y = pose.m21();
        if (straight(pose) && (cut == null || cut.sides.length == 0)) {
            float left = a * x0 + x, top = d * y0 + y, right = a * x1 + x, bottom = d * y1 + y;
            if (right <= left || bottom <= top) return;
            if (cut != null) {
                if (left >= cut.right || right <= cut.left || top >= cut.bottom || bottom <= cut.top) return;
                float across = (u1 - u0) / (right - left), down = (v1 - v0) / (bottom - top), tall = bottom - top;
                if (left < cut.left) { u0 += (cut.left - left) * across; left = cut.left; }
                if (right > cut.right) { u1 -= (right - cut.right) * across; right = cut.right; }
                float above = Math.max(0.0f, cut.top - top), below = Math.max(0.0f, bottom - cut.bottom);
                if (above > 0.0f || below > 0.0f) {
                    v0 += above * down;
                    v1 -= below * down;
                    top += above;
                    bottom -= below;
                    if (upper != lower) {
                        int whole = upper;
                        upper = Plate.toward(whole, lower, above / tall);
                        lower = Plate.toward(whole, lower, 1.0f - below / tall);
                    }
                }
            }
            var sheet = sheet(texture, left, top, right, bottom);
            sheet.corner(left, top, u0, v0, upper);
            sheet.corner(left, bottom, u0, v1, lower);
            sheet.corner(right, bottom, u1, v1, lower);
            sheet.corner(right, top, u1, v0, upper);
            return;
        }
        corner(0, a * x0 + c * y0 + x, b * x0 + d * y0 + y, u0, v0, 0.0f);
        corner(1, a * x0 + c * y1 + x, b * x0 + d * y1 + y, u0, v1, 1.0f);
        corner(2, a * x1 + c * y1 + x, b * x1 + d * y1 + y, u1, v1, 1.0f);
        corner(3, a * x1 + c * y0 + x, b * x1 + d * y0 + y, u1, v0, 0.0f);
        int corners = 4;
        if (cut != null) {
            corners = trim(corners, 1.0f, 0.0f, -cut.left);
            corners = trim(corners, -1.0f, 0.0f, cut.right);
            corners = trim(corners, 0.0f, 1.0f, -cut.top);
            corners = trim(corners, 0.0f, -1.0f, cut.bottom);
            for (int side = 0; side < cut.sides.length && corners > 0; side += 3) corners = trim(corners, cut.sides[side], cut.sides[side + 1], cut.sides[side + 2]);
        }
        if (corners < 3) return;
        float left = shape[0], top = shape[1], right = left, bottom = top;
        for (int at = 5; at < corners * 5; at += 5) {
            left = Math.min(left, shape[at]);
            right = Math.max(right, shape[at]);
            top = Math.min(top, shape[at + 1]);
            bottom = Math.max(bottom, shape[at + 1]);
        }
        var sheet = sheet(texture, left, top, right, bottom);
        // what has more corners than four goes out as a fan of fours, the last of which may close on itself
        for (int first = 1; first + 1 < corners; first += 2) {
            for (int each : new int[] {0, first, first + 1, Math.min(first + 2, corners - 1)}) {
                int at = each * 5;
                sheet.corner(shape[at], shape[at + 1], shape[at + 2], shape[at + 3], upper == lower ? upper : Plate.toward(upper, lower, shape[at + 4]));
            }
        }
    }

    // the element a part belongs to
    private Sheet sheet(Identifier texture, float left, float top, float right, float bottom) {
        if (texture.equals(letters)) {
            drawn = null;
            if (ink == null || covered(left, top, right, bottom)) {
                settle();
                state.addGuiElement(ink = new Sheet(texture, window, begun++ == 0 ? roomy : 64, booked));
            }
            return ink;
        }
        if (drawn == null || !drawn.name.equals(texture)) {
            state.addGuiElement(drawn = new Sheet(texture, window, 4, booked));
            cover(left, top, right, bottom);
        }
        // the picture grows with its parts
        int last = overs * 4 - 4;
        over[last] = Math.min(over[last], left);
        over[last + 1] = Math.min(over[last + 1], top);
        over[last + 2] = Math.max(over[last + 2], right);
        over[last + 3] = Math.max(over[last + 3], bottom);
        return drawn;
    }

    // parts of one texture, four corners each, drawn in the order they were added
    private static final class Sheet implements GuiElementRenderState {
        final Identifier name;
        final TextureSetup texture;
        final ScreenRectangle bounds;
        final Thing booked;
        float[] places;
        int[] colors;
        int count;

        Sheet(Identifier name, ScreenRectangle window, int room, Thing booked) {
            this.name = name;
            this.booked = booked;
            bounds = window;
            texture = Picture.setup(name);
            places = new float[room * 16];
            colors = new int[room * 4];
        }

        void corner(float x, float y, float u, float v, int color) {
            if (count == colors.length) {
                places = Arrays.copyOf(places, places.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            int at = count * 4;
            places[at] = x;
            places[at + 1] = y;
            places[at + 2] = u;
            places[at + 3] = v;
            colors[count++] = color;
        }

        @Override
        public void buildVertices(VertexConsumer vertices) {
            Thing before = booked != null && Ledger.on ? Ledger.turn(booked) : null;
            for (int each = 0, at = 0; each < count; each++, at += 4) vertices.addVertex(places[at], places[at + 1], 0.0f).setUv(places[at + 2], places[at + 3]).setColor(colors[each]);
            if (before != null) Ledger.turn(before);
        }

        @Override
        public GuiPipeline pipeline() { return GuiPipeline.TEXTURED; }

        @Override
        public TextureSetup textureSetup() { return texture; }

        @Override
        public ScreenRectangle scissorArea() { return null; }

        @Override
        public ScreenRectangle bounds() { return bounds; }
    }
}
