package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.locks.ReentrantLock;

// the lock of the land's buffers. Each worker holds it for a moment, but those that wait for it sleep, and a frame in line behind them
// waits until every one of them has been woken. The frame stays awake for its turn and takes it when it next comes free
public final class LandLock extends ReentrantLock {
    private static final long AWAKE_NANOS = 3_000_000L;

    @Override
    public void lock() {
        if (tryLock()) return;
        if (RenderSystem.isOnRenderThread()) {
            long since = System.nanoTime();
            do {
                Thread.onSpinWait();
                if (tryLock()) return;
            } while (System.nanoTime() - since < AWAKE_NANOS);
        }
        super.lock();
    }
}
