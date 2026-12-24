package gregexport.data;

import gregapi.data.CS;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.oredict.configurations.IOreDictConfigurationComponent;
import gregapi.render.IIconContainer;
import gregapi.render.TextureSet;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Writes materials.json: every numbered material, plus the unnumbered ones that any output file refers to. */
public final class MaterialExporter {
	private MaterialExporter() {}

	/** Has to run after all other exporters, because it includes the materials they referred to. */
	public static void export(OutputFolder output) throws IOException {
		Collection<OreDictMaterial> materials = numberedMaterialsAndReferences();
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictMaterial material : materials) records.add(describe(material));
		output.writeArray("materials.json", records);
		checkReferences(materials);
	}

	/** Compares objects rather than names, so two different materials sharing a name are caught as well. */
	private static void checkReferences(Collection<OreDictMaterial> exported) {
		Set<String> missing = new TreeSet<>();
		for (OreDictMaterial material : MaterialReferences.all()) if (!exported.contains(material)) missing.add(material.mNameInternal);
		if (!missing.isEmpty()) throw new IllegalStateException("materials.json lacks materials that other records refer to: " + missing);
	}

	private static Collection<OreDictMaterial> numberedMaterialsAndReferences() {
		TreeMap<String, OreDictMaterial> found = new TreeMap<>();
		Deque<OreDictMaterial> unvisited = new ArrayDeque<>(MaterialReferences.all());
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_MAP.values()) if (material.mID >= 0) unvisited.add(material);
		while (!unvisited.isEmpty()) {
			OreDictMaterial material = unvisited.remove();
			if (found.put(sortKey(material), material) == null) unvisited.addAll(referencesOf(material));
		}
		return found.values();
	}

	/** Orders by id, then name. The offset puts id -1 first. */
	private static String sortKey(OreDictMaterial material) {
		return String.format("%05d %s", material.mID + 1, material.mNameInternal);
	}

	private static List<OreDictMaterial> referencesOf(OreDictMaterial material) {
		List<OreDictMaterial> references = new ArrayList<>(material.mByProducts);
		references.add(OreDictMaterial.get(material));
		references.add(material.mHandleMaterial);
		if (material.mComponents != null)
			for (OreDictMaterialStack part : material.mComponents.getUndividedComponents()) references.add(part.mMaterial);
		for (IOreDictConfigurationComponent recipe : material.mAlloyCreationRecipes)
			for (OreDictMaterialStack part : recipe.getUndividedComponents()) references.add(part.mMaterial);
		for (OreDictMaterialStack target : targetStacks(material)) references.add(target.mMaterial);
		return references;
	}

	private static final String[] TARGET_NAMES = {
		"crushing", "pulver", "smelting", "solidifying", "smashing", "cutting",
		"working", "forging", "burning", "bending", "compressing", "generifying"
	};

	private static OreDictMaterialStack[] targetStacks(OreDictMaterial material) {
		return new OreDictMaterialStack[] {
			material.mTargetCrushing, material.mTargetPulver, material.mTargetSmelting, material.mTargetSolidifying, material.mTargetSmashing, material.mTargetCutting,
			material.mTargetWorking, material.mTargetForging, material.mTargetBurning, material.mTargetBending, material.mTargetCompressing, material.mTargetGenerifying
		};
	}

	private static Json.Fields describe(OreDictMaterial material) {
		OreDictMaterial registration = OreDictMaterial.get(material);
		return Json.fields()
			.with("id", material.mID)
			.with("name", material.mNameInternal)
			.with("displayName", material.mNameLocal)
			.withOptional("registersAs", registration == material ? null : MaterialReferences.nameOf(registration))
			.with("hidden", material.mHidden)
			.with("itemTextureSet", textureSetName(material.mTextureSetsItems, TextureSet.INSTANCES_ITEM))
			.with("blockTextureSet", textureSetName(material.mTextureSetsBlock, TextureSet.INSTANCES_BLOCK))
			.with("colors", Json.fields()
				.with("solid", colorChannels(material.mRGBaSolid))
				.with("liquid", colorChannels(material.mRGBaLiquid))
				.with("gas", colorChannels(material.mRGBaGas))
				.with("plasma", colorChannels(material.mRGBaPlasma)))
			.with("meltingPoint", material.mMeltingPoint)
			.with("boilingPoint", material.mBoilingPoint)
			.with("plasmaPoint", material.mPlasmaPoint)
			.with("density", material.mGramPerCubicCentimeter)
			.with("protons", material.mProtons)
			.with("electrons", material.mElectrons)
			.with("neutrons", material.mNeutrons)
			.with("mass", material.mMass)
			.with("toolTypes", material.mToolTypes)
			.with("toolQuality", material.mToolQuality)
			.with("toolDurability", material.mToolDurability)
			.with("toolSpeed", material.mToolSpeed)
			.with("heatDamage", material.mHeatDamage)
			.with("furnaceBurnTime", material.mFurnaceBurnTime)
			.with("oreMultiplier", material.mOreMultiplier)
			.with("oreProcessingMultiplier", material.mOreProcessingMultiplier)
			.with("handleMaterial", MaterialReferences.nameOf(material.mHandleMaterial))
			.withOptional("formula", material.mTooltipChemical)
			.withOptional("components", components(material.mComponents))
			.withOptional("alloyRecipes", alloyRecipes(material))
			.with("byproducts", names(material.mByProducts))
			.with("targets", targets(material))
			.with("tags", Tags.namesOf(material));
	}

	/** Materials point at a set's icon list rather than at the set, so the list's identity gives the name. */
	private static String textureSetName(List<IIconContainer> icons, List<TextureSet> sets) {
		for (TextureSet set : sets) if (set.mList == icons) return (String)PrivateFields.read(TextureSet.class, set, "mNameSet");
		throw new IllegalStateException("A material uses an icon list that belongs to no texture set.");
	}

	private static List<Short> colorChannels(short[] color) {
		List<Short> channels = new ArrayList<>();
		for (short channel : color) channels.add(channel);
		return channels;
	}

	private static List<String> names(Collection<OreDictMaterial> materials) {
		List<String> names = new ArrayList<>();
		for (OreDictMaterial material : materials) names.add(MaterialReferences.nameOf(material));
		return names;
	}

	private static Json.Fields components(IOreDictConfigurationComponent components) {
		if (components == null) return null;
		List<Json.Fields> parts = new ArrayList<>();
		for (OreDictMaterialStack part : components.getUndividedComponents()) parts.add(amountOf(part));
		return Json.fields().with("divider", components.getCommonDivider()).with("parts", parts);
	}

	/** The mixtures that turn into this material in a crucible. */
	private static List<Json.Fields> alloyRecipes(OreDictMaterial material) {
		if (material.mAlloyCreationRecipes.isEmpty()) return null;
		List<Json.Fields> recipes = new ArrayList<>();
		for (IOreDictConfigurationComponent recipe : material.mAlloyCreationRecipes) recipes.add(components(recipe));
		return recipes;
	}

	private static Json.Fields targets(OreDictMaterial material) {
		Json.Fields targets = Json.fields();
		OreDictMaterialStack[] stacks = targetStacks(material);
		for (int i = 0; i < stacks.length; i++) {
			long defaultAmount = TARGET_NAMES[i].equals("burning") ? 0 : CS.U;
			if (stacks[i].mMaterial != material || stacks[i].mAmount != defaultAmount) targets.with(TARGET_NAMES[i], amountOf(stacks[i]));
		}
		return targets;
	}

	static Json.Fields amountOf(OreDictMaterialStack stack) {
		return Json.fields().with("material", MaterialReferences.nameOf(stack.mMaterial)).with("amount", stack.mAmount);
	}
}
