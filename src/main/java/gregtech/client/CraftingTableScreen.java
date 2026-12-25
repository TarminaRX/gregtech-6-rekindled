package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.storage.table.CraftingTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** The top of a crafting table. What a blueprint still needs shines through. */
public final class CraftingTableScreen extends AbstractContainerScreen<CraftingTableMenu> {
    private static final int GRID_SIZE = 9;
    private static final int ITEM_SIZE = 16;
    /** The grey of an empty slot, half transparent. */
    private static final int VEIL = 0x808B8B8B;
    private static final Map<Integer, String> HINTS = Map.of(CraftingTableMenu.PLAN, "plan", CraftingTableMenu.OUTBOX, "outbox",
            CraftingTableMenu.PARKED, "parked", CraftingTableMenu.FLUSH, "flush", CraftingTableMenu.TIDY_UP, "tidy_up");

    private final ResourceLocation texture;

    CraftingTableScreen(CraftingTableMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        texture = GregTech.id("textures/gui/machine/" + (menu.isCharging() ? "charging" : "advanced") + "_crafting_table.png");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty()) return;
        String hint = HINTS.get(hoveredSlot.index);
        if (hint != null) graphics.renderTooltip(font, Component.translatable("tooltip.gregtech.container.table." + hint), mouseX, mouseY);
        for (int place = 0; place < GRID_SIZE; place++) {
            if (menu.gridSlot(place) == hoveredSlot && !menu.ghost(place).isEmpty()) graphics.renderTooltip(font, menu.ghost(place), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int place = 0; place < GRID_SIZE; place++) {
            Slot slot = menu.gridSlot(place);
            ItemStack ghost = menu.ghost(place);
            if (slot.hasItem() || ghost.isEmpty()) continue;
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            graphics.renderFakeItem(ghost, x, y);
            graphics.fill(RenderType.guiGhostRecipeOverlay(), x, y, x + ITEM_SIZE, y + ITEM_SIZE, VEIL);
        }
    }

    /** There is no room for any text. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}
}
