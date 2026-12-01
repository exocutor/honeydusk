package honeydusk.gui;

import honeydusk.Words;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.util.Mth;

public final class Author {
    // how tall the figure stands and how wide its place is, in the interface's units
    public static final int TALL = 92, WIDE = 56;

    // how long the figure has stood, in seconds, and how far its greeting has come up, 0 to 1
    private static float stood, greeted;
    // when the figure last leapt, by its own clock, and how far its hand is up, 0 to 1
    private static float poked, raised;
    // how long a leap lasts, in seconds
    private static final float LEAP = 0.62f;
    // whether the last leap was clicked for, and whether it has come down yet
    private static boolean clicked, down;
    private static float tall = 1.0f, flung, lean;
    // how sorry the figure is, 0 to 1, it wears off in a few seconds
    private static float sorry;
    // how many clicks have come one upon another, and when the last of them came
    private static int pokes;
    private static float pokedLast;

    private static final int SAYINGS = 10;
    private static final int PAPER = 0xFFF6EEDC, LINE = 0xFF1A1512, SHADE = 0xFFDCCFB6, HEADING = 0xFFD06A12, WORDS = 0xFF3A2E22;
    private static int saying, blipped;
    private static float typed;
    private static boolean talking;
    // what it has to say about what was just done, or null, and how long that has stood fully said
    private static String aside;
    private static float asideFor;

    private Author() {}

    public static void arrive() {
        stood = 0.0f;
        greeted = 0.0f;
        poked = 0.0f;
        clicked = false;
        down = false;
        sorry = 0.0f;
        pokes = 0;
        saying = 0;
        typed = 0.0f;
        aside = null;
    }

    public static void poke() {
        leap(true);
        pokes = stood - pokedLast < 1.2f ? pokes + 1 : 1;
        pokedLast = stood;
        if (pokes == 5) {
            say("enough");
        } else if (talking) {
            typed = Float.MAX_VALUE;
        } else {
            if (aside == null) saying++;
            aside = null;
            typed = 0.0f;
        }
    }

    public static void remark(String about) {
        boolean glad = !about.equals("off");
        if (glad) leap(false);
        else sorry = 1.0f;
        Sounds.remark(glad);
        say(about);
    }

    private static void say(String about) {
        aside = about;
        asideFor = 0.0f;
        typed = 0.0f;
    }

    private static void leap(boolean turning) {
        poked = stood;
        clicked = turning;
        down = false;
        sorry = 0.0f;
        Sounds.jump();
    }

    public static boolean over(double x, double y, int middle, int foot) {
        return x >= middle - WIDE / 2 && x < middle + WIDE / 2 && y >= foot - TALL && y < foot;
    }

