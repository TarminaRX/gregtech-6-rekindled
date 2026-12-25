package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTGround;
import gregtech.registry.GTGround.Ground;
import gregtech.registry.GTTools;
import gregtech.registry.GTWorldFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class GroundResourcesTest {
    @Test
    void everythingHasModelsNamesAndTextures(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        GroundAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        List<ResourceLocation> blocks = Stream.of(GTGround.all().stream().map(ground -> ground.block().getId()),
                GTWorldFluids.springs().values().stream().map(block -> block.getId()),
                Stream.of(WorldFluidKind.values()).map(kind -> GTWorldFluids.block(kind).getId())).flatMap(stream -> stream).toList();
        assertEquals(7 + 3 + 6 + 12 + 7 + 9, blocks.size());
        for (ResourceLocation id : blocks) {
            assertNotNull(files.get(id.withPrefix("blockstates/").withSuffix(".json")), id.toString());
            assertTrue(names.has("block.gregtech." + id.getPath().replace('/', '.')), id.toString());
            checkTextures(files.get(id.withPrefix("models/block/").withSuffix(".json")), id);
        }
        GTGround.balls().values().forEach(ball -> {
            checkTextures(files.get(ball.item().getId().withPrefix("models/item/").withSuffix(".json")), ball.item().getId());
            assertTrue(names.has(ball.asItem().getDescriptionId()));
        });
    }

    private static void checkTextures(String model, ResourceLocation id) {
        assertNotNull(model, id.toString());
        JsonParser.parseString(model).getAsJsonObject().getAsJsonObject("textures").asMap().values().forEach(value -> {
            ResourceLocation texture = ResourceLocation.parse(value.getAsString());
            if (!texture.getNamespace().equals(GregTech.MOD_ID)) return;
            assertNotNull(GroundAssets.class.getResource("/assets/gregtech/textures/" + texture.getPath() + ".png"), texture.toString());
        });
    }

    @Test
    void dropsAreThoseOfTheOriginal(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (Ground ground : GTGround.all()) {
            Set<String> expected = Set.of(switch (ground.kind()) {
                case GRASS -> "1 minecraft:dirt";
                case SAND -> "1 " + ground.block().getId();
                case CRYSTAL -> "2 " + BuiltInRegistries.ITEM.getKey(material("oreRaw", ground.material()));
                case CLAY, SOFT -> "4 " + (ground == GTGround.TURF ? "gregtech:ingot/peat" : GTGround.balls().get(ground).item().getId());
            });
            assertEquals(expected, drops(level, ground.block().get(), null, 0), ground.toString());
            assertEquals(Set.of("1 " + ground.block().getId()), drops(level, ground.block().get(), Enchantments.SILK_TOUCH, 1), ground.toString());
            if (ground.kind() == GTGround.Kind.CRYSTAL) {
                assertEquals(IntStream.rangeClosed(2, 5).boxed().collect(Collectors.toSet()), drops(level, ground.block().get(), Enchantments.FORTUNE, 1)
                        .stream().map(drop -> Integer.parseInt(drop.split(" ")[0])).collect(Collectors.toSet()));
            }
        }
    }

    private static Set<String> drops(ServerLevel level, Block block, ResourceKey<Enchantment> enchantment, int enchantmentLevel) {
        ItemStack tool = new ItemStack(Items.DIAMOND_SHOVEL);
        if (enchantment != null) tool.enchant(level.registryAccess().holderOrThrow(enchantment), enchantmentLevel);
        return IntStream.range(0, enchantment == Enchantments.FORTUNE ? 200 : 1)
                .mapToObj(i -> Block.getDrops(block.defaultBlockState(), level, BlockPos.ZERO, null, null, tool))
                .flatMap(List::stream).map(stack -> stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem())).collect(Collectors.toSet());
    }

    @Test
    void blocksBehaveLikeTheirKind(MinecraftServer server) {
        for (Ground ground : GTGround.all()) {
            boolean falls = ground.kind() == GTGround.Kind.SOFT || ground.kind() == GTGround.Kind.SAND;
            assertEquals(falls, ground.block().get() instanceof FallingBlock, ground.toString());
            boolean isCrystal = ground.kind() == GTGround.Kind.CRYSTAL;
            assertTrue(ground.block().get().defaultBlockState().is(isCrystal ? BlockTags.MINEABLE_WITH_PICKAXE : BlockTags.MINEABLE_WITH_SHOVEL));
        }
        for (WorldFluidKind kind : WorldFluidKind.values()) {
            assertEquals(kind.isWater(), kind.source().defaultFluidState().is(FluidTags.WATER));
            assertEquals(kind.isWater(), kind.flowing().defaultFluidState().is(FluidTags.WATER));
        }
        ServerLevel level = TestLevels.overworld(server);
        BlockPos pos = new BlockPos(8, 200, 8);
        Map<Block, Boolean> plants = Map.of(Blocks.OAK_SAPLING, true, Blocks.POPPY, true, Blocks.SUGAR_CANE, true);
        plants.keySet().forEach(plant -> {
            for (Ground ground : List.of(GTGround.MUD, GTGround.TURF, GTGround.BROWN_CLAY, GTGround.GRASSES.get(DyeColor.BROWN))) {
                level.setBlock(pos, ground.block().get().defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean isDryGrass = ground.kind() == GTGround.Kind.GRASS && plant == Blocks.SUGAR_CANE;
                assertEquals(ground.kind() != GTGround.Kind.CLAY && !isDryGrass, plant.defaultBlockState().canSurvive(level, pos.above()), plant + " on " + ground.name());
            }
        });
        level.removeBlock(pos, false);
    }

    @Test
    void oldNamesLeadToThem(MinecraftServer server) {
        for (Ground ground : GTGround.all()) assertEquals(Set.of(ground.asItem()), OldItems.find(ground.oldName(), ground.meta()), ground.toString());
        assertEquals(12, OldItems.find("gregtech:gt.block.crystalores", OldItems.ANY_META).size());
    }

    /** All recipes of the original that make or use the ground and its pieces directly. */
    @Test
    void craftingIsThatOfTheOriginal(MinecraftServer server) {
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", GroundResourcesTest::isAboutGround)) {
            boolean isShaped = recipe.get("type").getAsString().equals("shaped");
            ItemStack[] grid = recipe.getAsJsonArray("inputs").asList().stream().map(input -> input.isJsonNull() ? ItemStack.EMPTY : ingredient(input.getAsJsonObject())).toArray(ItemStack[]::new);
            int width = isShaped ? recipe.get("width").getAsInt() : Math.min(3, grid.length);
            int height = isShaped ? recipe.get("height").getAsInt() : Math.ceilDiv(grid.length, 3);
            JsonObject output = recipe.getAsJsonObject("output");
            ItemStack expected = output.has("prefix") ? new ItemStack(material(output.get("prefix").getAsString(), output.get("material").getAsString()))
                    : new ItemStack(old(output), output.get("count").getAsInt());
            ItemStack result = Crafting.craft(server, width, height, grid);
            assertTrue(ItemStack.matches(expected, result), recipe + " makes " + result);
            same++;
        }
        assertEquals(6 + 6 + 5 + 6 + 1, same);
    }

    private static boolean isAboutGround(JsonObject recipe) {
        if (!recipe.has("output") || recipe.get("output").isJsonNull()) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        return isGround(output) || recipe.getAsJsonArray("inputs").asList().stream().anyMatch(input -> input.isJsonObject() && isGround(input.getAsJsonObject()));
    }

    private static boolean isGround(JsonObject item) {
        return item.has("item") && Set.of("gregtech:gt.block.diggable", "gregtech:gt.block.sands", "gregtech:gt.block.grass", "gregtech:gt.block.crystalores")
                .contains(item.get("item").getAsString()) || item.has("item") && item.get("item").getAsString().equals("gregtech:gt.multiitem.food")
                && GTGround.balls().values().stream().anyMatch(ball -> ball.meta() == item.get("meta").getAsInt());
    }

    private static ItemStack ingredient(JsonObject input) {
        if (!input.has("ore")) return new ItemStack(old(input));
        String ore = input.get("ore").getAsString();
        if (ore.equals("craftingToolRollingPin")) return GTTools.ROLLING_PIN.get().create(new ToolMaterials(MaterialCatalog.get().material("Steel"), MaterialCatalog.get().material("Steel")));
        DyeColor color = switch (ore) {
            case "dyeGreen" -> DyeColor.GREEN;
            case "dyeLime" -> DyeColor.LIME;
            case "dyeBlack" -> DyeColor.BLACK;
            case "dyeLightGray" -> DyeColor.LIGHT_GRAY;
            case "dyeYellow" -> DyeColor.YELLOW;
            case "dyeBrown" -> DyeColor.BROWN;
            default -> throw new IllegalArgumentException(ore);
        };
        return new ItemStack(DyeItem.byColor(color));
    }

    private static Item old(JsonObject item) {
        return OldItems.find(item.get("item").getAsString(), item.get("meta").getAsInt()).stream().findFirst().orElseThrow(() -> new AssertionError(item));
    }

    private static Item material(String form, String material) {
        return MaterialItemLookup.find(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)).orElseThrow();
    }

    @Test
    void furnacesBakeClayAndDryMud(MinecraftServer server) {
        for (Ground ground : GTGround.all()) {
            if (ground.kind() == GTGround.Kind.CLAY) assertEquals(Items.TERRACOTTA, smelted(server, ground.asItem()), ground.name());
        }
        assertEquals(Items.COARSE_DIRT, smelted(server, GTGround.MUD.asItem()));
        GTGround.balls().forEach((ground, ball) -> assertEquals(ground.kind() == GTGround.Kind.CLAY ? Items.BRICK : Items.AIR, smelted(server, ball.asItem()), ball.name()));
        assertTrue(server.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).containsKey(GregTech.id("original_ground_overworld")));
    }

    private static Item smelted(MinecraftServer server, Item input) {
        ServerLevel level = TestLevels.overworld(server);
        return server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(input)), level)
                .map(recipe -> recipe.value().getResultItem(server.registryAccess()).getItem()).orElse(Items.AIR);
    }
}
