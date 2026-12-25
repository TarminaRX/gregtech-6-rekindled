package gregexport.food;

import gregapi.code.ItemStackContainer;
import gregapi.data.CS;
import gregapi.data.FL;
import gregapi.data.IL;
import gregapi.data.LH;
import gregapi.item.IItemRottable;
import gregapi.item.multiitem.MultiItem;
import gregapi.item.multiitem.MultiItemRandom;
import gregapi.item.multiitem.behaviors.Behavior_Turn_Into;
import gregapi.item.multiitem.behaviors.IBehavior;
import gregapi.item.multiitem.food.FoodStat;
import gregapi.item.multiitem.food.FoodStatDrink;
import gregapi.item.multiitem.food.FoodStatLink;
import gregapi.item.multiitem.food.IFoodStat;
import gregapi.oredict.OreDictItemData;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.util.OM;
import gregapi.util.ST;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import gregexport.data.Stacks;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraftforge.oredict.OreDictionary;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Writes everything about eating and drinking.
 *
 * <ul>
 * <li>food-stats.json: what every edible item does. Bottles of something in drink-stats.json only name the fluid they contain.
 * <li>drink-stats.json: the same for fluids, by their names.
 * <li>food-items.json: names, stack sizes and so on of all items in the groups for food, cans and bottles, edible or not.
 * <li>food-doses.json: what items of vanilla do to the body besides filling the stomach.
 * <li>sandwich-ingredients.json: what goes on a sandwich, and what each kind looks like.
 * </ul>
 */
public final class FoodExporter {
	/** Stands for any damage value. */
	private static final int WILDCARD = 32767;
	private static final int INGREDIENT_KINDS = 256;
	/** Effects of other mods. Without those mods they do nothing. */
	private static final Map<Integer, String> FOREIGN_EFFECTS = new HashMap<>();

	static {
		String[] names = {"radiation", "hypothermia", "heatstroke", "frostbite", "dehydration", "insanity", "flammable", "slippery", "conductive", "sticky"};
		for (int i = 0; i < names.length; i++) FOREIGN_EFFECTS.put(-2 - i, names[i]);
	}

	private FoodExporter() {}

	public static void export(OutputFolder output) throws IOException {
		List<MultiItemRandom> groups = Arrays.asList(CS.ItemsGT.FOOD, CS.ItemsGT.CANS, CS.ItemsGT.BOTTLES, CS.ItemsGT.TOOLS, CS.ItemsGT.TECH);
		List<Json.Fields> stats = new ArrayList<>();
		List<Json.Fields> items = new ArrayList<>();
		for (MultiItemRandom group : groups) {
			for (Map.Entry<Short, IFoodStat> entry : new TreeMap<>(group.mFoodStats).entrySet()) {
				ItemStack stack = ST.make(group, 1, entry.getKey());
				stats.add(describe(Json.fields().with("item", ST.regName(stack)).with("meta", entry.getKey())
					.withOptional("contains", Stacks.describe(FL.getFluid(stack, true))), entry.getValue()));
			}
		}
		for (MultiItemRandom group : groups.subList(0, 3))
			for (int meta = group.mEnabledItems.nextSetBit(0); meta >= 0; meta = group.mEnabledItems.nextSetBit(meta + 1)) items.add(item(group, meta));
		output.writeArray("food-stats.json", stats);
		output.writeArray("food-items.json", items);

		List<Json.Fields> drinks = new ArrayList<>();
		for (Map.Entry<String, IFoodStat> entry : new TreeMap<>(CS.DrinksGT.REGISTER).entrySet()) {
			drinks.add(describe(Json.fields().with("fluid", entry.getKey()).with("tooltip", LH.get("gt.drink." + entry.getKey(), "")), entry.getValue()));
		}
		output.writeArray("drink-stats.json", drinks);

		Map<String, Json.Fields> doses = new TreeMap<>();
		for (Map.Entry<ItemStackContainer, int[]> entry : CS.FoodsGT.MAP.entrySet())
			add(doses, entry.getKey(), Json.fields().with("doses", asList(entry.getValue())));
		output.writeArray("food-doses.json", doses.values());

		Map<String, Json.Fields> ingredients = new TreeMap<>();
		for (Map.Entry<ItemStackContainer, Byte> entry : CS.Sandwiches.INGREDIENTS.entrySet())
			add(ingredients, entry.getKey(), Json.fields().with("kind", entry.getValue() & 255));
		List<Json.Fields> kinds = new ArrayList<>();
		for (int kind : new TreeSet<>(kindsOf(CS.Sandwiches.INGREDIENTS.values()))) {
			kinds.add(Json.fields().with("kind", kind).with("model", CS.Sandwiches.INGREDIENT_MODEL_IDS[kind] & 255)
				.with("thickness", CS.Sandwiches.INGREDIENT_MODEL_THICKNESS[kind]));
		}
		Map<String, List<Json.Fields>> sandwiches = new TreeMap<>();
		sandwiches.put("ingredients", new ArrayList<>(ingredients.values()));
		sandwiches.put("kinds", kinds);
		output.writeObjectOfArrays("sandwich-ingredients.json", sandwiches);
	}

	private static List<Integer> kindsOf(Iterable<Byte> ids) {
		List<Integer> kinds = new ArrayList<>();
		for (byte id : ids) kinds.add(id & (INGREDIENT_KINDS - 1));
		return kinds;
	}

	private static List<Integer> asList(int[] numbers) {
		List<Integer> list = new ArrayList<>();
		for (int number : numbers) list.add(number);
		return list;
	}

