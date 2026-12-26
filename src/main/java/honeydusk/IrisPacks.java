package honeydusk;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import honeydusk.packs.PackState;
import honeydusk.render.EarlyShaders;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

// whether a shader pack draws the world, Honeydusk's own page or Iris may have put it on, and Iris is asked once a tick
public final class IrisPacks {
    private static final MethodHandle IN_USE = find();
    public static final boolean INSTALLED = IN_USE != null;
    private static final int PARTICLE_BYTES = widened();
    private static volatile boolean on;
    private static boolean told;

    private IrisPacks() {}

    private static MethodHandle find() {
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var lookup = MethodHandles.publicLookup();
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            return lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (Throwable failure) {
            Honeydusk.LOG.warn("Iris could not be asked for its shader pack: {}", failure.toString());
            return null;
        }
    }

    public static boolean on() { return on || PackState.drawing; }

    // whether a pack draws this very frame, it may have come on since the last tick
    public static boolean drawing() {
        try {
            return PackState.drawing || IN_USE != null && (boolean) IN_USE.invokeExact();
        } catch (Throwable failure) {
            return false;
        }
    }

    // how many bytes a particle's vertex takes this frame: Iris keeps the kind of particle behind it, the packs of Honeydusk's own page read it as it is
    public static int particleBytes(int own) { return PARTICLE_BYTES > own && drawing() ? PARTICLE_BYTES : own; }

    private static int widened() {
        if (IN_USE == null) return 0;
        try {
            return ((VertexFormat) Class.forName("net.irisshaders.iris.vertices.IrisVertexFormats").getField("PARTICLE").get(null)).getVertexSize();
        } catch (ReflectiveOperationException | ClassCastException | LinkageError plain) {
            return 0;
        }
    }

    // the pack draws the sprites of the world as its own particles, without a program of the pack's they would not be seen
    private static void tell() {
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            var lookup = MethodHandles.publicLookup();
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            Object particles = lookup.findStaticGetter(program, "PARTICLES_TRANSLUCENT", program).invoke();
            var assign = lookup.findVirtual(api, "assignPipeline", MethodType.methodType(void.class, RenderPipeline.class, program)).bindTo(iris);
            for (var pipeline : EarlyShaders.own()) {
                String name = pipeline.getLocation().getPath();
                if (name.endsWith("honeydusk_sprites") || name.endsWith("honeydusk_shards")) assign.invoke(pipeline, particles);
            }
        } catch (Throwable failure) {
            Honeydusk.LOG.warn("Iris did not take the sprites of the world: {}", failure.toString());
        }
    }

    public static void look() {
        if (IN_USE != null && !told) {
            told = true;
            tell();
        }
        boolean now = drawing();
        if (now != on) HoneyduskOptions.changed();
        on = now;
    }
}
