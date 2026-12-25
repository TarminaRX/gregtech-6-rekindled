package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineBlockEntity;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.storage.ChestBlock;
import gregtech.machine.storage.ChestBlockEntity;
import gregtech.machine.storage.ContainerBlock;
import gregtech.machine.storage.DrawerBlock;
import gregtech.machine.storage.DrawerBlockEntity;
import gregtech.machine.storage.DungeonLoot;
import gregtech.machine.storage.KeyItem;
import gregtech.machine.storage.LockerBlock;
import gregtech.machine.storage.LockerBlockEntity;
import gregtech.machine.storage.LootCrateBlock;
import gregtech.machine.storage.SafeBlock;
import gregtech.machine.storage.SafeBlockEntity;
import gregtech.machine.storage.SlotsMenu;
import gregtech.machine.storage.garbage.GarbageBinBlock;
import gregtech.machine.storage.garbage.GarbageBinBlockEntity;
import gregtech.machine.storage.garbage.GarbageDumpBlock;
import gregtech.machine.storage.garbage.GarbageDumpBlockEntity;
import gregtech.machine.storage.table.CraftingTableBlock;
import gregtech.machine.storage.table.CraftingTableBlockEntity;
import gregtech.machine.storage.table.CraftingTableMenu;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Registers chests, safes and their keys, drawers, lockers, crafting tables, the way to the ender garbage, and loot crates.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTStorage {
    private static final int GARBAGE_BIN_ID = 32709;
    private static final int GARBAGE_DUMP_ID = 32710;
    private static final int LOOT_CRATE_ID = 32110;
    private static final int FIRST_KEY = 30000;
    /** What is left of a name without these is the metal. */
    private static final List<String> NAME_AROUND_METAL = List.of(" reinforced wooden Chest", " Chest", " Safe", "Mechanical ", "Key Locked ");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);

    private static final List<DeferredBlock<ChestBlock>> CHESTS = registerAll("MultiTileEntityChest",
            chest -> "chest/" + metalOf(chest) + (chest.displayName().contains("wooden") ? "/wooden" : ""), ChestBlock::new);
    private static final List<DeferredBlock<SafeBlock>> SAFES =
            registerAll("MultiTileEntitySafeMechanical", safe -> "safe/" + metalOf(safe), safe -> new SafeBlock(safe, false));
    private static final List<DeferredBlock<SafeBlock>> LOCKED_SAFES =
            registerAll("MultiTileEntitySafeKeyLocked", safe -> "locked_safe/" + metalOf(safe), safe -> new SafeBlock(safe, true));
    private static final List<DeferredBlock<DrawerBlock>> DRAWERS =
            registerAll("MultiTileEntityDrawerQuad", drawer -> "drawer/" + metalOf(drawer), DrawerBlock::new);
    private static final List<DeferredBlock<LockerBlock>> LOCKERS =
            registerAll("MultiTileEntityLocker", locker -> "locker/" + metalOf(locker), LockerBlock::new);
    private static final List<DeferredBlock<LockerBlock.Charging>> CHARGING_LOCKERS =
            registerAll("MultiTileEntityLockerCharging", locker -> "charging_locker/" + metalOf(locker), LockerBlock.Charging::new);
    private static final List<DeferredBlock<CraftingTableBlock>> CRAFTING_TABLES =
            registerAll("MultiTileEntityAdvancedCraftingTable", table -> "advanced_crafting_table/" + metalOf(table), CraftingTableBlock::new);
    private static final List<DeferredBlock<CraftingTableBlock.Charging>> CHARGING_CRAFTING_TABLES =
            registerAll("MultiTileEntityChargingCraftingTable", table -> "charging_crafting_table/" + metalOf(table), CraftingTableBlock.Charging::new);

    /** Comes off by hand, unlike machines. */
    public static final DeferredBlock<GarbageBinBlock> GARBAGE_BIN = register("ender_garbage_bin", GARBAGE_BIN_ID,
            () -> new GarbageBinBlock(handMined(definition(GARBAGE_BIN_ID), SoundType.STONE).noOcclusion()));
    public static final DeferredBlock<GarbageDumpBlock> GARBAGE_DUMP = register("ender_garbage_dump", GARBAGE_DUMP_ID,
            () -> new GarbageDumpBlock(MachineBlock.propertiesOf(definition(GARBAGE_DUMP_ID)).noLootTable()));
    public static final DeferredBlock<LootCrateBlock> LOOT_CRATE = register("loot_crate", LOOT_CRATE_ID,
            () -> new LootCrateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(1)));

    /** The numbers, names and materials of all keys in the original order. */
    public enum Key {
        IRON("AnyIronOrSteel"), GOLD("Gold"), COPPER("AnyCopper"), TIN("Tin"), BRONZE("Bronze"), BRASS("Brass"), SILVER("Silver"),
        PLATINUM("Platinum"), LEAD("Lead"), PLASTIC("AnyPlastic");

        private final String material;
        private final DeferredItem<KeyItem> item;

        Key(String material) {
            this.material = material;
            this.item = ITEMS.register("key/" + name().toLowerCase(Locale.ROOT), KeyItem::new);
        }

        /** What its plate is made of. */
        public String material() {
            return material;
        }

        public DeferredItem<KeyItem> item() {
            return item;
        }

        public String englishName() {
            return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT) + " Key";
        }

        public int originalId() {
            return FIRST_KEY + ordinal();
        }
    }

    /** Which locks a key fits into. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> KEY_NUMBER =
            COMPONENTS.registerComponentType("key_number", builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChestBlockEntity>> CHEST_ENTITY =
            registerEntity("chest", ChestBlockEntity::new, CHESTS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SafeBlockEntity>> SAFE_ENTITY =
            registerEntity("safe", SafeBlockEntity::new, safes().toList());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DrawerBlockEntity>> DRAWER_ENTITY =
            registerEntity("drawer", DrawerBlockEntity::new, DRAWERS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LockerBlockEntity>> LOCKER_ENTITY =
            registerEntity("locker", LockerBlockEntity::new, LOCKERS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LockerBlockEntity.Charging>> CHARGING_LOCKER_ENTITY =
            registerEntity("charging_locker", LockerBlockEntity.Charging::new, CHARGING_LOCKERS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraftingTableBlockEntity>> CRAFTING_TABLE_ENTITY =
            registerEntity("advanced_crafting_table", CraftingTableBlockEntity::new, CRAFTING_TABLES);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraftingTableBlockEntity.Charging>> CHARGING_CRAFTING_TABLE_ENTITY =
            registerEntity("charging_crafting_table", CraftingTableBlockEntity.Charging::new, CHARGING_CRAFTING_TABLES);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GarbageBinBlockEntity>> GARBAGE_BIN_ENTITY =
            registerEntity("ender_garbage_bin", GarbageBinBlockEntity::new, List.of(GARBAGE_BIN));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GarbageDumpBlockEntity>> GARBAGE_DUMP_ENTITY =
            registerEntity("ender_garbage_dump", GarbageDumpBlockEntity::new, List.of(GARBAGE_DUMP));

    public static final DeferredHolder<MenuType<?>, MenuType<SlotsMenu>> SLOTS_MENU =
            MENUS.register("slots", () -> IMenuTypeExtension.create(SlotsMenu::onClient));
    public static final DeferredHolder<MenuType<?>, MenuType<CraftingTableMenu>> CRAFTING_TABLE_MENU =
            MENUS.register("crafting_table", () -> IMenuTypeExtension.create(CraftingTableMenu::onClient));

    static {
        registerTab("chests", CHESTS.stream(), GTStorage::addLootChests);
        registerTab("safes", safes(), output -> {});
        registerTab("crafting_tables", craftingTables(), output -> {});
        // The rest of the original's tab for storage is mass storage, which has a registry of its own.
        registerTab("drawers_and_lockers", Stream.of(DRAWERS, LOCKERS, CHARGING_LOCKERS).flatMap(List::stream), output -> {
            output.accept(LOOT_CRATE);
            output.accept(GARBAGE_BIN);
            output.accept(GARBAGE_DUMP);
        });
    }

    private GTStorage() {}

    public static void register(IEventBus modBus) {
        Key.values();
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTStorage::registerCapabilities);
        modBus.addListener(GTStorage::addToCreativeTab);
    }

    // What there is

    /** Those of metal, those of wood, and the one of mossy stone. */
    public static List<DeferredBlock<ChestBlock>> chests() {
        return CHESTS;
    }

    /** Without and with a lock. */
    public static Stream<DeferredBlock<SafeBlock>> safes() {
        return Stream.of(SAFES, LOCKED_SAFES).flatMap(List::stream);
    }

    public static List<DeferredBlock<DrawerBlock>> drawers() {
        return DRAWERS;
    }

    /** Both kinds. */
    public static Stream<DeferredBlock<? extends LockerBlock>> lockers() {
        return Stream.of(LOCKERS, CHARGING_LOCKERS).flatMap(List::stream);
    }

    /** Both kinds. */
    public static Stream<DeferredBlock<? extends CraftingTableBlock>> craftingTables() {
        return Stream.of(CRAFTING_TABLES, CHARGING_CRAFTING_TABLES).flatMap(List::stream);
    }

    /** Everything that comes in metals. */
    public static Stream<DeferredBlock<? extends ContainerBlock>> containers() {
        return Stream.of(CHESTS.stream(), safes(), DRAWERS.stream(), lockers(), craftingTables()).flatMap(Function.identity());
    }

    /** Everything in here, by its number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        Map<Integer, DeferredBlock<?>> all = new LinkedHashMap<>();
        containers().forEach(block -> all.put(block.get().definition().id(), block));
        all.put(LOOT_CRATE_ID, LOOT_CRATE);
        all.put(GARBAGE_BIN_ID, GARBAGE_BIN);
        all.put(GARBAGE_DUMP_ID, GARBAGE_DUMP);
        return Collections.unmodifiableMap(all);
    }

    public static MachineDefinition definition(int id) {
        return MachineDefinitions.matching(machine -> machine.id() == id).getFirst();
    }

    /** Such as {@code hsla_steel} for "Key Locked HSLA-Steel Safe". */
    private static String metalOf(MachineDefinition definition) {
        String name = definition.displayName();
        if (name.endsWith(")")) return definition.materialPath().replace('-', '_');
        for (String part : NAME_AROUND_METAL) name = name.replace(part, "");
        return name.toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    }

    // Registering

    private static BlockBehaviour.Properties handMined(MachineDefinition definition, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(sound)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false);
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            String originalClass, Function<MachineDefinition, String> path, Function<MachineDefinition, T> factory) {
        List<DeferredBlock<T>> blocks = new ArrayList<>();
        for (MachineDefinition machine : MachineDefinitions.ofClass(originalClass, machine -> true)) {
            blocks.add(register(path.apply(machine), machine.id(), () -> factory.apply(machine)));
        }
        return List.copyOf(blocks);
    }

    private static <T extends Block> DeferredBlock<T> register(String path, int id, Supplier<T> factory) {
        DeferredBlock<T> block = BLOCKS.register(path, factory);
        ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(definition(id).stackSize())));
        return block;
    }

    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> registerEntity(
            String name, BlockEntityType.BlockEntitySupplier<T> factory, List<? extends DeferredBlock<?>> blocks) {
        return BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(factory,
                blocks.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    }

    // Creative tabs

    private static <T extends DeferredBlock<? extends ContainerBlock>> void registerTab(
            String name, Stream<T> blocks, Consumer<CreativeModeTab.Output> more) {
        List<T> all = blocks.toList();
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + name))
                .icon(() -> all.stream().filter(block -> block.get().definition().id() == block.get().definition().creativeTab())
                        .findFirst().orElse(all.getFirst()).toStack())
                .displayItems((parameters, output) -> {
                    all.stream().filter(block -> !isHidden(block.get().definition())).forEach(output::accept);
                    more.accept(output);
                })
                .build());
    }

    private static boolean isHidden(MachineDefinition definition) {
        String material = definition.parameters().getString("gt.material");
        return MaterialCatalog.get().materials().stream().filter(candidate -> candidate.name().equals(material)).anyMatch(Material::hidden);
    }

    /** Chests of stone also come with every kind of treasure. */
    private static void addLootChests(CreativeModeTab.Output output) {
        CHESTS.stream().filter(chest -> chest.get().look() == ChestBlock.Look.LOOTCHEST).forEach(chest -> DungeonLoot.VANILLA.forEach(loot -> {
            ItemStack stack = chest.toStack();
            stack.set(DataComponents.CONTAINER_LOOT, new SeededContainerLoot(loot.table(), 0));
            output.accept(stack);
        }));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("technology"))) return;
        for (Key key : Key.values()) event.accept(key.item());
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        Stream.of(CHEST_ENTITY, SAFE_ENTITY, DRAWER_ENTITY, LOCKER_ENTITY, CHARGING_LOCKER_ENTITY, CRAFTING_TABLE_ENTITY,
                CHARGING_CRAFTING_TABLE_ENTITY, GARBAGE_BIN_ENTITY).forEach(type -> registerItems(event, type.get()));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GARBAGE_DUMP_ENTITY.get(), GarbageDumpBlockEntity::itemAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, GARBAGE_DUMP_ENTITY.get(), GarbageDumpBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, GARBAGE_BIN_ENTITY.get(), GarbageBinBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CRAFTING_TABLE_ENTITY.get(), CraftingTableBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CHARGING_CRAFTING_TABLE_ENTITY.get(), CraftingTableBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, CHARGING_LOCKER_ENTITY.get(), LockerBlockEntity.Charging::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, CHARGING_CRAFTING_TABLE_ENTITY.get(), CraftingTableBlockEntity.Charging::energyReceiver);
    }

    private static <T extends MachineBlockEntity> void registerItems(RegisterCapabilitiesEvent event, BlockEntityType<T> type) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, MachineBlockEntity::automationAccess);
    }
}
