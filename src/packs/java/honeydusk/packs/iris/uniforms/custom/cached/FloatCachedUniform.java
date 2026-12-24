package honeydusk.packs.iris.uniforms.custom.cached;

import honeydusk.packs.stareval.function.FunctionReturn;
import honeydusk.packs.stareval.function.Type;
import honeydusk.packs.iris.gl.IrisRenderSystem;
import honeydusk.packs.iris.gl.uniform.FloatSupplier;
import honeydusk.packs.iris.gl.uniform.UniformUpdateFrequency;

public class FloatCachedUniform extends CachedUniform {

	final private FloatSupplier supplier;
	private float cached;

	public FloatCachedUniform(String name, UniformUpdateFrequency updateFrequency, FloatSupplier supplier) {
		super(name, updateFrequency);
		this.supplier = supplier;
	}

	@Override
	protected boolean doUpdate() {
		float prev = this.cached;
		this.cached = this.supplier.getAsFloat();
		return prev != cached;
	}

	@Override
	public void push(int location) {
		IrisRenderSystem.uniform1f(location, this.cached);
	}

	@Override
	public void writeTo(FunctionReturn functionReturn) {
		functionReturn.floatReturn = this.cached;
	}

	@Override
	public Type getType() {
		return Type.Float;
	}
}
