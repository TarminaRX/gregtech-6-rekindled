package gregtech.recipe.viewer;

import com.google.common.base.Suppliers;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.recipe.AnvilRecipes;
import gregtech.recipe.AutoclaveRecipes;
import gregtech.recipe.AutocrafterRecipes;
import gregtech.recipe.BathRecipes;
import gregtech.recipe.BoxinatorRecipes;
import gregtech.recipe.BumblelyzerRecipes;
import gregtech.recipe.CannerRecipes;
import gregtech.recipe.CentrifugeRecipes;
import gregtech.recipe.ChiselRecipes;
import gregtech.recipe.ClusterMillRecipes;
import gregtech.recipe.CoagulatorRecipes;
import gregtech.recipe.CokeOvenRecipes;
import gregtech.recipe.CompressorRecipes;
import gregtech.recipe.CrusherRecipes;
import gregtech.recipe.CryoDistillationTowerRecipes;
import gregtech.recipe.CryoMixerRecipes;
import gregtech.recipe.CutterRecipes;
import gregtech.recipe.DistillationTowerRecipes;
import gregtech.recipe.ElectrolyzerRecipes;
import gregtech.recipe.ExtruderRecipes;
import gregtech.recipe.FermenterRecipes;
import gregtech.recipe.FluidizedBedFuels;
import gregtech.recipe.FreezerRecipes;
import gregtech.recipe.FuelMap;
import gregtech.recipe.FusionRecipes;
import gregtech.recipe.GenerifierRecipes;
import gregtech.recipe.HammerRecipes;
import gregtech.recipe.ImplosionRecipes;
import gregtech.recipe.InjectorRecipes;
import gregtech.recipe.JuicerRecipes;
import gregtech.recipe.LaserEngraverRecipes;
import gregtech.recipe.LatheRecipes;
import gregtech.recipe.LightningRecipes;
import gregtech.recipe.LoomRecipes;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.MagneticSeparatorRecipes;
import gregtech.recipe.MatterFabricatorRecipes;
import gregtech.recipe.MixerRecipes;
import gregtech.recipe.MolecularScannerRecipes;
import gregtech.recipe.MortarRecipes;
import gregtech.recipe.NanoFabricatorRecipes;
import gregtech.recipe.PlantalyzerRecipes;
import gregtech.recipe.PolarizerRecipes;
import gregtech.recipe.PressRecipes;
import gregtech.recipe.PrinterRecipes;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeMapSettings;
import gregtech.recipe.ReplicatorRecipes;
import gregtech.recipe.RollBenderRecipes;
import gregtech.recipe.RollFormerRecipes;
import gregtech.recipe.RollingMillRecipes;
import gregtech.recipe.SharpenerRecipes;
import gregtech.recipe.ShredderRecipes;
import gregtech.recipe.SifterRecipes;
import gregtech.recipe.SlicerRecipes;
import gregtech.recipe.SluiceRecipes;
import gregtech.recipe.SmelterRecipes;
import gregtech.recipe.SqueezerRecipes;
import gregtech.recipe.SteamCrackerRecipes;
import gregtech.recipe.UnboxinatorRecipes;
import gregtech.recipe.VisualScannerRecipes;
import gregtech.recipe.WelderRecipes;
import gregtech.recipe.WiremillRecipes;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;
import java.util.stream.Stream;

/**
 * The pages of the recipe viewer, in the original's order: one for each recipe map that NEI showed.
 *
 * <p>A map that the port does not have yet gets its page all the same, and it stays empty until somebody makes one.
 */
public final class ViewedMaps {
    private static final String RECIPE_MAP = "gt.recipemap";
    private static final String FUEL_MAP = "gt.fuelmap";
    private static final int SAPLING_BAG = 13_000;
    /** Maps with recipes that NEI only showed to explain something. */
    static final Set<String> EXPLAINED = Set.of("gt.recipe.trees", "gt.recipe.bumblequeen", "gt.recipe.other",
            "gt.recipe.scannervisuals", "gt.recipe.printer");
    private static final Set<String> ANVILS = Set.of("gt.recipe.anvil", "gt.recipe.anvil.bend.small", "gt.recipe.anvil.bend.big");

