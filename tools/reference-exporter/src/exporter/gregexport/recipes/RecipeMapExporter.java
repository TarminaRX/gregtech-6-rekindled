package gregexport.recipes;

import gregapi.recipes.IRecipeMapHandler;
import gregapi.recipes.Recipe;
import gregapi.recipes.Recipe.RecipeMap;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.Stacks;
import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Writes one compressed file per recipe map to recipes/, with the recipes that exist once loading has finished.
 * Maps with handlers also get a file in recipes-on-demand/, with the recipes those handlers create during play.
 */
public final class RecipeMapExporter {
	private RecipeMapExporter() {}

	public static HandlerReport export(OutputFolder output) throws IOException {
		HandlerReport report = new HandlerReport();
		for (RecipeMap map : RecipeMap.RECIPE_MAP_LIST) {
			if (map.mNameInternal.isEmpty()) continue;
			output.writeObjectWithArray("recipes/" + map.mNameInternal + ".json.gz", describe(map), "recipes", describeSorted(map.mRecipeList));
			if (map.mRecipeMapHandlers.isEmpty()) continue;
			output.writeObjectWithArray("recipes-on-demand/" + map.mNameInternal + ".json.gz",
				Json.fields().with("name", map.mNameInternal), "recipes", describeSorted(OnDemandRecipes.create(map, report)));
		}
		return report;
	}

	/** What machines have to know about each map before they run a recipe. The recipes themselves are in other files. */
	public static void exportSettings(OutputFolder output) throws IOException {
		List<Json.Fields> records = new ArrayList<>();
		for (RecipeMap map : RecipeMap.RECIPE_MAP_LIST) {
			if (map.mNameInternal.isEmpty()) continue;
			records.add(Json.fields()
				.with("name", map.mNameInternal)
				.with("displayName", map.mNameLocal)
				.with("inputSlots", map.mInputItemsCount)
				.with("outputSlots", map.mOutputItemsCount)
				.with("fluidInputSlots", map.mInputFluidCount)
				.with("fluidOutputSlots", map.mOutputFluidCount)
				.with("minimalInputItems", map.mMinimalInputItems)
				.with("minimalInputFluids", map.mMinimalInputFluids)
				.with("minimalInputs", map.mMinimalInputs)
				.with("gui", map.mGUIPath)
				.with("progressBarDirection", map.mProgressBarDirection)
				.with("progressBarAmount", map.mProgressBarAmount)
				// The most of each fluid that any recipe takes. Tanks hold a multiple of it.
				.with("fluidInputSizes", new TreeMap<>(map.mMinInputTankSizes)));
		}
		output.writeArray("recipe-maps.json", records);
	}

	/** Most maps keep recipes in a hash set, so there is no original order to preserve. */
	private static List<Json.Raw> describeSorted(Collection<Recipe> recipes) {
		List<String> lines = new ArrayList<>();
		for (Recipe recipe : recipes) lines.add(Json.write(describe(recipe)));
		Collections.sort(lines);
		List<Json.Raw> sorted = new ArrayList<>();
		for (String line : lines) sorted.add(new Json.Raw(line));
		return sorted;
	}

	private static Json.Fields describe(RecipeMap map) {
		List<Json.Fields> handlers = new ArrayList<>();
		for (IRecipeMapHandler handler : map.mRecipeMapHandlers) handlers.add(HandlerDescriber.describe(handler));
		return Json.fields()
			.with("name", map.mNameInternal)
			.withOptional("aliases", aliasesOf(map))
			.with("displayName", map.mNameLocal)
			.with("class", map.getClass().getName())
			.with("isFuelMap", RecipeMap.FUEL_MAP_LIST.contains(map))
			.with("inputSlots", map.mInputItemsCount)
			.with("outputSlots", map.mOutputItemsCount)
			.with("fluidInputSlots", map.mInputFluidCount)
			.with("fluidOutputSlots", map.mOutputFluidCount)
			.with("minimalInputItems", map.mMinimalInputItems)
			.with("minimalInputFluids", map.mMinimalInputFluids)
			.with("minimalInputs", map.mMinimalInputs)
			.with("power", map.mPower)
			.with("combinePower", map.mCombinePower)
			.with("needsOutputs", map.mNeedsOutputs)
			.with("useBucketSizeIn", map.mUseBucketSizeIn)
			.with("useBucketSizeOut", map.mUseBucketSizeOut)
			.with("maxFluidInputSize", map.mMaxFluidInputSize)
			.with("maxFluidOutputSize", map.mMaxFluidOutputSize)
			.with("showsVoltageAndAmperage", map.mShowVoltageAmperageInNEI)
			.with("specialValuePre", map.mNEISpecialValuePre)
			.with("specialValueMultiplier", map.mNEISpecialValueMultiplier)
			.with("specialValuePost", map.mNEISpecialValuePost)
			.with("shownInNei", map.mNEIAllowed)
			.with("gui", map.mGUIPath)
			.with("progressBarDirection", map.mProgressBarDirection)
			.with("progressBarAmount", map.mProgressBarAmount)
			.with("handlers", handlers);
	}

	/** Other names the map is registered under. */
	private static Set<String> aliasesOf(RecipeMap map) {
		Set<String> aliases = new TreeSet<>();
		for (Map.Entry<String, RecipeMap> entry : RecipeMap.RECIPE_MAPS.entrySet())
			if (entry.getValue() == map && !entry.getKey().equals(map.mNameInternal)) aliases.add(entry.getKey());
		return aliases.isEmpty() ? null : aliases;
	}

	private static Json.Fields describe(Recipe recipe) {
		return Json.fields()
			.with("inputs", Stacks.describeAll(recipe.mInputs))
			.with("outputs", Stacks.describeAll(recipe.mOutputs))
			.with("chances", numbers(recipe.mChances))
			.withOptional("maxChances", allDefault(recipe.mMaxChances) ? null : numbers(recipe.mMaxChances))
			.with("fluidInputs", Stacks.describeAll(recipe.mFluidInputs))
			.with("fluidOutputs", Stacks.describeAll(recipe.mFluidOutputs))
			.with("eut", recipe.mEUt)
			.with("duration", recipe.mDuration)
			.with("special", recipe.mSpecialValue)
			.withOptional("specialItems", specialItems(recipe.mSpecialItems))
			.with("enabled", recipe.mEnabled)
			.with("hidden", recipe.mHidden)
			.with("fake", recipe.mFakeRecipe)
			.withOptional("canBeBuffered", recipe.mCanBeBuffered ? null : false)
			.withOptional("needsEmptyOutput", recipe.mNeedsEmptyOutput ? true : null)
			.withOptional("ignoresNbt", recipe.mNoNBTChecks ? true : null);
	}

	private static List<Long> numbers(long[] values) {
		List<Long> numbers = new ArrayList<>();
		for (long value : values) numbers.add(value);
		return numbers;
	}

	private static boolean allDefault(long[] maxChances) {
		for (long chance : maxChances) if (chance != 10000) return false;
		return true;
	}

	private static List<Json.Fields> specialItems(Object special) {
		if (special == null) return null;
		Iterable<?> elements = special instanceof Object[] ? Arrays.asList((Object[])special)
			: special instanceof Iterable ? (Iterable<?>)special : Collections.singletonList(special);
		List<Json.Fields> items = new ArrayList<>();
		for (Object element : elements) items.add(Stacks.describe((ItemStack)element));
		return items;
	}
}
