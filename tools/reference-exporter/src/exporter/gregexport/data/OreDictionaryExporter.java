package gregexport.data;

import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/** Writes oredict.json.gz: the items behind each ore dictionary name that crafting recipes refer to. */
public final class OreDictionaryExporter {
	private OreDictionaryExporter() {}

	public static void export(OutputFolder output) throws IOException {
		List<Json.Fields> records = new ArrayList<>();
		for (String name : new TreeSet<>(Arrays.asList(OreDictionary.getOreNames()))) {
			List<Json.Fields> items = new ArrayList<>();
			for (Object stack : OreDictionary.getOres(name)) items.add(Stacks.describeIngredient((ItemStack)stack));
			if (!items.isEmpty()) records.add(Json.fields().with("name", name).with("items", items));
		}
		output.writeArray("oredict.json.gz", records);
	}
}
