package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.sensor.ScannerItem;
import gregtech.registry.GTComputers;
import gregtech.registry.GTSensors;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.function.BiConsumer;

/** Shows the numbers on sensors, colours the advanced button and the data switches, and knows the screen of the latter. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class SensorRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private SensorRendering() {}

    @SubscribeEvent
    static void addRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTSensors.SENSOR_ENTITY.get(), context -> new SensorRenderer());
    }

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        consumer.accept(GTSensors.BUTTON.get(), OPAQUE | GTSensors.BUTTON.get().definition().parameters().getInt("gt.color"));
        GTComputers.switches().forEach(port -> consumer.accept(port.get(), OPAQUE | port.get().definition().parameters().getInt("gt.color")));
    }

    @SubscribeEvent
    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTComputers.DATA_SWITCH_MENU.get(), DataSwitchScreen::new);
    }

    /** The model of the scanner chooses its battery by this. */
    @SubscribeEvent
    static void addItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(GTSensors.SCANNER.get(), GregTech.id("charge"),
                (stack, level, holder, seed) -> (float) GTSensors.SCANNER.get().charge(stack) / ScannerItem.CHARGES));
    }
}
