package honeydusk;

import java.nio.ByteBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.Platform;
import org.lwjgl.system.linux.DynamicLinkLoader;

// the game puts its frames before its workers, but Java on Linux leaves all threads equal. There a worker steps back by itself
public final class Workers {
    private static final int STEPS = 5, LAST = 19;
    private static final int PROCESS = 0;
    private static final long SET;
    private static final int PLACE;

    static {
        long set = 0L;
        int own = 0;
        try {
            if (Platform.get() == Platform.LINUX && Runtime.getRuntime().availableProcessors() > 4) {
                long game = DynamicLinkLoader.dlopen((ByteBuffer) null, DynamicLinkLoader.RTLD_LAZY);
                long get = DynamicLinkLoader.dlsym(game, "getpriority");
                if (get != 0L) {
                    own = JNI.invokeI(PROCESS, (int) ProcessHandle.current().pid(), get);
                    set = DynamicLinkLoader.dlsym(game, "setpriority");
                }
            }
        } catch (Throwable none) {
            set = 0L;
        }
        SET = set;
        // counted from the game itself, a worker that another one has started stands back already
        PLACE = Math.min(LAST, own + STEPS);
    }

    private Workers() {}

    public static void stepBack() { if (SET != 0L) JNI.invokeI(PROCESS, 0, PLACE, SET); }
}
