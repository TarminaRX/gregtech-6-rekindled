package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import gregtech.GregTech;
import gregtech.block.RockBlock;
import gregtech.block.RockShape;
import gregtech.block.RockType;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSlabs;
import gregtech.registry.GTStoneGenerators;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Creates the crafting recipes of all shapes of rocks and their slabs, of what is made of any shape of one rock, and of the
 * modules that generate stone.
 */
final class StoneCrafting {
    /** What the original calls "itemRedstone", as form and material. */
    private static final List<List<String>> REDSTONE = List.of(
            List.of("dust", "Redstone"), List.of("gem", "Redstone"), List.of("gemFlawless", "Redstone"), List.of("plateGem", "Redstone"),
            List.of("oreRaw", "Redstone"), List.of("dust", "Redstonia"), List.of("gem", "Redstonia"), List.of("plateGem", "Redstonia"));
    /** Stones of vanilla that large gears are made of as well. */
    private static final Map<String, Item> VANILLA_STONES = Map.of("Endstone", Items.END_STONE, "Obsidian", Items.OBSIDIAN,
            "NetherBrick", Items.NETHER_BRICKS, "Netherrack", Items.NETHERRACK);
    private static final Map<String, Integer> ANVILS = Map.of("GraniteBlack", 32026, "GraniteRed", 32027);
    private static final int BLOCK_SHAPE = 10014;
    private static final int GENERATOR_CIRCUIT = 4;

    private final Map<ResourceLocation, String> files;

    private StoneCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        StoneCrafting crafting = new StoneCrafting(files);
        GTRocks.rocks().keySet().forEach(rock -> {
            crafting.new Rock(rock).addAll();
            JsonElement stone = ShapedRecipe.tag(StoneGroups.ofRock(rock.material()));
            crafting.addGears(rock.material(), stone);
            crafting.addSmallGear(rock.material(), stone);
        });
        VANILLA_STONES.forEach((material, stone) -> crafting.addGears(material, item(stone)));
        JsonElement stone = ShapedRecipe.tag(StoneGroups.SMOOTH.tag());
        crafting.addGears("Stone", stone);
        // The original accepts our rocks here, too, but tries the recipes for each of them first.
        crafting.addSmallGear("Stone", item(Items.STONE));
        crafting.addGear("Stone", stone, "button", item(Items.STONE_BUTTON));
        crafting.addShaped("cobblestone_stairs_from_rock/stone", new ShapedRecipe(" X", "XX").with('X', part("rockGt", "Stone")), Items.COBBLESTONE_STAIRS, 1);

