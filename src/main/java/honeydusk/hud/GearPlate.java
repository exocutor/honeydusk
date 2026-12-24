package honeydusk.hud;

import honeydusk.HoneyduskOptions;
import honeydusk.Words;
import honeydusk.gui.Plate;
import honeydusk.gui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

// what is worn and held, with how much of it is left, beside the hotbar
final class GearPlate {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int TALL = 24, CELL = 17;
    // a piece is told of when this little of it is left, and once more at the second mark
    private static final float LOW = 0.1f, LAST = 0.03f;
    private static final float SAID = 4.5f;
    private static final Soft.Beat BEAT = new Soft.Beat();
    private static final Soft.Presence SHOWN = new Soft.Presence(0.3f, 0.2f), NOTE = new Soft.Presence(0.22f, 0.3f);
    private static final Soft WIDE = new Soft(0.0f), EDGE = new Soft(Float.NaN);
    private static final Piece[] PIECES = new Piece[SLOTS.length];
    private static final List<Piece> LINED = new ArrayList<>();
    private static Piece warned;
    private static String note = "";
    private static float noteLeft, clock;
    private static int noteWide;

    private static final class Piece {
        ItemStack stack = ItemStack.EMPTY;
        boolean worn;
        int left;
        float share;
        String count = "";
        final Soft bar = new Soft(1.0f);
        final Soft.Presence shown = new Soft.Presence(0.22f, 0.12f);
        // seconds since it was told of
        float shaken = 9.0f;
        int x;
    }

    private GearPlate() {}

    static boolean wanted() { return HoneyduskOptions.gearPlate() || SHOWN.at > 0.0f; }

    static void forget() {
        SHOWN.at = 0.0f;
        noteLeft = 0.0f;
        LINED.clear();
        for (var piece : PIECES) if (piece != null) piece.worn = false;
    }

    static void tick(Minecraft game) {
        if (!HoneyduskOptions.gearPlate()) return;
        for (int at = 0; at < SLOTS.length; at++) {
            if (PIECES[at] == null) PIECES[at] = new Piece();
            var piece = PIECES[at];
            var stack = game.player.getItemBySlot(SLOTS[at]);
            boolean same = piece.worn && piece.stack.is(stack.getItem());
            piece.worn = !stack.isEmpty() && stack.isDamageableItem();
            if (!piece.worn) continue;
            int whole = Math.max(1, stack.getMaxDamage()), left = whole - stack.getDamageValue();
            float share = left / (float) whole, before = piece.share;
            if (!same) piece.bar.set(share);
            if (!same || left != piece.left) piece.count = String.valueOf(left);
            piece.stack = stack;
            piece.left = left;
            piece.share = share;
            if (same && (before > LOW && share <= LOW || before > LAST && share <= LAST)) warn(piece);
        }
    }

    private static void warn(Piece piece) {
        warned = piece;
        piece.shaken = 0.0f;
        noteLeft = SAID;
        note = Words.say("honeydusk.hud.left").replace("%s", String.valueOf(piece.left));
        noteWide = (int) Math.ceil(Type.BODY.width(note));
    }

    static String test() {
        Piece worst = null;
        for (var piece : PIECES) if (piece != null && piece.worn && (worst == null || piece.share < worst.share)) worst = piece;
        if (worst == null) return "honeydusk.command.wear_something";
        warn(worst);
        return "honeydusk.command.the_gear_plate_warns";
    }

