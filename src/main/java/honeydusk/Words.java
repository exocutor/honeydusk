package honeydusk;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;

public final class Words {
    private static Map<String, String> english, chosen = Map.of();
    private static String language;

    private Words() {}

    public static String say(String key) {
        String words = find(key);
        return words != null ? words : key;
    }

    public static String find(String key) {
        var game = Minecraft.getInstance();
        String set = game == null || game.getLanguageManager() == null ? "en_us" : game.getLanguageManager().getSelected();
        if (english == null) english = read("en_us");
        if (!set.equals(language)) {
            language = set;
            chosen = set.equals("en_us") || !set.matches("[a-z0-9_]+") ? english : read(set);
        }
        String words = chosen.get(key);
        return words != null ? words : english.get(key);
    }

    private static Map<String, String> read(String name) {
        try (var stream = Words.class.getResourceAsStream("/assets/honeydusk/lang/" + name + ".json")) {
            if (stream == null) return Map.of();
            var lines = new HashMap<String, String>();
            for (var line : new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class).entrySet()) {
                lines.put(line.getKey(), line.getValue().getAsString());
            }
            return lines;
        } catch (IOException | RuntimeException unreadable) {
            return Map.of();
        }
    }
}