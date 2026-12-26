package honeydusk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import honeydusk.HoneyduskOptions;
import honeydusk.mixin.ModelPartAccess;
import honeydusk.mixin.RenderSetupAccess;
import honeydusk.mixin.RenderTypeAccess;
import honeydusk.mixin.TextureBindingAccess;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// a creature's own surface, clothes and armour with it, cut into tiles of its textures: a blow knocks a few off it, and in death the whole body comes apart, tile by tile, down the wind
public final class Husks {
    // the most tiles a body comes apart into, and how many a blow knocks off
    private static final int BODY = 280, BLOW = 8;
    // more bodies than this in one tick go the game's own way
    private static final int BLOWS = 6, DEATHS = 8;
    // a body of fewer tiles than this would only look broken
    private static final int FEWEST = 50;
    private static final double FAR = 28.0;
    // ticks from the first tile to go until the last
    private static final float CRUMBLES = 16.0f;
    private static final int KEPT = 14;

    // one of the shapes a creature is drawn from, with the picture on it
    private record Coat(Model<?> model, Object state, PoseStack.Pose pose, Identifier texture, int tint) {}

    // takes the shapes the creature's renderer hands in and drops everything else
    private static final SubmitNodeCollector SHAPES = (SubmitNodeCollector) Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, Husks::handed);
    private static final List<Coat> COATS = new ArrayList<>();
    // where a coat put on later already has a tile
    private static final LongOpenHashSet COVERED = new LongOpenHashSet();

    private static final int WEIGHS = 0, FALLS = 1, STRUCK = 2;
    // soft bodies turn to flakes, bones and iron fall in a heap, slime hops
    private static final int SOFT = 0, HARD = 1, SLIMY = 2;
    private static final ModelPart.Visitor TILES = Husks::cube;
    private static final Set<ModelPart.Cube> HIDDEN = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Vector3f A = new Vector3f(), B = new Vector3f(), C = new Vector3f(), D = new Vector3f();
    private static final Matrix3f TURN = new Matrix3f();
    private static final Quaternionf QUATERNION = new Quaternionf();
    private static final float[] kept = new float[BLOW * KEPT];
    private static final Coat[] keptCoats = new Coat[BLOW];

    private static int doing, matter, light, seen, struck;
    private static float area, tile, towardX, towardZ, windX, windZ, reach, tall;
    private static double baseX, baseY, baseZ;
    private static boolean open, directed, charred;
    private static Cut.Skin skin;
    private static Coat coat;
    private static long tick;
    private static int blows, deaths;

    private Husks() {}

    private static boolean near(ClientLevel level, LivingEntity entity) {
        var viewer = Minecraft.getInstance().getCameraEntity();
        if (level.getGameTime() != tick) {
            tick = level.getGameTime();
            blows = deaths = 0;
        }
        return viewer != null && viewer.distanceToSqr(entity) < FAR * FAR;
    }

    private static Object handed(Object self, Method method, Object[] given) throws Throwable {
        if (method.isDefault()) return InvocationHandler.invokeDefault(self, method, given);
        switch (method.getName()) {
            case "order": return self;
            case "submitModel":
                // what is cut out of a shared sheet, trims and the like, is left out
                var texture = given[7] == null ? texture((RenderType) given[3]) : null;
                if (texture != null) COATS.add(new Coat((Model<?>) given[0], given[1], ((PoseStack) given[2]).last().copy(), texture, (int) given[6]));
                break;
            case "hashCode": return System.identityHashCode(self);
            case "equals": return self == given[0];
            case "toString": return "Honeydusk creature shapes";
            default: break;
        }
        return null;
    }

    // the picture on a shape, none for a sheen that runs over it
    private static Identifier texture(RenderType type) {
        var setup = (RenderSetupAccess) (Object) ((RenderTypeAccess) type).honeydusk$setup();
        return setup.honeydusk$transform() == TextureTransform.DEFAULT_TEXTURING && setup.honeydusk$textures().get("Sampler0") instanceof TextureBindingAccess bound ? bound.honeydusk$location() : null;
    }

    // walks over the creature as it is drawn right now. Nothing when it is not drawn from a model
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean walk(ClientLevel level, LivingEntity entity, boolean weigh, int then) {
        var game = Minecraft.getInstance();
        if (!(game.getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer)) return false;
        var state = (LivingEntityRenderState) renderer.createRenderState(entity, 1.0f);
        if (state.isInvisible) return false;
        COATS.clear();
        renderer.submit(state, new PoseStack(), SHAPES, game.gameRenderer.gameRenderState().levelRenderState.cameraRenderState);
        if (COATS.isEmpty()) return false;
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        matter = name.contains("skeleton") || name.contains("golem") || name.contains("shulker") || name.contains("armor_stand") ? HARD : name.contains("slime") || name.contains("magma") ? SLIMY : SOFT;
        baseX = entity.getX();
        baseY = entity.getY();
        baseZ = entity.getZ();
        tall = entity.getBbHeight();
        light = Shards.lightAt(level, baseX, baseY + Math.min(0.5, tall * 0.5), baseZ);
        open = Shards.open(level, baseX, baseY + tall * 0.5, baseZ);
        charred = entity.isOnFire();
        reach = Math.max(entity.getBbWidth(), tall) * 0.6f + 0.1f;
        windX = Wind.x(level);
        windZ = Wind.z(level);
        float wind = Mth.sqrt(windX * windX + windZ * windZ);
        if (wind > 1.0e-3f) {
            windX /= wind;
            windZ /= wind;
        }
        if (weigh) {
            doing = WEIGHS;
            area = 0.0f;
            coats();
            if (area <= 0.0f) return false;
            // whole pixels of the creature, more of them to a tile the larger it is
            tile = Math.max(2.0f, (float) Math.ceil(Math.sqrt(area / Shards.some(Math.min(BODY, Shards.free() / 2))) * 1.08));
        }
        doing = then;
        coats();
        return true;
    }

    // from the outermost inwards
    @SuppressWarnings("unchecked")
    private static void coats() {
        COVERED.clear();
        for (int at = COATS.size() - 1; at >= 0; at--) {
            coat = COATS.get(at);
            skin = Cut.skin(coat.texture());
            var model = (Model<Object>) coat.model();
            model.setupAnim(coat.state());
            HIDDEN.clear();
            for (var part : model.root().getAllParts()) {
                // a hidden part hides everything that hangs on it
                if (!part.visible) for (var below : part.getAllParts()) HIDDEN.addAll(((ModelPartAccess) (Object) below).honeydusk$cubes());
                else if (part.skipDraw) HIDDEN.addAll(((ModelPartAccess) (Object) part).honeydusk$cubes());
            }
            var pose = new PoseStack();
            pose.last().set(coat.pose());
            model.root().visit(pose, TILES);
        }
        HIDDEN.clear();
    }

    // whether nothing lies over this spot yet. the same spot of two coats falls into the same small box
    private static boolean uncovered(float x, float y, float z) {
        return COVERED.add((long) Math.round(x * 64.0f + D.x() * 4.0f + 8192.0f) << 42 | (long) Math.round(y * 64.0f + D.y() * 4.0f + 8192.0f) << 21 | Math.round(z * 64.0f + D.z() * 4.0f + 8192.0f));
    }

    private static void cube(PoseStack.Pose pose, String path, int index, ModelPart.Cube cube) {
        if (HIDDEN.contains(cube)) return;
        var place = pose.pose();
        for (var side : cube.polygons) {
            var corners = side.vertices();
            var first = corners[0];
            var second = corners[1];
            var last = corners[3];
            place.transformPosition(first.worldX(), first.worldY(), first.worldZ(), A);
            place.transformPosition(second.worldX(), second.worldY(), second.worldZ(), B).sub(A);
            place.transformPosition(last.worldX(), last.worldY(), last.worldZ(), C).sub(A);
            float wide = B.length() * 16.0f, high = C.length() * 16.0f;
            if (wide < 0.5f || high < 0.5f) continue;
            B.div(wide);
            C.div(high);
            // straight out of the body
            pose.transformNormal(side.normal(), D);
            float step = doing == FALLS ? tile : 2.0f;
            if (doing == STRUCK && directed && D.x() * towardX + D.z() * towardZ < 0.2f) continue;
            for (float along = 0.0f; along < wide - 0.4f; along += step) {
                float w = Math.min(step, wide - along);
                for (float down = 0.0f; down < high - 0.4f; down += step) {
                    float h = Math.min(step, high - down), u0 = Mth.lerp(along / wide, first.u(), second.u()), u1 = Mth.lerp((along + w) / wide, first.u(), second.u()), v0 = Mth.lerp(down / high, first.v(), last.v()),
                            v1 = Mth.lerp((down + h) / high, first.v(), last.v());
                    if (!skin.at((u0 + u1) * 0.5f, (v0 + v1) * 0.5f)) continue;
                    // half a pixel into the body from its surface
                    float x = A.x() + B.x() * (along + w * 0.5f) + C.x() * (down + h * 0.5f) - D.x() * 0.03f, y = A.y() + B.y() * (along + w * 0.5f) + C.y() * (down + h * 0.5f) - D.y() * 0.03f,
                            z = A.z() + B.z() * (along + w * 0.5f) + C.z() * (down + h * 0.5f) - D.z() * 0.03f;
                    if (!uncovered(x, y, z)) continue;
                    if (doing == WEIGHS) area += w * h;
                    else if (doing == FALLS) crumble(x, y, z, w, h, u0, v0, u1, v1);
                    else strike(x, y, z, w, h, u0, v0, u1, v1);
                }
            }
        }
    }

    private static void face() {
        var random = Shards.RANDOM;
        float bx = B.x() * 16.0f, by = B.y() * 16.0f, bz = B.z() * 16.0f, cx = C.x() * 16.0f, cy = C.y() * 16.0f, cz = C.z() * 16.0f;
        TURN.set(bx, by, bz, cx, cy, cz, by * cz - bz * cy, bz * cx - bx * cz, bx * cy - by * cx);
        QUATERNION.setFromNormalized(TURN).normalize();
    }

    private static int hue(Coat coat) { return charred ? 0x6A5A54 : coat.tint() & 0xFFFFFF; }

    // one tile of a dead body: it hangs where it was until its turn comes
    private static void crumble(float x, float y, float z, float w, float h, float u0, float v0, float u1, float v1) {
        var random = Shards.RANDOM;
        int slot = Shards.add(coat.texture(), baseX + x, baseY + y, baseZ + z, w, h, 1.0f, u0, v0, u1, v1, hue(coat), light);
        if (slot < 0) return;
        face();
        Shards.turned(slot, QUATERNION.x, QUATERNION.y, QUATERNION.z, QUATERNION.w);
        Shards.flushed(slot);
        Shards.open(slot, open);
        if (matter == SOFT) {
            // the side the wind comes from goes first
            float along = Math.clamp((x * windX + z * windZ) / reach * 0.5f + 0.5f, 0.0f, 1.0f);
            Shards.waits(slot, 1 + (int) (along * CRUMBLES + random.nextFloat() * 5.0f));
            Shards.moves(slot, open ? 0.0075f : 0.02f, 0.93f, 0.05f, 1.0f, 34 + random.nextInt(26));
            Shards.tumbles(slot, 0.35f);
            Shards.push(slot, D.x() * 0.02, 0.02 + random.nextDouble() * 0.05, D.z() * 0.02);
            Shards.pushSome(slot, 0.03, 0.02);
        } else {
            // what was on top is the last to come down
            Shards.waits(slot, 1 + (int) (Math.clamp(y / Math.max(0.4f, reach), 0.0f, 1.0f) * 6.0f + random.nextFloat() * 4.0f));
            Shards.moves(slot, 0.044f, 0.985f, matter == SLIMY ? 0.72f : 0.3f, 0.0f, 62 + random.nextInt(34));
            Shards.tumbles(slot, 0.4f);
            Shards.push(slot, D.x() * 0.04, D.y() * 0.02, D.z() * 0.04);
            Shards.pushSome(slot, 0.04, 0.03);
        }
    }

    // a tile a blow may knock off: of all that are struck a few are kept by chance
    private static void strike(float x, float y, float z, float w, float h, float u0, float v0, float u1, float v1) {
        if (directed && (y < tall * 0.25f || y > tall * 0.95f)) return;
        int at = seen++ < BLOW ? seen - 1 : Shards.RANDOM.nextInt(seen);
        if (at >= BLOW) return;
        face();
        keptCoats[at] = coat;
        at *= KEPT;
        float[] one = {x, y, z, w, h, u0, v0, u1, v1, QUATERNION.x, QUATERNION.y, QUATERNION.z, QUATERNION.w};
        System.arraycopy(one, 0, kept, at, one.length);
    }

    public static void hurt(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ClientLevel level) || !HoneyduskOptions.creatureCrumbs() || !near(level, entity) || ++blows > BLOWS) return;
        var game = Minecraft.getInstance();
        if (entity == game.getCameraEntity() && game.options.getCameraType().isFirstPerson()) return;
        if (source.is(DamageTypeTags.IS_DROWNING)) return;
        if (source.is(DamageTypeTags.IS_FALL)) Crumbs.knock(level, entity.getX(), entity.getY(), entity.getZ(), Shards.some(10), 0.09);
        blow(level, entity, source.getSourcePosition(), source.is(DamageTypeTags.IS_FIRE));
    }

    private static void blow(ClientLevel level, LivingEntity entity, net.minecraft.world.phys.Vec3 from, boolean burning) {
        directed = from != null;
        if (directed) {
            double dx = from.x - entity.getX(), dz = from.z - entity.getZ(), size = Math.sqrt(dx * dx + dz * dz);
            directed = size > 0.05;
            towardX = (float) (dx / Math.max(size, 0.05));
            towardZ = (float) (dz / Math.max(size, 0.05));
        }
        seen = 0;
        if (!walk(level, entity, false, STRUCK)) return;
        var random = Shards.RANDOM;
        int count = Shards.some(Math.min(BLOW, seen));
        for (int at = 0; at < count; at++) {
            int k = at * KEPT;
            int slot = Shards.add(keptCoats[at].texture(), baseX + kept[k], baseY + kept[k + 1], baseZ + kept[k + 2], kept[k + 3], kept[k + 4], 1.0f, kept[k + 5], kept[k + 6], kept[k + 7], kept[k + 8], hue(keptCoats[at]), light);
            if (slot < 0) return;
            Shards.turned(slot, kept[k + 9], kept[k + 10], kept[k + 11], kept[k + 12]);
            Shards.moves(slot, 0.04f, 0.975f, matter == SLIMY ? 0.7f : matter == HARD ? 0.32f : 0.15f, 0.0f, 28 + random.nextInt(22));
            Shards.tumbles(slot, 0.6f);
            Shards.flushed(slot);
            // off to the sides and back towards where the blow came from
            float outX = directed ? towardX : kept[k] / reach, outZ = directed ? towardZ : kept[k + 2] / reach, side = (random.nextFloat() - 0.5f) * 0.18f;
            Shards.push(slot, outX * 0.06 - outZ * side, 0.06 + random.nextDouble() * 0.09, outZ * 0.06 + outX * side);
        }
        if (woolly(entity)) Crumbs.tufts(level, (Sheep) entity, 7, 0.08);
        if (burning) for (int at = Shards.some(4); at > 0; at--) Lamps.ember(baseX + (random.nextDouble() - 0.5) * entity.getBbWidth(), baseY + random.nextDouble() * tall, baseZ + (random.nextDouble() - 0.5) * entity.getBbWidth(), 0.03, false, open);
    }

    private static boolean woolly(LivingEntity entity) { return entity instanceof Sheep sheep && !sheep.isSheared() && !sheep.isBaby(); }

    // whether the body comes apart here in place of the game's puff, which also greets those that appear alive
    public static boolean falls(LivingEntity entity) {
        if (!(entity.level() instanceof ClientLevel level) || !HoneyduskOptions.creatureCrumbs() || !entity.isDeadOrDying()) return false;
        return near(level, entity) && deaths < DEATHS && Shards.free() / 2 > FEWEST && ++deaths > 0 && crumble(level, entity);
    }

    private static boolean crumble(ClientLevel level, LivingEntity entity) {
        if (!walk(level, entity, true, FALLS)) return false;
        var random = Shards.RANDOM;
        if (woolly(entity)) Crumbs.tufts(level, (Sheep) entity, 44, 0.05);
        if (charred) for (int at = Shards.some(12); at > 0; at--) Lamps.ember(baseX + (random.nextDouble() - 0.5) * reach, baseY + random.nextDouble() * 0.5, baseZ + (random.nextDouble() - 0.5) * reach, 0.04, false, open);
        return true;
    }

    // the creature the player looks at, or the nearest one, comes apart or loses a few bits, and lives on
    public static boolean test(ClientLevel level, boolean whole) {
        var game = Minecraft.getInstance();
        LivingEntity chosen = game.crosshairPickEntity instanceof LivingEntity looked ? looked : null;
        if (chosen == null) {
            double best = 256.0;
            for (var entity : level.entitiesForRendering()) {
                if (!(entity instanceof LivingEntity living) || entity == game.getCameraEntity()) continue;
                double away = game.getCameraEntity().distanceToSqr(entity);
                if (away < best) {
                    best = away;
                    chosen = living;
                }
            }
        }
        if (chosen == null) return false;
        if (whole) return crumble(level, chosen);
        blow(level, chosen, game.getCameraEntity().position(), false);
        return true;
    }
}
