package gregexport.drinks;

import gregapi.code.ItemStackContainer;
import gregapi.data.CS.DrinksGT;
import gregapi.data.CS.ItemsGT;
import gregapi.data.FL;
import gregapi.item.multiitem.MultiItemRandom;
import gregapi.item.multiitem.food.FoodStat;
import gregapi.item.multiitem.food.IFoodStat;
import gregapi.lang.LanguageHandler;
import gregapi.util.ST;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import gregexport.data.Stacks;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraftforge.common.ChestGenHooks;
import net.minecraftforge.fluids.FluidContainerRegistry.FluidContainerData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes drink-stats.json: what drinking each fluid does, the bottles and wooden buckets with what fits into them, and
 * what a clouded bottle may turn out to be.
 */
public final class DrinkExporter {
	private static final String BOTTLES = "gt.multiitem.bottles";
	private static final String SMALL_THINGS = "gt.multiitem.randomtools";
	private static final int FIRST_BUCKET = 2000, AFTER_LAST_BUCKET = 3000;

	private DrinkExporter() {}

	public static void export(OutputFolder output) throws Exception {
		Map<String, List<Json.Fields>> parts = new LinkedHashMap<>();
		parts.put("drinks", drinks());
		parts.put("bottles", containers(BOTTLES, 0, Short.MAX_VALUE));
		parts.put("buckets", containers(SMALL_THINGS, FIRST_BUCKET, AFTER_LAST_BUCKET));
		parts.put("loot", loot());
		output.writeObjectOfArrays("drink-stats.json", parts);
	}

	private static List<Json.Fields> drinks() {
		List<Json.Fields> records = new ArrayList<>();
		for (Map.Entry<String, IFoodStat> drink : new TreeMap<>(DrinksGT.REGISTER).entrySet()) {
			if (!(drink.getValue() instanceof FoodStat)) throw new IllegalStateException("Not a food stat: " + drink);
			records.add(describe(drink.getKey(), (FoodStat)drink.getValue()));
		}
		return records;
	}

	private static Json.Fields describe(String fluid, FoodStat stat) {
		List<Json.Fields> effects = new ArrayList<>();
		int[] numbers = (int[])read(stat, "mPotionEffects");
		for (int i = 0; i + 3 < numbers.length; i += 4) {
			// Without a duration nothing happens at all. The ids below 0 belong to other mods.
			if (numbers[i] <= 0 || numbers[i + 1] <= 0) continue;
			effects.add(Json.fields().with("potion", Potion.field_76425_a[numbers[i]].func_76393_a())
				.with("ticks", numbers[i + 1]).with("level", numbers[i + 2]).with("percent", numbers[i + 3]));
		}
		return Json.fields().with("fluid", fluid).with("tooltip", gregapi.data.LH.get("gt.drink." + fluid, ""))
			.with("food", read(stat, "mFoodLevel")).with("saturation", read(stat, "mSaturation"))
			.with("hydration", read(stat, "mHydration")).with("temperature", read(stat, "mTemperature"))
			.with("alcohol", read(stat, "mAlcohol")).with("caffeine", read(stat, "mCaffeine"))
			.with("dehydration", read(stat, "mDehydration")).with("sugar", read(stat, "mSugar"))
			.with("fat", read(stat, "mFat")).with("radiation", read(stat, "mRadiation"))
			.with("drink", read(stat, "mAction") == EnumAction.drink).with("alwaysEdible", read(stat, "mAlwaysEdible"))
			.with("hidesParticles", read(stat, "mInvisibleParticles")).with("rotten", read(stat, "mIsRotten"))
			.with("explosive", stat.mExplosive).with("milk", stat.mMilk).with("extinguishes", stat.mExtinguish)
			.with("air", stat.mRebreathe).with("effects", effects);
	}

	private static Object read(FoodStat stat, String field) {
		return PrivateFields.read(FoodStat.class, stat, field);
	}

	/** Every variant of an item with a name, whether it holds something or not. */
	private static List<Json.Fields> containers(String name, int first, int end) {
		MultiItemRandom item = (MultiItemRandom)cpw.mods.fml.common.registry.GameRegistry.findItem("gregtech", name);
		Map<Integer, Map<String, Integer>> contents = new TreeMap<>();
		for (Map<String, FluidContainerData> byFluid : FL.EMPTY_TO_FLUID_TO_DATA.values()) for (FluidContainerData data : byFluid.values()) {
			if (data.filledContainer.func_77973_b() != item) continue;
			int meta = ST.meta_(data.filledContainer);
			if (!contents.containsKey(meta)) contents.put(meta, new TreeMap<String, Integer>());
			contents.get(meta).put(data.fluid.getFluid().getName(), data.fluid.amount);
		}
		List<Json.Fields> records = new ArrayList<>();
		for (int meta = first; meta < end; meta++) {
			if (!item.mEnabledItems.get(meta)) continue;
			ItemStack stack = ST.make(item, 1, meta);
			FluidContainerData drained = FL.FULL_TO_DATA.get(new ItemStackContainer(stack));
			records.add(Json.fields().with("id", meta)
				.with("displayName", LanguageHandler.translate(item.func_77667_c(stack) + ".name"))
				.with("tooltip", LanguageHandler.translate(item.func_77667_c(stack) + ".tooltip", ""))
				.with("stackSize", item.getItemStackLimit(stack))
				.with("hidden", !item.mVisibleItems.get(meta))
				.with("drinkable", item.mFoodStats.containsKey((short)meta))
				.withOptional("contents", drained == null ? null : Stacks.describe(drained.fluid))
				.with("filledFrom", contents.containsKey(meta) ? contents.get(meta) : new TreeMap<String, Integer>())
				.withOptional("container", Stacks.describe(ST.container(stack, false)))
				.withOptional("rotten", rotten(item, stack)));
		}
		return records;
	}

	private static Integer rotten(MultiItemRandom item, ItemStack stack) {
		ItemStack result = ((gregapi.item.IItemRottable)item).getRotten(stack);
		return result == null || result.func_77973_b() != item || ST.meta_(result) == ST.meta_(stack) ? null : (int)ST.meta_(result);
	}

	private static List<Json.Fields> loot() {
		List<Json.Fields> records = new ArrayList<>();
		for (WeightedRandomChestContent entry : ChestGenHooks.getInfo("gt.bottles").getItems(new java.util.Random(0)))
			records.add(Json.fields().with("weight", PrivateFields.read(WeightedRandomChestContent.class.getSuperclass(), entry, "field_76292_a"))
				.with("item", Stacks.describe((ItemStack)PrivateFields.read(WeightedRandomChestContent.class, entry, "field_76297_b"))));
		return records;
	}
}
