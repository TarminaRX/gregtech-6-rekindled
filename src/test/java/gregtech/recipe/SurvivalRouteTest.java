package gregtech.recipe;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.crucible.FoundryBlock;
import gregtech.machine.crucible.ItemContents;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.machine.melting.MoldShapes;
import gregtech.machine.multiblock.LargeMachineBlock;
import gregtech.machine.multiblock.Structure;
import gregtech.machine.multiblock.structure.Structures;
import gregtech.material.Composition;
import gregtech.material.Material;
import gregtech.machine.electric.ConverterKind;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ProcessingStep;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.recipe.pieces.PieceRules;
import gregtech.registry.GTBottles;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTElectric;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTPipes;
import gregtech.registry.GTRotation;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTSteamMachines;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.registry.GTWires;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.RockToolRecipe;
import gregtech.tool.ToolAssemblyRecipe;
import gregtech.worldgen.WorldgenData;
import com.google.common.base.Suppliers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Finds out what a player can make with everything the port has so far.
 *
 * <p>Three things are assumed: that every ore that generates can be found, that anvils have all recipes of the original,
 * and that vanilla items can be had one way or another.
 */
@Timeout(400) // It plays through whole ages, and slower computers need longer.
@ExtendWith(EphemeralTestServerProvider.class)
class SurvivalRouteTest {
    private static final Set<String> MACHINES_WITHOUT_ALLOYS =
            Set.of("burning_box/solid/brick", "burning_box/solid/lead", "burning_box/solid/bismuth");

    /** Those of steel are only possible thanks to loot, see below. Those of titanium and tungsten need later machines. */
    private static final Set<String> WITH_CRUCIBLES = Set.of(
            "burning_box/solid/brick", "burning_box/solid/lead", "burning_box/solid/bismuth", "burning_box/solid/bronze",
            "burning_box/solid/arsenic_copper", "burning_box/solid/arsenic_bronze", "burning_box/solid/invar",
            "burning_box/solid/chromium", "burning_box/solid/netherite", "burning_box/solid/steel", "oven/invar", "oven/steel",
            "melter", "fermenter", "distillery/steel", "dryer/steel", "dryer/invar", "roaster/steel", "roaster/invar", "laminator/steel", "laminator/invar",
            "steam_cracker/steel", "steam_cracker/invar", "catalytic_cracker/steel", "catalytic_cracker/invar",
            "crystallisation_crucible/steel", "crystallisation_crucible/invar", "extruder/steel");

    /** These run on a turbine. The better buzzsaws have a blade of cobalt brass, which takes aluminium. */
    private static final Set<String> FORMING_MACHINES = Stream.concat(Stream.of("buzzsaw/bronze"),
            Stream.of("lathe", "rolling_mill", "roll_bender", "roll_former", "cluster_mill", "wiremill", "sanding_machine")
                    .flatMap(machine -> Stream.of(machine + "/bronze", machine + "/steel"))).collect(Collectors.toSet());

    /** These run on an engine. */
    private static final Set<String> PUSH_MACHINES = pushMachines("bronze", "steel");
    private static final Set<String> ALL_PUSH_MACHINES = pushMachines("bronze", "steel", "titanium", "tungstensteel");

    /** All the others are of metals that need later machines. */
    private static final Set<String> STEAM_MACHINES = Set.of(
            "boiler/steam/lead", "boiler/steam/bismuth", "boiler/steam/bronze", "boiler/steam/arsenic_copper",
            "boiler/steam/arsenic_bronze", "boiler/steam/invar", "boiler/steam/steel", "boiler/steam/chromium",
            "boiler/steam/netherite", "boiler/steam/ultimet", "engine/steam/lead", "engine/steam/tin_alloy",
            "engine/steam/bronze", "engine/steam/arsenic_copper", "engine/steam/arsenic_bronze", "engine/steam/brass",
            "engine/steam/invar", "engine/steam/steel", "engine/steam/chromium");

    /** @param inputs what can be used for each ingredient */
    private record Pressing(List<List<Item>> inputs, Optional<ItemStack> output) {}

    /** Every recipe of a press. Its test makes sure that they work. */
    private static final List<Pressing> PRESSING = ReferenceRecipes.all("press").stream().map(recipe -> new Pressing(
            ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(input -> OriginalItems.itemsFor(input.getAsJsonObject())).toList(),
            OriginalItems.stackFor(recipe.getAsJsonArray("outputs").get(0).getAsJsonObject()))).toList();

    /** Everything that can be joined or split in a crafting grid. */
    private static final List<PieceRules.Example> PIECES = PieceRules.examples().toList();

    private static final List<String> EARLY_METALS = List.of("arsenic_bronze", "arsenic_copper", "brass", "bronze");
    /** Every size of axle in these metals, the crank and the turbines whose rotors are of metals within reach. */
    private static final Set<String> TURNING = Stream.concat(
            Stream.of("small", "medium", "large", "huge").flatMap(size -> Stream.concat(EARLY_METALS.stream(), Stream.of("iridium", "steel"))
                    .map(metal -> "axle/" + size + "/" + metal)),
            Stream.of("crank", "turbine/steam/brass", "turbine/steam/bronze", "turbine/steam/chromium", "turbine/steam/invar",
                    "turbine/steam/steel")).collect(Collectors.toSet());
    /** Those of steel need real lubricant instead of cooking oil. */
    private static final Set<String> GREASED = Stream.of("gearbox/", "transformer/rotation/", "engine/rotation/")
            .flatMap(kind -> EARLY_METALS.stream().map(metal -> kind + metal)).collect(Collectors.toSet());

