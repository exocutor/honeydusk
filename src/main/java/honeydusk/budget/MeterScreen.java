package honeydusk.budget;

import honeydusk.HoneyduskOptions;
import honeydusk.Words;
import honeydusk.gui.Plate;
import honeydusk.gui.SettingsScreen;
import honeydusk.gui.Sounds;
import honeydusk.gui.Type;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// a calm sheet over the world while it is measured, for the picture beneath changes from frame to frame
public final class MeterScreen extends Screen {
    private static final int GROUND = 0xFF151B2B, PLATE = 0xFF7CA8E6, HONEY = 0xFFFFC55C, HONEY_LIP = 0xFF96601E, INK = 0xFF2C1E3A, PALE = 0xFFE8F0FF, SOFT = 0xFF9FB0D0, GROOVE = 0xFF263150;
    private static final int WIDE = 330;
    // the most effects that are listed, the dearest first
    private static final int LISTED = 8;

    private record Button(String text, int left, int top, int right, int bottom, Runnable does) {
        boolean holds(double x, double y) { return x >= left && x < right && y >= top && y < bottom; }
    }

    private final SettingsScreen parent;
    // whether a look is picked as soon as there is something to pick it by
    private boolean picks;
    private int calm;
    private boolean measuring, measured;
    private Fit.Look look;
    private int changes;
    private final List<Button> buttons = new ArrayList<>();

    public MeterScreen(SettingsScreen parent, boolean picks) {
        super(Component.literal("Honeydusk"));
        this.parent = parent;
        this.picks = picks;
        measured = picks && Costs.any();
    }

    @Override
    public void tick() {
        if (measuring || measured) {
            if (measured && picks && Costs.any()) pick();
            return;
        }
        // the land and the shaders may still be on their way
        if (minecraft.gui.overlay() != null || minecraft.level == null || ++calm < 30) return;
        measuring = Meter.start(this::finished);
    }

    private void finished() {
        measuring = false;
        measured = true;
        Sounds.remark(true);
    }

    private void pick() {
        picks = false;
        look = Fit.pick(HoneyduskOptions.frameGoal());
        changes = Fit.changed(look).size();
        parent.dress(look.sets());
        Sounds.all(true);
    }

    private void again() {
        measured = false;
        look = null;
        calm = 0;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
        super.extractRenderState(graphics);
        graphics.fill(0, 0, width, height, GROUND);
        buttons.clear();
        int wide = Math.min(WIDE, width - 24), left = (width - wide) / 2;
        if (measured && !Costs.any()) unread(graphics, wide);
        else if (measured) results(graphics, left, wide);
        else progress(graphics, left, wide);
        for (var button : buttons) {
            boolean over = button.holds(mouseX, mouseY);
            Plate.tinted(graphics, button.left, button.top, button.right, button.bottom - 2, over ? Plate.toward(HONEY, 0xFFFFFFFF, 0.25f) : HONEY, HONEY_LIP, 2);
            Type.BODY.draw(graphics, button.text, button.left + (button.right - button.left - Type.BODY.width(button.text)) / 2.0f, button.top + 5, INK);
        }
    }

    private void progress(GuiGraphicsExtractor graphics, int left, int wide) {
        int top = height / 2 - 52;
        top = title(graphics, Words.say("honeydusk.budget.measuring"), top);
        for (String line : Type.BODY.wrap(Words.say("honeydusk.budget.hold_still"), wide)) {
            centred(graphics, line, top, PALE);
            top += 12;
        }
        top += 8;
        float share = measuring ? Meter.progress() : 0.0f;
        Plate.draw(graphics, left, top, left + wide, top + 12, GROOVE, Plate.toward(GROOVE, 0xFFFFFFFF, 0.2f), 0xFF0E1322, 1);
        int filled = Math.round((wide - 4) * share);
        if (filled > 0) graphics.fill(left + 2, top + 2, left + 2 + filled, top + 10, HONEY);
        button(Words.say("honeydusk.budget.stop"), width / 2, top + 28, this::onClose);
    }

    private void unread(GuiGraphicsExtractor graphics, int wide) {
        int top = height / 2 - 30;
        for (String line : Type.BODY.wrap(Words.say("honeydusk.budget.no_clock"), wide)) {
            centred(graphics, line, top, PALE);
            top += 12;
        }
        button(Words.say("honeydusk.budget.done"), width / 2, top + 10, this::onClose);
    }

