package honeydusk.packs.iris.uniforms;

import honeydusk.packs.iris.gl.uniform.UniformHolder;
import honeydusk.packs.iris.gl.uniform.UniformUpdateFrequency;

import java.util.OptionalLong;
import java.util.function.IntSupplier;

/**
 * Implements uniforms relating the system time (as opposed to the world time)
 *
 * @see <a href="https://github.com/IrisShaders/ShaderDoc/blob/master/uniforms.md#system-time">Uniforms: System time</a>
 */
public final class SystemTimeUniforms {
	public static final Timer TIMER = new Timer();
	public static final FrameCounter COUNTER = new FrameCounter();

	/**
	 * Makes system time uniforms available to the given program
	 *
	 * @param uniforms the program to make the uniforms available to
	 */
	public static void addSystemTimeUniforms(UniformHolder uniforms) {
		uniforms.uniform1i(UniformUpdateFrequency.PER_FRAME, "frameCounter", COUNTER)
			.uniform1f(UniformUpdateFrequency.PER_FRAME, "frameTime", TIMER::getLastFrameTime)
			.uniform1f(UniformUpdateFrequency.PER_FRAME, "frameTimeCounter", TIMER::getFrameTimeCounter);
	}

	/**
	 * A simple frame counter. On each frame, it is incremented by 1, and it wraps around every 720720 frames. It starts
	 * at zero and goes from there.
	 */
	public static class FrameCounter implements IntSupplier {
		private int count;

		private FrameCounter() {
			this.count = 0;
		}

		@Override
		public int getAsInt() {
			return count;
		}

		public void beginFrame() {
			count = (count + 1) % 720720;
		}

		public void reset() {
			count = 0;
		}
	}

	/**
	 * Keeps track of the time that the last frame took to render as well as the number of milliseconds since the start
	 * of the first frame to the start of the current frame. Updated at the start of each frame.
	 */
	public static final class Timer {
		private long passedNs;
		private float frameTimeCounter;
		private float lastFrameTime;

		// Disabling this because OptionalLong provides a nice wrapper around (boolean valid, long value)
		@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
		private OptionalLong lastStartTime;

		public Timer() {
			reset();
		}

		public void beginFrame(long frameStartTime) {
			// Track how much time passed since the last time we began rendering a frame.
			// If this is the first frame, then use a value of 0.
			long diffNs = Math.max(0, frameStartTime - lastStartTime.orElse(frameStartTime));
			lastFrameTime = diffNs / 1.0E9F;

			// Advance the time by what the last frame took. It starts over every hour, since a large number causes issues
			// with some shaderpacks.
			passedNs += diffNs;
			if (passedNs >= 3600_000_000_000L) {
				passedNs = 0;
			}
			frameTimeCounter = passedNs / 1.0E9F;

			// Finally, update the "last start time" value.
			lastStartTime = OptionalLong.of(frameStartTime);
		}

		public float getFrameTimeCounter() {
			return frameTimeCounter;
		}

		public float getLastFrameTime() {
			return lastFrameTime;
		}

		public void reset() {
			passedNs = 0;
			frameTimeCounter = 0.0F;
			lastFrameTime = 0.0F;
			lastStartTime = OptionalLong.empty();
		}
	}
}
