package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.electric.BatteryBoxBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricConverterBlock;
import gregtech.machine.electric.LongDistanceTransformerBlock;
import gregtech.machine.electric.LongDistanceTransformerBlockEntity;
import gregtech.machine.electric.LongDistanceWireBlock;
import gregtech.machine.electric.PowerCellBlock;
import gregtech.machine.electric.PowerCellItem;
import gregtech.machine.electric.PowerCellType;
import gregtech.machine.electric.PowerCellType.Shape;
import gregtech.machine.electric.ZpmDechargerBlock;
import gregtech.material.MaterialGroup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Registers what stores and moves energy beyond batteries and cables: absorbers for lasers, crystal chargers, power cells, ZPMs with
 * their dechargers, and long distance transformers with their wires. Most of them share the block entities of {@link GTElectric}.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTPowerItems {
    /** The block that all long distance wires were a part of in the original. */
    public static final String ORIGINAL_WIRES = GregTech.MOD_ID + ":gt.block.longdistwire.01";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /**
     * One kind of long distance wire.
     *
     * @param path     named after what is inside
     * @param material what that is, or a group of materials
     * @param tier     the number of its voltage, counting from ULV
     */
    public record LongDistanceWire(String path, String material, int tier, DeferredBlock<LongDistanceWireBlock> block) {}

    /** In the order of their numbers in the original. */
    private static final List<LongDistanceWire> WIRES = List.of(
            wire("tin", "Tin", 4), wire("lead", "Lead", 4), wire("copper", MaterialGroup.COPPER.originalName(), 5), wire("silver", "Silver", 6),
            wire("gold", "Gold", 6), wire("electrum", "Electrum", 6), wire("blue_alloy", "BlueAlloy", 6), wire("electrotine_alloy", "ElectrotineAlloy", 6),
            wire("steel", MaterialGroup.STEEL.originalName(), 7), wire("aluminium", "Aluminium", 7), wire("tungsten", MaterialGroup.TUNGSTEN.originalName(), 7), wire("tungsten_steel", "Tungstensteel", 7),
            wire("osmium", "OsmiumElemental", 8), wire("platinum", "Platinum", 8), wire("naquadah", "Naquadah", 8), wire("graphene", "Graphene", 8));

    private static final List<DeferredBlock<ElectricConverterBlock>> LASER_ABSORBERS =
            GTElectric.registerAll(BLOCKS, ITEMS, ConverterKind.LASER_ABSORBER.originalClass(), ConverterKind.LASER_ABSORBER.folder(),
                    machine -> GTElectric.createConverter(ConverterKind.LASER_ABSORBER, machine));
    private static final List<DeferredBlock<BatteryBoxBlock>> CRYSTAL_CHARGERS =
            GTElectric.registerAll(BLOCKS, ITEMS, "MultiTileEntityCrystalCharger", "crystal_charger/", BatteryBoxBlock::new);
    private static final List<DeferredBlock<BatteryBoxBlock>> LARGE_CRYSTAL_CHARGERS =
            GTElectric.registerAll(BLOCKS, ITEMS, "MultiTileEntityCrystalChargerLarge", "large_crystal_charger/", BatteryBoxBlock::new);
    /** The one for quantum energy and the one for electricity. */
    private static final List<DeferredBlock<BatteryBoxBlock>> DECHARGERS = Stream.of("MultiTileEntityZPMDechargerQU", "MultiTileEntityZPMDechargerEU")
            .flatMap(name -> GTElectric.<BatteryBoxBlock>registerAll(BLOCKS, ITEMS, name, "zpm_decharger/", ZpmDechargerBlock::new).stream()).toList();
    private static final List<DeferredBlock<LongDistanceTransformerBlock>> TRANSFORMERS =
            GTElectric.registerAll(BLOCKS, ITEMS, "MultiTileEntityLongDistanceTransformer", "long_distance_transformer/", LongDistanceTransformerBlock::new);
    private static final List<Cell> CELLS = registerCells();

    private record Cell(PowerCellType type, DeferredItem<PowerCellItem> item) {}

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LongDistanceTransformerBlockEntity>> LONG_DISTANCE_TRANSFORMER_ENTITY =
            BLOCK_ENTITIES.register("long_distance_transformer", () -> BlockEntityType.Builder.of(LongDistanceTransformerBlockEntity::new,
                    TRANSFORMERS.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        registerTab("laser_absorbers", LASER_ABSORBERS.getFirst()::toStack, output -> LASER_ABSORBERS.forEach(output::accept));
        // The original shows the one for T1.
        registerTab("crystal_chargers", CRYSTAL_CHARGERS.get(1)::toStack, output -> Stream.of(CRYSTAL_CHARGERS, LARGE_CRYSTAL_CHARGERS).flatMap(List::stream).forEach(output::accept));
        registerTab("portable_power_cells", () -> new ItemStack(empty(Shape.POWER_CELL)), output ->
                cells().map(DeferredItem::get).filter(cell -> cell.type().shape() != Shape.ZPM).forEach(output::accept));
        registerTab("zpm", () -> zpm().withEnergy(zpm().capacity()), output -> {
            DECHARGERS.forEach(output::accept);
            output.accept(zpm());
            output.accept(zpm().withEnergy(zpm().capacity()));
        });
    }

    private GTPowerItems() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTPowerItems::registerCapabilities);
        modBus.addListener(GTPowerItems::addToCreativeTab);
    }

    public static List<DeferredBlock<ElectricConverterBlock>> laserAbsorbers() {
        return LASER_ABSORBERS;
    }

    /** From T0 to T9. */
    public static List<DeferredBlock<BatteryBoxBlock>> crystalChargers() {
        return CRYSTAL_CHARGERS;
    }

    public static List<DeferredBlock<BatteryBoxBlock>> largeCrystalChargers() {
        return LARGE_CRYSTAL_CHARGERS;
    }

    public static List<DeferredBlock<BatteryBoxBlock>> dechargers() {
        return DECHARGERS;
    }

    /** Everything that works like a battery box. */
    public static Stream<DeferredBlock<BatteryBoxBlock>> boxes() {
        return Stream.of(CRYSTAL_CHARGERS, LARGE_CRYSTAL_CHARGERS, DECHARGERS).flatMap(List::stream);
    }

    /** From EV to UV. */
    public static List<DeferredBlock<LongDistanceTransformerBlock>> longDistanceTransformers() {
        return TRANSFORMERS;
    }

    /** By their number in the original. */
    public static List<LongDistanceWire> longDistanceWires() {
        return WIRES;
    }

    /** Everything here with a front. */
    public static Stream<DeferredBlock<? extends MachineBlock>> machines() {
        return Stream.of(LASER_ABSORBERS.stream(), boxes(), TRANSFORMERS.stream()).flatMap(Function.identity());
    }

    /** Power cells, empty and filled, and the ZPM. */
    public static Stream<DeferredItem<PowerCellItem>> cells() {
        return CELLS.stream().map(Cell::item);
    }

    /** What is left of a power cell of this shape. */
    public static PowerCellItem empty(Shape shape) {
        return CELLS.stream().filter(cell -> cell.type.shape() == shape && cell.type.cell().capacity() == 0).findFirst().orElseThrow().item.get();
    }

    public static PowerCellItem zpm() {
        return CELLS.stream().filter(cell -> cell.type.shape() == Shape.ZPM).findFirst().orElseThrow().item.get();
    }

    private static LongDistanceWire wire(String path, String material, int tier) {
        DeferredBlock<LongDistanceWireBlock> block = BLOCKS.register("long_distance_wire/" + path, () -> new LongDistanceWireBlock(tier));
        ITEMS.registerSimpleBlockItem(block);
        return new LongDistanceWire(path, material, tier, block);
    }

    private static List<Cell> registerCells() {
        List<Cell> cells = new ArrayList<>();
        for (Shape shape : Shape.values()) {
            MachineDefinitions.ofClass(shape.originalClass(), machine -> true).forEach(machine -> {
                PowerCellType type = PowerCellType.of(shape, machine);
                DeferredBlock<PowerCellBlock> block = BLOCKS.register(type.path(), () -> new PowerCellBlock(type));
                cells.add(new Cell(type, ITEMS.register(type.path(), () -> new PowerCellItem(block.get()))));
            });
        }
        return List.copyOf(cells);
    }

    private static void registerTab(String name, Supplier<ItemStack> icon, Consumer<CreativeModeTab.Output> content) {
        TABS.register(name, () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech." + name)).icon(icon)
                .displayItems((parameters, output) -> content.accept(output)).build());
    }

    /** Long distance pipelines are there as well. */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("long_distance_transport"))) return;
        TRANSFORMERS.forEach(event::accept);
        WIRES.forEach(wire -> event.accept(wire.block));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, LONG_DISTANCE_TRANSFORMER_ENTITY.get(), LongDistanceTransformerBlockEntity::energyReceiver);
    }
}