    private static final Set<String> MAGNETIC = Set.of("polarizer/stainless_steel", "polarizer/chromium",
            "magnetic_separator/stainless_steel", "magnetic_separator/chromium");
    private static final List<String> SPINNING_MACHINES =
            List.of("shredder", "centrifuge", "mixer", "burner_mixer", "pressure_washer", "sluice", "loom");
    /** The better tiers are of titanium and tungstensteel. */
    private static final Set<String> SPINNING = SPINNING_MACHINES.stream().filter(machine -> !machine.equals("shredder"))
            .flatMap(machine -> Stream.of(machine + "/bronze", machine + "/steel")).collect(Collectors.toSet());
    /** What the tungsten makes possible that comes out of sluices and centrifuges. */
    private static final Set<String> WITH_TUNGSTEN = Stream.of(
            Stream.of("burning_box/solid/tungsten", "burning_box/solid/tungstensteel", "burning_box/solid_dense/tungsten",
                    "burning_box/solid_dense/tungstensteel", "smelter/steel", "extruder/invar"),
            Stream.of("oven", "distillery", "roaster", "dryer", "laminator", "extruder", "crystallisation_crucible", "catalytic_cracker", "steam_cracker")
                    .map(machine -> machine + "/tungsten_carbide"),
            Stream.of("crusher", "sifter", "squeezer", "compressor", "press", "lathe", "rolling_mill", "roll_bender", "roll_former",
                    "cluster_mill", "wiremill", "sanding_machine").map(machine -> machine + "/tungstensteel"),
            SPINNING_MACHINES.stream().map(machine -> machine + "/tungstensteel")).flatMap(Function.identity()).collect(Collectors.toSet());

    /** The recipes of machines with so many slots that trying every combination would take too long. Foam is of no use yet. */
    private static final Supplier<Map<String, List<MachineRecipe>>> LISTED_RECIPES = Suppliers.memoize(() -> {
        Map<String, List<MachineRecipe>> recipes = new HashMap<>();
        for (String machine : List.of("mixer", "electric_mixer")) recipes.put(machine, MixerRecipes.exported().recipes());
        Map.of("burner_mixer", "burnmixer", "loom", "loom", "electric_loom", "loom", "slicer", "slicer", "lightning_processor", "lightning",
                "canning_machine", "canner", "injector", "injector", "electrolyzer", "electrolyzer", "cryo_mixer", "cryomixer")
                .forEach((machine, map) -> recipes.put(machine, ExportedRecipes.of("gt.recipe." + map).recipes()));
        // These also have recipes that need a single item, so they are tried as well.
        Map.of("laser_welder", "welder", "multiblock/implosion_compressor", "implosioncompressor", "multiblock/large_autoclave", "autoclave")
                .forEach((machine, map) -> recipes.put(machine, ExportedRecipes.of("gt.recipe." + map).recipes()));
        recipes.put("multiblock/large_batch_mixer", recipes.get("mixer"));
        recipes.put("multiblock/large_electrolyzer", recipes.get("electrolyzer"));
        return recipes;
    });
    /** Trying these with one item and one tool finds more than the lists have. */
    private static final Set<String> LISTED_IN_PART = Set.of("laser_welder", "multiblock/large_autoclave");

    private static final Supplier<List<MachineRecipe>> LAMINATING = Suppliers.memoize(() -> ExportedRecipes.of("gt.recipe.laminator").recipes());

    private static final List<String> AIRS = List.of("air", "netherair", "enderair");

    private static final CrucibleProcess.Surroundings NOTHING_AROUND = new CrucibleProcess.Surroundings() {
        @Override
        public void fizz() {}

        @Override
        public void boilAway(Material material, long amount) {}

        @Override
        public void explode(long strength) {}

        @Override
        public void dissolve() {}

        @Override
        public void meltDown(long temperature) {}
    };

    final Set<Item> owned = new HashSet<>();
    private final Set<Material> molten = new HashSet<>();
    private final Set<Fluid> fluids = new HashSet<>();
    private boolean canBuildEngines = true;
    boolean canSpin;
    /** Whether machines that need time, electricity or what comes from it are used as well. */
    boolean canElectrify;

    private record Progress(Set<Item> owned, Set<Material> molten, Set<Fluid> fluids) {}

    private static Progress afterFirstMachines;

    @Test
    void oresAreEnoughForAllToolsAndTheFirstBurningBoxes(MinecraftServer server) {
        startWithOres();
        craftEverything(server);
        // Rubber for a plunger takes trees and a machine.
        GTTools.all().stream().filter(tool -> tool != GTTools.PLUNGER).forEach(tool -> assertTrue(owned.contains(tool.get()), tool.getId().toString()));
        assertTrue(craftedMachines().containsAll(MACHINES_WITHOUT_ALLOYS));
    }

    /** The first crucible and mold are of clay or stone. What they make gives better ones, and so on. */
    @Test
    void cruciblesLeadToBronzeAndTheFirstOvens(MinecraftServer server) {
        startWithFirstMachines(server);
        for (String block : List.of("crucible/stone", "mold/stone", "crucible/ceramic", "mold/ceramic", "crucible/bronze", "mold/bronze",
                "basin/bronze", "faucet/bronze", "crossing/bronze", "drum/bronze", "tap/ceramic", "funnel/ceramic", "measuring_pot/ceramic", "thermometer")) {
            assertTrue(owned.contains(BuiltInRegistries.ITEM.get(GregTech.id(block))), block);
        }
        assertTrue(owns("ingot", "Bronze"));
        // A compressor makes dense plates of copper, and hammers do the rest.
        assertReached(firstMachines(), craftedMachines());
    }

    /** More is always welcome. */
    private static void assertReached(Set<String> expected, Set<String> actual) {
        Set<String> missing = new TreeSet<>(expected);
        missing.removeAll(actual);
        assertEquals(Set.of(), missing);
    }

    private static Set<String> firstMachines() {
        Set<String> machines = withVariants(WITH_CRUCIBLES, "burning_box/solid/", "burning_box/solid_dense/");
        machines.remove("burning_box/solid_dense/brick");
        machines.addAll(PUSH_MACHINES);
        machines.addAll(FORMING_MACHINES);
        machines.addAll(SPINNING);
        machines.addAll(MAGNETIC);
        // It takes nothing but wires, which are of gold and iron for HV.
        machines.addAll(List.of("bath", "coagulator", "generifier", "autoclave", "lightning_processor/hv"));
        return machines;
    }