    public static void draw(GuiGraphicsExtractor graphics, int middle, int foot, int noteLeft, int noteRight, float seconds, int mouseX, int mouseY, int slid) {
        var game = Minecraft.getInstance();
        stood += seconds;
        greeted = Math.min(1.0f, greeted + seconds / 0.3f * (stood > 0.35f ? 1.0f : 0.0f));
        sorry = Math.max(0.0f, sorry - seconds / 3.5f);
        float since = stood - poked;
        boolean waving = sorry <= 0.0f && (since > LEAP && since < 3.6f || over(mouseX, mouseY, middle, foot));
        raised += ((waving ? 1.0f : 0.0f) - raised) * Math.min(1.0f, seconds * 10.0f);
        float air = Math.max(0.0f, Math.min(1.0f, since / LEAP)), aloft = since < LEAP ? Mth.sin(air * Mth.PI) : 0.0f;
        float landed = since - LEAP, wobble = landed > 0.0f ? (float) Math.exp(-landed * 9.0f) * Mth.cos(landed * 24.0f) : 0.0f;
        if (landed > 0.0f && !down) {
            down = true;
            Sounds.land();
        }
        float sag = Math.min(1.0f, sorry * 3.0f);
        tall = 1.0f + 0.14f * aloft - 0.16f * wobble - (since < 0.07f ? 0.12f * since / 0.07f : 0.0f) + 0.012f * Mth.sin(stood * 2.4f) - 0.05f * sag;
        flung = aloft;
        float turn = clicked && since < LEAP ? 360.0f * air * air * (3.0f - 2.0f * air) : 0.0f;
        int hop = Math.round(aloft * (clicked ? 26.0f : 14.0f));
        foot -= hop;
        lean = Mth.clamp((mouseX - middle) / 700.0f, -0.07f, 0.07f);
        var model = Figure.model();
        pose(model, mouseX - middle, mouseY - (foot - TALL), sag);
        float sway = Mth.sin(stood * 1.3f) * 4.0f * (1.0f - sag);
        // the figure is placed in the game's own units, whatever the screen is drawn at
        var placed = graphics.pose();
        float fit = placed.m00();
        Figure.draw(graphics, model, fit * 0.97f * TALL / 2.125f, -6.0f, 24.0f + sway + turn, -1.0625f, Math.round(placed.m20() + fit * (middle + slid - WIDE / 2)),
                Math.round(placed.m21() + fit * (foot - TALL - 10)), Math.round(placed.m20() + fit * (middle + slid + WIDE / 2)), Math.round(placed.m21() + fit * (foot + 10)));

        String key = aside != null ? "honeydusk.author.says." + aside : "honeydusk.author." + saying % SAYINGS;
        String[] said = {Words.say(key), Words.say(key + ".words")};
        List<String> lines = Type.BODY.wrap(said[1], noteRight - noteLeft - 14);
        int whole = said[0].length();
        for (String line : lines) whole += line.length();
        if (greeted >= 1.0f && typed < whole) {
            typed = Math.min(whole, typed + seconds * 34.0f);
            if ((int) typed / 2 != blipped) {
                blipped = (int) typed / 2;
                Sounds.talk(blipped);
            }
        }
        talking = typed < whole && greeted >= 1.0f;
        if (aside != null && !talking && (asideFor += seconds) > 4.5f) {
            aside = null;
            typed = Float.MAX_VALUE;
        }
        int tall = 21 + lines.size() * 10, bottom = foot + hop - TALL - 8, top = bottom - tall;
        if (greeted < 0.05f) return;
        // the bubble pops out over the figure: small at first, a little too large, then its own size
        float t = greeted - 1.0f, size = 1.0f + 2.9f * t * t * t + 1.9f * t * t;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(middle, bottom + 5);
        pose.rotate(Mth.sin(stood * 1.9f) * 0.012f);
        pose.scale(size, size);
        pose.translate(-middle, -(bottom + 5));
        for (int pass = 0; pass < 2; pass++) {
            // first the dark line round it, then the paper inside
            int grow = pass == 0 ? 1 : 0, color = pass == 0 ? LINE : PAPER;
            graphics.fill(noteLeft + 4 - grow, top - grow, noteRight - 4 + grow, bottom + grow, color);
            graphics.fill(noteLeft + 2 - grow, top + 1 - grow, noteRight - 2 + grow, bottom - 1 + grow, color);
            graphics.fill(noteLeft + 1 - grow, top + 2 - grow, noteRight - 1 + grow, bottom - 2 + grow, color);
            graphics.fill(noteLeft - grow, top + 4 - grow, noteRight + grow, bottom - 4 + grow, color);
            // its tail, down to the figure's head
            for (int step = 0; step < 5; step++) graphics.fill(middle + 2 - grow + step, bottom + step, middle + 9 + grow - step, bottom + step + 1 + grow, color);
        }
        graphics.fill(noteLeft + 4, bottom - 2, noteRight - 4, bottom, SHADE);
        float left = typed;
        String shown = said[0].substring(0, (int) Math.min(said[0].length(), left));
        Type.BODY.draw(graphics, shown, noteLeft + 7, top + 6, HEADING);
        left -= said[0].length();
        for (int line = 0; line < lines.size() && left > 0.0f; line++) {
            String text = lines.get(line);
            Type.BODY.draw(graphics, text.substring(0, (int) Math.min(text.length(), left)), noteLeft + 7, top + 18 + line * 10, WORDS);
            left -= text.length();
        }
        if (!talking && aside == null) {
            // all said: a small arrow bobs in the bubble's corner, for the click that brings the next
            int arrowLeft = noteRight - 12, arrowTop = bottom - 9 + Math.round(Mth.sin(stood * 5.0f));
            for (int step = 0; step < 3; step++) graphics.fill(arrowLeft + step, arrowTop + step, arrowLeft + 5 - step, arrowTop + step + 1, HEADING);
        }
        pose.popMatrix();
    }

    private static void pose(Model<?> model, float pointerAcross, float pointerDown, float sag) {
        model.resetPose();
        var root = model.root();
        var head = root.getChild("head");
        var hand = root.getChild("right_arm");
        var other = root.getChild("left_arm");
        float wave = Mth.sin(stood * 9.0f);
        hand.zRot = 0.06f + (2.29f + 0.32f * wave) * raised;
        hand.xRot = -0.15f * raised;
        other.zRot = -0.06f - 0.02f * Mth.sin(stood * 1.7f);
        head.yRot = Mth.clamp(pointerAcross / 260.0f, -0.6f, 0.6f) * (1.0f - sag);
        head.xRot = Mth.clamp(pointerDown / 320.0f, -0.35f, 0.35f) * (1.0f - sag);
        head.zRot = 0.07f * Mth.sin(stood * 2.2f) * (1.0f - sag);
        // a head a size too large, as in a cartoon, it nods along while the figure speaks
        head.xScale = head.yScale = head.zScale = 1.22f;
        if (talking) head.xRot += 0.09f * Mth.sin(typed * 1.7f);
        float turn = stood % 11.0f, idle = raised < 0.1f && sag <= 0.0f && turn > 8.6f ? Mth.sin((turn - 8.6f) / 2.4f * Mth.PI) : 0.0f;
        other.zRot -= 2.55f * idle;
        other.xRot = -0.5f * idle;
        head.zRot += 0.16f * idle;
        root.getChild("right_leg").zRot = 0.07f * idle * Mth.sin(stood * 6.0f);
        root.getChild("left_leg").zRot = 0.07f * idle * Mth.sin(stood * 6.0f);
        // sorry, it hangs its head, shakes it slowly and lets its hands fall forward
        head.xRot += 0.5f * sag;
        head.yRot += 0.28f * sag * Mth.sin(stood * 5.0f);
        hand.xRot -= 0.22f * sag;
        other.xRot -= 0.22f * sag;
        // in the air both hands go up and the legs tuck apart
        hand.zRot += (2.5f - hand.zRot) * flung;
        other.zRot += (-2.5f - other.zRot) * flung;
        root.getChild("right_leg").xRot = 0.55f * flung;
        root.getChild("left_leg").xRot = -0.55f * flung;
        // squash and stretch: taller is thinner, flatter is wider, and the feet stay on the ground
        root.yScale = tall;
        root.xScale = root.zScale = 1.0f / Mth.sqrt(tall);
        root.y += 24.0f * (1.0f - tall);
        root.zRot = lean;
    }
}
