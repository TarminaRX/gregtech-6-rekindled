package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class HammerRecipesTest {
    /** Where items of 1.7.10 went, for all that have a new name or were split up. Double slabs lost their item. */
    private static final Map<String, List<String>> NEW_NAMES = Map.ofEntries(
            Map.entry("brick_block:32767", List.of("bricks")),
            Map.entry("double_stone_slab:4", List.of("bricks")),
            Map.entry("double_stone_slab:6", List.of("nether_bricks")),
            Map.entry("double_stone_slab:7", List.of("quartz_block")),
            Map.entry("hardened_clay:32767", List.of("terracotta")),
            Map.entry("nether_brick:32767", List.of("nether_bricks")),
            Map.entry("netherbrick:0", List.of("nether_brick")),
            Map.entry("quartz_block:32767", List.of("quartz_block", "chiseled_quartz_block", "quartz_pillar")),
            Map.entry("sandstone:32767", List.of("sandstone", "chiseled_sandstone", "cut_sandstone")),
            Map.entry("stained_glass:32767", dyed("stained_glass")),
            Map.entry("stained_glass_pane:32767", dyed("stained_glass_pane")),
            Map.entry("stained_hardened_clay:32767", dyed("terracotta")),
            Map.entry("stone_slab:4", List.of("brick_slab")),
            Map.entry("stone_slab:6", List.of("nether_brick_slab")),
            Map.entry("stone_slab:7", List.of("quartz_slab")),
            Map.entry("stonebrick:0", List.of("stone_bricks")),
            Map.entry("stonebrick:1", List.of("mossy_stone_bricks")),
            Map.entry("stonebrick:2", List.of("cracked_stone_bricks")),
            Map.entry("stonebrick:3", List.of("chiseled_stone_bricks")));

    @Test
    void smashingMatchesTheOriginal(MinecraftServer server) {
        Set<Item> expectedInputs = new HashSet<>();
        int compared = 0;
        for (JsonObject recipe : ReferenceRecipes.fixed("hammer")) {
            JsonObject input = recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
            if (!input.get("item").getAsString().startsWith("minecraft:")) continue;
            compared++;
            ItemStack output = output(recipe.getAsJsonArray("outputs").get(0).getAsJsonObject());
            for (Item item : vanillaItems(input)) {
                MachineRecipe actual = HammerRecipes.HAMMER
                        .find(server.overworld(), List.of(new ItemStack(item, 3))).orElseThrow();
                assertTrue(ItemStack.matches(new ItemStack(item), actual.inputs().getFirst()));
                assertEquals(1, actual.outputs().size());
                assertTrue(ItemStack.matches(output, actual.outputs().getFirst().item()), recipe + " but was " + actual);
                assertEquals(recipe.getAsJsonArray("chances").get(0).getAsInt(), actual.outputs().getFirst().chance());
                assertEquals(recipe.get("eut").getAsLong(), actual.energyPerTick());
                assertEquals(recipe.get("duration").getAsLong(), actual.duration());
                expectedInputs.add(item);
            }
        }
        assertEquals(34, compared);

        Set<Item> actualInputs = BuiltInRegistries.BLOCK.stream()
                .filter(block -> HammerRecipes.canSmash(block.defaultBlockState()))
                .map(Block::asItem)
                .collect(Collectors.toSet());
        assertEquals(expectedInputs, actualInputs);
    }

    @Test
    void theRestWaitsForItsItems(MinecraftServer server) {
        Map<String, Long> missing = ReferenceRecipes.fixed("hammer").stream()
                .map(recipe -> recipe.getAsJsonArray("inputs").get(0).getAsJsonObject().get("item").getAsString())
                .filter(item -> !item.startsWith("minecraft:"))
                .collect(Collectors.groupingBy(
                        item -> item.startsWith("gregtech:gt.stone.") ? "stones" : item, Collectors.counting()));
        // 17 stones with 16 variants each, and the modules that generate stone, basalt and blackstone.
        assertEquals(Map.of("stones", 17L * 16, "gregtech:gt.multiitem.randomtools", 3L), missing);
    }

    private static List<Item> vanillaItems(JsonObject old) {
        String name = old.get("item").getAsString().substring("minecraft:".length());
        return NEW_NAMES.getOrDefault(name + ":" + old.get("meta").getAsInt(), List.of(name)).stream()
                .map(ResourceLocation::withDefaultNamespace)
                .map(id -> BuiltInRegistries.ITEM.getOptional(id).orElseThrow())
                .toList();
    }

    private static ItemStack output(JsonObject old) {
        int count = old.get("count").getAsInt();
        if (old.get("item").getAsString().startsWith("minecraft:")) {
            return new ItemStack(vanillaItems(old).getFirst(), count);
        }
        return MaterialItemLookup.stack(old.get("prefix").getAsString(),
                MaterialCatalog.get().material(old.get("material").getAsString()), count);
    }

    private static List<String> dyed(String name) {
        return Arrays.stream(DyeColor.values()).map(color -> color.getName() + "_" + name).toList();
    }
}
