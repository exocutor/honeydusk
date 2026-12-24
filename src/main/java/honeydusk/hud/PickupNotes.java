package honeydusk.hud;

import honeydusk.Clock;
import honeydusk.HoneyduskOptions;
import honeydusk.gui.Plate;
import honeydusk.gui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// what was just picked up, as rows that slide in at the lower right, add up and leave
public final class PickupNotes {
    private static final int TALL = 18, STEP = 21, MOST_WIDE = 150, LEAST_WIDE = 84, MOST_ROWS = 6;
    private static final long STAY = 3_600_000_000L;
    private static final Soft.Beat BEAT = new Soft.Beat();
    private static final Soft BASE = new Soft(Float.NaN);
    private static final List<Row> ROWS = new ArrayList<>();
    private static int roomBefore;
    private static long drawn;

    private static final class Row {
        final ItemStack stack;
        final String said;
        final Soft.Presence shown = new Soft.Presence(0.3f, 0.26f);
        final Soft place = new Soft(Float.NaN), wide = new Soft(0.0f);
        String name = "", told = "";
        int count, nameWide, toldWide, tint;
        float bumped = 9.0f;
        long last;

        Row(ItemStack stack) {
            this.stack = stack;
            said = stack.getHoverName().getString();
            tint = switch (stack.getRarity()) {
                case COMMON -> Signs.YELLOW;
                case UNCOMMON -> Signs.PEACH;
                case RARE -> Signs.BLUE;
                case EPIC -> Signs.PINK;
            };
        }

        void add(int more) {
            count += more;
            last = Clock.nanos();
            told = "+" + count;
            toldWide = Signs.width(told);
            name = "";
        }
    }

    private PickupNotes() {}

    private static boolean stays(Row row) { return Clock.nanos() - row.last < STAY; }

    static boolean wanted() { return !ROWS.isEmpty(); }

    static void forget() { ROWS.clear(); }

