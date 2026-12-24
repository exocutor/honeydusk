package honeydusk.packs.iris.mixinterface;

public interface RenderTargetInterface {
	default void iris$bindFramebuffer() {
		throw new AssertionError("Impossible to access.");
	}
}
