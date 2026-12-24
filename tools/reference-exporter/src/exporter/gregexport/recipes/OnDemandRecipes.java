package gregexport.recipes;

import gregapi.oredict.OreDictItemData;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictPrefix;
import gregapi.recipes.IRecipeMapHandler;
import gregapi.recipes.Recipe;
import gregapi.recipes.Recipe.RecipeMap;
import gregapi.recipes.handlers.RecipeMapHandlerCrushing;
import gregapi.recipes.handlers.RecipeMapHandlerMaterial;
import gregapi.recipes.handlers.RecipeMapHandlerPrefix;
import gregapi.util.OM;
import gregexport.PrivateFields;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Makes a map's handlers create every recipe they can, by offering them each material in turn, as the game does when a
 * player inserts it. This changes the map, so export its stored recipes first.
 */
final class OnDemandRecipes {
	private OnDemandRecipes() {}

	static List<Recipe> create(RecipeMap map, HandlerReport report) {
		Set<Recipe> stored = Collections.newSetFromMap(new IdentityHashMap<Recipe, Boolean>());
		stored.addAll(map.mRecipeList);
		if (map.mConfigFile != null) map.mConfigFile.mSaveOnEdit = false; // Otherwise every recipe rewrites the config file.
		for (IRecipeMapHandler handler : new ArrayList<>(map.mRecipeMapHandlers)) {
			int before = map.mRecipeList.size();
			runHandler(map, handler);
			report.add(map, handler, map.mRecipeList.size() - before);
		}
		List<Recipe> created = new ArrayList<>();
		for (Recipe recipe : map.mRecipeList) if (!stored.contains(recipe)) created.add(recipe);
		return created;
	}

	private static void runHandler(RecipeMap map, IRecipeMapHandler handler) {
		if (handler instanceof RecipeMapHandlerPrefix) {
			shortenDuplicateCheck(map, (ItemStack)PrivateFields.read(RecipeMapHandlerPrefix.class, handler, "mAdditionalInput"));
			OreDictPrefix input = ((OreDictPrefix[])PrivateFields.read(RecipeMapHandlerPrefix.class, handler, "mInputPrefixes"))[0];
			for (OreDictMaterial material : inIdOrder(input.mRegisteredMaterials)) ((RecipeMapHandlerPrefix)handler).addRecipeForMaterial(map, material);
		} else if (handler instanceof RecipeMapHandlerMaterial) {
			shortenDuplicateCheck(map, (ItemStack)PrivateFields.read(RecipeMapHandlerMaterial.class, handler, "mAdditionalInput"));
			for (OreDictPrefix prefix : OreDictPrefix.VALUES) ((RecipeMapHandlerMaterial)handler).addRecipeForPrefix(map, prefix);
		} else if (handler instanceof RecipeMapHandlerCrushing) {
			for (String name : new TreeSet<>(Arrays.asList(OreDictionary.getOreNames())))
				for (Object stack : new ArrayList<Object>(OreDictionary.getOres(name))) offerOre(map, handler, (ItemStack)stack);
		} else {
			throw new IllegalStateException("Unknown kind of recipe handler: " + handler.getClass().getName());
		}
	}

	/**
	 * Before adding a recipe, the map looks for an existing match in the recipe list of each input. The list of an
	 * extruder mould grows to thousands of recipes, which makes that check take minutes. But any match that also needs the
	 * material item is found through that item's own list, so the mould's list only has to keep recipes using nothing else.
	 */
	private static void shortenDuplicateCheck(RecipeMap map, ItemStack sharedInput) {
		if (sharedInput == null) return;
		Collection<Recipe> recipes = map.mRecipeItemMap.get(sharedInput);
		if (recipes instanceof SingleInputRecipes) return;
		Collection<Recipe> shortened = new SingleInputRecipes();
		if (recipes != null) shortened.addAll(recipes);
		map.mRecipeItemMap.put(sharedInput, shortened);
	}

	private static final class SingleInputRecipes extends HashSet<Recipe> {
		@Override
		public boolean add(Recipe recipe) {
			int inputs = 0;
			for (ItemStack input : recipe.mInputs) if (input != null) inputs++;
			return inputs <= 1 && super.add(recipe);
		}
	}

	private static void offerOre(RecipeMap map, IRecipeMapHandler handler, ItemStack ore) {
		OreDictItemData data = OM.data(ore);
		if (data != null && data.mPrefix != null && data.mMaterial != null) handler.addRecipesUsing(map, false, ore, data);
	}

	private static List<OreDictMaterial> inIdOrder(Set<OreDictMaterial> materials) {
		List<OreDictMaterial> ordered = new ArrayList<>(materials);
		Collections.sort(ordered, (first, second) -> first.mID != second.mID
			? Integer.compare(first.mID, second.mID) : first.mNameInternal.compareTo(second.mNameInternal));
		return ordered;
	}
}
