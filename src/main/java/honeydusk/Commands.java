package honeydusk;

import honeydusk.visuals.Atmosphere;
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
            boolean end = game.level.dimension() == Level.END && HoneyduskOptions.endNebula();
            if (!end && !game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.shootingStars()) {
                answer = Words.say("honeydusk.command.shooting_stars_show_under_an_open");
            } else {
                if (end) honeydusk.visuals.EndSky.testStar(game.level.getGameTime(), player.getYRot());
                else NightLights.testStar(game.level.getGameTime(), player.getYRot());
                answer = Words.say("honeydusk.command.a_shooting_star_crosses_the_sky");
            }
        } else if (words.length == 2 && (words[1].equals("measure") || words[1].equals("fit"))) {
            answer = Words.say("honeydusk.command.measure");
            boolean picks = words[1].equals("fit");
            game.execute(() -> game.gui.setScreen(new honeydusk.budget.MeterScreen(new honeydusk.gui.SettingsScreen(null), picks)));
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("aurora")) {
            if (!game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.aurora()) {
                answer = Words.say("honeydusk.command.the_aurora_shows_under_an_open");
            } else {
                NightLights.testAurora(game.level.getGameTime());
                answer = Words.say("honeydusk.command.the_aurora_is_lit_for_a");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("end_flash")) {
            if (game.level.dimension() != Level.END) {
                answer = Words.say("honeydusk.command.flashes_burn_in_the_end_only");
            } else {
                honeydusk.visuals.EndFlash.test(game.level, player.getYRot(), player.getXRot());
                answer = Words.say("honeydusk.command.a_flash_burns");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("storm")) {
            if (!Atmosphere.outdoors(game.level) || !HoneyduskOptions.biomeAtmosphere()) {
                answer = Words.say("honeydusk.command.storms_come_in_the_overworld_only");
            } else {
                honeydusk.visuals.Storm.test(game.level.getGameTime());
                answer = Words.say("honeydusk.command.a_storm_comes_over");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("rain")) {
            if (!honeydusk.visuals.Rainfall.falls(game.level)) {
                answer = Words.say("honeydusk.command.rain_needs_weather");
            } else {
                honeydusk.visuals.Rainfall.test(game.level);
                answer = Words.say("honeydusk.command.rain_falls_for_half_a_minute");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("splash")) {
            if (!HoneyduskOptions.splashes()) {
                answer = Words.say("honeydusk.command.splashes_are_switched_off_in_honeydusks");
            } else if (honeydusk.visuals.Splashes.test(game)) {
                answer = Words.say("honeydusk.command.a_splash_where_you_are_looking");
            } else {
                answer = Words.say("honeydusk.command.look_at_water_within_twelve_blocks");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("mist")) {
            if (!Atmosphere.outdoors(game.level) || !HoneyduskOptions.morningMist()) {
                answer = Words.say("honeydusk.command.mist_needs_the_overworld");
            } else {
                Ambience.testMist(game.level);
                answer = Words.say("honeydusk.command.mist_gathers");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("sea_glow")) {
            if (!Atmosphere.outdoors(game.level) || !HoneyduskOptions.seaGlow()) {
                answer = Words.say("honeydusk.command.sea_glow_needs_the_overworld");
            } else {
                honeydusk.visuals.SeaGlow.test(game.level);
                answer = Words.say("honeydusk.command.the_sea_glows");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("seeds")) {
            if (!Atmosphere.outdoors(game.level) || !HoneyduskOptions.driftingSeeds()) {
                answer = Words.say("honeydusk.command.seeds_need_the_overworld");
            } else {
                honeydusk.visuals.Seeds.test(game.level);
                answer = Words.say("honeydusk.command.seeds_fly");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("leaves")) {
            if (!Atmosphere.outdoors(game.level) || !HoneyduskOptions.leafLitter()) {
                answer = Words.say("honeydusk.command.leaves_need_the_overworld");
            } else if (honeydusk.visuals.Whirls.test(game.level, player)) {
                answer = Words.say("honeydusk.command.a_whirl_takes_the_leaves");
            } else {
                answer = Words.say("honeydusk.command.stand_on_level_ground");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("crumbs")) {
            if (!HoneyduskOptions.crumbs()) {
                answer = Words.say("honeydusk.command.crumbs_are_switched_off");
            } else if (game.hitResult instanceof net.minecraft.world.phys.BlockHitResult looked && honeydusk.visuals.Crumbs.test(game.level, looked.getBlockPos())) {
                answer = Words.say("honeydusk.command.a_block_goes_to_pieces");
            } else {
                answer = Words.say("honeydusk.command.look_at_a_block");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("bite")) {
            if (!HoneyduskOptions.crumbs()) {
                answer = Words.say("honeydusk.command.crumbs_are_switched_off");
            } else {
                answer = Words.say(honeydusk.visuals.Crumbs.testHeld(player) ? "honeydusk.command.what_you_hold_crumbles" : "honeydusk.command.hold_something");
            }
        } else if (words.length == 3 && words[1].equals("test") && (words[2].equals("hurt") || words[2].equals("death"))) {
            if (!HoneyduskOptions.creatureCrumbs()) {
                answer = Words.say("honeydusk.command.creature_crumbs_are_switched_off");
            } else if (honeydusk.visuals.Husks.test(game.level, words[2].equals("death"))) {
                answer = Words.say("honeydusk.command.the_creature_lives_on");
            } else {
                answer = Words.say("honeydusk.command.no_creature_is_near");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("moths")) {
            if (!HoneyduskOptions.lampLife()) {
                answer = Words.say("honeydusk.command.lamp_life_is_switched_off");
            } else if (honeydusk.visuals.Lamps.test(game.level)) {
                answer = Words.say("honeydusk.command.moths_come_to_the_lamp");
            } else {
                answer = Words.say("honeydusk.command.no_lamp_is_near");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("chest")) {
            if (!HoneyduskOptions.lidSwing()) {
                answer = Words.say("honeydusk.command.lids_are_switched_off");
            } else if (game.hitResult instanceof net.minecraft.world.phys.BlockHitResult looked && honeydusk.visuals.Lids.test(looked.getBlockPos())) {
                answer = Words.say("honeydusk.command.the_chest_opens");
            } else {
                answer = Words.say("honeydusk.command.look_at_a_chest");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("door")) {
            if (!HoneyduskOptions.doorSwing()) {
                answer = Words.say("honeydusk.command.doors_are_switched_off");
            } else if (game.hitResult instanceof net.minecraft.world.phys.BlockHitResult looked && honeydusk.visuals.Doors.test(looked.getBlockPos())) {
                answer = Words.say("honeydusk.command.the_door_swings");
            } else {
                answer = Words.say("honeydusk.command.look_at_a_door");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("hotbar")) {
            if (!HoneyduskOptions.hotbarGlide()) {
                answer = Words.say("honeydusk.command.hotbar_is_switched_off");
            } else {
                // three slots along, so the frame has a way to travel
                var inventory = game.player.getInventory();
                inventory.setSelectedSlot((inventory.getSelectedSlot() + 3) % 9);
                answer = Words.say("honeydusk.command.the_frame_slides");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("cloud_shadows")) {
            if (!game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.cloudShadows()) {
                answer = Words.say("honeydusk.command.cloud_shadows_need_a_sky");
            } else {
                honeydusk.visuals.CloudShadows.test();
                answer = Words.say("honeydusk.command.cloud_shadows_shown");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("sun_shadows")) {
            if (!game.level.dimensionType().hasSkyLight() || !HoneyduskOptions.sunShadows()) {
                answer = Words.say("honeydusk.command.sun_shadows_need_a_sky");
            } else {
                honeydusk.visuals.SunShadows.test();
                answer = Words.say("honeydusk.command.sun_shadows_shown");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("chat")) {
            if (!HoneyduskOptions.chatArrival()) {
                answer = Words.say("honeydusk.command.chat_is_switched_off");
            } else {
                player.sendSystemMessage(Component.literal(Words.say("honeydusk.command.chat_first")));
                answer = Words.say("honeydusk.command.chat_second");
            }
        } else if (words.length == 3 && words[1].equals("test") && words[2].equals("frames")) {
            boolean shown = !honeydusk.burden.Burden.on();
            honeydusk.burden.Burden.show(shown);
            answer = Words.say(shown ? "honeydusk.command.frames" : "honeydusk.command.frames_off");
        } else if (words.length >= 3 && words.length <= 4 && words[1].equals("test") && words[2].equals("photo")) {
            answer = Words.say(honeydusk.photo.PhotoMode.test(game, words.length == 4 ? words[3] : ""));
        } else if (words.length == 3 && words[1].equals("test") && honeydusk.hud.Helpers.test(words[2], game) instanceof String told) {
            answer = Words.say(told);
        } else {
            answer = Words.say("honeydusk.command.commands");
        }
        Component text = Component.literal(answer);
        player.sendSystemMessage(text);
        return true;
    }
}