    /** Steel takes air, and only engines blow it in. */
    @Test
    void steamEnginesLeadToSteel(MinecraftServer server) {
        startWithOres();
        assertEquals(Set.of(Items.SADDLE, Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS,
                Items.CHAINMAIL_BOOTS), steelLoot());
        owned.removeAll(steelLoot());
        craftAndCastEverything(server);
        assertTrue(owns("ingot", "WroughtIron"));
        assertTrue(owns("ingot", "Steel"));
        assertTrue(craftedMachines().contains("oven/steel"));
        assertReached(withVariants(STEAM_MACHINES, "/steam/", "/steam_strong/"), craftedSteamMachines());
    }

    /** Dense plates come from a compressor, which needs an engine. The first one therefore has to be an ordinary one. */
    @Test
    void withoutAnEngineNothingIsDense(MinecraftServer server) {
        startWithOres();
        canBuildEngines = false;
        craftAndCastEverything(server);
        assertTrue(craftedMachines().containsAll(WITH_CRUCIBLES));
        assertTrue(craftedMachines().contains("compressor/bronze"), "It is only missing its power");
        assertTrue(craftedMachines().stream().noneMatch(machine -> machine.startsWith("burning_box/solid_dense/")));
        assertTrue(craftedSteamMachines().stream().noneMatch(machine -> machine.contains("/steam_strong/")));
    }

    /** The given machines and the same ones of thicker plates. */
    private static Set<String> withVariants(Set<String> machines, String usual, String strong) {
        Set<String> all = new TreeSet<>(machines);
        machines.forEach(machine -> all.add(machine.replace(usual, strong)));
        return all;
    }

    /**
     * Steam turbines and axles only need crucibles and an anvil. Gearboxes also take a bottle of oil, which comes from a
     * squeezer, so this adds one.
     */
    @Test
    void bronzeIsEnoughForRotation(MinecraftServer server) {
        startWithFirstMachines(server);
        assertReached(new TreeSet<>(TURNING), craftedOf(GTRotation.all().values().stream()));

        owned.add(GTBottles.byFluid().get("seedoil").get());
        craftEverything(server);
        Set<String> greased = craftedOf(GTRotation.all().values().stream());
        greased.removeAll(TURNING);
        assertEquals(new TreeSet<>(GREASED), greased);
    }

    @Test
    void withoutAnEngineThereIsNoSteel(MinecraftServer server) {
        startWithOres();
        owned.removeAll(steelLoot());
        canBuildEngines = false;
        craftAndCastEverything(server);
        assertTrue(owns("ingot", "WroughtIron"));
        assertFalse(owns("ingot", "Steel"));
        assertFalse(craftedMachines().contains("oven/steel"));
        assertTrue(craftedMachines().contains("oven/invar"), "Iron and nickel are enough for an oven");
    }

    /** The original says that saddles and chain mail contain steel, and a ceramic crucible gets hot enough to melt it. */
    @Test
    void lootIsEnoughForTheSteelOven(MinecraftServer server) {
        startWithFirstMachines(server);
        assertTrue(owns("casingMachine", "Steel"));
        assertTrue(craftedMachines().contains("oven/steel"));
    }

    private Set<Item> steelLoot() {
        return owned.stream()
                .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"))
                .filter(item -> ItemContents.of(new ItemStack(item)).stream().flatMap(List::stream)
                        .map(part -> MaterialCatalog.get().material(part.material()).resultOf(ProcessingStep.SMELTING).material())
                        .anyMatch("Steel"::equals))
                .collect(Collectors.toSet());
    }

    /** Machines run with their real recipes. What they make goes into the next ones. */
    @Test
    void heatMachinesLeadFurther(MinecraftServer server) {
        startWithFirstMachines(server);
        assertTrue(owned.contains(vent()), "Roasters need air for sulfur dioxide");
        runAndCraftEverything(server);
        for (String fluid : List.of("ic2biomass", "molten.bronze", "ic2distilledwater", "sulfurdioxide")) assertTrue(fluids.contains(GTFluids.get(fluid)), fluid);
        assertReached(firstMachines(), craftedMachines());

        // Small piles of diamond dust come off an anvil, and a crafting grid joins them. The better extruders take tungsten
        // carbide, which is out of reach.
        assertTrue(owns("chemtube", "Empty"), "The low heat extruder makes glass tubes");
    }

    /** What the machines on a turbine make, or what the smallest pieces of a material can be joined to. */
    @Test
    void turbinesLeadToFineWireAndLenses(MinecraftServer server) {
        startWithFirstMachines(server);
        assertTrue(owned.contains(GTTools.MAGNIFYING_GLASS.get()));
        assertTrue(owned.contains(BuiltInRegistries.ITEM.get(GregTech.id("circuit_wiring/copper"))));
        assertTrue(owns("lens", "Glass"));
        assertTrue(owns("plateGemTiny", "Diamond"));
        assertFalse(owns("lens", "Diamond"), "It takes a better buzzsaw or a large gem");
        for (String form : List.of("wireFine", "stick", "screw", "round", "plateTiny", "foil", "spring", "springSmall", "ring")) {
            assertTrue(owns(form, "Copper"), form);
        }
        assertTrue(owns("dust", "Diamond"));
        assertTrue(owns("railGt", "Steel"));
    }

