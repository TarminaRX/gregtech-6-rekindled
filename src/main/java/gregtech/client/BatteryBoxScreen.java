package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.electric.BatteryBoxMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The slots of a battery box. The large one has no room for its name. */
public final class BatteryBoxScreen extends AbstractContainerScreen<BatteryBoxMenu> {
    private static final int TEXT_COLOR = 0x404040;
    private static final int SLOTS_OF_LARGE_BOXES = 16;

    private final ResourceLocation texture;

    BatteryBoxScreen(BatteryBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        texture = GregTech.id("textures/gui/chest/" + menu.batterySlots() + ".png");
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

    /** The original shows no label for the player's inventory. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.batterySlots() < SLOTS_OF_LARGE_BOXES) graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT_COLOR, false);
    }
}
