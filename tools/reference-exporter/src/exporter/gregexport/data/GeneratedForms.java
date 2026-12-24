package gregexport.data;

import cpw.mods.fml.common.registry.GameData;
import gregapi.block.prefixblock.PrefixBlock;
import gregapi.item.prefixitem.PrefixItem;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictPrefix;

import java.util.Collection;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/** Finds the registered items and blocks that belong to a prefix, and the materials they really exist for. */
final class GeneratedForms {
	private GeneratedForms() {}

	/** Registry name to item. */
	static SortedMap<String, PrefixItem> itemsOf(OreDictPrefix prefix) {
		SortedMap<String, PrefixItem> items = new TreeMap<>();
		for (Object item : GameData.getItemRegistry())
			if (item instanceof PrefixItem && ((PrefixItem)item).mPrefix == prefix)
				items.put(GameData.getItemRegistry().func_148750_c(item), (PrefixItem)item);
		return items;
	}

	/** Registry name to block. Ore prefixes have one block per kind of stone. */
	static SortedMap<String, PrefixBlock> blocksOf(OreDictPrefix prefix) {
		SortedMap<String, PrefixBlock> blocks = new TreeMap<>();
		for (Object block : GameData.getBlockRegistry())
			if (block instanceof PrefixBlock && ((PrefixBlock)block).mPrefix == prefix)
				blocks.put(GameData.getBlockRegistry().func_148750_c(block), (PrefixBlock)block);
		return blocks;
	}

	static Collection<OreDictMaterial> itemMaterials(OreDictPrefix prefix) {
		Map<Integer, OreDictMaterial> materials = new TreeMap<>();
		for (PrefixItem item : itemsOf(prefix).values()) addGenerated(prefix, item.mMaterialList, materials);
		return materials.values();
	}

	static Collection<OreDictMaterial> blockMaterials(OreDictPrefix prefix) {
		Map<Integer, OreDictMaterial> materials = new TreeMap<>();
		for (PrefixBlock block : blocksOf(prefix).values()) addGenerated(prefix, block.mMaterialList, materials);
		return materials.values();
	}

	/** The position in the list is the item's metadata, which is what the original mod loops over too. */
	private static void addGenerated(OreDictPrefix prefix, OreDictMaterial[] candidates, Map<Integer, OreDictMaterial> materials) {
		for (int metadata = 0; metadata < candidates.length; metadata++)
			if (prefix.isGeneratingItem(candidates[metadata])) materials.put(metadata, candidates[metadata]);
	}
}
