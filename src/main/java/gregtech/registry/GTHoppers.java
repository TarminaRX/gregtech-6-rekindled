package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.hopper.GTHopperBlock;
import gregtech.machine.hopper.HopperBlockEntity;
import gregtech.machine.hopper.HopperKind;
import gregtech.machine.hopper.HopperMenu;
import gregtech.machine.hopper.HopperSetting;
import gregtech.machine.hopper.PlainHopperBlockEntity;
import gregtech.machine.hopper.QueueHopperBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Registers the hoppers and queue hoppers of all metals.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTHoppers {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);

    private static final Map<HopperKind, List<DeferredBlock<GTHopperBlock>>> HOPPERS = registerHoppers();

    /** How a hopper is set, unless it is like a new one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HopperSetting>> SETTING =
            COMPONENTS.registerComponentType("hopper_setting", builder ->
                    builder.persistent(HopperSetting.CODEC).networkSynchronized(HopperSetting.STREAM_CODEC));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlainHopperBlockEntity>> HOPPER_ENTITY =
            BLOCK_ENTITIES.register("hopper", () -> BlockEntityType.Builder
                    .of(PlainHopperBlockEntity::new, blocksOf(HopperKind.HOPPER)).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QueueHopperBlockEntity>> QUEUE_HOPPER_ENTITY =
            BLOCK_ENTITIES.register("queue_hopper", () -> BlockEntityType.Builder
                    .of(QueueHopperBlockEntity::new, blocksOf(HopperKind.QUEUE)).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<HopperMenu>> MENU =
            MENUS.register("hopper", () -> IMenuTypeExtension.create(HopperMenu::onClient));

    static {
        TABS.register("hoppers", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.hoppers"))
                .icon(() -> hoppers().filter(GTHoppers::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> hoppers().filter(hopper -> !isHidden(hopper)).forEach(output::accept))
                .build());
    }

    private GTHoppers() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(GTHoppers::registerCapabilities);
    }

    /** All of them, first the hoppers and then the queue hoppers. */
    public static Stream<DeferredBlock<GTHopperBlock>> hoppers() {
        return HOPPERS.values().stream().flatMap(List::stream);
    }

    public static List<DeferredBlock<GTHopperBlock>> hoppers(HopperKind kind) {
        return HOPPERS.get(kind);
    }

    private static Map<HopperKind, List<DeferredBlock<GTHopperBlock>>> registerHoppers() {
        Map<HopperKind, List<DeferredBlock<GTHopperBlock>>> hoppers = new EnumMap<>(HopperKind.class);
        for (HopperKind kind : HopperKind.values()) {
            hoppers.put(kind, MachineDefinitions.ofClass(kind.originalClass(), machine -> true).stream().map(machine -> register(kind, machine)).toList());
        }
        return Collections.unmodifiableMap(hoppers);
    }

    private static DeferredBlock<GTHopperBlock> register(HopperKind kind, MachineDefinition machine) {
        String path = kind.path() + "/" + ResourceNames.toSnakeCase(materialOf(machine));
        DeferredBlock<GTHopperBlock> block = BLOCKS.register(path, () -> new GTHopperBlock(machine, kind));
        ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(machine.stackSize())));
        return block;
    }

    private static String materialOf(MachineDefinition machine) {
        return machine.parameters().getString("gt.material");
    }

    private static boolean isHidden(DeferredBlock<GTHopperBlock> hopper) {
        String material = materialOf(hopper.get().definition());
        return MaterialCatalog.get().materials().stream().anyMatch(candidate -> candidate.name().equals(material) && candidate.hidden());
    }

    private static boolean isTabIcon(DeferredBlock<GTHopperBlock> hopper) {
        return hopper.get().definition().id() == hopper.get().definition().creativeTab();
    }

    private static Block[] blocksOf(HopperKind kind) {
        return HOPPERS.get(kind).stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HOPPER_ENTITY.get(), HopperBlockEntity::access);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, QUEUE_HOPPER_ENTITY.get(), HopperBlockEntity::access);
    }
}
