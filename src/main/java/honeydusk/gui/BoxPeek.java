package honeydusk.gui;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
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
        return new BoxPeek(stack, dye == null ? PLAIN : 0xFF000000 | dye.getTextureDiffuseColor());
    }

    @Override
    public int getHeight(Font font) { return DOWN * CELL + 8; }

    @Override
    public int getWidth(Font font) { return ACROSS * CELL + 4; }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        int right = x + ACROSS * CELL + 4, bottom = y + DOWN * CELL + 5;
        // the ground: the box's colour, darker at its rim
        graphics.fill(x, y + 1, right, bottom, shade(ground, 0.45f));
        graphics.fill(x + 1, y + 2, right - 1, bottom - 1, shade(ground, 0.8f));
        for (int slot = 0; slot < held.size(); slot++) {
            int left = x + 2 + slot % ACROSS * CELL, top = y + 3 + slot / ACROSS * CELL;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, left, top, CELL, CELL);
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
