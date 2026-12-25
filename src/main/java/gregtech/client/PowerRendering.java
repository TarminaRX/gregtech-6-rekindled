package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.Activity;
import gregtech.machine.electric.BatteryBoxBlock;
import gregtech.machine.electric.ElectricEngineBlock;
import gregtech.machine.electric.ElectricEngineProcess;
import gregtech.machine.electric.PowerCellBlock;
import gregtech.machine.electric.PowerCellType;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTPowerItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.stream.Stream;

/** Colours flux machines, crystal chargers and the like by their material, and power cells by what is in them and how much. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class PowerRendering {
    private static final int MATERIAL_LAYER = 0;
    private static final int ZPM_LAYER = 1;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;
    /** What the original gives a ZPM that sits in a decharger. */
    private static final int ACTIVE_ZPM = 0xFFFFDD00;
    private static final int EMPTY_ZPM = 0xFF804000;

    private PowerRendering() {}

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        machines().forEach(block -> event.register((state, level, pos, layer) -> layer == MATERIAL_LAYER ? OPAQUE | block.get().color() : NO_TINT, block.get()));
        // These replace the ones above.
        GTPowerItems.dechargers().forEach(block -> event.register((state, level, pos, layer) -> switch (layer) {
            case MATERIAL_LAYER -> OPAQUE | block.get().color();
            case ZPM_LAYER -> state.getValue(BatteryBoxBlock.ACTIVITY) == Activity.NONE ? EMPTY_ZPM : ACTIVE_ZPM;
            default -> NO_TINT;
        }, block.get()));
        GTFluxMachines.engines().forEach(engine -> event.register((state, level, pos, layer) ->
                engineTint(layer, engine.get().color(), state.getValue(ElectricEngineBlock.SETTING)), engine.get()));
        GTPowerItems.cells().map(cell -> cell.get()).forEach(cell -> event.register((state, level, pos, layer) ->
                layer == MATERIAL_LAYER ? OPAQUE | cell.type().colorAt(state.getValue(PowerCellBlock.CHARGE)) : NO_TINT, cell.getBlock()));
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        machines().forEach(block -> event.register((stack, layer) -> layer == MATERIAL_LAYER ? OPAQUE | block.get().color() : NO_TINT, block.get()));
        GTFluxMachines.engines().forEach(engine -> event.register((stack, layer) -> {
            Integer setting = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(ElectricEngineBlock.SETTING);
            return engineTint(layer, engine.get().color(), setting == null ? ElectricEngineProcess.NORMAL_SETTING : setting);
        }, engine.get()));
        GTPowerItems.cells().map(cell -> cell.get()).forEach(cell -> event.register((stack, layer) ->
                layer == MATERIAL_LAYER ? OPAQUE | cell.type().colorAt(cell.charge(stack)) : NO_TINT, cell));
    }

    private static Stream<DeferredBlock<? extends MachineBlock>> machines() {
        return Stream.concat(GTFluxMachines.machines(), GTPowerItems.machines());
    }

    /** Its core goes from blue over green, which is its usual strength, to red. */
    private static int engineTint(int layer, int material, int setting) {
        return OPAQUE | SteamMachineRendering.tint(layer, material, SteamMachineRendering.temperatureColor(setting));
    }

    /** The models of power cells choose how much they glow by this. */
    @SubscribeEvent
    static void addItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> GTPowerItems.cells().map(cell -> cell.get()).forEach(cell -> ItemProperties.register(cell, GregTech.id("charge"),
                (stack, level, holder, seed) -> (float) cell.charge(stack) / PowerCellType.STEPS)));
    }
}
