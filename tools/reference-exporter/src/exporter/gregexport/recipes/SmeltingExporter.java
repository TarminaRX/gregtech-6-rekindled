package gregexport.recipes;

import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.Stacks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Writes smelting.json: the final vanilla furnace recipes. */
public final class SmeltingExporter {
	private SmeltingExporter() {}

	public static void export(OutputFolder output) throws IOException {
		TreeMap<String, Json.Fields> records = new TreeMap<>();
		FurnaceRecipes furnace = FurnaceRecipes.func_77602_a();
		for (Object entry : furnace.func_77599_b().entrySet()) {
			ItemStack input = (ItemStack)((Map.Entry<?, ?>)entry).getKey(), result = (ItemStack)((Map.Entry<?, ?>)entry).getValue();
			Json.Fields record = Json.fields()
				.with("input", Stacks.describeIngredient(input))
				.with("output", Stacks.describe(result))
				.with("experience", furnace.func_151398_b(result));
			records.put(Json.write(record), record);
		}
		List<Json.Fields> sorted = new ArrayList<>(records.values());
		output.writeArray("smelting.json", sorted);
	}
}
