package honeydusk.render;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.phys.Vec3;

// whether any sky can be in the picture: a line of sight to it passes through air in full skylight, or leaves the land that is loaded
public final class SkySight {
    // the sections the game's walk from the camera has reached, those with nothing in them too
    public interface Walk { ObjectArrayList<RenderSection> honeydusk$reached(); }

    // whether the light of a section has a place in full skylight, once that was looked up
    public interface Light {
        int UNKNOWN = 0, OPEN = 1, SHUT = 2;

        int honeydusk$sky();

        void honeydusk$sky(int sky);
    }

    // the walk is good for a camera anywhere within this many blocks
    private static final int ROOM = 8;
    private static final int BEDROCK = 6;
    // out in the open the look around ends after this many sections
    private static final int MOST = 1500;
    // how much of the fog around takes the colour of the sky behind the land
    private static final float SKY_IN_FOG = 0.9f;

    private static final Direction[] SIDES = Direction.values();

    private static Walk walk;
    private static Frustum frustum;
    private static int range;
    private static volatile boolean stale = true;
    private static int known;
    // no way out at all, and none but downward, where there are no clouds
    private static boolean shut, cloudless, fading;
    // how far the land in the picture reaches, in blocks
    private static double farthest;
    // where in the list the last open section was, the next look starts there
    private static int open;

    private static final ThreadLocal<ObjectArrayList<RenderSection>> BEGUN = new ThreadLocal<>();

    private SkySight() {}

    // a walk's list of sections is made on its way into the state that is handed out, on one thread
    public static ObjectArrayList<RenderSection> begin() {
        var reached = new ObjectArrayList<RenderSection>();
        BEGUN.set(reached);
        return reached;
    }

    public static ObjectArrayList<RenderSection> begun() {
        var reached = BEGUN.get();
        BEGUN.remove();
        return reached;
    }

    public static void listed(Walk current, Frustum view, int viewDistance) {
        walk = current;
        frustum = new Frustum(view).offsetToFullyIncludeCameraCube(ROOM);
        range = viewDistance;
        stale = true;
    }

    public static void changed() { stale = true; }

    public static void lightChanged(LightLayer layer, SectionPos section) {
        var level = Minecraft.getInstance().level;
        if (layer != LightLayer.SKY || level == null) return;
        var data = level.getLightEngine().getLayerListener(layer).getDataLayerData(section);
        if (data != null) ((Light) (Object) data).honeydusk$sky(Light.UNKNOWN);
        stale = true;
    }

    // no cloud is in the picture
    public static boolean cloudless() {
        look();
        return cloudless && (!Minecraft.getInstance().options.improvedTransparency().get() || shut && clearOfSky());
    }

    // no sky is in the picture, nor its colour in the fog over the land
    public static boolean unseen() {
        look();
        return shut && clearOfSky();
    }

    // whether the fog over the land shows the sky behind it, plain fog has one colour of its own
    private static boolean skyInFog() { return Minecraft.getInstance().options.improvedFog().get(); }

    // land in thick fog, or still coming up, takes on the sky behind it
    private static boolean clearOfSky() {
        if (!skyInFog()) return true;
        var fog = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData;
        return !fading && farthest <= fog.renderDistanceStart && farthest <= Mth.lerp(SKY_IN_FOG, fog.environmentalStart, fog.environmentalEnd);
    }

    private static void look() {
        var reached = walk == null ? null : walk.honeydusk$reached();
        int size = reached == null ? 0 : reached.size();
        if (!stale && size == known) return;
        stale = false;
        known = size;
        shut = cloudless = false;
        var game = Minecraft.getInstance();
        if (size == 0 || game.level == null) return;
        var skylight = game.level.getLightEngine().getLayerListener(LightLayer.SKY);
        var state = game.gameRenderer.gameRenderState().levelRenderState;
        var pos = state.cameraRenderState.pos;
        // what is seen through a section lower than the camera lies lower still
        double low = pos.y + ROOM < state.cloudHeight ? pos.y - ROOM : Double.NEGATIVE_INFINITY;
        boolean down = false;
        int cameraX = SectionPos.posToSectionCoord(pos.x), cameraY = SectionPos.posToSectionCoord(pos.y), cameraZ = SectionPos.posToSectionCoord(pos.z);
        int bottom = game.level.getMinSectionY();
        // down in the lowest layers a camera may stand in a hole that leads nowhere but into the void
        boolean inHole = pos.y < game.level.getMinY() + BEDROCK;
        long now = Util.getMillis(), fadeMillis = (long) (game.options.chunkSectionFadeInTime().get() * 1000.0);
        fading = false;
        farthest = 0.0;
        for (int step = 0; step < size; step++) {
            int at = open + step;
            while (at >= size) at -= size;
            var section = reached.get(at);
            if (!frustum.isVisible(section.getBoundingBox())) continue;
            long node = section.getSectionNode();
            int x = SectionPos.x(node), y = SectionPos.y(node), z = SectionPos.z(node);
            var mesh = section.getSectionMesh();
            if (mesh == CompiledSectionMesh.UNCOMPILED || lit(skylight.getDataLayerData(SectionPos.of(node))) || leavesLand(section, x - cameraX, y - cameraY, z - cameraZ)
                    || y == bottom && (inHole && x == cameraX && z == cameraZ || leads(section, Direction.DOWN))) {
                if ((y + 1 << 4) > low || step > MOST) {
                    open = at;
                    return;
                }
                down = true;
                continue;
            }
            if (!mesh.hasRenderableLayers()) continue;
            fading |= section.getVisibility(now, fadeMillis) < 1.0f;
            farthest = Math.max(farthest, farCorner(pos, x, y, z) + 2 * ROOM);
        }
        open = 0;
        cloudless = true;
        shut = !down;
        stale = fading;
    }

    private static boolean lit(DataLayer data) {
        if (data == null) return true;
        var light = (Light) (Object) data;
        int sky = light.honeydusk$sky();
        if (sky == Light.UNKNOWN) {
            sky = brightest(data) == 15 ? Light.OPEN : Light.SHUT;
            light.honeydusk$sky(sky);
        }
        return sky == Light.OPEN;
    }

    private static int brightest(DataLayer data) {
        if (data.isDefinitelyHomogenous()) return data.get(0, 0, 0);
        int most = 0;
        for (byte two : data.getData()) most = Math.max(most, Math.max(two & 15, two >> 4 & 15));
        return most;
    }

    // past the last sections of the view there is nothing left in front of the sky
    private static boolean leavesLand(RenderSection section, int dx, int dy, int dz) {
        return Math.abs(dy) >= range && leads(section, dy < 0 ? Direction.DOWN : Direction.UP)
                || !ChunkTrackingView.isInViewDistance(0, 0, range, dx + (dx < 0 ? -1 : 1), dz) && leads(section, dx < 0 ? Direction.WEST : Direction.EAST)
                || !ChunkTrackingView.isInViewDistance(0, 0, range, dx, dz + (dz < 0 ? -1 : 1)) && leads(section, dz < 0 ? Direction.NORTH : Direction.SOUTH);
    }

    // whether air runs through a section and out on a side of it
    private static boolean leads(RenderSection section, Direction out) {
        for (var side : SIDES) if (side != out && section.getSectionMesh().facesCanSeeEachother(out, side)) return true;
        return false;
    }

    private static double farCorner(Vec3 from, int x, int y, int z) {
        double dx = Math.abs(from.x - (x * 16 + 8)) + 8.0, dy = Math.abs(from.y - (y * 16 + 8)) + 8.0, dz = Math.abs(from.z - (z * 16 + 8)) + 8.0;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
