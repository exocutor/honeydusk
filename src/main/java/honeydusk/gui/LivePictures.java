package honeydusk.gui;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.Words;
import honeydusk.render.Picture;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

// the picture under the pointer comes alive: it is drawn layer by layer, each with a motion of its own,
// and a line that follows the pointer parts the side without the effect from the side with it
// tools/Previews.js makes the layers, tools/Live.js tells what each motion does
final class LivePictures {
    // how many pictures are kept ready at once
    private static final int SLOTS = 8;
    // how long the pointer rests on a card before its picture is read, and how long it takes to stir and to settle, in seconds
    private static final float AWAITED = 0.07f, STIRS = 0.35f, SETTLES = 0.28f;
    private static final int INK = 0xFF2C1E3A, KNOB = 0xFFFFFFFF;

    private enum Way { BOB, HOP, SWAY, LEAN, FALL, TOSS, SWELL, RING, BEAT, WINK, PULSE, FLASH, BLINK, STEP, WALK, ENTER, IN, GONE }

    private record Motion(Way way, float[] by, boolean snaps) {
        float by(int at) { return by[at]; }

        boolean tells(int at) { return by.length > at; }
    }

    private static final class Layer {
        char when;
        boolean soft;
        // where it lies on the picture, in the picture's own units, and on the sheet it is kept on
        float x, y, wide, tall;
        int fromU, fromV;
        final List<Motion> motions = new ArrayList<>();
        // the same in pixels of the screen, and on the sheet it is drawn from
        int left, top, across, down, u, v;
    }

    private record Made(NativeImage sheet, List<Layer> layers, float middle, float scale, float left, float top) {}

    private static final class Scene {
        int slot, wide, tall, sheetWide, sheetTall;
        float awaited, stirred, split = -1.0f, time;
        long drawn;
        boolean sided;
        Made made;
        CompletableFuture<Made> making;
        Identifier sheet;
    }

    private final Map<String, Scene> scenes = new HashMap<>();
    private long frame;

    void frame() { frame++; }

    // draws a card's picture in motion at this place, or says that the still one is to be drawn
    // pointed tells whether the pointer is on the card, goal where the line is to stand from left to right, light how bright all of it is, up to 255
    boolean draw(GuiGraphicsExtractor graphics, String key, int left, int top, int wide, int tall, int grain, boolean pointed, float goal, int light, float seconds) {
        var scene = scenes.get(key);
        if (scene == null) {
            if (!pointed) return false;
            scenes.put(key, scene = new Scene());
        }
        scene.drawn = frame;
        if (scene.wide != wide * grain || scene.tall != tall * grain) {
            forget(scene);
            scene.wide = wide * grain;
            scene.tall = tall * grain;
            scene.awaited = scene.stirred = 0.0f;
        }
        if (scene.made == null && !ready(scene, key, pointed, seconds)) return false;
        scene.stirred = Math.max(0.0f, Math.min(1.0f, scene.stirred + (pointed ? seconds / STIRS : -seconds / SETTLES)));
        if (scene.stirred <= 0.0f) {
            scene.time = 0.0f;
            scene.split = -1.0f;
            return false;
        }
        float rest = scene.made.middle, stir = smooth(scene.stirred);
        if (scene.split < 0.0f) scene.split = rest;
        scene.split += ((pointed ? goal : rest) - scene.split) * (1.0f - (float) Math.exp(-seconds * (pointed ? 20.0f : 14.0f)));
        scene.time += seconds;
        int split = scene.sided ? Math.round(scene.split * scene.wide) : 0;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(left, top);
        pose.scale(1.0f / grain, 1.0f / grain);
        if (split > 0) layers(graphics, scene, '-', 0, split, stir, light);
        if (split < scene.wide) layers(graphics, scene, '+', split, scene.wide, stir, light);
        pose.popMatrix();
        if (scene.sided) line(graphics, left, top, wide, tall, scene.split, stir);
        return true;
    }

