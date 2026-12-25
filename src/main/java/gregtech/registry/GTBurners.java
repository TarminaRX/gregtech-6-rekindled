package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.autotool.AutoHammerBlock;
import gregtech.machine.autotool.AutoHammerBlockEntity;
import gregtech.machine.autotool.AutoIgniterBlock;
import gregtech.machine.autotool.AutoIgniterBlockEntity;
import gregtech.machine.burningbox.FluidBurningBoxBlock;
import gregtech.machine.burningbox.FluidBurningBoxBlockEntity;
import gregtech.machine.burningbox.FluidizedBedBlock;
import gregtech.machine.burningbox.FluidizedBedBlockEntity;
import gregtech.machine.fuel.DieselEngineBlock;
import gregtech.machine.fuel.DieselEngineBlockEntity;
import gregtech.machine.fuel.FuelConverterBlockEntity;
import gregtech.machine.fuel.HeatExchangerBlock;
import gregtech.machine.fuel.HeatExchangerBlockEntity;
import gregtech.recipe.FluidizedBedFuels;
import gregtech.recipe.FuelMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers everything that burns more than plain solid fuel: burning boxes for liquids, gas and fluidized beds, heat
 * exchangers and diesel engines, and the automatic hammers and igniters that go with them.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTBurners {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final List<DeferredBlock<FluidBurningBoxBlock>> LIQUID_BOXES = registerAll(
            "MultiTileEntityGeneratorLiquid", "burning_box/liquid", machine -> new FluidBurningBoxBlock(machine, false));
    private static final List<DeferredBlock<FluidBurningBoxBlock>> GAS_BOXES = registerAll(
            "MultiTileEntityGeneratorGas", "burning_box/gas", machine -> new FluidBurningBoxBlock(machine, true));
    private static final List<DeferredBlock<FluidizedBedBlock>> FLUIDIZED_BEDS = registerAll(
            "MultiTileEntityGeneratorFluidBed", "burning_box/fluidized_bed", FluidizedBedBlock::new);
    private static final List<DeferredBlock<HeatExchangerBlock>> HEAT_EXCHANGERS = registerAll(
            "MultiTileEntityGeneratorHotFluid", "heat_exchanger", HeatExchangerBlock::new);
    private static final List<DeferredBlock<DieselEngineBlock>> DIESEL_ENGINES = registerAll(
            "MultiTileEntityMotorLiquid", "diesel_engine", DieselEngineBlock::new);
    private static final List<DeferredBlock<AutoHammerBlock>> HAMMERS = registerAll(
            "MultiTileEntityAutoToolHammer", "automatic_hammer", AutoHammerBlock::new);
    private static final List<DeferredBlock<AutoIgniterBlock>> IGNITERS = registerAll(
            "MultiTileEntityAutoToolIgniter", "automatic_igniter", AutoIgniterBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidBurningBoxBlockEntity>> FLUID_BURNING_BOX_ENTITY =
            BLOCK_ENTITIES.register("fluid_burning_box", () -> BlockEntityType.Builder
                    .of(FluidBurningBoxBlockEntity::create, toArray(Stream.concat(LIQUID_BOXES.stream(), GAS_BOXES.stream()).toList())).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidizedBedBlockEntity>> FLUIDIZED_BED_ENTITY =
            BLOCK_ENTITIES.register("fluidized_bed", () -> BlockEntityType.Builder
                    .of(FluidizedBedBlockEntity::new, toArray(FLUIDIZED_BEDS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeatExchangerBlockEntity>> HEAT_EXCHANGER_ENTITY =
            BLOCK_ENTITIES.register("heat_exchanger", () -> BlockEntityType.Builder
                    .of(HeatExchangerBlockEntity::new, toArray(HEAT_EXCHANGERS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DieselEngineBlockEntity>> DIESEL_ENGINE_ENTITY =
            BLOCK_ENTITIES.register("diesel_engine", () -> BlockEntityType.Builder
                    .of(DieselEngineBlockEntity::new, toArray(DIESEL_ENGINES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoHammerBlockEntity>> AUTOMATIC_HAMMER_ENTITY =
            BLOCK_ENTITIES.register("automatic_hammer", () -> BlockEntityType.Builder
                    .of(AutoHammerBlockEntity::new, toArray(HAMMERS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoIgniterBlockEntity>> AUTOMATIC_IGNITER_ENTITY =
            BLOCK_ENTITIES.register("automatic_igniter", () -> BlockEntityType.Builder
                    .of(AutoIgniterBlockEntity::new, toArray(IGNITERS)).build(null));

    static {
        registerTab("heat_exchangers", HEAT_EXCHANGERS);
        registerTab("automatic_tools", Stream.concat(HAMMERS.stream(), IGNITERS.stream()).toList());
    }

    private GTBurners() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTBurners::registerCapabilities);
        modBus.addListener(GTBurners::addToCreativeTabs);
        modBus.addListener((FMLCommonSetupEvent event) -> {
            FuelMap.BURN.prepare();
            FuelMap.ENGINE.prepare();
            FluidizedBedFuels.FUELS.prepare();
        });
    }

    public static List<DeferredBlock<FluidBurningBoxBlock>> liquidBoxes() {
        return LIQUID_BOXES;
    }

    public static List<DeferredBlock<FluidBurningBoxBlock>> gasBoxes() {
        return GAS_BOXES;
    }

    public static List<DeferredBlock<FluidizedBedBlock>> fluidizedBeds() {
        return FLUIDIZED_BEDS;
    }

    public static List<DeferredBlock<HeatExchangerBlock>> heatExchangers() {
        return HEAT_EXCHANGERS;
    }

    public static List<DeferredBlock<DieselEngineBlock>> dieselEngines() {
        return DIESEL_ENGINES;
    }

    public static List<DeferredBlock<AutoHammerBlock>> hammers() {
        return HAMMERS;
    }

    public static List<DeferredBlock<AutoIgniterBlock>> igniters() {
        return IGNITERS;
    }

    public static Stream<DeferredBlock<? extends MachineBlock>> all() {
        return Stream.of(LIQUID_BOXES, GAS_BOXES, FLUIDIZED_BEDS, HEAT_EXCHANGERS, DIESEL_ENGINES, HAMMERS, IGNITERS).flatMap(List::stream);
    }

    /** The dense ones have four times the power and are made of thicker parts. */
    public static boolean isDense(MachineDefinition machine) {
        return machine.displayName().startsWith("Dense ");
    }

    private static <T extends MachineBlock> List<DeferredBlock<T>> registerAll(
            String originalClass, String folder, Function<MachineDefinition, T> factory) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream().map(machine -> {
            String path = folder + (isDense(machine) ? "_dense/" : "/") + machine.materialPath();
            DeferredBlock<T> block = BLOCKS.register(path, () -> factory.apply(machine));
            ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(machine.stackSize())));
            return block;
        }).toList();
    }

    private static void registerTab(String name, List<? extends DeferredBlock<? extends MachineBlock>> blocks) {
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + name))
                .icon(() -> blocks.stream().filter(block -> block.get().definition().id() == block.get().definition().creativeTab())
                        .findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> blocks.forEach(output::accept))
                .build());
    }

    /** The others share a tab with solid burning boxes and steam engines. */
    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        ResourceLocation tab = event.getTabKey().location();
        if (tab.equals(GregTech.id("burning_boxes"))) Stream.of(LIQUID_BOXES, GAS_BOXES, FLUIDIZED_BEDS).flatMap(List::stream).forEach(event::accept);
        if (tab.equals(GregTech.id("engines"))) DIESEL_ENGINES.forEach(event::accept);
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLUID_BURNING_BOX_ENTITY.get(), FluidBurningBoxBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLUIDIZED_BED_ENTITY.get(), FluidizedBedBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FLUIDIZED_BED_ENTITY.get(), FluidizedBedBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HEAT_EXCHANGER_ENTITY.get(), FuelConverterBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, DIESEL_ENGINE_ENTITY.get(), FuelConverterBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, AUTOMATIC_HAMMER_ENTITY.get(), AutoHammerBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, AUTOMATIC_IGNITER_ENTITY.get(), AutoIgniterBlockEntity::energyReceiver);
    }
}
