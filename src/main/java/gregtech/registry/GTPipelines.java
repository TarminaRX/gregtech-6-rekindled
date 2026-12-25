package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.pipeline.FluidPipelineEndBlockEntity;
import gregtech.machine.pipeline.ItemPipelineEndBlockEntity;
import gregtech.machine.pipeline.PipelineBlock;
import gregtech.machine.pipeline.PipelineEndBlock;
import gregtech.machine.pipeline.PumpBlock;
import gregtech.machine.pipeline.PumpBlockEntity;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers long distance pipelines for items and fluids, and pumps.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTPipelines {
    /** The block that all long distance pipelines were a part of in the original. */
    public static final String ORIGINAL_PIPELINES = GregTech.MOD_ID + ":gt.block.longdistpipe.01";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** In the order of their numbers in the original: the one for items, and then those for fluids, from cold to hot. */
    private static final List<DeferredBlock<PipelineBlock>> PIPELINES = List.of(
            registerPipeline("item", 0), registerFluidPipeline("stainless_steel", "StainlessSteel"),
            registerFluidPipeline("tungsten", "Tungsten"), registerFluidPipeline("adamantium", "Adamantium"),
            registerFluidPipeline("draconium", "Draconium"));

    private static final DeferredBlock<PipelineEndBlock> ITEM_END = registerAll("MultiTileEntityLongDistancePipelineItem",
            machine -> "pipeline_endpoint/item", machine -> new PipelineEndBlock(machine, true)).getFirst();
    private static final DeferredBlock<PipelineEndBlock> FLUID_END = registerAll("MultiTileEntityLongDistancePipelineFluid",
            machine -> "pipeline_endpoint/fluid", machine -> new PipelineEndBlock(machine, false)).getFirst();
    private static final List<DeferredBlock<PumpBlock>> PUMPS =
            registerAll("MultiTileEntityPump", machine -> "pump/" + machine.materialPath(), PumpBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemPipelineEndBlockEntity>> ITEM_END_ENTITY =
            BLOCK_ENTITIES.register("item_pipeline_endpoint", () -> BlockEntityType.Builder
                    .of(ItemPipelineEndBlockEntity::new, ITEM_END.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipelineEndBlockEntity>> FLUID_END_ENTITY =
            BLOCK_ENTITIES.register("fluid_pipeline_endpoint", () -> BlockEntityType.Builder
                    .of(FluidPipelineEndBlockEntity::new, FLUID_END.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> PUMP_ENTITY =
            BLOCK_ENTITIES.register("pump", () -> BlockEntityType.Builder
                    .of(PumpBlockEntity::new, PUMPS.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        TABS.register("long_distance_transport", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.long_distance_transport"))
                .icon(() -> ITEM_END.get().asItem().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(ITEM_END);
                    output.accept(FLUID_END);
                    PIPELINES.forEach(output::accept);
                })
                .build());
        TABS.register("pumps", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.pumps"))
                .icon(() -> PUMPS.stream().filter(GTPipelines::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> PUMPS.forEach(output::accept))
                .build());
    }

    private GTPipelines() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTPipelines::registerCapabilities);
    }

    /** By their number in the original. */
    public static List<DeferredBlock<PipelineBlock>> pipelines() {
        return PIPELINES;
    }

    public static DeferredBlock<PipelineEndBlock> itemEnd() {
        return ITEM_END;
    }

    public static DeferredBlock<PipelineEndBlock> fluidEnd() {
        return FLUID_END;
    }

    /** From the slowest to the fastest. */
    public static List<DeferredBlock<PumpBlock>> pumps() {
        return PUMPS;
    }

    /** Everything here that comes from the machines of the original. */
    public static Stream<DeferredBlock<? extends MachineBlock>> machines() {
        return Stream.concat(Stream.of(ITEM_END, FLUID_END), PUMPS.stream());
    }

    private static DeferredBlock<PipelineBlock> registerFluidPipeline(String name, String material) {
        return registerPipeline("fluid/" + name, MaterialCatalog.get().material(material).meltingPoint());
    }

    private static DeferredBlock<PipelineBlock> registerPipeline(String name, long maxTemperature) {
        DeferredBlock<PipelineBlock> block = BLOCKS.register("pipeline/" + name, () -> new PipelineBlock(maxTemperature));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            String originalClass, Function<MachineDefinition, String> path, Function<MachineDefinition, T> factory) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream().map(machine -> {
            DeferredBlock<T> block = BLOCKS.register(path.apply(machine), () -> factory.apply(machine));
            ITEMS.register(path.apply(machine), () -> new BlockItem(block.get(), new Item.Properties().stacksTo(machine.stackSize())));
            return block;
        }).toList();
    }

    private static boolean isTabIcon(DeferredBlock<? extends MachineBlock> block) {
        return block.get().definition().id() == block.get().definition().creativeTab();
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ITEM_END_ENTITY.get(), (end, side) -> end);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLUID_END_ENTITY.get(), (end, side) -> end);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PUMP_ENTITY.get(), (pump, side) -> pump);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, PUMP_ENTITY.get(), PumpBlockEntity::energyReceiver);
    }
}
