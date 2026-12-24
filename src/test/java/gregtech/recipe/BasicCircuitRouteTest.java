package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Follows a basic circuit from raw materials to the finished one. Every step only has what earlier ones have left. */
@ExtendWith(EphemeralTestServerProvider.class)
class BasicCircuitRouteTest {
    private final Map<Item, Integer> stock = new HashMap<>();

    @ParameterizedTest
    @ValueSource(strings = {"Silicon", "Germanium"})
    void rawMaterialsBecomeACircuit(String semiconductor, MinecraftServer server) {
        give(form("bouleGt", semiconductor), 1);
        give(form("plate", "Copper"), 2);
        give(Items.REDSTONE, 1);
        give(form("plate", "Plastic"), 1);
        give(form("dust", "Sand"), 1);
        give(form("lens", "Ruby"), 1);

        // Four parts: a thin slice, a bit of redstone and a fine wire each.
        ItemStack saw = tool(GTTools.SAW.get());
        ItemStack none = ItemStack.EMPTY;
        craft(server, 2, form("plateGem", semiconductor), 3, saw, none, none, new ItemStack(form("bouleGt", semiconductor)));
        craft(server, 2, form("plateGemTiny", semiconductor), 8, saw, none, none, new ItemStack(form("plateGem", semiconductor)));
        craft(server, 1, form("dustTiny", "Redstone"), 9, new ItemStack(Items.REDSTONE));
        for (int plate = 0; plate < 2; plate++) run("cluster_mill", form("foil", "Copper"), 4, new ItemStack(form("plate", "Copper")));
        for (int wire = 0; wire < 4; wire++) {
            craft(server, 2, form("wireFine", "Copper"), 1, new ItemStack(form("foil", "Copper")), tool(GTTools.WIRE_CUTTER.get()));
            run("press", item("circuit_part/basic"), 1, new ItemStack(form("wireFine", "Copper")),
                    new ItemStack(form("dustTiny", "Redstone")), new ItemStack(form("plateGemTiny", semiconductor)));
        }

        // The board they go on.
        run("press", item("circuit_plate/empty"), 1, new ItemStack(form("plate", "Plastic")), new ItemStack(form("dust", "Sand")));
        run("laser_engraver", item("circuit_wiring/copper"), 1, new ItemStack(form("foil", "Copper"), 4), new ItemStack(form("lens", "Ruby")));
        run("press", item("circuit_plate/copper"), 1, new ItemStack(item("circuit_plate/empty")), new ItemStack(item("circuit_wiring/copper")));
        run("press", item("circuit_board/basic"), 1, new ItemStack(item("circuit_plate/copper")), new ItemStack(item("circuit_part/basic"), 4));

        ItemStack board = new ItemStack(item("circuit_board/basic"));
        for (String solder : List.of("molten.lead", "molten.tin", "molten.solderingalloy")) {
            MachineInputs inputs = new MachineInputs(List.of(board), List.of(new FluidStack(GTFluids.get(solder), 72)));
            MachineRecipe bath = BathRecipes.BATH.find(null, inputs).orElseThrow();
            assertTrue(bath.outputs().getFirst().item().is(item("circuit/basic")), solder);
            assertEquals(1, bath.outputs().getFirst().item().getCount());
            assertEquals(72, bath.fluidInputs().getFirst().getAmount());
            assertEquals(64, bath.duration());
        }
        take(board);
        assertEquals(1, stock.get(form("lens", "Ruby")), "A lens is not used up");
        assertEquals(0, stock.get(form("foil", "Copper")));
    }

    private void craft(MinecraftServer server, int width, Item expected, int count, ItemStack... grid) {
        List<ItemStack> used = new ArrayList<>(List.of(grid));
        ItemStack result = Crafting.craft(server, width, grid.length / width, grid);
        assertTrue(ItemStack.matches(new ItemStack(expected, count), result), expected + " expected, but was " + result);
        used.stream().filter(stack -> !stack.isEmpty() && !(stack.getItem() instanceof MaterialToolItem)).forEach(this::take);
        give(expected, count);
    }

    private void run(String machine, Item expected, int count, ItemStack... inputs) {
        RecipeMap recipes = GTMachines.basicMachines(machine).getFirst().get().type().recipes();
        MachineRecipe recipe = recipes.find(null, new MachineInputs(List.of(inputs), List.of())).orElseThrow();
        ItemStack result = recipe.outputs().getFirst().item();
        assertTrue(ItemStack.matches(new ItemStack(expected, count), result), expected + " expected, but was " + result);
        for (ItemStack input : inputs) assertTrue(stock.getOrDefault(input.getItem(), 0) >= input.getCount(), "Not enough " + input);
        for (RecipeInput input : recipe.inputs()) if (!input.isKept()) take(input.item());
        give(expected, count);
    }

    private void give(Item item, int count) {
        stock.merge(item, count, Integer::sum);
    }

    private void take(ItemStack stack) {
        assertTrue(stock.merge(stack.getItem(), -stack.getCount(), Integer::sum) >= 0, "Not enough " + stack);
    }

    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    private static Item form(String form, String material) {
        return MaterialItemLookup.find(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)).orElseThrow();
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.getOptional(GregTech.id(path)).orElseThrow();
    }
}
