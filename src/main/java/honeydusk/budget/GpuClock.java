package honeydusk.budget;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuQueryPool;

// moments by the graphics card's own clock, written into its line of work and read once it has come past them
final class GpuClock {
    private final GpuQueryPool pool;
    private final double period;

    GpuClock(int size) {
        var device = RenderSystem.getDevice();
        pool = device.createTimestampQueryPool(size);
        period = device.getDeviceInfo().timestampPeriod();
    }

    void write(int index) { RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, index); }

    // nanoseconds, or below zero while the card has not come that far
    long read(int index) {
        var value = pool.getValue(index);
        return value.isPresent() ? (long) (value.getAsLong() * period) : -1L;
    }

    void close() { pool.close(); }
}