    /**
     * Shredders, mixers and the like run on a crank or a turbine. Sluices and centrifuges get what is hidden in ores, and
     * mixers make lubricant for the better gearboxes.
     */
    @Test
    void spinningMachinesLeadFurther(MinecraftServer server) {
        startWithFirstMachines(server);
        runAndCraftEverything(server);
        assertReached(new TreeSet<>(SPINNING), craftedSpinningMachines());
        Set<String> turning = craftedOf(GTRotation.all().values().stream());
        assertFalse(owns("ingot", "Cadmium"));

        canSpin = true;
        runAndCraftEverything(server);
        // Seed oil comes from a squeezer, and a mixer stirs redstone into it.
        assertTrue(owned.contains(GTBottles.lubricant().get()));
        Set<String> greased = craftedOf(GTRotation.all().values().stream());
        greased.removeAll(turning);
        assertTrue(greased.containsAll(GREASED), greased.toString());
        assertTrue(greased.containsAll(Set.of("gearbox/steel", "transformer/rotation/steel", "engine/rotation/steel")), greased.toString());

        // A sluice and a centrifuge get out of ores what does not generate by itself, and chemistry begins.
        for (String metal : List.of("Cadmium", "Gallium", "Germanium", "Indium", "Lithium", "Neodymium", "Rhodium", "Ruthenium")) {
            assertTrue(owns("ingot", metal), metal);
        }
        for (String form : List.of("crushedPurified", "crushedCentrifugedTiny")) assertTrue(owns(form, "Galena"));
        for (String fluid : List.of("sluicejuice", "lubricant", "sulfuricacid", "hydrochloricacid", "glue", "chlorine")) {
            assertTrue(fluids.contains(GTFluids.get(fluid)), fluid);
        }
        // Shredders take plates of diamond. A saw cuts them from flawless ones, which come out of a sifter.
        assertTrue(owns("plateGem", "Diamond"));
        Set<String> all = firstMachines();
        all.addAll(WITH_TUNGSTEN);
        all.addAll(Set.of("shredder/bronze", "shredder/steel"));
        // The first two tiers wait for galvanized steel and aluminium.
        all.addAll(Set.of("freezer/t3", "freezer/t4", "cryo_mixer/t3", "cryo_mixer/t4"));
        assertReached(all, craftedMachines());
    }

    private Set<String> craftedSpinningMachines() {
        return craftedOf(GTMachines.basicMachines().stream().filter(machine -> SPINNING_MACHINES.contains(machine.get().type().path())));
    }

    /** Every machine that can be crafted and turned, with everything there is. */
    private void runSpinningMachines() {
        long power = rotation();
        for (String name : SPINNING_MACHINES) {
            for (DeferredBlock<BasicMachineBlock> tier : GTMachines.basicMachines(name)) {
                if (!owned.contains(tier.asItem()) || power < tier.get().processSettings().limits().minimum()) continue;
                long limit = Math.min(power, tier.get().processSettings().limits().maximum());
                List<MachineRecipe> listed = LISTED_RECIPES.get().get(name);
                if (listed == null) run(tier.get(), limit);
                else listed.stream().filter(recipe -> recipe.energyPerTick() <= limit && hasIngredientsOf(recipe)).forEach(this::addResults);
            }
        }
        // Bottles are filled by hand.
        GTBottles.byFluid().forEach((fluid, bottle) -> {
            if (fluids.contains(GTFluids.get(fluid))) owned.add(bottle.get());
        });
    }

    /** What the best turbine gives, or a player at a crank. */
    private long rotation() {
        long crank = owned.contains(GTRotation.crank().asItem()) ? 16 : 0;
        return !hasSteam() ? crank : GTRotation.steamTurbines().stream()
                .filter(turbine -> owned.contains(turbine.asItem()))
                .mapToLong(turbine -> turbine.get().definition().parameters().getLong("gt.output")).reduce(crank, Math::max);
    }

    private boolean hasIngredientsOf(MachineRecipe recipe) {
        return recipe.inputs().stream().allMatch(input -> owned.contains(input.item().getItem()))
                && recipe.fluidInputs().stream().allMatch(fluid -> fluids.contains(fluid.getFluid()));
    }

    private void addResults(MachineRecipe recipe) {
        recipe.outputs().forEach(output -> add(output.item()));
        recipe.fluidOutputs().forEach(fluid -> fluids.add(fluid.getFluid()));
    }

    /**
     * Wires need nothing but plates and a wire cutter, and those of 15 metals are within reach. What turns or strikes also
     * needs a magnetic rod, which only a polarizer makes, and cables rubber. The rest is of metals that need later machines.
     */
    @Test
    void wiresAreThereBeforeAnyElectricity(MinecraftServer server) {
        startWithFirstMachines(server);
        // There are no single steps to 11 and 13 times the thickness.
        Growth.atLeast(15 * 14, craftedOf(GTWires.wires()).size(), "wires");
        for (String wire : List.of("wire_gt01/tin", "wire_gt16/copper", "wire_gt02/constantan", "wire_gt08/nichrome")) {
            assertTrue(craftedOf(GTWires.wires()).contains(wire), wire);
        }
        Set<String> electric = new TreeSet<>(Set.of("heater/electric/ev", "magnet/electric/hv", "magnet/electric/ev",
                "transformer/electric/ulv_lv", "transformer/electric/hv_ev", "transformer/electric/ev_iv", "transformer/electric/luv_zpm"));
        assertReached(electric, craftedOf(GTElectric.machines()));

        // Once there are a polarizer, a bath for galvanized steel and rubber, the whole first tier follows.
        for (String metal : List.of("IronMagnetic", "SteelGalvanized", "Rubber")) {
            for (String form : List.of("ingot", "plate", "plateDouble", "plateTriple", "stick", "stickLong", "screw", "gearGt")) {
                add(MaterialItemLookup.stack(form, MaterialCatalog.get().material(metal), 1));
            }
        }
        craftEverything(server);
        electric.addAll(Set.of("dynamo/electric/lv", "motor/electric/lv", "heater/electric/lv", "engine/electric/lv", "magnet/electric/lv",
                "transformer/electric/lv_mv"));
        assertReached(electric, craftedOf(GTElectric.machines()));
        assertTrue(craftedOf(GTWires.wires()).containsAll(Set.of("cable_gt01/tin", "cable_gt02/copper")));
    }

