package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.extender.BridgeBlock;
import gregtech.machine.extender.ExtenderBlock;
import gregtech.machine.extender.ExtenderBlockEntity;
import gregtech.machine.extender.ExtenderControllerBlockEntity;
import gregtech.machine.extender.FormFilterBlockEntity;
import gregtech.machine.extender.FormFilterMenu;
import gregtech.machine.extender.FormFilterSettings;
import gregtech.machine.extender.ItemFilterBlockEntity;
import gregtech.machine.extender.ItemFilterMenu;
import gregtech.machine.extender.ItemFilterSettings;
import gregtech.machine.extender.RelayBlock;
import gregtech.machine.extender.RelayBlock.Kind;
import net.minecraft.core.component.DataComponentType;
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
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Registers extenders, bridges and filters.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTExtenders {
    /** The original numbers of extenders and bridges start here, and those of filters. Their icons are the first ones. */
    private static final int FIRST_EXTENDER = 30000;
    private static final int FIRST_FILTER = 30256;

    private static final Map<Integer, String> PATHS = Map.ofEntries(
            Map.entry(30000, "extender/inventory"), Map.entry(30001, "extender/tank"),
            Map.entry(30002, "extender/inventory_and_tank"), Map.entry(30255, "extender/universal"),
            Map.entry(30256, "filter/items"), Map.entry(30257, "filter/fluids"),
            Map.entry(30258, "filter/items_and_fluids"), Map.entry(30259, "filter/forms"),
            Map.entry(30500, "bridge/inventory"), Map.entry(30501, "bridge/tank"),
            Map.entry(30502, "bridge/inventory_and_tank"), Map.entry(30755, "bridge/universal"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<Integer, DeferredBlock<RelayBlock>> ALL = new LinkedHashMap<>();

    static {
        add("MultiTileEntityExtender", Kind.PLAIN, ExtenderBlock::new);
        add("MultiTileEntityExtenderController", Kind.CONTROLLER, ExtenderBlock::new);
        add("MultiTileEntityFilter", Kind.ITEM_FILTER, ExtenderBlock::new);
        add("MultiTileEntityFilterPrefix", Kind.FORM_FILTER, ExtenderBlock::new);
        add("MultiTileEntityBridge", Kind.PLAIN, BridgeBlock::new);
        add("MultiTileEntityBridgeController", Kind.CONTROLLER, BridgeBlock::new);
        addTab("extenders", FIRST_EXTENDER);
        addTab("sorting", FIRST_FILTER);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExtenderBlockEntity>> EXTENDER_ENTITY =
            entity("extender", ExtenderBlockEntity::new, Kind.PLAIN);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExtenderControllerBlockEntity>> CONTROLLER_ENTITY =
            entity("universal_extender", ExtenderControllerBlockEntity::new, Kind.CONTROLLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemFilterBlockEntity>> ITEM_FILTER_ENTITY =
            entity("item_filter", ItemFilterBlockEntity::new, Kind.ITEM_FILTER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FormFilterBlockEntity>> FORM_FILTER_ENTITY =
            entity("form_filter", FormFilterBlockEntity::new, Kind.FORM_FILTER);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemFilterSettings>> ITEM_FILTER_SETTINGS =
            COMPONENTS.registerComponentType("item_filter", builder -> builder.persistent(ItemFilterSettings.CODEC).networkSynchronized(ItemFilterSettings.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FormFilterSettings>> FORM_FILTER_SETTINGS =
            COMPONENTS.registerComponentType("form_filter", builder -> builder.persistent(FormFilterSettings.CODEC).networkSynchronized(FormFilterSettings.STREAM_CODEC));

    public static final DeferredHolder<MenuType<?>, MenuType<ItemFilterMenu>> ITEM_FILTER_MENU =
            MENUS.register("item_filter", () -> IMenuTypeExtension.create(ItemFilterMenu::onClient));
    public static final DeferredHolder<MenuType<?>, MenuType<FormFilterMenu>> FORM_FILTER_MENU =
            MENUS.register("form_filter", () -> IMenuTypeExtension.create(FormFilterMenu::onClient));

    private GTExtenders() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTExtenders::registerCapabilities);
    }

    /** All of them, by their number in the original. */
    public static Map<Integer, DeferredBlock<RelayBlock>> all() {
        return Collections.unmodifiableMap(ALL);
    }

    private static void add(String originalClass, Kind kind, BiFunction<MachineDefinition, Kind, RelayBlock> factory) {
        for (MachineDefinition definition : MachineDefinitions.ofClass(originalClass, machine -> true)) {
            String path = PATHS.get(definition.id());
            if (path == null) throw new IllegalStateException("No path for " + definition.displayName());
            DeferredBlock<RelayBlock> block = BLOCKS.register(path, () -> factory.apply(definition, kind));
            ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(definition.stackSize())));
            ALL.put(definition.id(), block);
        }
    }

    private static void addTab(String name, int icon) {
        TABS.register(name, () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech." + name)).icon(() -> ALL.get(icon).toStack())
                .displayItems((parameters, output) -> ALL.values().stream()
                        .filter(block -> block.get().definition().creativeTab() == icon).forEach(output::accept)).build());
    }

    private static <T extends ExtenderBlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> entity(
            String name, BlockEntityType.BlockEntitySupplier<T> factory, Kind kind) {
        return BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(factory,
                ALL.values().stream().map(DeferredBlock::get).filter(block -> block.kind() == kind).toArray(Block[]::new)).build(null));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (BlockEntityType<? extends ExtenderBlockEntity> type : List.of(EXTENDER_ENTITY.get(), CONTROLLER_ENTITY.get(), ITEM_FILTER_ENTITY.get(), FORM_FILTER_ENTITY.get())) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, ExtenderBlockEntity::items);
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, ExtenderBlockEntity::fluids);
            event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, type, ExtenderBlockEntity::energy);
        }
    }
}