    // the game tells of everything that is picked up, by anyone near
    public static void taken(int thing, int taker, int amount) {
        if (!HoneyduskOptions.pickupNotes()) return;
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null || taker != game.player.getId()) return;
        Entity entity = game.level.getEntity(thing);
        ItemStack stack = entity instanceof ItemEntity item ? item.getItem() : entity instanceof AbstractArrow arrow ? arrow.getPickupItemStackOrigin() : ItemStack.EMPTY;
        if (!stack.isEmpty() && amount > 0) add(stack, amount);
    }

    private static void add(ItemStack stack, int amount) {
        for (var row : ROWS) {
            if (!stays(row) || !ItemStack.isSameItemSameComponents(row.stack, stack)) continue;
            row.add(amount);
            row.bumped = 0.0f;
            return;
        }
        // while the interface is hidden no row slides out by itself
        if (Clock.nanos() - drawn > 500_000_000L) ROWS.removeIf(each -> !stays(each));
        var row = new Row(stack.copyWithCount(1));
        row.add(amount);
        ROWS.add(row);
    }

    static String test() {
        add(new ItemStack(Items.OAK_LOG), 12);
        add(new ItemStack(Items.GOLDEN_APPLE), 1);
        add(new ItemStack(Items.WHEAT_SEEDS), 3);
        return "honeydusk.command.notes_slide_in";
    }

    static void draw(GuiGraphicsExtractor graphics, Space space) {
        float seconds = BEAT.seconds();
        drawn = Clock.nanos();
        if (ROWS.isEmpty()) return;
        // beside the chat when there is room for names, else in the corner by the hotbar with the pictures alone
        int beside = space.wide / 2 + Space.HOTBAR + space.besideRight + 4, room = Math.min(MOST_WIDE, space.wide - 3 - space.chatRight);
        boolean small = room < LEAST_WIDE;
        if (small) room = Math.max(38, Math.min(48, space.wide - 3 - beside));
        int bottom = space.wide - 3 - room >= beside ? space.tall - (small ? 4 : 18) : space.aboveBars;
        int ceiling = small ? space.tall - 42 : Math.max(space.sidebarBottom, Math.max(space.effectsBottom, space.toastsBottom)) + 3;
        if (!small) bottom = Math.min(bottom, space.subtitlesTop - 2);
        if (!small && bottom - ceiling < STEP && space.sidebarBottom > 0) {
            bottom = space.sidebarTop - 3;
            ceiling = Math.max(space.effectsBottom, space.toastsBottom) + 3;
        }
        int fit = Math.max(1, Math.min(MOST_ROWS, (bottom - ceiling) / STEP));
        if (Float.isNaN(BASE.at) || ROWS.size() == 1 && ROWS.get(0).shown.at == 0.0f) BASE.set(bottom);
        // makes way quickly, comes back slowly
        float base = BASE.toward(bottom, seconds, bottom < BASE.at ? 34.0f : 12.0f);

        // the oldest rows leave early when there are more than fit
        int staying = 0;
        for (int at = ROWS.size() - 1; at >= 0; at--) {
            var row = ROWS.get(at);
            if (stays(row) && ++staying > fit) row.last -= STAY;
        }
        boolean open = space.open;
        float below = 0.0f;
        for (int at = ROWS.size() - 1; at >= 0; at--) {
            var row = ROWS.get(at);
            boolean stays = stays(row);
            if (Float.isNaN(row.place.at)) row.place.set(below);
            // it comes in only when the row before it has moved up and left its place free
            boolean waits = stays && row.shown.at <= 0.0f && at > 0 && ROWS.get(at - 1).place.at - row.place.at < TALL;
            if (!waits && row.shown.step(stays, seconds) <= 0.0f && !stays) {
                ROWS.remove(at);
                continue;
            }
            float place = row.place.toward(below, seconds, 18.0f);
            if (stays) below += STEP;
            if (open && !waits) row(graphics, row, space.wide - 3, Math.round(base - place), room, small, seconds, roomBefore != room);
        }
        roomBefore = room;
    }

    private static void row(GuiGraphicsExtractor graphics, Row row, int right, int bottom, int room, boolean small, float seconds, boolean again) {
        row.bumped += seconds;
        if (!small && (again || row.name.isEmpty())) {
            row.name = Signs.fit(row.said, room - 22 - 5 - row.toldWide - 5);
            row.nameWide = (int) Math.ceil(Type.BODY.width(row.name));
        }
        int full = 22 + (small ? 0 : row.nameWide + 5) + row.toldWide + 5;
        if (row.shown.at < 0.1f) row.wide.set(full);
        int wide = Math.round(row.wide.toward(full, seconds, 22.0f));
        float come = stays(row) ? Soft.land(row.shown.at) : Soft.ease(row.shown.at);
        int away = Math.round((wide + 6) * (1.0f - come)), left = right - wide + away, top = bottom - TALL;
        right += away;
        Signs.plate(graphics, left, top, right, top + TALL - 2, row.tint);
        // the picture is a little taller than the plate and stands out over it
        LookPlate.grown(graphics, row.stack, left + 3, top - 1, bump(row.bumped, 0.16f));
        if (!small) {
            boolean cut = wide < full;
            if (cut) graphics.enableScissor(left + 2, top, right - row.toldWide - 8, top + TALL);
            Type.BODY.draw(graphics, row.name, left + 22, top + 4, Signs.INK);
            if (cut) graphics.disableScissor();
        }
        var pose = graphics.pose();
        float size = bump(row.bumped, 0.45f);
        pose.pushMatrix();
        // the middle of the count, taken off again in full so that it rests on whole units
        float middle = row.toldWide / 2.0f;
        pose.translate(right - 5.0f - middle, top + 8.5f);
        pose.scale(size, size);
        pose.translate(-middle, -2.5f);
        Signs.draw(graphics, row.told, 0, 0, Plate.toward(Signs.INK, row.tint, 0.18f));
        pose.popMatrix();
    }

    private static float bump(float since, float by) {
        float t = since / 0.26f;
        return t >= 1.0f ? 1.0f : 1.0f + by * (float) Math.sin(Math.PI * t);
    }
}
