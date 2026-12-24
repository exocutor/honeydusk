package honeydusk.packs.iris.pbr.mipmap;

import net.minecraft.util.ARGB;

public class ChannelMipmapGenerator extends AbstractMipmapGenerator {
	protected final BlendFunction redFunc;
	protected final BlendFunction greenFunc;
	protected final BlendFunction blueFunc;
	protected final BlendFunction alphaFunc;

	public ChannelMipmapGenerator(BlendFunction redFunc, BlendFunction greenFunc, BlendFunction blueFunc, BlendFunction alphaFunc) {
		this.redFunc = redFunc;
		this.greenFunc = greenFunc;
		this.blueFunc = blueFunc;
		this.alphaFunc = alphaFunc;
	}

	@Override
	public int blend(int c0, int c1, int c2, int c3) {
		return pack(
			alphaFunc.blend(ARGB.alpha(c0), ARGB.alpha(c1), ARGB.alpha(c2), ARGB.alpha(c3)),
			blueFunc.blend(ARGB.blue(c0), ARGB.blue(c1), ARGB.blue(c2), ARGB.blue(c3)),
			greenFunc.blend(ARGB.green(c0), ARGB.green(c1), ARGB.green(c2), ARGB.green(c3)),
			redFunc.blend(ARGB.red(c0), ARGB.red(c1), ARGB.red(c2), ARGB.red(c3)));
	}

	private int pack(int a, int b, int g, int r) {
		return ARGB.color(a, r, g, b);
	}

	public interface BlendFunction {
		int blend(int v0, int v1, int v2, int v3);
	}
}