    private boolean ready(Scene scene, String key, boolean pointed, float seconds) {
        if (scene.making == null) {
            scene.awaited = pointed ? scene.awaited + seconds : 0.0f;
            if (scene.awaited < AWAITED) return false;
            int wide = scene.wide, tall = scene.tall;
            scene.slot = slot();
            scene.making = CompletableFuture.supplyAsync(() -> make(key, wide, tall), Util.backgroundExecutor());
        }
        if (!pointed || !scene.making.isDone()) return false;
        var made = scene.making.getNow(null);
        // what has no layers stays a still picture
        if (made == null) return false;
        scene.sheetWide = made.sheet.getWidth();
        scene.sheetTall = made.sheet.getHeight();
        scene.sheet = name(scene.slot);
        Picture.show("Honeydusk live picture", scene.sheet, made.sheet);
        for (var layer : made.layers) scene.sided |= layer.when != '=';
        scene.made = made;
        scene.making = null;
        return true;
    }

    // a place for one more, that of the picture seen the longest ago once all are taken
    private int slot() {
        var held = scenes.entrySet().stream().filter(each -> each.getValue().made != null || each.getValue().making != null).toList();
        for (int slot = 0; slot < SLOTS; slot++) {
            int tried = slot;
            if (held.stream().noneMatch(each -> each.getValue().slot == tried)) return slot;
        }
        var oldest = held.stream().min(Comparator.comparingLong(each -> each.getValue().drawn)).orElseThrow();
        forget(oldest.getValue());
        scenes.remove(oldest.getKey());
        return oldest.getValue().slot;
    }

    private static Identifier name(int slot) { return Identifier.fromNamespaceAndPath("honeydusk", "gui_live/" + slot); }

    void close() {
        for (var scene : scenes.values()) {
            if (scene.made != null) Picture.drop(scene.sheet);
            forget(scene);
        }
        scenes.clear();
    }

    private static void forget(Scene scene) {
        if (scene.making != null) scene.making.thenAccept(made -> { if (made != null) made.sheet.close(); });
        scene.making = null;
        scene.made = null;
        scene.sided = false;
    }

    // ---- drawing

    private float moveX, moveY, turn, size, seen, aboutX, aboutY;
    private float[] within;

    private void layers(GuiGraphicsExtractor graphics, Scene scene, char side, int from, int to, float stir, int light) {
        var made = scene.made;
        var pose = graphics.pose();
        float pixels = 1.0f / made.scale;
        graphics.enableScissor(from, 0, to, scene.tall);
        for (var layer : made.layers) {
            if (layer.when != '=' && layer.when != side) continue;
            pose(layer, scene.time);
            float clear = 1.0f + (seen - 1.0f) * stir, grown = 1.0f + (size - 1.0f) * stir, turned = turn * stir;
            int alpha = Math.round(255.0f * clear);
            if (alpha < 3 || grown < 0.01f) continue;
            // the game's pixels are square and stay so: things move by whole pixels of the screen
            int x = Math.round(moveX * stir * pixels), y = Math.round(moveY * stir * pixels), color = alpha << 24 | light << 16 | light << 8 | light;
            boolean cut = within != null && stir > 0.0f;
            if (cut) graphics.enableScissor(Math.round((within[0] - made.left) * pixels), Math.round((within[1] - made.top) * pixels), Math.round((within[0] + within[2] - made.left) * pixels), Math.round((within[1] + within[3] - made.top) * pixels));
            boolean plain = Math.abs(turned) < 0.0005f && Math.abs(grown - 1.0f) < 0.0005f;
            if (!plain) {
                float middleX = (aboutX - made.left) * pixels, middleY = (aboutY - made.top) * pixels;
                pose.pushMatrix();
                pose.translate(middleX + x, middleY + y);
                pose.rotate(turned);
                pose.scale(grown, grown);
                pose.translate(-middleX - x, -middleY - y);
            }
            graphics.blit(GuiPipeline.TEXTURED, scene.sheet, layer.left + x, layer.top + y, layer.u, layer.v, layer.across, layer.down, layer.across, layer.down, scene.sheetWide, scene.sheetTall, color);
            if (!plain) pose.popMatrix();
            if (cut) graphics.disableScissor();
        }
        graphics.disableScissor();
    }

