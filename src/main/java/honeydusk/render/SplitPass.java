package honeydusk.render;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.lwjgl.PointerBuffer;

// a pass that can be left for work of another kind and entered again where it stood
public final class SplitPass implements RenderPass {
    private final CommandEncoder encoder;
    private final RenderPassDescriptor descriptor;
    private RenderPass pass;
    private final Map<String, Consumer<RenderPass>> uniforms = new LinkedHashMap<>();
    private final List<Supplier<String>> groups = new ArrayList<>();

    public SplitPass(CommandEncoder encoder, RenderPassDescriptor descriptor, RenderPass pass) {
        this.encoder = encoder;
        this.descriptor = descriptor;
        this.pass = pass;
    }

    public GpuTextureView attachment(int index) { return descriptor.attachments().get(index).textureView(); }

    public void leave() {
        for (int open = 0; open < groups.size(); open++) pass.popDebugGroup();
        pass.close();
        pass = null;
    }

    // what was bound by name is bound again, a pipeline and its buffers are set by whoever draws next
    public void enter() {
        var again = RenderPassDescriptor.builder(descriptor.label(), descriptor.layout());
        for (var attachment : descriptor.attachments()) again.withAttachment(attachment.textureView());
        pass = encoder.createRenderPass(again.build(descriptor.renderArea()));
        for (var group : groups) pass.pushDebugGroup(group);
        for (var uniform : uniforms.values()) uniform.accept(pass);
    }

    @Override public void close() { if (pass != null) pass.close(); }

    @Override public RenderPassLayout layout() { return descriptor.layout(); }

    @Override public RenderPassLayout.Subpass activeSubpass() { return pass.activeSubpass(); }

    @Override public void nextSubpass() { pass.nextSubpass(); }

    @Override public void pushDebugGroup(Supplier<String> label) {
        groups.add(label);
        pass.pushDebugGroup(label);
    }

    @Override public void popDebugGroup() {
        if (!groups.isEmpty()) groups.removeLast();
        pass.popDebugGroup();
    }

    @Override public void writeTimestamp(GpuQueryPool pool, int index) { pass.writeTimestamp(pool, index); }

    @Override public void setPipeline(CompiledRenderPipeline pipeline) { pass.setPipeline(pipeline); }

    private void bind(String name, Consumer<RenderPass> uniform) {
        uniforms.put(name, uniform);
        uniform.accept(pass);
    }

    @Override public void setUniform(String name, GpuTextureView view) { bind(name, to -> to.setUniform(name, view)); }

    @Override public void setUniform(String name, GpuTextureView view, GpuSampler sampler) { bind(name, to -> to.setUniform(name, view, sampler)); }

    @Override public void setUniform(String name, GpuBuffer value) { bind(name, to -> to.setUniform(name, value)); }

    @Override public void setUniform(String name, GpuBufferSlice value) { bind(name, to -> to.setUniform(name, value)); }

    @Override public void pushConstants(ByteBuffer value) { pass.pushConstants(value); }

    @Override public void setViewport(int x, int y, int width, int height) { pass.setViewport(x, y, width, height); }

    @Override public void enableScissor(int x, int y, int width, int height) { pass.enableScissor(x, y, width, height); }

    @Override public void disableScissor() { pass.disableScissor(); }

    @Override public void setVertexBuffer(int slot, GpuBufferSlice buffer) { pass.setVertexBuffer(slot, buffer); }

    @Override public void setIndexBuffer(GpuBuffer buffer, IndexType type) { pass.setIndexBuffer(buffer, type); }

    @Override public void drawIndexed(int indices, int instances, int firstIndex, int vertexOffset, int firstInstance) {
        pass.drawIndexed(indices, instances, firstIndex, vertexOffset, firstInstance);
    }

    @Override public void multiDrawIndexed(IntBuffer parameters, int instances, int firstInstance, int draws) {
        pass.multiDrawIndexed(parameters, instances, firstInstance, draws);
    }

    @Override public void multiDrawIndexed(PointerBuffer firstIndices, IntBuffer counts, IntBuffer vertexOffsets, int draws) {
        pass.multiDrawIndexed(firstIndices, counts, vertexOffsets, draws);
    }

    @Override public void drawIndexedIndirect(GpuBufferSlice commands, int draws) { pass.drawIndexedIndirect(commands, draws); }

    @Override public <T> void drawMultipleIndexed(Collection<RenderPass.Draw<T>> draws, Collection<String> dynamicUniforms, T argument) {
        pass.drawMultipleIndexed(draws, dynamicUniforms, argument);
    }

    @Override public void draw(int vertices, int instances, int firstVertex, int firstInstance) { pass.draw(vertices, instances, firstVertex, firstInstance); }

    @Override public void multiDraw(IntBuffer parameters, int instances, int firstInstance, int draws) {
        pass.multiDraw(parameters, instances, firstInstance, draws);
    }

    @Override public void multiDraw(IntBuffer firstVertices, IntBuffer counts, int draws) { pass.multiDraw(firstVertices, counts, draws); }

    @Override public void drawIndirect(GpuBufferSlice commands, int draws) { pass.drawIndirect(commands, draws); }
}
