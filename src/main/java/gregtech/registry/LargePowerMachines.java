package gregtech.registry;

import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.power.LargeBoilerBlock;
import gregtech.machine.multiblock.power.LargeBoilerBlockEntity;
import gregtech.machine.multiblock.power.LargeDynamoBlock;
import gregtech.machine.multiblock.power.LargeDynamoBlockEntity;
import gregtech.machine.multiblock.power.LargeGasTurbineBlockEntity;
import gregtech.machine.multiblock.power.LargeHeatExchangerBlock;
import gregtech.machine.multiblock.power.LargeHeatExchangerBlockEntity;
import gregtech.machine.multiblock.power.LargeSteamTurbineBlockEntity;
import gregtech.machine.multiblock.power.LargeTurbineBlock;
import gregtech.recipe.FuelMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Registers large boilers, turbines, dynamos and heat exchangers, with the help of {@link GTMultiblocks}.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class LargePowerMachines {
    private static final List<DeferredBlock<LargeBoilerBlock>> BOILERS =
            all(17201, 17205, "boiler", " Boiler Main Barometer", LargeBoilerBlock::new);
    private static final List<DeferredBlock<LargeTurbineBlock.Steam>> STEAM_TURBINES =
            all(17211, 17214, "steam_turbine", " Steam Turbine Main Housing", LargeTurbineBlock.Steam::new);
    private static final List<DeferredBlock<LargeDynamoBlock>> DYNAMOS =
            all(17221, 17224, "dynamo", " Dynamo Main Housing", LargeDynamoBlock::new);
    private static final List<DeferredBlock<LargeTurbineBlock.Gas>> GAS_TURBINES =
            all(17231, 17234, "gas_turbine", " Gas Turbine Main Housing", LargeTurbineBlock.Gas::new);
    private static final DeferredBlock<LargeHeatExchangerBlock> HEAT_EXCHANGER = GTMultiblocks.main(
            17197, definition -> GTMultiblocks.toPath(definition.displayName()), LargeHeatExchangerBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeBoilerBlockEntity>> BOILER_ENTITY =
            entity("large_boiler", LargeBoilerBlockEntity::new, BOILERS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeSteamTurbineBlockEntity>> STEAM_TURBINE_ENTITY =
            entity("large_steam_turbine", LargeSteamTurbineBlockEntity::new, STEAM_TURBINES);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeDynamoBlockEntity>> DYNAMO_ENTITY =
            entity("large_dynamo", LargeDynamoBlockEntity::new, DYNAMOS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeGasTurbineBlockEntity>> GAS_TURBINE_ENTITY =
            entity("large_gas_turbine", LargeGasTurbineBlockEntity::new, GAS_TURBINES);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeHeatExchangerBlockEntity>> HEAT_EXCHANGER_ENTITY =
            entity("large_heat_exchanger", LargeHeatExchangerBlockEntity::new, List.of(HEAT_EXCHANGER));

    private LargePowerMachines() {}

    /** Loading this class registers its blocks. */
    static void load() {
        ModLoadingContext.get().getActiveContainer().getEventBus().addListener((FMLCommonSetupEvent event) -> {
            FuelMap.GAS.prepare();
            FuelMap.HOT.prepare();
        });
    }

    public static List<DeferredBlock<LargeBoilerBlock>> boilers() {
        return BOILERS;
    }

    public static List<DeferredBlock<LargeTurbineBlock.Steam>> steamTurbines() {
        return STEAM_TURBINES;
    }

    public static List<DeferredBlock<LargeTurbineBlock.Gas>> gasTurbines() {
        return GAS_TURBINES;
    }

    public static List<DeferredBlock<LargeDynamoBlock>> dynamos() {
        return DYNAMOS;
    }

    public static DeferredBlock<LargeHeatExchangerBlock> heatExchanger() {
        return HEAT_EXCHANGER;
    }

    /** Those of one kind, which differ in the material that their names start with. */
    private static <T extends MachineBlock> List<DeferredBlock<T>> all(
            int first, int last, String kind, String nameEnd, Function<MachineDefinition, T> factory) {
        return IntStream.rangeClosed(first, last).mapToObj(number -> GTMultiblocks.main(number, definition -> {
            String name = definition.displayName();
            if (!name.endsWith(nameEnd)) throw new IllegalStateException(name + " is not a " + kind);
            return kind + "/" + GTMultiblocks.toPath(name.substring(0, name.length() - nameEnd.length()));
        }, factory)).toList();
    }

    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> entity(
            String name, BlockEntityType.BlockEntitySupplier<T> factory, List<? extends DeferredBlock<?>> blocks) {
        return GTMultiblocks.BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder
                .of(factory, blocks.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    }

    static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, BOILER_ENTITY.get(), LargeBoilerBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, DYNAMO_ENTITY.get(), LargeDynamoBlockEntity::energyReceiver);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BOILER_ENTITY.get(), LargeBoilerBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, STEAM_TURBINE_ENTITY.get(), LargeSteamTurbineBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, GAS_TURBINE_ENTITY.get(), LargeGasTurbineBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HEAT_EXCHANGER_ENTITY.get(), LargeHeatExchangerBlockEntity::fluidAccess);
    }
}
