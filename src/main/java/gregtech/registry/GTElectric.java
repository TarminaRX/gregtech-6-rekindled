package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.electric.BatteryBlock;
import gregtech.machine.electric.BatteryBlockEntity;
import gregtech.machine.electric.BatteryBoxBlock;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.electric.BatteryBoxMenu;
import gregtech.machine.electric.BatteryItem;
import gregtech.machine.electric.BatteryLook;
import gregtech.machine.electric.BatteryType;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricConverterBlock;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricEngineBlock;
import gregtech.machine.electric.ElectricEngineBlockEntity;
import gregtech.machine.electric.ElectricMotorBlock;
import gregtech.machine.electric.ElectricTransformerBlock;
import gregtech.machine.electric.PlainConverterBlock;
import gregtech.machine.electric.SolarPanelBlock;
import gregtech.machine.electric.SolarPanelBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers everything electric but wires: dynamos, motors and other converters, engines, transformers, batteries, the
 * boxes for them, and solar panels.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTElectric {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);

    /** The gems that the crystals of light are, from the smallest to the biggest. */
    private static final List<String> CRYSTAL_FORMS =
            List.of("gemChipped", "gemFlawed", "gem", "gemFlawless", "gemExquisite", "gemLegendary");

    private static final Map<ConverterKind, List<DeferredBlock<ElectricConverterBlock>>> CONVERTERS = registerConverters();
    private static final List<DeferredBlock<ElectricEngineBlock>> ENGINES =
            registerAll("MultiTileEntityEngineElectric", "engine/electric/", ElectricEngineBlock::new);
    private static final List<DeferredBlock<BatteryBoxBlock>> BATTERY_BOXES =
            registerAll("MultiTileEntityBatteryBox", "battery_box/", BatteryBoxBlock::new);
    private static final List<DeferredBlock<BatteryBoxBlock>> LARGE_BATTERY_BOXES =
            registerAll("MultiTileEntityBatteryBoxLarge", "large_battery_box/", BatteryBoxBlock::new);
    private static final List<DeferredBlock<SolarPanelBlock>> SOLAR_PANELS =
            registerAll("MultiTileEntitySolarPanelElectric", "solar_panel/", SolarPanelBlock::new);
    private static final Map<BatteryType, DeferredItem<BatteryItem>> BATTERIES = registerBatteries();
    private static final Map<Content, DeferredItem<BatteryItem>> CRYSTALS = findCrystals();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricConverterBlockEntity>> CONVERTER_ENTITY =
            BLOCK_ENTITIES.register("electric_converter", () -> BlockEntityType.Builder
                    .of(ElectricConverterBlockEntity::new, toArray(Stream.of(converters(), GTFluxMachines.converters(), GTPowerItems.laserAbsorbers().stream()).flatMap(Function.identity()))).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricEngineBlockEntity>> ENGINE_ENTITY =
            BLOCK_ENTITIES.register("electric_engine", () -> BlockEntityType.Builder
                    .of(ElectricEngineBlockEntity::new, toArray(Stream.concat(ENGINES.stream(), GTFluxMachines.engines().stream()))).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBoxBlockEntity>> BATTERY_BOX_ENTITY =
            BLOCK_ENTITIES.register("battery_box", () -> BlockEntityType.Builder
                    .of(BatteryBoxBlockEntity::new, toArray(Stream.concat(batteryBoxes(), GTPowerItems.boxes()))).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL_ENTITY =
            BLOCK_ENTITIES.register("solar_panel", () -> BlockEntityType.Builder
                    .of(SolarPanelBlockEntity::new, toArray(SOLAR_PANELS.stream())).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBlockEntity>> BATTERY_ENTITY =
            BLOCK_ENTITIES.register("battery", () -> BlockEntityType.Builder.of(BatteryBlockEntity::new,
                    Stream.concat(BATTERIES.values().stream().map(battery -> battery.get().getBlock()),
                            GTPowerItems.cells().map(cell -> cell.get().getBlock())).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<BatteryBoxMenu>> BATTERY_BOX_MENU =
            MENUS.register("battery_box", () -> IMenuTypeExtension.create(BatteryBoxMenu::onClient));

    static {
        CONVERTERS.forEach((kind, blocks) -> registerTab(kind.path() + "s", blocks.stream()));
        registerTab("battery_boxes", batteryBoxes());
        registerTab("solar_panels", SOLAR_PANELS.stream());
        TABS.register("batteries", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.batteries"))
                .icon(() -> batteries().filter(battery -> isTabIcon(battery.get().type().definition())).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> batteries().filter(battery -> !isHidden(battery.get().type())).forEach(battery -> {
                    output.accept(battery);
                    output.accept(battery.get().withEnergy(battery.get().capacity()));
                }))
                .build());
    }

    private GTElectric() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(GTElectric::registerCapabilities);
        modBus.addListener(GTElectric::addToCreativeTab);
    }

    /** All tiers of a kind, from the weakest to the strongest. */
    public static List<DeferredBlock<ElectricConverterBlock>> converters(ConverterKind kind) {
        return CONVERTERS.get(kind);
    }

    public static Stream<DeferredBlock<ElectricConverterBlock>> converters() {
        return CONVERTERS.values().stream().flatMap(List::stream);
    }

    public static List<DeferredBlock<ElectricEngineBlock>> engines() {
        return ENGINES;
    }

    /** The small ones and then the large ones, by their voltage. */
    public static Stream<DeferredBlock<BatteryBoxBlock>> batteryBoxes() {
        return Stream.of(BATTERY_BOXES, LARGE_BATTERY_BOXES).flatMap(List::stream);
    }

    public static List<DeferredBlock<SolarPanelBlock>> solarPanels() {
        return SOLAR_PANELS;
    }

    /** Everything with a front. */
    public static Stream<DeferredBlock<? extends MachineBlock>> machines() {
        return Stream.of(converters(), ENGINES.stream(), batteryBoxes(), SOLAR_PANELS.stream()).flatMap(Function.identity());
    }

    public static Stream<DeferredItem<BatteryItem>> batteries() {
        return BATTERIES.values().stream();
    }

    /** Those that are a gem at the same time. */
    public static Map<Content, DeferredItem<BatteryItem>> crystals() {
        return CRYSTALS;
    }

    private static Map<ConverterKind, List<DeferredBlock<ElectricConverterBlock>>> registerConverters() {
        Map<ConverterKind, List<DeferredBlock<ElectricConverterBlock>>> converters = new EnumMap<>(ConverterKind.class);
        for (ConverterKind kind : ConverterKind.ELECTRIC) {
            converters.put(kind, registerAll(kind.originalClass(), kind.folder(), machine -> createConverter(kind, machine)));
        }
        return Collections.unmodifiableMap(converters);
    }

    static ElectricConverterBlock createConverter(ConverterKind kind, MachineDefinition machine) {
        return switch (kind) {
            case MOTOR, FLUX_MOTOR -> new ElectricMotorBlock(kind, machine);
            case TRANSFORMER -> new ElectricTransformerBlock(kind, machine);
            default -> new PlainConverterBlock(kind, machine);
        };
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            String originalClass, String folder, Function<MachineDefinition, T> factory) {
        return registerAll(BLOCKS, ITEMS, originalClass, folder, factory);
    }

    static <T extends Block> List<DeferredBlock<T>> registerAll(DeferredRegister.Blocks blocks, DeferredRegister.Items items,
                                                                String originalClass, String folder, Function<MachineDefinition, T> factory) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream().map(machine -> {
            // What is in the brackets of their names is a voltage, or two of them, such as ULV-LV.
            String path = folder + machine.materialPath().replace('-', '_');
            DeferredBlock<T> block = blocks.register(path, () -> factory.apply(machine));
            items.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(machine.stackSize())));
            return block;
        }).toList();
    }

    private static Map<BatteryType, DeferredItem<BatteryItem>> registerBatteries() {
        Map<BatteryType, DeferredItem<BatteryItem>> batteries = new LinkedHashMap<>();
        MachineDefinitions.matching(machine -> BatteryLook.isKnown(machine.originalClass())).forEach(machine -> {
            BatteryType type = BatteryType.of(machine);
            DeferredBlock<BatteryBlock> block = BLOCKS.register(type.path(), () -> new BatteryBlock(type));
            batteries.put(type, ITEMS.register(type.path(), () -> new BatteryItem(block.get())));
        });
        if (batteries.isEmpty()) throw new IllegalStateException("There are no batteries");
        return Collections.unmodifiableMap(batteries);
    }

    private static Map<Content, DeferredItem<BatteryItem>> findCrystals() {
        Map<Content, DeferredItem<BatteryItem>> crystals = new LinkedHashMap<>();
        BATTERIES.forEach((type, item) -> {
            if (!type.look().isCrystal()) return;
            // Their tiers are called T0 to T5.
            String form = CRYSTAL_FORMS.get(Integer.parseInt(type.tier().substring(1)));
            crystals.put(new Content(MaterialCatalog.get().form(form), MaterialCatalog.get().material(type.material())), item);
        });
        return Collections.unmodifiableMap(crystals);
    }

    private static <T extends DeferredBlock<? extends MachineBlock>> void registerTab(String name, Stream<T> blocks) {
        List<T> all = blocks.toList();
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + name))
                // The one on the tab of lasers is for machines of BuildCraft, which this mod does not have.
                .icon(() -> all.stream().filter(block -> isTabIcon(block.get().definition())).findFirst().orElse(all.getFirst()).toStack())
                .displayItems((parameters, output) -> all.forEach(output::accept))
                .build());
    }

    private static boolean isTabIcon(MachineDefinition definition) {
        return definition.id() == definition.creativeTab();
    }

    private static boolean isHidden(BatteryType type) {
        return !type.material().isEmpty() && MaterialCatalog.get().material(type.material()).hidden();
    }

    private static Block[] toArray(Stream<? extends DeferredBlock<?>> blocks) {
        return blocks.map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("engines"))) ENGINES.forEach(event::accept);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, CONVERTER_ENTITY.get(), ElectricConverterBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, ENGINE_ENTITY.get(), ElectricEngineBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, BATTERY_BOX_ENTITY.get(), BatteryBoxBlockEntity::energyReceiver);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CONVERTER_ENTITY.get(), ElectricConverterBlockEntity::fluxAccess);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ENGINE_ENTITY.get(), ElectricEngineBlockEntity::fluxAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BATTERY_BOX_ENTITY.get(), BatteryBoxBlockEntity::automationAccess);
    }
}
