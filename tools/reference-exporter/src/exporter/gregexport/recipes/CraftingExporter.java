package gregexport.recipes;

import gregapi.code.ICondition;
import gregapi.oredict.OreDictItemData;
import gregapi.oredict.OreDictManager;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictPrefix;
import gregapi.recipes.AdvancedCrafting1ToY;
import gregapi.recipes.AdvancedCraftingShaped;
import gregapi.recipes.AdvancedCraftingShapeless;
import gregapi.recipes.AdvancedCraftingTool;
import gregapi.recipes.AdvancedCraftingXToY;
import gregapi.recipes.ICraftingRecipeGT;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import gregexport.data.MaterialReferences;
import gregexport.data.Stacks;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Writes crafting.json.gz in the game's own list order, because the first matching recipe wins. */
public final class CraftingExporter {
	private final Map<Object, String> oreNamesByList = new IdentityHashMap<>();

	private CraftingExporter() {
		// Recipes hold the very list the ore dictionary hands out, so the list's identity gives the name.
		for (String name : OreDictionary.getOreNames()) oreNamesByList.put(OreDictionary.getOres(name), name);
	}

	public static void export(OutputFolder output) throws IOException {
		CraftingExporter exporter = new CraftingExporter();
		List<Json.Fields> records = new ArrayList<>();
		for (Object recipe : CraftingManager.func_77594_a().func_77592_b()) records.add(exporter.describe((IRecipe)recipe));
		output.writeArray("crafting.json.gz", records);
	}

	private Json.Fields describe(IRecipe recipe) {
		Json.Fields fields = Json.fields().with("class", recipe.getClass().getName());
		if (recipe instanceof AdvancedCrafting1ToY) describeConversion((AdvancedCrafting1ToY)recipe, fields);
		else if (recipe instanceof AdvancedCraftingXToY) describeConversion((AdvancedCraftingXToY)recipe, fields);
		else if (recipe instanceof AdvancedCraftingTool) describeToolAssembly((AdvancedCraftingTool)recipe, fields);
		else describeOrdinary(recipe, fields);
		if (recipe instanceof ICraftingRecipeGT) fields
			.with("removable", ((ICraftingRecipeGT)recipe).isRemovableByGT())
			.with("autocraftable", ((ICraftingRecipeGT)recipe).isAutocraftableByGT());
		return fields;
	}

	private void describeOrdinary(IRecipe recipe, Json.Fields fields) {
		if (recipe instanceof ShapedRecipes) {
			fields.with("type", "shaped")
				.with("width", PrivateFields.read(ShapedRecipes.class, recipe, "field_77576_b"))
				.with("height", PrivateFields.read(ShapedRecipes.class, recipe, "field_77577_c"))
				.with("mirrored", true)
				.with("inputs", ingredients(Arrays.asList((ItemStack[])PrivateFields.read(ShapedRecipes.class, recipe, "field_77574_d"))));
		} else if (recipe instanceof ShapedOreRecipe) {
			ShapedOreRecipe shaped = (ShapedOreRecipe)recipe;
			fields.with("type", "shaped")
				.with("width", PrivateFields.read(ShapedOreRecipe.class, shaped, "width"))
				.with("height", PrivateFields.read(ShapedOreRecipe.class, shaped, "height"))
				.with("mirrored", PrivateFields.read(ShapedOreRecipe.class, shaped, "mirrored"))
				.with("inputs", ingredients(Arrays.asList(shaped.getInput())));
		} else if (recipe instanceof ShapelessRecipes) {
			fields.with("type", "shapeless").with("inputs", ingredients((List<?>)PrivateFields.read(ShapelessRecipes.class, recipe, "field_77579_b")));
		} else if (recipe instanceof ShapelessOreRecipe) {
			fields.with("type", "shapeless").with("inputs", ingredients(((ShapelessOreRecipe)recipe).getInput()));
		} else {
			fields.with("type", "special"); // Behaviour lives in code, e.g. dyeing armour.
			return;
		}
		fields.with("output", Stacks.describe(recipe.func_77571_b()));
		if (recipe instanceof AdvancedCraftingShaped || recipe instanceof AdvancedCraftingShapeless) describeGregTechOptions(recipe, fields);
	}

