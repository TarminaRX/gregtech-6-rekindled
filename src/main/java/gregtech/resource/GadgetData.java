package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.item.gadget.CompassItem;
import gregtech.item.gadget.LighterItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.registry.GTGadgets;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Creates the crafting recipes, tags and loot of the small things in {@link GTGadgets}. */
final class GadgetData {
    /** Everything that lights a fire in a recipe. */
    static final ResourceLocation FIRESTARTERS = GregTech.id("firestarters");
    private static final ResourceLocation ENDLESS = GregTech.id("autocrafter_endless");

    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String CANS = "gregtech:gt.multiitem.cans";
    private static final int DRY_GRASS = 12_001;
    private static final int DRY_BARK = 12_201;
    private static final int FIRST_ROBOT_TIP = 8000;
    private static final int LAST_ROBOT_TIP = 8009;
    private static final int LAST_LIGHTER = 5015;
    private static final int FIRST_LIGHTER = 5000;
    /** Machines for HV by their numbers without the voltage. */
    private static final int MOTOR = 12_003;
    private static final int CONVEYOR = 12_043;
    private static final int PISTON = 12_063;
    private static final int EMITTER_EV = 12_124;

    private static final int DYNAMITE = 32_713;
    private static final int PORCELAIN_CUP = 32_739;
    private static final int GLOWTUS_COLORS = 16;

    private static final List<String> PHOSPHORUS = List.of("Phosphor", "Phosphorus", "BluePhosphorus", "RedPhosphorus", "WhitePhosphorus");
    private static final List<String> PLASTICS = List.of("Plastic", "Teflon", "PVC", "Bakelite", "HardPlastic");
    private static final List<List<String>> REDSTONE = List.of(
            List.of("dust", "Redstone"), List.of("gem", "Redstone"), List.of("gemFlawless", "Redstone"), List.of("plateGem", "Redstone"),
            List.of("oreRaw", "Redstone"), List.of("dust", "Redstonia"), List.of("gem", "Redstonia"), List.of("plateGem", "Redstonia"));
    /** Wooden in name or nature, but no wood that burns like a match. */
    private static final Set<String> NOT_FOR_MATCHES = Set.of("Bark", "Fireleaf", "Ironwood", "LiveRoot", "PetrifiedWood", "Steeleaf");
    private static final String SMALL_GEM_ORE = "PROPERTIES.RANDOM_SMALL_GEM_ORE";

    private final Map<ResourceLocation, String> files;