	private static void add(Map<String, Json.Fields> records, ItemStackContainer key, Json.Fields values) {
		ItemStack stack = key.toStack();
		if (stack == null || stack.func_77973_b() == null) return;
		int meta = ST.meta_(stack);
		Json.Fields record = Json.fields().with("item", ST.regName(stack)).with("meta", meta == WILDCARD ? "any" : (Object)meta);
		record.putAll(values);
		records.put(String.format("%s %05d", ST.regName(stack), meta), record);
	}

	private static Json.Fields item(MultiItemRandom group, int meta) {
		ItemStack stack = ST.make(group, 1, meta);
		List<String> behaviors = new ArrayList<>();
		Json.Fields turnsInto = null;
		List<IBehavior<MultiItem>> found = group.mItemBehaviors.get((short)meta);
		if (found != null) for (IBehavior<MultiItem> behavior : found) {
			behaviors.add(behavior.getClass().getSimpleName());
			if (behavior instanceof Behavior_Turn_Into) turnsInto = Stacks.describe(((Behavior_Turn_Into)behavior).mTurnInto.get(1));
		}
		String key = group.func_77667_c(stack);
		List<String> names = new ArrayList<>();
		for (int id : OreDictionary.getOreIDs(stack)) names.add(OreDictionary.getOreName(id));
		Collections.sort(names);
		Short fuel = group.mBurnValues.get((short)meta);
		return Json.fields()
			.with("item", ST.regName(stack)).with("meta", meta).withOptional("key", keyOf(stack))
			.with("name", LH.get(key)).with("tooltip", LH.get(key + ".tooltip", ""))
			.with("stackSize", group.getItemStackLimit(stack))
			.with("burnTime", fuel == null ? 0 : fuel)
			.with("hidden", !group.mVisibleItems.get(meta))
			.with("behaviors", behaviors).withOptional("turnsInto", turnsInto)
			.with("oreNames", names)
			.withOptional("contents", contents(stack))
			.withOptional("leaves", Stacks.describe(ST.container(stack, false)))
			.withOptional("rotsInto", group instanceof IItemRottable ? rotten(group, stack) : null);
	}

	/** What an item is made of, unless it is simply a material in some form. */
	private static List<Json.Fields> contents(ItemStack stack) {
		OreDictItemData data = OM.data(stack);
		if (data == null || data.validPrefix()) return null;
		List<Json.Fields> contents = new ArrayList<>();
		for (OreDictMaterialStack part : data.getAllMaterialStacks()) {
			// Groups such as "any wood" become the material that they solidify to.
			OreDictMaterial material = part.mMaterial.mID < 0 ? part.mMaterial.mTargetSolidifying.mMaterial : part.mMaterial;
			if (part.mAmount > 0) contents.add(Json.fields().with("material", material.mNameInternal).with("amount", part.mAmount));
		}
		return contents.isEmpty() ? null : contents;
	}

	/** What the original's code calls it. Unlike the names, no two are alike. */
	private static String keyOf(ItemStack stack) {
		for (IL item : IL.values()) if (item.exists() && ST.equal(item.get(1), stack)) return item.name();
		return null;
	}

	/** Only told if it is not the same item. */
	private static Json.Fields rotten(MultiItemRandom group, ItemStack stack) {
		ItemStack rotten = ((IItemRottable)group).getRotten(ST.copy(stack));
		return rotten == null || ST.equal(rotten, stack) ? null : Stacks.describe(OM.get(rotten));
	}

	private static Json.Fields describe(Json.Fields fields, IFoodStat stat) {
		// These two only pass on what another one says.
		while (stat instanceof FoodStatLink) stat = ((FoodStatLink)stat).mStats;
		if (!(stat instanceof FoodStat)) return fields.with("class", stat == null ? "none" : stat.getClass().getSimpleName());
		FoodStat food = (FoodStat)stat;
		if (food instanceof FoodStatDrink) fields.withOptional("drink", ((FoodStatDrink)food).mFluid);
		List<Json.Fields> effects = new ArrayList<>();
		int[] raw = (int[])read(food, "mPotionEffects");
		for (int i = 0; i + 3 < raw.length; i += 4) {
			String foreign = FOREIGN_EFFECTS.get(raw[i]);
			effects.add(Json.fields().with("effect", foreign != null ? foreign : Potion.field_76425_a[raw[i]].func_76393_a())
				.with("foreign", foreign != null).with("ticks", raw[i + 1]).with("amplifier", raw[i + 2]).with("percent", raw[i + 3]));
		}
		return fields.with("food", read(food, "mFoodLevel")).with("saturation", read(food, "mSaturation"))
			.with("hydration", read(food, "mHydration")).with("temperature", read(food, "mTemperature")).with("temperatureEffect", read(food, "mTemperatureEffect"))
			.with("alcohol", read(food, "mAlcohol")).with("caffeine", read(food, "mCaffeine")).with("dehydration", read(food, "mDehydration"))
			.with("sugar", read(food, "mSugar")).with("fat", read(food, "mFat")).with("radiation", read(food, "mRadiation"))
			.with("isDrink", read(food, "mAction") == EnumAction.drink)
			.withOptional("emptyContainer", Stacks.describe(OM.get(ST.copy((ItemStack)read(food, "mEmptyContainer")))))
			.with("autoDetectEmpty", food.mAutoDetectEmpty)
			.with("alwaysEdible", read(food, "mAlwaysEdible")).with("invisibleParticles", read(food, "mInvisibleParticles"))
			.with("rotten", read(food, "mIsRotten")).with("explosive", food.mExplosive).with("milk", food.mMilk).with("extinguish", food.mExtinguish)
			.with("rebreathe", food.mRebreathe).with("effects", effects);
	}

	private static Object read(FoodStat food, String field) {
		return PrivateFields.read(FoodStat.class, food, field);
	}
}