    void runAndCraftEverything(MinecraftServer server) {
        int before;
        do {
            before = owned.size() + fluids.size();
            runHeatMachines();
            if (canSpin) runSpinningMachines();
            if (canElectrify) {
                runElectricMachines();
                runLargeMachines();
            }
            craftAndCastEverything(server);
        } while (owned.size() + fluids.size() > before);
    }

    /** Every machine that can be crafted, with everything there is. */
    private void runHeatMachines() {
        fluids.addAll(List.of(GTFluids.get("water"), GTFluids.get("lava")));
        if (canBuildEngines) fluids.add(GTFluids.get("steam"));
        // A vent catches it. The player is assumed to get to the Nether and the End.
        if (owned.contains(vent())) AIRS.forEach(air -> fluids.add(GTFluids.get(air)));
        runAll(EnergyType.HEAT);
    }

    private static Item vent() {
        return BuiltInRegistries.ITEM.get(GregTech.id("cover/vent"));
    }

    /** Those that only take time, and whatever a dynamo can drive, also through magnets, lasers and coolers. */
    private void runElectricMachines() {
        runAll(EnergyType.TIME);
        // It wraps thicker wires in rubber, which takes two things at once.
        if (!craftedOf(GTMachines.basicMachines("laminator").stream()).isEmpty()) {
            LAMINATING.get().stream().filter(this::hasIngredientsOf).forEach(this::addResults);
        }
        long voltage = strongest(ConverterKind.DYNAMO, rotation());
        runWith(EnergyType.ELECTRICITY, voltage);
        runWith(EnergyType.MAGNETISM, strongest(ConverterKind.MAGNET, voltage));
        runWith(EnergyType.LIGHT, strongest(ConverterKind.LASER, voltage));
        runWith(EnergyType.COLD, strongest(ConverterKind.COOLER, voltage));
    }

    /** Every large machine whose main block and parts can be crafted. */
    private void runLargeMachines() {
        long voltage = strongest(ConverterKind.DYNAMO, rotation());
        GTMultiblocks.largeMachines().stream().map(DeferredBlock::get).filter(this::canBuild).forEach(machine -> {
            if (machine.type().recipes().name().equals("furnace")) return; // Vanilla's furnace is part of the crafting.
            long power = switch (machine.processSettings().energyType()) {
                case HEAT, TIME -> Long.MAX_VALUE;
                case ROTATION -> Math.max(rotation(), strongest(ConverterKind.MOTOR, voltage));
                case ELECTRICITY -> voltage;
                case COLD -> strongest(ConverterKind.COOLER, voltage);
                case QUANTUM -> strongest(ConverterKind.QUANTUM_ENERGIZER, strongest(ConverterKind.LASER, voltage));
                default -> 0;
            };
            if (power < machine.processSettings().limits().minimum()) return;
            long limit = Math.min(power, machine.processSettings().limits().maximum());
            // The recipes are those of a small machine, so there is only something new with more power.
            boolean isTried = attempts.keySet().stream().anyMatch(attempt -> attempt.machine != machine && attempt.power >= limit
                    && attempt.machine.type().recipes() == machine.type().recipes());
            if (!isTried || LISTED_RECIPES.get().containsKey(machine.type().path())) runOne(machine, limit);
        });
    }

    /** Which large machines can be built, by their identifiers without the folder. */
    Set<String> largeMachines() {
        return GTMultiblocks.largeMachines().stream().filter(machine -> canBuild(machine.get()))
                .map(machine -> machine.getId().getPath().replace("multiblock/", "")).collect(Collectors.toCollection(TreeSet::new));
    }

    private boolean canBuild(LargeMachineBlock machine) {
        int number = machine.definition().id();
        if (!owned.contains(machine.asItem())) return false;
        List<List<Integer>> places = new ArrayList<>();
        for (Structure.Cell cell : Structures.of(number).cells()) {
            if (!(cell.content() instanceof Structure.Part part)) continue;
            List<Integer> usable = part.numbers().stream().filter(choice -> owned.contains(GTMultiblocks.part(choice).asItem())).sorted().toList();
            if (usable.isEmpty()) return false;
            places.add(usable);
        }
        // Either the same everywhere, or by turns.
        return Structures.fits(number, count(places, (choices, place) -> 0)) || Structures.fits(number, count(places, (choices, place) -> place % choices));
    }