    private void results(GuiGraphicsExtractor graphics, int left, int wide) {
        var listed = new ArrayList<String>();
        for (String key : Costs.keys()) if (Fit.seen(key) && Costs.of(key).cardSure()) listed.add(key);
        listed.sort(Comparator.comparingDouble(key -> -Math.abs(Costs.of(key).card())));
        var rows = listed.subList(0, Math.min(Math.min(LISTED, Math.max(1, (height - 150) / 12)), listed.size()));
        var told = told(wide);
        int top = Math.max(8, (height - 92 - rows.size() * 12 - told.size() * 12) / 2);
        top = title(graphics, Words.say("honeydusk.budget.measured"), top);
        centred(graphics, Words.say("honeydusk.budget.frame").formatted(Costs.number(Costs.card(), 1), Costs.number(Costs.hand(), 1)), top, PALE);
        top += 18;
        double most = rows.isEmpty() ? 1.0 : Math.abs(Costs.of(rows.get(0)).card());
        for (String key : rows) {
            var cost = Costs.of(key);
            String name = Words.say(key.equals(Meter.SPRITES) ? "honeydusk.budget.sprites" : "honeydusk.option." + key), much = (cost.card() < 0.0 ? "−" : "") + Costs.number(Math.abs(cost.card()), 2) + " ± " + Costs.number(Math.max(0.01, cost.cardGive()), 2) + " " + Words.say("honeydusk.budget.ms");
            int bar = left + wide * 9 / 20, end = left + wide - 90;
            Type.BODY.draw(graphics, name, left, top, PALE);
            graphics.fill(bar, top + 2, bar + Math.max(1, (int) Math.round((end - bar) * Math.abs(cost.card()) / most)), top + 7, cost.card() < 0.0 ? 0xFF4FB866 : PLATE);
            Type.BODY.draw(graphics, much, left + wide - Type.BODY.width(much), top, SOFT);
            top += 12;
        }
        top += 6;
        for (String line : told) {
            centred(graphics, line, top, PALE);
            top += 12;
        }
        top += 8;
        String good = Words.say("honeydusk.budget.done"), pick = Words.say("honeydusk.budget.pick").formatted(HoneyduskOptions.frameGoal()), again = Words.say("honeydusk.budget.again");
        if (look != null) pair(good, this::onClose, again, this::again, top);
        else pair(pick, () -> picks = true, good, this::onClose, top);
    }

    private void pair(String first, Runnable does, String second, Runnable also, int top) {
        int one = (int) Type.BODY.width(first) / 2 + 10, other = (int) Type.BODY.width(second) / 2 + 10;
        button(first, width / 2 - other - 6, top, does);
        button(second, width / 2 + one + 6, top, also);
    }

    private List<String> told(int wide) {
        if (look == null) return Type.BODY.wrap(Words.say("honeydusk.budget.how_sure"), wide);
        int goal = HoneyduskOptions.frameGoal();
        String said = (changes == 0 ? Words.say("honeydusk.budget.fits_already") : Words.say("honeydusk.budget.picked").formatted(changes)) + " "
                + Words.say(look.fits() ? "honeydusk.budget.reaches" : "honeydusk.budget.misses").formatted(look.frames(), goal);
        if (!look.fits()) said += " " + (look.share() > 0 ? Words.say("honeydusk.budget.smaller").formatted(look.share()) : Words.say("honeydusk.budget.no_help"));
        return Type.BODY.wrap(said, wide);
    }

    private int title(GuiGraphicsExtractor graphics, String text, int top) {
        for (String line : Type.TITLE.wrap(text, width - 24)) {
            Type.TITLE.draw(graphics, line, (width - Type.TITLE.width(line)) / 2, top, HONEY);
            top += 20;
        }
        return top + 4;
    }

    private void centred(GuiGraphicsExtractor graphics, String text, int top, int color) { Type.BODY.draw(graphics, text, (width - Type.BODY.width(text)) / 2, top, color); }

    private void button(String text, int middle, int top, Runnable does) {
        int half = (int) Type.BODY.width(text) / 2 + 10;
        buttons.add(new Button(text, middle - half, top, middle + half, top + 19, does));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        for (var button : List.copyOf(buttons)) {
            if (!button.holds(event.x(), event.y())) continue;
            Sounds.tap();
            button.does.run();
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (measured && event.isConfirmation()) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Meter.stop();
        super.removed();
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