    /** What the original adds to the machines of a map by hand, in {@code Loader_Recipes_Hints}, {@code RM} and elsewhere. */
    private static final Map<String, Supplier<List<Item>>> OTHER_CATALYSTS = Map.of(
            "mc.recipe.furnace", () -> List.of(Items.FURNACE),
            "gt.recipe.hammer", () -> List.of(GTTools.HARD_HAMMER.get()),
            "gt.recipe.chisel", () -> List.of(GTTools.CHISEL.get()),
            "gt.recipe.toolhead", () -> List.of(GTTools.PICKAXE.get(), Items.CRAFTING_TABLE),
            "gt.recipe.byproductlist", () -> List.of(Items.CAULDRON),
            "gt.recipe.trees", () -> List.copyOf(OldItems.find(OldItems.SMALL_THINGS, SAPLING_BAG)),
            "gt.recipe.other", () -> List.of(GTTools.MAGNIFYING_GLASS.get()));

    private static final Supplier<List<ViewedMap>> ALL = Suppliers.memoize(ViewedMaps::create);
    /**
     * Maps are made when their class is first used, and some only when somebody uses the block, such as an anvil. Naming
     * them all here makes sure they exist. Those of single machines exist once the machines are registered.
     */
    private static final Supplier<List<RecipeMap>> LOADED = Suppliers.memoize(() -> List.of(
            AnvilRecipes.HAMMER, AnvilRecipes.BEND_BIG, AnvilRecipes.BEND_SMALL, AutocrafterRecipes.AUTOCRAFTER,
            AutoclaveRecipes.AUTOCLAVE, BathRecipes.BATH, BumblelyzerRecipes.BUMBLELYZER, CompressorRecipes.COMPRESSOR,
            CryoDistillationTowerRecipes.CRYO_DISTILLATION_TOWER, CokeOvenRecipes.COKE_OVEN, BoxinatorRecipes.BOXINATOR, CannerRecipes.CANNER,
            CrusherRecipes.CRUSHER, FluidizedBedFuels.FUELS, DistillationTowerRecipes.DISTILLATION_TOWER, ChiselRecipes.CHISEL,
            GenerifierRecipes.GENERIFIER, ExtruderRecipes.EXTRUDER, CentrifugeRecipes.CENTRIFUGE, CoagulatorRecipes.COAGULATOR,
            ClusterMillRecipes.CLUSTER_MILL, JuicerRecipes.JUICER, FusionRecipes.FUSION, LatheRecipes.LATHE,
            CutterRecipes.CUTTER, LoomRecipes.LOOM, ImplosionRecipes.IMPLOSION, CryoMixerRecipes.CRYO_MIXER,
            ElectrolyzerRecipes.ELECTROLYZER, MortarRecipes.MORTAR, PlantalyzerRecipes.PLANTALYZER, LightningRecipes.LIGHTNING,
            FermenterRecipes.FERMENTER, PolarizerRecipes.POLARIZER, MagneticSeparatorRecipes.MAGNETIC_SEPARATOR, MolecularScannerRecipes.MOLECULAR_SCANNER,
            HammerRecipes.HAMMER, FreezerRecipes.FREEZER, ReplicatorRecipes.REPLICATOR, PrinterRecipes.PRINTER,
            RollingMillRecipes.ROLLING_MILL, InjectorRecipes.INJECTOR, SifterRecipes.SIFTER, RollFormerRecipes.ROLL_FORMER,
            SluiceRecipes.SLUICE, LaserEngraverRecipes.LASER_ENGRAVER, ShredderRecipes.SHREDDER, SteamCrackerRecipes.STEAM_CRACKER,
            SlicerRecipes.SLICER, UnboxinatorRecipes.UNBOXINATOR, VisualScannerRecipes.VISUAL_SCANNER, MixerRecipes.MIXER,
            WelderRecipes.WELDER, NanoFabricatorRecipes.NANO_FABRICATOR, MatterFabricatorRecipes.MATTER_FABRICATOR, PressRecipes.PRESS,
            WiremillRecipes.WIREMILL, SharpenerRecipes.SHARPENER, RollBenderRecipes.ROLL_BENDER, SqueezerRecipes.SQUEEZER,
            SmelterRecipes.SMELTER, SmelterRecipes.MELTER));
    /** Numbers of machines by the map they name, which takes a while to read. */
    private static final Supplier<Map<String, List<Integer>>> MACHINES = Suppliers.memoize(ViewedMaps::machinesByMap);

