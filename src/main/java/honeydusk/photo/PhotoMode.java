package honeydusk.photo;

import honeydusk.HoneyduskOptions;
import honeydusk.Words;
import honeydusk.gui.Notice;
import honeydusk.gui.Sounds;
import honeydusk.visuals.PhotoPass;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class PhotoMode {
    private enum Stage { AWAY, OPEN, LEAVING }

    private static final float OUT = 1.1f, BACK = 0.75f, HURRY = 0.25f, NEAR = 0.8f;

    private static Stage stage = Stage.AWAY;
    private static PhotoCamera camera;
    private static ClientLevel level;
    // how far the picture has gone over from the game's look to the chosen one
    private static float presence;
    private static long lastFrame;
    private static float seconds;
    private static boolean hudWasShown;
    private static Vec3 stood;
    private static float healthy;
    private static int settling;

    private PhotoMode() {}

    public static boolean on() { return stage != Stage.AWAY; }

    static boolean open() { return stage == Stage.OPEN; }

    public static float share() { return stage == Stage.OPEN ? smooth(presence) : presence; }

    static float seconds() { return seconds; }

    static PhotoCamera camera() { return camera; }

    // the key: opens the mode, or tells where it is switched on
    public static void press(Minecraft game) {
        if (!HoneyduskOptions.photoMode()) Notice.show(Words.say("honeydusk.photo.switched_off"), false);
        else if (!start(game)) Sounds.end();
    }

    // the command: opens the mode, takes a picture in it or leaves it, and gives back the key of its answer
    public static String test(Minecraft game, String what) {
        if (!HoneyduskOptions.photoMode()) return "honeydusk.photo.switched_off";
        if (what.equals("shot") && on()) PhotoShot.press();
        else if (what.equals("leave") && on()) leave(false);
        else if (!ready(game)) return "honeydusk.command.photo_needs_calm";
        // the chat closes itself once the command has run
        else game.execute(() -> start(game));
        return "honeydusk.command.photo";
    }

    private static boolean ready(Minecraft game) {
        var player = game.player;
        return !on() && player != null && game.level != null && player.isAlive() && !player.isSleeping() && player.hurtTime <= 0 && game.getCameraEntity() == player;
    }

    public static boolean start(Minecraft game) {
        if (!ready(game)) return false;
        var player = game.player;
        var own = game.gameRenderer.mainCamera();
        PhotoPass.ready();
        level = game.level;
        camera = new PhotoCamera(own.position(), own.yRot(), own.xRot(), player.getEyePosition());
        camera.go(PhotoLook.PLACE.value(), OUT);
        stage = Stage.OPEN;
        presence = 0.0f;
        lastFrame = 0L;
        PhotoLook.settle();
        stood = player.position();
        healthy = player.getHealth();
        settling = 8;
        hudWasShown = !game.gui.hud.isHidden();
        if (hudWasShown) game.gui.hud.toggle();
        game.gui.setScreen(new PhotoScreen());
        Sounds.open();
        return true;
    }

    static void leave(boolean hurried) {
        if (stage != Stage.OPEN) return;
        presence = smooth(presence);
        stage = Stage.LEAVING;
        PhotoLook.save();
        PhotoShot.cancel();
        camera.leave(hurried ? HURRY : BACK);
        var game = Minecraft.getInstance();
        if (game.gui.screen() instanceof PhotoScreen) game.gui.setScreen(null);
        Sounds.shut();
    }

    public static void tick(Minecraft game) {
        if (stage == Stage.AWAY) return;
        var player = game.player;
        if (player == null || game.level != level) {
            finish(game);
            return;
        }
        if (stage != Stage.OPEN) return;
        if (!(game.gui.screen() instanceof PhotoScreen)) {
            leave(false);
            return;
        }
        // steps that were under way when the key was pressed may still run out
        if (settling > 0 && !game.isPaused()) {
            settling--;
            stood = player.position();
        }
        boolean hurt = player.hurtTime > 0 || !player.isAlive() || player.getHealth() < healthy - 0.01f;
        healthy = player.getHealth();
        if (hurt || player.position().distanceToSqr(stood) > 0.0025) {
            leave(hurt);
            return;
        }
        PhotoShot.tick(game);
    }

    // called as each frame begins, before the game places its camera
    public static void frame() {
        if (stage == Stage.AWAY || PhotoShot.exposing()) return;
        var game = Minecraft.getInstance();
        if (game.player == null || game.level != level) {
            finish(game);
            return;
        }
        long now = System.nanoTime();
        seconds = lastFrame == 0L ? 0.0f : Math.min(0.05f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        PhotoLook.ease(seconds);
        camera.advance(seconds);
        if (stage == Stage.OPEN) {
            presence = Math.min(1.0f, presence + seconds / OUT);
            if (game.gui.screen() instanceof PhotoScreen screen) screen.fly(camera, seconds);
        } else {
            presence = Math.min(presence, 1.0f - camera.glided());
            if (!camera.gliding()) {
                finish(game);
                return;
            }
        }
        PhotoSky.advance(game, stage == Stage.OPEN, seconds);
        PhotoFigure.advance(seconds);
        PhotoShot.advance(seconds);
    }

    private static void finish(Minecraft game) {
        stage = Stage.AWAY;
        presence = 0.0f;
        camera = null;
        level = null;
        PhotoSky.drop(game);
        PhotoShot.cancel();
        if (hudWasShown && game.gui.hud.isHidden()) game.gui.hud.toggle();
        if (game.gui.screen() instanceof PhotoScreen) game.gui.setScreen(null);
    }

    public static float field(float own) {
        if (stage == Stage.AWAY) return own;
        return own + (PhotoLook.FIELD.eased() - own) * share();
    }

    public interface Mount {
        void honeydusk$stand(Vec3 place, float yaw, float pitch, float roll, boolean figure);
    }

    // called once the game has placed its camera
    public static void mount(Camera own, Mount mount) {
        if (stage == Stage.AWAY || camera == null) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        var eyes = player.getEyePosition(partial);
        camera.home(own.position(), own.yRot(), own.xRot(), eyes);
        var place = camera.place();
        boolean figure = place.distanceTo(eyes) > NEAR && PhotoLook.POSE.value() != PhotoFigure.HIDDEN;
        mount.honeydusk$stand(place, camera.yaw(), camera.pitch(), (float) Math.toRadians(PhotoLook.ROLL.eased()) * share(), figure);
    }

    static float smooth(float share) { return share * share * (3.0f - 2.0f * share); }
}
