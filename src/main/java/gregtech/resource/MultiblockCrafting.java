package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTElectric;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Creates the recipes of large machines and their parts. Dense walls have none, because they are welded.
 *
 * <p>All blocks go by their numbers in the original. A recipe with something that does not exist yet is left out, and appears
 * by itself once {@link OldItems} knows it.
 */
final class MultiblockCrafting {
    static final ResourceLocation WATER = GregTech.id("containers/bucket_of_water");
    private static final List<String> VOLTAGES = List.of("ulv", "lv", "mv", "hv", "ev");

    /** Only the fire bricks take any clay, so there is no {@link MaterialGroup} for it. */
    private static final List<String> CLAYS = List.of("Clay", "ClayBrown", "ClayRed", "Bentonite", "Palygorskite", "Kaolinite");
    private static final int TREATED_PLANKS = 10;
    /** Wooden buckets of nine kinds of wood. The first number is that of an empty one. */
    private static final int WOODEN_BUCKETS = 2000;
    private static final int BUCKET_VARIANTS = 100;
    private static final int BUCKET_WOODS = 9;
    private static final List<Integer> BUCKET_WATERS = List.of(1, 16);

    private static final int DENSE = 20;
    private static final int WALLS = 18000;
    private static final int SMALL_TANKS = 17000;
    private static final int LARGE_TANKS = 17040;
    private static final int CRUCIBLES = 17300;
    private static final int FIRST_TANK = 2;
    private static final int LAST_TANK = 7;
    /** The number of a wall after {@link #WALLS} is that of its tanks and crucible, too. The first two are not metal. */
    private static final Map<Integer, String> METALS = new TreeMap<>(Map.ofEntries(
            Map.entry(2, "StainlessSteel"), Map.entry(3, "Tungstensteel"), Map.entry(4, MaterialGroup.TUNGSTEN.originalName()),
            Map.entry(5, "Adamantium"), Map.entry(6, "Titanium"), Map.entry(7, "Invar"), Map.entry(8, "SteelGalvanized"),
            Map.entry(9, MaterialGroup.STEEL.originalName()), Map.entry(10, "Bronze"), Map.entry(11, "Lead"), Map.entry(12, "TantalumHafniumCarbide")));
    private static final Set<Integer> METALS_FOR_CRUCIBLES = Set.of(2, 3, 4, 5, 6, 7, 9, 12);
    private static final List<String> COILS = List.of("AnnealedCopper", "NiobiumTitanium", "Nichrome", "Carborundum", "OsmiumElemental", "Iridium");

    private static final int STAINLESS_STEEL = WALLS + 2;
    private static final int TUNGSTENSTEEL = WALLS + 3;
    private static final int TITANIUM = WALLS + 6;
    private static final int INVAR = WALLS + 7;
    private static final int STEEL = WALLS + 9;
    private static final int DISTILLATION_TOWER_PART = 18102;

    private static final Ingredient CIRCUIT = circuit(6);
    /** Crystal processors. */
    private static final int DIAMOND = 30501;
    private static final int RUBY = 30502;
    private static final int EMERALD = 30503;
    private static final int SAPPHIRE = 30504;
    private static final int MOTORS = 12000;
    private static final int CONVEYOR_IV = 12045;
    private static final int ROBOT_ARM_MV = 12082;
    private static final int FIELD_GENERATOR_IV = 12105;
    private static final int AIR_VENT = 1022;

    /**
     * @param original its name in the export: that of a group, or of an item with its number
     * @param today    the same in the port, or empty if that does not exist
     */
    record Ingredient(String original, Supplier<Optional<JsonElement>> today) {}

    /** @param result number of the block in the original */
    record Blueprint(int result, List<String> pattern, Map<Character, Ingredient> key) {
        private Blueprint(int result, String... pattern) {
            this(result, List.of(pattern), new TreeMap<>());
        }

        private Blueprint with(char letter, Ingredient ingredient) {
            key.put(letter, ingredient);
            return this;
        }

