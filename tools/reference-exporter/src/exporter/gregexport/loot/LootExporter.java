package gregexport.loot;

import gregapi.data.LH;
import gregapi.util.ST;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import gregexport.data.Stacks;
import gregtech.worldgen.ChestGenHooksChestReplacer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraftforge.common.ChestGenHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Writes loot.json: every kind of chest as it is after the original has loaded, with how many stacks it rolls and the
 * weighted entries that each roll picks from. Rolls draw {@code min + random(max - min)} times, so {@code max} itself
 * never comes up, and an entry gives {@code min} to {@code max} items, each one a stack of its own if that is more than
 * {@code stackSize}. Every stack lands in a random slot of the chest, over whatever was there.
 */
public final class LootExporter {
	private LootExporter() {}

	@SuppressWarnings("unchecked")
	public static void export(OutputFolder output) throws Exception {
		Map<String, ChestGenHooks> all = new TreeMap<>((Map<String, ChestGenHooks>)PrivateFields.read(ChestGenHooks.class, null, "chestInfo"));
		List<Json.Fields> kinds = new ArrayList<>();
		for (Map.Entry<String, ChestGenHooks> kind : all.entrySet()) kinds.add(describe(kind.getKey(), kind.getValue()));
		List<Json.Fields> order = new ArrayList<>();
		for (String name : ST.LOOT_TABLES) order.add(Json.fields().with("name", name));
		Map<String, List<Json.Fields>> parts = new java.util.LinkedHashMap<>();
		parts.put("kinds", kinds);
		parts.put("lootTables", order);
		output.writeObjectOfArrays("loot.json", parts);
	}

	@SuppressWarnings("unchecked")
	private static Json.Fields describe(String name, ChestGenHooks kind) throws Exception {
		List<Json.Fields> entries = new ArrayList<>();
		for (WeightedRandomChestContent entry : (List<WeightedRandomChestContent>)PrivateFields.read(ChestGenHooks.class, kind, "contents")) {
			ItemStack stack = (ItemStack)PrivateFields.read(WeightedRandomChestContent.class, entry, "field_76297_b");
			// Forge adds this method at run time, so it is not there to compile against.
			Object rolled = stack.func_77973_b().getClass().getMethod("getChestGenBase", ChestGenHooks.class, Random.class, WeightedRandomChestContent.class)
				.invoke(stack.func_77973_b(), kind, new Random(0), entry);
			entries.add(Json.fields()
				.with("weight", PrivateFields.read(WeightedRandomChestContent.class.getSuperclass(), entry, "field_76292_a"))
				.with("min", PrivateFields.read(WeightedRandomChestContent.class, entry, "field_76295_d"))
				.with("max", PrivateFields.read(WeightedRandomChestContent.class, entry, "field_76296_e"))
				.with("stackSize", stack.func_77976_d())
				// Enchanted books become a random one each time.
				.with("randomized", rolled != entry)
				.with("item", Stacks.describe(stack)));
		}
		String englishName = LH.get("loot." + name, "");
		return Json.fields().with("name", name)
			.withOptional("englishName", englishName.isEmpty() ? null : englishName)
			.with("min", kind.getMin()).with("max", kind.getMax())
			.withOptional("replacedByChest", kind instanceof ChestGenHooksChestReplacer ? (int)((ChestGenHooksChestReplacer)kind).mChestID : null)
			.with("entries", entries);
	}
}
