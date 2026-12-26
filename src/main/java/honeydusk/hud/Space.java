package honeydusk.hud;

import honeydusk.gui.Notice;
import honeydusk.mixin.BossBarsAccess;
import honeydusk.mixin.ChatAccess;
import honeydusk.mixin.SubtitlesAccess;
import honeydusk.mixin.ToastsAccess;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.scores.Objective;

// what the game itself has on the play screen this frame, for the helpers to keep clear of
final class Space {
    // half the hotbar, the room the off hand's slot takes beside it, and the room of the attack indicator there
    static final int HOTBAR = 91, OFF_HAND = 29, INDICATOR = 25;

    int wide, tall;
    // where the boss bars, the effect icons and the toasts end, and where the two on the right begin
    int bossBottom, effectsLeft, effectsBottom, toastsLeft, toastsBottom, noticeBottom;
    // how much is taken beside the hotbar on either side
    int besideLeft, besideRight;
    // the lowest edge above the hearts, the food, the air and a mount's hearts
    int aboveBars;
    // where the chat's lines begin, the bottom of the screen when there are none
    int chatTop;
    // how far down the lines reach that stay on without the debug screen
    int debugBottom;
    int chatRight, subtitlesTop, sidebarTop, sidebarBottom;
    boolean open;

    private static Objective sidebar;
    private static int sidebarSeen, sidebarLines;

    static void sidebar(Objective objective) {
        sidebar = objective;
        sidebarSeen = 0;
    }

    static void tick() {
        if (sidebar != null && sidebarSeen++ > 2) sidebar = null;
        sidebarLines = sidebar == null ? 0 : (int) sidebar.getScoreboard().listPlayerScores(sidebar).stream().filter(each -> !each.isHidden()).limit(15L).count();
    }

    void read(Minecraft game, int wide, int tall, BossHealthOverlay bosses, SubtitleOverlay subtitles, ChatComponent chat, int ticks) {
        this.wide = wide;
        this.tall = tall;
        var options = game.options;
        var player = game.player;
        int bars = Math.min(((BossBarsAccess) bosses).honeydusk$events().size(), Math.max(1, (tall / 3 - 12 + 18) / 19));
        bossBottom = bars == 0 ? 0 : 19 * bars - 2;
        noticeBottom = Notice.showing() ? 25 : 0;

        int good = 0, bad = 0;
        for (var effect : player.getActiveEffects()) {
            if (!effect.showIcon()) continue;
            if (effect.getEffect().value().isBeneficial()) good++;
            else bad++;
        }
        effectsLeft = wide - 25 * Math.max(good, bad);
        effectsBottom = bad > 0 ? 53 : good > 0 ? 27 : 0;
        int toasts = ((ToastsAccess) game.gui.toastManager()).honeydusk$toasts().size();
        toastsLeft = wide - 160;
        toastsBottom = toasts * 32;

        boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT, indicator = options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
        int off = player.getOffhandItem().isEmpty() ? 0 : OFF_HAND, strike = indicator ? INDICATOR : 0;
        besideLeft = rightHanded ? off : strike;
        besideRight = rightHanded ? strike : off;

        int hearts = player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth() ? Math.min(30, (int) (mount.getMaxHealth() + 0.5f) / 2) : 0;
        aboveBars = tall - 50 - Math.max(0, (hearts + 9) / 10 - 1) * 10;

        // the newest line comes first, and lines are gone after ten seconds unless the chat is open
        var said = ((ChatAccess) chat).honeydusk$lines();
        boolean spoken = options.chatVisibility().get() != ChatVisiblity.HIDDEN && !said.isEmpty() && (chat.isChatFocused() || ticks - said.get(0).addedTime() < 200);
        chatRight = spoken ? (int) Math.ceil(ChatComponent.getWidth(options.chatWidth().get()) + 12.0 * options.chatScale().get()) : 0;
        double lineTall = 9.0 * (options.chatLineSpacing().get() + 1.0);
        int chatTall = ChatComponent.getHeight((chat.isChatFocused() ? options.chatHeightFocused() : options.chatHeightUnfocused()).get());
        long told = !spoken ? 0L : chat.isChatFocused() ? said.size() : said.stream().filter(line -> ticks - line.addedTime() < 200).count();
        chatTop = spoken ? tall - 41 - (int) Math.ceil(Math.min(told, (long) (chatTall / lineTall)) * lineTall * options.chatScale().get()) : tall;
        debugBottom = game.debugEntries.isOverlayVisible() ? 0 : game.debugEntries.getCurrentlyEnabled().size() * 10;
        int lines = options.showSubtitles().get() ? ((SubtitlesAccess) subtitles).honeydusk$audible().size() : 0;
        subtitlesTop = lines == 0 ? tall : tall - 35 - (lines - 1) * 10 - 6;
        sidebarBottom = sidebarLines == 0 ? 0 : tall / 2 + sidebarLines * 9 / 3 + 1;
        sidebarTop = sidebarLines == 0 ? 0 : sidebarBottom - sidebarLines * 9 - 11;
        var screen = game.gui.screen();
        open = (screen == null || screen instanceof ChatScreen) && !game.debugEntries.isOverlayVisible();
    }

    interface Taken {
        void take(float left, float top, float right, float bottom);
    }

    // everything on the play screen that nothing may be laid over
    void taken(Taken into) {
        into.take(wide / 2 - HOTBAR - besideLeft, aboveBars - 14, wide / 2 + HOTBAR + besideRight, tall);
        into.take(wide / 2 - 9, tall / 2 - 9, wide / 2 + 9, tall / 2 + 9);
        if (chatRight > 0) into.take(0, chatTop, chatRight, tall - 38);
        if (bossBottom > 0) into.take(wide / 2 - HOTBAR - 2, 0, wide / 2 + HOTBAR + 2, bossBottom);
        if (noticeBottom > 0) into.take(wide / 2 - 110, 0, wide / 2 + 110, noticeBottom);
        if (effectsBottom > 0) into.take(effectsLeft, 0, wide, effectsBottom);
        if (toastsBottom > 0) into.take(toastsLeft, 0, wide, toastsBottom);
        if (sidebarBottom > 0) into.take(wide - 130, sidebarTop, wide, sidebarBottom);
        if (subtitlesTop < tall) into.take(wide - 160, subtitlesTop, wide, tall - 30);
    }
}
