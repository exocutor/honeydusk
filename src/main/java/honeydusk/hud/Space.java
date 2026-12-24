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
        int lines = options.showSubtitles().get() ? ((SubtitlesAccess) subtitles).honeydusk$audible().size() : 0;
        subtitlesTop = lines == 0 ? tall : tall - 35 - (lines - 1) * 10 - 6;
        sidebarBottom = sidebarLines == 0 ? 0 : tall / 2 + sidebarLines * 9 / 3 + 1;
        sidebarTop = sidebarLines == 0 ? 0 : sidebarBottom - sidebarLines * 9 - 11;
        var screen = game.gui.screen();
        open = (screen == null || screen instanceof ChatScreen) && !game.debugEntries.isOverlayVisible();
    }
}