    // the line between the two sides, a knob on it, and the name of each side at its foot
    private static void line(GuiGraphicsExtractor graphics, int left, int top, int wide, int tall, float split, float stir) {
        int x = left + Math.round(split * wide), bottom = top + tall, middle = top + tall / 2;
        if (x <= left + 1 || x >= left + wide - 1) return;
        graphics.fill(x - 2, top, x - 1, bottom, clear(INK, 0.35f * stir));
        graphics.fill(x + 1, top, x + 2, bottom, clear(INK, 0.35f * stir));
        graphics.fill(x - 1, top, x + 1, bottom, clear(KNOB, stir));
        int from = Math.max(left, x - 6), to = Math.min(left + wide, x + 6);
        graphics.fill(from, middle - 6, to, middle + 6, clear(INK, stir));
        graphics.fill(Math.max(left, x - 5), middle - 5, Math.min(left + wide, x + 5), middle + 5, clear(KNOB, stir));
        graphics.fill(Math.max(left, x - 5), middle + 3, Math.min(left + wide, x + 5), middle + 5, clear(0xFFD8CCE0, stir));
        for (int step = 0; step < 2; step++) {
            if (x - 4 + step >= left) graphics.fill(x - 4 + step, middle - 1 - step, x - 3 + step, middle + 1 + step, clear(INK, stir));
            if (x + 4 - step <= left + wide) graphics.fill(x + 3 - step, middle - 1 - step, x + 4 - step, middle + 1 + step, clear(INK, stir));
        }
        String without = Words.say("honeydusk.screen.without"), with = Words.say("honeydusk.screen.with");
        int before = (int) Math.ceil(Type.BODY.width(without)) + 8, after = (int) Math.ceil(Type.BODY.width(with)) + 8;
        label(graphics, without, x - 4 - before, bottom - 15, before, stir * Math.min(1.0f, (x - 6 - before - left) / 12.0f), 0xFFE8E2F0);
        label(graphics, with, x + 4, bottom - 15, after, stir * Math.min(1.0f, (left + wide - x - 6 - after) / 12.0f), 0xFFFFC55C);
    }

    private static void label(GuiGraphicsExtractor graphics, String text, int left, int top, int wide, float share, int color) {
        if (share <= 0.05f) return;
        graphics.fill(left + 1, top, left + wide - 1, top + 12, clear(INK, 0.8f * share));
        graphics.fill(left, top + 1, left + 1, top + 11, clear(INK, 0.8f * share));
        graphics.fill(left + wide - 1, top + 1, left + wide, top + 11, clear(INK, 0.8f * share));
        Type.BODY.draw(graphics, text, left + 4, top + 2, clear(color, share));
    }

    private static int clear(int color, float share) { return Math.round(255.0f * Math.max(0.0f, Math.min(1.0f, share))) << 24 | color & 0xFFFFFF; }

    // ---- motion

    private static float sine(float turns) { return (float) Math.sin(turns * Math.PI * 2.0); }

    private static float part(float value) { return value - (float) Math.floor(value); }

    private static float share(float value) { return Math.max(0.0f, Math.min(1.0f, value)); }

    private static float smooth(float value) { value = share(value); return value * value * (3.0f - 2.0f * value); }

    // comes in at the start of a round and goes at its end
    private static float ends(float at, float over) { return share(Math.min(at, 1.0f - at) / over); }

    private static float spring(float at) { return at >= 1.0f ? 1.0f : 1.0f - (float) (Math.exp(-6.0 * at) * Math.cos(9.0 * at)); }

