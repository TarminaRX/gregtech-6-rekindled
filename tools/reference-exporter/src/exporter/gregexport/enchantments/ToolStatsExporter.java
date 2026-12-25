package gregexport.enchantments;

import gregapi.data.CS.ToolsGT;
import gregapi.data.MT;
import gregapi.item.multiitem.MultiItemTool;
import gregapi.item.multiitem.tools.IToolStats;
import gregapi.item.multiitem.tools.ToolStats;
import gregapi.oredict.OreDictMaterial;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes tool-stats.json: for every tool, its death message, whether it blocks, its sounds, and its tooltip lines with their
 * colour codes, made of a few materials and of none, as the creative tab shows it. Enchantments are not part of these lines.
 */
public final class ToolStatsExporter {
	private static final int TOOL_IDS = 32766;
	private static final long CHARGE = 1_000_000;
	private static final OreDictMaterial[] MATERIALS = {MT.Steel, MT.W, MT.Bronze};

	private ToolStatsExporter() {}

	public static void export(OutputFolder output) throws Exception {
		MultiItemTool item = ToolsGT.sMetaTool;
		List<Json.Fields> tools = new ArrayList<>();
		for (int id = 0; id < TOOL_IDS; id += 2) {
			IToolStats stats = item.getToolStatsInternal(id);
			if (stats == null) continue;
			Map<String, List<String>> tooltips = new LinkedHashMap<>();
			long voltage = voltage(stats.getClass().getSimpleName());
			for (OreDictMaterial material : MATERIALS) {
				// Electric ones with a full battery of a million.
				ItemStack tool = voltage > 0 ? item.getToolWithStats(id, 1, material, MT.WOODS.Spruce, CHARGE, voltage, CHARGE) : item.getToolWithStats(id, material, MT.WOODS.Spruce);
				tooltips.put(material.mNameInternal, tooltip(item, tool));
			}
			tools.add(Json.fields().with("id", id).with("stats", stats.getClass().getSimpleName())
				.withOptional("deathMessage", stats instanceof ToolStats ? ((ToolStats)stats).getDeathMessage() : null)
				.with("canBlock", stats.canBlock())
				.withOptional("craftingSound", stats.getCraftingSound()).withOptional("hitSound", stats.getEntityHitSound())
				.withOptional("miningSound", stats.getMiningSound()).withOptional("breakingSound", stats.getBreakingSound())
				.with("tooltips", tooltips).with("bareTooltip", tooltip(item, new ItemStack(item, 1, id))));
		}
		output.writeArray("tool-stats.json", tools);
	}

	private static long voltage(String stats) {
		if (stats.contains("_LV")) return 32;
		if (stats.contains("_MV")) return 128;
		return stats.contains("_HV") ? 512 : 0;
	}

	@SuppressWarnings("unchecked")
	private static List<String> tooltip(MultiItemTool item, ItemStack stack) {
		List<String> lines = new ArrayList<>();
		item.func_77624_a(stack, null, lines, false);
		return lines;
	}
}
