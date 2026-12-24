package gregexport.data;

import gregapi.oredict.OreDictItemData;
import gregapi.util.OM;
import gregapi.util.ST;
import gregexport.Json;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** Describes item and fluid stacks. */
public final class Stacks {
	private Stacks() {}

	/** An item with its count. A count of 0 means "needed but not consumed". Empty slots give null. */
	public static Json.Fields describe(ItemStack stack) {
		Json.Fields fields = describeIngredient(stack);
		if (fields != null) fields.with("count", stack.field_77994_a);
		return fields;
	}

	/** An item without a count, for places where the original ignores it. */
	public static Json.Fields describeIngredient(ItemStack stack) {
		if (stack == null || stack.func_77973_b() == null) return null;
		Json.Fields fields = Json.fields()
			.with("item", ST.regName(stack))
			.with("meta", ST.meta_(stack))
			.withOptional("nbt", stack.field_77990_d == null ? null : NbtText.write(stack.field_77990_d));
		OreDictItemData data = OM.data(stack);
		if (data != null && data.mPrefix != null && data.mMaterial != null)
			fields.with("prefix", data.mPrefix.mNameInternal).with("material", MaterialReferences.nameOf(data.mMaterial.mMaterial));
		return fields;
	}

	public static List<Json.Fields> describeAll(ItemStack[] stacks) {
		List<Json.Fields> all = new ArrayList<>();
		for (ItemStack stack : stacks) all.add(describe(stack));
		return all;
	}

	public static Json.Fields describe(FluidStack stack) {
		if (stack == null || stack.getFluid() == null) return null;
		return Json.fields()
			.with("fluid", stack.getFluid().getName())
			.with("amount", stack.amount)
			.withOptional("nbt", stack.tag == null ? null : NbtText.write(stack.tag));
	}

	public static List<Json.Fields> describeAll(FluidStack[] stacks) {
		List<Json.Fields> all = new ArrayList<>();
		for (FluidStack stack : stacks) all.add(describe(stack));
		return all;
	}
}
