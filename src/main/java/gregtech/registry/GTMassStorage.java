package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.storage.mass.MassStorageBlock;
import gregtech.machine.storage.mass.MassStorageBlock.Kind;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import gregtech.machine.storage.mass.MassStorageContents;
import gregtech.machine.storage.mass.MassStorageItem;
import gregtech.machine.storage.mass.StorageInserterBlock;
import gregtech.machine.storage.mass.TapeItem;
import gregtech.machine.storage.shelf.BookshelfBlock;
import gregtech.machine.storage.shelf.BookshelfBlockEntity;
import gregtech.machine.storage.shelf.BottleCrateBlock;
import gregtech.machine.storage.shelf.BottleCrateBlockEntity;
import gregtech.machine.storage.shelf.OpenShelfBlock;
import gregtech.machine.storage.shelf.OpenShelfItem;
import gregtech.machine.storage.shelf.ShelfWood;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Registers mass storage, the storage inserter, bookshelves, bottle crates and tape.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTMassStorage {
    private static final int TAB_ICON = 32751;
    private static final String CHEAP = "(Cheap)";
    /** The four cheap barrels only differ in the metal of their hoops, which their name does not tell. */
    private static final Map<Integer, String> HOOPS_OF_CHEAP_BARRELS = Map.of(6998, "lead", 6992, "bismuth", 6991, "bronze", 6990, "brass");
    private static final int TAPE = 12000;
    private static final int DUCT_TAPE = 12002;
    private static final int BRAIN_TAPE = 12008;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);

    /** What is in a mass storage and how it is set up. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MassStorageContents>> CONTENTS =
            COMPONENTS.registerComponentType("mass_storage_contents", builder ->
                    builder.persistent(MassStorageContents.CODEC).networkSynchronized(MassStorageContents.STREAM_CODEC));
    /** How often a used roll of tape can be used. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> TAPE_LEFT =
            COMPONENTS.registerComponentType("tape_left", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    private static final Map<Integer, DeferredItem<TapeItem>> TAPES = new LinkedHashMap<>();
    private static final List<DeferredBlock<MassStorageBlock>> MASS_STORAGES =
            Stream.of(Kind.values()).flatMap(kind -> registerMassStorages(kind).stream()).toList();
    public static final DeferredBlock<StorageInserterBlock> STORAGE_INSERTER =
            registerAll("MultiTileEntityStorageInserter", machine -> "storage_inserter", StorageInserterBlock::new,
                    block -> new BlockItem(block, new Item.Properties().stacksTo(block.definition().stackSize()))).getFirst();
    private static final List<DeferredBlock<BookshelfBlock>> BOOKSHELVES =
            registerShelves("MultiTileEntityBookShelf", "bookshelf/", ShelfWood::bookshelf, BookshelfBlock::new);
    private static final List<DeferredBlock<BottleCrateBlock>> BOTTLE_CRATES =
            registerShelves("MultiTileEntityBottleCrate", "bottle_crate/", ShelfWood::bottleCrate, BottleCrateBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MassStorageBlockEntity>> MASS_STORAGE_ENTITY =
            BLOCK_ENTITIES.register("mass_storage", () -> BlockEntityType.Builder.of(MassStorageBlockEntity::new, toArray(MASS_STORAGES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BookshelfBlockEntity>> BOOKSHELF_ENTITY =
            BLOCK_ENTITIES.register("bookshelf", () -> BlockEntityType.Builder.of(BookshelfBlockEntity::new, toArray(BOOKSHELVES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BottleCrateBlockEntity>> BOTTLE_CRATE_ENTITY =
            BLOCK_ENTITIES.register("bottle_crate", () -> BlockEntityType.Builder.of(BottleCrateBlockEntity::new, toArray(BOTTLE_CRATES)).build(null));

    static {
        registerTape(TAPE, "tape", 10_000);
        registerTape(DUCT_TAPE, "duct_tape", 100_000);
        registerTape(BRAIN_TAPE, "brain_tape", 10_000_000);
        TABS.register("mass_storage", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.mass_storage"))
                .icon(() -> STORAGE_INSERTER.toStack())
                .displayItems((parameters, output) -> {
                    byId().values().stream().filter(block -> !isForLogistics(block)).forEach(output::accept);
                    TAPES.values().stream().filter(tape -> !tape.getId().getPath().startsWith("used_")).forEach(output::accept);
                })
                .build());
    }

    private GTMassStorage() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(GTMassStorage::registerCapabilities);
        modBus.addListener(GTMassStorage::addToLogisticsTab);
    }

    private static boolean isForLogistics(DeferredBlock<?> block) {
        return block.get() instanceof MassStorageBlock storage && storage.kind() == Kind.LOGISTICS;
    }

    private static void addToLogisticsTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("logistics"))) return;
        MASS_STORAGES.stream().filter(GTMassStorage::isForLogistics).forEach(event::accept);
    }

    public static List<DeferredBlock<MassStorageBlock>> massStorages() {
        return MASS_STORAGES;
    }

    public static List<DeferredBlock<BookshelfBlock>> bookshelves() {
        return BOOKSHELVES;
    }

    public static List<DeferredBlock<BottleCrateBlock>> bottleCrates() {
        return BOTTLE_CRATES;
    }

    /** Rolls of tape by their damage values in the original's "gt.multiitem.randomtools". */
    public static Map<Integer, DeferredItem<TapeItem>> tapesById() {
        return Collections.unmodifiableMap(TAPES);
    }

    /** All blocks, by their number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        Map<Integer, DeferredBlock<?>> blocks = new LinkedHashMap<>();
        Stream.of(MASS_STORAGES, BOOKSHELVES, BOTTLE_CRATES).flatMap(List::stream)
                .forEach(block -> blocks.put(((MachineBlock) block.get()).definition().id(), block));
        blocks.put(TAB_ICON, STORAGE_INSERTER);
        return Collections.unmodifiableMap(blocks);
    }

    private static List<DeferredBlock<MassStorageBlock>> registerMassStorages(Kind kind) {
        return registerAll(kind.originalClass(), machine -> switch (kind) {
            case STANDARD -> "mass_storage/" + machine.materialPath();
            case LOGISTICS -> "logistics_mass_storage/" + machine.materialPath();
            case BARREL -> "item_barrel/" + (machine.displayName().endsWith(CHEAP)
                    ? "wooden_with_" + HOOPS_OF_CHEAP_BARRELS.get(machine.id()) + "_hoops"
                    : machine.displayName().replace(" Item Barrel", "").toLowerCase(Locale.ROOT));
            case BOX -> "plastic_storage_box/" + machine.materialPath();
        }, machine -> new MassStorageBlock(kind, machine), MassStorageItem::new);
    }

    /** Woods first, then metals. Planks that only other mods had are left out. */
    private static <T extends OpenShelfBlock> List<DeferredBlock<T>> registerShelves(
            String originalClass, String folder, Function<ShelfWood, Integer> number, BiFunction<MachineDefinition, ShelfWood, T> block) {
        Map<Integer, ShelfWood> woods = new LinkedHashMap<>();
        ShelfWood.all().values().forEach(wood -> woods.put(number.apply(wood), wood));
        return MachineDefinitions.ofClass(originalClass, machine -> woods.containsKey(machine.id()) || machine.parameters().contains("gt.material"))
                .stream().map(machine -> {
                    ShelfWood wood = woods.get(machine.id());
                    return register(folder + (wood == null ? machine.materialPath() : wood.name()), () -> block.apply(machine, wood), OpenShelfItem::new);
                }).toList();
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            String originalClass, Function<MachineDefinition, String> path, Function<MachineDefinition, T> block, Function<T, Item> item) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream()
                .map(machine -> register(path.apply(machine), () -> block.apply(machine), item)).toList();
    }

    private static <T extends Block> DeferredBlock<T> register(String path, Supplier<T> block, Function<? super T, Item> item) {
        DeferredBlock<T> registered = BLOCKS.register(path, block);
        ITEMS.register(path, () -> item.apply(registered.get()));
        return registered;
    }

    private static void registerTape(int number, String name, long uses) {
        Supplier<Item> usedRoll = () -> TAPES.get(number + 1).get();
        TAPES.put(number, ITEMS.register(name, () -> new TapeItem(uses, true, usedRoll)));
        TAPES.put(number + 1, ITEMS.register("used_" + name, () -> new TapeItem(uses, false, usedRoll)));
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MASS_STORAGE_ENTITY.get(), MassStorageBlockEntity::itemAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BOOKSHELF_ENTITY.get(), (shelf, side) -> shelf.items());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BOTTLE_CRATE_ENTITY.get(), (crate, side) -> crate.items());
    }
}
