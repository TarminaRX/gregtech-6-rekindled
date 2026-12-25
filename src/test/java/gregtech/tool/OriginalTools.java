package gregtech.tool;

import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTools;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Reads the tools in the exported data. */
public final class OriginalTools {
    /** All tools were one item in the original, told apart by their damage value. */
    private static final Map<Integer, DeferredItem<? extends MaterialToolItem>> BY_ID = Map.ofEntries(
            Map.entry(0, GTTools.SWORD), Map.entry(2, GTTools.PICKAXE), Map.entry(4, GTTools.SHOVEL),
            Map.entry(6, GTTools.AXE), Map.entry(8, GTTools.HOE), Map.entry(10, GTTools.SAW),
            Map.entry(12, GTTools.HARD_HAMMER), Map.entry(14, GTTools.SOFT_HAMMER), Map.entry(16, GTTools.WRENCH), Map.entry(18, GTTools.FILE),
            Map.entry(20, GTTools.CROWBAR), Map.entry(22, GTTools.SCREWDRIVER), Map.entry(26, GTTools.WIRE_CUTTER), Map.entry(34, GTTools.KNIFE), Map.entry(46, GTTools.ROLLING_PIN),
            Map.entry(48, GTTools.CHISEL), Map.entry(52, GTTools.MONKEY_WRENCH), Map.entry(54, GTTools.BENDING_CYLINDER),
            Map.entry(62, GTTools.MAGNIFYING_GLASS),
            Map.entry(72, GTTools.HAND_DRILL));
    private static final Map<Integer, Material> MATERIALS = MaterialCatalog.get().materials().stream()
            .filter(material -> material.id() > 0)
            .collect(Collectors.toMap(Material::id, Function.identity(), (first, second) -> first));

    private OriginalTools() {}

    /** The tool in an exported stack, or empty if the port does not have that kind yet. */
    public static Optional<ItemStack> read(JsonObject stack) {
        if (!stack.get("item").getAsString().equals("gregtech:gt.metatool.01")) return Optional.empty();
        String data = stack.get("nbt").getAsString();
        return Optional.ofNullable(BY_ID.get(stack.get("meta").getAsInt())).map(tool -> tool.get().create(
                new ToolMaterials(material(data, "a", "b"), material(data, "c", "d"))));
    }

    /** The original does not write a durability of 0 and later reads that as 1. */
    public static long durability(JsonObject stack) {
        return find(stack.get("nbt").getAsString(), "j:(\\d+)").map(Long::parseLong).orElse(1L);
    }

    private static Material material(String data, String idKey, String nameKey) {
        return find(data, "[{,]" + idKey + ":(\\d+)").map(id -> MATERIALS.get(Integer.parseInt(id)))
                .or(() -> find(data, "[{,]" + nameKey + ":\"(\\w+)\"").map(MaterialCatalog.get()::material))
                .orElseThrow(() -> new AssertionError("No material in " + data));
    }

    private static Optional<String> find(String data, String pattern) {
        Matcher matcher = Pattern.compile(pattern).matcher(data);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }
}
