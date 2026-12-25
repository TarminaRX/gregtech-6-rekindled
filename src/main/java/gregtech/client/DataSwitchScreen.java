package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.computer.DataSwitchBlock;
import gregtech.machine.computer.DataSwitchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The slots for USB sticks, or the one for a hard drive. */
public final class DataSwitchScreen extends AbstractContainerScreen<DataSwitchMenu> {
    private static final int TEXT_COLOR = 0x404040;

    private final ResourceLocation texture;

    DataSwitchScreen(DataSwitchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        texture = GregTech.id("textures/gui/machine/" + (menu.kind() == DataSwitchBlock.Kind.USB ? "usb_switch" : "hdd_switch") + ".png");
        titleLabelY = 4;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    /** Sticks leave no room for a title. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.kind() == DataSwitchBlock.Kind.HDD) graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT_COLOR, false);
    }
}
