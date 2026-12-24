package gregexport.worldgen;

import gregapi.data.CS;
import gregapi.oredict.OreDictMaterial;
import gregapi.util.ST;
import gregapi.worldgen.StoneLayer;
import gregapi.worldgen.StoneLayerOres;
import gregapi.worldgen.WorldgenObject;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.MaterialReferences;
import net.minecraft.block.Block;
import net.minecraftforge.fluids.FluidStack;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Writes worldgen.json: every registered world generator with its numbers, and the stone layers.
 *
 * <p>It has to run after materials.json is written, and fails if it needs a material that is not in there.
 */
public final class WorldgenExporter {
	private WorldgenExporter() {}

	public static void export(OutputFolder output) throws IOException {
		Map<String, Collection<?>> sections = new LinkedHashMap<>();
		sections.put("settings", settings());
		sections.put("layers", layers());
		sections.put("borders", borders());
		sections.put("randomSmallGems", materialNames(StoneLayer.RANDOM_SMALL_GEM_ORES));
		sections.put("generators", generators());
		output.writeObjectOfArrays("worldgen.json", sections);
	}

	private static List<Json.Fields> settings() {
		return Arrays.asList(
			Json.fields().with("name", "stoneLayers").with("value", CS.GENERATE_STONE),
			Json.fields().with("name", "centerStreets").with("value", CS.GENERATE_STREETS),
			Json.fields().with("name", "centerBiomes").with("value", CS.GENERATE_BIOMES),
			Json.fields().with("name", "disableVanillaOres").with("value", gregtech.GT6_Main.gt_proxy.mDisableVanillaOres),
			Json.fields().with("name", "disableVanillaLakes").with("value", gregtech.GT6_Main.gt_proxy.mDisableVanillaLakes));
	}

	/** The order matters, because the noise picks a layer by its position. The replacement for layers that must not be deep comes last. */
	private static List<Json.Fields> layers() {
		List<Json.Fields> records = new ArrayList<>();
		for (StoneLayer layer : StoneLayer.LAYERS) records.add(describe(layer).with("deepReplacement", false));
		records.add(describe(StoneLayer.DEEPSLATE).with("deepReplacement", true));
		return records;
	}

	private static Json.Fields describe(StoneLayer layer) {
		return Json.fields()
			.with("material", nameOf(layer.mMaterial))
			.with("stone", ST.regName(layer.mStone)).with("stoneMeta", layer.mMetaStone)
			.with("cobble", ST.regName(layer.mCobble)).with("cobbleMeta", layer.mMetaCobble)
			.with("mossy", ST.regName(layer.mMossy)).with("mossyMeta", layer.mMetaMossy)
			.withOptional("ore", layer.mOre == null ? null : ST.regName((Block)layer.mOre))
			.withOptional("smallOre", layer.mOreSmall == null ? null : ST.regName((Block)layer.mOreSmall))
			.with("notDeep", layer.mNoDeep)
			.with("ores", describe(layer.mOres));
	}

	private static List<Json.Fields> describe(Collection<StoneLayerOres> ores) {
		List<Json.Fields> records = new ArrayList<>();
		for (StoneLayerOres ore : ores) records.add(Json.fields()
			.with("material", nameOf(ore.mMaterial))
			.with("chance", ore.mChance)
			.with("minY", ore.mMinY)
			.with("maxY", ore.mMaxY)
			.with("indicators", ore.mGenerateIndicators)
			.withOptional("block", ore.mBlock == null ? null : ST.regName(ore.mBlock))
			.withOptional("blockMeta", ore.mBlock == null ? null : ore.mMeta)
			.withOptional("biomes", ore.mTargetBiomes.isEmpty() ? null : biomeNames(ore.mTargetBiomes)));
		return records;
	}

	/** Ores where one layer touches another. */
	private static List<Json.Fields> borders() {
		Map<String, Json.Fields> records = new TreeMap<>();
		for (Map.Entry<OreDictMaterial, Map<OreDictMaterial, List<StoneLayerOres>>> top : StoneLayer.MAP.entrySet())
			for (Map.Entry<OreDictMaterial, List<StoneLayerOres>> bottom : top.getValue().entrySet()) {
				String above = nameOf(top.getKey()), below = nameOf(bottom.getKey());
				records.put(above + "/" + below, Json.fields().with("top", above).with("bottom", below).with("ores", describe(bottom.getValue())));
			}
		return new ArrayList<>(records.values());
	}

