package gregexport.recipes;

import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictPrefix;
import gregapi.recipes.IRecipeMapHandler;
import gregexport.Json;
import gregexport.data.MaterialReferences;
import gregexport.data.Stacks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Describes the handlers that create recipes on demand, by listing their settings under the original field names. */
final class HandlerDescriber {
	private HandlerDescriber() {}

	static Json.Fields describe(IRecipeMapHandler handler) {
		TreeMap<String, Object> settings = new TreeMap<>();
		for (Class<?> owner = handler.getClass(); owner != Object.class; owner = owner.getSuperclass())
			for (Field field : owner.getDeclaredFields())
				if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) settings.put(field.getName(), describe(read(field, handler)));
		return Json.fields().with("class", handler.getClass().getName()).with("settings", settings);
	}

	private static Object read(Field field, Object instance) {
		try {
			field.setAccessible(true);
			return field.get(instance);
		} catch (IllegalAccessException error) {
			throw new IllegalStateException(error);
		}
	}

	private static Object describe(Object value) {
		if (value == null || value instanceof Number || value instanceof Boolean || value instanceof String) return value;
		if (value instanceof ItemStack) return Stacks.describe((ItemStack)value);
		if (value instanceof FluidStack) return Stacks.describe((FluidStack)value);
		if (value instanceof OreDictPrefix) return ((OreDictPrefix)value).mNameInternal;
		if (value instanceof OreDictMaterial) return MaterialReferences.nameOf((OreDictMaterial)value);
		if (value.getClass().isArray()) {
			List<Object> elements = new ArrayList<>();
			for (int i = 0; i < Array.getLength(value); i++) elements.add(describe(Array.get(value, i)));
			return elements;
		}
		return value.getClass().getName(); // Mostly material conditions, which only exist as code.
	}
}
