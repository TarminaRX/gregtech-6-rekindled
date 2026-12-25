package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Growth;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import gregtech.tool.gun.GunType;
import gregtech.tool.gun.Guns;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Crafts guns and arrows with the exported recipes of the original, and compares in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class GunCraftingTest {
    private static final String TOOL = "gregtech:gt.metatool.01";
    private static final Map<Integer, GunType> BY_ID = Arrays.stream(GunType.values()).collect(Collectors.toMap(GunType::originalId, Function.identity()));
    private static final Map<Integer, Material> MATERIALS = MaterialCatalog.get().materials().stream().filter(material -> material.id() > 0)
            .collect(Collectors.toMap(Material::id, Function.identity(), (first, second) -> first));
    private static final Set<String> ARROWS = Set.of("arrowGtWood", "arrowGtPlastic");

    @Test
    void gunsAreMadeAsInTheOriginal(MinecraftServer server) {
        Map<String, Integer> same = new TreeMap<>();
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        OriginalGrid.recipesFor(output -> output.get("item").getAsString().equals(TOOL) && BY_ID.containsKey(output.get("meta").getAsInt())).forEach(recipe -> {
            JsonObject output = recipe.getAsJsonObject("output");
            GunType type = BY_ID.get(output.get("meta").getAsInt());
            String data = output.get("nbt").getAsString();
            ItemStack expected = Guns.of(type).get().create(new ToolMaterials(material(data, "a", "b"), material(data, "c", "d")));
            Optional<ItemStack> result = OriginalGrid.craft(server, recipe);
            if (result.isEmpty()) {
                missing.merge(type.path(), 1, Integer::sum);
            } else if (ItemStack.matches(expected, result.get())) {
                same.merge(type.path(), 1, Integer::sum);
                assertEquals(Long.parseLong(OriginalGrid.find(data, "j:(\\d+)").orElse("1")), ToolWear.maximum(result.get()), output::toString);
            } else {
                different.add(recipe.get("inputs") + " -> " + expected + " but was " + result.get());
            }
        });
        assertEquals("", different.stream().limit(20).collect(Collectors.joining("\n")), different.size() + " differ");
        Growth.atLeast(3 * 203, same.values().stream().mapToInt(Integer::intValue).sum(), "guns, waiting: " + missing);

        // Nothing that the original does not have.
        Map<ResourceLocation, String> files = new HashMap<>();
        GunCrafting.addTo(files);
        Map<String, Integer> own = new TreeMap<>();
        files.keySet().stream().filter(GunCraftingTest::isGun).forEach(file -> own.merge(file.getPath().split("/")[1], 1, Integer::sum));
        assertEquals(same, own);
    }

    @Test
    void arrowsAreMadeAsInTheOriginal(MinecraftServer server) {
        int same = 0;
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        for (JsonObject recipe : OriginalGrid.recipesFor(output -> output.has("prefix") && ARROWS.contains(output.get("prefix").getAsString())
                || output.get("item").getAsString().equals("minecraft:arrow")).toList()) {
            ItemStack expected = OriginalGrid.output(recipe.getAsJsonObject("output"));
            Optional<ItemStack> result = expected.isEmpty() ? Optional.empty() : OriginalGrid.craft(server, recipe);
            if (result.isEmpty()) {
                missing.merge(String.valueOf(recipe.getAsJsonObject("output").get("material")), 1, Integer::sum);
            } else if (ItemStack.matches(expected, result.get())) {
                same++;
            } else {
                different.add(recipe.get("inputs") + " -> " + expected + " but was " + result.get());
            }
        }
        assertEquals("", different.stream().limit(20).collect(Collectors.joining("\n")), different.size() + " differ");
        // Heads on arrows of both kinds, four ways to make them empty, and five between them and those of vanilla.
        Growth.atLeast(539 + 538 + 4 + 5, same, "arrows, waiting: " + missing);

        Map<ResourceLocation, String> files = new HashMap<>();
        GunCrafting.addTo(files);
        long own = files.keySet().stream().filter(file -> !isGun(file)).count();
        assertEquals(same, own);
    }

    private static Material material(String data, String idKey, String nameKey) {
        return OriginalGrid.find(data, "[{,]" + idKey + ":(\\d+)").map(id -> MATERIALS.get(Integer.parseInt(id)))
                .or(() -> OriginalGrid.find(data, "[{,]" + nameKey + ":\"(\\w+)\"").map(MaterialCatalog.get()::material))
                .orElseThrow(() -> new AssertionError("No material in " + data));
    }

    private static boolean isGun(ResourceLocation file) {
        String kind = file.getPath().split("/")[1];
        return Arrays.stream(GunType.values()).anyMatch(type -> type.path().equals(kind));
    }
}
