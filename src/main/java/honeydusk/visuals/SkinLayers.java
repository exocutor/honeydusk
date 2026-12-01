package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.HoneyduskOptions;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

public final class SkinLayers {
    public static final class Figure extends PlayerModel {
        Figure(ModelPart root, boolean slim) { super(root, slim); }
    }

    // a skin is sixty-four pixels square
    private static final int SIDE = 64;
    // how far the outer layer stands off the head, and off the body and limbs, in pixels of the skin
    private static final float HAT = 0.75f, CLOTH = 0.4f;
    // a pixel fainter than this is not painted
    private static final int FAINT = 26;
    // the parts of a player's model, each with the outer part it carries
    private static final String[][] PARTS = {{"head", "hat"}, {"body", "jacket"}, {"right_arm", "right_sleeve"}, {"left_arm", "left_sleeve"},
            {"right_leg", "right_pants"}, {"left_leg", "left_pants"}};

    private static final Map<Identifier, Optional<Figure>> FIGURES = new HashMap<>();

    private SkinLayers() {}

    public static boolean on() { return HoneyduskOptions.skinLayers(); }

    public static void forget() { FIGURES.clear(); }

    public static Figure figure(AvatarRenderState state) {
        if (!on() || state.skin == null) return null;
        Identifier skin = state.skin.body().texturePath();
        var known = FIGURES.get(skin);
        if (known != null) return known.orElse(null);
        Optional<Figure> made;
        try {
            int[] pixels = pixels(skin);
            // a skin still on its way is asked for again
            if (pixels == null) return null;
            made = Optional.ofNullable(build(pixels, state.skin.model() == PlayerModelType.SLIM));
        } catch (RuntimeException | java.io.IOException failed) {
            honeydusk.Honeydusk.LOG.warn("The skin {} keeps its flat outer layer: {}", skin, failed.toString());
            made = Optional.empty();
        }
        FIGURES.put(skin, made);
        return made.orElse(null);
    }

