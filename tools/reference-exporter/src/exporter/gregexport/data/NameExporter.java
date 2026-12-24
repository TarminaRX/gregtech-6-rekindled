package gregexport.data;

import gregapi.lang.LanguageHandler;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictPrefix;
import gregexport.OutputFolder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Writes names.json: the English name of every generated prefix and material pair. */
public final class NameExporter {
	private NameExporter() {}

	public static void export(OutputFolder output) throws IOException {
		Map<String, Map<String, String>> namesByPrefix = new LinkedHashMap<>();
		for (OreDictPrefix prefix : OreDictPrefix.VALUES) {
			if (GeneratedForms.itemsOf(prefix).isEmpty() && GeneratedForms.blocksOf(prefix).isEmpty()) continue;
			List<OreDictMaterial> materials = new ArrayList<>(GeneratedForms.itemMaterials(prefix));
			for (OreDictMaterial material : GeneratedForms.blockMaterials(prefix)) if (!materials.contains(material)) materials.add(material);
			Map<String, String> names = new LinkedHashMap<>();
			for (OreDictMaterial material : materials) names.put(MaterialReferences.nameOf(material), LanguageHandler.getLocalName(prefix, material));
			namesByPrefix.put(prefix.mNameInternal, names);
		}
		output.writeNestedObject("names.json", namesByPrefix);
	}
}
