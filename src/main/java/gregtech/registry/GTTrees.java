package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.tree.ResinHoleBlock;
import gregtech.block.tree.ResinHoleBlockEntity;
import gregtech.block.tree.SapBagBlock;
import gregtech.block.tree.SapBagBlockEntity;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.block.tree.TreeHole;
import gregtech.block.tree.TreeLeavesBlock;
import gregtech.block.tree.TreeLogBlock;
import gregtech.block.tree.TreePlanksBlock;
import gregtech.block.tree.TreeSaplingBlock;
import gregtech.block.tree.TreeSlabBlock;
import gregtech.block.tree.TreeType;
import gregtech.block.tree.TreeType.Originals;
import gregtech.block.tree.TreeTypes;
import gregtech.item.FuelBlockItem;
import gregtech.item.FuelItem;
import gregtech.worldgen.TreeFeature;
import gregtech.worldgen.TreesOnSurfaceFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Registers the blocks of every {@link TreeType}, the resin of rubber trees, and how trees get into the world. */
public final class GTTrees {
    /** Translation key for the title of the creative tab. */
    public static final String TAB_TITLE = "itemGroup." + GregTech.MOD_ID + ".trees";
    private static final String RESIN_ID = "gregtech:gt.multiitem.food";
    private static final int RESIN_META = 12_050;
    /** Turns an upright log of the original into one that lies along X or Z, and into one with bark all around. */
    private static final List<Integer> LOG_DIRECTIONS = List.of(0, 4, 8);
    private static final int BARK_ALL_AROUND = 12;
    /** Leaves that can decay and saplings that are about to grow. */
    private static final int SECOND_STAGE = 8;

    /** Burn times of {@code GT_API_Proxy.getBurnTime}. */
    private static final int ONE_SMELT = 200;
    private static final int LOG_FUEL = 6 * ONE_SMELT;
    private static final int PLANKS_FUEL = 3 * ONE_SMELT / 2;
    private static final int SMALL_FUEL = ONE_SMELT / 2;
    private static final int NO_FUEL = 0;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /**
     * Everything one tree consists of.
     *
     * @param bark a log with bark at its ends as well. It drops the ordinary log, as in the original
     * @param beam a log without its bark
     */
    public record TreeBlocks(TreeType type, DeferredBlock<TreeSaplingBlock> sapling, DeferredBlock<TreeLeavesBlock> leaves,
                             DeferredBlock<TreeLogBlock> log, DeferredBlock<TreeLogBlock> bark, DeferredBlock<TreeBeamBlock> beam,
                             DeferredBlock<TreePlanksBlock> planks, DeferredBlock<TreeSlabBlock> slab) {

        public boolean isTrunk(BlockState state) {
            return state.is(log.get()) || state.is(bark.get());
        }

        public Stream<DeferredBlock<? extends Block>> all() {
            return Stream.of(sapling, leaves, log, bark, beam, planks, slab);
        }
    }

    private static final Map<TreeType, TreeBlocks> TREES = createTrees();

