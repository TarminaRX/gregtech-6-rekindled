package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.tree.DeadLogBlock;
import gregtech.block.tree.DeadWood;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.block.tree.TreeLogBlock;
import gregtech.block.tree.TreePlanksBlock;
import gregtech.block.tree.TreeSlabBlock;
import gregtech.block.tree.TreeType;
import gregtech.block.tree.TreeType.Originals;
import gregtech.block.tree.TreeTypes;
import gregtech.drink.BottleItem;
import gregtech.item.FuelBlockItem;
import gregtech.food.FoodItem;
import gregtech.food.FoodType;
import gregtech.item.WoodenItem;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.worldgen.DeadLogsFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Registers all wood that is not part of a {@link TreeBlocks tree}: beams of vanilla wood, planks of worked and of dead
 * wood, dead logs, panels, and everything fireproof. Also what falls out of trees or comes off their logs.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTWoods {
    private static final String PREFIX = "gregtech:gt.block.";
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    private static final List<Integer> LOG_DIRECTIONS = List.of(0, 4, 8);
    private static final int BARK_ALL_AROUND = 12;
    /** Panels of these planks lie together in the original. The other groups are elsewhere. */
    private static final int PLANKS_PER_GROUP = 100;
    private static final int[] FIRST_PANELS = {32_500, 32_352, 32_252};
    private static final int PANEL_STACK = 16;

    /** Burn times of {@code GT_API_Proxy.getBurnTime}. Fireproof wood burns in a furnace all the same. */
    private static final int LOG_FUEL = 1200;
    private static final int PLANKS_FUEL = 300;
    private static final int DRY_BARK_FUEL = 50;
    private static final int REMAINS_FUEL = 100;
    private static final int NO_FUEL = 0;
    private static final int FIRST_DEAD_PLANKS = 12;
    private static final int CRATE_NUMBER = 63;
    private static final int NO_PANEL = -1;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, GregTech.MOD_ID);

    /**
     * Planks and their slab.
     *
     * @param name       last part of the identifiers
     * @param plankName  how the planks are called
     * @param slabName   how the slab is called
     * @param material   name of the wood
     * @param original   old name of the planks
     * @param kind       their damage value
     * @param panel      the number of the panels made of them, or -1 for none
     * @param stick      what their sticks are made of, or empty if they cannot be cut into any
     */
    public record Planks(String name, String plankName, String slabName, String material, String original, int kind, int panel,
                         String stick, boolean isFireproof, DeferredBlock<? extends Block> planks, DeferredBlock<TreeSlabBlock> slab) {
        /** The crate itself belongs to {@link GTStorageBlocks}. */
        public boolean isCrate() {
            return name.equals("crate");
        }
    }

    /**
     * @param planks         what it is cut into, or null for wood of other mods
     * @param planksBySaw    and how many of them there are
     * @param planksByHand   without a saw
     * @param sticks         how many long sticks a saw makes
     */
    public record Beam(String name, String englishName, String original, int kind, boolean isFireproof, DeferredBlock<TreeBeamBlock> block,
                       ResourceLocation planks, int planksBySaw, int planksByHand, String stickMaterial, int sticks) {}

    public record DeadLog(DeadWood wood, boolean isFireproof, DeferredBlock<DeadLogBlock> block) {}

    /** The logs of a tree that do not burn. What is cut from them does not either. */
    public record FireproofTree(TreeType type, DeferredBlock<TreeLogBlock> log, DeferredBlock<TreeLogBlock> bark, DeferredBlock<TreeBeamBlock> beam, Planks planks) {}

    /** Looks like the planks it is made of. It is no block, but a cover. */
    public record Panel(int id, ResourceLocation planks, DeferredItem<WoodenItem> item) {
        public ResourceLocation texture() {
            return planks.equals(GTStorageBlocks.EMPTY_CRATE.getId()) ? GregTech.id("block/storage/crate") : planks.withPrefix("block/");
        }
    }

    /** All but those of trees that burn, which {@link GTTrees} has. */
    private static final List<Planks> PLANKS = new ArrayList<>();
    private static final List<Beam> BEAMS = new ArrayList<>();
    private static final List<DeadLog> DEAD_LOGS = new ArrayList<>();
    private static final List<FireproofTree> FIREPROOF_TREES = new ArrayList<>();
    private static final Map<Integer, Panel> PANELS = new LinkedHashMap<>();

    static {
        for (boolean isFireproof : new boolean[] {false, true}) {
            addPlanks("compressed", "Compressed Wood", "WoodCompressed", 8, 54, "", isFireproof);
            addPlanks("wood", "Wood", "Wood", 9, 55, "Wood", isFireproof);
            addPlanks("treated", "Treated", "WoodTreated", 10, 62, "Wood", isFireproof);
            addCrates(isFireproof);
            addPlanks("dead", "Dead", "WoodDead", 12, 100, "WoodDead", isFireproof);
            addPlanks("rotten", "Rotten", "WoodRotten", 13, 101, "WoodRotten", isFireproof);
            addPlanks("mossy", "Mossy", "WoodMossy", 14, 102, "WoodMossy", isFireproof);
            addPlanks("frozen", "Frozen", "WoodFrozen", 15, 103, "WoodFrozen", isFireproof);

            addVanillaBeam("oak", "Oak", "beam.1", 0, "Oak", isFireproof);
            addVanillaBeam("spruce", "Spruce", "beam.1", 1, "Spruce", isFireproof);
            addVanillaBeam("birch", "Birch", "beam.1", 2, "Birch", isFireproof);
            addVanillaBeam("jungle", "Jungle", "beam.1", 3, "Junglewood", isFireproof);
            addVanillaBeam("acacia", "Acacia", "beam.2", 0, "Acacia", isFireproof);
            addVanillaBeam("dark_oak", "Dark Oak", "beam.2", 1, "DarkOak", isFireproof);
            // What a pressure washer leaves of rubber logs of other mods. They take it for jungle wood.
            addBeam("rubber_wood", "Rubber Wood", "beam.2", 2, isFireproof, ResourceLocation.withDefaultNamespace("jungle_planks"), 4, 2,
                    isFireproof ? "Junglewood" : "WoodRubber", isFireproof ? 3 : 1);
            addBeam("wood", "Wood", "beam.2", 3, isFireproof, GregTech.id(path("planks", "wood", isFireproof)), 5, 3, "Wood", 3);
            // Their trees are in other mods, so nothing can be made of them.
            addBeam("greatwood", "Greatwood", "beam.3", 0, isFireproof, null, 0, 0, "", 0);
            addBeam("silverwood", "Silverwood", "beam.3", 1, isFireproof, null, 0, 0, "", 0);
            addBeam("skyroot", "Skyroot", "beam.3", 2, isFireproof, null, 0, 0, "", 0);
            addBeam("darkwood", "Darkwood", "beam.3", 3, isFireproof, null, 0, 0, "", 0);
            for (DeadWood wood : DeadWood.values()) {
                DEAD_LOGS.add(new DeadLog(wood, isFireproof, register(path("log", wood.getSerializedName(), isFireproof),
                        () -> new DeadLogBlock(wood, isFireproof), LOG_FUEL)));
            }
        }
        GTTrees.all().forEach(GTWoods::addFireproofTree);
        addPanels();
    }

    public static final DeferredItem<FoodItem> HAZELNUT = ITEMS.register("hazelnut", () -> new FoodItem(FoodType.readFood(260)));
    public static final DeferredItem<FoodItem> CINNAMON_BARK = ITEMS.register("cinnamon_bark", () -> new FoodItem(FoodType.readFood(280)));
    public static final DeferredItem<FoodItem> COCONUT = ITEMS.register("coconut", () -> new FoodItem(FoodType.readFood(290)));
    /** What is left of a coconut. */
    public static final DeferredItem<WoodenItem> NUT_REMAINS = ITEMS.register("nut_remains", () -> new WoodenItem(REMAINS_FUEL, false));
    public static final DeferredItem<WoodenItem> DRY_BARK = ITEMS.register("dry_bark", () -> new WoodenItem(DRY_BARK_FUEL, true));
    /** Keeps wooden barrels together. */
    public static final DeferredItem<Item> GLUE_BOTTLE =
            ITEMS.register("glue_bottle", () -> new BottleItem(64, true, false));

    public static final DeferredHolder<Feature<?>, DeadLogsFeature> DEAD_LOGS_ON_SURFACE = FEATURES.register("dead_logs", DeadLogsFeature::new);

    private GTWoods() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(GTWoods::addToCreativeTab);
    }

    /** All that there are, those of trees included. */
    public static List<Planks> allPlanks() {
        List<Planks> all = new ArrayList<>();
        GTTrees.all().forEach(tree -> all.add(planksOf(tree)));
        all.addAll(PLANKS);
        return all;
    }

    /** Without those of trees that burn. */
    public static List<Planks> planks() {
        return PLANKS;
    }

    public static Planks planksOf(TreeBlocks tree) {
        TreeType type = tree.type();
        return new Planks(type.name(), type.plankName(), type.plankName(), type.material(), type.originals().planks(), type.originals().plankKind(),
                type.originals().plankNumber(), type.material(), false, tree.planks(), tree.slab());
    }

    public static List<Beam> beams() {
        return BEAMS;
    }

    public static List<DeadLog> deadLogs() {
        return DEAD_LOGS;
    }

    public static List<FireproofTree> fireproofTrees() {
        return FIREPROOF_TREES;
    }

    /** By their number in the original. */
    public static Map<Integer, Panel> panels() {
        return PANELS;
    }

    /** What each block is made of, for crucibles. A beam is worth a plank more than a buzzsaw gets out of it, and a log its bark. */
    public static Map<Item, List<MaterialAmount>> contents() {
        Map<Item, List<MaterialAmount>> contents = new HashMap<>();
        PLANKS.forEach(planks -> {
            contents.put(planks.planks().asItem(), amount(planks.material(), MaterialUnits.UNIT));
            contents.put(planks.slab().asItem(), amount(planks.material(), MaterialUnits.UNIT / 2));
        });
        BEAMS.forEach(beam -> contents.put(beam.block().asItem(), amount(beam.stickMaterial().isEmpty() ? "Wood" : beam.stickMaterial(),
                (beam.name().equals("rubber_wood") ? 6 : 8) * MaterialUnits.UNIT)));
        FIREPROOF_TREES.forEach(tree -> {
            String wood = tree.type().material();
            contents.put(tree.beam().asItem(), amount(wood, 8 * MaterialUnits.UNIT));
            List<MaterialAmount> log = List.of(new MaterialAmount(wood, 8 * MaterialUnits.UNIT),
                    new MaterialAmount(tree.type() == TreeTypes.CINNAMON ? "Cinnamon" : "Bark", MaterialUnits.UNIT));
            TreeBlocks ordinary = GTTrees.get(tree.type());
            for (DeferredBlock<?> block : List.of(tree.log(), tree.bark(), ordinary.log(), ordinary.bark())) contents.put(block.asItem(), log);
        });
        DEAD_LOGS.forEach(log -> contents.put(log.block().asItem(), switch (log.wood()) {
            case DEAD -> List.of(new MaterialAmount("WoodDead", 5 * MaterialUnits.UNIT), new MaterialAmount("Bark", MaterialUnits.UNIT));
            case ROTTEN -> amount("WoodRotten", 6 * MaterialUnits.UNIT);
            case MOSSY -> amount("WoodMossy", 6 * MaterialUnits.UNIT);
            case FROZEN -> List.of(new MaterialAmount("WoodFrozen", 5 * MaterialUnits.UNIT), new MaterialAmount("Ice", MaterialUnits.UNIT));
        }));
        return contents;
    }

    private static List<MaterialAmount> amount(String material, long amount) {
        return List.of(new MaterialAmount(material, amount));
    }

    /** All blocks from here. */
    public static List<DeferredBlock<? extends Block>> blocks() {
        List<DeferredBlock<? extends Block>> blocks = new ArrayList<>();
        PLANKS.forEach(planks -> {
            if (!planks.isCrate()) blocks.add(planks.planks());
            blocks.add(planks.slab());
        });
        BEAMS.forEach(beam -> blocks.add(beam.block()));
        DEAD_LOGS.forEach(log -> blocks.add(log.block()));
        FIREPROOF_TREES.forEach(tree -> blocks.addAll(List.of(tree.log(), tree.bark(), tree.beam())));
        return blocks;
    }

    /** Everything but panels, by its name and damage value in the original. */
    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        PLANKS.forEach(planks -> {
            if (!planks.isCrate()) add(items, planks.original(), planks.kind(), planks.planks().asItem());
            add(items, planks.original() + ".slab.0", planks.kind(), planks.slab().asItem());
        });
        BEAMS.forEach(beam -> addPillar(items, beam.original(), beam.kind(), beam.block().asItem(), beam.block().asItem()));
        DEAD_LOGS.forEach(log -> addPillar(items, DeadWood.ORIGINAL_LOG + (log.isFireproof() ? Originals.FIREPROOF : ""),
                log.wood().originalKind(), log.block().asItem(), log.block().asItem()));
        // Slabs on the other five sides were blocks of their own, which some recipes mention.
        allPlanks().forEach(planks -> IntStream.range(1, 6).forEach(side ->
                add(items, planks.original() + ".slab." + side, planks.kind(), planks.slab().asItem())));
        FIREPROOF_TREES.forEach(tree -> {
            Originals old = tree.type().originals();
            addPillar(items, old.log() + Originals.FIREPROOF, old.logKind(), tree.log().asItem(), tree.bark().asItem());
            addPillar(items, old.beam() + Originals.FIREPROOF, old.logKind(), tree.beam().asItem(), tree.beam().asItem());
        });
        add(items, FOOD, 260, HAZELNUT.get());
        add(items, FOOD, 280, CINNAMON_BARK.get());
        add(items, FOOD, 290, COCONUT.get());
        add(items, FOOD, 12_103, NUT_REMAINS.get());
        add(items, FOOD, 12_201, DRY_BARK.get());
        add(items, BOTTLES, 32_766, GLUE_BOTTLE.get());
        return items;
    }

    private static void addPillar(Map<String, Map<Integer, Item>> items, String id, int kind, Item item, Item withBark) {
        LOG_DIRECTIONS.forEach(direction -> add(items, id, kind + direction, item));
        add(items, id, kind + BARK_ALL_AROUND, withBark);
    }

    private static void add(Map<String, Map<Integer, Item>> items, String id, int meta, Item item) {
        if (items.computeIfAbsent(id, name -> new HashMap<>()).put(meta, item) != null) throw new IllegalStateException("Two items for " + id + ":" + meta);
    }

    private static String path(String part, String name, boolean isFireproof) {
        return (isFireproof ? "fireproof_" : "") + part + "/" + name;
    }

    private static String original(String block, boolean isFireproof) {
        return PREFIX + block + (isFireproof ? Originals.FIREPROOF : "");
    }

    private static void addPlanks(String name, String englishName, String material, int kind, int panel, String stick, boolean isFireproof) {
        boolean isSoft = kind >= FIRST_DEAD_PLANKS;
        DeferredBlock<TreePlanksBlock> planks = register(path("planks", name, isFireproof), () -> new TreePlanksBlock(isSoft, isFireproof), PLANKS_FUEL);
        PLANKS.add(new Planks(name, englishName, englishName, material, original("planks", isFireproof), kind, isFireproof ? NO_PANEL : panel,
                stick, isFireproof, planks, registerSlab(name, planks, isSoft, isFireproof)));
    }

    /** An empty crate can be cut in halves like planks. */
    private static void addCrates(boolean isFireproof) {
        DeferredBlock<? extends Block> crate = isFireproof ? GTStorageBlocks.FIREPROOF_EMPTY_CRATE : GTStorageBlocks.EMPTY_CRATE;
        PLANKS.add(new Planks("crate", "Crate", "Crate", "Wood", original("planks", isFireproof), GTStorageBlocks.EMPTY_CRATE_META,
                isFireproof ? NO_PANEL : CRATE_NUMBER, "Wood", isFireproof, crate, registerSlab("crate", crate, false, isFireproof)));
    }

    private static DeferredBlock<TreeSlabBlock> registerSlab(String name, Supplier<? extends Block> planks, boolean isSoft, boolean isFireproof) {
        return register(path("slab", name, isFireproof), () -> new TreeSlabBlock(planks, isSoft, isFireproof), PLANKS_FUEL);
    }

    private static void addVanillaBeam(String name, String englishName, String original, int kind, String material, boolean isFireproof) {
        // Even fireproof ones give the planks of vanilla.
        addBeam(name, englishName, original, kind, isFireproof, ResourceLocation.withDefaultNamespace(name + "_planks"), 5, 3, material, 3);
    }

    private static void addBeam(String name, String englishName, String original, int kind, boolean isFireproof, ResourceLocation planks,
                                int planksBySaw, int planksByHand, String stickMaterial, int sticks) {
        BEAMS.add(new Beam(name, englishName, original(original, isFireproof), kind, isFireproof,
                register(path("beam", name, isFireproof), () -> new TreeBeamBlock(isFireproof), LOG_FUEL), planks, planksBySaw, planksByHand, stickMaterial, sticks));
    }

    private static void addFireproofTree(TreeBlocks tree) {
        TreeType type = tree.type();
        String name = type.name();
        DeferredBlock<TreePlanksBlock> planks = register(path("planks", name, true), () -> new TreePlanksBlock(false, true), PLANKS_FUEL);
        Planks fireproof = new Planks(name, type.plankName(), type.plankName(), type.material(), type.originals().planks() + Originals.FIREPROOF,
                type.originals().plankKind(), NO_PANEL, type.material(), true, planks, registerSlab(name, planks, false, true));
        PLANKS.add(fireproof);
        FIREPROOF_TREES.add(new FireproofTree(type,
                register(path("log", name, true), () -> new TreeLogBlock(type, false, true), LOG_FUEL),
                register(path("bark_log", name, true), () -> new TreeLogBlock(type, true, true), LOG_FUEL),
                register(path("beam", name, true), () -> new TreeBeamBlock(true), LOG_FUEL), fireproof));
    }

    private static void addPanels() {
        List<String> vanilla = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak");
        for (int number = 0; number < vanilla.size(); number++) {
            addPanel(vanilla.get(number), number, ResourceLocation.withDefaultNamespace(vanilla.get(number) + "_planks"));
        }
        allPlanks().stream().filter(planks -> planks.panel() >= 0).forEach(planks -> addPanel(planks.name(), planks.panel(), planks.planks().getId()));
    }

    private static void addPanel(String name, int number, ResourceLocation planks) {
        int id = FIRST_PANELS[number / PLANKS_PER_GROUP] + number % PLANKS_PER_GROUP;
        PANELS.put(id, new Panel(id, planks, ITEMS.register("wooden_panel/" + name, () -> new WoodenItem(planks, new Item.Properties().stacksTo(PANEL_STACK)))));
    }

    private static <B extends Block> DeferredBlock<B> register(String path, Supplier<B> block, int burnTime) {
        DeferredBlock<B> registered = BLOCKS.register(path, block);
        ITEMS.register(path, () -> new FuelBlockItem(registered.get(), burnTime));
        return registered;
    }

    /** The original has all of its wood next to each other. */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("fluid_containers"))) event.accept(GLUE_BOTTLE);
        if (!event.getTabKey().location().equals(GregTech.id("trees"))) return;
        blocks().forEach(event::accept);
        PANELS.values().forEach(panel -> event.accept(panel.item()));
        List.of(HAZELNUT, COCONUT, NUT_REMAINS, CINNAMON_BARK, DRY_BARK).forEach(event::accept);
    }
}