	private static List<Json.Fields> generators() throws IOException {
		Map<String, List<WorldgenObject>> lists = generatorLists();
		List<Json.Fields> records = new ArrayList<>();
		for (WorldgenObject generator : inOrderOfRegistration(lists.values())) {
			List<String> names = new ArrayList<>();
			for (Map.Entry<String, List<WorldgenObject>> list : lists.entrySet()) if (list.getValue().contains(generator)) names.add(list.getKey());
			Json.Fields record = Json.fields()
				.with("name", generator.mName)
				.with("class", generator.getClass().getName())
				.with("enabled", generator.mEnabled && !generator.mInvalid)
				.with("lists", names);
			addNumbers(record, generator.getClass(), generator);
			records.add(record);
		}
		return records;
	}

	/** The lists are what assigns generators to dimensions, such as GEN_NETHER for most and ORE_END for large veins. */
	@SuppressWarnings("unchecked")
	private static Map<String, List<WorldgenObject>> generatorLists() {
		Map<String, List<WorldgenObject>> lists = new TreeMap<>();
		for (Field field : CS.class.getDeclaredFields()) try {
			if (field.getType() == List.class && field.getName().matches("(GEN|ORE)_.*")) lists.put(field.getName(), (List<WorldgenObject>)field.get(null));
		} catch (IllegalAccessException error) {
			throw new IllegalStateException(error);
		}
		if (lists.isEmpty()) throw new IllegalStateException("Found no lists of world generators.");
		return lists;
	}

	/** Merges the lists. Generators run in this order, so each list has to stay a part of the result in its own order. */
	private static List<WorldgenObject> inOrderOfRegistration(Collection<List<WorldgenObject>> lists) {
		List<Deque<WorldgenObject>> remaining = new ArrayList<>();
		for (List<WorldgenObject> list : lists) if (!list.isEmpty()) remaining.add(new ArrayDeque<>(list));
		List<WorldgenObject> merged = new ArrayList<>();
		while (!remaining.isEmpty()) {
			WorldgenObject next = firstEverywhere(remaining);
			for (Deque<WorldgenObject> list : remaining) if (list.peek() == next) list.remove();
			for (int i = remaining.size(); i-- > 0; ) if (remaining.get(i).isEmpty()) remaining.remove(i);
			merged.add(next);
		}
		return merged;
	}

	private static WorldgenObject firstEverywhere(List<Deque<WorldgenObject>> lists) {
		for (Deque<WorldgenObject> list : lists) {
			boolean first = true;
			for (Deque<WorldgenObject> other : lists) if (other.peek() != list.peek() && other.contains(list.peek())) first = false;
			if (first) return list.peek();
		}
		throw new IllegalStateException("The lists of world generators contradict each other.");
	}

	/** All fields of a generator that configure it, those of its base classes first. "mMinY" becomes "minY". */
	private static void addNumbers(Json.Fields record, Class<?> type, WorldgenObject generator) {
		if (type == WorldgenObject.class) return;
		addNumbers(record, type.getSuperclass(), generator);
		for (Field field : type.getDeclaredFields()) {
			if (!Modifier.isFinal(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) continue;
			String name = field.getName().substring(1, 2).toLowerCase() + field.getName().substring(2);
			try {
				field.setAccessible(true);
				Object value = field.get(generator);
				// Generators for other mods are disabled, and may name materials that nothing else uses.
				boolean unchecked = value instanceof OreDictMaterial && !generator.mEnabled;
				record.withOptional(name, unchecked ? ((OreDictMaterial)value).mNameInternal : describe(value));
			} catch (IllegalAccessException error) {
				throw new IllegalStateException(error);
			}
		}
	}

	private static Object describe(Object value) {
		if (value == null || value instanceof Number || value instanceof Boolean) return value;
		if (value instanceof OreDictMaterial) return nameOf((OreDictMaterial)value);
		if (value instanceof Block) return value == CS.NB ? null : ST.regName((Block)value);
		if (value instanceof FluidStack) return ((FluidStack)value).amount + " " + ((FluidStack)value).getFluid().getName();
		if (value instanceof Collection) return biomeNames((Collection<?>)value);
		throw new IllegalStateException("Cannot describe " + value.getClass());
	}

	/** Leaves out the "M" variants, which the original adds for every biome. Its sets also ignore upper case. */
	private static Collection<String> biomeNames(Collection<?> biomes) {
		TreeSet<String> names = new TreeSet<>();
		for (Object biome : biomes) names.add(((String)biome).toLowerCase());
		for (String name : new ArrayList<>(names)) names.remove(name + " m");
		return names;
	}

	private static List<String> materialNames(Collection<OreDictMaterial> materials) {
		List<String> names = new ArrayList<>();
		for (OreDictMaterial material : materials) names.add(nameOf(material));
		return names;
	}

	private static String nameOf(OreDictMaterial material) {
		if (!MaterialReferences.all().contains(material)) throw new IllegalStateException("materials.json lacks " + material.mNameInternal);
		return material.mNameInternal;
	}
}
