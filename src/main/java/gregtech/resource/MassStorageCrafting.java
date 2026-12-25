package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.mass.MassStorageBlock;
import gregtech.machine.storage.shelf.BookshelfBlock;
import gregtech.machine.storage.shelf.BottleCrateBlock;
import gregtech.machine.storage.shelf.ShelfWood;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.material.MaterialTags;
import gregtech.registry.GTMassStorage;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Creates the recipes of mass storage, bookshelves, bottle crates and tape.
 *
 * <p>All items go by their numbers in the original. A recipe with something that does not exist yet is left out, and appears
 * by itself once {@link OldItems} knows it.
 */
final class MassStorageCrafting {
    private static final int LEAD_BARREL = 6998;
    private static final int BISMUTH_BARREL = 6992;
    private static final int BRONZE_BARREL = 6991;
    private static final int BRASS_BARREL = 6990;
    private static final int TREATED_BARREL = 6999;
    private static final int IRONWOOD_BARREL = 6997;
    private static final int SMALLEST_BOX = 6993;
    private static final int BOXES = 4;
    private static final int STORAGE_INSERTER = 32751;
    private static final int MASS_STORAGES = 6000;
    private static final int LOGISTICS_MASS_STORAGES = 6200;
    private static final int GENERIC_STORAGE_COVER = 1098;
    private static final int TAPE = 12000;
    private static final int DUCT_TAPE = 12002;
    private static final int BRAIN_TAPE = 12008;
    private static final int ROLLS_FOR_A_FULL_ONE = 4;
    /** Buckets and bottles of glue. */
    private static final int WOODEN_BUCKETS_OF_GLUE = 2015;
    private static final int BUCKET_VARIANTS = 100;
    private static final int BUCKET_WOODS = 9;
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    private static final List<Integer> BOTTLES_OF_GLUE = List.of(2200, 2201, 2202, 32762, 32766);
    private static final int KINDS_OF_PLANKS = 16;
    private static final String PLANKS = "gregtech:gt.block.planks";
    private static final List<String> ANY_PLASTIC = List.of("Teflon", "PVC", "Bakelite", "HardPlastic", "Plastic");
    private static final List<String> ANY_EMERALD =
            List.of("Emerald", "Aquamarine", "Morganite", "Emeradic", "Heliodor", "Goshenite", "Bixbite", "Maxixe");
    /** Materials that are only called wood. */
    private static final Set<String> HARDLY_WOOD = Set.of("Fireleaf", "Ironwood", "PetrifiedWood", "Steeleaf");

    /**
     * @param original its name in the export: that of a group, or of an item with its number
     * @param today    the same in the port, or empty if that does not exist
     */
    record Ingredient(String original, Supplier<Optional<JsonElement>> today) {}

    /**
     * @param item    old name of the result
     * @param number  its damage value in the original
     * @param pattern empty if the places do not matter
     */
    record Blueprint(String item, int number, List<String> pattern, Map<Character, Ingredient> key, List<Ingredient> loose) {
        private static Blueprint block(int number, String... pattern) {
            return new Blueprint(OldItems.MACHINES, number, List.of(pattern), new TreeMap<>(), List.of());
        }

        private Blueprint with(char letter, Ingredient ingredient) {
            key.put(letter, ingredient);
            return this;
        }

        Optional<ResourceLocation> result() {
            return OldItems.find(item, number).stream().findFirst().map(BuiltInRegistries.ITEM::getKey);
        }

        ResourceLocation id() {
            ResourceLocation result = result().orElseThrow();
            return pattern.isEmpty() ? result.withSuffix("_from_another") : result;
        }

        boolean isPossible() {
            return result().isPresent() && key.values().stream().allMatch(ingredient -> ingredient.today.get().isPresent())
                    && loose.stream().allMatch(ingredient -> ingredient.today.get().isPresent());
        }

        private void addTo(Map<ResourceLocation, String> files) {
            if (!isPossible()) return;
            ResourceLocation item = result().orElseThrow();
            if (pattern.isEmpty()) {
                ShapedRecipe.add(files, id(), ShapedRecipe.shapeless(item, 1,
                        loose.stream().map(ingredient -> ingredient.today.get().orElseThrow()).toArray(JsonElement[]::new)));
                return;
            }
            ShapedRecipe recipe = new ShapedRecipe(pattern);
            key.forEach((letter, ingredient) -> recipe.with(letter, ingredient.today.get().orElseThrow()));
            // Two sizes of boxes only differ in the direction of the pattern.
            ShapedRecipe.add(files, id(), recipe.makesExactly(item, 1));
        }
    }

