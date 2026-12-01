package honeydusk.visuals;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import honeydusk.HoneyduskOptions;
import honeydusk.light.LightVolume;
import honeydusk.render.Draw;

public final class PostShaders {
    public static final Identifier EFFECT = Identifier.fromNamespaceAndPath("honeydusk", "visuals");
    // the fast pipeline, loaded beside the full one, which of the two runs is chosen frame by frame
    public static final Identifier EFFECT_FAST = Identifier.fromNamespaceAndPath("honeydusk", "visuals_fast");

    public static final boolean BEFORE_HAND = handHasOwnDepth();

    private static boolean handHasOwnDepth() {
        try {
            net.minecraft.client.renderer.GameRenderer.class.getDeclaredField("hud3DTarget");
            return true;
        } catch (NoSuchFieldException absent) {
            return false;
        }
    }

    public static Identifier effect() { return HoneyduskOptions.fastShaders() ? EFFECT_FAST : EFFECT; }

    public static boolean ours(Identifier effect) { return effect.equals(EFFECT) || effect.equals(EFFECT_FAST); }
    // the fragment shaders of the passes, by file name without extension
    public static final List<String> SHADERS = List.of("glow", "down", "glowsum", "shaftcast", "shaftblur", "ssao", "aoblur", "dof", "composite", "lite", "litemix");
    // the fast pipeline's pass that works out, at half size, what each pixel is to be multiplied by
    private static final String FAST = "lite";
    private static final String FAST_MIX = "litemix";

    public static boolean multiplied(Identifier fragmentShader) {
        return fragmentShader.getNamespace().equals("honeydusk") && fragmentShader.getPath().equals("post/" + FAST_MIX);
    }
    private static final String MAIN = "minecraft:main";
    // the copy of the world image that the composite reads while it writes the image itself
    private static final String SCENE = "honeydusk:scene";
    public static final String QUAD = "minecraft:core/screenquad";
    private static final String FRAME_BLOCK = "HoneyduskFrame";
    // how many times the glow is halved, a small pass sums the wider levels, each at its weight
    private static final int BLOOM_LEVELS = 4;
    private static final ShaderFrame FRAME = new ShaderFrame();
    private static GpuBuffer frameBuffer;
    private static ByteBuffer frameData;

    private PostShaders() {}

    public static boolean wanted() {
        return HoneyduskOptions.shaders() && Minecraft.getInstance().level != null;
    }

    public static String source(String shader, boolean places) throws IOException {
        String source = read(shader + ".fsh").replace("//#frame", read("frame.glsl"));
        return places ? source : source.replace("#extension GL_ARB_separate_shader_objects : require\n", "").replaceAll("layout\\(location = \\d+\\) ", "");
    }

