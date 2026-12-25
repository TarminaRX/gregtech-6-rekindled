package gregexport.tooltips;

import gregapi.oredict.OreDictItemData;
import gregapi.util.OM;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Writes material-aliases.json: the other names that items of a material have in the ore dictionary, such as
 * "ingotAluminum" for aluminium or "ingotAnyCopper" for copper. "prefixes" is left out where an alias covers every
 * prefix that the material has a name in.
 */
public final class MaterialAliasExporter {
	private MaterialAliasExporter() {}

	public static void export(OutputFolder output) throws IOException {
		Map<String, Set<String>> own = new TreeMap<>();
		Map<String, Map<String, Set<String>>> aliases = new TreeMap<>();
		for (String name : new TreeSet<>(Arrays.asList(OreDictionary.getOreNames()))) {
			for (ItemStack stack : OreDictionary.getOres(name)) {
				OreDictItemData data = OM.anydata_(stack);
				if (data == null || !data.validData()) continue;
				String prefix = data.mPrefix.mNameInternal, material = data.mMaterial.mMaterial.mNameInternal;
				if (!name.startsWith(prefix)) continue;
				String alias = name.substring(prefix.length());
				if (alias.equals(material)) own.computeIfAbsent(material, key -> new TreeSet<>()).add(prefix);
				else aliases.computeIfAbsent(alias, key -> new TreeMap<>()).computeIfAbsent(material, key -> new TreeSet<>()).add(prefix);
			}
		}
		List<Json.Fields> records = new ArrayList<>();
		for (Map.Entry<String, Map<String, Set<String>>> alias : aliases.entrySet()) {
			for (Map.Entry<String, Set<String>> material : alias.getValue().entrySet()) {
				boolean everywhere = material.getValue().equals(own.get(material.getKey()));
				records.add(Json.fields().with("alias", alias.getKey()).with("material", material.getKey())
					.withOptional("prefixes", everywhere ? null : new ArrayList<>(material.getValue())));
			}
		}
		output.writeArray("material-aliases.json", records);
	}
}
