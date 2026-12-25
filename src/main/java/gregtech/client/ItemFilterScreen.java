package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.extender.ItemFilterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The samples of a filter. */
public final class ItemFilterScreen extends AbstractContainerScreen<ItemFilterMenu> {
    private static final ResourceLocation TEXTURE = GregTech.id("textures/gui/machine/filter.png");
    private static final int SAMPLES_HEIGHT = 125;
    /** Where the picture of the player's inventory begins. */
    private static final int INVENTORY_IN_TEXTURE = 126;
    private static final int INVENTORY_HEIGHT = 96;

    ItemFilterScreen(ItemFilterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageHeight = 222;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, SAMPLES_HEIGHT);
        graphics.blit(TEXTURE, leftPos, topPos + SAMPLES_HEIGHT, 0, INVENTORY_IN_TEXTURE, imageWidth, INVENTORY_HEIGHT);
    }
}