    private static float arc(float at) { return 4.0f * at * (1.0f - at); }

    private static float push(float at, float middle) { return Math.max(0.0f, 1.0f - Math.abs(at - middle) / 0.09f); }

    // where a layer is after so many seconds: moved, turned and grown about a point, and how much of it is seen
    private void pose(Layer layer, float time) {
        moveX = moveY = turn = 0.0f;
        size = seen = 1.0f;
        aboutX = layer.x + layer.wide / 2.0f;
        aboutY = layer.y + layer.tall / 2.0f;
        within = null;
        for (var each : layer.motions) {
            switch (each.way) {
                case BOB -> {
                    float at = sine(time / each.by(2) + each.by(3)) - sine(each.by(3));
                    moveX += each.by(0) * at;
                    moveY += each.by(1) * at;
                }
                case HOP -> {
                    float at = Math.abs(sine((time / each.by(2) + each.by(3)) / 2.0f)) - Math.abs(sine(each.by(3) / 2.0f));
                    moveX += each.by(0) * at;
                    moveY += each.by(1) * at;
                }
                case SWAY -> {
                    turn += (float) Math.toRadians(each.by(0) * (sine(time / each.by(1) + each.by(2)) - sine(each.by(2))));
                    about(each, 3);
                }
                case LEAN -> {
                    turn += (float) Math.toRadians(each.by(0) * (sine(time / each.by(1) + each.by(2)) - sine(each.by(2))));
                    aboutY = layer.y + layer.tall;
                }
                case FALL -> {
                    float at = part(time / each.by(2) + each.by(3));
                    moveX += each.by(0) * (at - each.by(3));
                    moveY += each.by(1) * (at - each.by(3));
                    seen *= ends(at, 0.18f);
                }
                case TOSS -> {
                    float at = part(time / each.by(2) + each.by(3));
                    moveX += each.by(0) * (at - each.by(3));
                    moveY += each.by(1) * (arc(at) - arc(each.by(3)));
                    seen *= ends(at, 0.12f);
                }
                case SWELL -> {
                    size *= 1.0f + each.by(0) * (sine(time / each.by(1) + each.by(2)) - sine(each.by(2)));
                    about(each, 3);
                }
                case RING -> {
                    float at = part(time / each.by(2) + each.by(3));
                    size *= each.by(0) + (each.by(1) - each.by(0)) * at;
                    seen *= ends(at, 0.3f);
                    about(each, 4);
                }
                case BEAT -> {
                    float at = part(time / each.by(1));
                    size *= 1.0f + each.by(0) * (push(at, 0.14f) + 0.7f * push(at, 0.36f));
                }
                case WINK -> {
                    float at = sine(time / each.by(0) + each.by(1) + 0.25f);
                    size *= Math.max(0.0f, at * 0.6f + 0.5f);
                    seen *= share(at + 1.0f);
                }
                case PULSE -> seen *= each.by(0) + (1.0f - each.by(0)) * (sine(time / each.by(1) + each.by(2) + 0.25f) + 1.0f) / 2.0f;
                case FLASH -> {
                    float at = part(time / each.by(0) + each.by(1)), dying = share(1.0f - (at - 0.16f) / 0.3f);
                    seen *= at < 0.05f ? 1.0f : at < 0.09f ? 0.25f : at < 0.16f ? 1.0f : dying * dying;
                }
                case BLINK -> seen *= part(time / each.by(0) + each.by(1)) < 0.5f ? 1.0f : 0.0f;
                case STEP -> seen *= (int) (part(time / each.by(2)) * each.by(1)) == (int) each.by(0) ? 1.0f : 0.0f;
                case WALK -> {
                    int stops = (int) each.by(2), legs = 2 * stops - 2;
                    float run = part(time / each.by(3)) * legs;
                    int leg = (int) run, here = leg < stops ? leg : legs - leg, next = leg + 1 < stops ? leg + 1 : legs - leg - 1;
                    float at = here + (each.snaps ? 0.0f : (next - here) * smooth((run - leg - 0.35f) / 0.65f));
                    moveX += each.by(0) * at;
                    moveY += each.by(1) * at;
                }
                case ENTER -> {
                    float at = part(time / each.by(3) + each.by(4)) * each.by(3), left = share((each.by(3) - at) / 0.2f), come = each.snaps ? 1.0f : spring(at / 0.5f);
                    moveX += each.by(0) * (1.0f - come);
                    moveY += each.by(1) * (1.0f - come);
                    size *= each.by(2) + (1.0f - each.by(2)) * come;
                    seen *= each.snaps ? at > 0.1f && left > 0.5f ? 1.0f : 0.0f : Math.min(share(at / 0.14f), left);
                }
                case IN -> within = each.by;
                case GONE -> seen = 0.0f;
            }
        }
    }

