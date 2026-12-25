package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.hopper.HopperMenu;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.function.BiConsumer;

/** Colours item pipes, hoppers, pumps and the ends of pipelines like their material, and has the screen of hoppers. */
final class TransportRendering {
    private static final int MATERIAL_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private TransportRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == MATERIAL_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == MATERIAL_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTItemPipes.pipes().forEach(pipe -> consumer.accept(pipe.get(), OPAQUE | pipe.get().type().color()));
        GTHoppers.hoppers().forEach(hopper -> consumer.accept(hopper.get(), OPAQUE | hopper.get().color()));
        GTPipelines.machines().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
    }

    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTHoppers.MENU.get(), HopperScreen::new);
    }

    /** There is a picture for every number of slots. Those with four rows have no room for a name. */
    private static final class HopperScreen extends AbstractContainerScreen<HopperMenu> {
        private static final int TEXT_COLOR = 0x404040;
        private static final int WITHOUT_ROOM = 16;
        private static final int MOST_WITH_NAME = 27;

        private final ResourceLocation texture;

        private HopperScreen(HopperMenu menu, Inventory playerInventory, Component title) {
            super(menu, playerInventory, title);
            texture = GregTech.id("textures/gui/chest/" + menu.hopperSlots() + ".png");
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
            if (menu.hopperSlots() == WITHOUT_ROOM || menu.hopperSlots() > MOST_WITH_NAME) return;
            graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT_COLOR, false);
        }
    }
}
