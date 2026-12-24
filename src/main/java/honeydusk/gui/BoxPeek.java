package honeydusk.gui;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;

public final class BoxPeek implements ClientTooltipComponent {
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final int ACROSS = 9, DOWN = 3, CELL = 18;
    // a box that was never dyed is the colour of a shulker's shell
    private static final int PLAIN = 0xFF956794;
    // the dyes' own colours, white first and black last
    private static final int[] DYES = {0xFFF9FFFE, 0xFFF9801D, 0xFFC74EBD, 0xFF3AB3DA, 0xFFFED83D, 0xFF80C71F, 0xFFF38BAA, 0xFF474F52,
            0xFF9D9D97, 0xFF169C9C, 0xFF8932B8, 0xFF3C44AA, 0xFF835432, 0xFF5E7C16, 0xFFB02E26, 0xFF1D1D21};

    private final NonNullList<ItemStack> held = NonNullList.withSize(ACROSS * DOWN, ItemStack.EMPTY);
    private final int ground;

    private BoxPeek(ItemStack box, int ground) {
        box.get(DataComponents.CONTAINER).copyInto(held);
        this.ground = ground;
    }

    public static boolean on() { return HoneyduskOptions.shulkerPeek(); }

    public static BoxPeek of(ItemStack stack) {
        if (!on() || !(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof ShulkerBoxBlock box)) return null;
        var contents = stack.get(DataComponents.CONTAINER);
        if (contents == null || !contents.nonEmptyItems().iterator().hasNext()) return null;
        var dye = box.getColor();
        return new BoxPeek(stack, dye == null ? PLAIN : DYES[dye.getId()]);
    }

    @Override
    public int getHeight(Font font) { return DOWN * CELL + 8; }

    @Override
    public int getWidth(Font font) { return ACROSS * CELL + 4; }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        int right = x + ACROSS * CELL + 4, bottom = y + DOWN * CELL + 5;
        // the ground: a plate of the box's colour
        Plate.tinted(graphics, x, y + 1, right, bottom, shade(ground, 0.8f), shade(ground, 0.4f), 2);
        for (int slot = 0; slot < held.size(); slot++) {
            int left = x + 2 + slot % ACROSS * CELL, top = y + 3 + slot / ACROSS * CELL;
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, left, top, CELL, CELL);
            var stack = held.get(slot);
            if (stack.isEmpty()) continue;
            graphics.item(stack, left + 1, top + 1);
            graphics.itemDecorations(font, stack, left + 1, top + 1);
        }
    }

    private static int shade(int color, float by) {
        int r = Math.round((color >> 16 & 255) * by), g = Math.round((color >> 8 & 255) * by), b = Math.round((color & 255) * by);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
