package gregexport.crucible;

import gregapi.code.ItemStackContainer;
import gregapi.data.CS;
import gregapi.oredict.OreDictItemData;
import gregapi.oredict.OreDictManager;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.oredict.OreDictPrefix;
import gregapi.util.ST;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import gregexport.data.MaterialReferences;
import gregtech.tileentity.tools.MultiTileEntityMold;
import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes what crucibles and molds need beyond the other files: alloys.json, molds.json and item-contents.json.
 *
 * <p>The mixtures themselves are the {@code alloyRecipes} in materials.json.
 */
public final class CrucibleExporter {
	/** Stands for any damage value. */
	private static final int WILDCARD = 32767;
	/** The original's other items have contents as well, but thousands of them are only decoration. */
	private static final List<String> ITEMS = Arrays.asList(
		"gregtech:gt.multitileentity", "gregtech:gt.multiitem.randomtools", "gregtech:gt.multiitem.technological");

	private CrucibleExporter() {}

	public static void export(OutputFolder output) throws IOException {
		output.writeArray("alloys.json", alloys());
		output.writeArray("molds.json", molds());
		output.writeArray("item-contents.json", itemContents());
	}

	/**
	 * The alloys that a crucible looks for when it holds a material. The order is the one it tries them in, which decides
	 * between two that would give the same amount. Some mixtures of materials.json are in no list and never happen.
	 */
	private static List<Json.Fields> alloys() {
		Map<String, OreDictMaterial> materials = new TreeMap<>();
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_MAP.values())
			if (!material.mAlloyComponentReferences.isEmpty()) materials.put(material.mNameInternal, material);
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictMaterial material : materials.values()) {
			List<String> alloys = new ArrayList<>();
			for (OreDictMaterial alloy : material.mAlloyComponentReferences) alloys.add(nameOf(alloy));
			records.add(Json.fields().with("material", nameOf(material)).with("alloys", alloys));
		}
		return records;
	}

	/** The form that each shape makes. The 25 bits of a shape are the carved squares. */
	private static List<Json.Fields> molds() {
		Map<String, List<Integer>> shapesByForm = new TreeMap<>();
		for (Map.Entry<Integer, OreDictPrefix> mold : new TreeMap<>(MultiTileEntityMold.MOLD_RECIPES).entrySet()) {
			List<Integer> shapes = shapesByForm.get(mold.getValue().mNameInternal);
			if (shapes == null) shapesByForm.put(mold.getValue().mNameInternal, shapes = new ArrayList<>());
			shapes.add(mold.getKey());
		}
		List<Json.Fields> records = new ArrayList<>();
		for (Map.Entry<String, List<Integer>> form : shapesByForm.entrySet())
			records.add(Json.fields().with("form", form.getKey()).with("shapes", form.getValue()));
		return records;
	}

	/** What items are made of that are not simply a material in some form. Items without a record contain nothing known. */
	@SuppressWarnings("unchecked")
	private static List<Json.Fields> itemContents() {
		Map<ItemStackContainer, OreDictItemData> known = (Map<ItemStackContainer, OreDictItemData>)
			PrivateFields.read(OreDictManager.class, OreDictManager.INSTANCE, "sItemStack2DataMap");
		Map<String, Json.Fields> records = new TreeMap<>();
		for (Map.Entry<ItemStackContainer, OreDictItemData> entry : known.entrySet()) {
			OreDictItemData data = entry.getValue();
			ItemStack stack = entry.getKey().toStack();
			if (stack == null || data == null || data.validPrefix()) continue;
			String item = ST.regName(stack);
			if (item == null || !(item.startsWith("minecraft:") || ITEMS.contains(item))) continue;

			List<Json.Fields> contents = new ArrayList<>();
			for (OreDictMaterialStack part : data.getAllMaterialStacks())
				if (part.mAmount > 0) contents.add(Json.fields().with("material", nameOf(part.mMaterial)).with("amount", part.mAmount));
			if (contents.isEmpty()) continue;
			int meta = ST.meta_(stack);
			records.put(String.format("%s %05d", item, meta), Json.fields()
				.with("item", item)
				.with("meta", meta == WILDCARD ? "any" : (Object)meta)
				.with("scalesWithDamage", data.mUseVanillaDamage)
				.with("contents", contents));
		}
		return new ArrayList<>(records.values());
	}

	/**
	 * Some groups, such as "any copper", are not in materials.json. They are written as the material they become when they
	 * melt or cool down. Until then nobody can tell them apart, which this makes sure of.
	 */
	private static String nameOf(OreDictMaterial material) {
		if (material.mID >= 0 || MaterialReferences.all().contains(material)) return material.mNameInternal;
		OreDictMaterial real = material.mTargetSolidifying.mMaterial;
		if (real.mID < 0 || material.mTargetSolidifying.mAmount != CS.U || real.mMeltingPoint != material.mMeltingPoint
			|| real.mBoilingPoint != material.mBoilingPoint || real.mGramPerCubicCentimeter != material.mGramPerCubicCentimeter)
			throw new IllegalStateException(material.mNameInternal + " does not behave like " + real.mNameInternal);
		return real.mNameInternal;
	}
}
