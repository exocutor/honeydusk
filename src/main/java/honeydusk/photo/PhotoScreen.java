package honeydusk.photo;

import com.mojang.blaze3d.platform.InputConstants;
import honeydusk.Keys;
import honeydusk.gui.Plate;
import honeydusk.gui.Sounds;
import honeydusk.gui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class PhotoScreen extends Screen {
    private static final int GROUND = 0xD81B2338, PALE = 0xFFD8E2F8, CAP = 0xFF7CA8E6, INK = 0xFF2C1E3A, HONEY = 0xFFFFC55C;
    private static final int HINT_LINES = 3;
    private static final float HINTS_STAY = 14.0f, WORD_STAYS = 2.6f;

    private boolean hidden;

    private PhotoPanel panel;
    private float out, age, wordAge = 99.0f;
    private boolean ahead, back, toLeft, toRight, up, down, fast, rollLeft, rollRight;
    private float rolling;
    // where a press outside the panel began, to tell a click from a drag
    private boolean looking, dragged;
    private double pressX, pressY;
    private float markAge = 99.0f, markX, markY;

    PhotoScreen() { super(Component.translatable("honeydusk.photo.name")); }

    static boolean canFreeze() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        return server != null && !server.isPublished();
    }

    @Override
    protected void init() { panel = new PhotoPanel(this, width, height, place -> PhotoMode.camera().go(place, 0.9f)); }

    @Override
    public boolean isPauseScreen() { return PhotoLook.FREEZE.on() && canFreeze(); }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
        float seconds = PhotoMode.seconds();
        if (PhotoShot.exposing()) {
            PhotoFrame.draw(graphics, width, height, 0.0f, true);
            return;
        }
        if (panel == null || !PhotoMode.open()) return;
        age += seconds;
        wordAge += seconds;
        markAge += seconds;
        PhotoFrame.draw(graphics, width, height, seconds, false);
        drawMark(graphics);
        PhotoShot.drawShutter(graphics, width, height);
        float goal = hidden || age < 0.35f ? 0.0f : 1.0f;
        out += (goal - out) * (1.0f - (float) Math.exp(-seconds * 11.0f));
        if (Math.abs(goal - out) < 0.004f) out = goal;
        graphics.nextStratum();
        // the first picture shows the keys are known
        if (!PhotoShot.ready()) age = Math.max(age, HINTS_STAY);
        if (!hidden) drawHints(graphics);
        drawWord(graphics);
        PhotoShot.drawPrint(graphics, mouseX, mouseY);
        panel.draw(graphics, mouseX, mouseY, out, seconds);
    }

    // brackets that close in on what the lens was set to
    private void drawMark(GuiGraphicsExtractor graphics) {
        if (markAge > 1.1f) return;
        float in = Math.min(1.0f, markAge / 0.28f), spread = 9.0f + 12.0f * (1.0f - in) * (1.0f - in), share = Math.min(1.0f, (1.1f - markAge) / 0.35f);
        int x = Math.round(markX), y = Math.round(markY), wide = Math.round(spread), color = Math.round(255 * share) << 24 | HONEY & 0xFFFFFF, shade = Math.round(150 * share) << 24 | INK & 0xFFFFFF;
        for (int pass = 0; pass < 2; pass++) {
            int paint = pass == 0 ? shade : color, by = 1 - pass;
            for (int side = -1; side <= 1; side += 2) {
                for (int rise = -1; rise <= 1; rise += 2) {
                    int cornerX = x + side * wide + by, cornerY = y + rise * wide + by;
                    graphics.fill(Math.min(cornerX, cornerX - side * 5), cornerY, Math.max(cornerX, cornerX - side * 5) + 1, cornerY + 1, paint);
                    graphics.fill(cornerX, rise < 0 ? cornerY + 1 : cornerY - 5, cornerX + 1, rise < 0 ? cornerY + 6 : cornerY, paint);
                }
            }
        }
    }

    private record Hint(String text, String... keys) {
        int wide() {
            float wide = Type.BODY.width(text) + 2;
            for (var key : keys) wide += Type.BODY.width(key) + 9;
            return (int) wide;
        }
    }

    private static String name(KeyMapping key) { return key.getTranslatedKeyMessage().getString(); }

    private List<Hint> hints() {
        var options = minecraft.options;
        String four = name(options.keyUp) + name(options.keyLeft) + name(options.keyDown) + name(options.keyRight);
        String fly = four.length() == 4 ? four : name(options.keyUp) + " " + name(options.keyLeft) + " " + name(options.keyDown) + " " + name(options.keyRight);
        return List.of(new Hint(PhotoFrame.say("hint.fly"), fly), new Hint(PhotoFrame.say("hint.look"), PhotoFrame.say("hint.drag")),
                new Hint(PhotoFrame.say("hint.focus"), PhotoFrame.say("hint.click")), new Hint(PhotoFrame.say("hint.hide"), "H"),
                new Hint(PhotoFrame.say("hint.field"), PhotoFrame.say("hint.wheel")), new Hint(PhotoFrame.say("hint.take"), "Enter"),
                new Hint(PhotoFrame.say("hint.roll"), "Q", "E"), new Hint(PhotoFrame.say("hint.rise"), name(options.keyJump), name(options.keyShift)));
    }

    private void drawHints(GuiGraphicsExtractor graphics) {
        float in = Math.min(1.0f, Math.max(0.0f, (age - 0.6f) / 0.35f)), gone = Math.max(0.0f, (age - HINTS_STAY) / 0.4f);
        if (in <= 0.0f || gone >= 1.0f) return;
        int room = width - PhotoPanel.WIDE - 26, left = 6, line = 0, x = 0, widest = 0;
        var lines = new ArrayList<List<Hint>>();
        lines.add(new ArrayList<>());
        for (var hint : hints()) {
            int wide = hint.wide();
            if (x > 0 && x + wide > room - 12) {
                // a small screen keeps to the first few
                if (lines.size() == HINT_LINES) break;
                lines.add(new ArrayList<>());
                x = 0;
            }
            lines.get(lines.size() - 1).add(hint);
            x += wide + 9;
            widest = Math.max(widest, x - 9);
        }
        int tall = lines.size() * 15 + 6, sunk = Math.round((tall + 10) * (1.0f - PhotoMode.smooth(in) + gone * gone)), top = height - 8 - tall + sunk;
        Plate.draw(graphics, left, top, left + widest + 12, top + tall, GROUND, 0xD8596A98, 0xD8101624, 2);
        for (var hints : lines) {
            int at = left + 6, y = top + 4 + 15 * line++;
            for (var hint : hints) {
                int pen = at;
                for (var key : hint.keys) {
                    int cap = (int) Type.BODY.width(key) + 7;
                    Plate.tinted(graphics, pen, y, pen + cap, y + 11, CAP, 0xFF3F5D8C, 1);
                    Type.BODY.draw(graphics, key, pen + 4, y + 1, INK);
                    pen += cap + 2;
                }
                Type.BODY.draw(graphics, hint.text, pen + 2, y + 1, PALE);
                at += hint.wide() + 9;
            }
        }
    }

    // a word at the lower edge once everything else has gone
    private void drawWord(GuiGraphicsExtractor graphics) {
        if (!hidden || wordAge > WORD_STAYS) return;
        String text = PhotoFrame.say("hidden_panel");
        float in = Math.min(1.0f, wordAge / 0.25f), gone = Math.max(0.0f, (wordAge - WORD_STAYS + 0.3f) / 0.3f);
        int wide = (int) Type.BODY.width(text) + 27, left = (width - wide) / 2, top = height - 25 + Math.round(30 * (1.0f - PhotoMode.smooth(in) + gone * gone));
        Plate.draw(graphics, left, top, left + wide, top + 17, GROUND, 0xD8596A98, 0xD8101624, 2);
        Plate.tinted(graphics, left + 5, top + 3, left + 17, top + 14, CAP, 0xFF3F5D8C, 1);
        Type.BODY.draw(graphics, "H", left + 9, top + 4, INK);
        Type.BODY.draw(graphics, text, left + 22, top + 4, PALE);
    }

    // the keys held down move the camera as each frame begins
    void fly(PhotoCamera camera, float seconds) {
        boolean still = panel != null && panel.writing() || !PhotoShot.ready();
        float along = still ? 0.0f : (ahead ? 1.0f : 0.0f) - (back ? 1.0f : 0.0f), aside = still ? 0.0f : (toRight ? 1.0f : 0.0f) - (toLeft ? 1.0f : 0.0f);
        camera.fly(along, aside, still ? 0.0f : (up ? 1.0f : 0.0f) - (down ? 1.0f : 0.0f), fast, seconds);
        if (still || rollLeft == rollRight) {
            rolling = 0.0f;
            return;
        }
        rolling += (rollRight ? 1.0f : -1.0f) * 32.0f * seconds;
        int whole = (int) rolling;
        if (whole == 0) return;
        rolling -= whole;
        PhotoLook.ROLL.set(PhotoLook.ROLL.value() + whole);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (PhotoShot.click(event.x(), event.y())) return true;
        if (out > 0.5f && panel.over(event.x(), event.y())) {
            switch (panel.press(event.x(), event.y(), event.button() == InputConstants.MOUSE_BUTTON_RIGHT)) {
                case TAKE -> PhotoShot.press();
                case HIDE -> hide(true);
                case LEAVE -> PhotoMode.leave(false);
                default -> {}
            }
            return true;
        }
        panel.write(false);
        looking = true;
        dragged = false;
        pressX = event.x();
        pressY = event.y();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double acrossBy, double downBy) {
        if (panel.drag(event.x())) return true;
        if (!looking || !PhotoShot.ready()) return true;
        if (!dragged && Math.hypot(event.x() - pressX, event.y() - pressY) < 2.0) return true;
        dragged = true;
        // a narrow view turns slower, the picture keeps up with the hand
        double turning = 0.17 * minecraft.getWindow().getGuiScale() * PhotoLook.FIELD.eased() / 70.0;
        PhotoMode.camera().turn((float) (acrossBy * turning), (float) (downBy * turning));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        panel.release();
        if (looking && !dragged && event.button() == InputConstants.MOUSE_BUTTON_LEFT) focus(event.x(), event.y());
        looking = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double along) {
        int steps = along > 0.0 ? 1 : along < 0.0 ? -1 : 0;
        if (steps == 0) return true;
        if (out > 0.5f && panel.over(x, y)) panel.scroll(x, y, steps);
        else if (PhotoLook.FIELD.set(PhotoLook.FIELD.value() - steps * 3)) Sounds.tick(1.0f - PhotoLook.FIELD.value() / 100.0f);
        return true;
    }

    // sets the lens to what is under the pointer
    private void focus(double x, double y) {
        if (!PhotoShot.ready() || PhotoMode.camera().gliding()) return;
        var own = minecraft.gameRenderer.mainCamera();
        double tall = Math.tan(Math.toRadians(PhotoLook.FIELD.eased()) / 2.0), wide = tall * width / height;
        var way = new Vector3f((float) ((x / width * 2.0 - 1.0) * wide), (float) ((1.0 - y / height * 2.0) * tall), -1.0f);
        double depth = way.length();
        way.normalize().rotate(own.rotation());
        Vec3 from = own.position(), to = from.add(way.x * 128.0, way.y * 128.0, way.z * 128.0);
        var hit = minecraft.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, minecraft.player));
        double away = hit.getType() == HitResult.Type.MISS ? 128.0 : hit.getLocation().distanceTo(from);
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity == minecraft.player && !own.isDetached()) continue;
            var met = entity.getBoundingBox().inflate(0.1).clip(from, to);
            if (met.isPresent()) away = Math.min(away, met.get().distanceTo(from));
        }
        PhotoLook.FOCUS.set(PhotoLook.focusFor((float) (away / depth)));
        if (!PhotoLook.BLUR.on()) PhotoLook.BLUR.set(45);
        markX = (float) x;
        markY = (float) y;
        markAge = 0.0f;
        Sounds.point();
    }

    private void hide(boolean away) {
        hidden = away;
        wordAge = 0.0f;
        if (away) Sounds.shut();
        else Sounds.open();
    }

    private boolean held(KeyEvent event, boolean on) {
        var options = minecraft.options;
        boolean known = false;
        if (options.keyUp.matches(event)) { ahead = on; known = true; }
        if (options.keyDown.matches(event)) { back = on; known = true; }
        if (options.keyLeft.matches(event)) { toLeft = on; known = true; }
        if (options.keyRight.matches(event)) { toRight = on; known = true; }
        if (options.keyJump.matches(event)) { up = on; known = true; }
        if (options.keyShift.matches(event)) { down = on; known = true; }
        if (options.keySprint.matches(event)) { fast = on; known = true; }
        if (event.key() == InputConstants.KEY_Q) { rollLeft = on; known = true; }
        if (event.key() == InputConstants.KEY_E) { rollRight = on; known = true; }
        return known;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean enter = event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER;
        if (panel.writing()) {
            if (event.key() == InputConstants.KEY_BACKSPACE && !PhotoLook.caption.isEmpty()) {
                PhotoLook.caption = PhotoLook.caption.substring(0, PhotoLook.caption.offsetByCodePoints(PhotoLook.caption.length(), -1));
            } else if (enter || event.isEscape()) {
                panel.write(false);
            }
            return true;
        }
        if (event.isEscape() || Keys.photo(event)) PhotoMode.leave(false);
        else if (enter) PhotoShot.press();
        else if (event.key() == InputConstants.KEY_H) hide(!hidden);
        else if (event.key() == InputConstants.KEY_TAB) panel.step(event.hasShiftDown() ? -1 : 1);
        else if (event.key() == InputConstants.KEY_G) {
            PhotoLook.GRID.set(PhotoLook.GRID.on() ? 0 : 1);
            Sounds.set(PhotoLook.GRID.on());
        } else held(event, true);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) { return held(event, false); }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!panel.writing() || !event.isAllowedChatCharacter()) return false;
        if (PhotoLook.caption.codePointCount(0, PhotoLook.caption.length()) < PhotoLook.LONGEST_CAPTION) PhotoLook.caption += event.codepointAsString();
        return true;
    }

    @Override
    public void onClose() { PhotoMode.leave(false); }

    @Override
    public void removed() {
        if (panel != null) panel.write(false);
        super.removed();
    }
}
