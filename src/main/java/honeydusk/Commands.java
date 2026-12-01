package honeydusk;

import honeydusk.visuals.Ambience;
import honeydusk.visuals.NightLights;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

public final class Commands {
    private Commands() {}

    public static boolean run(String command) {
        String[] words = command.trim().split("\\s+");
        if (!words[0].equals("honeydusk")) return false;
        var game = Minecraft.getInstance();
        var player = game.player;
        if (player == null || game.level == null) return true;
        String answer;
        if (words.length == 3 && words[1].equals("test") && words[2].equals("shooting_star")) {
            if (!game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.shootingStars()) {
                answer = Words.say("honeydusk.command.shooting_stars_show_under_an_open");
            } else {
                NightLights.testStar(game.level.getGameTime(), player.getYRot());
                answer = Words.say("honeydusk.command.a_shooting_star_crosses_the_sky");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("aurora")) {
            if (!game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.aurora()) {
                answer = Words.say("honeydusk.command.the_aurora_shows_under_an_open");
            } else {
                NightLights.testAurora(game.level.getGameTime());
                answer = Words.say("honeydusk.command.the_aurora_is_lit_for_a");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("rain")) {
            if (game.level.dimension() != Level.OVERWORLD || !HoneyduskOptions.slantedRain()) {
                answer = Words.say("honeydusk.command.rain_falls_in_the_overworld_only");
            } else {
                Ambience.testRain(game.level);
                answer = Words.say("honeydusk.command.rain_falls_for_half_a_minute");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("splash")) {
            if (!HoneyduskOptions.splashes()) {
                answer = Words.say("honeydusk.command.splashes_are_switched_off_in_honeydusks");
            } else if (Ambience.testSplash(game)) {
                answer = Words.say("honeydusk.command.a_splash_where_you_are_looking");
            } else {
                answer = Words.say("honeydusk.command.look_at_water_within_twelve_blocks");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("mist")) {
            if (game.level.dimension() != Level.OVERWORLD || !HoneyduskOptions.morningMist()) {
                answer = Words.say("honeydusk.command.mist_needs_the_overworld");
            } else {
                Ambience.testMist(game.level);
                answer = Words.say("honeydusk.command.mist_gathers");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("chest")) {
            if (!HoneyduskOptions.lidSwing()) {
                answer = Words.say("honeydusk.command.lids_are_switched_off");
            } else if (game.hitResult instanceof net.minecraft.world.phys.BlockHitResult looked && honeydusk.visuals.Lids.test(looked.getBlockPos())) {
                answer = Words.say("honeydusk.command.the_chest_opens");
            } else {
                answer = Words.say("honeydusk.command.look_at_a_chest");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("cloud_shadows")) {
            if (!game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.cloudShadows()) {
                answer = Words.say("honeydusk.command.cloud_shadows_need_a_sky");
            } else {
                honeydusk.visuals.CloudShadows.test();
                answer = Words.say("honeydusk.command.cloud_shadows_shown");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("chat")) {
            if (!HoneyduskOptions.chatArrival()) {
                answer = Words.say("honeydusk.command.chat_is_switched_off");
            } else {
                player.sendSystemMessage(Component.literal(Words.say("honeydusk.command.chat_first")));
                answer = Words.say("honeydusk.command.chat_second");
            }
        } else {
            answer = Words.say("honeydusk.command.commands");
        }
        Component text = Component.literal(answer);
        player.sendSystemMessage(text);
        return true;
    }
}