    static void draw(GuiGraphicsExtractor graphics, Space space) {
        float seconds = BEAT.seconds();
        clock += seconds;
        if (Float.isNaN(EDGE.at)) EDGE.set(space.besideLeft);
        int edge = space.wide / 2 - Space.HOTBAR - 4 - Math.round(EDGE.toward(space.besideLeft, seconds, 18.0f));
        int room = edge - 2, most = (room - 5) / CELL;

        // the pieces that fit, the most worn ones first when not all of them do
        boolean any = false;
        for (var piece : PIECES) any |= piece != null && piece.worn;
        // with nothing left to show the plate leaves with what it held
        if (any) {
            LINED.clear();
            for (var piece : PIECES) if (piece != null && piece.worn) LINED.add(piece);
        }
        while (LINED.size() > Math.max(0, most)) {
            Piece best = LINED.get(0);
            for (var piece : LINED) if (piece.share > best.share) best = piece;
            LINED.remove(best);
        }
        var game = Minecraft.getInstance();
        boolean open = space.open && game.gui.screen() == null && !game.player.isSpectator();
        boolean here = HoneyduskOptions.gearPlate() && open && any && !LINED.isEmpty();
        if (SHOWN.step(here, seconds) <= 0.0f) return;

        var held = PIECES[0];
        int count = held != null && LINED.contains(held) ? Signs.width(held.count) + 4 : 0;
        int across = LINED.size() * CELL + 5 + count;
        if (across > room) {
            across -= count;
            count = 0;
        }
        if (!LINED.isEmpty()) {
            if (SHOWN.at < 0.1f) WIDE.set(across);
            WIDE.toward(across, seconds, 24.0f);
        }
        float come = here ? Soft.land(SHOWN.at) : Soft.ease(SHOWN.at);
        int right = edge, left = right - Math.round(WIDE.at), top = space.tall - TALL - 2 + Math.round((TALL + 6) * (1.0f - come));
        Signs.plate(graphics, left, top, right, top + TALL, Signs.LAVENDER);
        Signs.window(graphics, left + 2, top + 2, right - 2, top + TALL - 2, Signs.GROUND);

        graphics.enableScissor(left + 2, top - 2, right - 2, space.tall);
        int x = right - 3 - CELL * LINED.size() + 1;
        for (var piece : LINED) {
            int at = x;
            if (piece == held) at -= count;
            piece.x = at;
            piece(graphics, piece, at, top, seconds);
            if (piece == held && count > 0) Signs.draw(graphics, piece.count, at + CELL + 1, top + 9, piece.share <= LOW ? Signs.ROSE : Signs.PALE);
            x += CELL;
        }
        graphics.disableScissor();
        for (var piece : PIECES) if (piece != null && !LINED.contains(piece)) piece.shown.at = 0.0f;

        note(graphics, right, top, seconds, here);
    }

    private static void piece(GuiGraphicsExtractor graphics, Piece piece, int x, int top, float seconds) {
        piece.shaken += seconds;
        piece.shown.step(true, seconds);
        float share = piece.bar.toward(piece.share, seconds, 10.0f);
        if (piece.share <= LOW) {
            // a slow breath of red behind a piece that is nearly gone, quicker when it is on its last
            float breath = 0.5f - 0.5f * (float) Math.cos(clock * (piece.share <= LAST ? 6.0f : 3.6f));
            graphics.fill(x, top + 3, x + 16, top + TALL - 3, Plate.toward(Signs.GROUND, Signs.BAD, 0.15f + 0.4f * breath));
        }
        var pose = graphics.pose();
        float shake = piece.shaken < 0.8f ? (float) Math.sin(piece.shaken * 26.0f) * (0.8f - piece.shaken) * 0.3f : 0.0f, size = 0.6f + 0.4f * Soft.land(piece.shown.at);
        boolean moved = shake != 0.0f || size != 1.0f;
        if (moved) {
            pose.pushMatrix();
            pose.translate(x + 8.0f, top + 10.0f);
            pose.rotate(shake);
            pose.scale(size, size);
            pose.translate(-x - 8.0f, -top - 10.0f);
        }
        graphics.item(piece.stack, x, top + 2);
        if (moved) pose.popMatrix();
        int full = Math.max(1, Math.round(14.0f * share)), colour = Signs.measure(share);
        graphics.fill(x + 1, top + 19, x + 15, top + 21, Signs.GROOVE);
        graphics.fill(x + 1, top + 19, x + 1 + full, top + 21, colour);
        graphics.fill(x + 1, top + 19, x + 1 + full, top + 20, Plate.toward(colour, 0xFFFFFFFF, 0.35f));
    }

    // a word over the plate about the piece that is nearly gone, under the lowest line of the chat
    private static void note(GuiGraphicsExtractor graphics, int right, int top, float seconds, boolean here) {
        noteLeft = Math.max(0.0f, noteLeft - seconds);
        if (NOTE.step(noteLeft > 0.0f && here, seconds) <= 0.0f || warned == null) return;
        int wide = noteWide + 9;
        if (wide > right - 2) return;
        int at = Math.max(2, Math.min(warned.x + 8 - wide / 2, right - wide));
        float come = Soft.land(NOTE.at);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(warned.x + 8.0f, top - 1.0f);
        pose.scale(come, come);
        pose.translate(-warned.x - 8.0f, -top + 1.0f);
        Plate.tinted(graphics, at, top - 14, at + wide, top - 2, Signs.ROSE, Plate.toward(Signs.ROSE, 0xFF000000, 0.42f), 1);
        Type.BODY.draw(graphics, note, at + 5, top - 12, Signs.INK);
        pose.popMatrix();
    }
}
