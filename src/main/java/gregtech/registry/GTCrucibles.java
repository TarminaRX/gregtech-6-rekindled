package gregtech.registry;

import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.crucible.BasinBlock;
import gregtech.machine.crucible.BasinBlockEntity;
import gregtech.machine.crucible.BasinItem;
import gregtech.machine.crucible.CrossingBlock;
import gregtech.machine.crucible.CrucibleBlock;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.crucible.CrucibleItem;
import gregtech.machine.crucible.FaucetBlock;
import gregtech.machine.crucible.FaucetItem;
import gregtech.machine.crucible.FoundryBlock;
import gregtech.machine.crucible.ItemContents;
import gregtech.machine.crucible.MoldBlock;
import gregtech.machine.crucible.MoldBlockEntity;
import gregtech.machine.crucible.MoldItem;
import gregtech.machine.melting.AlloyBook;
import gregtech.machine.melting.MoldShapes;
import gregtech.material.MaterialForm;
import gregtech.material.ReferenceDataLoader;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Registers crucibles, molds and what connects them in every material of the exported data, and the clay they can be
 * made from.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTCrucibles {
    /**
     * A soft clay mold that already has a shape.
     *
     * @param originalId its number in the original
     * @param shape      see {@link MoldShapes}
     * @param form       what it makes once it is fired
     */
    public record ClayMold(int originalId, int shape, MaterialForm form, DeferredItem<Item> item) {}

    /** The part of a smelting recipe that says which clay becomes which mold. */
    private record FiredItem(String item, int meta, String nbt) {}

    private record Firing(FiredItem input, FiredItem output) {}

    private static final String CLAY_PARTS = "gregtech:gt.multiitem.randomtools";
    private static final Pattern SHAPE = Pattern.compile("gt\\.mold:(\\d+)");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final List<DeferredBlock<CrucibleBlock>> CRUCIBLES =
            registerAll("MultiTileEntitySmeltery", "crucible/", CrucibleBlock::new, CrucibleItem::new);
    private static final List<DeferredBlock<MoldBlock>> MOLDS =
            registerAll("MultiTileEntityMold", "mold/", MoldBlock::new, MoldItem::new);
    private static final List<DeferredBlock<BasinBlock>> BASINS =
            registerAll("MultiTileEntityBasin", "basin/", BasinBlock::new, BasinItem::new);
    private static final List<DeferredBlock<FaucetBlock>> FAUCETS =
            registerAll("MultiTileEntityFaucet", "faucet/", FaucetBlock::new, FaucetItem::new);
    private static final List<DeferredBlock<CrossingBlock>> CROSSINGS =
            registerAll("MultiTileEntityCrossing", "crossing/", CrossingBlock::new,
                    block -> new BlockItem(block, new Item.Properties().stacksTo(block.definition().stackSize())));

    public static final DeferredItem<Item> CLAY_CRUCIBLE = ITEMS.registerSimpleItem("clay_crucible");
    public static final DeferredItem<Item> CLAY_BASIN = ITEMS.registerSimpleItem("clay_basin");
    public static final DeferredItem<Item> CLAY_MOLD = ITEMS.registerSimpleItem("clay_mold");
    public static final DeferredItem<Item> CLAY_FAUCET = ITEMS.registerSimpleItem("clay_faucet");
    public static final DeferredItem<Item> CLAY_CROSSING = ITEMS.registerSimpleItem("clay_crossing");
    /** The ones without a shape, by their number in the original. */
    private static final Map<Integer, DeferredItem<Item>> PLAIN_CLAY = Map.of(
            989, CLAY_CRUCIBLE, 990, CLAY_BASIN, 991, CLAY_MOLD, 992, CLAY_FAUCET, 993, CLAY_CROSSING);
    private static final List<ClayMold> SHAPED_CLAY_MOLDS = registerShapedClayMolds();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrucibleBlockEntity>> CRUCIBLE_ENTITY =
            BLOCK_ENTITIES.register("crucible", () -> BlockEntityType.Builder
                    .of(CrucibleBlockEntity::new, toArray(CRUCIBLES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MoldBlockEntity>> MOLD_ENTITY =
            BLOCK_ENTITIES.register("mold", () -> BlockEntityType.Builder
                    .of(MoldBlockEntity::new, toArray(MOLDS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasinBlockEntity>> BASIN_ENTITY =
            BLOCK_ENTITIES.register("basin", () -> BlockEntityType.Builder
                    .of(BasinBlockEntity::new, toArray(BASINS)).build(null));

    static {
        registerTab("smelting_crucibles", CRUCIBLES, List.of(CLAY_CRUCIBLE));
        registerTab("molds", Stream.of(MOLDS, BASINS, CROSSINGS).<DeferredBlock<? extends FoundryBlock>>flatMap(List::stream).toList(),
                Stream.concat(Stream.of(CLAY_BASIN, CLAY_CROSSING, CLAY_MOLD), SHAPED_CLAY_MOLDS.stream().map(ClayMold::item)).toList());
        registerTab("crucible_faucets", FAUCETS, List.of(CLAY_FAUCET));
    }

    private GTCrucibles() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTCrucibles::registerCapabilities);
        modBus.addListener(GTCrucibles::loadAtStartup);
    }

    /** Finds mistakes in the data now instead of when the first crucible gets hot. */
    private static void loadAtStartup(FMLCommonSetupEvent event) {
        AlloyBook.load();
        ItemContents.load();
    }

    public static List<DeferredBlock<CrucibleBlock>> crucibles() {
        return CRUCIBLES;
    }

    public static List<DeferredBlock<MoldBlock>> molds() {
        return MOLDS;
    }

    public static Stream<DeferredBlock<? extends FoundryBlock>> all() {
        return Stream.of(CRUCIBLES, MOLDS, BASINS, FAUCETS, CROSSINGS).flatMap(List::stream);
    }

    public static List<DeferredBlock<BasinBlock>> basins() {
        return BASINS;
    }

    public static List<DeferredBlock<FaucetBlock>> faucets() {
        return FAUCETS;
    }

    public static List<DeferredBlock<CrossingBlock>> crossings() {
        return CROSSINGS;
    }

    /** Soft clay without a shape. */
    public static Collection<DeferredItem<Item>> plainClay() {
        return PLAIN_CLAY.values();
    }

    public static List<ClayMold> shapedClayMolds() {
        return SHAPED_CLAY_MOLDS;
    }

    /** Everything made of soft clay, by its number in the original. */
    public static Map<Integer, Item> clayPartsById() {
        Map<Integer, Item> parts = new HashMap<>();
        PLAIN_CLAY.forEach((id, item) -> parts.put(id, item.get()));
        SHAPED_CLAY_MOLDS.forEach(mold -> parts.put(mold.originalId(), mold.item().get()));
        return parts;
    }

    /** The furnace recipes of the original say which shapes exist. */
    private static List<ClayMold> registerShapedClayMolds() {
        return ReferenceDataLoader.read("smelting.json", new TypeToken<List<Firing>>() {}).stream()
                .filter(firing -> firing.input().item().equals(CLAY_PARTS) && firing.output().nbt() != null)
                .map(firing -> {
                    Matcher matcher = SHAPE.matcher(firing.output().nbt());
                    if (!matcher.find()) throw new IllegalStateException("Not a mold: " + firing.output().nbt());
                    int shape = Integer.parseInt(matcher.group(1));
                    MaterialForm form = MoldShapes.formOf(shape).orElseThrow();
                    return new ClayMold(firing.input().meta(), shape, form,
                            ITEMS.registerSimpleItem("clay_mold/" + ResourceNames.toSnakeCase(form.name())));
                })
                .toList();
    }

    private static <T extends FoundryBlock> List<DeferredBlock<T>> registerAll(
            String originalClass, String folder, Function<MachineDefinition, T> block, Function<T, Item> item) {
        return MachineDefinitions.ofClass(originalClass, definition -> true).stream().map(definition -> {
            String path = folder + definition.materialPath();
            DeferredBlock<T> registered = BLOCKS.register(path, () -> block.apply(definition));
            ITEMS.register(path, () -> item.apply(registered.get()));
            return registered;
        }).toList();
    }

    private static void registerTab(String name, List<? extends DeferredBlock<? extends FoundryBlock>> blocks, List<DeferredItem<Item>> clay) {
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + name))
                .icon(() -> blocks.stream().filter(GTCrucibles::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> {
                    // The original hides the ones whose stone only comes with other mods.
                    blocks.stream().filter(block -> !isHidden(block)).forEach(output::accept);
                    clay.forEach(output::accept);
                })
                .build());
    }

    private static boolean isTabIcon(DeferredBlock<? extends FoundryBlock> block) {
        return block.get().definition().id() == block.get().definition().creativeTab();
    }

    private static boolean isHidden(DeferredBlock<? extends FoundryBlock> block) {
        return block.get().definition().parameters().getBoolean("gt.hidden");
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, CRUCIBLE_ENTITY.get(), (crucible, side) -> crucible);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRUCIBLE_ENTITY.get(), CrucibleBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MOLD_ENTITY.get(), MoldBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BASIN_ENTITY.get(), BasinBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MOLD_ENTITY.get(), MoldBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BASIN_ENTITY.get(), BasinBlockEntity::fluidAccess);
    }
}
