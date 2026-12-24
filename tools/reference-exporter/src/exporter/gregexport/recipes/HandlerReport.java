package gregexport.recipes;

import gregapi.oredict.OreDictPrefix;
import gregapi.recipes.IRecipeMapHandler;
import gregapi.recipes.Recipe.RecipeMap;
import gregapi.recipes.handlers.RecipeMapHandlerMaterial;
import gregapi.recipes.handlers.RecipeMapHandlerPrefix;
import gregapi.util.ST;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Collects what each on-demand handler turns into what, and writes it to HANDLERS.md with one row per kind of output. */
public final class HandlerReport {
	/** All handlers of a map that give the same kind of output with the same extra ingredients. */
	private static final class Row {
		final Set<String> sources = new TreeSet<>();
		int recipes;
	}

	private final Map<String, Map<String, Row>> rowsByMap = new TreeMap<>();

	void add(RecipeMap map, IRecipeMapHandler handler, int createdRecipes) {
		String output, extras, source;
		if (handler instanceof RecipeMapHandlerPrefix) {
			Object[] outputs = (Object[])read(handler, "mOutputPrefixes");
			boolean leavesDust = (Boolean)read(handler, "mOutputPulverizedRemains");
			output = names(outputs) + (outputs.length > 0 && leavesDust ? " + " : "") + (leavesDust ? "leftover dust" : "")
				+ item(" + ", (ItemStack)read(handler, "mAdditionalOutput")) + fluid(" + ", (FluidStack)read(handler, "mFluidOutputPerUnit"));
			extras = extras(handler);
			source = amounts((byte[])read(handler, "mInputAmounts")) + " " + names((Object[])read(handler, "mInputPrefixes"))
				+ (outputs.length > 0 ? " → " + amounts((byte[])read(handler, "mOutputAmounts")) : "");
		} else if (handler instanceof RecipeMapHandlerMaterial) {
			output = "same form of `" + read(handler, "mOutputMaterial") + "`" + fluid(" + ", (FluidStack)read(handler, "mFluidOutputPerUnit"));
			extras = extras(handler);
			source = "`" + read(handler, "mInputMaterial") + "`";
		} else {
			output = "crushed ore and byproducts";
			extras = "";
			source = "ore blocks and raw ores";
		}
		Row row = rowsByMap.computeIfAbsent(map.mNameInternal, name -> new TreeMap<>()).computeIfAbsent(output + " | " + extras, key -> new Row());
		row.sources.add(source);
		row.recipes += createdRecipes;
	}

	/** Both handler classes use the same field names, declared in each. */
	private static Object read(IRecipeMapHandler handler, String field) {
		return PrivateFields.read(handler instanceof RecipeMapHandlerPrefix ? RecipeMapHandlerPrefix.class : RecipeMapHandlerMaterial.class, handler, field);
	}

	private static String extras(IRecipeMapHandler handler) {
		ItemStack item = (ItemStack)read(handler, "mAdditionalInput");
		return item("", item) + fluid(item == null ? "" : " + ", (FluidStack)read(handler, "mFluidInputPerUnit"));
	}

	private static String item(String separator, ItemStack item) {
		if (item == null) return "";
		return separator + (item.field_77994_a == 0 ? "" : item.field_77994_a + " ") + item.func_82833_r()
			+ " `" + ST.regName(item) + ":" + ST.meta_(item) + "`" + (item.field_77994_a == 0 ? " (kept)" : "");
	}

	private static String fluid(String separator, FluidStack fluid) {
		return fluid == null ? "" : separator + "fluid `" + fluid.getFluid().getName() + "`";
	}

	private static String names(Object[] prefixes) {
		StringBuilder text = new StringBuilder();
		for (Object prefix : prefixes) text.append(text.length() == 0 ? "`" : " + `").append(((OreDictPrefix)prefix).mNameInternal).append('`');
		return text.toString();
	}

	private static String amounts(byte[] amounts) {
		StringBuilder text = new StringBuilder();
		for (byte amount : amounts) text.append(text.length() == 0 ? "" : "+").append(amount);
		return text.toString();
	}

	public void write(OutputFolder output) throws IOException {
		StringBuilder text = new StringBuilder("# Recipes made on demand\n\n")
			.append("These handlers create a recipe the first time a player uses a matching item. The resulting recipes are in `recipes-on-demand/`.\n\n")
			.append("In the last column, \"2 `plate` → 3\" means that two plates give three of the output. ")
			.append("Costs, chances and fluid amounts are in the `handlers` field of each file in `recipes/`. ")
			.append("The recipe count leaves out recipes that already existed, so it can be 0.\n");
		for (Map.Entry<String, Map<String, Row>> map : rowsByMap.entrySet()) {
			text.append("\n## ").append(map.getKey()).append("\n\n| Output | Also needs | New recipes | Made from |\n|---|---|---:|---|\n");
			for (Map.Entry<String, Row> row : map.getValue().entrySet())
				text.append("| ").append(row.getKey()).append(" | ").append(row.getValue().recipes).append(" | ").append(String.join(", ", row.getValue().sources)).append(" |\n");
		}
		output.writeText("HANDLERS.md", text.toString());
	}
}
