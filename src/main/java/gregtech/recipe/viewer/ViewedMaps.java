package gregtech.recipe.viewer;

import com.google.common.base.Suppliers;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.recipe.FuelMap;
import gregtech.recipe.FusionRecipes;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeMapSettings;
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
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

/**
 * The pages of the recipe viewer, in the original's order: one for each recipe map that NEI showed.
 *
 * <p>A map that the port does not have yet gets its page all the same, and it stays empty until somebody makes one.
 */
public final class ViewedMaps {
    private static final String RECIPE_MAP = "gt.recipemap";
    private static final String FUEL_MAP = "gt.fuelmap";
    private static final Set<String> ANVILS = Set.of("gt.recipe.anvil", "gt.recipe.anvil.bend.small", "gt.recipe.anvil.bend.big");

    /** What the original adds to the machines of a map by hand, in {@code Loader_Recipes_Hints}, {@code RM} and elsewhere. */
    private static final Map<String, Supplier<List<Item>>> OTHER_CATALYSTS = Map.of(
            "mc.recipe.furnace", () -> List.of(Items.FURNACE),
            "gt.recipe.hammer", () -> List.of(GTTools.HARD_HAMMER.get()),
            "gt.recipe.chisel", () -> List.of(GTTools.CHISEL.get()),
            "gt.recipe.toolhead", () -> List.of(GTTools.PICKAXE.get(), Items.CRAFTING_TABLE),
            "gt.recipe.byproductlist", () -> List.of(Items.CAULDRON));

    private static final Supplier<List<ViewedMap>> ALL = Suppliers.memoize(ViewedMaps::create);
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
        List<ViewedMap> maps = new ArrayList<>();
        for (RecipeMapSettings settings : RecipeMapSettings.all()) {
            NeiLook look = NeiLook.of(settings.name());
            if (!look.isShown()) continue;
            maps.add(new ViewedMap(settings, look, examplesOf(settings.name()), specialOf(settings.name()),
                    Suppliers.memoize(() -> catalystsOf(settings.name()))));
        }
        return List.copyOf(maps);
    }

    private static Function<Level, Stream<MachineRecipe>> examplesOf(String name) {
        Optional<RecipeMap> map = RecipeMap.named(name);
        if (map.isPresent()) return map.get()::examples;
        for (FuelMap fuels : FuelMap.all()) if (fuels.name().equals(name)) return level -> fuels.examples();
        return level -> Stream.empty();
    }

    private static ToLongFunction<MachineRecipe> specialOf(String name) {
        if (name.equals("gt.recipe.fusionreactor")) return FusionRecipes::startEnergy;
        return recipe -> 0;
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
