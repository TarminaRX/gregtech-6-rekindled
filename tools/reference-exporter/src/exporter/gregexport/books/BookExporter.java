package gregexport.books;

import gregapi.code.ObjectStack;
import gregapi.code.TagData;
import gregapi.data.CS.BooksGT;
import gregapi.data.CS.ItemsGT;
import gregapi.data.TC.TC_AspectStack;
import gregapi.data.TD;
import gregapi.item.multiitem.MultiItemRandom;
import gregtech.loaders.b.Loader_Books;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import gregapi.lang.LanguageHandler;
import gregapi.oredict.OreDictMaterial;
import gregapi.util.ST;
import gregapi.util.UT;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes books.json.gz: the 31 items of gt.multiitem.books, every manual with all of its pages, and what material
 * dictionaries need beyond materials.json. Writes book-dictionaries.json.gz as well, with every dictionary as the original
 * writes it when somebody opens it, only for tests.
 *
 * <p>The original drops pages of 256 characters or more. The manuals here have all of them, from the language file,
 * with {@code kept} saying which ones the original shows.
 */
public final class BookExporter {
	private static final String LANGUAGE = "LanguageFile";
	private static final String DICTIONARY = "Material_Dictionary_";
	private static final int TEXT = 8;

	private BookExporter() {}

	public static void export(OutputFolder output) throws Exception {
		Map<String, List<?>> parts = new LinkedHashMap<>();
		parts.put("items", items());
		parts.put("manuals", manuals());
		parts.put("dictionaries", dictionaryData());
		parts.put("tags", tags());
		parts.put("materialOrder", materialOrder());
		parts.put("otherSources", otherSources());
		parts.put("sourceOrders", sourceOrders());
		output.writeObjectOfArrays("books.json.gz", parts);
		output.writeArray("book-dictionaries.json.gz", dictionaries());
	}

	private static List<Json.Fields> items() {
		List<Json.Fields> items = new ArrayList<>();
		for (short meta = 0; meta < Short.MAX_VALUE; meta++) {
			ItemStack stack = ST.make(ItemsGT.BOOKS, 1, meta);
			if (!((MultiItemRandom)ItemsGT.BOOKS).mEnabledItems.get(meta)) continue;
			Byte look = BooksGT.BOOK_REGISTER.get(stack);
			items.add(Json.fields()
				.with("meta", (int)meta)
				.with("name", LanguageHandler.translate("gt.multiitem.books." + meta + ".name", ""))
				.with("tooltip", LanguageHandler.translate("gt.multiitem.books." + meta + ".tooltip", ""))
				.with("look", look == null ? 0 : look & 255)
				.with("ores", oreNames(stack))
				.with("contents", contents(stack)));
		}
		return items;
	}

	/** What the original says it is made of, which smelters and mortars go by. */
	private static List<Json.Fields> contents(ItemStack stack) {
		List<Json.Fields> contents = new ArrayList<>();
		gregapi.oredict.OreDictItemData data = gregapi.util.OM.data(stack);
		if (data == null) return contents;
		for (gregapi.oredict.OreDictMaterialStack part : data.getAllMaterialStacks()) {
			contents.add(Json.fields().with("material", part.mMaterial.mNameInternal).with("amount", part.mAmount));
		}
		return contents;
	}

	private static List<String> oreNames(ItemStack stack) {
		List<String> names = new ArrayList<>();
		for (int id : net.minecraftforge.oredict.OreDictionary.getOreIDs(stack)) names.add(net.minecraftforge.oredict.OreDictionary.getOreName(id));
		java.util.Collections.sort(names);
		return names;
	}

	private static List<Json.Fields> manuals() {
		ConfigCategory language = languageWithAllPages();
		List<Json.Fields> manuals = new ArrayList<>();
		for (String mapping : UT.Books.BOOK_LIST) {
			if (mapping.startsWith(DICTIONARY)) continue;
			ItemStack book = UT.Books.BOOK_MAP.get(mapping);
			List<String> pages = new ArrayList<>();
			for (int page = 0; language.containsKey("written.book." + mapping + ".page." + page); page++) {
				pages.add(language.get("written.book." + mapping + ".page." + page).getString());
			}
			List<String> kept = pages(book);
			int shown = 0;
			for (String page : pages) if (page.length() < 256) shown++;
			if (shown != kept.size()) throw new IllegalStateException("Pages of " + mapping + " do not match the language file: " + shown + " of " + pages.size() + " against " + kept.size());
			manuals.add(Json.fields()
				.with("mapping", mapping)
				.with("title", UT.NBT.getBookTitle(book))
				.with("author", UT.NBT.getBookAuthor(book))
				.with("meta", ST.meta_(book))
				.with("pages", pages));
		}
		return manuals;
	}

