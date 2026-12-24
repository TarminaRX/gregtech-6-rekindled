package gregexport.data;

import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.oredict.OreDictPrefix;
import gregexport.Json;
import gregexport.OutputFolder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Writes prefixes.json, in the order the original mod created the prefixes. */
public final class PrefixExporter {
	private PrefixExporter() {}

	public static void export(OutputFolder output) throws IOException {
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictPrefix prefix : OreDictPrefix.VALUES) records.add(describe(prefix));
		output.writeArray("prefixes.json", records);
	}

	private static Json.Fields describe(OreDictPrefix prefix) {
		Set<String> itemIds = GeneratedForms.itemsOf(prefix).keySet();
		Set<String> blockIds = GeneratedForms.blocksOf(prefix).keySet();
		if (itemIds.size() > 1) throw new IllegalStateException(prefix + " has several items: " + itemIds);
		boolean hasItem = !itemIds.isEmpty(), hasBlock = !blockIds.isEmpty();
		List<Json.Fields> byproducts = new ArrayList<>();
		for (OreDictMaterialStack byproduct : prefix.mByProducts) byproducts.add(MaterialExporter.amountOf(byproduct));
		return Json.fields()
			.with("name", prefix.mNameInternal)
			.with("displayName", prefix.mNameLocal)
			.with("category", prefix.mNameCategory)
			.with("materialPre", prefix.mMaterialPre)
			.with("materialPost", prefix.mMaterialPost)
			.with("amount", prefix.mAmount)
			.with("weight", prefix.mWeight)
			.with("stackSize", prefix.mDefaultStackSize)
			.with("minimumStackSize", prefix.mMinimumStackSize)
			.with("state", prefix.mState)
			.with("textureSet", prefix.mNameTextureSet)
			.withOptional("registersAs", prefix.mTargetRegistration == prefix ? null : prefix.mTargetRegistration.mNameInternal)
			.with("tags", Tags.namesOf(prefix))
			.with("byproducts", byproducts)
			.with("familiar", familiarNames(prefix))
			.with("hasItem", hasItem)
			.with("hasBlock", hasBlock)
			.withOptional("itemId", hasItem ? itemIds.iterator().next() : null)
			.withOptional("blockIds", hasBlock ? blockIds : null)
			.withOptional("itemMaterials", hasItem ? names(GeneratedForms.itemMaterials(prefix)) : null)
			.withOptional("blockMaterials", hasBlock ? names(GeneratedForms.blockMaterials(prefix)) : null);
	}

	private static Set<String> familiarNames(OreDictPrefix prefix) {
		Set<String> names = new TreeSet<>();
		for (OreDictPrefix familiar : prefix.mFamiliarPrefixes) if (familiar != prefix) names.add(familiar.mNameInternal);
		return names;
	}

	private static List<String> names(Collection<OreDictMaterial> materials) {
		List<String> names = new ArrayList<>();
		for (OreDictMaterial material : materials) names.add(MaterialReferences.nameOf(material));
		return names;
	}
}
