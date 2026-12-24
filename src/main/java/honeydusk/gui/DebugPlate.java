package honeydusk.gui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugCustomRenderer;
import net.minecraft.client.gui.components.debug.DebugGroup;

// the mod's lines on the F3 screen as a group of their own, the first of them in running colours
public final class DebugPlate implements DebugCustomRenderer {
    public static final DebugGroup GROUP = DebugGroup.Builder.titleless().withAccentColor(0xFFB52E).build();
    private static final int LINE = 9, TEXT = 0xFFE0E0E0;

    private final List<String> lines = DebugInfo.lines();

    @Override
    public void extract(GuiGraphicsExtractor graphics, int left, int top, DebugColumn.Side side) {
        var font = Minecraft.getInstance().font;
        int y = top;
        for (String line : lines) {
            if (line.startsWith(DebugInfo.SHIMMER)) Shimmer.line(graphics, font, line.substring(DebugInfo.SHIMMER.length()), left, y, false);
            else graphics.text(font, line, left, y, TEXT, false);
            y += LINE;
        }
    }

    @Override
    public int height() { return lines.size() * LINE; }

    @Override
    public int width(int groupWidth) {
        var font = Minecraft.getInstance().font;
        int wide = 0;
        for (String line : lines) wide = Math.max(wide, font.width(line));
        return wide;
    }
}