	private static void describeGregTechOptions(IRecipe recipe, Json.Fields fields) {
		Class<?> owner = recipe instanceof AdvancedCraftingShaped ? AdvancedCraftingShaped.class : AdvancedCraftingShapeless.class;
		fields.with("dismantleable", PrivateFields.read(owner, recipe, "mDismantleable")).with("keepsNbt", PrivateFields.read(owner, recipe, "mKeepingNBT"));
		Enchantment[] enchantments = (Enchantment[])PrivateFields.read(owner, recipe, "mEnchantmentsAdded");
		int[] levels = (int[])PrivateFields.read(owner, recipe, "mEnchantmentLevelsAdded");
		List<Json.Fields> added = new ArrayList<>();
		for (int i = 0; i < enchantments.length; i++)
			added.add(Json.fields().with("id", enchantments[i].field_77352_x).with("name", enchantments[i].func_77320_a()).with("level", levels[i]));
		if (!added.isEmpty()) fields.with("enchantments", added);
	}

	private static void describeConversion(AdvancedCrafting1ToY recipe, Json.Fields fields) {
		fields.with("type", "prefixConversion")
			.with("inputPrefix", recipe.mInput.mNameInternal).with("inputCount", 1)
			.with("outputPrefix", recipe.mOutput.mNameInternal).with("outputCount", recipe.mOutputCount)
			.with("emptySlotsBefore", recipe.mEmpty).with("materials", materialsFor(recipe.mInput, recipe::hasOutputFor));
	}

	private static void describeConversion(AdvancedCraftingXToY recipe, Json.Fields fields) {
		fields.with("type", "prefixConversion")
			.with("inputPrefix", recipe.mInput.mNameInternal).with("inputCount", recipe.mInputCount)
			.with("outputPrefix", recipe.mOutput.mNameInternal).with("outputCount", recipe.mOutputCount)
			.with("materials", materialsFor(recipe.mInput, recipe::hasOutputFor));
	}

	/** Those with an id come first, in its order. Superconductor has none, but there are wires of it. */
	private static List<String> materialsFor(OreDictPrefix input, Predicate<OreDictMaterial> hasOutput) {
		List<String> names = new ArrayList<>();
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_ARRAY) if (material != null && hasOutput.test(material)) names.add(MaterialReferences.nameOf(material));
		OreDictMaterial.MATERIAL_MAP.values().stream()
			.filter(material -> material.mID < 0 && hasOutput.test(material) && isMadeOf(input.mat(material, 1), material))
			.map(MaterialReferences::nameOf).distinct().sorted().forEach(names::add);
		return names;
	}

	/** Other names for a material, such as Aluminum, lead to an item of the real one. */
	private static boolean isMadeOf(ItemStack stack, OreDictMaterial material) {
		OreDictItemData data = stack == null ? null : OreDictManager.INSTANCE.getItemData(stack);
		return data != null && data.mMaterial != null && data.mMaterial.mMaterial == material;
	}

	/** Tool head plus the head material's own handle. "materials" lists the head materials the recipe accepts. */
	private static void describeToolAssembly(AdvancedCraftingTool recipe, Json.Fields fields) {
		fields.with("type", "toolAssembly")
			.with("headPrefix", recipe.mToolHead.mNameInternal).with("handlePrefix", "stick")
			.with("tool", Stacks.describe(((IRecipe)recipe).func_77571_b())).with("toolId", recipe.mToolID)
			.with("materials", acceptedMaterials(recipe.mCondition));
	}

	@SuppressWarnings("unchecked")
	private static List<String> acceptedMaterials(ICondition<?> condition) {
		List<String> names = new ArrayList<>();
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_ARRAY)
			if (material != null && ((ICondition<OreDictMaterial>)condition).isTrue(material)) names.add(MaterialReferences.nameOf(material));
		return names;
	}

	private List<Object> ingredients(List<?> inputs) {
		List<Object> ingredients = new ArrayList<>();
		for (Object input : inputs) ingredients.add(ingredient(input));
		return ingredients;
	}

	private Object ingredient(Object input) {
		if (input == null) return null;
		if (input instanceof ItemStack) return Stacks.describeIngredient((ItemStack)input);
		String oreName = oreNamesByList.get(input);
		if (oreName != null) return Json.fields().with("ore", oreName);
		List<Json.Fields> choices = new ArrayList<>();
		for (Object choice : (List<?>)input) choices.add(Stacks.describeIngredient((ItemStack)choice));
		return Json.fields().with("anyOf", choices);
	}
}
