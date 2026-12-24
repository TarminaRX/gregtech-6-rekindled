package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.block.RockType;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares laser engravers and laser welders with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class LaserMachineRecipesTest {
    private static final RecipeMap ENGRAVER = LaserEngraverRecipes.LASER_ENGRAVER;
    private static final RecipeMap WELDER = WelderRecipes.WELDER;

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    /** What a welder makes that the port does not have yet. */
    private static String groupOf(JsonObject stack) {
        if (stack.has("prefix") && stack.get("prefix").getAsString().startsWith("pipe")) return "item pipes";
        return stack.get("item").getAsString().equals(OldItems.MACHINES) ? "walls of large machines" : HeatMachineRecipesTest.groupOf(stack);
    }

    @Test
    void lensesHaveTheColoursOfTheOriginal(MinecraftServer server) {
        Map<String, Set<Item>> original = ReferenceRecipes.readMatching("oredict.json.gz",
                entry -> entry.get("name").getAsString().startsWith("craftingLens")).stream().collect(Collectors.toMap(
                entry -> entry.get("name").getAsString().substring("craftingLens".length()).toUpperCase(),
                entry -> ReferenceRecipes.stream(entry.getAsJsonArray("items"))
                        .flatMap(item -> OriginalItems.itemsFor(item.getAsJsonObject()).stream()).collect(Collectors.toSet())));
        for (LaserLens lens : LaserLens.values()) {
            assertEquals(original.get(lens.name()), lens.items().collect(Collectors.toSet()), lens.name());
        }
    }

    @Test
    void laserEngraver(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(ENGRAVER, HeatMachineRecipesTest::groupOf);
        check(comparison, 491, Map.of("shapes of rocks", 17 * 75, "randomtools", 21));
        // One lens of each colour, since the test above compares all of them.
        for (LaserLens lens : LaserLens.values()) comparison.assertNothingElse(new ItemStack(lens.items().findFirst().orElseThrow()));
    }

    /** The shapes do not exist yet, but the rule for them can be compared by its numbers. */
    @Test
    void stoneIsEngravedByTheSameRule(MinecraftServer server) {
        record Engraved(String rock, String lens, int smooth, int shape, long energyPerTick, long duration) {}
        // Both kinds of prismarine are missing as well.
        Set<String> rocks = GTRocks.rocks().keySet().stream().map(RockType::originalId).collect(Collectors.toSet());
        Set<Engraved> original = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.fixed("laserengraver")) {
            List<JsonObject> inputs = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(JsonElement::getAsJsonObject).toList();
            String rock = inputs.getFirst().get("item").getAsString();
            if (!rocks.contains(rock)) continue;
            JsonObject output = recipe.getAsJsonArray("outputs").get(0).getAsJsonObject();
            assertEquals(rock, output.get("item").getAsString());
            original.add(new Engraved(rock, inputs.get(1).get("material").getAsString(), inputs.getFirst().get("meta").getAsInt(),
                    output.get("meta").getAsInt(), recipe.get("eut").getAsLong(), recipe.get("duration").getAsLong()));
        }
        Set<Engraved> ours = new HashSet<>();
        for (RockType rock : GTRocks.rocks().keySet()) {
            for (LaserEngraving.StonePattern pattern : LaserEngraving.STONE_PATTERNS) {
                pattern.lens().items().forEach(lens -> ours.add(new Engraved(rock.originalId(),
                        MaterialItemLookup.contentOf(new ItemStack(lens)).orElseThrow().material().name(),
                        LaserEngraving.SMOOTH, pattern.shape(), 16, pattern.duration())));
            }
        }
        assertEquals(15 * 75, original.size());
        assertEquals(original, ours);
    }

    @Test
    void laserWelder(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(WELDER, LaserMachineRecipesTest::groupOf);
        check(comparison, 4677, Map.of("walls of large machines", 22, "item pipes", 21 * 3));
        // With all tags at once, every item is tried with each of them.
        comparison.assertNothingElse(GTSelectorTags.all().stream().map(tag -> tag.toStack()).toArray(ItemStack[]::new));
        // Two forms at once: rotors and casings.
        MaterialCatalog.get().materials().forEach(material -> {
            for (String plate : List.of("plate", "plateDouble", "plateTriple", "plateQuadruple", "plateDense", "plateCurved")) {
                for (String partner : List.of("stick", "stickLong", "ring", "bolt")) {
                    List<ItemStack> both = Stream.of(plate, partner).map(form -> MaterialItemLookup.stack(form, material, 64)).toList();
                    if (both.stream().noneMatch(ItemStack::isEmpty)) comparison.assertKnown(new MachineInputs(both, List.of()));
                }
            }
        });
    }

    @Test
    void piecesNextToEachOtherAreWeldedTogether(MinecraftServer server) {
        // The rods could also become a long one, but the first slot decides.
        List<ItemStack> inputs = List.of(stack("plate", "Steel", 6), stack("stick", "Steel", 4), GTSelectorTags.all().get(2).toStack());
        ItemStack casing = WELDER.find(null, inputs).orElseThrow().outputs().getFirst().item();
        assertTrue(ItemStack.matches(stack("casingMachine", "Steel", 1), casing), casing.toString());
        List<ItemStack> tooFew = List.of(stack("stick", "Steel", 4), stack("ring", "Steel", 1));
        assertTrue(WELDER.find(null, new MachineInputs(tooFew, List.of())).isEmpty());
        assertTrue(WELDER.accepts(null, stack("ring", "Steel", 1)) && WELDER.accepts(null, GTSelectorTags.all().get(9).toStack()));
        assertTrue(ENGRAVER.accepts(null, stack("lens", "Ruby", 1)) && ENGRAVER.accepts(null, stack("foil", "Copper", 1)));
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