	/**
	 * The export runs without a language file, so the original gave its pages straight to the books. Loading the books
	 * once more with a file collects all of them, also those it leaves out.
	 */
	private static ConfigCategory languageWithAllPages() {
		Configuration previous = LanguageHandler.sLangFile;
		File file = new File("books-language.cfg");
		file.delete();
		LanguageHandler.sLangFile = new Configuration(file);
		try {
			new Loader_Books().run();
			// Categories are kept in lower case.
			return LanguageHandler.sLangFile.getCategory(LANGUAGE.toLowerCase(java.util.Locale.ENGLISH));
		} finally {
			LanguageHandler.sLangFile = previous;
		}
	}

	private static List<String> translated(List<String> pages, Map<String, String> names) {
		List<String> result = new ArrayList<>();
		for (String page : pages) {
			for (Map.Entry<String, String> name : names.entrySet()) page = page.replace(name.getKey(), name.getValue());
			result.add(page);
		}
		return result;
	}

	private static List<String> pages(ItemStack book) {
		List<String> pages = new ArrayList<>();
		NBTTagCompound nbt = book.func_77978_p();
		NBTTagList list = nbt == null ? null : nbt.func_150295_c("pages", TEXT);
		if (list != null) for (int i = 0; i < list.func_74745_c(); i++) pages.add(list.func_150307_f(i));
		return pages;
	}

	private static List<OreDictMaterial> withDictionary() {
		List<OreDictMaterial> materials = new ArrayList<>();
		for (String mapping : UT.Books.MATERIAL_DICTIONARIES) {
			OreDictMaterial material = OreDictMaterial.MATERIAL_MAP.get(mapping.substring(DICTIONARY.length()));
			if (material == null) throw new IllegalStateException("No material for " + mapping);
			if (!materials.contains(material)) materials.add(material);
		}
		return materials;
	}

