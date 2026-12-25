package gregexport.tooltips;

import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.oredict.OreDictPrefix;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.MaterialReferences;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes material-origins.json: what tooltips say about materials and forms beyond materials.json and prefixes.json.
 * Which mod a material first came from, what an ore of it is a source of, how hot or cold a form is to hold, and which
 * material a fluid stands for.
 */
public final class MaterialOriginExporter {
	private MaterialOriginExporter() {}

	public static void export(OutputFolder output) throws IOException {
		Map<String, OreDictMaterial> materials = new TreeMap<>();
		for (OreDictMaterial material : MaterialReferences.all()) materials.put(material.mNameInternal, material);
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictMaterial material : materials.values()) {
			List<String> sourceOf = new ArrayList<>();
			for (OreDictMaterial source : material.mSourceOf) sourceOf.add(source.mNameInternal);
			records.add(Json.fields().with("material", material.mNameInternal)
				.withOptional("modId", material.mOriginalMod == null ? null : material.mOriginalMod.mID)
				.withOptional("modName", material.mOriginalMod == null ? null : material.mOriginalMod.mName)
				.withOptional("sourceOf", sourceOf.isEmpty() ? null : sourceOf));
		}
		for (OreDictPrefix prefix : OreDictPrefix.VALUES) if (prefix.mHeatDamage != 0)
			records.add(Json.fields().with("prefix", prefix.mNameInternal).with("heatDamage", prefix.mHeatDamage));
		// What fluid displays say a fluid is worth: the material, and how many litres make one unit of it.
		for (Map.Entry<String, OreDictMaterialStack> fluid : new TreeMap<>(OreDictMaterial.FLUID_MAP).entrySet())
			records.add(Json.fields().with("fluid", fluid.getKey()).with("material", fluid.getValue().mMaterial.mNameInternal).with("amount", fluid.getValue().mAmount));
		output.writeArray("material-origins.json", records);
	}
}
