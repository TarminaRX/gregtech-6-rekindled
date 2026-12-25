package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Lays exported crafting recipes into a grid of today, looking everything up by its old number or group. */
final class OriginalGrid {
    private static final String TOOL = "gregtech:gt.metatool.01";
    private static final Map<Integer, MaterialToolItem> ORDINARY = Map.ofEntries(
            entry(0, GTTools.SWORD), entry(2, GTTools.PICKAXE), entry(4, GTTools.SHOVEL), entry(6, GTTools.AXE), entry(8, GTTools.HOE), entry(10, GTTools.SAW),
            entry(12, GTTools.HARD_HAMMER), entry(14, GTTools.SOFT_HAMMER), entry(16, GTTools.WRENCH), entry(18, GTTools.FILE), entry(20, GTTools.CROWBAR),
            entry(22, GTTools.SCREWDRIVER), entry(26, GTTools.WIRE_CUTTER), entry(30, GTElectricTools.BRANCH_CUTTER), entry(34, GTTools.KNIFE), entry(44, GTTools.PLUNGER), entry(46, GTTools.ROLLING_PIN),
            entry(48, GTTools.CHISEL), entry(52, GTTools.MONKEY_WRENCH), entry(54, GTTools.BENDING_CYLINDER), entry(62, GTTools.MAGNIFYING_GLASS),
            entry(64, GTTools.SCISSORS), entry(66, GTTools.PINCERS), entry(72, GTTools.HAND_DRILL));
    private static final Map<Integer, Material> MATERIALS = MaterialCatalog.get().materials().stream().filter(material -> material.id() > 0)
            .collect(Collectors.toMap(Material::id, Function.identity(), (first, second) -> first));
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();
    private static final Map<String, Set<Item>> GROUPS = new HashMap<>();

    static {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> {
            Set<Item> items = new LinkedHashSet<>();
            entry.getAsJsonArray("items").forEach(item -> items.addAll(itemsOf(item.getAsJsonObject())));
            GROUPS.put(entry.get("name").getAsString(), items);
        });
    }

    private OriginalGrid() {}

    /** What a group of the original's OreDictionary has become, as far as it exists. */
    static Set<Item> group(String name) {
        return GROUPS.getOrDefault(name, Set.of());
    }

    static Set<String> groups() {
        return GROUPS.keySet();
    }

    /** What the exported recipe makes, or empty if one of its ingredients does not exist yet. */
    static Optional<ItemStack> craft(MinecraftServer server, JsonObject recipe) {
        List<ItemStack> grid = new ArrayList<>();
        JsonArray inputs = recipe.getAsJsonArray("inputs");
        for (JsonElement input : inputs) {
            ItemStack stack = input.isJsonNull() ? ItemStack.EMPTY : ingredient(input.getAsJsonObject());
            if (stack.isEmpty() && !input.isJsonNull()) return Optional.empty();
            grid.add(stack);
        }
        boolean isShaped = recipe.has("width");
        int width = isShaped ? recipe.get("width").getAsInt() : grid.size() > 4 ? 3 : 2;
        int height = isShaped ? recipe.get("height").getAsInt() : width;
        while (grid.size() < width * height) grid.add(ItemStack.EMPTY);
        return Optional.of(Crafting.craft(server, width, height, grid.toArray(ItemStack[]::new)));
    }

    private static ItemStack ingredient(JsonObject input) {
        if (!input.has("ore")) return itemsOf(input).stream().findFirst().map(OriginalGrid::stackOf).orElse(ItemStack.EMPTY);
        String name = input.get("ore").getAsString();
        for (MaterialForm form : LONGEST_NAMES_FIRST) {
            if (!name.startsWith(form.name())) continue;
            String material = name.substring(form.name().length());
            Optional<ItemStack> stack = MaterialCatalog.get().materials().stream().filter(candidate -> candidate.name().equals(material)).findFirst()
                    .map(found -> MaterialItemLookup.stack(form.name(), found, 1)).filter(found -> !found.isEmpty());
            if (stack.isPresent()) return stack.get();
        }
        return group(name).stream().findFirst().map(OriginalGrid::stackOf).orElse(ItemStack.EMPTY);
    }

    private static ItemStack stackOf(Item item) {
        return item instanceof MaterialToolItem tool ? tool.create(ToolMaterials.of("Steel", "Wood")) : new ItemStack(item);
    }

    static Set<Item> itemsOf(JsonObject old) {
        String name = old.get("item").getAsString();
        int meta = old.get("meta").getAsInt();
        if (name.equals(TOOL)) return toolOf(meta).<Set<Item>>map(Set::of).orElse(Set.of());
        if (old.has("prefix")) {
            MaterialCatalog catalog = MaterialCatalog.get();
            Optional<Item> item = MaterialItemLookup.find(catalog.form(old.get("prefix").getAsString()), catalog.material(old.get("material").getAsString()));
            if (item.isPresent()) return Set.of(item.get());
        }
        return OldItems.find(name, meta);
    }

    static Optional<MaterialToolItem> toolOf(int meta) {
        return Optional.ofNullable(ORDINARY.get(meta)).or(() -> GTMoreTools.entries().stream()
                .filter(entry -> entry.originalId() == meta).findFirst().map(entry -> entry.item().get()));
    }

    /** An exported tool with its materials, or an ordinary stack. */
    static ItemStack output(JsonObject output) {
        int count = output.get("count").getAsInt();
        if (!output.get("item").getAsString().equals(TOOL)) return itemsOf(output).stream().findFirst().map(item -> new ItemStack(item, count)).orElse(ItemStack.EMPTY);
        String data = output.get("nbt").getAsString();
        return toolOf(output.get("meta").getAsInt()).map(tool -> tool.create(new ToolMaterials(material(data, "a", "b"), material(data, "c", "d"))))
                .orElse(ItemStack.EMPTY);
    }

    private static Material material(String data, String idKey, String nameKey) {
        return find(data, "[{,]" + idKey + ":(\\d+)").map(id -> MATERIALS.get(Integer.parseInt(id)))
                .or(() -> find(data, "[{,]" + nameKey + ":\"(\\w+)\"").map(MaterialCatalog.get()::material))
                .orElseThrow(() -> new AssertionError("No material in " + data));
    }

    static Optional<String> find(String data, String pattern) {
        Matcher matcher = Pattern.compile(pattern).matcher(data);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    static Stream<JsonObject> recipesFor(Function<JsonObject, Boolean> isWanted) {
        return ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && recipe.has("inputs")
                && isWanted.apply(recipe.getAsJsonObject("output"))).stream();
    }

    private static Map.Entry<Integer, MaterialToolItem> entry(int id, DeferredItem<? extends MaterialToolItem> tool) {
        return Map.entry(id, tool.get());
    }
}