	private static List<Json.Fields> dictionaryData() {
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictMaterial material : withDictionary()) {
			List<String> descriptions = new ArrayList<>();
			if (material.mDescription != null) for (String line : material.mDescription) descriptions.add(line);
			List<String> aspects = new ArrayList<>();
			for (TC_AspectStack aspect : material.mAspects) aspects.add(aspect.mAmount + "x " + aspect.mAspect.mName);
			Json.Fields enchantments = Json.fields()
				.with("tools", enchantments(material.mEnchantmentTools))
				.with("weapons", enchantments(material.mEnchantmentWeapons))
				.with("ammo", enchantments(material.mEnchantmentAmmo))
				.with("ranged", enchantments(material.mEnchantmentRanged))
				.with("fishing", enchantments(material.mEnchantmentFishing))
				.with("armors", enchantments(material.mEnchantmentArmors));
			List<String> alloyReferences = new ArrayList<>();
			for (OreDictMaterial reference : material.mAlloyComponentReferences) alloyReferences.add(reference.mNameInternal);
			records.add(Json.fields()
				.with("material", material.mNameInternal)
				.with("meta", ST.meta_(material.mDictionaryBook))
				.with("descriptions", descriptions)
				.with("aspects", aspects)
				.with("enchantments", enchantments)
				.with("alloyReferences", alloyReferences));
		}
		return records;
	}

	private static List<String> enchantments(List<ObjectStack<Enchantment>> enchantments) {
		List<String> names = new ArrayList<>();
		for (ObjectStack<Enchantment> enchantment : enchantments) names.add(nameOf(enchantment));
		return names;
	}

	/**
	 * As a client shows it. Without one, Minecraft does not know the names of the original's own enchantments, which the
	 * original adds to its language file.
	 */
	private static String nameOf(ObjectStack<Enchantment> enchantment) {
		return LanguageHandler.translate(enchantment.mObject.func_77320_a()) + " " + LanguageHandler.translate("enchantment.level." + enchantment.mAmount);
	}

	/** What the original writes into the book here, and what it writes for a player. */
	private static Map<String, String> enchantmentNames(OreDictMaterial material) {
		Map<String, String> names = new LinkedHashMap<>();
		for (List<ObjectStack<Enchantment>> list : java.util.Arrays.asList(material.mEnchantmentTools, material.mEnchantmentWeapons, material.mEnchantmentAmmo,
			material.mEnchantmentRanged, material.mEnchantmentFishing, material.mEnchantmentArmors)) {
			for (ObjectStack<Enchantment> enchantment : list) names.put(enchantment.mObject.func_77316_c((int)enchantment.mAmount) + "\n", nameOf(enchantment) + "\n");
		}
		return names;
	}

	private static List<Json.Fields> tags() {
		List<Json.Fields> tags = new ArrayList<>();
		tags(tags, "atomic", TD.Atomic.ALL);
		tags(tags, "properties", TD.Properties.ALL_RELEVANTS);
		tags(tags, "machines", TD.Processing.ALL_MACHINES);
		tags(tags, "ores", TD.Processing.ALL_ORES);
		return tags;
	}

	private static void tags(List<Json.Fields> tags, String group, List<TagData> list) {
		for (TagData tag : list) tags.add(Json.fields().with("group", group).with("name", tag.mName).with("long", tag.getLocalisedNameLong()));
	}

	/** The order of the original's map of all materials, and the numbers that order its hash sets. */
	private static List<Json.Fields> materialOrder() {
		List<Json.Fields> order = new ArrayList<>();
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_MAP.values()) {
			order.add(Json.fields().with("name", material.mNameInternal).with("hash", material.hashCode()));
		}
		return order;
	}

	private static final String[] STEPS = {"crushing", "pulver", "smelting", "solidifying", "smashing", "cutting", "working", "forging", "burning",
		"bending", "compressing"};

	/**
	 * Materials that materials.json does not have, but that a dictionary lists as something that becomes its material:
	 * their names and what each step makes of them.
	 */
	private static List<Json.Fields> otherSources() {
		java.util.Set<OreDictMaterial> withDictionary = new java.util.HashSet<>(withDictionary());
		java.util.Set<OreDictMaterial> known = gregexport.data.MaterialReferences.all();
		List<Json.Fields> sources = new ArrayList<>();
		java.util.Set<OreDictMaterial> done = new java.util.HashSet<>();
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_MAP.values()) {
			if (known.contains(material) || !done.add(material) || material.mTargetRegistration != material) continue;
			gregapi.oredict.OreDictMaterialStack[] stacks = {material.mTargetCrushing, material.mTargetPulver, material.mTargetSmelting,
				material.mTargetSolidifying, material.mTargetSmashing, material.mTargetCutting, material.mTargetWorking, material.mTargetForging,
				material.mTargetBurning, material.mTargetBending, material.mTargetCompressing};
			Json.Fields targets = Json.fields();
			for (int i = 0; i < stacks.length; i++) {
				if (stacks[i].mAmount > 0 && stacks[i].mMaterial != material && withDictionary.contains(stacks[i].mMaterial)) {
					targets.with(STEPS[i], Json.fields().with("material", stacks[i].mMaterial.mNameInternal).with("amount", stacks[i].mAmount));
				}
			}
			if (!targets.isEmpty()) sources.add(Json.fields().with("name", material.mNameInternal).with("displayName", material.getLocal()).with("targets", targets));
		}
		return sources;
	}

	/**
	 * The order of the original's hash sets of what becomes a material in each step, where it holds two or more that a
	 * dictionary lists. It decides between equal amounts and depends on the history of each set.
	 */
	private static List<Json.Fields> sourceOrders() {
		List<Json.Fields> orders = new ArrayList<>();
		for (OreDictMaterial material : withDictionary()) {
			java.util.Set<?>[] sets = {material.mTargetedCrushing, material.mTargetedPulver, material.mTargetedSmelting, material.mTargetedSolidifying,
				material.mTargetedSmashing, material.mTargetedCutting, material.mTargetedWorking, material.mTargetedForging, material.mTargetedBurning,
				material.mTargetedBending, material.mTargetedCompressing};
			for (int i = 0; i < sets.length; i++) {
				List<String> names = new ArrayList<>();
				for (Object member : sets[i]) {
					OreDictMaterial other = (OreDictMaterial)member;
					gregapi.oredict.OreDictMaterialStack target = target(other, i);
					if (other.mTargetRegistration == other && other != material && target.mMaterial == material && target.mAmount > 0) names.add(other.mNameInternal);
				}
				if (names.size() > 1) orders.add(Json.fields().with("material", material.mNameInternal).with("step", STEPS[i]).with("names", names));
			}
		}
		return orders;
	}

	private static gregapi.oredict.OreDictMaterialStack target(OreDictMaterial material, int step) {
		gregapi.oredict.OreDictMaterialStack[] stacks = {material.mTargetCrushing, material.mTargetPulver, material.mTargetSmelting,
			material.mTargetSolidifying, material.mTargetSmashing, material.mTargetCutting, material.mTargetWorking, material.mTargetForging,
			material.mTargetBurning, material.mTargetBending, material.mTargetCompressing};
		return stacks[step];
	}

	private static List<Json.Fields> dictionaries() {
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictMaterial material : withDictionary()) {
			if (!UT.Books.createMaterialDictionary(material, null, null)) throw new IllegalStateException("No dictionary for " + material);
			ItemStack book = UT.Books.BOOK_MAP.get(DICTIONARY + material.mNameInternal);
			records.add(Json.fields()
				.with("material", material.mNameInternal)
				.with("title", UT.NBT.getBookTitle(book))
				.with("author", UT.NBT.getBookAuthor(book))
				.with("pages", translated(pages(book), enchantmentNames(material))));
		}
		return records;
	}
}
