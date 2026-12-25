package gregexport.enchantments;

import gregapi.code.ObjectStack;
import gregapi.data.CS.ToolsGT;
import gregapi.item.multiitem.MultiItemTool;
import gregapi.item.multiitem.tools.IToolStats;
import gregapi.lang.LanguageHandler;
import gregapi.oredict.OreDictMaterial;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.MaterialReferences;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Writes enchantments.json: what each material gives tools, weapons, ammunition, ranged weapons, fishing rods and armour
 * ({@code mEnchantment*}), what kind of thing each tool counts as, and the enchantments that every tool of every material
 * really gets from {@code MultiItemTool.isItemStackUsable}.
 *
 * <p>Runs after materials.json is written and only names materials in it, so that file does not change. Materials with
 * enchantments that are not there are counted in {@code materialsLeftOut}.
 */
public final class EnchantmentExporter {
	private static final int COMPOUND = 10;
	private static final int TOOL_IDS = 32766;

	private EnchantmentExporter() {}

	public static void export(OutputFolder output) throws Exception {
		Map<String, Enchantment> used = new TreeMap<>();
		List<Json.Fields> materials = new ArrayList<>();
		int leftOut = 0;
		for (OreDictMaterial material : sorted()) {
			if (!hasAny(material)) continue;
			if (!MaterialReferences.all().contains(material)) {leftOut++; continue;}
			materials.add(Json.fields().with("material", material.mNameInternal)
				.with("tools", list(material.mEnchantmentTools, used)).with("weapons", list(material.mEnchantmentWeapons, used))
				.with("ammo", list(material.mEnchantmentAmmo, used)).with("ranged", list(material.mEnchantmentRanged, used))
				.with("fishing", list(material.mEnchantmentFishing, used)).with("armor", list(material.mEnchantmentArmors, used)));
		}

		MultiItemTool item = ToolsGT.sMetaTool;
		List<Json.Fields> tools = new ArrayList<>();
		List<Json.Fields> samples = new ArrayList<>();
		for (int id = 0; id < TOOL_IDS; id += 2) {
			IToolStats stats = item.getToolStatsInternal(id);
			if (stats == null) continue;
			tools.add(Json.fields().with("id", id).with("stats", stats.getClass().getSimpleName())
				.with("mining", stats.isMiningTool()).with("weapon", stats.isWeapon()).with("ranged", stats.isRangedWeapon()));
			for (OreDictMaterial material : sorted()) {
				if (!MaterialReferences.all().contains(material)) continue;
				ItemStack tool = item.getToolWithStats(id, material, material);
				if (tool == null) continue;
				List<Json.Fields> enchantments = read(tool, used);
				if (!enchantments.isEmpty()) samples.add(Json.fields().with("tool", id).with("material", material.mNameInternal).with("enchantments", enchantments));
			}
		}

		List<Json.Fields> names = new ArrayList<>();
		for (Enchantment enchantment : used.values()) {
			names.add(Json.fields().with("name", enchantment.func_77320_a()).with("id", enchantment.field_77352_x)
				.with("english", LanguageHandler.translate(enchantment.func_77320_a())).with("maxLevel", enchantment.func_77325_b()));
		}

		Map<String, List<Json.Fields>> parts = new LinkedHashMap<>();
		parts.put("enchantments", names);
		parts.put("materials", materials);
		parts.put("tools", tools);
		parts.put("samples", samples);
		List<Json.Fields> counts = new ArrayList<>();
		counts.add(Json.fields().with("materialsLeftOut", leftOut));
		parts.put("notes", counts);
		output.writeObjectOfArrays("enchantments.json", parts);
	}

	private static List<OreDictMaterial> sorted() {
		TreeSet<OreDictMaterial> all = new TreeSet<>(Comparator.comparing((OreDictMaterial material) -> material.mNameInternal));
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_MAP.values()) if (material != null) all.add(material);
		return new ArrayList<>(all);
	}

	private static boolean hasAny(OreDictMaterial material) {
		return !material.mEnchantmentTools.isEmpty() || !material.mEnchantmentWeapons.isEmpty() || !material.mEnchantmentAmmo.isEmpty()
			|| !material.mEnchantmentRanged.isEmpty() || !material.mEnchantmentFishing.isEmpty() || !material.mEnchantmentArmors.isEmpty();
	}

	/** In the order of the original, which decides what a tool gets when a material lists an enchantment twice. */
	private static List<Json.Fields> list(List<ObjectStack<Enchantment>> enchantments, Map<String, Enchantment> used) {
		List<Json.Fields> records = new ArrayList<>();
		for (ObjectStack<Enchantment> enchantment : enchantments) {
			used.put(enchantment.mObject.func_77320_a(), enchantment.mObject);
			records.add(Json.fields().with("enchantment", enchantment.mObject.func_77320_a()).with("level", enchantment.mAmount));
		}
		return records;
	}

	/** What the tool really carries, in the order of its NBT. */
	private static List<Json.Fields> read(ItemStack tool, Map<String, Enchantment> used) {
		List<Json.Fields> records = new ArrayList<>();
		NBTTagCompound nbt = tool.func_77978_p();
		if (nbt == null) return records;
		NBTTagList list = nbt.func_150295_c("ench", COMPOUND);
		for (int i = 0; i < list.func_74745_c(); i++) {
			NBTTagCompound entry = list.func_150305_b(i);
			Enchantment enchantment = Enchantment.field_77331_b[entry.func_74765_d("id")];
			used.put(enchantment.func_77320_a(), enchantment);
			records.add(Json.fields().with("enchantment", enchantment.func_77320_a()).with("level", entry.func_74765_d("lvl")));
		}
		return records;
	}
}