    private ViewedMaps() {}

    /** Only once all blocks are registered, because maps are made together with the blocks that use them. */
    public static List<ViewedMap> all() {
        return ALL.get();
    }

    public static Optional<ViewedMap> named(String name) {
        return all().stream().filter(map -> map.name().equals(name)).findFirst();
    }

    private static List<ViewedMap> create() {
        LOADED.get();
        List<ViewedMap> maps = new ArrayList<>();
        for (RecipeMapSettings settings : RecipeMapSettings.all()) {
            NeiLook look = NeiLook.of(settings.name());
            if (!look.isShown()) continue;
            maps.add(new ViewedMap(settings, look, examplesOf(settings.name()), explanationsOf(settings.name()), specialOf(settings.name()),
                    slotsOf(settings.name()), Suppliers.memoize(() -> catalystsOf(settings.name()))));
        }
        return List.copyOf(maps);
    }

    private static Function<Level, Stream<MachineRecipe>> examplesOf(String name) {
        Supplier<Stream<MachineRecipe>> list = switch (name) {
            case "gt.recipe.cruciblealloying" -> OriginalLists::alloys;
            case "gt.recipe.cruciblesmelting" -> OriginalLists::melting;
            case "gt.recipe.byproductlist" -> OriginalLists::byproducts;
            case "gt.recipe.bedrockorelist" -> OriginalLists::bedrockOres;
            case "gt.recipe.toolhead" -> OriginalLists::toolHeads;
            default -> null;
        };
        if (list != null) return level -> list.get();
        Optional<RecipeMap> map = RecipeMap.named(name);
        if (map.isPresent()) return map.get()::examples;
        for (FuelMap fuels : FuelMap.all()) if (fuels.name().equals(name)) return level -> fuels.examples();
        return level -> Stream.empty();
    }

    /** The original wrote these by hand. They are in the jar, see build.gradle. */
    private static Function<Level, Stream<MachineRecipe>> explanationsOf(String name) {
        if (!EXPLAINED.contains(name)) return level -> Stream.empty();
        return level -> ExportedExplanations.of(name).recipes().stream();
    }

    private static ToLongFunction<MachineRecipe> specialOf(String name) {
        return switch (name) {
            case "gt.recipe.fusionreactor" -> FusionRecipes::startEnergy;
            case "gt.recipe.cruciblealloying" -> OriginalLists::alloyTemperature;
            case "gt.recipe.cruciblesmelting" -> OriginalLists::meltingTemperature;
            default -> recipe -> 0;
        };
    }

    /** The original's page of tool heads has the head above the rod in a grid of two by two. */
    private static IntUnaryOperator slotsOf(String name) {
        return name.equals("gt.recipe.toolhead") ? input -> input * 2 : input -> input;
    }

    /** Every machine whose settings name the map, as the original's registry added them, and the few it adds by hand. */
    static List<ItemStack> catalystsOf(String name) {
        Set<Item> items = new LinkedHashSet<>();
        for (int machine : MACHINES.get().getOrDefault(name, List.of())) items.addAll(OldItems.find(OldItems.MACHINES, machine));
        if (ANVILS.contains(name)) GTAnvils.all().forEach(anvil -> items.add(anvil.get().asItem()));
        OTHER_CATALYSTS.getOrDefault(name, List::of).get().forEach(items::add);
        // The original's crucibles for alloys also melt, and the other way round there are none.
        if (name.equals("gt.recipe.cruciblesmelting")) catalystsOf("gt.recipe.cruciblealloying").forEach(stack -> items.add(stack.getItem()));
        items.remove(Items.AIR);
        return items.stream().map(ItemStack::new).toList();
    }

    private static Map<String, List<Integer>> machinesByMap() {
        Map<String, List<Integer>> machines = new HashMap<>();
        for (MachineDefinition machine : MachineDefinitions.matching(machine -> machine.parameterText().contains("map:"))) {
            CompoundTag parameters = machine.parameters();
            for (String key : List.of(RECIPE_MAP, FUEL_MAP)) {
                String map = parameters.getString(key);
                if (!map.isEmpty()) machines.computeIfAbsent(map, name -> new ArrayList<>()).add(machine.id());
            }
        }
        return machines;
    }
}