        crafting.addRedstoneParts(stone);
        crafting.addFurnaces();
        crafting.addAnvils();
        crafting.addGenerators();
    }

    /** The shapes of one rock. */
    private final class Rock {
        private final RockType rock;
        private final Map<RockShape, ? extends ItemLike> blocks;
        private final Map<RockShape, ? extends ItemLike> slabs;

        private Rock(RockType rock) {
            this.rock = rock;
            blocks = GTRocks.rocks().get(rock);
            slabs = GTSlabs.rocks().get(rock);
        }

        private void addAll() {
            for (RockShape shape : RockShape.values()) {
                add(shape, "from_slabs", new ShapedRecipe("X", "X").with('X', item(slabs.get(shape))), 1);
                addShaped(rock.slabPath(shape), new ShapedRecipe("sX").with('X', block(shape)), slabs.get(shape), 2);
            }
            addFromLooseRocks();

            for (RockShape whole : List.of(RockShape.STONE, RockShape.SMOOTH)) {
                add(RockShape.BRICKS, "from_" + whole.path(), new ShapedRecipe("XX", "XX").with('X', block(whole)), 4);
            }
            add(RockShape.CRACKED_BRICKS, "with_chisel", new ShapedRecipe("y", "X").with('X', block(RockShape.BRICKS)), 1);
            add(RockShape.CRACKED_BRICKS, "with_hammer", new ShapedRecipe("h", "X").with('X', block(RockShape.BRICKS)), 1);
            // Only an electric drill. By hand it only works on bricks that stand in the world.
            add(RockShape.REINFORCED_BRICKS, "", new ShapedRecipe("SE", "X ").with('X', block(RockShape.BRICKS))
                    .with('S', part("stick", MaterialGroup.IRON_OR_STEEL.originalName()))
                    .with('E', ShapedRecipe.tag(GTTools.usableAs("drill").location())), 1);
            add(RockShape.REDSTONE_BRICKS, "", new ShapedRecipe("Dh", "X ").with('X', block(RockShape.BRICKS)).with('D', redstone()), 1);

            JsonElement smooth = block(RockShape.SMOOTH);
            add(RockShape.CHISELED, "", new ShapedRecipe("y", "X").with('X', smooth), 1);
            add(RockShape.TILES, "", new ShapedRecipe("X", "X").with('X', smooth), 2);
            add(RockShape.SMALL_TILES, "", new ShapedRecipe("XX").with('X', smooth), 2);
            // Each is the other one mirrored.
            addExactly(RockShape.SMALL_BRICKS, new ShapedRecipe("X ", " X").with('X', smooth));
            addExactly(RockShape.WINDMILL_TILES_A, new ShapedRecipe(" X", "X ").with('X', smooth));

            turnInto(RockShape.TILES, RockShape.SQUARE_BRICKS);
            turnInto(RockShape.SQUARE_BRICKS, RockShape.TILES);
            turnInto(RockShape.WINDMILL_TILES_A, RockShape.WINDMILL_TILES_B);
            turnInto(RockShape.WINDMILL_TILES_B, RockShape.WINDMILL_TILES_A);
            for (RockShape clean : RockShape.values()) if (clean.withMoss() != clean) growMossOn(clean);
        }

        private void addFromLooseRocks() {
            JsonElement loose = part("rockGt", rock.material());
            add(RockShape.COBBLESTONE, "from_rocks", new ShapedRecipe("XX", "XX").with('X', loose), 1);
            addShaped(rock.slabPath(RockShape.COBBLESTONE) + "_from_rocks", new ShapedRecipe("XX").with('X', loose), slabs.get(RockShape.COBBLESTONE), 1);
            addShaped("cobblestone_stairs_from_rock/" + rock.path(), new ShapedRecipe(" X", "XX").with('X', loose), Items.COBBLESTONE_STAIRS, 1);

            JsonElement cobblestone = block(RockShape.COBBLESTONE);
            addShaped(rock.slabPath(RockShape.COBBLESTONE) + "_from_two", new ShapedRecipe("XX").with('X', cobblestone), slabs.get(RockShape.COBBLESTONE), 4);
            // The original has no stairs and walls of its own rocks.
            addShaped("cobblestone_stairs/" + rock.path(), new ShapedRecipe(" X", "XX").with('X', cobblestone), Items.COBBLESTONE_STAIRS, 4);
            addShaped("cobblestone_wall/" + rock.path(), new ShapedRecipe("XXX", "XXX").with('X', cobblestone), Items.COBBLESTONE_WALL, 6);
        }

        private JsonElement block(RockShape shape) {
            return item(blocks.get(shape));
        }

        private void add(RockShape shape, String how, ShapedRecipe recipe, int count) {
            addShaped(rock.blockPath(shape) + (how.isEmpty() ? "" : "_" + how), recipe, blocks.get(shape), count);
        }

        private void addExactly(RockShape shape, ShapedRecipe recipe) {
            ShapedRecipe.add(files, GregTech.id(rock.blockPath(shape)), recipe.makesExactly(id(blocks.get(shape)), 2));
        }

        private void turnInto(RockShape from, RockShape to) {
            ShapedRecipe.add(files, GregTech.id(rock.blockPath(to) + "_from_" + from.path()), ShapedRecipe.shapeless(id(blocks.get(to)), 1, block(from)));
        }

        private void growMossOn(RockShape clean) {
            ResourceLocation mossy = id(blocks.get(clean.withMoss()));
            ResourceLocation recipe = GregTech.id(rock.blockPath(clean.withMoss()) + "_from_" + clean.path());
            ShapedRecipe.add(files, recipe.withSuffix("_with_vine"), ShapedRecipe.shapeless(mossy, 1, block(clean), item(Items.VINE)));
            ShapedRecipe.add(files, recipe.withSuffix("_with_moss"),
                    ShapedRecipe.shapeless(mossy, 1, block(clean), ShapedRecipe.tag(RockBlock.MOSS.location())));
        }
    }

    private void addGears(String material, JsonElement stone) {
        addGear(material, stone, "rocks", part("rockGt", material));
        addGear(material, stone, "rods", part("stick", material));
    }

    private void addGear(String material, JsonElement stone, String how, JsonElement corners) {
        gear("gearGt", material).ifPresent(gear -> addShaped(id(gear).getPath() + "_from_stone_and_" + how,
                new ShapedRecipe("RSR", "SfS", "RSR").with('S', stone).with('R', corners), gear, 1));
    }

    private void addSmallGear(String material, JsonElement stone) {
        gear("gearGtSmall", material).ifPresent(gear -> addShaped(id(gear).getPath() + "_from_stone",
                new ShapedRecipe("X ", " f").with('X', stone), gear, 1));
    }

    private static Optional<Item> gear(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return MaterialItemLookup.find(catalog.form(form), catalog.material(material));
    }

    /** Other ways to make what vanilla makes of plain stone, see also {@code data/minecraft/recipe}. */
    private void addRedstoneParts(JsonElement stone) {
        addShaped("stone_button_from_two", new ShapedRecipe("X", "X").with('X', stone), Items.STONE_BUTTON, 2);
        addShaped("repeater_from_sticks", new ShapedRecipe("R R", "SRS", "XXX").with('X', stone)
                .with('R', redstone()).with('S', ShapedRecipe.tag(Tags.Items.RODS_WOODEN.location())), Items.REPEATER, 1);
    }

    /** With a fire inside. The original takes any shape of basalt for this, but only cobblestone of other rocks. */
    private void addFurnaces() {
        JsonArray lighters = new JsonArray();
        lighters.add(item(Items.FLINT_AND_STEEL));
        lighters.add(item(Items.FIRE_CHARGE));
        Map.of("basalt", StoneGroups.ofRock("Basalt"), "cobblestone", StoneGroups.COBBLE.tag()).forEach((name, stone) ->
                addShaped("furnace_from_" + name + "_and_fire", new ShapedRecipe("SSS", "SFS", "SSS")
                        .with('S', ShapedRecipe.tag(stone)).with('F', lighters), Items.FURNACE, 1));
    }

    private void addAnvils() {
        ANVILS.forEach((material, number) -> OldItems.find(OldItems.MACHINES, number).forEach(anvil -> addShaped(id(anvil).getPath(),
                new ShapedRecipe("XXX", "hX ", "XXX").with('X', ShapedRecipe.tag(StoneGroups.ofRock(material))), anvil, 1)));
    }

    private void addGenerators() {
        JsonArray pistons = new JsonArray();
        pistons.add(item(Items.PISTON));
        pistons.add(item(Items.STICKY_PISTON));
        Item shape = OldItems.find(OldItems.TECHNOLOGICAL, BLOCK_SHAPE).iterator().next();
        addShaped("stone_generator/stone", new ShapedRecipe("CPC", "LMW", "COC").with('M', part("casingMachine", "SteelGalvanized"))
                .with('C', ShapedRecipe.tag(CircuitTags.atLeast(GENERATOR_CIRCUIT))).with('P', pistons).with('O', item(shape))
                .with('L', item(Items.LAVA_BUCKET)).with('W', ShapedRecipe.tag(MultiblockCrafting.WATER)), GTStoneGenerators.STONE, 1);
        addShaped("stone_generator/basalt", generatorAbove(Items.PACKED_ICE), GTStoneGenerators.BASALT, 1);
        addShaped("stone_generator/blackstone", generatorAbove(Items.OBSIDIAN), GTStoneGenerators.BLACKSTONE, 1);
    }

    private static ShapedRecipe generatorAbove(Item ground) {
        return new ShapedRecipe("S", "M", "G").with('S', item(Items.SOUL_SAND)).with('M', item(GTStoneGenerators.STONE)).with('G', item(ground));
    }

    private static JsonArray redstone() {
        JsonArray redstone = new JsonArray();
        MaterialCatalog catalog = MaterialCatalog.get();
        REDSTONE.forEach(part -> ShapedRecipe.materialItem(catalog.form(part.getFirst()), catalog.material(part.getLast())).ifPresent(redstone::add));
        return redstone;
    }

    /** @param material may also be the name of a group, which has nothing but its tag */
    private static JsonElement part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private void addShaped(String path, ShapedRecipe recipe, ItemLike result, int count) {
        ShapedRecipe.add(files, GregTech.id(path), recipe.makes(id(result), count));
    }

    private static JsonElement item(ItemLike item) {
        return ShapedRecipe.item(id(item));
    }

    private static ResourceLocation id(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem());
    }
}