    private static String read(String file) throws IOException {
        try (var input = PostShaders.class.getResourceAsStream("/assets/honeydusk/shaders/post/" + file)) {
            if (input == null) throw new IOException("Missing shader " + file);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static String own(Identifier shader, boolean fragment) {
        if (!fragment || !shader.getNamespace().equals("honeydusk")) return null;
        try {
            String path = shader.getPath();
            if (path.equals("core/sprite")) return Decals.spriteSource(packed("core/particle.fsh"));
            if (path.startsWith("post/") && SHADERS.contains(path.substring(5))) {
                return source(path.substring(5), packed("core/screenquad.vsh").contains("layout(location"));
            }
        } catch (IOException | RuntimeException failure) {
            honeydusk.Honeydusk.LOG.warn("Honeydusk's shader {} could not be made: {}", shader, failure.toString());
        }
        return null;
    }

    private static String packed(String file) throws IOException {
        try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(Identifier.withDefaultNamespace("shaders/" + file)).openAsReader()) {
            var text = new StringBuilder();
            var buffer = new char[4096];
            for (int read; (read = reader.read(buffer)) > 0; ) text.append(buffer, 0, read);
            return text.toString();
        }
    }

    public static String quadSource() throws IOException { return read("quad.vsh"); }

    public static Resource resource(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes));
    }

    private static volatile boolean builtBloom, builtShafts, builtCreases, builtFocus;

    static boolean bloomBuilt() { return builtBloom && !HoneyduskOptions.fastShaders(); }

    static boolean shaftsBuilt() { return builtShafts && !HoneyduskOptions.fastShaders(); }

    static boolean creasesBuilt() { return builtCreases; }

    static boolean focusBuilt() { return builtFocus && !HoneyduskOptions.fastShaders(); }

    public static String chain(boolean fast) {
        boolean bloom = HoneyduskOptions.bloom(), shafts = HoneyduskOptions.lightShafts(), creases = HoneyduskOptions.ambientOcclusion(),
                focus = HoneyduskOptions.depthOfField();
        var json = new StringBuilder("{\"targets\":{");
        var targets = new java.util.ArrayList<String>();
        if (fast) {
            if (creases) targets.addAll(List.of("fa:320:180", "fb:320:180"));
            targets.add("fm:960:540");
        } else {
            if (bloom) targets.addAll(List.of("b0:480:270", "b1:240:135", "b2:120:68", "b3:60:34", "bs:240:135"));
            if (shafts) targets.addAll(List.of("sa:320:180", "sb:320:180"));
            if (creases) targets.addAll(List.of("aa:480:270", "ab:480:270"));
            if (focus) targets.add("df:640:360");
        }
        for (String target : targets) {
            String[] parts = target.split(":");
            json.append('"').append(parts[0]).append("\":{\"width\":").append(parts[1]).append(",\"height\":").append(parts[2]).append(",\"persistent\":true},");
        }
        if (fast) json.setLength(json.length() - 1);
        else json.append('"').append(SCENE).append("\":{\"persistent\":true}");
        json.append("},\"passes\":[");
        String depth = depth("SceneDepth");
        // the cloud map, cell by cell, the shaders take its size from the frame
        String clouds = "{\"sampler_name\":\"Clouds\",\"location\":\"" + CloudShadows.INPUT + "\",\"width\":256,\"height\":256,\"bilinear\":false}";
        CloudShadows.renew();
        String light = ",\"location\":\"" + LightVolume.INPUT + "\",\"width\":" + LightVolume.WIDTH + ",\"height\":" + LightVolume.HEIGHT + ",\"bilinear\":true}";
        if (fast) {
            if (creases) {
                pass(json, "ssao", "fa", frame(), depth);
                pass(json, "aoblur", "fb", "\"BlurConfig\":[{\"name\":\"Dir\",\"type\":\"vec2\",\"value\":[1.0,0.0]}]," + frame(), color("In", "fa"), depth);
                pass(json, "aoblur", "fa", "\"BlurConfig\":[{\"name\":\"Dir\",\"type\":\"vec2\",\"value\":[0.0,1.0]}]," + frame(), color("In", "fb"), depth);
            }
            pass(json, FAST, "fm", frame(), depth, creases ? color("Ao", "fa") : "{\"sampler_name\":\"Ao\"" + light, "{\"sampler_name\":\"Light\"" + light, clouds);
            // the pass writes onto the image it changes, so it reads nothing of that image
            pass(json, FAST_MIX, MAIN, null, color("In", "fm"));
            json.setLength(json.length() - 1);
            return json.append("]}").toString();
        }
        if (bloom) {
            pass(json, "glow", "b0", frame(), color("Scene", MAIN), depth);
            for (int level = 1; level < BLOOM_LEVELS; level++) pass(json, "down", "b" + level, null, color("In", "b" + (level - 1)));
            pass(json, "glowsum", "bs", null, color("Near", "b1"), color("Mid", "b2"), color("Far", "b3"));
        }
        if (shafts) {
            pass(json, "shaftcast", "sb", frame(), color("Scene", MAIN), depth);
            pass(json, "shaftblur", "sa", floats("ShaftConfig", "Step", 1.0f / 144.0f, "Decay", 1.0f) + "," + frame(), color("In", "sb"));
        }
        if (creases) {
            pass(json, "ssao", "aa", frame(), depth);
            pass(json, "aoblur", "ab", "\"BlurConfig\":[{\"name\":\"Dir\",\"type\":\"vec2\",\"value\":[1.0,0.0]}]," + frame(), color("In", "aa"), depth);
            pass(json, "aoblur", "aa", "\"BlurConfig\":[{\"name\":\"Dir\",\"type\":\"vec2\",\"value\":[0.0,1.0]}]," + frame(), color("In", "ab"), depth);
        }
        if (focus) pass(json, "dof", "df", frame(), color("Scene", MAIN));
        pass(json, "composite", MAIN, frame(), color("Scene", SCENE), depth, color("Bloom", bloom ? "bs" : MAIN), color("BloomFine", bloom ? "b0" : MAIN),
                color("Haze", bloom ? "b3" : MAIN), color("Shafts", shafts ? "sa" : MAIN), color("Ao", creases ? "aa" : MAIN), color("Dof", focus ? "df" : MAIN),

                "{\"sampler_name\":\"Light\",\"location\":\"" + LightVolume.INPUT + "\",\"width\":" + LightVolume.WIDTH + ",\"height\":" + LightVolume.HEIGHT
                        + ",\"bilinear\":true}", clouds);
        json.setLength(json.length() - 1);
        builtBloom = bloom;
        builtShafts = shafts;
        builtCreases = creases;
        builtFocus = focus;
        return json.append("]}").toString();
    }

    private static void pass(StringBuilder json, String shader, String output, String uniforms, String... inputs) {
        json.append("{\"vertex_shader\":\"").append(QUAD).append("\",\"fragment_shader\":\"honeydusk:post/").append(shader)
                .append("\",\"inputs\":[").append(String.join(",", inputs)).append("],\"output\":\"").append(output).append('"');
        if (uniforms != null) json.append(",\"uniforms\":{").append(uniforms).append('}');
        json.append("},");
    }

    private static String color(String sampler, String target) {
        return "{\"sampler_name\":\"" + sampler + "\",\"target\":\"" + target + "\",\"bilinear\":true}";
    }

    private static String depth(String sampler) {
        return "{\"sampler_name\":\"" + sampler + "\",\"target\":\"" + MAIN + "\",\"use_depth_buffer\":true}";
    }

    private static String floats(String block, String first, float firstValue, String second, float secondValue) {
        return "\"" + block + "\":[{\"name\":\"" + first + "\",\"type\":\"float\",\"value\":" + firstValue + "},{\"name\":\""
                + second + "\",\"type\":\"float\",\"value\":" + secondValue + "}]";
    }

    private static String frame() {
        var block = new StringBuilder("\"" + FRAME_BLOCK + "\":[");
        for (int slot = 0; slot < ShaderFrame.SLOTS; slot++) {
            block.append("{\"name\":\"Slot").append(slot).append("\",\"type\":\"vec4\",\"value\":[0.0,0.0,0.0,0.0]},");
        }
        block.setLength(block.length() - 1);
        return block.append(']').toString();
    }

    public static boolean sceneCopy(Identifier target) { return target.getNamespace().equals("honeydusk") && target.getPath().equals("scene"); }

    public static void copyScene(com.mojang.blaze3d.pipeline.RenderTarget copy) {
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (copy == null || copy.getColorTexture() == null || main.getColorTexture() == null || copy.width != main.width || copy.height != main.height) return;
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorTexture(), copy.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
    }

    private static PostChain seen, outdated;

    // a chain built before the cloud map was made anew still holds the closed one
    public static boolean usable(PostChain chain) {
        if (CloudShadows.replaced()) outdated = seen;
        seen = chain;
        return chain != outdated;
    }

    public static void prepare() {
        LightVolume.prepare();
        CloudShadows.prepare();
    }

    public interface Pass { Map<String, GpuBuffer> honeydusk$uniforms(); }

    public interface Chain { List<PostPass> honeydusk$passes(); }

    public static boolean shared(GpuBuffer buffer) { return buffer != null && buffer == frameBuffer; }

    public static void feed(PostChain chain) {
        if (!((Object) chain instanceof Chain passes)) return;
        if (frameBuffer == null) {
            frameData = ByteBuffer.allocateDirect(ShaderFrame.SLOTS * 16).order(ByteOrder.nativeOrder());
            frameBuffer = Draw.buffer("Honeydusk frame", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, ShaderFrame.SLOTS * 16);
        }
        FRAME.gather(Minecraft.getInstance());
        frameData.clear();
        FRAME.write(Std140Builder.intoBuffer(frameData));
        frameData.position(0).limit(ShaderFrame.SLOTS * 16);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(frameBuffer.slice(), frameData);
        for (var pass : passes.honeydusk$passes()) {
            if (!((Object) pass instanceof Pass uniforms)) continue;
            var buffers = uniforms.honeydusk$uniforms();
            var own = buffers.get(FRAME_BLOCK);
            if (own != null && own != frameBuffer) {
                own.close();
                buffers.put(FRAME_BLOCK, frameBuffer);
            }
        }
    }
}