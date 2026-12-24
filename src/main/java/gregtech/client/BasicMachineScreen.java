package gregtech.client;

import gregtech.machine.basic.BasicMachineMenu;
import gregtech.recipe.RecipeMapSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The screen of all basic machines. Only the background and the slots differ between them. */
public final class BasicMachineScreen extends AbstractContainerScreen<BasicMachineMenu> {
    private static final int TEXT_COLOR = 0x404040;
    private static final int BAR_X = 78;
    private static final int BAR_Y = 24;
    private static final int BAR_WIDTH = 20;
    private static final int BAR_HEIGHT = 18;

    BasicMachineScreen(BasicMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        titleLabelY = 4;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ResourceLocation texture = menu.machineBlock().screenTexture();
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.progress() >= 0) drawProgress(graphics, texture, menu.machineBlock().type().recipes().settings());
    }

    private void drawProgress(GuiGraphics graphics, ResourceLocation texture, RecipeMapSettings settings) {
        int direction = settings.progressBarDirection();
        boolean isHorizontal = direction % 4 < 2;
        int length = isHorizontal ? BAR_WIDTH : BAR_HEIGHT;
        int filled = filledLength(menu.progress(), length, settings.progressBarAmount());
        if (direction >= 4) filled = length - filled;
        // Bars that move left or up start at their far end.
        int start = direction % 2 == 0 ? 0 : length - filled;
        int x = isHorizontal ? start : 0;
        int y = isHorizontal ? 0 : start;
        graphics.blit(texture, leftPos + BAR_X + x, topPos + BAR_Y + y, imageWidth + x, y,
                isHorizontal ? filled : BAR_WIDTH, isHorizontal ? BAR_HEIGHT : filled);
    }

    /** Any progress shows at least one pixel, and only a finished job shows all of them. */
    private static int filledLength(int progress, int length, int repetitions) {
        if (progress <= 0) return 0;
        int all = length * repetitions;
        int filled = progress >= BasicMachineMenu.FULL_PROGRESS ? all : 1 + (int) ((long) progress * (all - 1) / BasicMachineMenu.FULL_PROGRESS);
        return filled % (length + 1);
    }

    /** The original shows no label for the player's inventory. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT_COLOR, false);
    }
}