    /** @param chooser gets how many parts there are to choose from, and the number of the place */
    private static Map<Integer, Integer> count(List<List<Integer>> places, IntBinaryOperator chooser) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (int place = 0; place < places.size(); place++) {
            List<Integer> choices = places.get(place);
            counts.merge(choices.get(chooser.applyAsInt(choices.size(), place)), 1, Integer::sum);
        }
        return counts;
    }

    /** The biggest packets that a converter within reach gives. Fed with twice of what it is made for, it gives twice as much. */
    private long strongest(ConverterKind kind, long input) {
        return GTElectric.converters(kind).stream().filter(converter -> owned.contains(converter.asItem()))
                .map(converter -> converter.get().definition().parameters()).filter(parameters -> parameters.getLong("gt.input") / 2 <= input)
                .mapToLong(parameters -> Math.min(input, 2 * parameters.getLong("gt.input")) * parameters.getLong("gt.output") / parameters.getLong("gt.input"))
                .max().orElse(0);
    }

    private void runWith(EnergyType energy, long power) {
        strongestOfEachKind(energy, power).forEach(this::runOne);
    }

    private void runOne(BasicMachineBlock machine, long limit) {
        String name = machine.type().path();
        List<MachineRecipe> listed = LISTED_RECIPES.get().get(name);
        if (listed == null || LISTED_IN_PART.contains(name)) run(machine, limit);
        if (listed != null) listed.stream().filter(recipe -> recipe.energyPerTick() <= limit && hasIngredientsOf(recipe)).forEach(this::addResults);
    }

    private void runAll(EnergyType energy) {
        strongestOfEachKind(energy, Long.MAX_VALUE).forEach((machine, limit) -> {
            if (machine.type().path().equals("oven")) return; // Vanilla's furnace is part of the crafting.
            if (SPINNING_MACHINES.contains(machine.type().path())) return; // They have a test of their own.
            run(machine, limit);
        });
    }

    /** Machines within reach, and the most energy per tick that they can use. The best tier does what all others do. */
    private Map<BasicMachineBlock, Long> strongestOfEachKind(EnergyType energy, long power) {
        Map<String, BasicMachineBlock> best = new TreeMap<>();
        GTMachines.basicMachines().stream().map(DeferredBlock::get)
                .filter(machine -> machine.processSettings().energyType() == energy && owned.contains(machine.asItem()))
                .filter(machine -> machine.processSettings().limits().minimum() <= power)
                .forEach(machine -> best.merge(machine.type().path(), machine, (first, second) ->
                        first.processSettings().limits().maximum() >= second.processSettings().limits().maximum() ? first : second));
        return best.values().stream().collect(Collectors.toMap(Function.identity(),
                machine -> Math.min(power, machine.processSettings().limits().maximum())));
    }

    /** What a machine has been tried with. Trying it again would give the same. */
    private static final class Tried {
        private final Set<Item> items = new HashSet<>();
        private final Set<Fluid> fluids = new HashSet<>();
        private final Set<Item> tools = new HashSet<>();
        private boolean empty = true;
    }

    /** @param power the most energy per tick that a recipe may need */
    private record Attempt(BasicMachineBlock machine, long power) {}

    private final Map<Attempt, Tried> attempts = new HashMap<>();

    private void run(BasicMachineBlock machine, long power) {
        RecipeMap recipes = machine.type().recipes();
        List<ItemStack> tools = Stream.concat(GTSelectorTags.all().stream(),
                        GTExtruderShapes.all().values().stream().flatMap(shapes -> shapes.values().stream()))
                .filter(item -> owned.contains(item.get())).map(DeferredItem::toStack)
                .filter(tool -> recipes.accepts(null, tool)).collect(Collectors.toCollection(ArrayList::new));
        if (machine.processSettings().energyType() == EnergyType.LIGHT) {
            GTMaterialItems.ofForm(MaterialCatalog.get().form("lens")).stream().filter(lens -> owned.contains(lens.get()))
                    .map(DeferredItem::toStack).forEach(tools::add);
        }
        Set<Item> toolItems = tools.stream().map(ItemStack::getItem).collect(Collectors.toSet());
        Tried tried = attempts.computeIfAbsent(new Attempt(machine, power), attempt -> new Tried());
        if (!tried.tools.containsAll(toolItems)) {
            tried = new Tried();
            tried.tools.addAll(toolItems);
            attempts.put(new Attempt(machine, power), tried);
        }

        List<List<FluidStack>> tanks = new ArrayList<>(List.of(List.of()));
        List<FluidStack> useful = fluids.stream().map(fluid -> new FluidStack(fluid, 1_000_000)).filter(fluid -> recipes.accepts(null, fluid)).toList();
        useful.forEach(fluid -> tanks.add(List.of(fluid)));
        if (recipes.settings().fluidInputSlots() > 1) useful.forEach(first -> useful.forEach(second -> tanks.add(List.of(first, second))));
        Tried before = tried;
        List<List<FluidStack>> newTanks = tanks.stream().filter(tank -> before.empty || tank.stream().anyMatch(fluid -> !before.fluids.contains(fluid.getFluid()))).toList();

        List<MachineInputs> inputs = new ArrayList<>();
        for (List<FluidStack> tank : newTanks) {
            inputs.add(new MachineInputs(List.of(), tank));
            tools.forEach(tool -> inputs.add(new MachineInputs(List.of(tool), tank)));
        }
        for (Item item : List.copyOf(owned)) {
            ItemStack stack = new ItemStack(item, 64);
            boolean isNew = before.items.add(item);
            if (!isNew && newTanks.isEmpty() || !recipes.accepts(null, stack) || toolItems.contains(item)) continue;
            for (List<FluidStack> tank : isNew ? tanks : newTanks) inputs.add(new MachineInputs(List.of(stack), tank));
            if (isNew && recipes.settings().inputSlots() > 1) tools.forEach(tool -> inputs.add(new MachineInputs(List.of(stack, tool), List.of())));
        }
        before.empty = false;
        useful.forEach(fluid -> before.fluids.add(fluid.getFluid()));
        for (MachineInputs input : inputs) {
            recipes.find(null, input).filter(recipe -> recipe.energyPerTick() <= power).ifPresent(this::addResults);
        }
    }

    /** Dense plates only come from machines, which this leaves out. */
    @Test
    void ingotsAreEnoughForEverythingButDenseBurningBoxes(MinecraftServer server) {
        startWithOres();
        addAll("ingot");
        craftEverything(server);
        // Some crucibles come from later machines.
        assertEquals(new TreeSet<>(Set.of("smelter/invar", "smelter/titanium")), missingHeatMachines());
        assertEquals(1 + 13 + 4, boxesAndOvens());
        assertReached(new TreeSet<>(ALL_PUSH_MACHINES), craftedPushMachines());
        assertTrue(craftedMachines().stream().noneMatch(machine -> machine.startsWith("burning_box/solid_dense/")));

        addAll("plateDense");
        craftEverything(server);
        assertEquals(1 + 2 * 13 + 4, boxesAndOvens());
    }

    /** What ores lead to without the machines that have a test of their own. It takes long, so all tests share the result. */
    void startWithFirstMachines(MinecraftServer server) {
        if (afterFirstMachines == null) {
            startWithOres();
            craftAndCastEverything(server);
            afterFirstMachines = new Progress(Set.copyOf(owned), Set.copyOf(molten), Set.copyOf(fluids));
        }
        owned.addAll(afterFirstMachines.owned);
        molten.addAll(afterFirstMachines.molten);
        fluids.addAll(afterFirstMachines.fluids);
    }

    void startWithOres() {
        BuiltInRegistries.ITEM.stream()
                .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"))
                .forEach(owned::add);
        // An empty tag counts as a barrier, so whoever owns one could craft everything that waits for items.
        owned.remove(Items.BARRIER);
        Set<String> ores = generatedOres();
        GTMaterialItems.ofForm(MaterialCatalog.get().form("oreRaw")).stream()
                .filter(raw -> ores.contains(raw.get().material().name())).forEach(raw -> {
                    add(raw.toStack());
                    // Rocks make the first tools without a head, and those hammers crush what is mined.
                    HammerRecipes.HAMMER.find(null, List.of(raw.toStack())).ifPresent(recipe ->
                            recipe.outputs().forEach(output -> add(output.item())));
                });
        GTMaterialItems.ofForm(MaterialCatalog.get().form("rockGt")).stream()
                .filter(rock -> rock.get().material().hasTag(MaterialTags.STONE)).forEach(rock -> add(rock.toStack()));
        Stream.of(GTTools.HARD_HAMMER, GTTools.PICKAXE, GTTools.KNIFE).forEach(tool -> owned.add(tool.get()));
    }

    /** What the port's own world generation puts into the three dimensions. */
    private static Set<String> generatedOres() {
        WorldgenData data = WorldgenData.load();
        Set<String> ores = new HashSet<>(data.randomSmallGems());
        data.layers().forEach(layer -> layer.ores().forEach(ore -> ores.add(ore.material())));
        data.borders().forEach(border -> border.ores().forEach(ore -> ores.add(ore.material())));
        for (String list : List.of("GEN_GT", "GEN_NETHER", "GEN_END")) {
            data.generators(list, WorldgenData.SMALL_ORE_CLASS).forEach(ore -> ores.add(ore.material()));
        }
        data.generators("ORE_END", WorldgenData.VEIN_CLASS)
                .forEach(vein -> ores.addAll(List.of(vein.top(), vein.bottom(), vein.between(), vein.spread())));
        return ores;
    }

    private void craftEverything(MinecraftServer server) {
        List<ReferenceRecipes.Recipe> anvilRecipes = Stream.of("anvil", "anvil.bend.small", "anvil.bend.big")
                .flatMap(map -> ReferenceRecipes.onDemand(map).stream()).toList();
        int before;
        do {
            before = owned.size();
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) craft(recipe.value(), server);
            PIECES.stream().filter(piece -> owned.contains(piece.input().getItem())).forEach(piece -> add(piece.output()));
            anvilRecipes.stream()
                    .filter(recipe -> recipe.inputs().stream().allMatch(input -> owned.contains(input.toStack().getItem())))
                    .forEach(recipe -> recipe.outputs().forEach(output -> add(output.toStack())));
        } while (owned.size() > before);
    }

    void craftAndCastEverything(MinecraftServer server) {
        int before;
        do {
            before = owned.size();
            craftEverything(server);
            castEverything();
            runMachines();
        } while (owned.size() > before);
    }

    /** Puts everything there is into the machines that a steam engine or a steam turbine drives. */
    private void runMachines() {
        if (hasRotation()) {
            fluids.add(GTFluids.get("water"));
            runAll(EnergyType.ROTATION);
        }
        if (!hasPower()) return;
        for (String name : List.of("crusher", "sifter", "squeezer", "compressor", "press")) {
            GTMachines.basicMachines(name).stream().filter(tier -> owned.contains(tier.asItem())).findFirst()
                    .ifPresent(machine -> runMachine(machine.get().type().recipes()));
        }
    }

    private void runMachine(RecipeMap recipes) {
        if (recipes.settings().inputSlots() == 1) {
            List.copyOf(owned).forEach(item -> recipes.find(null, new MachineInputs(List.of(new ItemStack(item, 64)), List.of()))
                    .ifPresent(recipe -> recipe.outputs().forEach(output -> add(output.item()))));
            return;
        }
        // Trying every combination would take too long.
        PRESSING.forEach(recipe -> {
            if (recipe.inputs.stream().allMatch(input -> input.stream().anyMatch(owned::contains))) recipe.output.ifPresent(this::add);
        });
    }

    /** Melts everything there is in the best crucible, mixes it in every way and pours it into every shape. */
    private void castEverything() {
        FoundryBlock crucible = best(GTCrucibles.crucibles());
        FoundryBlock mold = best(GTCrucibles.molds());
        if (crucible == null || mold == null || !owned.contains(GTTools.CHISEL.get())) return;
        List.copyOf(owned).forEach(item -> ItemContents.of(new ItemStack(item)).ifPresent(contents -> melt(crucible, contents, 0)));
        int before;
        do {
            before = molten.size();
            for (Material alloy : MaterialCatalog.get().materials()) {
                for (Composition mixture : alloy.alloyRecipes()) if (mixture.parts().stream().allMatch(this::canUse)) melt(crucible, mixture.parts(), alloy.meltingPoint());
            }
        } while (molten.size() > before);

        long limit = new CrucibleProcess(mold.material(), mold.isAcidProof()).maximumTemperature();
        for (Material metal : molten) {
            if (metal.meltingPoint() > limit) continue;
            Material solid = MaterialCatalog.get().material(metal.resultOf(ProcessingStep.SOLIDIFYING).material());
            MoldShapes.formsFor(solid).forEach(form -> add(MaterialItemLookup.stack(form.name(), solid, 1)));
        }
        if (molten.contains(MaterialCatalog.get().material("Mercury"))) add(GTTanks.MERCURY_BOTTLE.toStack());
    }

    /** Takes a boiler, an engine and a pipe between them. The strokes also blow air. */
    private boolean hasPower() {
        return canBuildEngines && hasSteam()
                && GTSteamMachines.engines().stream().anyMatch(engine -> owned.contains(engine.asItem()));
    }

    /** From a boiler, through a pipe. */
    private boolean hasSteam() {
        return GTSteamMachines.boilers().stream().anyMatch(boiler -> owned.contains(boiler.asItem()))
                && GTPipes.fluidPipes().anyMatch(pipe -> owned.contains(pipe.asItem()));
    }

    /** Takes a boiler, a pipe and a turbine. All of these machines can stand right in front of it, without an axle. */
    private boolean hasRotation() {
        return GTSteamMachines.boilers().stream().anyMatch(boiler -> owned.contains(boiler.asItem()))
                && GTRotation.steamTurbines().stream().anyMatch(turbine -> owned.contains(turbine.asItem()))
                && GTPipes.fluidPipes().anyMatch(pipe -> owned.contains(pipe.asItem()));
    }

    private boolean canUse(MaterialAmount part) {
        return part.material().equals("Air") ? hasPower() : molten.contains(MaterialCatalog.get().material(part.material()));
    }

    /**
     * Heats a mixture in a real crucible, from one melting point to the next, and remembers what can be poured.
     *
     * @param alloyMeltingPoint where the mixture is expected to become an alloy, or 0
     */
    private void melt(FoundryBlock block, List<MaterialAmount> mixture, long alloyMeltingPoint) {
        CrucibleProcess crucible = new CrucibleProcess(block.material(), block.isAcidProof());
        long total = mixture.stream().mapToLong(MaterialAmount::amount).sum();
        List<MaterialAmount> ingredients = mixture.stream()
                .filter(part -> !part.material().equals("Air"))
                .map(part -> new MaterialAmount(part.material(), (long) (CrucibleProcess.CAPACITY * 0.5 * part.amount() / total)))
                .toList();
        crucible.add(ingredients, crucible.temperature());
        boolean needsAir = ingredients.size() < mixture.size();

        OptionalLong next = OptionalLong.of(crucible.temperature());
        while (next.isPresent() && next.getAsLong() <= crucible.maximumTemperature()) {
            long temperature = next.getAsLong();
            for (int tick = 0; tick < 3; tick++) {
                crucible.setTemperature(temperature);
                if (needsAir) crucible.blowAir(1000);
                crucible.beginTick();
                crucible.finishTick(temperature, NOTHING_AROUND);
            }
            crucible.contents().materials().stream()
                    .filter(metal -> temperature >= metal.meltingPoint())
                    .filter(metal -> metal.resultOf(ProcessingStep.SMELTING).material().equals(metal.name()))
                    .forEach(molten::add);
            next = LongStream.concat(LongStream.of(alloyMeltingPoint),
                            crucible.contents().materials().stream().mapToLong(Material::meltingPoint))
                    .filter(point -> point > temperature).min();
        }
    }

    private FoundryBlock best(List<? extends DeferredBlock<? extends FoundryBlock>> blocks) {
        return blocks.stream().map(DeferredBlock::get).filter(block -> owned.contains(block.asItem()))
                .max(Comparator.comparingLong((FoundryBlock block) -> block.material().meltingPoint())).orElse(null);
    }

    private boolean owns(String form, String material) {
        return owned.contains(MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1).getItem());
    }

    private void craft(Recipe<?> recipe, MinecraftServer server) {
        // Their ingredients depend on each other, so they are handled elsewhere.
        if (recipe instanceof ToolAssemblyRecipe || recipe instanceof RockToolRecipe) return;
        List<Ingredient> ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
        if (!ingredients.isEmpty() && ingredients.stream().allMatch(this::ownsOneOf)) {
            add(recipe.getResultItem(server.registryAccess()));
        }
    }

    private boolean ownsOneOf(Ingredient ingredient) {
        return Stream.of(ingredient.getItems()).anyMatch(stack -> owned.contains(stack.getItem()));
    }

    private void addAll(String form) {
        GTMaterialItems.ofForm(MaterialCatalog.get().form(form)).forEach(item -> add(item.toStack()));
    }

    /** A tool head is as good as the tool, because there are sticks. */
    private void add(ItemStack stack) {
        if (stack.isEmpty() || !owned.add(stack.getItem())) return;
        MaterialItemLookup.contentOf(stack).ifPresent(content -> GTTools.all().stream()
                .filter(tool -> tool.get().properties().headForm().filter(content.form()::equals).isPresent())
                .filter(tool -> canBeAssembled(tool.get().properties().allowsHead().test(content.material()), content.material()))
                .forEach(tool -> owned.add(tool.get())));
    }

    private static boolean canBeAssembled(boolean allowed, Material head) {
        return allowed && head.handleMaterial().equals("AnyWoodOrPlastic");
    }

    private Set<String> craftedSteamMachines() {
        return craftedOf(GTSteamMachines.all());
    }

    private long boxesAndOvens() {
        return craftedMachines().stream().filter(machine -> machine.startsWith("burning_box/") || machine.startsWith("oven/")).count();
    }

    private static Set<String> pushMachines(String... metals) {
        return Stream.of("crusher", "sifter", "squeezer", "compressor", "press")
                .flatMap(machine -> Stream.of(metals).map(metal -> machine + "/" + metal)).collect(Collectors.toSet());
    }

    private Set<String> craftedPushMachines() {
        return craftedMachines().stream().filter(ALL_PUSH_MACHINES::contains).collect(Collectors.toCollection(TreeSet::new));
    }

    private Set<String> missingHeatMachines() {
        return GTMachines.basicMachines().stream()
                .filter(machine -> machine.get().processSettings().energyType() == EnergyType.HEAT && !owned.contains(machine.asItem()))
                .map(machine -> machine.getId().getPath()).collect(Collectors.toCollection(TreeSet::new));
    }

    private Set<String> craftedMachines() {
        return craftedOf(GTMachines.all());
    }

    private Set<String> craftedOf(Stream<? extends DeferredBlock<?>> machines) {
        return machines.filter(machine -> owned.contains(machine.asItem()))
                .map(machine -> machine.getId().getPath())
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
