package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.Honeydusk;
import honeydusk.IrisPacks;
import honeydusk.render.Draw;
import honeydusk.render.Picture;
import honeydusk.render.SpriteVertices;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Random;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.tags.FluidTags;

public final class Decals {
    public static final int RING = 0, RAIN_RING = 1, FOAM = 2, PETAL = 3, PUFF = 4, SPECK = 5, SPLASH = 6, STREAK = 7;
    // a leaf or petal falling from a crown, turning and swaying, it lies or floats where it lands
    public static final int FALLING = 8;
    // a mote hanging in the air: dust, an ember, a firefly, a grain of blown sand
    public static final int MOTE = 9;
    // ticks in which a bank dies away, and the part of its life after which it stands at its full strength
    static final int DIES = 8;
    private static final float FULL = 0.131f;
    // the level direction across the view in the last picture
    private static float spreadX = 1.0f, spreadZ;
    public static final int CUBE = 10;
    public static final int HALO = 11;
    // the sheet of water a splash throws up round it, and the column that springs up in its middle
    public static final int CROWN = 12, JET = 13;
    // a stretch of far rain, many streaks on one picture
    public static final int VEIL = 14;
    // fine spray beaten up from the ground by hard rain, and a stretch of water pocked by it
    public static final int SPRAY = 15, PATTER = 16;
    // a flying drop of water, shaded and drawn a pixel to a sixteenth of a block
    public static final int DROP = 17;
    private static final int KINDS = 18;
    // what a mote is besides: one that drifts, one that shines by itself, a firefly, a glint that stays where it is, a sparkle, or one that whirls down into a portal
    private static final int FLIES = 2, GLINTS = 3, SPARKLES = 4, WHIRLS = 5;
    // how many ticks a halo takes to come up or die away
    private static final float HALO_FADE = 14.0f;
    // how far off a halo is seen at all, in blocks
    private static final float HALO_REACH = 30.0f;
    private static final int HALO_SPOKES = 12;
    private static final float[] HALO_RING = {0.0f, 0.3f, 0.62f, 1.0f}, HALO_SHARE = {0.62f, 0.5f, 0.22f, 0.0f};
    private static final int HALO_QUADS = HALO_SPOKES * (HALO_RING.length - 1);
    private static final float[] HALO_COS = new float[HALO_SPOKES + 1], HALO_SIN = new float[HALO_SPOKES + 1];
    static {
        for (int spoke = 0; spoke <= HALO_SPOKES; spoke++) {
            HALO_COS[spoke] = Mth.cos(spoke * Mth.TWO_PI / HALO_SPOKES);
            HALO_SIN[spoke] = Mth.sin(spoke * Mth.TWO_PI / HALO_SPOKES);
        }
    }
    // how many of each kind may live at once
    private static final int[] CAP = {72, 420, 260, 220, 180, 120, 420, 1000, 150, 560, 160, 96, 18, 12, 120, 110, 150, 480};

    public static final int CELL_PETAL = Sheet.PETAL, CELL_PETALS = Sheet.PETALS, CELL_LEAF = Sheet.LEAF, CELL_WHITE = Sheet.WHITE;
    // a soft round glow, a small bright spark, and a downy seed
    public static final int CELL_GLOW = Sheet.GLOW, CELL_SPARK = Sheet.SPARK, CELL_SEED = Sheet.SEED;
    // texture coordinates of a texel inside the solid white cell
    static final float WHITE_U = Sheet.U[Sheet.WHITE] + Sheet.WIDE[Sheet.WHITE] * 0.5f, WHITE_V = Sheet.V[Sheet.WHITE] + Sheet.TALL[Sheet.WHITE] * 0.5f;
    // blocks to a pixel of the land, and pixels of a ring's radius to a block of its width
    private static final float PIXEL = 1.0f / 16.0f, RADIUS = 8.0f;

    // pale blue-white of the ripple rings
    private static final float RING_R = 0.8f, RING_G = 0.9f, RING_B = 0.95f;
    // the tone of rain, a little warm against the blue light under its clouds
    static final float RAIN_R = 1.0f, RAIN_G = 0.99f, RAIN_B = 0.9f;
    private static final float SPECK_GRAVITY = 0.04f;
    // petals and leaves on water live at least this long, shorter-lived ones lie on the ground
    private static final int FLOATING_LIFE = 1000;
    // how far above its surface a flat decal lies, so the two do not flicker
    private static final double LIFT = 0.012;

    private static final int MAX = 4096;
    // the pictures of rings are chosen by their width, these tell the two families apart
    private static final int SMALL = Sheet.RINGS, WIDE = Sheet.WIDE_RINGS;
    private static final int[] kind = new int[MAX], cell = new int[MAX], age = new int[MAX], life = new int[MAX];
    private static final boolean[] live = new boolean[MAX];
    private static final double[] x = new double[MAX], y = new double[MAX], z = new double[MAX];
    private static final double[] prevX = new double[MAX], prevY = new double[MAX], prevZ = new double[MAX];
    private static final float[] vx = new float[MAX], vy = new float[MAX], vz = new float[MAX];
    // where a speck, streak or falling leaf stops: the water or ground below it
    private static final double[] stop = new double[MAX];
    private static final int[] impact = new int[MAX];
    private static final float[] size0 = new float[MAX], size1 = new float[MAX];
    private static final float[] red = new float[MAX], green = new float[MAX], blue = new float[MAX], alpha = new float[MAX];
    private static final float[] level = new float[MAX];
    private static final int[] turn = new int[MAX], light = new int[MAX];
    // whether a decal lies on water, and so rides its waves
    private static final boolean[] afloat = new boolean[MAX];
    // the layer of blocks whose sloping water a flat decal follows, NONE on level water
    private static final int NONE = Integer.MIN_VALUE;
    private static final int[] slope = new int[MAX];
    // which way round a falling leaf is turned and how far it leans over, now and a tick ago
    private static final float[] facing = new float[MAX], facingBefore = new float[MAX], lean = new float[MAX], leanBefore = new float[MAX];
    // how much a decal takes part in the sea's own glow
    private static final float[] glow = new float[MAX];
    private static final int[] count = new int[KINDS];
    // no slot is free below the first of these, none is taken from the second on, so the live ones lie close together
    private static int cursor, reached;
    // how brightly lightning lights the rain, 1 at the stroke
    private static float flare;
    // which of its kind's pictures the next lump, patch or splash takes
    private static int next;
    private static ClientLevel world;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    // the fragment shader of the world sprites, under the name their pipeline asks for
    public static final Identifier SPRITE = Identifier.fromNamespaceAndPath("honeydusk", "core/sprite");

    public static String spriteSource(String particle) {
        return particle.replace("color.a < 0.1", "color.a < 0.004");
    }
    private static final RenderPipeline PIPELINE = Draw.pipeline("pipeline/honeydusk_sprites", "core/particle", SPRITE, DefaultVertexFormat.PARTICLE, true,
            BlendFunction.TRANSLUCENT, true, true, true);
    static final Identifier SHEET = Identifier.fromNamespaceAndPath("honeydusk", "textures/environment/decals.png");
    private static GpuBuffer buffer;
    private static GpuBufferSlice transform;

    private Decals() {}

    // whether this is another world than a tick ago
    public static boolean watch(ClientLevel level) {
        if (level == world) return false;
        world = level;
        clear();
        return true;
    }

    public static void clear() {
        java.util.Arrays.fill(live, false);
        java.util.Arrays.fill(count, 0);
        cursor = reached = 0;
        flare = 0.0f;
        Wake.clear();
        Drifts.clear();
    }

    public static int live() {
        int total = 0;
        for (int each : count) total += each;
        return total;
    }

    // whether any leaf or petal is about that walkers could stir
    static boolean leaves() { return count[FALLING] + count[PETAL] > 0; }

    public static boolean room(int kind) { return count[kind] < CAP[kind]; }

    public static int add(int kindOf, int cellOf, double px, double py, double pz, float from, float to, int lifetime,
                          float r, float g, float b, float a) {
        if (world == null || count[kindOf] >= CAP[kindOf]) return -1;
        return add(kindOf, cellOf, px, py, pz, from, to, lifetime, r, g, b, a, lightAt(px, py, pz),
                (kindOf <= PUFF || kindOf == CUBE || kindOf == CROWN || kindOf == JET) && surfaceAt(px, py, pz));
    }

    // the same where the light and the water below are known already
    static int add(int kindOf, int cellOf, double px, double py, double pz, float from, float to, int lifetime,
                   float r, float g, float b, float a, int lit, boolean floats) {
        if (world == null || count[kindOf] >= CAP[kindOf]) return -1;
        for (int slot = cursor; slot < MAX; slot++) {
            if (live[slot]) continue;
            cursor = slot + 1;
            if (slot >= reached) reached = slot + 1;
            live[slot] = true;
            kind[slot] = kindOf;
            cell[slot] = cellOf;
            x[slot] = prevX[slot] = px;
            y[slot] = prevY[slot] = py;
            z[slot] = prevZ[slot] = pz;
            vx[slot] = vy[slot] = vz[slot] = 0.0f;
            stop[slot] = py;
            impact[slot] = 0;
            age[slot] = 0;
            life[slot] = Math.max(1, lifetime);
            size0[slot] = from;
            size1[slot] = to;
            red[slot] = r;
            green[slot] = g;
            blue[slot] = b;
            alpha[slot] = a;
            level[slot] = 0.0f;
            turn[slot] = (int) ((px * 7.0 + pz * 13.0) * 3.0) & 3;
            light[slot] = lit;
            afloat[slot] = floats;
            slope[slot] = NONE;
            glow[slot] = 0.0f;
            if (kindOf != PETAL && afloat[slot]) glow(slot);
            count[kindOf]++;
            return slot;
        }
        return -1;
    }

    // stirred water takes on the colour and light of the plankton in it
    private static void glow(int slot) {
        float share = glow[slot] = SeaGlow.strength();
        if (share <= 0.0f) return;
        red[slot] += (SeaGlow.RED - red[slot]) * share * 0.85f;
        green[slot] += (SeaGlow.GREEN - green[slot]) * share * 0.85f;
        blue[slot] += (SeaGlow.BLUE - blue[slot]) * share * 0.85f;
        light[slot] = SeaGlow.light(light[slot], share);
    }

    static void lit(int slot, int coords) { light[slot] = coords; }

    // lightning is close: every drop in the air catches it
    static void flare() { flare = 1.0f; }

    // the light a strike throws on what falls, it sinks as the flare goes out
    private static int struck(int light) {
        int most = (int) (flare * 240.0f);
        return Math.max(light & 0xFFFF, most) | Math.max(light >>> 16, most) << 16;
    }

    static int lightAt(double px, double py, double pz) {
        return LightCoordsUtil.getLightCoords(world, POS.set(Mth.floor(px), Mth.floor(py + 0.2), Mth.floor(pz)));
    }

    public static int ring(double px, double py, double pz, float from, float to, int lifetime, float a) {
        return add(RING, WIDE, onGrain(px), py, onGrain(pz), from, to, lifetime, RING_R, RING_G, RING_B, a);
    }

    // a ring no wider than a block or so, it comes apart sooner than the wide ones
    public static int ringlet(double px, double py, double pz, float from, float to, int lifetime, float a) {
        return add(RAIN_RING, SMALL, onGrain(px), py, onGrain(pz), from, to, lifetime, RING_R, RING_G, RING_B, a);
    }

    // the middle of the nearest pixel of the land, so what lies flat shares its grain
    private static double onGrain(double at) { return (Math.floor(at * 16.0) + 0.5) * PIXEL; }

    // a patch of foam two blocks wide at its own size, or a fleck of one block, thinning to a lace and coming apart
    public static int foam(double px, double py, double pz, float scale, int lifetime, float a) { return foam(px, py, pz, scale, lifetime, 1.0f, 1.0f, 1.0f, a); }

    public static int foam(double px, double py, double pz, float scale, int lifetime, float r, float g, float b, float a) {
        next++;
        return add(FOAM, Sheet.FOAM + next % Sheet.FOAMS * Sheet.FOAM_FRAMES, onGrain(px), py, onGrain(pz), scale * 1.8f, scale * 2.1f, lifetime, r, g, b, a);
    }

    public static int fleck(double px, double py, double pz, float scale, int lifetime, float dx, float dz) {
        next++;
        int slot = add(FOAM, Sheet.FLECK + next % Sheet.FLECKS * Sheet.FLECK_FRAMES, px, py, pz, scale * 0.9f, scale * 1.05f, lifetime, 1.0f, 1.0f, 1.0f, 0.95f);
        drift(slot, dx, dz);
        turn(slot, next);
        return slot;
    }

    // a patch of plankton that flares and goes out again
    static int glimmer(double px, double py, double pz, float scale, int lifetime, float a) {
        next++;
        int slot = add(FOAM, Sheet.FLECK + next % Sheet.FLECKS * Sheet.FLECK_FRAMES, onGrain(px), py, onGrain(pz), scale, scale * 1.1f, lifetime, 0.5f, 0.9f, 1.0f, a);
        turn(slot, next);
        return slot;
    }

    // the ring of froth left round the place something fell in, small or large
    static int froth(double px, double py, double pz, int size, int lifetime, float a) {
        float wide = Sheet.FROTH_SIZE[size] * PIXEL;
        int slot = add(FOAM, Sheet.FROTH + size * Sheet.FROTH_FRAMES, onGrain(px), py, onGrain(pz), wide, wide * 1.08f, lifetime, 1.0f, 1.0f, 1.0f, a);
        turn(slot, next++);
        return slot;
    }