    /** Has no item, because only nature makes it. */
    public static final DeferredBlock<ResinHoleBlock> RUBBER_RESIN_HOLE = BLOCKS.register("resin_hole/rubber", () -> new ResinHoleBlock(TreeHole.RUBBER));
    /** These two are drilled into a log, and have no item either. */
    public static final DeferredBlock<ResinHoleBlock> MAPLE_SAP_HOLE = BLOCKS.register("sap_hole/maple", () -> new ResinHoleBlock(TreeHole.MAPLE));
    public static final DeferredBlock<ResinHoleBlock> RAINBOWOOD_SAP_HOLE = BLOCKS.register("sap_hole/rainbowood", () -> new ResinHoleBlock(TreeHole.RAINBOWOOD));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResinHoleBlockEntity>> RESIN_HOLE_ENTITY =
            BLOCK_ENTITIES.register("resin_hole", () -> BlockEntityType.Builder.of(ResinHoleBlockEntity::new,
                    RUBBER_RESIN_HOLE.get(), MAPLE_SAP_HOLE.get(), RAINBOWOOD_SAP_HOLE.get()).build(null));
    /** Its number in the original. */
    public static final int SAP_BAG_ID = 32_736;
    public static final DeferredBlock<SapBagBlock> SAP_BAG = register("sap_bag", SapBagBlock::new, NO_FUEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SapBagBlockEntity>> SAP_BAG_ENTITY =
            BLOCK_ENTITIES.register("sap_bag", () -> BlockEntityType.Builder.of(SapBagBlockEntity::new, SAP_BAG.get()).build(null));
    public static final DeferredItem<Item> RUBBER_RESIN = ITEMS.register("rubber_resin", () -> new FuelItem(SMALL_FUEL));

    public static final DeferredHolder<Feature<?>, TreeFeature> TREE = FEATURES.register("tree", TreeFeature::new);
    public static final DeferredHolder<Feature<?>, TreesOnSurfaceFeature> TREES_ON_SURFACE =
            FEATURES.register("trees_on_surface", TreesOnSurfaceFeature::new);

    private GTTrees() {}

    public static void register(IEventBus modBus) {
        TABS.register("trees", () -> CreativeModeTab.builder()
                .title(Component.translatable(TAB_TITLE))
                .icon(() -> get(TreeTypes.RUBBER).sapling().toStack())
                .displayItems((parameters, output) -> {
                    TREES.values().forEach(tree -> tree.all().forEach(output::accept));
                    output.accept(RUBBER_RESIN);
                    output.accept(SAP_BAG);
                })
                .build());
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        FEATURES.register(modBus);
        TABS.register(modBus);
    }

    public static Collection<TreeBlocks> all() {
        return TREES.values();
    }

    public static TreeBlocks get(TreeType type) {
        return TREES.get(type);
    }

    public static DeferredBlock<ResinHoleBlock> holeOf(TreeHole kind) {
        return switch (kind) {
            case RUBBER -> RUBBER_RESIN_HOLE;
            case MAPLE -> MAPLE_SAP_HOLE;
            case RAINBOWOOD -> RAINBOWOOD_SAP_HOLE;
        };
    }

    /** Every item, by its name and damage value in the original. */
    public static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        TREES.forEach((type, blocks) -> {
            Originals old = type.originals();
            for (int stage : List.of(0, SECOND_STAGE)) {
                add(items, old.leaves(), old.foliageKind() + stage, blocks.leaves());
                add(items, old.sapling(), old.foliageKind() + stage, blocks.sapling());
            }
            for (int direction : LOG_DIRECTIONS) {
                add(items, old.log(), old.logKind() + direction, blocks.log());
                add(items, old.beam(), old.logKind() + direction, blocks.beam());
            }
            add(items, old.log(), old.logKind() + BARK_ALL_AROUND, blocks.bark());
            add(items, old.beam(), old.logKind() + BARK_ALL_AROUND, blocks.beam());
            add(items, old.planks(), old.plankKind(), blocks.planks());
            add(items, old.slab(), old.plankKind(), blocks.slab());
        });
        items.put(RESIN_ID, new HashMap<>(Map.of(RESIN_META, RUBBER_RESIN.get())));
        return items;
    }

    private static void add(Map<String, Map<Integer, Item>> items, String id, int meta, DeferredBlock<?> block) {
        if (items.computeIfAbsent(id, name -> new HashMap<>()).put(meta, block.asItem()) != null) {
            throw new IllegalStateException("Two trees for " + id + ":" + meta);
        }
    }

    private static Map<TreeType, TreeBlocks> createTrees() {
        Map<TreeType, TreeBlocks> trees = new LinkedHashMap<>();
        for (TreeType type : TreeTypes.ALL) {
            String name = "/" + type.name();
            DeferredBlock<TreePlanksBlock> planks = register("planks" + name, () -> new TreePlanksBlock(false, false), PLANKS_FUEL);
            trees.put(type, new TreeBlocks(type,
                    register("sapling" + name, () -> new TreeSaplingBlock(type), SMALL_FUEL),
                    register("leaves" + name, () -> new TreeLeavesBlock(type), NO_FUEL),
                    register("log" + name, () -> new TreeLogBlock(type, false, false), LOG_FUEL),
                    register("bark_log" + name, () -> new TreeLogBlock(type, true, false), LOG_FUEL),
                    register("beam" + name, () -> new TreeBeamBlock(false), LOG_FUEL),
                    planks, register("slab" + name, () -> new TreeSlabBlock(planks, false, false), PLANKS_FUEL)));
        }
        return Collections.unmodifiableMap(trees);
    }

    private static <B extends Block> DeferredBlock<B> register(String path, Supplier<B> block, int burnTime) {
        DeferredBlock<B> registered = BLOCKS.register(path, block);
        ITEMS.register(path, () -> new FuelBlockItem(registered.get(), burnTime));
        return registered;
    }
}
