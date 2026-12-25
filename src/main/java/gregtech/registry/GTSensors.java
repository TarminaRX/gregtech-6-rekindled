package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.button.AdvancedButtonBlock;
import gregtech.machine.button.AdvancedButtonBlockEntity;
import gregtech.machine.button.ButtonSettings;
import gregtech.machine.sensor.DebugScannerItem;
import gregtech.machine.sensor.PowerMeterItem;
import gregtech.machine.sensor.ScannerItem;
import gregtech.machine.sensor.SensorBlock;
import gregtech.machine.sensor.SensorBlockEntity;
import gregtech.machine.sensor.SensorType;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Registers sensors, instruments for the hand that measure the same, and the advanced button.
 *
 * <p>The sensor for neutrons is older and belongs to {@link GTReactors}. The identifiers end up in saved worlds. Changing
 * them breaks those worlds.
 */
public final class GTSensors {
    public static final int DEBUG_SCANNER_ID = 9001;
    public static final int SCANNER_ID = 9002;
    /** Registered by {@link GTTools}, but nobody else knows its number. */
    private static final int THERMOMETER_ID = 10000;
    public static final int ELECTROMETER_ID = 10003;
    public static final int TACHOMETER_ID = 10004;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<SensorType, DeferredBlock<SensorBlock>> SENSORS = registerSensors();
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SensorBlockEntity>> SENSOR_ENTITY = BLOCK_ENTITIES.register("sensor",
            () -> BlockEntityType.Builder.of(SensorBlockEntity::new, SENSORS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredItem<PowerMeterItem> ELECTROMETER = ITEMS.register("electrometer", () -> new PowerMeterItem(EnergyType.ELECTRICITY));
    public static final DeferredItem<PowerMeterItem> TACHOMETER = ITEMS.register("tachometer", () -> new PowerMeterItem(EnergyType.ROTATION));
    public static final DeferredItem<ScannerItem> SCANNER = ITEMS.register("portable_scanner", ScannerItem::new);
    public static final DeferredItem<DebugScannerItem> DEBUG_SCANNER = ITEMS.register("debug_scanner", DebugScannerItem::new);

    public static final DeferredBlock<AdvancedButtonBlock> BUTTON = BLOCKS.register("advanced_button",
            () -> new AdvancedButtonBlock(MachineDefinitions.ofClass("MultiTileEntityButtonAdvanced", button -> true).getFirst()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedButtonBlockEntity>> BUTTON_ENTITY = BLOCK_ENTITIES.register("advanced_button",
            () -> BlockEntityType.Builder.of(AdvancedButtonBlockEntity::new, BUTTON.get()).build(null));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ButtonSettings>> BUTTON_SETTINGS = COMPONENTS.registerComponentType("button_settings",
            builder -> builder.persistent(ButtonSettings.CODEC).networkSynchronized(ButtonSettings.STREAM_CODEC));

    static {
        ITEMS.register("advanced_button", () -> new BlockItem(BUTTON.get(), new Item.Properties()));
        TABS.register("sensors", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech.sensors"))
                .icon(() -> SENSORS.get(SensorType.THERMOMETER).toStack())
                .displayItems((parameters, output) -> all().values().forEach(output::accept)).build());
    }

    private GTSensors() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTSensors::addToCreativeTabs);
    }

    /** All but the geiger counter. */
    public static Map<SensorType, DeferredBlock<SensorBlock>> sensors() {
        return SENSORS;
    }

    /** With the geiger counter. */
    public static Map<SensorType, DeferredBlock<? extends SensorBlock>> all() {
        Map<SensorType, DeferredBlock<? extends SensorBlock>> all = new EnumMap<>(SENSORS);
        all.put(SensorType.GEIGER_COUNTER, GTReactors.GEIGER_SENSOR);
        return all;
    }

    /** The blocks that are registered here, by their number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        Map<Integer, DeferredBlock<?>> blocks = new HashMap<>();
        SENSORS.forEach((type, sensor) -> blocks.put(type.definition().id(), sensor));
        blocks.put(BUTTON.get().definition().id(), BUTTON);
        return blocks;
    }

    /** By their number among the original's small things. */
    public static Map<Integer, DeferredItem<? extends Item>> instrumentsById() {
        return Map.of(THERMOMETER_ID, GTTools.THERMOMETER, DEBUG_SCANNER_ID, DEBUG_SCANNER, SCANNER_ID, SCANNER, ELECTROMETER_ID, ELECTROMETER, TACHOMETER_ID, TACHOMETER);
    }

    private static Map<SensorType, DeferredBlock<SensorBlock>> registerSensors() {
        Map<SensorType, DeferredBlock<SensorBlock>> sensors = new EnumMap<>(SensorType.class);
        for (SensorType type : SensorType.values()) {
            if (type == SensorType.GEIGER_COUNTER) continue;
            DeferredBlock<SensorBlock> block = BLOCKS.register("sensor/" + type.path(), () -> new SensorBlock(type));
            ITEMS.register("sensor/" + type.path(), () -> new BlockItem(block.get(), new Item.Properties().stacksTo(type.definition().stackSize())));
            sensors.put(type, block);
        }
        return Collections.unmodifiableMap(sensors);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) event.accept(BUTTON);
        if (!event.getTabKey().location().equals(GregTech.id("tools"))) return;
        event.accept(ELECTROMETER);
        event.accept(TACHOMETER);
        event.accept(SCANNER);
        event.accept(SCANNER.get().full());
        event.accept(DEBUG_SCANNER);
    }
}