    // a wall of water thrown up in a circle, in one of the crown's sizes; its body has the colour told, what shines on it is white
    static int crown(int size, double px, double py, double pz, float radius, float stretch, int lifetime, float r, float g, float b) {
        int slot = add(CROWN, 0, px, py, pz, radius, stretch * Sheet.CROWN_HIGH[size] * PIXEL, lifetime, r, g, b, 1.0f);
        if (slot >= 0) impact[slot] = size;
        return slot;
    }

    static int column(int size, double px, double py, double pz, float scale, int lifetime, float r, float g, float b) {
        int slot = add(JET, Sheet.JET + size * 2 * Sheet.JET_FRAMES, px, py, pz, scale, scale, lifetime, r, g, b, 1.0f);
        if (slot >= 0) impact[slot] = size;
        return slot;
    }

    // a drop in flight, of weight 0 to 2; it leaves a ring on the water, or bursts on the ground when told to
    static int drop(double px, double py, double pz, double ground, float dx, float dy, float dz, int weight, float r, float g, float b, int lit, boolean bursts) {
        int slot = add(DROP, Sheet.DROP + weight * 2, px, py, pz, 0.2f, 0.2f, 70, r, g, b, 0.95f, lit, false);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            stop[slot] = ground;
            impact[slot] = bursts ? SPLASH : 0;
            if (SeaGlow.strength() > 0.0f && surfaceAt(px, ground, pz)) glow(slot);
        }
        return slot;
    }

    // leans a wall of water over, by so many blocks to a block of its height
    static void lean(int slot, float x, float z) { drift(slot, x, z); }

    // the small crown a raindrop throws up where it lands
    static int plip(double px, double py, double pz, float scale, int lifetime, float a, int lit, boolean floats) {
        next++;
        // a quarter of a block wide before the eye, farther off the wider ones among them
        return crownlet(away(px, pz) < 6.0f ? next & 1 : next % Sheet.RAINS, px, py, pz, scale, lifetime, a, lit, floats, RAIN_R, RAIN_G, RAIN_B);
    }

    // the small crown of anything no larger than a drop, in the colour of its water
    static int burst(double px, double py, double pz, float scale, int lifetime, float a, int lit, boolean floats, float r, float g, float b) {
        next++;
        return crownlet(2 + (next & 1), px, py, pz, scale, lifetime, a, lit, floats, r, g, b);
    }

    // its grains are never larger than the land's own
    private static int crownlet(int picture, double px, double py, double pz, float scale, int lifetime, float a, int lit, boolean floats, float r, float g, float b) {
        float size = Math.min(1.0f, scale);
        return add(SPLASH, Sheet.RAIN + picture * Sheet.RAIN_FRAMES, px, py, pz, size, size, lifetime, r, g, b, a, lit, floats);
    }

    // the grains a raindrop throws up from sand, soil or leaves, in a tone of what it fell on. close to the eye they are few
    static int sink(double px, double py, double pz, int tone, float a, int lit) {
        next++;
        return add(SPLASH, Sheet.SOFT + (away(px, pz) < 5.0f ? next & 1 : next % Sheet.SOFTS) * Sheet.SOFT_FRAMES, px, py, pz, 1.0f, 1.0f, 5,
                pale(tone, 16, 0.4f), pale(tone, 8, 0.4f), pale(tone, 0, 0.4f), a, lit, false);
    }

    // how many blocks a place is from the viewer over the ground
    private static float away(double px, double pz) {
        var viewer = Minecraft.getInstance().getCameraEntity();
        return viewer == null ? 64.0f : Mth.sqrt((float) (Mth.square(px - viewer.getX()) + Mth.square(pz - viewer.getZ())));
    }

    // a shade of the ground as water dashed up from it shows it, so much of it white. on bright ground it is darker, as wet sand is
    private static float pale(int tone, int shift, float white) {
        float shade = (tone >> shift & 255) / 255.0f;
        return (tone >> 8 & 255) > 190 ? shade * 0.7f : Mth.lerp(white, shade, 1.0f);
    }

    // a bank of mist close to the ground, four blocks long and one high
    static int haze(double px, double py, double pz, float dx, float dz, int lifetime, float a, int lit) {
        next++;
        int slot = add(SPRAY, Sheet.HAZE + next % Sheet.HAZES, px, py, pz, 1.0f, 1.0f, lifetime, 0.88f, 0.93f, 1.0f, a, lit, false);
        drift(slot, dx, dz);
        return slot;
    }

    static int spray(double px, double py, double pz, float dx, float dz, float scale, int lifetime, float a, int lit) {
        next++;
        int slot = add(SPRAY, Sheet.SPRAY + next % Sheet.SPRAYS, px, py, pz, scale, scale, lifetime, RAIN_R, RAIN_G, RAIN_B, a, lit, false);
        drift(slot, dx, dz);
        return slot;
    }

    static int patter(double px, double py, double pz, int lifetime, float a, int lit) {
        next++;
        int slot = add(PATTER, Sheet.PATTER + next % Sheet.PATTERS * Sheet.PATTER_FRAMES, onGrain(px), py, onGrain(pz), 2.0f, 2.0f, lifetime, RING_R, RING_G, RING_B, a, lit, true);
        turn(slot, 0);
        return slot;
    }

    // a stretch of land two blocks wide under heavy rain, in its own colour
    static int beaten(double px, double py, double pz, int lifetime, int tone, float a, int lit) {
        next++;
        int slot = add(PATTER, Sheet.BEATEN + next % Sheet.PATTERS * Sheet.PATTER_FRAMES, onGrain(px), py, onGrain(pz), 2.0f, 2.0f, lifetime,
                pale(tone, 16, 0.6f), pale(tone, 8, 0.6f), pale(tone, 0, 0.6f), a, lit, false);
        turn(slot, next >> 1);
        return slot;
    }

    static int veil(double px, double py, double pz, float dx, float dy, float dz, float size, int lifetime, float a, int lit) {
        next++;
        int slot = add(VEIL, Sheet.VEIL + next % Sheet.VEILS, px, py, pz, size, size, lifetime, 0.8f, 0.87f, 0.96f, a, lit, false);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
        }
        return slot;
    }

    // a lump of foam heaped on the waterline
    public static int puff(double px, double py, double pz, float size, int lifetime, float dx, float dz) {
        next++;
        int slot = add(PUFF, Sheet.LUMP + next % Sheet.LUMPS * Sheet.LUMP_FRAMES, px, py, pz, size, size, lifetime, 1.0f, 1.0f, 1.0f, 1.0f);
        drift(slot, dx, dz);
        return slot;
    }

    public static int mote(double px, double py, double pz, float dx, float dy, float dz, float size, int lifetime,
                           float r, float g, float b, float a, boolean glows, float flicker) {
        return mote(CELL_WHITE, px, py, pz, dx, dy, dz, size, lifetime, r, g, b, a, glows, flicker);
    }

    public static int mote(int picture, double px, double py, double pz, float dx, float dy, float dz, float size, int lifetime,
                           float r, float g, float b, float a, boolean glows, float flicker) {
        int slot = add(MOTE, picture, px, py, pz, size, size, lifetime, r, g, b, a);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            impact[slot] = glows ? 1 : 0;
            level[slot] = flicker;
            if (glows) light[slot] = LightCoordsUtil.FULL_BRIGHT;
        }
        return slot;
    }

    // a star that opens on a gem and breaks up, after so many ticks
    static void glint(double px, double py, double pz, int after, int lifetime, float r, float g, float b) {
        int star = add(MOTE, Sheet.GLINT, px, py, pz, 9.0f * PIXEL, 9.0f * PIXEL, lifetime, r, g, b, 1.0f);
        if (star < 0) return;
        light[star] = LightCoordsUtil.FULL_BRIGHT;
        impact[star] = GLINTS;
        age[star] = -after;
        int heart = add(MOTE, Sheet.GLINT_HEART, px, py, pz, 9.0f * PIXEL, 9.0f * PIXEL, lifetime, 1.0f, 1.0f, 1.0f, 1.0f);
        if (heart < 0) return;
        light[heart] = LightCoordsUtil.FULL_BRIGHT;
        impact[heart] = GLINTS;
        age[heart] = -after;
    }

    // a mote of pixels that twinkles by itself, or with no flicker told lights up as the waves pass over it
    static int sparkle(double px, double py, double pz, float dx, float dy, float dz, float scale, int lifetime, float r, float g, float b, float a, float flicker) {
        int slot = mote(Sheet.SPARKLE, px, py, pz, dx, dy, dz, 5.0f * PIXEL * scale, lifetime, r, g, b, a, true, flicker);
        if (slot >= 0) {
            impact[slot] = SPARKLES;
            lean[slot] = leanBefore[slot] = crest(slot);
        }
        return slot;
    }

    // light runs through such motes in crests some twelve blocks apart, each mote a little out of step with its neighbours
    private static float crest(int slot) {
        double at = world.getGameTime() % 72000L * (573.0 / 72000.0) - x[slot] * 0.066 - z[slot] * 0.05 - y[slot] * 0.03 + (slot & 7) * 0.03;
        float wave = 0.5f + 0.5f * Mth.sin((float) (at - Math.floor(at)) * Mth.TWO_PI);
        return wave * wave * wave;
    }

    // a mote drawn down into the middle of a portal, round and round and ever faster. The portal stands along x or along z
    static void whirl(double px, double py, double pz, boolean alongX, float across, float up, float before, float scale, int lifetime, float r, float g, float b) {
        int slot = sparkle(px + (alongX ? across : before), py + up, pz + (alongX ? before : across), 0.0f, 0.0f, 0.0f, scale, lifetime, r, g, b, 1.0f, 0.0f);
        if (slot < 0) return;
        impact[slot] = WHIRLS;
        facing[slot] = across;
        lean[slot] = up;
        vx[slot] = before;
        turn[slot] = alongX ? 1 : 0;
    }

    private static void whirl(int slot) {
        float span = age[slot] / (float) life[slot], earlier = (age[slot] - 1) / (float) life[slot];
        float shrink = (1.0f - span * span) / (1.0f - earlier * earlier), angle = 0.035f + 0.24f * span * span, cos = Mth.cos(angle) * shrink, sin = Mth.sin(angle) * shrink;
        float across = facing[slot] * cos - lean[slot] * sin, up = facing[slot] * sin + lean[slot] * cos, before = vx[slot] * shrink;
        if (turn[slot] == 1) {
            x[slot] += across - facing[slot];
            z[slot] += before - vx[slot];
        } else {
            z[slot] += across - facing[slot];
            x[slot] += before - vx[slot];
        }
        y[slot] += up - lean[slot];
        facing[slot] = across;
        lean[slot] = up;
        vx[slot] = before;
    }

    // a firefly over ground that high
    static int firefly(double px, double py, double pz, double ground, int lifetime) {
        int slot = add(MOTE, Sheet.FIREFLY, px, py, pz, 9.0f * PIXEL, 9.0f * PIXEL, lifetime, 0.84f, 1.0f, 0.36f, 1.0f);
        if (slot >= 0) {
            impact[slot] = FLIES;
            stop[slot] = ground;
            facing[slot] = slot * 2.4f % Mth.TWO_PI;
        }
        return slot;
    }

    // how brightly it shines: a quick flash that dies away, then the dark. Neighbours flash one after another, so waves of light run over the swamp
    private static float flash(int slot, float partial) {
        double at = (world.getGameTime() % 72000L + (double) partial) / 64.0 - x[slot] * 0.021 - z[slot] * 0.013 + (slot & 7) * 0.018;
        float now = (float) (at - Math.floor(at));
        float first = Math.min(1.0f, now * 16.0f) * Math.clamp(1.0f - (now - 0.09f) * 4.5f, 0.0f, 1.0f);
        float second = (slot & 3) == 0 ? Math.clamp((now - 0.36f) * 16.0f, 0.0f, 1.0f) * Math.clamp(1.0f - (now - 0.43f) * 6.0f, 0.0f, 1.0f) * 0.7f : 0.0f;
        return Math.max(first * first, second);
    }

    // it roams in loops, swings upwards while it shines, keeps off walls and flees from who comes near
    private static void fly(int slot, Entity viewer) {
        float shines = flash(slot, 0.0f), time = age[slot] * 0.045f + slot;
        facing[slot] += 0.09f * Mth.sin(time) + 0.07f * Mth.sin(time * 2.7f + 1.0f);
        float speed = 0.052f - 0.022f * shines;
        double height = y[slot] - stop[slot];
        float rise = 0.03f * shines - 0.007f + 0.012f * Mth.sin(time * 1.9f) + (height < 0.5 ? 0.02f : height > 3.2 ? -0.02f : 0.0f);
        vx[slot] += (Mth.cos(facing[slot]) * speed - vx[slot]) * 0.14f;
        vy[slot] += (rise - vy[slot]) * 0.14f;
        vz[slot] += (Mth.sin(facing[slot]) * speed - vz[slot]) * 0.14f;
        double dx = x[slot] - viewer.getX(), dy = y[slot] - viewer.getEyeY(), dz = z[slot] - viewer.getZ(), away = dx * dx + dy * dy + dz * dz;
        if (away < 4.0) {
            float flees = 0.02f / (float) Math.max(0.5, Math.sqrt(away));
            vx[slot] += (float) dx * flees;
            vz[slot] += (float) dz * flees;
        }
        double toX = x[slot] + vx[slot], toY = y[slot] + vy[slot], toZ = z[slot] + vz[slot];
        int bx = Mth.floor(toX), by = Mth.floor(toY), bz = Mth.floor(toZ);
        if (bx != Mth.floor(x[slot]) || by != Mth.floor(y[slot]) || bz != Mth.floor(z[slot])) {
            if (!open(bx, by, bz)) {
                facing[slot] += Mth.PI * 0.8f;
                vx[slot] = vy[slot] = vz[slot] = 0.0f;
                return;
            }
            stop[slot] = world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        }
        x[slot] = toX;
        y[slot] = toY;
        z[slot] = toZ;
        if ((age[slot] & 15) == (slot & 15)) light[slot] = lightAt(toX, toY, toZ);
    }

    public static int bank(double px, double py, double pz, float dx, float dy, float dz, float wide, float tall, int lifetime, float r, float g, float b, float a) {
        int slot = mote(CELL_GLOW, px, py, pz, dx, dy, dz, wide, lifetime, r, g, b, a, false, 0.0f);
        if (slot >= 0) size1[slot] = tall;
        return slot;
    }

    // whether a wall, a house or a cliff stands over this place: leaves do not count, nor does a lone trunk
    static boolean roofed(ClientLevel level, double px, double py, double pz, double over) {
        int bx = Mth.floor(px), bz = Mth.floor(pz);
        double least = py + over;
        return rises(level, bx, bz, least)
                && (rises(level, bx + 2, bz, least) || rises(level, bx - 2, bz, least) || rises(level, bx, bz + 2, least) || rises(level, bx, bz - 2, least));
    }

    private static boolean rises(ClientLevel level, int bx, int bz, double least) { return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) > least; }

    // whether such a thing stands in the way for so many blocks
    static boolean barred(ClientLevel level, double px, double py, double pz, float alongX, float alongZ, float far, double over) {
        for (float on = 0.0f; on < far + 1.0f; on++) {
            float at = Math.min(on, far);
            if (roofed(level, px + alongX * at, py, pz + alongZ * at, over)) return true;
        }
        return false;
    }

    // a veil ends at the wall it runs into, a bank where its picture would cut into one, and round an eye under a roof none hangs in the room
    private static boolean entersHouse(int slot, boolean housed, Entity viewer) {
        float half = size0[slot] * 0.5f;
        if (housed) {
            double dx = x[slot] - viewer.getX(), dz = z[slot] - viewer.getZ(), near = half + 2.0;
            if (dx * dx + dz * dz < near * near) return true;
        }
        float fast = Mth.sqrt(vx[slot] * vx[slot] + vz[slot] * vz[slot]);
        // mist that hardly moves lies round a house
        if (fast < 0.05f) return false;
        boolean low = size1[slot] <= 1.0f;
        float ahead = half / fast + DIES;
        if (low && roofed(world, x[slot] + vx[slot] * ahead, y[slot], z[slot] + vz[slot] * ahead, 1.9)) return true;
        // the picture stands across the view and is thin at both ends, and a bank rolls over what is lower than three blocks from its foot
        double over = low ? 1.9 : 2.9 - size1[slot] * 0.25;
        double toX = x[slot] + vx[slot] * DIES, toZ = z[slot] + vz[slot] * DIES;
        for (int part = -2; part <= 2; part++) {
            float off = part * half * 0.4f;
            if (roofed(world, toX + spreadX * off, y[slot], toZ + spreadZ * off, over)) return true;
        }
        return false;
    }

    private static int landAt(double px, double pz) {
        return world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(px), Mth.floor(pz));
    }

    // fades from the light it has now, within a few ticks
    private static void dieAway(int slot) {
        float span = age[slot] / (float) life[slot], left = Math.min(span, 1.0f - span);
        if (life[slot] - age[slot] <= DIES) return;
        life[slot] = Math.max(DIES + 1, Math.round(DIES / Math.clamp(left, 0.01f, FULL)));
        age[slot] = life[slot] - DIES;
    }

    public static int halo(double px, double py, double pz, float size, float before, float r, float g, float b, float a) {
        int slot = add(HALO, CELL_WHITE, px, py, pz, size, size, Integer.MAX_VALUE, r, g, b, a);
        if (slot >= 0) {
            light[slot] = LightCoordsUtil.FULL_BRIGHT;
            level[slot] = before;
        }
        return slot;
    }

    public static boolean halo(int slot, double px, double py, double pz) {
        return slot >= 0 && live[slot] && kind[slot] == HALO && life[slot] == Integer.MAX_VALUE && x[slot] == px && y[slot] == py && z[slot] == pz;
    }

    // the sides on which a wall, floor or ceiling shuts a halo's lamp in, as bits of #walls
    public static final int WEST = 1, EAST = 2, BELOW = 4, ABOVE = 8, NORTH = 16, SOUTH = 32;

    public static void walls(int slot, int sides) { impact[slot] = sides; }

    public static void strength(int slot, float a) { alpha[slot] = a; }

    public static void release(int slot) {
        if (slot >= 0 && live[slot] && kind[slot] == HALO && life[slot] == Integer.MAX_VALUE) life[slot] = age[slot] + (int) HALO_FADE;
    }

    public static int speck(double px, double py, double pz, double surface, float dx, float dy, float dz, float size) {
        int slot = add(SPECK, CELL_WHITE, px, py, pz, size, size, 40, 0.8f, 0.9f, 1.0f, 0.92f);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            stop[slot] = surface;
            if (SeaGlow.strength() > 0.0f && surfaceAt(px, surface, pz)) glow(slot);
        }
        return slot;
    }

    public static int bubble(double px, double surface, double pz, float size, int lifetime, float r, float g, float b) {
        int slot = add(CUBE, CELL_WHITE, px, surface, pz, 0.0f, size, lifetime, r, g, b, 1.0f);
        if (slot >= 0) {
            stop[slot] = surface;
            level[slot] = ((slot * 37 & 63) / 63.0f - 0.5f) * 0.12f;
            light[slot] = LightCoordsUtil.FULL_BRIGHT;
        }
        return slot;
    }

    public static int marshBubble(double px, double surface, double pz, float size, int lifetime, float r, float g, float b) {
        int slot = add(CUBE, CELL_WHITE, px, surface, pz, 0.0f, size, lifetime, r, g, b, 1.0f);
        if (slot >= 0) {
            stop[slot] = surface;
            impact[slot] = 2;
            level[slot] = ((slot * 37 & 63) / 63.0f - 0.5f) * 0.05f;
        }
        return slot;
    }

    // a bubble of lava throws its skin about, a large one of the marsh a few low drops
    private static void burst(int bubble) {
        boolean marsh = impact[bubble] == 2;
        int pieces = marsh ? 3 + (bubble & 1) : 5 + (bubble & 3);
        float force = marsh ? 0.6f : 1.0f;
        for (int piece = 0; piece < pieces; piece++) {
            float angle = (piece + (bubble * 13 & 15) / 16.0f) / pieces * Mth.TWO_PI;
            float out = (0.03f + ((bubble * 7 + piece * 5) & 7) * 0.006f) * force;
            int slot = add(CUBE, CELL_WHITE, x[bubble], y[bubble], z[bubble], 0.0f, (0.07f + ((bubble + piece * 3) & 7) * 0.012f) * force, 30,
                    red[bubble], green[bubble], blue[bubble], 1.0f);
            if (slot < 0) return;
            vx[slot] = Mth.cos(angle) * out;
            vy[slot] = (0.16f + ((bubble * 3 + piece * 11) & 7) * 0.02f) * (marsh ? 0.8f : 1.0f);
            vz[slot] = Mth.sin(angle) * out;
            stop[slot] = stop[bubble];
            impact[slot] = 1;
            level[slot] = ((slot * 29 & 31) / 31.0f - 0.5f) * 0.6f;
            light[slot] = light[bubble];
        }
    }

    // a falling drop, near or farther off. tone is the colour of the ground it is on its way to
    static int streak(boolean near, double px, double py, double pz, float dx, float dy, float dz, double ground, int leaves, int tone, float length, float wide, float a, int lit) {
        next++;
        int slot = add(STREAK, Sheet.STREAK + (near ? 0 : Sheet.STREAKS) + next % Sheet.STREAKS, px, py, pz, length, wide, 80, near ? 1.0f : 0.84f, near ? 1.0f : 0.9f, near ? 0.97f : 0.95f, a, lit, false);
        if (slot >= 0) {
            vx[slot] = dx;
            vy[slot] = dy;
            vz[slot] = dz;
            stop[slot] = ground;
            impact[slot] = leaves;
            turn[slot] = tone;
        }
        return slot;
    }

    private static int cube(float px, float py, float pz, float half, float angle, float r, float g, float b, int lit) {
        float cos = Mth.cos(angle) * half, sin = Mth.sin(angle) * half;
        float[] cornerX = {cos, -sin, -cos, sin}, cornerZ = {sin, cos, -sin, -cos};
        // as many pixels of the skin as the side is long
        float pixels = Math.clamp((float) Math.ceil(half * 28.0f), 1.0f, 16.0f);
        float u0 = Sheet.U[Sheet.SKIN], v0 = Sheet.V[Sheet.SKIN], u1 = u0 + pixels / Sheet.ACROSS, v1 = v0 + pixels / Sheet.DOWN;
        for (int side = 0; side < 4; side++) {
            int next = side + 1 & 3;
            int shade = shaded(r, g, b, lit == LightCoordsUtil.FULL_BRIGHT ? ((side & 1) == 0 ? 0.96f : 0.86f) : (side & 1) == 0 ? 0.8f : 0.66f);
            sprites.put(px + cornerX[side], py - half, pz + cornerZ[side], u0, v1, shade, lit);
            sprites.put(px + cornerX[side], py + half, pz + cornerZ[side], u0, v0, shade, lit);
            sprites.put(px + cornerX[next], py + half, pz + cornerZ[next], u1, v0, shade, lit);
            sprites.put(px + cornerX[next], py - half, pz + cornerZ[next], u1, v1, shade, lit);
        }
        for (int end = 0; end < 2; end++) {
            float height = end == 0 ? half : -half;
            // the top catches the lava's own light: lifted towards yellow
            int shade = end == 0 ? shaded(Math.min(1.0f, r * 1.08f), Math.min(1.0f, g * 1.35f), Math.min(1.0f, b * 1.6f + 0.06f), 1.0f) : shaded(r, g, b, 0.5f);
            for (int corner = 0; corner < 4; corner++) {
                int at = end == 0 ? corner : 3 - corner;
                sprites.put(px + cornerX[at], py + height, pz + cornerZ[at], at == 0 || at == 3 ? u0 : u1, at < 2 ? v0 : v1, shade, lit);
            }
        }
        return 6;
    }

    private static int shaded(float r, float g, float b, float shade) {
        return 0xFF000000 | Math.clamp(Math.round(r * shade * 255.0f), 0, 255) << 16 | Math.clamp(Math.round(g * shade * 255.0f), 0, 255) << 8
                | Math.clamp(Math.round(b * shade * 255.0f), 0, 255);
    }

    private static boolean open(int bx, int by, int bz) {
        var state = world.getBlockState(POS.set(bx, by, bz));
        return state.getFluidState().isEmpty() && state.getCollisionShape(world, POS).isEmpty();
    }

    private static boolean water(int bx, int by, int bz) {
        return world.getFluidState(POS.set(bx, by, bz)).is(FluidTags.WATER);
    }

    public static double surface(int bx, int by, int bz) {
        if (world == null) return Double.NaN;
        for (int at = by - 1; at <= by + 2; at++) {
            if (water(bx, at, bz) && !water(bx, at + 1, bz)) return at + world.getFluidState(POS.set(bx, at, bz)).getHeight(world, POS);
        }
        return Double.NaN;
    }

    public static boolean surfaceAt(double px, double py, double pz) {
        int bx = Mth.floor(px), by = Mth.floor(py - 0.05), bz = Mth.floor(pz);
        return world != null && water(bx, by, bz) && !water(bx, by + 1, bz);
    }

    public static int falling(double px, double py, double pz, int cellOf, float r, float g, float b) {
        if (world == null || !room(FALLING)) return -1;
        int bx = Mth.floor(px), bz = Mth.floor(pz), by = Mth.floor(py);
        int below = by - 1;
        while (below > by - 24 && below > world.getMinY() && open(bx, below, bz)) below--;
        var state = world.getBlockState(POS.set(bx, below, bz));
        var fluid = state.getFluidState();
        if (open(bx, below, bz) || fluid.is(FluidTags.LAVA)) return -1;
        double ground = below + 1;
        int lands = 0;
        if (fluid.is(FluidTags.WATER)) {
            ground = surface(bx, below, bz);
            if (Double.isNaN(ground)) return -1;
            lands = PETAL;
        } else {
            var shape = state.getCollisionShape(world, POS.set(bx, below, bz));
            if (!shape.isEmpty()) ground = below + shape.max(Direction.Axis.Y);
        }
        int slot = add(FALLING, cellOf, px, py, pz, 1.0f, 1.0f, 600, r, g, b, 1.0f);
        if (slot >= 0) {
            stop[slot] = ground + LIFT;
            impact[slot] = lands;
            // turning speed in radians a tick, either way round
            level[slot] = ((slot & 1) == 0 ? 1.0f : -1.0f) * (0.012f + (slot >> 1 & 7) * 0.004f);
            facing[slot] = facingBefore[slot] = slot * 2.4f % Mth.TWO_PI;
            lean[slot] = leanBefore[slot] = 0.0f;
        }
        return slot;
    }

    // a leaf glides from side to side: it runs down fast through the middle of each swing, rears up and hangs at the ends of it.
    // One in five rolls over and over instead and is carried off sideways
    private static void fall(int slot, float windX, float windZ) {
        facingBefore[slot] = facing[slot];
        leanBefore[slot] = lean[slot];
        float swing = age[slot] * (0.13f + (slot >> 3 & 7) * 0.008f) + slot, gust = Gusts.at(x[slot], z[slot]);
        float over = Math.clamp((float) (y[slot] - stop[slot]) * 1.6f, 0.0f, 1.0f), cos = Mth.cos(facing[slot]), sin = Mth.sin(facing[slot]), run, down;
        if (slot % 5 == 0) {
            float turn = lean[slot] + Math.copySign(0.24f + 0.2f * gust, level[slot]);
            // it comes to lie flat, on whichever side is nearer
            float flat = (float) Math.round(turn / Mth.PI) * Mth.PI;
            lean[slot] = turn + (flat - turn) * (1.0f - over) * 0.7f;
            run = 0.035f * over;
            down = 0.042f;
        } else {
            float middle = Mth.cos(swing);
            lean[slot] = Mth.sin(swing) * 0.95f * over;
            run = middle * 0.075f * over;
            down = 0.016f + 0.05f * middle * middle;
        }
        facing[slot] += level[slot] * over;
        // the air takes it along, and a gust lifts it
        float hold = 0.02f + 0.3f * gust;
        vx[slot] += (windX * hold - vx[slot]) * 0.08f;
        vz[slot] += (windZ * hold - vz[slot]) * 0.08f;
        vy[slot] *= 0.9f;
        x[slot] += vx[slot] + cos * run;
        z[slot] += vz[slot] + sin * run;
        y[slot] += vy[slot] - down + gust * 0.03f * Mth.sqrt(windX * windX + windZ * windZ);
    }

    // how many ticks a leaf takes to show as it comes out of its crown
    private static final int LET_GO = 5;

    // a leaf that lies on the ground goes up again with a push
    static int loft(int slot, float dx, float dy, float dz) {
        int up = falling(x[slot], y[slot] + 0.05, z[slot], cell[slot], red[slot], green[slot], blue[slot]);
        if (up < 0) return -1;
        facing[up] = facingBefore[up] = turn[slot] * Mth.HALF_PI;
        age[up] = LET_GO;
        push(up, dx, dy, dz);
        remove(slot);
        return up;
    }

    static void push(int slot, float dx, float dy, float dz) {
        vx[slot] += dx;
        vy[slot] += dy;
        vz[slot] += dz;
    }

    // turns a leaf in the air towards going this way, by a share of the difference
    static void steer(int slot, float dx, float dz, float lift, float share) {
        vx[slot] += (dx - vx[slot]) * share;
        vz[slot] += (dz - vz[slot]) * share;
        vy[slot] += lift;
    }

    // what whirls may take up: leaves in the air, and those that lie on dry ground
    static boolean loose(int slot) { return live[slot] && (kind[slot] == FALLING || kind[slot] == PETAL && life[slot] < FLOATING_LIFE && !afloat[slot]); }

    static boolean flying(int slot) { return kind[slot] == FALLING; }

    static int most() { return MAX; }

    public static void drift(int slot, float dx, float dz) {
        if (slot >= 0) {
            vx[slot] = dx;
            vz[slot] = dz;
        }
    }

    static void follow(int slot, int layer) {
        if (slot >= 0) slope[slot] = layer;
    }

    public static void turn(int slot, int quarter) {
        if (slot >= 0) turn[slot] = quarter & 3;
    }

    private static void remove(int slot) {
        live[slot] = false;
        count[kind[slot]]--;
        if (slot < cursor) cursor = slot;
    }

    public static void tick(Entity viewer, float rain, float windX, float windZ) {
        if (world == null) return;
        Wake.tick();
        // it flickers as it goes out
        flare = flare < 0.05f ? 0.0f : flare * ((viewer.tickCount & 1) == 0 ? 0.9f : 0.62f);
        while (reached > 0 && !live[reached - 1]) reached--;
        boolean housed = roofed(world, viewer.getX(), viewer.getEyeY(), viewer.getZ(), 0.3);
        for (int slot = 0; slot < reached; slot++) {
            if (!live[slot]) continue;
            prevX[slot] = x[slot];
            prevY[slot] = y[slot];
            prevZ[slot] = z[slot];
            double dx = x[slot] - viewer.getX(), dz = z[slot] - viewer.getZ();
            // what is far from the viewer goes
            if (dx * dx + dz * dz > 1600.0) {
                remove(slot);
                continue;
            }
            int kindOf = kind[slot];
            if (++age[slot] >= life[slot]) {
                if (kindOf == CUBE && impact[slot] == 0) burst(slot);
                if (kindOf == CUBE && impact[slot] == 2 && size1[slot] > 0.2f) burst(slot);
                if (kindOf == CUBE && impact[slot] == 2) ringlet(x[slot], stop[slot] + LIFT, z[slot], size1[slot], size1[slot] + 0.7f, 24, 0.6f);
                remove(slot);
                continue;
            }
            if (kindOf == CUBE) {
                if (impact[slot] != 1) {
                    float grown = age[slot] / (float) life[slot];
                    float radius = size1[slot] * 0.5f * (1.0f - (1.0f - grown) * (1.0f - grown));
                    y[slot] = stop[slot] - radius * (0.5f - grown * 0.9f);
                } else {
                    vy[slot] -= 0.035f;
                    x[slot] += vx[slot];
                    y[slot] += vy[slot];
                    z[slot] += vz[slot];
                    if (vy[slot] < 0.0f && y[slot] < stop[slot]) remove(slot);
                }
                continue;
            }
            if (kindOf == HALO) continue;
            // a strong gust takes up what lies on dry ground
            if (kindOf == PETAL && (age[slot] + slot & 3) == 0 && loose(slot) && room(FALLING) && Gusts.at(x[slot], z[slot]) > 0.8f && world.getRandom().nextInt(16) == 0) {
                loft(slot, windX * 0.12f, 0.07f + world.getRandom().nextFloat() * 0.09f, windZ * 0.12f);
                continue;
            }
            if (kindOf == MOTE) {
                if (impact[slot] == GLINTS) continue;
                if (impact[slot] == FLIES) {
                    fly(slot, viewer);
                    continue;
                }
                if (impact[slot] == WHIRLS) {
                    whirl(slot);
                    continue;
                }
                if (impact[slot] == SPARKLES && level[slot] == 0.0f) {
                    leanBefore[slot] = lean[slot];
                    lean[slot] = crest(slot);
                }
                // carried along, turning aside a little this way and that
                float wander = age[slot] * 0.11f + slot;
                x[slot] += vx[slot] + Mth.sin(wander) * 0.004f;
                y[slot] += vy[slot] + Mth.cos(wander * 0.8f) * 0.002f;
                z[slot] += vz[slot] + Mth.cos(wander * 1.3f) * 0.004f;
                boolean bank = cell[slot] == CELL_GLOW && size1[slot] != size0[slot];
                if (bank && entersHouse(slot, housed, viewer)) dieAway(slot);
                double under = 0.0;
                if (bank) {
                    // it takes its light from above the ground, inside a trunk it keeps the light it had, and it rises over a step before it is there
                    double foot = y[slot] - size1[slot] * 0.25;
                    under = Math.max(0.0, landAt(x[slot], z[slot]) - foot);
                    if (under > 1.9) continue;
                    double soon = landAt(x[slot] + vx[slot] * 8.0, z[slot] + vz[slot] * 8.0) - foot;
                    if (soon <= 1.9) under = Math.max(under, soon);
                }
                if (impact[slot] == 0 && (age[slot] & 15) == (slot & 15)) light[slot] = lightAt(x[slot], y[slot] + under, z[slot]);
                y[slot] += Math.min(0.12, under);
                continue;
            }
            if (kindOf == CROWN || kindOf == JET || kindOf == SPLASH || kindOf == PATTER) continue;
            if (kindOf == VEIL || kindOf == SPRAY) {
                x[slot] += vx[slot];
                y[slot] += vy[slot];
                z[slot] += vz[slot];
                continue;
            }
            if (kindOf == SPECK || kindOf == DROP || kindOf == STREAK) {
                if (kindOf != STREAK) vy[slot] -= SPECK_GRAVITY;
                x[slot] += vx[slot];
                y[slot] += vy[slot];
                z[slot] += vz[slot];
                if (y[slot] > stop[slot] || vy[slot] >= 0.0f) continue;
                // a streak lands once with its head, then runs out into the ground to its tail
                if (kindOf == STREAK && y[slot] - vy[slot] < stop[slot]) {
                    if (y[slot] + size0[slot] < stop[slot]) remove(slot);
                    continue;
                }
                if (kindOf != STREAK) remove(slot);
                land(slot);
                continue;
            }
            if (kindOf == FALLING || kindOf == PETAL) push(slot);
            if (kindOf == FALLING) {
                fall(slot, windX, windZ);
                if (Mth.floor(x[slot]) != Mth.floor(prevX[slot]) || Mth.floor(z[slot]) != Mth.floor(prevZ[slot]) || (age[slot] & 31) == (slot & 31)) {
                    ground(slot);
                    if (!live[slot]) continue;
                }
                if (y[slot] <= stop[slot]) {
                    // lies a few seconds on the ground, or floats on when it came down on water
                    boolean floats = impact[slot] == PETAL && surfaceAt(x[slot], stop[slot], z[slot]);
                    int quarter = Math.round(facing[slot] / Mth.HALF_PI);
                    remove(slot);
                    int lying = add(PETAL, cell[slot], x[slot], stop[slot], z[slot], 1.0f, 1.0f,
                            floats ? 1200 + (slot & 511) * 2 : 360 + (slot & 127), red[slot], green[slot], blue[slot], 1.0f);
                    turn(lying, quarter);
                    // it is there at once, as it was when it fell
                    if (lying >= 0) age[lying] = Math.max(1, life[lying] / 20);
                    if (floats && lying >= 0) ring(x[slot], stop[slot], z[slot], 0.3f, 1.5f, 30, 0.5f);
                    continue;
                }
                if ((age[slot] & 15) == (slot & 15)) light[slot] = lightAt(x[slot], y[slot], z[slot]);
                continue;
            }
            if (vx[slot] != 0.0f || vz[slot] != 0.0f || kindOf == PETAL) {
                if (kindOf == PETAL) {
                    if (life[slot] >= FLOATING_LIFE) {
                        // on water they ease towards a slow drift with the wind
                        vx[slot] += (windX * 0.006f - vx[slot]) * 0.02f;
                        vz[slot] += (windZ * 0.006f - vz[slot]) * 0.02f;
                    } else {
                        vx[slot] = vx[slot] * 0.8f + windX * 0.0015f * ((age[slot] + slot) & 1);
                        vz[slot] = vz[slot] * 0.8f + windZ * 0.0015f * ((age[slot] + slot) & 1);
                    }
                } else {
                    vx[slot] *= 0.92f;
                    vz[slot] *= 0.92f;
                }
                double nextX = x[slot] + vx[slot], nextZ = z[slot] + vz[slot];
                if (kindOf == PETAL && life[slot] >= FLOATING_LIFE && (age[slot] & 7) == 0 && !surfaceAt(nextX, y[slot], nextZ)) {
                    // stopped at the bank
                    vx[slot] = vz[slot] = 0.0f;
                } else {
                    x[slot] = nextX;
                    z[slot] = nextZ;
                    if (kindOf == PETAL && life[slot] < FLOATING_LIFE && (age[slot] & 3) == 0
                            && open(Mth.floor(nextX), Mth.floor(y[slot] - 0.05), Mth.floor(nextZ))) {
                        // pushed off the edge of its block, a lying leaf falls again
                        int again = falling(nextX, y[slot], nextZ, cell[slot], red[slot], green[slot], blue[slot]);
                        if (again >= 0) {
                            vx[again] = vx[slot];
                            vz[again] = vz[slot];
                        }
                        remove(slot);
                        continue;
                    }
                }
            }
            if ((age[slot] & 15) == (slot & 15)) light[slot] = SeaGlow.light(lightAt(x[slot], y[slot], z[slot]), glow[slot]);
        }
    }

    // set on a streak near enough that a drop is seen to jump out where it lands
    static final int JUMPS = 32;
    // what a drop comes down on, where that is known from the start
    private static final int KNOWN = 64, WET = 128;
    // set on a streak that comes down on something soft
    static final int SINKS = 256;

    static void over(int slot, boolean water) {
        if (slot >= 0) impact[slot] |= water ? KNOWN | WET : KNOWN;
    }

    // what a drop leaves where it lands: a ringlet on water, a small burst on the ground
    private static void land(int slot) {
        int kindOf = kind[slot], leaves = impact[slot] & JUMPS - 1, lit = light[slot];
        double over = (stop[slot] - y[slot]) / vy[slot], px = x[slot] + vx[slot] * over, pz = z[slot] + vz[slot] * over, ground = stop[slot];
        if (kindOf == STREAK) {
            if (leaves == 0) return;
            strike(px, ground, pz, leaves == RAIN_RING, (impact[slot] & SINKS) != 0, turn[slot], (impact[slot] & JUMPS) != 0, lit);
            return;
        }
        int weight = kindOf == DROP ? (cell[slot] - Sheet.DROP) / 2 : 0;
        // what it throws up is of its own water, a little paler
        float r = Mth.lerp(0.35f, red[slot], 1.0f), g = Mth.lerp(0.35f, green[slot], 1.0f), b = Mth.lerp(0.35f, blue[slot], 1.0f);
        if ((impact[slot] & KNOWN) != 0 ? (impact[slot] & WET) != 0 : surfaceAt(px, ground, pz)) {
            add(RAIN_RING, WIDE, onGrain(px), ground + LIFT, onGrain(pz), 0.25f, away(px, pz) < 4.5f ? 0.85f : 0.85f + weight * 0.4f, 13 + weight * 5, RING_R, RING_G, RING_B, 0.6f + weight * 0.12f, lit, true);
            if (weight > 0) burst(px, ground, pz, 0.6f + weight * 0.2f, 7, 0.9f, lit, true, r, g, b);
        } else if (leaves == SPLASH) {
            burst(px, ground, pz, 0.6f + weight * 0.2f, 7, 0.9f, lit, false, r, g, b);
        }
    }

    // a raindrop's landing: a puff where it sinks in, a crown on what is hard, a ring too on water, and out of the nearer ones a drop that jumps
    static void strike(double px, double ground, double pz, boolean onWater, boolean sinks, int tone, boolean jumps, int lit) {
        if (sinks) {
            sink(px, ground, pz, tone, 0.9f, lit);
            return;
        }
        // before the eye the hits are faint, and one in three leaves a ring, a small one. the light lies farther off
        float away = away(px, pz);
        boolean close = away < 5.0f;
        plip(px, ground, pz, 1.0f, 7, (onWater ? 0.85f : 0.95f) * Math.min(1.0f, 0.35f + 0.11f * away), lit, onWater);
        if (onWater) {
            if (!close || next % 3 == 0) add(RAIN_RING, SMALL, onGrain(px), ground + LIFT, onGrain(pz), 0.12f, close ? 0.55f + (next >> 2 & 3) * 0.1f : 0.95f + (next & 7) * 0.09f, 15 + (next & 3), RING_R, RING_G, RING_B, 0.95f, lit, true);
        }
        if (jumps) {
            float round = (next * 37 & 63) * Mth.TWO_PI / 64.0f, out = 0.025f + (next & 3) * 0.012f;
            int drop = drop(px, ground + PIXEL, pz, ground, Mth.cos(round) * out, 0.15f + (next & 7) * 0.012f, Mth.sin(round) * out, 0, RAIN_R, RAIN_G, RAIN_B, lit, false);
            over(drop, onWater);
        }
    }

    // looks anew at what lies under a leaf that has drifted, as it may have left the block it fell over
    private static void ground(int slot) {
        int bx = Mth.floor(x[slot]), bz = Mth.floor(z[slot]), by = Mth.floor(y[slot]);
        if (!open(bx, by, bz)) {
            // blown against a wall it slides down it, and shut in by blocks it is gone
            if (y[slot] - stop[slot] > 0.3) {
                x[slot] = prevX[slot];
                z[slot] = prevZ[slot];
                vx[slot] = vz[slot] = 0.0f;
                if (!open(Mth.floor(x[slot]), by, Mth.floor(z[slot]))) remove(slot);
            }
            return;
        }
        int below = by - 1;
        while (below > by - 24 && below > world.getMinY() && open(bx, below, bz)) below--;
        var state = world.getBlockState(POS.set(bx, below, bz));
        boolean wet = state.getFluidState().is(FluidTags.WATER);
        double top = below + 1;
        if (wet) top = surface(bx, below, bz);
        else {
            var shape = state.getCollisionShape(world, POS);
            if (!shape.isEmpty()) top = below + shape.max(Direction.Axis.Y);
        }
        if (Double.isNaN(top) || top + LIFT > y[slot] + 0.5) return;
        stop[slot] = top + LIFT;
        impact[slot] = wet ? PETAL : 0;
    }

    private static void push(int slot) {
        for (int index = 0; index < Walkers.count(); index++) {
            var walker = Walkers.at(index);
            if (index > 0 && !walker.onGround() || walker.isSpectator()) continue;
            double dx = x[slot] - walker.getX(), dz = z[slot] - walker.getZ();
            double distance = dx * dx + dz * dz;
            double reach = Math.max(0.8, walker.getBbWidth() * 1.2);
            double height = y[slot] - walker.getBoundingBox().minY;
            if (distance > reach * reach || height < -0.6 || height > 1.9) continue;
            double stepX = walker.getX() - walker.xo, stepZ = walker.getZ() - walker.zo;
            double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
            if (step < 0.015 || step > 2.0) continue;
            double away = Math.sqrt(distance) + 0.05;
            float shove = (float) Math.min(0.12, step * 0.6);
            vx[slot] += (float) (dx / away) * shove + (float) stepX * 0.35f;
            vz[slot] += (float) (dz / away) * shove + (float) stepZ * 0.35f;
        }
    }

    public static int pick(int kindOf, Random random) {
        if (count[kindOf] == 0) return -1;
        int start = random.nextInt(reached);
        for (int step = 0; step < reached; step++) {
            int slot = (start + step) % reached;
            if (live[slot] && kind[slot] == kindOf) return slot;
        }
        return -1;
    }

    public static double x(int slot) { return x[slot]; }

    public static double y(int slot) { return y[slot]; }

    public static double z(int slot) { return z[slot]; }

    // how many sprites are ready to draw this frame, and the sheet they are cut from
    private static int ready;
    private static SpriteVertices sprites;
    private static boolean unreadable;
    private static GpuTextureView sheet;
    private static boolean registered;

    // the cosine of the widest angle from the middle of the view to its corners, with room for a view widened by speed
    private static float edge(Minecraft game) {
        double wide = Math.toRadians(Math.min(150.0, game.options.fov().get() * 1.5) * 0.5), across = game.getWindow().getWidth() / (double) Math.max(1, game.getWindow().getHeight());
        double corner = Math.tan(wide) * Math.sqrt(1.0 + across * across);
        return (float) (1.0 / Math.sqrt(1.0 + corner * corner));
    }

    public static void prepare() {
        Shards.prepare();
        ready = 0;
        if (honeydusk.budget.Meter.mutes("sprites")) return;
        var game = Minecraft.getInstance();
        if (world == null || game.level != world) return;
        int total = 0;
        for (int each : count) total += each;
        if (total == 0 && !Wake.any() && !Drifts.any() && !Lamps.any()) return;
        Waves.frame(game);
        var camera = game.gameRenderer.mainCamera();
        var eye = camera.position();
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // the camera's axes, for the sprites that turn to face it
        var left = camera.leftVector();
        var up = camera.upVector();
        float rx = -left.x(), ry = -left.y(), rz = -left.z(), ux = up.x(), uy = up.y(), uz = up.z();
        // the way the camera looks, for leaving out what lies behind it or far off to its side
        float aheadX = left.y() * uz - left.z() * uy, aheadY = left.z() * ux - left.x() * uz, aheadZ = left.x() * uy - left.y() * ux;
        // the level direction across the view, for sprites that stand upright
        float flat = Mth.sqrt(rx * rx + rz * rz);
        float fx = flat < 1.0e-4f ? 1.0f : rx / flat, fz = flat < 1.0e-4f ? 0.0f : rz / flat;
        spreadX = fx;
        spreadZ = fz;
        int quads = 0;
        if (sprites == null && !unreadable) {
            sprites = SpriteVertices.of(DefaultVertexFormat.PARTICLE);
            unreadable = sprites == null;
            if (unreadable) Honeydusk.LOG.warn("The sprite vertex layout of this game is not one Honeydusk knows; its sprites are not drawn");
        }
        if (sprites == null) return;
        sprites.begin(room() * 4, IrisPacks.particleBytes(DefaultVertexFormat.PARTICLE.getVertexSize()));
        float edge = edge(game);
        boolean struck = flare > 0.05f;
        for (int slot = 0; slot < reached; slot++) {
            if (!live[slot] || age[slot] < 0) continue;
            if (kind[slot] == STREAK) {
                // most of what a rain is made of, so it goes straight through
                float lived = age[slot] + partial, a = alpha[slot] * Math.min(1.0f, lived * 0.4f) * Math.min(1.0f, (life[slot] - lived) * 0.2f);
                if (a <= 0.004f) continue;
                float px = (float) (prevX[slot] + (x[slot] - prevX[slot]) * partial - eye.x), py = (float) (prevY[slot] + (y[slot] - prevY[slot]) * partial - eye.y),
                        pz = (float) (prevZ[slot] + (z[slot] - prevZ[slot]) * partial - eye.z), far = Mth.sqrt(px * px + py * py + pz * pz);
                if (px * aheadX + py * aheadY + pz * aheadZ < far * edge - size0[slot] - 0.3f) continue;
                if (struck) a = Math.min(1.0f, a * (1.0f + flare));
                int color = (int) (a * 255.0f + 0.5f) << 24 | (int) (red[slot] * 255.0f + 0.5f) << 16 | (int) (green[slot] * 255.0f + 0.5f) << 8 | (int) (blue[slot] * 255.0f + 0.5f);
                if (streak(cell[slot], px, py, pz, vx[slot], vy[slot], vz[slot], (float) (stop[slot] - eye.y), size0[slot], size1[slot], color, struck ? struck(light[slot]) : light[slot], far)) quads++;
                continue;
            }
            float span = Math.min(1.0f, (age[slot] + partial) / life[slot]);
            float size, a, shine = 0.0f;
            float r = red[slot], g = green[slot], b = blue[slot];
            int kindOf = kind[slot];
            switch (kindOf) {
                case RING, RAIN_RING -> {
                    // it runs out fast, slows as it spreads and thins all the way
                    size = size0[slot] + (size1[slot] - size0[slot]) * (1.0f - (1.0f - span) * (1.0f - span));
                    a = alpha[slot] * (1.0f - span * span) * (1.0f - 0.4f * span) * Math.min(1.0f, span * 12.0f + 0.5f);
                }
                case FOAM -> {
                    size = size0[slot] + (size1[slot] - size0[slot]) * span;
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 4.0f) * Math.min(1.0f, span * 14.0f + 0.2f);
                }
                case PETAL -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 6.0f) * Math.min(1.0f, span * 20.0f);
                }
                case PUFF -> {
                    // its pictures swell and fall apart by themselves
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 6.0f);
                }
                case MOTE -> {
                    size = size0[slot];
                    float pulse = level[slot] > 0.0f ? 0.55f + 0.45f * Mth.sin((age[slot] + partial) * level[slot] + slot)
                            : impact[slot] == SPARKLES ? 0.22f + 0.78f * Mth.lerp(partial, leanBefore[slot], lean[slot]) : 1.0f;
                    if (impact[slot] == SPARKLES || impact[slot] == WHIRLS) shine = impact[slot] == WHIRLS ? span * 1.2f : pulse;
                    a = impact[slot] == GLINTS ? alpha[slot] : alpha[slot] * Math.min(1.0f, Mth.sin(span * (float) Math.PI) * 2.5f) * pulse;
                }
                case HALO -> {
                    size = size0[slot];
                    float lived = age[slot] + partial;
                    a = alpha[slot] * Math.min(1.0f, lived / HALO_FADE) * Math.clamp((life[slot] - lived) / HALO_FADE, 0.0f, 1.0f);
                }
                case SPLASH -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 4.0f);
                }
                case SPRAY -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, Math.min(span * 4.0f, (1.0f - span) * 1.8f));
                }
                case PATTER -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, Math.min(span * 8.0f, (1.0f - span) * 5.0f));
                }
                case CUBE -> {
                    size = impact[slot] != 1 ? size1[slot] * (1.0f - (1.0f - span) * (1.0f - span)) : size1[slot];
                    a = 1.0f;
                }
                case CROWN, JET -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, (1.0f - span) * 7.0f);
                }
                case VEIL -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, Math.min(span * 4.0f, (1.0f - span) * 4.0f)) * (1.0f + flare * 0.8f);
                }
                case FALLING -> {
                    size = size0[slot];
                    a = alpha[slot] * Math.min(1.0f, (age[slot] + partial) / LET_GO) * Math.min(1.0f, (life[slot] - age[slot] - partial) * 0.1f);
                }
                default -> {
                    size = size0[slot];
                    a = alpha[slot];
                }
            }
            if (a <= 0.004f || size <= 0.01f) continue;
            float px = (float) (Mth.lerp(partial, prevX[slot], x[slot]) - eye.x);
            float py = (float) (Mth.lerp(partial, prevY[slot], y[slot]) - eye.y);
            float pz = (float) (Mth.lerp(partial, prevZ[slot], z[slot]) - eye.z);
            float half = size * 0.5f;
            boolean rides = afloat[slot];
            double worldX = px + eye.x, worldZ = pz + eye.z;
            float far = Mth.sqrt(px * px + py * py + pz * pz);
            if (px * aheadX + py * aheadY + pz * aheadZ < far * edge - size * 1.5f - (kindOf >= HALO && kindOf <= JET ? 3.0f : 0.5f)) continue;
            // a leaf right before the eye would hide the view
            if (kindOf == FALLING) half *= Math.clamp((far - 0.5f) * 1.3f, 0.0f, 1.0f);
            if (rides && (kindOf == PUFF || kindOf == CUBE || kindOf == CROWN || kindOf == JET || kindOf == SPLASH)) py += Waves.lift(worldX, worldZ, far);
            float lowX = Float.NEGATIVE_INFINITY, lowY = lowX, lowZ = lowX, highX = Float.POSITIVE_INFINITY, highY = highX, highZ = highX;
            if (kindOf == HALO) {
                // where solid blocks shut the lamp in, the halo ends just short of them
                int sides = impact[slot];
                if ((sides & WEST) != 0) lowX = px - 0.48f;
                if ((sides & EAST) != 0) highX = px + 0.48f;
                if ((sides & BELOW) != 0) lowY = py - 0.48f;
                if ((sides & ABOVE) != 0) highY = py + 0.48f;
                if ((sides & NORTH) != 0) lowZ = pz - 0.48f;
                if ((sides & SOUTH) != 0) highZ = pz + 0.48f;
                a *= Math.clamp((HALO_REACH - far) / 8.0f, 0.0f, 1.0f) * Math.clamp((far - 1.5f) / 4.5f, 0.0f, 1.0f);
                if (a <= 0.004f) continue;
                float pull = Math.min(level[slot], far * 0.4f) / Math.max(far, 1.0e-3f);
                px -= px * pull;
                py -= py * pull;
                pz -= pz * pull;
            }
            if (kindOf == RAIN_RING) {
                // fine lines far off would only flicker
                a *= Math.clamp((26.0f - far) / 10.0f, 0.0f, 1.0f);
                // and close to the eye they would cover the water
                if (far < 5.5f) a *= (far + 1.5f) / 7.0f;
                if (a <= 0.004f) continue;
            }
            // a pocked stretch is for the distance
            if (kindOf == PATTER) a *= Math.clamp((far - 5.0f) * 0.6f, 0.0f, 1.0f);
            // a sheet of rain stands square to the view, and close by it would show as broad bars
            if (kindOf == VEIL) a *= Math.clamp((Math.abs(px * fz - pz * fx) - 7.0f) * 0.25f, 0.0f, 1.0f);
            // mist and drops that pass the eye clear round it
            if (kindOf == SPRAY && far < 5.0f) a *= Math.max(0.0f, (far - 1.5f) / 3.5f);
            if (kindOf == DROP && far < 2.3f) a *= Math.max(0.0f, (far - 1.1f) / 1.2f);
            if (a <= 0.004f) continue;
            int picture = cell[slot];
            float drawn = 0.0f;
            if (kindOf == MOTE && impact[slot] == GLINTS) {
                picture += Sheet.frame(Sheet.GLINT_FRAMES, span);
                // it stands before the block it glints on, and looks as large as on it
                float pull = Math.min(0.4f, far * 0.3f) / Math.max(far, 1.0e-3f);
                px -= px * pull;
                py -= py * pull;
                pz -= pz * pull;
                half *= 1.0f - pull;
            } else if (picture == Sheet.SPARKLE) picture += Math.min(Sheet.SPARKLE_FRAMES - 1, (int) (shine * shine * Sheet.SPARKLE_FRAMES));
            else if (picture >= Sheet.FROTH && kindOf == FOAM) picture += Sheet.frame(Sheet.FROTH_FRAMES, (float) Math.sqrt(span));
            else if (picture >= Sheet.LUMP && kindOf == PUFF) picture += Sheet.frame(Sheet.LUMP_FRAMES, span);
            else if (picture >= Sheet.FLECK && kindOf == FOAM) picture += Sheet.frame(Sheet.FLECK_FRAMES, (float) Math.sqrt(span));
            else if (picture >= Sheet.FOAM && kindOf == FOAM) picture += Sheet.frame(Sheet.FOAM_FRAMES, (float) Math.sqrt(span));
            else if (kindOf == SPLASH) picture += Sheet.frame(picture >= Sheet.SOFT ? Sheet.SOFT_FRAMES : Sheet.RAIN_FRAMES, span);
            else if (kindOf == PATTER) picture += Sheet.frame(Sheet.PATTER_FRAMES, span);
            else if (kindOf == DROP) {
                // a fast drop is drawn out along its fall, by up to a pixel
                drawn = Math.clamp((Math.abs(vy[slot]) - 0.1f) * 6.0f, 0.0f, 1.0f);
                if (drawn > 0.5f) picture++;
                drawn -= picture - cell[slot];
            } else if (kindOf == JET) picture += Sheet.frame(Sheet.JET_FRAMES, span);
            else if (kindOf == RING || kindOf == RAIN_RING) {
                // each pixel it spreads has a picture of its own, and between two of them the nearer one is drawn a little smaller or larger
                picture = Sheet.ring(picture == SMALL, Math.round(size * RADIUS));
                half = Sheet.WIDE[picture] * Sheet.ACROSS * PIXEL * 0.5f * size * RADIUS / Sheet.crest(picture);
            }
            float u = Sheet.U[picture], v = Sheet.V[picture], du = Sheet.WIDE[picture], dv = Sheet.TALL[picture];
            int color = Math.clamp(Math.round(a * 255.0f), 0, 255) << 24 | Math.clamp(Math.round(r * 255.0f), 0, 255) << 16
                    | Math.clamp(Math.round(g * 255.0f), 0, 255) << 8 | Math.clamp(Math.round(b * 255.0f), 0, 255);
            int lit = struck && (kindOf == VEIL || kindOf == SPLASH || kindOf == DROP) ? struck(light[slot]) : light[slot];
            if (kindOf == HALO) {
                int hue = color & 0xFFFFFF;
                for (int ring = 0; ring < HALO_RING.length - 1; ring++) {
                    float inner = half * HALO_RING[ring], outer = half * HALO_RING[ring + 1];
                    int within = Math.round(a * HALO_SHARE[ring] * 255.0f) << 24 | hue, without = Math.round(a * HALO_SHARE[ring + 1] * 255.0f) << 24 | hue;
                    for (int spoke = 0; spoke < HALO_SPOKES; spoke++) {
                        float c0 = HALO_COS[spoke], s0 = HALO_SIN[spoke], c1 = HALO_COS[spoke + 1], s1 = HALO_SIN[spoke + 1];
                        for (int at = 0; at < 4; at++) {
                            float across = (at < 2 ? c1 : c0) * (at == 1 || at == 2 ? outer : inner);
                            float along = (at < 2 ? s1 : s0) * (at == 1 || at == 2 ? outer : inner);
                            sprites.put(Math.clamp(px + rx * across + ux * along, lowX, highX), Math.clamp(py + ry * across + uy * along, lowY, highY),
                                    Math.clamp(pz + rz * across + uz * along, lowZ, highZ), WHITE_U, WHITE_V, at == 1 || at == 2 ? without : within, lit);
                        }
                    }
                }
                quads += HALO_QUADS - 1;
            } else if (kindOf == MOTE && impact[slot] == FLIES) {
                float shines = flash(slot, partial);
                // its body shows by day light or by its own, and hides in the dark
                billboard(Sheet.FIREFLY_BODY, px, py + 1.5f * PIXEL, pz, rx, ry, rz, ux, uy, uz, PIXEL * 0.8f, PIXEL * 1.2f, Math.round(a * 255.0f) << 24 | 0xFFFFFF, shines > 0.3f ? LightCoordsUtil.FULL_BRIGHT : lit);
                if (shines > 0.02f) {
                    int light = Math.round(a * shines * 255.0f) << 24;
                    billboard(Sheet.FIREFLY, px, py, pz, rx, ry, rz, ux, uy, uz, half, half, light | color & 0xFFFFFF, LightCoordsUtil.FULL_BRIGHT);
                    billboard(Sheet.GLINT_HEART, px, py, pz, rx, ry, rz, ux, uy, uz, half, half, light | 0xFFFFD8, LightCoordsUtil.FULL_BRIGHT);
                    quads += 2;
                }
            } else if (kindOf == DROP) {
                float side = du * Sheet.ACROSS * PIXEL * 0.5f, tall = (dv * Sheet.DOWN + drawn) * PIXEL * 0.5f;
                corner(px, py, pz, rx, ry, rz, ux, uy, uz, -side, -tall, u, v + dv, color, lit);
                corner(px, py, pz, rx, ry, rz, ux, uy, uz, -side, tall, u, v, color, lit);
                corner(px, py, pz, rx, ry, rz, ux, uy, uz, side, tall, u + du, v, color, lit);
                corner(px, py, pz, rx, ry, rz, ux, uy, uz, side, -tall, u + du, v + dv, color, lit);
            } else if (kindOf == PUFF || kindOf == SPECK || kindOf == MOTE) {
                // turned to the camera, sitting on the water with its lower part sunk in
                float cy = kindOf == PUFF ? py + half * 0.8f : py;
                // a mote is as tall as it is wide, but for a bank of mist, which lies low
                float tall = kindOf == MOTE && impact[slot] != GLINTS ? size1[slot] * 0.5f : half;
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, -half, -tall, u + du, v + dv, color, lit);
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, -half, tall, u + du, v, color, lit);
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, half, tall, u, v, color, lit);
                corner(px, cy, pz, rx, ry, rz, ux, uy, uz, half, -tall, u, v + dv, color, lit);
            } else if (kindOf == FALLING) {
                leaf(slot, partial, px, py, pz, (float) (stop[slot] - eye.y), half, u, v, du, dv, a, lit);
            } else if (kindOf == SPLASH || kindOf == SPRAY) {
                upright(px, py - PIXEL * 0.5f, pz, fx, fz, du * Sheet.ACROSS * PIXEL * size * 0.5f, dv * Sheet.DOWN * PIXEL * size, u, v, du, dv, color, lit);
            } else if (kindOf == CUBE) {
                quads += cube(px, py, pz, half, (age[slot] + partial) * level[slot], r, g, b, lit) - 1;
            } else if (kindOf == CROWN) {
                quads += crown(px, py, pz, impact[slot], size, size1[slot], span, a, r, g, b, glow[slot], lit, vx[slot], vz[slot], slot) - 1;
            } else if (kindOf == JET) {
                int tall = impact[slot];
                float risen = flung(span * 1.03f), side = Sheet.JET_WIDE[tall] * PIXEL * size * 0.5f, high = Sheet.JET_HIGH[tall] * PIXEL * size * risen;
                upright(px, py - PIXEL, pz, fx, fz, side, high, u, v, du, dv * risen, color, lit);
                upright(px, py - PIXEL, pz, fx, fz, side, high, Sheet.U[picture + Sheet.JET_FRAMES], v, du, dv * risen, shine(a, glow[slot], 1.0f), lit);
                quads++;
            } else if (kindOf == VEIL) {
                // it leans the way it falls, and only where its picture holds rain is it drawn
                float leanX = -vx[slot] / vy[slot] * half, leanZ = -vz[slot] / vy[slot] * half;
                float[] parts = VEIL_PARTS[cell[slot] - Sheet.VEIL];
                for (int at = 0; at < parts.length; at += 4) {
                    float begins = (1.0f - 2.0f * parts[at]) * half, ends = (1.0f - 2.0f * parts[at + 2]) * half, high = 1.0f - 2.0f * parts[at + 1], low = 1.0f - 2.0f * parts[at + 3];
                    float u0 = u + du * parts[at], u1 = u + du * parts[at + 2], v0 = v + dv * parts[at + 1], v1 = v + dv * parts[at + 3];
                    sprites.put(px + fx * ends - leanX * low, py + half * low, pz + fz * ends - leanZ * low, u1, v1, color, lit);
                    sprites.put(px + fx * ends - leanX * high, py + half * high, pz + fz * ends - leanZ * high, u1, v0, color, lit);
                    sprites.put(px + fx * begins - leanX * high, py + half * high, pz + fz * begins - leanZ * high, u0, v0, color, lit);
                    sprites.put(px + fx * begins - leanX * low, py + half * low, pz + fz * begins - leanZ * low, u0, v1, color, lit);
                }
                quads += parts.length / 4 - 1;
            } else {
                // the light falls on every ring from the same side
                int quarter = kindOf == RING || kindOf == RAIN_RING ? 0 : turn[slot];
                quads += flat(px, py, pz, half, quarter, u, v, du, dv, color, lit, rides, worldX, worldZ, far, slope[slot], eye.y) - 1;
            }
            quads++;
        }
        quads += Drifts.build(sprites, eye.x, eye.y, eye.z, partial);
        quads += Lamps.build(sprites, eye.x, eye.y, eye.z, partial);
        quads += Wake.build(sprites, eye.x, eye.y, eye.z, partial, WHITE_U, WHITE_V);
        if (quads == 0) return;
        if (buffer == null) {
            buffer = Draw.buffer("Honeydusk decals", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                    MOST_QUADS * 4 * SpriteVertices.WIDEST);
        }
        var data = sprites.written();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0, data.remaining()), data);
        // the sheet is read in here: nothing can be loaded once the pass is open
        sheet();
        sheet = Picture.view(SHEET);
        ready = quads;
    }

    static void sheet() {
        if (registered) return;
        registered = true;
        try (var stream = Decals.class.getResourceAsStream("/assets/honeydusk/textures/environment/decals.png")) {
            var image = NativeImage.read(stream);
            for (int at = 0; at < Sheet.VEILS; at++) VEIL_PARTS[at] = parts(image, Sheet.VEIL + at);
            Picture.show("Honeydusk decals", SHEET, image);
        } catch (IOException | RuntimeException unreadable) {
            Honeydusk.LOG.warn("Could not read the decal sheet: {}", unreadable.toString());
        }
    }

    // where the veils' pictures hold rain, four edges to a part in shares of the picture, and how many parts one may have
    private static final float[][] VEIL_PARTS = new float[Sheet.VEILS][];
    private static final int MOST_PARTS = 24;
    static {
        java.util.Arrays.fill(VEIL_PARTS, new float[] {0.0f, 0.0f, 1.0f, 1.0f});
    }

    // covers what a picture shows with few upright boxes that never overlap: the runs of its columns, joined for as long as a corner less is worth the empty pixels it brings
    private static float[] parts(NativeImage image, int picture) {
        int left = Math.round(Sheet.U[picture] * Sheet.ACROSS), top = Math.round(Sheet.V[picture] * Sheet.DOWN), wide = Math.round(Sheet.WIDE[picture] * Sheet.ACROSS), tall = Math.round(Sheet.TALL[picture] * Sheet.DOWN);
        var boxes = new ArrayList<int[]>();
        for (int x = 0; x < wide; x++) {
            for (int y = 0; y < tall; y++) {
                int from = y;
                while (y < tall && image.getPixel(left + x, top + y) >>> 24 != 0) y++;
                if (y > from) boxes.add(new int[] {x, from, x + 1, y});
            }
        }
        while (true) {
            int most = boxes.size() > MOST_PARTS ? Integer.MIN_VALUE : 0;
            int[] best = null;
            for (int one = 0; one < boxes.size(); one++) {
                for (int other = one + 1; other < boxes.size(); other++) {
                    int[] whole = around(boxes.get(one), boxes.get(other));
                    int gain = 0;
                    for (int held = 0, before = -1; held != before; ) {
                        before = held;
                        held = gain = 0;
                        for (int[] box : boxes) {
                            if (!meet(box, whole)) continue;
                            whole = around(whole, box);
                            gain += PART_WORTH + area(box);
                            held++;
                        }
                    }
                    gain -= PART_WORTH + area(whole);
                    if (gain <= most) continue;
                    most = gain;
                    best = whole;
                }
            }
            if (best == null) break;
            int[] joined = best;
            boxes.removeIf(box -> meet(box, joined));
            boxes.add(joined);
        }
        var parts = new float[boxes.size() * 4];
        for (int at = 0; at < parts.length; at++) parts[at] = boxes.get(at / 4)[at % 4] / (float) ((at & 1) == 0 ? wide : tall);
        return parts;
    }

    // how many empty pixels a part less is worth
    private static final int PART_WORTH = 24;

    private static boolean meet(int[] box, int[] other) { return box[0] < other[2] && box[2] > other[0] && box[1] < other[3] && box[3] > other[1]; }

    private static int[] around(int[] box, int[] other) { return new int[] {Math.min(box[0], other[0]), Math.min(box[1], other[1]), Math.max(box[2], other[2]), Math.max(box[3], other[3])}; }

    private static int area(int[] box) { return (box[2] - box[0]) * (box[3] - box[1]); }

    // a wide ring or patch on moving water is drawn in up to this many pieces a side, each riding the wave under it
    private static final int PIECES = 4, CROWN_SIDES = 32;
    // each side of a crown's wall is drawn twice over, and so is each of its strands, which bends once on its way up
    private static final int CROWN_QUADS = CROWN_SIDES * 2 + CROWN_SIDES * 4;
    // how high the points of the flat picture being drawn stand
    private static final float[] HEIGHTS = new float[(PIECES + 1) * (PIECES + 1)];
    private static final int MOST_QUADS = MAX + CAP[CUBE] * 5 + (CAP[RING] + CAP[FOAM]) * PIECES * PIECES + (CAP[RAIN_RING] + CAP[PATTER]) * 4
            + CAP[MOTE] * 2 + CAP[HALO] * HALO_QUADS + CAP[CROWN] * CROWN_QUADS + CAP[JET] + CAP[VEIL] * MOST_PARTS + Wake.MAX_QUADS + 256;

    private static int room() {
        int total = 256 + Wake.MAX_QUADS + Drifts.most() + Lamps.most();
        for (int each : count) total += each;
        return total + count[CUBE] * 5 + (count[RING] + count[FOAM]) * PIECES * PIECES + (count[RAIN_RING] + count[PATTER]) * 4 + count[MOTE] * 2 + count[HALO] * HALO_QUADS + count[CROWN] * CROWN_QUADS + count[JET] + count[VEIL] * MOST_PARTS;
    }

    private static void upright(float px, float foot, float pz, float fx, float fz, float side, float high, float u, float v, float du, float dv, int color, int lit) {
        sprites.put(px - fx * side, foot, pz - fz * side, u, v + dv, color, lit);
        sprites.put(px - fx * side, foot + high, pz - fz * side, u, v, color, lit);
        sprites.put(px + fx * side, foot + high, pz + fz * side, u + du, v, color, lit);
        sprites.put(px + fx * side, foot, pz + fz * side, u + du, v + dv, color, lit);
    }

    // the white of a splash, which takes on the plankton's light where there is any
    private static int shine(float a, float glow, float shade) {
        return Math.clamp(Math.round(a * 255.0f), 0, 255) << 24 | shaded(1.0f + (SeaGlow.RED - 1.0f) * glow * 0.7f, 1.0f + (SeaGlow.GREEN - 1.0f) * glow * 0.7f, 1.0f, shade) & 0xFFFFFF;
    }

    private static final float[] CROWN_COS = new float[CROWN_SIDES + 1], CROWN_SIN = new float[CROWN_SIDES + 1];
    static {
        for (int side = 0; side <= CROWN_SIDES; side++) {
            CROWN_COS[side] = Mth.cos(side * Mth.TWO_PI / CROWN_SIDES);
            CROWN_SIN[side] = Mth.sin(side * Mth.TWO_PI / CROWN_SIDES);
        }
    }

    // a picture is read this far inside its edges, in pixels, so that none of the next one shows
    private static final float EDGE = 0.02f;

    // how high water thrown up stands, in shares of its highest: it shoots up, hangs and falls back, all through one share of its time
    private static float flung(float share) {
        if (share <= 0.0f || share >= 1.0f) return 0.0f;
        float root = Mth.sqrt(share), warped = root * Mth.sqrt(root);
        return 4.0f * warped * (1.0f - warped);
    }

    // a wall of water rises in a circle, and out of it climb strands, each as high and as long as its own throw takes it.
    // all of it stands steep at its foot and bends outwards above, goes out as it rises and falls, is never quite round and leans the way it was struck.
    // a pixel is always one of the land's: the pictures hang from the top of the water, slide up out of it and sink back.
    // what is farther off is drawn first
    private static int crown(float px, float py, float pz, int which, float radius, float tall, float span, float a, float r, float g, float b, float glow, int lit, float leanX, float leanZ, int mark) {
        int clear = Math.clamp(Math.round(a * 235.0f), 0, 255) << 24, strands = Math.clamp(Math.round(radius * 4.0f), 3, CROWN_SIDES / 3) * 3, drawn = 0;
        float foot = radius * (0.8f + 0.5f * (1.0f - (1.0f - span) * (1.0f - span))), reach = foot + tall * 1.6f + 2.7f;
        boolean close = px * px + py * py + pz * pz < reach * reach;
        float behind = (float) Mth.atan2(pz, px) / Mth.TWO_PI;
        int last = Mth.floor(behind * strands + 0.5f);
        for (int at = 0; at < strands; at++) {
            if (at == strands / 2) drawn += wall(px, py, pz, which, radius, foot, tall, span, clear, a, r, g, b, glow, lit, leanX, leanZ, mark, close, behind);
            drawn += strand(px, py, pz, which, Math.floorMod(last + ((at & 1) == 0 ? at / 2 : -1 - at / 2), strands), strands, foot, tall, span, clear, a, r, g, b, glow, lit, leanX, leanZ, mark, close);
        }
        return drawn;
    }

    private static float uneven(float turn, int mark) { return 0.08f * Mth.sin(turn * 3.0f + mark) + 0.06f * Mth.sin(turn * 5.0f + mark * 1.7f); }

    // what leans over the eye would cover the view
    private static float left(float x, float y, float z) { return Math.clamp((Mth.sqrt(x * x + y * y + z * z) - 1.0f) * 0.6f, 0.0f, 1.0f); }

    private static int faded(int color, float left) { return (int) ((color >>> 24) * left) << 24 | color & 0xFFFFFF; }

    // the light falls on a crown from the north-west
    private static float shade(float cos, float sin) { return 0.88f - 0.12f * (cos * 0.6f + sin * 0.8f); }

    // the foot and the rim of the wall on every side, how much of it is left close to the eye and how many pixels high it is there
    private static final float[] WALL = new float[(CROWN_SIDES + 1) * 8];

    private static int wall(float px, float py, float pz, int which, float radius, float foot, float tall, float span, int clear, float a, float r, float g, float b, float glow, int lit, float leanX, float leanZ,
                            int mark, boolean close, float behind) {
        float stands = flung(span * 1.15f) * tall * Sheet.WALL_HIGH[which] / Sheet.CROWN_HIGH[which] * 0.9f;
        if (stands < 0.01f) return 0;
        for (int side = 0; side <= CROWN_SIDES; side++) {
            float cos = CROWN_COS[side], sin = CROWN_SIN[side], uneven = uneven(side % CROWN_SIDES * (Mth.TWO_PI / CROWN_SIDES), mark), out = foot * (1.0f + uneven * 0.5f);
            float length = Math.min(Sheet.WALL_HIGH[which] * PIXEL, stands * (1.0f + uneven * 1.4f + 0.3f * (cos * leanX + sin * leanZ)));
            float alongX = cos * (0.1f + 0.2f * span) + leanX * (0.25f + 0.4f * span), alongZ = sin * (0.1f + 0.2f * span) + leanZ * (0.25f + 0.4f * span), rise = length / Mth.sqrt(1.0f + alongX * alongX + alongZ * alongZ);
            int at = side * 8;
            float x = WALL[at] = px + cos * out, z = WALL[at + 1] = pz + sin * out, x1 = WALL[at + 2] = x + alongX * rise, y1 = WALL[at + 3] = py + rise, z1 = WALL[at + 4] = z + alongZ * rise;
            // where it stands edge-on its pixels would crowd into needles
            float faces = Math.min(1.0f, 5.0f * Math.abs(cos * x + sin * z - (0.1f + 0.2f * span) * py) / Mth.sqrt(x * x + py * py + z * z));
            WALL[at + 5] = close ? faces * left(x, py, z) : faces;
            WALL[at + 6] = close ? faces * left(x1, y1, z1) : faces;
            WALL[at + 7] = (length / PIXEL - 2.0f * EDGE) / Sheet.DOWN;
        }
        // a wide one goes round its picture more than once, so its grain stays the land's own
        int times = 1, round = Sheet.WALL_ROUND[which], farthest = Mth.floor(behind * CROWN_SIDES), drawn = 0;
        while (radius * 110.0f > round * times * 1.25f && times < 8) times *= 2;
        float torn = Math.clamp((span - 0.1f) * 1.3f, 0.0f, 1.0f) * (Sheet.STAGES - 1), du = round * times / (float) (CROWN_SIDES * Sheet.ACROSS);
        for (int step = 0; step < CROWN_SIDES; step++) {
            int side = Math.floorMod(farthest + ((step & 1) == 0 ? step / 2 : -1 - step / 2), CROWN_SIDES), from = side * 8, to = from + 8;
            if (WALL[from + 5] + WALL[from + 6] + WALL[to + 5] + WALL[to + 6] <= 0.0f) continue;
            // no two sides beside each other tear at the same moment
            int stage = Math.min(Sheet.STAGES - 1, (int) (torn + (side * 5 & 7) * 0.125f));
            float shade = shade(CROWN_COS[side], CROWN_SIN[side]), v = (Sheet.WALL_HIGH[which] * stage + EDGE) / Sheet.DOWN;
            for (int layer = 0; layer < 2; layer++) {
                int color = layer == 0 ? clear | shaded(r, g, b, shade) & 0xFFFFFF : shine(a, glow, 0.5f + shade * 0.5f);
                float u = (Sheet.WALL_X[which] + layer * round + side * times % CROWN_SIDES * round / (float) CROWN_SIDES) / Sheet.ACROSS;
                sprites.put(WALL[from], py, WALL[from + 1], u, v + WALL[from + 7], faded(color, WALL[from + 5]), lit);
                sprites.put(WALL[from + 2], WALL[from + 3], WALL[from + 4], u, v, faded(color, WALL[from + 6]), lit);
                sprites.put(WALL[to + 2], WALL[to + 3], WALL[to + 4], u + du, v, faded(color, WALL[to + 6]), lit);
                sprites.put(WALL[to], py, WALL[to + 1], u + du, v + WALL[to + 7], faded(color, WALL[to + 5]), lit);
                drawn++;
            }
        }
        return drawn;
    }

    // a strand turns its breadth to the eye, so it never shows its edge. every third one is a tall one
    private static int strand(float px, float py, float pz, int which, int at, int strands, float foot, float tall, float span, int clear, float a, float r, float g, float b, float glow, int lit, float leanX, float leanZ,
                              int mark, boolean close) {
        int own = (mark * 73 + at) * 0x9E3779B1;
        own ^= own >>> 15;
        float one = (own & 255) / 255.0f, other = (own >>> 8 & 255) / 255.0f;
        int row = at % 3 == 0 ? own >>> 16 & Sheet.TALL_STRANDS - 1 : Sheet.TALL_STRANDS + (own >>> 16 & Sheet.LOW_STRANDS - 1);
        float share = row < Sheet.TALL_STRANDS ? 0.76f + 0.05f * row : 0.42f + 0.04f * (row - Sheet.TALL_STRANDS), begins = 0.02f + 0.06f * one, flown = (span - begins) / (0.68f + 0.32f * share - 0.08f * other - begins);
        if (flown <= 0.0f || flown >= 1.0f) return 0;
        float turn = (at + 0.7f * (other - 0.5f)) * Mth.TWO_PI / strands, cos = Mth.cos(turn), sin = Mth.sin(turn), uneven = uneven(turn, mark);
        float length = flung(flown) * Math.min(Sheet.STRAND_HIGH[which] * PIXEL, tall * share * (1.0f + uneven * 1.4f + 0.4f * (cos * leanX + sin * leanZ))), out = foot * (1.0f + uneven * 0.5f);
        float slope = 0.1f + 0.2f * span, swing = 0.25f + 0.4f * span, x0 = px + cos * out, z0 = pz + sin * out;
        float alongX = cos * slope + leanX * swing, alongZ = sin * slope + leanZ * swing, rise = length * 0.5f / Mth.sqrt(1.0f + alongX * alongX + alongZ * alongZ);
        float x1 = x0 + alongX * rise, y1 = py + rise, z1 = z0 + alongZ * rise;
        slope += 0.18f + 0.35f * span;
        swing += 0.2f + 0.25f * span;
        alongX = cos * slope + leanX * swing;
        alongZ = sin * slope + leanZ * swing;
        rise = length * 0.5f / Mth.sqrt(1.0f + alongX * alongX + alongZ * alongZ);
        float x2 = x1 + alongX * rise, y2 = y1 + rise, z2 = z1 + alongZ * rise;
        float left0 = close ? left(x0, py, z0) : 1.0f, left1 = close ? left(x1, y1, z1) : 1.0f, left2 = close ? left(x2, y2, z2) : 1.0f;
        if (left0 + left1 + left2 <= 0.0f) return 0;
        // across it: its own line crossed with the line of sight
        float wideX = (y2 - py) * z1 - (z2 - z0) * y1, wideY = (z2 - z0) * x1 - (x2 - x0) * z1, wideZ = (x2 - x0) * y1 - (y2 - py) * x1, wide = Mth.sqrt(wideX * wideX + wideY * wideY + wideZ * wideZ);
        if (wide < 1.0e-5f) return 0;
        wide = Sheet.STRAND_WIDE[which] * PIXEL * 0.5f / wide;
        wideX *= wide;
        wideY *= wide;
        wideZ *= wide;
        // it holds together on its way up, and then parts from its tip downwards
        int stage = Math.min(Sheet.STAGES - 1, (int) (Math.max(0.0f, flown - 0.25f) / 0.75f * (Sheet.STAGES - 1) + one));
        float shade = shade(cos, sin), v0 = (Sheet.STRAND_Y + row * Sheet.STRAND_HIGH[which] + EDGE) / Sheet.DOWN, v2 = v0 + (length / PIXEL - 2.0f * EDGE) / Sheet.DOWN, v1 = (v0 + v2) * 0.5f, du = Sheet.STRAND_WIDE[which] / (float) Sheet.ACROSS;
        for (int layer = 0; layer < 2; layer++) {
            int color = layer == 0 ? clear | shaded(r, g, b, shade) & 0xFFFFFF : shine(a, glow, 0.5f + shade * 0.5f), low = faded(color, left0), middle = faded(color, left1), high = faded(color, left2);
            float u = (Sheet.STRAND_X[which] + (layer * Sheet.STAGES + stage) * Sheet.STRAND_WIDE[which]) / (float) Sheet.ACROSS;
            sprites.put(x0 - wideX, py - wideY, z0 - wideZ, u, v2, low, lit);
            sprites.put(x1 - wideX, y1 - wideY, z1 - wideZ, u, v1, middle, lit);
            sprites.put(x1 + wideX, y1 + wideY, z1 + wideZ, u + du, v1, middle, lit);
            sprites.put(x0 + wideX, py + wideY, z0 + wideZ, u + du, v2, low, lit);
            sprites.put(x1 - wideX, y1 - wideY, z1 - wideZ, u, v1, middle, lit);
            sprites.put(x2 - wideX, y2 - wideY, z2 - wideZ, u, v0, high, lit);
            sprites.put(x2 + wideX, y2 + wideY, z2 + wideZ, u + du, v0, high, lit);
            sprites.put(x1 + wideX, y1 + wideY, z1 + wideZ, u + du, v1, middle, lit);
        }
        return 4;
    }

    public static void place() {
        Shards.place();
        if (ready > 0) transform = Draw.transform(new Matrix4f(RenderSystem.getModelViewStack()), 1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void render(RenderPass pass) {
        Shards.render(pass);
        int quads = ready;
        if (quads == 0 || buffer == null || sheet == null || transform == null) return;
        var game = Minecraft.getInstance();
        pass.pushDebugGroup(() -> "Honeydusk decals");
        Draw.begin(pass, PIPELINE, transform);
        Draw.texture(pass, "Sampler2", game.gameRenderer.lightmap(), true);
        Draw.texture(pass, "Sampler0", sheet, false);
        Draw.quads(pass, buffer, sprites.stride(), quads);
        pass.popDebugGroup();
    }

    private static int flat(float px, float py, float pz, float half, int quarter, float u, float v, float du, float dv,
                            int color, int lit, boolean rides, double worldX, double worldZ, float far, int layer, double eyeY) {
        boolean sloping = false;
        if (layer != NONE) {
            sloping = !Slope.take(world, worldX, layer, worldZ, half);
            py = (float) (Slope.taken(worldX, worldZ) + LIFT * 3.0 - eyeY);
        }
        // far off a patch bends too little to show, and a small ring lies as good as level
        int pieces = sloping ? PIECES : rides && Waves.moving() && (far < 10.0f || half > 1.1f) ? Math.clamp((int) Math.ceil(half * 2.0f - 0.2f), 1, PIECES) : 1;
        boolean even = !sloping && (!rides || far > 9.0f && half < 0.65f);
        float height = even ? py + (rides ? Waves.lift(worldX, worldZ, far) : 0.0f) : 0.0f;
        // the picture turned by quarters: how its u and v run along x and z
        float alongU = quarter == 0 ? 1.0f : quarter == 2 ? -1.0f : 0.0f, acrossU = quarter == 1 ? 1.0f : quarter == 3 ? -1.0f : 0.0f;
        float step = 2.0f * half / pieces;
        for (int row = 0; row <= pieces; row++) {
            for (int column = 0; column <= pieces; column++) {
                if (even) {
                    HEIGHTS[row * (PIECES + 1) + column] = height;
                    continue;
                }
                double atX = worldX - half + column * step, atZ = worldZ - half + row * step;
                HEIGHTS[row * (PIECES + 1) + column] = (sloping ? (float) (Slope.taken(atX, atZ) + LIFT * 3.0 - eyeY) : py) + (rides ? Waves.lift(atX, atZ, far) : 0.0f);
            }
        }
        for (int row = 0; row < pieces; row++) {
            for (int column = 0; column < pieces; column++) {
                for (int at = 0; at < 4; at++) {
                    int right = column + (at == 1 || at == 2 ? 1 : 0), down = row + (at >= 2 ? 1 : 0);
                    float across = right / (float) pieces - 0.5f, along = down / (float) pieces - 0.5f;
                    sprites.put(px + across * 2.0f * half, HEIGHTS[down * (PIECES + 1) + right], pz + along * 2.0f * half, u + (0.5f + across * alongU + along * acrossU) * du, v + (0.5f + along * alongU - across * acrossU) * dv, color, lit);
                }
            }
        }
        return pieces * pieces;
    }

    // a picture turned to the camera
    private static void billboard(int picture, float px, float py, float pz, float rx, float ry, float rz, float ux, float uy, float uz, float half, float tall, int color, int lit) {
        float u = Sheet.U[picture], v = Sheet.V[picture], du = Sheet.WIDE[picture], dv = Sheet.TALL[picture];
        corner(px, py, pz, rx, ry, rz, ux, uy, uz, -half, -tall, u + du, v + dv, color, lit);
        corner(px, py, pz, rx, ry, rz, ux, uy, uz, -half, tall, u + du, v, color, lit);
        corner(px, py, pz, rx, ry, rz, ux, uy, uz, half, tall, u, v, color, lit);
        corner(px, py, pz, rx, ry, rz, ux, uy, uz, half, -tall, u, v + dv, color, lit);
    }

    // a flat thing in the air leans over the way it swings, and near the ground it comes round to the quarter it will lie in
    private static void leaf(int slot, float partial, float px, float py, float pz, float ground, float half, float u, float v, float du, float dv, float a, int lit) {
        float low = 1.0f - Math.clamp((py - ground) * 2.0f, 0.0f, 1.0f), round = Mth.lerp(partial, facingBefore[slot], facing[slot]);
        round += (Math.round(facing[slot] / Mth.HALF_PI) * Mth.HALF_PI - round) * low * low;
        float over = Mth.lerp(partial, leanBefore[slot], lean[slot]), tip = 0.35f * (1.0f - low) * Mth.sin(over * 0.7f + slot);
        float cos = Mth.cos(round) * half, sin = Mth.sin(round) * half;
        // its two edges, from the middle outwards
        float alongX = cos * Mth.cos(over), alongY = half * Mth.sin(over), alongZ = sin * Mth.cos(over);
        float acrossX = -sin * Mth.cos(tip), acrossY = half * Mth.sin(tip), acrossZ = cos * Mth.cos(tip);
        // the more it stands on edge the less of the sky it takes
        float level = Math.abs(alongZ * acrossX - alongX * acrossZ) / (half * half);
        int color = Math.round(a * 255.0f) << 24 | shaded(red[slot], green[slot], blue[slot], 0.74f + 0.26f * level) & 0xFFFFFF;
        for (int at = 0; at < 4; at++) {
            float side = at == 1 || at == 2 ? 1.0f : -1.0f, end = at >= 2 ? 1.0f : -1.0f;
            sprites.put(px + alongX * side + acrossX * end, py + alongY * side + acrossY * end, pz + alongZ * side + acrossZ * end, side < 0.0f ? u : u + du, end < 0.0f ? v : v + dv, color, lit);
        }
    }

    private static void corner(float px, float py, float pz, float rx, float ry, float rz, float ux, float uy, float uz,
                               float across, float along, float u, float v, int color, int lit) {
        sprites.put(px + rx * across + ux * along, py + ry * across + uy * along, pz + rz * across + uz * along, u, v, color, lit);
    }

    private static boolean streak(int picture, float px, float py, float pz, float dx, float dy, float dz, float ground, float tail, float wide, int color, int lit, float away) {
        float speed = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (speed < 1.0e-4f) return false;
        float nx = dx / speed, ny = dy / speed, nz = dz / speed;
        // across the streak: the fall direction crossed with the line of sight
        float sx = ny * pz - nz * py, sy = nz * px - nx * pz, sz = nx * py - ny * px;
        float length = Mth.sqrt(sx * sx + sy * sy + sz * sz);
        if (length < 1.0e-4f) return false;
        float tx = px - nx * tail, ty = py - ny * tail, tz = pz - nz * tail;
        // where it passes close to the eye it keeps its width on the screen, and nearer than two blocks it fades
        float near = away;
        if (away < 7.0f) {
            float beside = Math.clamp(px * nx + py * ny + pz * nz, 0.0f, tail);
            near = Mth.sqrt(Mth.square(px - nx * beside) + Mth.square(py - ny * beside) + Mth.square(pz - nz * beside));
            if (near < 0.8f) return false;
            if (near < 2.0f) color = color & 0xFFFFFF | (int) ((color >>> 24) * (near - 0.8f) / 1.2f) << 24;
        }
        float scale = Math.min(wide, near * 0.0085f) * 0.5f / length;
        sx *= scale;
        sy *= scale;
        sz *= scale;
        float u = Sheet.U[picture], v = Sheet.V[picture], du = Sheet.WIDE[picture], dv = Sheet.TALL[picture];
        if (py < ground && ny < 0.0f) {
            // what is already in the ground is left off
            if (ty <= ground) return false;
            float out = (ground - py) / ny;
            px += nx * out;
            py = ground;
            pz += nz * out;
            dv *= 1.0f + out / tail;
        }
        // a drop's picture has its own thin tail, a plain thread is thinned here
        int faint = picture == CELL_WHITE ? color & 0xFFFFFF | (int) ((color >>> 24) * 0.35f) << 24 : color;
        sprites.put(px - sx, py - sy, pz - sz, u, v + dv, color, lit);
        sprites.put(px + sx, py + sy, pz + sz, u + du, v + dv, color, lit);
        sprites.put(tx + sx, ty + sy, tz + sz, u + du, v, faint, lit);
        sprites.put(tx - sx, ty - sy, tz - sz, u, v, faint, lit);
        return true;
    }
}