        private Blueprint with(char letter, String form, String material) {
            return with(letter, part(form, material));
        }

        private void addTo(Map<ResourceLocation, String> files) {
            Optional<Item> item = OldItems.find(OldItems.MACHINES, result).stream().findFirst();
            if (item.isEmpty()) return;
            ShapedRecipe recipe = new ShapedRecipe(pattern);
            for (Map.Entry<Character, Ingredient> entry : key.entrySet()) {
                Optional<JsonElement> ingredient = entry.getValue().today.get();
                if (ingredient.isEmpty()) return;
                recipe.with(entry.getKey(), ingredient.get());
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.get());
            ShapedRecipe.add(files, id, recipe.makes(id, 1));
        }
    }

    private MultiblockCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonArray water = new JsonArray();
        water.add(BuiltInRegistries.ITEM.getKey(Items.WATER_BUCKET).toString());
        for (int wood = 0; wood < BUCKET_WOODS; wood++) {
            for (int filling : BUCKET_WATERS) {
                OldItems.find(OldItems.SMALL_THINGS, WOODEN_BUCKETS + wood * BUCKET_VARIANTS + filling)
                        .forEach(bucket -> water.add(BuiltInRegistries.ITEM.getKey(bucket).toString()));
            }
        }
        TagFiles.add(files, "tags/item/", WATER, water);
        for (int tier = 1; tier < VOLTAGES.size(); tier++) {
            JsonArray batteries = new JsonArray();
            batteries(tier).forEach(battery -> batteries.add(battery.toString()));
            TagFiles.add(files, "tags/item/", batteryTag(tier), batteries);
        }
        blueprints().forEach(blueprint -> blueprint.addTo(files));
    }

    /** All of them, also those that have to wait for something. */
    static List<Blueprint> blueprints() {
        List<Blueprint> all = new ArrayList<>();
        addWallsAndTanks(all);
        addParts(all);
        addProcessors(all);
        addMachines(all);
        addPowerPlants(all);
        return all;
    }

    private static void addWallsAndTanks(List<Blueprint> all) {
        all.add(new Blueprint(WALLS, "CBC", "BWB", "CBC").with('C', clayDust()).with('B', "ingot", "ClayBrick")
                .with('W', new Ingredient("container1000water", () -> Optional.of(ShapedRecipe.tag(WATER)))));
        all.add(new Blueprint(WALLS + 1, "P P", "sLh", "P P").with('P', treatedPlanks()).with('L', "plate", "Lead"));
        METALS.forEach((number, metal) -> all.add(new Blueprint(WALLS + number, "wPP", "hPP").with('P', "plate", metal)));

        all.add(new Blueprint(SMALL_TANKS + 1, " R ", "rMs", " R ").with('M', block(WALLS + 1)).with('R', "ring", "Lead"));
        for (int number = FIRST_TANK; number <= LAST_TANK; number++) {
            String metal = METALS.get(number);
            for (int dense : List.of(0, DENSE)) {
                int small = SMALL_TANKS + dense + number;
                all.add(new Blueprint(small, " R ", "hMs", " R ").with('M', block(WALLS + dense + number)).with('R', "ring", metal));
                all.add(new Blueprint(LARGE_TANKS + dense + number, "PPP", "hMs", "PPP")
                        .with('M', block(small)).with('P', dense == 0 ? "plate" : "plateDense", metal));
            }
        }
        METALS.keySet().stream().filter(METALS_FOR_CRUCIBLES::contains)
                .forEach(number -> all.add(new Blueprint(CRUCIBLES + number, "hMy").with('M', block(WALLS + number))));
    }

    private static void addParts(List<Blueprint> all) {
        for (int number = 0; number < COILS.size(); number++) {
            all.add(new Blueprint(18040 + number, "WWW", "WxW", "WWW").with('W', "wireGt04", COILS.get(number)));
        }
        String copper = MaterialGroup.COPPER.originalName();
        String diamond = MaterialGroup.DIAMOND.originalName();
        all.add(new Blueprint(18100, "TwT", "GMG", "TdT").with('M', "casingMachine", "Tungstensteel")
                .with('T', "screw", "Tungstensteel").with('G', "gearGt", "Tungstensteel"));
        all.add(new Blueprint(18101, "PCP", "hSw", "PCP").with('P', "plate", "Invar").with('C', "plateTriple", copper).with('S', "stickLong", copper));
        all.add(new Blueprint(DISTILLATION_TOWER_PART, "TPT", "hOd", "TPT").with('T', "screw", "StainlessSteel")
                .with('P', "plate", "StainlessSteel").with('O', "pipeSmall", "StainlessSteel"));
        all.add(new Blueprint(18103, "DHD", "GMG", "DHD").with('M', "casingMachineDense", "Tungstensteel")
                .with('D', "gem", diamond).with('H', "toolHeadDrill", "Tungstensteel").with('G', "gearGt", "Tungstensteel"));
        all.add(new Blueprint(18104, "PWP", "WSW", "PWP").with('P', "plate", "SteelGalvanized")
                .with('W', "wireGt01", "NiobiumTitanium").with('S', "stick", "Iridium"));
        all.add(new Blueprint(18105, "WwW", "WMW", "CCC").with('M', "casingMachine", "StainlessSteel").with('W', "wireGt01", "Platinum").with('C', CIRCUIT));
        all.add(new Blueprint(18106, "GGG", "PMP", "PwP").with('M', "casingMachine", "Titanium")
                .with('G', "gearGt", "Titanium").with('P', "pipeMedium", "Titanium"));
        all.add(new Blueprint(18107, "DDD", "GDG", "GMG").with('M', "casingMachineDouble", "Tungstensteel")
                .with('D', "gem", diamond).with('G', "gearGt", "Tungstensteel"));
        all.add(new Blueprint(18108, "DGD", "GwG", "GMG").with('M', "casingMachineDouble", "Tungstensteel")
                .with('D', "plateGem", diamond).with('G', "gearGt", "Tungstensteel"));
        all.add(new Blueprint(18299, "VwV", "CMC", "EdE").with('M', "casingMachine", "SteelGalvanized")
                .with('V', technological(AIR_VENT)).with('C', circuit(3)).with('E', technological(MOTORS + 1)));
    }

    private static void addProcessors(List<Blueprint> all) {
        List<Integer> crystals = List.of(DIAMOND, RUBY, EMERALD, SAPPHIRE);
        addProcessor(all, 18200, DIAMOND, SAPPHIRE, RUBY, EMERALD);
        for (int number = 0; number < crystals.size(); number++) {
            int crystal = crystals.get(number);
            addProcessor(all, 18201 + number, crystal, crystal, crystal, crystal);
        }
    }

    private static void addProcessor(List<Blueprint> all, int result, int topLeft, int topRight, int bottomLeft, int bottomRight) {
        all.add(new Blueprint(result, "ACB", "CMC", "DCE").with('M', "casingMachine", "SteelGalvanized").with('C', CIRCUIT)
                .with('A', technological(topLeft)).with('B', technological(topRight)).with('D', technological(bottomLeft)).with('E', technological(bottomRight)));
    }

    private static void addMachines(List<Blueprint> all) {
        String iron = MaterialGroup.IRON_OR_STEEL.originalName();
        all.add(new Blueprint(17000, "hRT", "PMR", "dRT").with('M', block(WALLS))
                .with('R', "stick", iron).with('P', "plate", iron).with('T', "screw", iron));
        all.add(controlled(17100, "CMC", "RCR").with('M', block(18100)));
        all.add(new Blueprint(17101, "PPP", "PMP", "PPP").with('M', block(DISTILLATION_TOWER_PART)).with('P', "pipeNonuple", "StainlessSteel"));
        all.add(controlled(17102, "PSP", "PSP", "RMC").with('M', block(STAINLESS_STEEL))
                .with('P', "plateDense", "StainlessSteel").with('S', "stickLong", "StainlessSteel"));
        all.add(controlled(17103, "CMC", "RCR").with('M', block(18105)));
        all.add(controlled(17104, "CRC", "PMP", "APA").with('M', block(STAINLESS_STEEL))
                .with('P', "plateDense", "StainlessSteel").with('A', technological(ROBOT_ARM_MV)));
        all.add(controlled(17105, "CRC", "PMP", "PPP").with('M', block(STAINLESS_STEEL)).with('P', "plateDense", "StainlessSteel"));
        all.add(controlled(17106, "PPP", "PwP", "RMC").with('M', block(INVAR)).with('P', "plateDense", "Invar"));
        all.add(controlled(17107, "GGG", "SwS", "RMC").with('M', block(TITANIUM)).with('G', "gearGt", "Titanium").with('S', "stick", "Titanium"));
        all.add(controlled(17108, "GSG", "SGS", "RMC").with('M', block(TUNGSTENSTEEL))
                .with('G', "gearGt", "Tungstensteel").with('S', "gearGtSmall", "Tungstensteel"));
        all.add(controlled(17109, "SGS", "GSG", "RMC").with('M', block(TUNGSTENSTEEL))
                .with('G', "gearGt", "Tungstensteel").with('S', "gearGtSmall", "Tungstensteel"));
        all.add(controlled(17110, "CPC", "PAP", "RMR").with('M', block(TUNGSTENSTEEL + DENSE))
                .with('P', "plateDense", "Tungstensteel").with('A', technological(ROBOT_ARM_MV)));
        all.add(new Blueprint(17111, "PPP", "PMP", "PPP").with('M', block(DISTILLATION_TOWER_PART))
                .with('P', "pipeNonuple", MaterialGroup.COPPER.originalName()));
        all.add(controlled(17112, "CRC", "PMP", "PPP").with('M', block(STAINLESS_STEEL + DENSE)).with('P', "plateDense", "StainlessSteel"));
        all.add(controlled(17113, "PPP", "CRC", "PMP").with('M', block(STAINLESS_STEEL)).with('P', "plateDense", "StainlessSteel"));
        all.add(controlled(17114, "GSG", "GSG", "RMC").with('M', block(STEEL)).with('G', "gearGt", MaterialGroup.STEEL.originalName())
                .with('S', "gearGtSmall", MaterialGroup.STEEL.originalName()));
        all.add(new Blueprint(17198, "FFF", "FMF", "FFF").with('M', block(TUNGSTENSTEEL)).with('F', technological(FIELD_GENERATOR_IV)));
        all.add(new Blueprint(17199, "FFF", "FMF", "FFF").with('M', block(18031)).with('F', technological(FIELD_GENERATOR_IV)));
        all.add(controlled(17996, "CSC", "RMR", "CEC").with('M', "casingMachine", "SteelGalvanized")
                .with('S', "gem", "NetherStar").with('E', "gem", "EnderEye"));
        all.add(new Blueprint(17997, "CCC", "RMR", "CCC").with('M', "casingMachine", "SteelGalvanized")
                .with('C', CIRCUIT).with('R', technological(EMERALD)));
        all.add(new Blueprint(17998, "CWC", "RMR", "CWC").with('M', "casingMachine", MaterialGroup.TUNGSTEN.originalName())
                .with('C', CIRCUIT).with('R', technological(SAPPHIRE)).with('W', "wireGt16", "NiobiumTitanium"));
        all.add(controlled(17999, "RYR", "CMC", "GIG").with('M', "casingMachineDense", "Titanium").with('Y', technological(CONVEYOR_IV))
                .with('G', "gearGt", "Tungstensteel").with('I', "toolHeadDrill", "Tungstensteel"));
    }

    /** With the best circuits and a processor of ruby, which stands for control. */
    private static Blueprint controlled(int result, String... pattern) {
        return new Blueprint(result, pattern).with('C', CIRCUIT).with('R', technological(RUBY));
    }

    /** Boilers, turbines and dynamos, which all start from a dense wall. */
    private static void addPowerPlants(List<Blueprint> all) {
        String copper = MaterialGroup.COPPER.originalName();
        all.add(new Blueprint(17197, "DDD", "PMP", "DDD").with('M', block(18024))
                .with('D', "plateDense", "AnnealedCopper").with('P', "pipeHuge", copper));
        List<Integer> boilers = List.of(2, 6, 3, 5, 7);
        for (int number = 1; number <= boilers.size(); number++) {
            int metal = boilers.get(number - 1);
            all.add(new Blueprint(17200 + number, "PPh", "PMP", "wPP").with('M', block(WALLS + DENSE + metal)).with('P', "plateDense", METALS.get(metal)));
        }
        List<String> blades = List.of("Magnalium", "Trinitanium", "Graphene", "Vibramantium");
        List<String> gasWalls = List.of("Invar", "Tungstensteel", "Tungsten", "Adamantium");
        for (int number = 1; number <= blades.size(); number++) {
            int metal = boilers.get(number - 1);
            Ingredient wall = block(WALLS + DENSE + metal);
            all.add(new Blueprint(17210 + number, "PPP", "PMP", "PPP").with('M', wall).with('P', "blockPlate", blades.get(number - 1)));
            all.add(new Blueprint(17220 + number, "SwS", "CMC", "SBS").with('M', wall).with('S', "stickLong", METALS.get(metal))
                    .with('C', CIRCUIT).with('B', battery(1)));
            all.add(new Blueprint(17230 + number, "PwP", "BMC", "PEP").with('M', block(17210 + number)).with('P', "plateDense", gasWalls.get(number - 1))
                    .with('C', CIRCUIT).with('B', battery(number)).with('E', technological(MOTORS + number)));
        }
    }

    /** @param material name of a material, or of a {@link MaterialGroup} */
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

    private static Ingredient clayDust() {
        return new Ingredient("dustAnyClay", () -> {
            JsonArray dusts = new JsonArray();
            CLAYS.forEach(clay -> ShapedRecipe.materialItem(MaterialCatalog.get().form("dust"), MaterialCatalog.get().material(clay)).ifPresent(dusts::add));
            return dusts.isEmpty() ? Optional.empty() : Optional.of(dusts);
        });
    }

    /** Ordinary and fireproof ones, which count as plates of treated wood. */
    private static Ingredient treatedPlanks() {
        return new Ingredient("plateWoodTreated", () -> {
            JsonArray planks = new JsonArray();
            for (String block : List.of("gregtech:gt.block.planks", "gregtech:gt.block.planks.fireproof")) {
                OldItems.find(block, TREATED_PLANKS).forEach(item -> planks.add(ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item))));
            }
            return planks.isEmpty() ? Optional.empty() : Optional.of(planks);
        });
    }

    private static Ingredient circuit(int tier) {
        return new Ingredient("gt:circuit" + tier, () -> Optional.of(ShapedRecipe.tag(CircuitTags.atLeast(tier))));
    }

    private static Ingredient battery(int tier) {
        return new Ingredient("gt:re-battery" + tier, () -> batteries(tier).findAny().map(battery -> ShapedRecipe.tag(batteryTag(tier))));
    }

    /** Any chemistry will do, but crystals are not in this group. */
    private static Stream<ResourceLocation> batteries(int tier) {
        return GTElectric.batteries().filter(battery -> !battery.get().type().look().isCrystal())
                .filter(battery -> battery.get().type().tier().equals(VOLTAGES.get(tier))).map(battery -> battery.getId());
    }

    private static ResourceLocation batteryTag(int tier) {
        return GregTech.id("batteries/" + VOLTAGES.get(tier));
    }

    private static Ingredient block(int number) {
        return item(OldItems.MACHINES, number);
    }

    private static Ingredient technological(int number) {
        return item(OldItems.TECHNOLOGICAL, number);
    }

    private static Ingredient item(String oldName, int number) {
        return new Ingredient(oldName + ":" + number, () -> OldItems.find(oldName, number).stream().findFirst()
                .map(item -> ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item))));
    }
}