    private GadgetData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        GadgetData data = new GadgetData(files);
        data.addTags();
        data.addLighters();
        data.addRobotTips();
        data.addDevices();
        data.addCompasses();
        data.addLoot();
    }

    private void addTags() {
        GTGadgets.entries().forEach(entry -> entry.usableAs().forEach(tool -> addToTag(GTTools.usableAs(tool).location(), entry)));
        Map<Integer, GTGadgets.Entry> things = GTGadgets.smallThings();
        for (int id = FIRST_ROBOT_TIP; id <= LAST_ROBOT_TIP; id++) addToTag(ENDLESS, things.get(id));
        List.of(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE, GTMoreTools.FLINT_AND_TINDER).forEach(lighter -> addToTag(FIRESTARTERS, lighter));
        things.values().stream().filter(entry -> entry.id() >= FIRST_LIGHTER && entry.id() <= LAST_LIGHTER)
                .filter(entry -> entry.asItem() instanceof LighterItem).forEach(entry -> addToTag(FIRESTARTERS, entry));
    }

    private void addLighters() {
        JsonArray bolts = new JsonArray();
        MaterialCatalog.get().materials().stream().filter(material -> material.hasTag(MaterialTags.WOOD) && !NOT_FOR_MATCHES.contains(material.name()) && !material.isReplaced())
                .forEach(material -> addPart(bolts, "bolt", material.name()));
        add(GTGadgets.MATCH, "", new ShapedRecipe("P", "S").with('P', anyOf("dustSmall", PHOSPHORUS)).with('S', bolts), 1);
        add(GTGadgets.MATCH, "_from_dust", new ShapedRecipe(" S ", "SPS", " S ").with('P', anyOf("dust", PHOSPHORUS)).with('S', bolts), 4);
        add(GTGadgets.EMPTY_PLASTIC_LIGHTER, "", new ShapedRecipe("IF", "dP", "xP").with('I', part("screw", "AnyIronOrSteel")).with('F', item(Items.FLINT))
                .with('P', anyOf("plateCurved", PLASTICS)), 1);
        addFireStarter(5014, DRY_GRASS);
        addFireStarter(5015, DRY_BARK);
    }

    private void addFireStarter(int id, int tinder) {
        for (Item dry : OldItems.find(FOOD, tinder)) {
            GTGadgets.Entry starter = GTGadgets.smallThings().get(id);
            // The only ones that work mirrored.
            ShapedRecipe.add(files, starter.item().getId(), new ShapedRecipe("S ", "GS").with('S', part("stick", "AnyWood")).with('G', item(dry)).makes(starter.item().getId(), 1));
        }
    }

    private void addRobotTips() {
        addRobotTip(0, MOTOR, part("toolHeadWrench", "Chromium"), " X ");
        addRobotTip(1, MOTOR, part("toolHeadScrewdriver", "StainlessSteel"), " X ");
        addRobotTip(2, MOTOR, part("toolHeadBuzzSaw", "CobaltBrass"), "DXd");
        addRobotTip(3, PISTON, part("toolHeadHammer", "TungstenCarbide"), " X ");
        addRobotTip(4, MOTOR, part("plate", "StainlessSteel"), "XfX");
        addRobotTip(5, PISTON, part("toolHeadChisel", "Tungstensteel"), " X ");
        addRobotTip(6, PISTON, part("toolHeadHammer", "AnyRubber"), " X ");
        addRobotTip(7, PISTON, part("toolHeadSword", "Bronze"), " X ");
        addRobotTip(8, MOTOR, part("stick", "AnyIronSteel"), "fX ");
        addRobotTip(9, CONVEYOR, part("dust", "AnyDiamond"), " X ");
    }

    private void addRobotTip(int number, int engine, JsonElement head, String lastRow) {
        ShapedRecipe recipe = new ShapedRecipe("wPh", "CMC", lastRow).with('P', part("plateCurved", "SteelGalvanized"))
                .with('C', ShapedRecipe.tag(CircuitTags.atLeast(3))).with('M', technological(engine)).with('X', head);
        if (lastRow.startsWith("D")) recipe.with('D', part("dust", "AnyDiamond"));
        add(GTGadgets.smallThings().get(FIRST_ROBOT_TIP + number), "", recipe, 1);
    }

    private void addDevices() {
        add(GTGadgets.smallThings().get(9000), "", new ShapedRecipe("TPE", "BCd", "xPT").with('T', part("screw", "Chromium")).with('P', part("plate", "Chromium"))
                .with('E', technological(EMITTER_EV)).with('B', ShapedRecipe.tag(ItemTags.BUTTONS.location())).with('C', ShapedRecipe.tag(CircuitTags.atLeast(4))), 1);
        add(GTGadgets.smallThings().get(10_003), "", new ShapedRecipe("TXT", "PCP", "TdT").with('T', part("screw", "SteelGalvanized"))
                .with('X', part("wireFine", "AnyCopper")).with('P', part("plate", "SteelGalvanized")).with('C', ShapedRecipe.tag(CircuitTags.atLeast(1))), 1);
        JsonArray redstone = new JsonArray();
        REDSTONE.forEach(kind -> addPart(redstone, kind.getFirst(), kind.getLast()));
        add(GTGadgets.smallThings().get(10_004), "", new ShapedRecipe("TXT", "PCP", "TdT").with('T', part("screw", "Brass"))
                .with('X', part("gearGtSmall", "Brass")).with('P', part("plate", "Brass")).with('C', redstone), 1);
    }

    private void addCompasses() {
        ResourceLocation north = id(GTGadgets.compass(CompassItem.Target.NORTH));
        ShapedRecipe.add(files, north, ShapedRecipe.shapeless(north, 1, item(Items.COMPASS)));
        JsonArray all = new JsonArray();
        for (CompassItem.Target target : CompassItem.Target.values()) all.add(item(GTGadgets.compass(target)));
        ShapedRecipe.add(files, GregTech.id("compass"), ShapedRecipe.shapeless(id(Items.COMPASS), 1, all));
    }

    // Loot

    /** See the original's {@code Loader_Loot}. What does not exist yet, or only in other mods, is left out. */
    private void addLoot() {
        LootTable flawless = new LootTable();
        flawless.add(2160, 1, 1, "gemFlawless", "Diamond").add(1152, 1, 1, "gemFlawless", "Emerald").add(720, 1, 1, "gemFlawless", "Ruby");
        List.of("BlueSapphire", "GreenSapphire", "Amethyst", "Amber", "Jade").forEach(gem -> flawless.add(576, 1, 1, "gemFlawless", gem));
        List.of("Aquamarine", "Redstone").forEach(gem -> flawless.add(432, 1, 1, "gemFlawless", gem));
        List.of("PinkDiamond", "Morganite", "Heliodor", "Goshenite", "Bixbite", "Maxixe", "PurpleSapphire", "YellowSapphire", "OrangeSapphire", "Craponite")
                .forEach(gem -> flawless.add(144, 1, 1, "gemFlawless", gem));
        flawless.save(GTGadgets.FLAWLESS_GEMS);

        LootTable gems = new LootTable();
        gems.add(9216, 1, 4, "gem", "Emerald").addGem(2160, "Diamond");
        Stream.concat(Stream.of("PinkDiamond", "Craponite", "Amber"), MaterialCatalog.get().materials().stream()
                .filter(material -> material.hasTag(SMALL_GEM_ORE) && !material.isReplaced()).map(Material::name)).forEach(gem -> gems.addGem(144, gem));
        gems.save(GTGadgets.GEMS);

        LootTable misc = new LootTable();
        misc.add(144, 1, 4, Items.NAME_TAG).add(144, 2, 8, Items.LEATHER).add(144, 2, 8, Items.FLINT);
        List.of(Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS, Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL,
                Items.MUSIC_DISC_MELLOHI, Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_STRAD, Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_11, Items.MUSIC_DISC_WAIT)
                .forEach(disc -> misc.add(13, 1, 1, disc));
        List.of("Neodymium", "Chromium", "Manganese", "Nickel", "Antimony", "Tin", "Zinc", "Copper", "Silver", "Gold", "Platinum", "Lead")
                .forEach(metal -> misc.add(144, 3, 12, "billet", metal));
        misc.add(144, 3, 12, "dust", "Redstone").add(144, 3, 12, "rockGt", "SkyStone").add(144, 1, 2, "dust", "Zeolite")
                .add(72, 1, 4, "rockGt", "MeteoricIron").add(72, 1, 1, "oreRaw", "MeteoricIron");
        List.of("Blizz", "Blitz", "Basalz", "Breeze").forEach(rod -> misc.add(36, 2, 8, "stick", rod));
        misc.addOld(48, 2, 8, CANS, 6).addOld(48, 2, 8, CANS, 46).addOld(48, 2, 8, CANS, 74).addOld(144, 3, 12, OldItems.MACHINES, DYNAMITE)
                .add(144, 1, 4, GTGadgets.MATCH_BOX).add(33, 1, 1, GTGadgets.LIGHTER).add(3, 1, 1, GTGadgets.SHINY_LIGHTER)
                .addOld(36, 1, 1, OldItems.MACHINES, PORCELAIN_CUP).addOld(36, 2, 4, FOOD, 31_999).add(36, 1, 2, "chemtube", "MacGuffium");
        misc.save(GTGadgets.MISC);

        LootTable saplings = new LootTable();
        // Dead bushes twice, as the shrub in the grass has become one as well.
        saplings.add(288, 1, 4, Items.DEAD_BUSH).add(288, 1, 4, Items.DEAD_BUSH);
        List.of(Items.SUNFLOWER, Items.LILAC, Items.TALL_GRASS, Items.LARGE_FERN, Items.ROSE_BUSH, Items.PEONY, Items.BROWN_MUSHROOM, Items.RED_MUSHROOM,
                Items.CACTUS, Items.SUGAR_CANE, Items.OAK_SAPLING, Items.SPRUCE_SAPLING, Items.BIRCH_SAPLING, Items.JUNGLE_SAPLING, Items.ACACIA_SAPLING,
                Items.DARK_OAK_SAPLING, Items.CHERRY_SAPLING, Items.MANGROVE_PROPAGULE).forEach(plant -> saplings.add(144, 1, 1, plant));
        GTTrees.all().forEach(tree -> saplings.add(144, 1, 1, tree.sapling()));
        saplings.save(GTGadgets.SAPLINGS);

        LootTable seeds = new LootTable();
        List.of(Items.POTATO, Items.CARROT, Items.COCOA_BEANS).forEach(crop -> seeds.add(144, 4, 12, crop));
        for (int color = 0; color < GLOWTUS_COLORS; color++) seeds.addOld(9, 8, 24, "gregtech:gt.block.lilypad.glowtus", color);
        seeds.add(144, 8, 24, Items.LILY_PAD);
        List.of(Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.MELON_SEEDS, Items.BEETROOT_SEEDS).forEach(seed -> seeds.add(144, 16, 48, seed));
        seeds.save(GTGadgets.SEEDS);
    }

    /** One pool with one roll. */
    private final class LootTable {
        private final JsonArray entries = new JsonArray();

        LootTable add(int weight, int least, int most, ItemLike item) {
            int limit = new ItemStack(item).getMaxStackSize();
            JsonObject count = new JsonObject();
            count.addProperty("type", "minecraft:uniform");
            count.addProperty("min", Math.min(least, limit));
            count.addProperty("max", Math.min(most, limit));
            JsonObject setCount = new JsonObject();
            setCount.addProperty("function", "minecraft:set_count");
            setCount.add("count", count);
            JsonArray functions = new JsonArray();
            functions.add(setCount);
            JsonObject entry = new JsonObject();
            entry.addProperty("type", "minecraft:item");
            entry.addProperty("name", id(item.asItem()).toString());
            entry.addProperty("weight", weight);
            entry.add("functions", functions);
            entries.add(entry);
            return this;
        }

        LootTable add(int weight, int least, int most, String form, String material) {
            MaterialItemLookup.find(form(form), MaterialCatalog.get().material(material)).ifPresent(item -> add(weight, least, most, item));
            return this;
        }

        LootTable addOld(int weight, int least, int most, String item, int meta) {
            OldItems.find(item, meta).stream().findFirst().ifPresent(found -> add(weight, least, most, found));
            return this;
        }

        /** Whole ones, and more of those with flaws. */
        LootTable addGem(int weight, String gem) {
            return add(weight, 1, 4, "gem", gem).add(weight, 2, 8, "gemFlawed", gem).add(weight, 4, 16, "gemChipped", gem);
        }

        void save(ResourceLocation table) {
            JsonObject pool = new JsonObject();
            pool.addProperty("rolls", 1);
            pool.add("entries", entries);
            JsonArray pools = new JsonArray();
            pools.add(pool);
            JsonObject content = new JsonObject();
            content.addProperty("type", "minecraft:empty");
            content.add("pools", pools);
            GeneratedPack.addJson(files, table.withPrefix("loot_table/"), content);
        }
    }

    // Ingredients

    private void add(ItemLike result, String suffix, ShapedRecipe recipe, int count) {
        ShapedRecipe.add(files, id(result.asItem()).withSuffix(suffix), recipe.makesExactly(id(result.asItem()), count));
    }

    private void addToTag(ResourceLocation tag, ItemLike item) {
        JsonArray entries = new JsonArray();
        entries.add(id(item.asItem()).toString());
        TagFiles.add(files, "tags/item/", tag, entries);
    }

    private static JsonArray anyOf(String form, List<String> materials) {
        JsonArray parts = new JsonArray();
        materials.forEach(material -> addPart(parts, form, material));
        return parts;
    }

    private static void addPart(JsonArray parts, String form, String material) {
        ShapedRecipe.materialItem(form(form), MaterialCatalog.get().material(material)).ifPresent(parts::add);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(form(form), material));
    }

    private static JsonObject technological(int id) {
        return item(OldItems.find(OldItems.TECHNOLOGICAL, id).iterator().next());
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(id(item));
    }

    private static ResourceLocation id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }
}
