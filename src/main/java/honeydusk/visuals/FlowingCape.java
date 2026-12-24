package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Quaternionf;

// a cape cut into strips that hang one from another, each following the strip above it a little late, so it bends and ripples
public final class FlowingCape {
    // one strip to each row of the cape's picture
    private static final int STRIPS = 16;
    // how tall a strip is where another follows: it reaches under that one, so a bend shows no gap
    private static final float REACH = 1.1f;
    private static final float DEGREE = (float) (Math.PI / 180.0);
    // how hard a strip is drawn into the line of the one above it, how fast its swing dies, how much a lower strip sags towards hanging
    private static final float STIFF = 260.0f, DAMP = 17.0f, SAG = 30.0f;
    // the ripple of a cape in the wind of running: how strong at the hem, how fast it runs down
    private static final float FLUTTER = 900.0f, RUN = 11.0f;

    public static final class Figure extends PlayerModel {
        private final ModelPart[] strips = new ModelPart[STRIPS];

        Figure(ModelPart root) {
            super(root, false);
            var part = body.getChild("cape");
            strips[0] = part;
            for (int strip = 1; strip < STRIPS; strip++) strips[strip] = part = part.getChild("strip");
        }

        @Override
        public void setupAnim(AvatarRenderState state) {
            super.setupAnim(state);
            var cloth = cloth(state);
            // the top strip hangs from the shoulders as the game hangs the whole cape
            strips[0].rotateBy(new Quaternionf().rotateY((float) -Math.PI).rotateX(cloth.angle[0] * DEGREE).rotateZ(state.capeLean2 / 2.0f * DEGREE)
                    .rotateY((180.0f - state.capeLean2 / 2.0f) * DEGREE));
            for (int strip = 1; strip < STRIPS; strip++) strips[strip].xRot = -(cloth.angle[strip] - cloth.angle[strip - 1]) * DEGREE;
        }
    }

    private static final class Cloth {
        final float[] angle = new float[STRIPS], speed = new float[STRIPS];
        float age = Float.NaN, time;
        long seen;
    }

    private static final Map<Integer, Cloth> CLOTHS = new HashMap<>();
    private static Figure figure;
    private static long swept;

    private FlowingCape() {}

    public static boolean on() { return HoneyduskOptions.flowingCape(); }

    public static Figure figure() {
        if (figure == null) figure = new Figure(build().bakeRoot());
        return figure;
    }

    private static LayerDefinition build() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = mesh.getRoot().clearRecursively();
        // each strip turns about the middle of its thickness, so a bend opens no gap on either face
        PartDefinition part = root.getChild("body").addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, 0.0f, -0.5f, 10.0f, REACH, 1.0f),
                PartPose.offsetAndRotation(0.0f, 0.0f, 2.5f, 0.0f, (float) Math.PI, 0.0f));
        for (int strip = 1; strip < STRIPS; strip++) {
            part = part.addOrReplaceChild("strip", CubeListBuilder.create().texOffs(0, strip).addBox(-5.0f, 0.0f, -0.5f, 10.0f, strip < STRIPS - 1 ? REACH : 1.0f, 1.0f), PartPose.offset(0.0f, 1.0f, 0.0f));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static Cloth cloth(AvatarRenderState state) {
        long now = System.currentTimeMillis();
        if (now - swept > 5000L) {
            // capes not drawn for a while are let go
            swept = now;
            CLOTHS.values().removeIf(each -> now - each.seen > 5000L);
        }
        var cloth = CLOTHS.computeIfAbsent(state.id, id -> new Cloth());
        cloth.seen = now;
        float top = 6.0f + state.capeLean / 2.0f + state.capeFlap, rushing = Math.max(0.0f, Math.min(1.0f, state.capeLean / 50.0f));
        float passed = (state.ageInTicks - cloth.age) / 20.0f;
        // posed again in the same moment, for its shadow or in a world at rest, the cape hangs as it did
        if (Math.abs(passed) < 1.0e-5f) return cloth;
        cloth.age = state.ageInTicks;
        if (!(passed > 0.0f) || passed > 0.25f) {
            // a cape just come into sight, or after a long gap, hangs straight as the game would hang it
            java.util.Arrays.fill(cloth.angle, top);
            java.util.Arrays.fill(cloth.speed, 0.0f);
            return cloth;
        }
        for (float left = passed; left > 0.0f; left -= 0.004f) {
            float step = Math.min(left, 0.004f);
            cloth.time += step;
            cloth.angle[0] = top;
            for (int strip = 1; strip < STRIPS; strip++) {
                float down = strip / (float) (STRIPS - 1);
                float pull = (cloth.angle[strip - 1] - cloth.angle[strip]) * STIFF - cloth.angle[strip] * SAG * down;
                float flutter = rushing * FLUTTER * HoneyduskOptions.capeStrength() * down * down * (float) Math.sin(cloth.time * RUN - strip * 0.55f);
                cloth.speed[strip] += (pull + flutter - cloth.speed[strip] * DAMP) * step;
                cloth.angle[strip] += cloth.speed[strip] * step;
            }
        }
        return cloth;
    }
}
