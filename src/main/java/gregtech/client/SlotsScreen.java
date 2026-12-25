package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.storage.SlotsMenu;
import gregtech.machine.storage.SlotsMenu.Layout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Chests, safes, drawers and garbage bins. Only chests have room for all of the text. */
public final class SlotsScreen extends AbstractContainerScreen<SlotsMenu> {
    private static final int TEXT_COLOR = 0x404040;
    private static final int BELOW_PLAYER_INVENTORY = 83;

    private final ResourceLocation texture;

    SlotsScreen(SlotsMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        texture = GregTech.id("textures/gui/chest/" + menu.layout().picture() + ".png");
        imageHeight = menu.layout().playerInventoryY() + BELOW_PLAYER_INVENTORY;
        titleLabelY = menu.layout() == Layout.CHEST ? 6 : 4;
        inventoryLabelY = imageHeight - 94;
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

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.layout() == Layout.CHEST) super.renderLabels(graphics, mouseX, mouseY);
        else if (menu.layout() != Layout.DRAWER) graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT_COLOR, false);
    }
}