    private static int[] pixels(Identifier skin) throws java.io.IOException {
        var game = Minecraft.getInstance();
        NativeImage image, read = null;
        if (game.getTextureManager().getTexture(skin) instanceof DynamicTexture loaded) {
            image = loaded.getPixels();
            if (image == null) return null;
        } else {
            var resource = game.getResourceManager().getResource(skin);
            if (resource.isEmpty()) return null;
            try (var input = resource.get().open()) {
                image = read = NativeImage.read(input);
            }
        }
        try {
            if (image.getWidth() != SIDE || image.getHeight() != SIDE) return new int[0];
            int[] pixels = new int[SIDE * SIDE];
            for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) pixels[x + y * SIDE] = image.getPixel(x, y);
            return pixels;
        } finally {
            if (read != null) read.close();
        }
    }

    private static Figure build(int[] pixels, boolean slim) {
        if (pixels.length == 0) return null;
        var plain = Minecraft.getInstance().getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER);
        int arm = slim ? 3 : 4;
        Map<String, List<ModelPart.Cube>> shells = new HashMap<>();
        shells.put("hat", shell(pixels, 32, 0, -4, -8, -4, 8, 8, 8, HAT));
        shells.put("jacket", shell(pixels, 16, 32, -4, 0, -2, 8, 12, 4, CLOTH));
        shells.put("right_sleeve", shell(pixels, 40, 32, slim ? -2 : -3, -2, -2, arm, 12, 4, CLOTH));
        shells.put("left_sleeve", shell(pixels, 48, 48, -1, -2, -2, arm, 12, 4, CLOTH));
        shells.put("right_pants", shell(pixels, 0, 32, -2, 0, -2, 4, 12, 4, CLOTH));
        shells.put("left_pants", shell(pixels, 0, 48, -2, 0, -2, 4, 12, 4, CLOTH));
        int blocks = 0;
        for (var shell : shells.values()) blocks += shell.size();
        if (blocks == 0) return null;
        Map<String, ModelPart> parts = new HashMap<>();
        for (String[] names : PARTS) {
            var part = plain.getChild(names[0]);
            var outer = like(part.getChild(names[1]), shells.get(names[1]), Map.of());
            parts.put(names[0], like(part, List.of(), Map.of(names[1], outer)));
        }
        return new Figure(like(plain, List.of(), parts), slim);
    }

    private static ModelPart like(ModelPart part, List<ModelPart.Cube> blocks, Map<String, ModelPart> children) {
        var made = new ModelPart(blocks, children);
        made.setInitialPose(part.getInitialPose());
        made.resetPose();
        return made;
    }

    private static List<ModelPart.Cube> shell(int[] pixels, int u, int v, float x, float y, float z, int wide, int tall, int deep, float out) {
        var blocks = new ArrayList<ModelPart.Cube>();
        float[] low = {x, y, z};
        int[] size = {wide, tall, deep};
        for (Direction side : Direction.values()) {
            int left, top, across, down;
            Direction right, below;
            switch (side) {
                case NORTH -> { left = u + deep; top = v + deep; across = wide; down = tall; right = Direction.EAST; below = Direction.UP; }
                case SOUTH -> { left = u + deep + wide + deep; top = v + deep; across = wide; down = tall; right = Direction.WEST; below = Direction.UP; }
                case WEST -> { left = u; top = v + deep; across = deep; down = tall; right = Direction.NORTH; below = Direction.UP; }
                case EAST -> { left = u + deep + wide; top = v + deep; across = deep; down = tall; right = Direction.SOUTH; below = Direction.UP; }
                case DOWN -> { left = u + deep; top = v; across = wide; down = deep; right = Direction.EAST; below = Direction.NORTH; }
                default -> { left = u + deep + wide; top = v; across = wide; down = deep; right = Direction.EAST; below = Direction.NORTH; }
            }
            for (int row = 0; row < down; row++) {
                for (int column = 0; column < across; column++) {
                    if (bare(pixels, left + column, top + row)) continue;
                    float[] from = new float[3], to = new float[3];
                    span(from, to, right, column, across, low, size, out);
                    span(from, to, below, row, down, low, size, out);
                    int axis = side.getAxis().ordinal();
                    boolean far = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                    from[axis] = far ? low[axis] + size[axis] : low[axis] - out;
                    to[axis] = from[axis] + out;
                    int px = left + column, py = top + row;
                    face(blocks, side, px, py, from, to);
                    if (column == across - 1 || bare(pixels, px + 1, py)) face(blocks, right, px, py, from, to);
                    if (column == 0 || bare(pixels, px - 1, py)) face(blocks, right.getOpposite(), px, py, from, to);
                    if (row == down - 1 || bare(pixels, px, py + 1)) face(blocks, below, px, py, from, to);
                    if (row == 0 || bare(pixels, px, py - 1)) face(blocks, below.getOpposite(), px, py, from, to);
                }
            }
        }
        return blocks;
    }

    private static boolean bare(int[] pixels, int x, int y) { return (pixels[x + y * SIDE] >>> 24) < FAINT; }

    private static void span(float[] from, float[] to, Direction way, int index, int count, float[] low, int[] size, float out) {
        int axis = way.getAxis().ordinal();
        int along = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? index : count - 1 - index;
        float step = (size[axis] + 2.0f * out) / size[axis];
        from[axis] = low[axis] - out + along * step;
        to[axis] = from[axis] + step;
    }

    private static void face(List<ModelPart.Cube> blocks, Direction face, int px, int py, float[] from, float[] to) {
        int across = switch (face) { case WEST -> 0; case DOWN, NORTH -> 1; case UP, EAST -> 2; default -> 3; };
        int down = face.getAxis() == Direction.Axis.Y ? 0 : 1;
        blocks.add(new ModelPart.Cube(px - across, py - down,
                (from[0] + to[0]) * 0.5f - 0.5f, (from[1] + to[1]) * 0.5f - 0.5f, (from[2] + to[2]) * 0.5f - 0.5f, 1.0f, 1.0f, 1.0f,
                (to[0] - from[0]) * 0.5f - 0.5f, (to[1] - from[1]) * 0.5f - 0.5f, (to[2] - from[2]) * 0.5f - 0.5f, false, SIDE, SIDE, EnumSet.of(face)));
    }
}
