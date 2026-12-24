package honeydusk.packs.iris.uniforms.custom.cached;

import honeydusk.packs.stareval.function.FunctionReturn;
import honeydusk.packs.stareval.function.Type;
import honeydusk.packs.iris.gl.uniform.UniformUpdateFrequency;

import java.util.function.BooleanSupplier;
import org.lwjgl.opengl.GL20C;

public class BooleanCachedUniform extends CachedUniform {

	final private BooleanSupplier supplier;
	private boolean cached;

	public BooleanCachedUniform(String name, UniformUpdateFrequency updateFrequency, BooleanSupplier supplier) {
		super(name, updateFrequency);
		this.supplier = supplier;
	}

	@Override
	protected boolean doUpdate() {
		boolean prev = this.cached;
		this.cached = this.supplier.getAsBoolean();
		return prev != cached;
	}

	@Override
	public void push(int location) {
		GL20C.glUniform1i(location, this.cached ? 1 : 0);
	}

	@Override
	public void writeTo(FunctionReturn functionReturn) {
		functionReturn.booleanReturn = this.cached;
	}

	@Override
	public Type getType() {
		return Type.Boolean;
	}
}
