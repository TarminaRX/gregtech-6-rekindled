package gregtech.client;

import gregtech.machine.basic.BasicMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The screen of all basic machines. Only the background and the slots differ between them. */
public final class BasicMachineScreen extends AbstractContainerScreen<BasicMachineMenu> {
    private static final int TEXT_COLOR = 0x404040;
    private static final int ARROW_X = 78;
    private static final int ARROW_Y = 24;
    private static final int ARROW_WIDTH = 20;
    private static final int ARROW_HEIGHT = 18;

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
        graphics.blit(menu.machineType().screenTexture(), leftPos, topPos, 0, 0, imageWidth, imageHeight);
        graphics.blit(menu.machineType().screenTexture(), leftPos + ARROW_X, topPos + ARROW_Y,
                imageWidth, 0, arrowWidth(menu.progress()), ARROW_HEIGHT);
    }

    /** Any progress shows at least one pixel, and only a finished job shows all of them. */
    private static int arrowWidth(int progress) {
        if (progress <= 0) return 0;
        if (progress >= BasicMachineMenu.FULL_PROGRESS) return ARROW_WIDTH;
        return 1 + progress * (ARROW_WIDTH - 1) / BasicMachineMenu.FULL_PROGRESS;
    }

    /** The original shows no label for the player's inventory. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT_COLOR, false);
    }
}