    private MassStorageCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        blueprints().forEach(blueprint -> blueprint.addTo(files));
    }

    /** All of them, also those that have to wait for something. */
    static List<Blueprint> blueprints() {
        List<Blueprint> all = new ArrayList<>();
        GTMassStorage.massStorages().forEach(block -> {
            switch (block.get().kind()) {
                case STANDARD -> addStandard(all, block.get());
                case LOGISTICS -> addLogistics(all, block.get());
                case BARREL, BOX -> { }
            }
        });
        addBarrels(all);
        addBoxes(all);
        GTMassStorage.bookshelves().forEach(block -> all.add(bookshelf(block.get())));
        GTMassStorage.bottleCrates().forEach(block -> all.add(bottleCrate(block.get())));
        all.add(Blueprint.block(STORAGE_INSERTER, "PhP", "SDE", "PwP").with('P', part("pipeQuadruple", MaterialGroup.STEEL.originalName()))
                .with('S', group("gem", "AnySapphire")).with('D', part("gem", MaterialGroup.DIAMOND.originalName()))
                .with('E', new Ingredient("gemAnyEmerald", () -> anyOf(ANY_EMERALD.stream().map(gem -> part("gem", gem)).toList()))));
        addTape(all, TAPE, new Ingredient("paperEmpty", () -> Optional.of(vanilla(Items.PAPER))));
        addTape(all, DUCT_TAPE, new Ingredient("foilAnyPlastic", () -> anyOf(ANY_PLASTIC.stream().map(plastic -> part("foil", plastic)).toList())));
        addTape(all, BRAIN_TAPE, part("foil", MaterialGroup.TUNGSTEN.originalName()));
        return all;
    }

    private static String materialOf(MachineDefinition machine) {
        return machine.parameters().getString("gt.material");
    }

    /** Made of two chests of the same metal, which the original numbers in the same way. */
    private static void addStandard(List<Blueprint> all, MassStorageBlock block) {
        String metal = materialOf(block.definition());
        int number = block.definition().id();
        all.add(Blueprint.block(number, "TCT", "wMd", "TCT").with('T', part("screw", metal)).with('M', part("casingMachine", metal))
                .with('C', item(OldItems.MACHINES, number - MASS_STORAGES)));
    }

    /** Its own material is only a colour, but it is made of an ordinary one. */
    private static void addLogistics(List<Blueprint> all, MassStorageBlock block) {
        int number = block.definition().id();
        int ordinary = number - LOGISTICS_MASS_STORAGES + MASS_STORAGES;
        String metal = GTMassStorage.massStorages().stream().map(DeferredBlock::get).map(MassStorageBlock::definition)
                .filter(machine -> machine.id() == ordinary).map(MassStorageCrafting::materialOf).findFirst().orElseThrow();
        all.add(Blueprint.block(number, "TQT", "wCd", "TMT").with('T', part("screw", metal)).with('M', item(OldItems.MACHINES, ordinary))
                .with('Q', item(OldItems.TECHNOLOGICAL, GENERIC_STORAGE_COVER)).with('C', circuit(4)));
    }

    private static void addBarrels(List<Blueprint> all) {
        all.add(barrel(LEAD_BARREL, anyPlanks(), part("stickLong", "Lead")));
        all.add(barrel(BISMUTH_BARREL, anyPlanks(), part("stickLong", "Bismuth")));
        all.add(barrel(BRONZE_BARREL, anyPlanks(), part("stickLong", "Bronze")));
        all.add(barrel(BRASS_BARREL, anyPlanks(), part("stickLong", "Brass")));
        all.add(barrel(TREATED_BARREL, new Ingredient("plateWoodTreated", () -> treatedPlanks()), part("stickLong", MaterialGroup.IRON_OR_STEEL.originalName())));
        all.add(barrel(IRONWOOD_BARREL, part("plate", "Ironwood"), part("stickLong", MaterialGroup.IRON_OR_STEEL.originalName())));
    }

    private static Blueprint barrel(int number, Ingredient planks, Ingredient hoop) {
        return Blueprint.block(number, "rCs", "PSP", "PSP").with('C', chest()).with('P', planks).with('S', hoop);
    }

    private static void addBoxes(List<Blueprint> all) {
        List<String[]> patterns = List.of(new String[] {"TPT", "PCP", "TPd"}, new String[] {"TPT", "PCP", "dPT"},
                new String[] {"TPd", "PCP", "TPT"}, new String[] {"dPT", "PCP", "TPT"});
        for (int size = 0; size < BOXES; size++) {
            all.add(Blueprint.block(SMALLEST_BOX + size, patterns.get(size)).with('C', chest())
                    .with('P', part("plate", "Plastic")).with('T', part("screw", "Plastic")));
            // Each becomes the next, and the largest the smallest.
            all.add(new Blueprint(OldItems.MACHINES, SMALLEST_BOX + (size + 1) % BOXES, List.of(), Map.of(),
                    List.of(item(OldItems.MACHINES, SMALLEST_BOX + size))));
        }
    }

    private static Blueprint bookshelf(BookshelfBlock block) {
        int number = block.definition().id();
        ShelfWood wood = block.wood();
        if (wood != null) return Blueprint.block(number, "PPP", "sfr", "PPP").with('P', item(wood.planks(), wood.meta()));
        String metal = materialOf(block.definition());
        return Blueprint.block(number, "PTP", "sdh", "PTP").with('T', part("screw", metal)).with('P', part("plate", metal));
    }

    private static Blueprint bottleCrate(BottleCrateBlock block) {
        int number = block.definition().id();
        ShelfWood wood = block.wood();
        if (wood != null) {
            return Blueprint.block(number, "sfr", "PGP", "BPB").with('P', item(wood.planks(), wood.meta())).with('G', glue())
                    .with('B', woodenBolts());
        }
        String metal = materialOf(block.definition());
        return Blueprint.block(number, "CdC", "TCT").with('T', part("screw", metal)).with('C', part("casingSmall", metal));
    }

    private static void addTape(List<Blueprint> all, int number, Ingredient strip) {
        all.add(new Blueprint(OldItems.SMALL_THINGS, number, List.of("PPP", " G "), new TreeMap<>(Map.of('P', strip, 'G', glue())), List.of()));
        Ingredient used = item(OldItems.SMALL_THINGS, number + 1);
        all.add(new Blueprint(OldItems.SMALL_THINGS, number, List.of(), Map.of(), Collections.nCopies(ROLLS_FOR_A_FULL_ONE, used)));
    }

    // Ingredients

    private static Ingredient chest() {
        return new Ingredient("craftingChest", () -> {
            JsonArray chests = new JsonArray();
            chests.add(vanilla(Items.CHEST));
            chests.add(vanilla(Items.TRAPPED_CHEST));
            return Optional.of(chests);
        });
    }

    /** All that exist already, whether they burn or not. */
    private static Ingredient anyPlanks() {
        return new Ingredient("plankAnyWood", () -> {
            JsonArray planks = new JsonArray();
            // It is about planks, so those that are newer than the original fit as well.
            planks.add(ShapedRecipe.tag(ItemTags.PLANKS.location()));
            Set<Item> own = new LinkedHashSet<>();
            for (String fireproof : List.of("", ".fireproof")) {
                for (int meta = 0; meta < KINDS_OF_PLANKS; meta++) own.addAll(OldItems.find(PLANKS + fireproof, meta));
                own.addAll(OldItems.find(PLANKS + "2" + fireproof, 0));
            }
            own.forEach(item -> planks.add(vanilla(item)));
            return Optional.of(planks);
        });
    }

    private static Optional<JsonElement> treatedPlanks() {
        ShelfWood treated = ShelfWood.all().values().stream().filter(wood -> wood.name().equals("treated")).findFirst().orElseThrow();
        return anyOf(List.of(item(treated.planks(), treated.meta()), item(treated.planks() + ".fireproof", treated.meta())));
    }

    private static Ingredient glue() {
        return new Ingredient("itemGlue", () -> {
            List<Ingredient> all = new ArrayList<>();
            for (int wood = 0; wood < BUCKET_WOODS; wood++) all.add(item(OldItems.SMALL_THINGS, WOODEN_BUCKETS_OF_GLUE + wood * BUCKET_VARIANTS));
            BOTTLES_OF_GLUE.forEach(bottle -> all.add(item(BOTTLES, bottle)));
            return anyOf(all);
        });
    }

    private static Ingredient woodenBolts() {
        return new Ingredient("boltAnyWood", () -> anyOf(MaterialCatalog.get().materials().stream()
                .filter(material -> material.hasTag(MaterialTags.WOOD) && !HARDLY_WOOD.contains(material.name()))
                .map(material -> part("bolt", material.name())).toList()));
    }

    /** One of the groups in {@code data/c/tags/item}. */
    private static Ingredient group(String form, String name) {
        return new Ingredient(form + name, () -> Optional.of(ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), name))));
    }

    /** Whatever exists of these. */
    private static Optional<JsonElement> anyOf(List<Ingredient> ingredients) {
        JsonArray all = new JsonArray();
        ingredients.forEach(ingredient -> ingredient.today.get().ifPresent(all::add));
        return all.isEmpty() ? Optional.empty() : Optional.of(all);
    }

    private static Ingredient item(String oldName, int number) {
        return new Ingredient(oldName + ":" + number, () -> OldItems.find(oldName, number).stream().findFirst().map(MassStorageCrafting::vanilla));
    }

    private static JsonObject vanilla(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }

    private static Ingredient circuit(int tier) {
        return new Ingredient("gt:circuit" + tier, () -> Optional.of(ShapedRecipe.tag(CircuitTags.atLeast(tier))));
    }

    private static Ingredient part(String form, String material) {
        return new Ingredient(form + material, () -> {
            MaterialForm found = MaterialCatalog.get().form(form);
            for (MaterialGroup group : MaterialGroup.values()) {
                if (!group.originalName().equals(material)) continue;
                boolean exists = group.members().stream().anyMatch(member -> ShapedRecipe.materialItem(found, member).isPresent());
                return exists ? Optional.of(ShapedRecipe.tag(MaterialItemTags.tagOf(found, material))) : Optional.empty();
            }
            return ShapedRecipe.materialItem(found, MaterialCatalog.get().material(material)).map(item -> item);
        });
    }
}
