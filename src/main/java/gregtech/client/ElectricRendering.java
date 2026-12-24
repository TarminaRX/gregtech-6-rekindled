package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.electric.BatteryItem;
import gregtech.machine.electric.ElectricEngineBlock;
import gregtech.machine.electric.ElectricEngineProcess;
import gregtech.registry.GTElectric;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.function.BiConsumer;

/** Colours electric machines like their material and batteries by their kind, and shows how full those are. */
final class ElectricRendering {
    private static final int MATERIAL_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private ElectricRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == MATERIAL_LAYER ? color : NO_TINT, block));
        GTElectric.engines().forEach(engine -> event.register((state, level, pos, layer) ->
                engineTint(layer, engine.get().color(), state.getValue(ElectricEngineBlock.SETTING)), engine.get()));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == MATERIAL_LAYER ? color : NO_TINT, block));
        GTElectric.engines().forEach(engine -> event.register((stack, layer) -> {
            Integer setting = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(ElectricEngineBlock.SETTING);
            return engineTint(layer, engine.get().color(), setting == null ? ElectricEngineProcess.NORMAL_SETTING : setting);
        }, engine.get()));
    }

    /** Its core goes from blue over green, which is its usual strength, to red. */
    private static int engineTint(int layer, int material, int setting) {
        return OPAQUE | SteamMachineRendering.tint(layer, material, SteamMachineRendering.temperatureColor(setting));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTElectric.machines().map(block -> block.get()).filter(block -> !(block instanceof ElectricEngineBlock))
                .forEach(block -> consumer.accept(block, OPAQUE | block.color()));
        GTElectric.batteries().forEach(battery -> consumer.accept(battery.get().getBlock(), OPAQUE | battery.get().type().color()));
    }

    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTElectric.BATTERY_BOX_MENU.get(), BatteryBoxScreen::new);
    }

    /** The models of batteries choose their bar by this. */
    static void addItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> GTElectric.batteries().map(battery -> battery.get()).forEach(battery ->
                ItemProperties.register(battery, GregTech.id("charge"), (stack, level, holder, seed) -> chargeOf(battery, stack))));
    }

    private static float chargeOf(BatteryItem battery, ItemStack stack) {
        return (float) battery.charge(stack) / battery.type().look().steps();
    }
}
