package honeydusk.visuals;

import java.util.Optional;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import honeydusk.HoneyduskOptions;

public final class CloudLayers {
    // how far the main clouds drift each tick at their standard pace, in blocks
    private static final float MAIN_SPEED = 0.18f;
    // the layers above the main clouds, the highest first
    private static final Spec[] UPPER = {
            new Spec(80.0f, 7.0f, 1.5f, 0.36f, 0.0f, 97.0f, 41.0f, 0.5f),
            new Spec(36.0f, 10.0f, 3.0f, 0.25f, 0.0f, 53.0f, 171.0f, 0.75f)};

    // the span of time, in ticks, after which every layer is back where it began on the cloud map
    private static final double TURN = 1228800.0;
    private static final honeydusk.Clock.Even DRIFT = new honeydusk.Clock.Even();
    // the layers above the main clouds for each count of layers, from the main one alone to all three
    private static final Spec[][] SHOWN = {{}, {UPPER[1]}, UPPER};

    private CloudLayers() {}

    public static Spec[] upper() { return SHOWN[honeydusk.budget.Steady.clouds() < 0.01f ? 0 : HoneyduskOptions.cloudCount() - 1]; }

    private static double even(double world) { return DRIFT.at(world, net.minecraft.client.Minecraft.getInstance().isPaused()); }

    public static double time(double world) { return even(world) * HoneyduskOptions.cloudSpeed(); }

    public static double ahead(double world, float own) { return even(world) % TURN * (MAIN_SPEED * HoneyduskOptions.cloudSpeed() - own); }

    public record Spec(float lift, float cell, float depth, float speed, float drift, float shiftX, float shiftZ, float alpha) {}

    public interface Layer {
        void honeydusk$spec(Spec spec);

        void honeydusk$map(Optional<?> map, ResourceManager resources, ProfilerFiller profiler);
    }

    public static boolean on() { return HoneyduskOptions.cloudLayers() && !DistantHorizonsFog.installed(); }
}
