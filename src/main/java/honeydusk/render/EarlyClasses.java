package honeydusk.render;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

// a first rocket or a first particle asks for many classes in one frame. They are read and checked while the game loads, on a thread
// of their own, and none of them is started before the game does it
public final class EarlyClasses {
    private static final String LIST = "/assets/honeydusk/early-classes.txt";
    private static boolean begun;

    private EarlyClasses() {}

    public static void begin() {
        if (begun) return;
        begun = true;
        var thread = new Thread(EarlyClasses::read, "Honeydusk early classes");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static void read() {
        var loader = EarlyClasses.class.getClassLoader();
        try (var list = EarlyClasses.class.getResourceAsStream(LIST)) {
            if (list == null) return;
            var names = new BufferedReader(new InputStreamReader(list, StandardCharsets.UTF_8));
            for (String name; (name = names.readLine()) != null; ) {
                try {
                    // asking for the constructors has the class checked, which costs more than reading it
                    Class.forName(name, false, loader).getDeclaredConstructors();
                } catch (ClassNotFoundException | RuntimeException | Error absent) {
                    // not every version has every class, and one that cannot be read tells so where it is used
                }
            }
        } catch (IOException ignored) {
            // the classes come when they are first used
        }
    }
}