    private void about(Motion motion, int at) {
        if (!motion.tells(at + 1)) return;
        aboutX = motion.by(at);
        aboutY = motion.by(at + 1);
    }

    // ---- reading

    private static Made make(String key, int wide, int tall) {
        String at = "/assets/honeydusk/textures/gui/preview/live/" + key;
        try (var told = LivePictures.class.getResourceAsStream(at + ".txt"); var drawn = LivePictures.class.getResourceAsStream(at + ".png")) {
            if (told == null || drawn == null) return null;
            String[] lines = new String(told.readAllBytes(), StandardCharsets.UTF_8).strip().split("\\R"), first = lines[0].split(" ");
            // the picture is brought to the shape of its frame the way the still one is
            float scale = Math.min(Float.parseFloat(first[0]) / wide, Float.parseFloat(first[1]) / tall);
            float left = (Float.parseFloat(first[0]) - wide * scale) / 2.0f, top = (Float.parseFloat(first[1]) - tall * scale) / 2.0f;
            var layers = new ArrayList<Layer>();
            for (int line = 1; line < lines.length; line++) layers.add(layer(lines[line], scale, left, top));
            try (var from = NativeImage.read(drawn)) {
                return new Made(sheet(from, layers, scale, left, top), layers, Float.parseFloat(first[2]), scale, left, top);
            }
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }

    private static Layer layer(String line, float scale, float left, float top) {
        String[] parts = line.split(" ", 8);
        var layer = new Layer();
        layer.when = parts[0].charAt(0);
        layer.soft = parts[0].length() > 1;
        layer.x = Float.parseFloat(parts[1]);
        layer.y = Float.parseFloat(parts[2]);
        layer.wide = Float.parseFloat(parts[3]);
        layer.tall = Float.parseFloat(parts[4]);
        layer.fromU = Integer.parseInt(parts[5]);
        layer.fromV = Integer.parseInt(parts[6]);
        layer.left = (int) Math.floor((layer.x - left) / scale + 1.0e-3);
        layer.top = (int) Math.floor((layer.y - top) / scale + 1.0e-3);
        layer.across = (int) Math.ceil((layer.x + layer.wide - left) / scale - 1.0e-3) - layer.left;
        layer.down = (int) Math.ceil((layer.y + layer.tall - top) / scale - 1.0e-3) - layer.top;
        if (parts.length < 8) return layer;
        for (String told : parts[7].split(", ")) {
            String[] words = told.split(" ");
            boolean snaps = words[words.length - 1].equals("snap");
            float[] by = new float[words.length - (snaps ? 2 : 1)];
            for (int each = 0; each < by.length; each++) by[each] = Float.parseFloat(words[each + 1]);
            layer.motions.add(new Motion(Way.valueOf(words[0].toUpperCase(java.util.Locale.ROOT)), by, snaps));
        }
        return layer;
    }

    // every layer at the size it is shown at, side by side with a pixel between them
    private static NativeImage sheet(NativeImage from, List<Layer> layers, float scale, float left, float top) {
        var ordered = new ArrayList<>(layers);
        ordered.sort(Comparator.comparingInt(layer -> -layer.down));
        int wide = 1024, u = 0, v = 0, row = 0;
        for (var layer : layers) wide = Math.max(wide, layer.across + 1);
        for (var layer : ordered) {
            if (u + layer.across + 1 > wide) {
                u = 0;
                v += row;
                row = 0;
            }
            layer.u = u;
            layer.v = v;
            u += layer.across + 1;
            row = Math.max(row, layer.down + 1);
        }
        var sheet = new NativeImage(NativeImage.Format.RGBA, wide, v + row, true);
        int[] pixels = from.getPixels();
        for (var layer : layers) {
            for (int y = 0; y < layer.down; y++) {
                float y0 = (layer.top + y) * scale + top - layer.y;
                for (int x = 0; x < layer.across; x++) {
                    float x0 = (layer.left + x) * scale + left - layer.x;
                    int color = layer.soft ? between(pixels, from.getWidth(), layer, x0 + scale / 2.0f, y0 + scale / 2.0f) : mean(pixels, from.getWidth(), layer, x0, y0, scale);
                    if (color != 0) sheet.setPixel(layer.u + x, layer.v + y, color);
                }
            }
        }
        return sheet;
    }

    // the mean of what a pixel of the screen covers
    private static int mean(int[] pixels, int across, Layer layer, float x0, float y0, float scale) {
        float x1 = x0 + scale, y1 = y0 + scale, red = 0.0f, green = 0.0f, blue = 0.0f, all = 0.0f;
        for (int v = Math.max(0, (int) Math.floor(y0)); v < Math.min(layer.tall, y1); v++) {
            float high = Math.min(y1, v + 1) - Math.max(y0, v);
            for (int u = Math.max(0, (int) Math.floor(x0)); u < Math.min(layer.wide, x1); u++) {
                int pixel = pixels[(layer.fromV + v) * across + layer.fromU + u];
                float share = high * (Math.min(x1, u + 1) - Math.max(x0, u)) * (pixel >>> 24);
                red += (pixel >> 16 & 255) * share;
                green += (pixel >> 8 & 255) * share;
                blue += (pixel & 255) * share;
                all += share;
            }
        }
        return packed(red, green, blue, all, all / (scale * scale));
    }

    // a point of a soft layer, drawn out from a quarter of its size
    private static int between(int[] pixels, int across, Layer layer, float x, float y) {
        int wide = (int) Math.ceil(layer.wide / 4.0f), tall = (int) Math.ceil(layer.tall / 4.0f);
        float u = x / 4.0f - 0.5f, v = y / 4.0f - 0.5f, red = 0.0f, green = 0.0f, blue = 0.0f, all = 0.0f;
        int left = (int) Math.floor(u), top = (int) Math.floor(v);
        for (int corner = 0; corner < 4; corner++) {
            int i = corner & 1, j = corner >> 1;
            float share = (i == 0 ? left + 1 - u : u - left) * (j == 0 ? top + 1 - v : v - top);
            int pixel = pixels[(layer.fromV + Math.max(0, Math.min(tall - 1, top + j))) * across + layer.fromU + Math.max(0, Math.min(wide - 1, left + i))];
            share *= pixel >>> 24;
            red += (pixel >> 16 & 255) * share;
            green += (pixel >> 8 & 255) * share;
            blue += (pixel & 255) * share;
            all += share;
        }
        return packed(red, green, blue, all, all);
    }

    private static int packed(float red, float green, float blue, float all, float alpha) {
        return all <= 0.0f ? 0 : Math.min(255, Math.round(alpha)) << 24 | Math.round(red / all) << 16 | Math.round(green / all) << 8 | Math.round(blue / all);
    }
}
