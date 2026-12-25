package gregtech.client;

import gregtech.GregTech;
import gregtech.book.BookText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Opens the books of the original in the book screen of Minecraft. It shows as many pages as a book has, also more than
 * a written book of Minecraft may have.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class BookReading {
    private BookReading() {}

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        BookText.setReader(BookReading::open);
    }

    /** The text of the original, or what a player wrote, which Minecraft knows how to show. */
    private static void open(ItemStack stack) {
        BookViewScreen.BookAccess access = BookViewScreen.BookAccess.fromItem(stack);
        if (access != null) Minecraft.getInstance().setScreen(new BookViewScreen(access));
    }
}
