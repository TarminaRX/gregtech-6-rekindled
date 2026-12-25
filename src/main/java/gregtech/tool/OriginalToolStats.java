package gregtech.tool;

import com.google.gson.reflect.TypeToken;
import gregtech.material.ReferenceDataLoader;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What {@code reference/tool-stats.json} says about each tool of the original: death message, blocking and tooltips. */
public final class OriginalToolStats {
    /** One tool, as Gson fills it. */
    public static final class Stats {
        public int id;
        public String stats;
        public String deathMessage;
        public boolean canBlock;
        public Map<String, List<String>> tooltips;
        public List<String> bareTooltip;
    }

    private static Map<Integer, Stats> byId;

    private OriginalToolStats() {}

    public static synchronized Map<Integer, Stats> all() {
        if (byId == null) {
            List<Stats> list = ReferenceDataLoader.read("tool-stats.json", new TypeToken<List<Stats>>() {});
            byId = list.stream().collect(Collectors.toUnmodifiableMap(stats -> stats.id, Function.identity()));
        }
        return byId;
    }

    /** Lines that the port's own code writes, with numbers of its own. */
    private static final List<String> WRITTEN_BY_CODE = List.of("Sneak Rightclick to switch Mode", "Ignites a Fire with a Chance of");

    /**
     * The lines the original wrote after the numbers of a tool: what it is used as and what it does. Colours are in the old codes,
     * and lines without one are grey, as the game of 1.7.10 drew them.
     */
    public static List<String> linesAfterNumbers(Item tool) {
        var id = ToolIds.of(tool);
        Stats stats = id.isPresent() ? all().get(id.getAsInt()) : null;
        if (stats == null) return List.of();
        List<String> lines = stats.tooltips.get("Steel");
        int first = 0;
        while (first < lines.size() && !lines.get(first).startsWith("§fDurability")) first++;
        return lines.stream().skip(first).filter(line -> !isNumbers(line))
                .filter(line -> WRITTEN_BY_CODE.stream().noneMatch(line::startsWith))
                .map(line -> line.startsWith("§") ? line : "§7" + line).toList();
    }

    /** The lines the original wrote before the numbers: what is special about the tool. */
    public static List<String> linesBeforeNumbers(Item tool) {
        var id = ToolIds.of(tool);
        Stats stats = id.isPresent() ? all().get(id.getAsInt()) : null;
        if (stats == null) return List.of();
        List<String> lines = stats.tooltips.get("Steel");
        return lines.stream().takeWhile(line -> !line.startsWith("§fDurability")).filter(line -> !line.contains("EU§f - Size: ")).map(line -> line.startsWith("§") ? line : "§7" + line).toList();
    }

    /** Whether the original knew the tool. */
    public static boolean knows(Item tool) {
        var id = ToolIds.of(tool);
        return id.isPresent() && all().containsKey(id.getAsInt());
    }

    private static boolean isNumbers(String line) {
        return line.startsWith("§fDurability") || line.startsWith("§fMelee Damage") || line.startsWith("§fMining Speed") || line.startsWith("§fCrafting Uses")
                || line.matches("§f.*§e Level: .*") || line.equals("§aUnburnable!") || line.startsWith("§8Can Penetrate") || line.startsWith("§8Can Auto-Collect");
    }

    /** Whether a right click raises it to block, as a sword did. */
    public static boolean canBlock(Item tool) {
        var id = ToolIds.of(tool);
        return id.isPresent() && all().containsKey(id.getAsInt()) && all().get(id.getAsInt()).canBlock;
    }
}
