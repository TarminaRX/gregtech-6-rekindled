package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.List;
import java.util.Map;

/**
 * What a hammer smashes: ores, stone, glass and more. Mining with a hard hammer uses these recipes. The ones for
 * hammering on an anvil are in {@link AnvilRecipes}.
 *
 * <p>Blocks that are younger than Minecraft 1.7.10 have no recipe. Those of the original's own stones have to be added
 * together with the stones.
 */
public final class HammerRecipes {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;
    private static final long OBSIDIAN_DURATION = 64;

    /** Two slabs in one place were a block of their own, with the recipe of the full block. */
    private static final Map<Block, Block> DOUBLE_SLABS = Map.of(
            Blocks.BRICK_SLAB, Blocks.BRICKS,
            Blocks.NETHER_BRICK_SLAB, Blocks.NETHER_BRICKS,
            Blocks.QUARTZ_SLAB, Blocks.QUARTZ_BLOCK);

    private static final FixedRecipes BLOCKS = createBlockRecipes();

    /** The original asks the fixed recipes first. */
    public static final RecipeMap HAMMER = RecipeMap.of("gt.recipe.hammer", List.of(BLOCKS, new OreCrushing()));

    private HammerRecipes() {}

    /** Creates all recipes, so that a mistake in them stops the game right away and not when somebody uses a hammer. */
    public static void loadAtStartup(FMLCommonSetupEvent event) {
        GregTech.LOGGER.debug("Hammer recipes for {} blocks", BLOCKS.size());
    }

    /** The item that stands for a block in the recipes. */
    public static ItemStack itemFor(BlockState state) {
        boolean isDouble = state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
        Block block = isDouble ? DOUBLE_SLABS.getOrDefault(state.getBlock(), state.getBlock()) : state.getBlock();
        return new ItemStack(block);
    }

    /** Whether a hammer is the right tool for a block because there is something to smash it into. */
    public static boolean canSmash(BlockState state) {
        return BLOCKS.contains(itemFor(state).getItem());
    }

    private static FixedRecipes createBlockRecipes() {
        FixedRecipes.Builder recipes = new FixedRecipes.Builder(ENERGY_PER_TICK);
        smash(recipes, new ItemStack(Items.COBBLESTONE),
                Items.STONE, Items.MOSSY_STONE_BRICKS, Items.CRACKED_STONE_BRICKS, Items.CHISELED_STONE_BRICKS);
        smash(recipes, new ItemStack(Items.CRACKED_STONE_BRICKS), Items.STONE_BRICKS);
        smash(recipes, new ItemStack(Items.GRAVEL), Items.COBBLESTONE);
        smash(recipes, new ItemStack(Items.SAND), Items.SANDSTONE, Items.CHISELED_SANDSTONE, Items.CUT_SANDSTONE);
        smash(recipes, material("rockGt", "Netherrack", 4), Items.NETHERRACK);
        smash(recipes, material("rockGt", "Endstone", 4), Items.END_STONE);
        recipes.add(Items.OBSIDIAN, material("dust", "Obsidian", 8), OBSIDIAN_DURATION);

        smash(recipes, new ItemStack(Items.BRICK, 3), Items.BRICKS);
        smash(recipes, new ItemStack(Items.BRICK, 2), Items.BRICK_STAIRS);
        smash(recipes, new ItemStack(Items.BRICK), Items.BRICK_SLAB);
        smash(recipes, new ItemStack(Items.NETHER_BRICK, 3), Items.NETHER_BRICKS);
        smash(recipes, new ItemStack(Items.NETHER_BRICK, 2), Items.NETHER_BRICK_STAIRS, Items.NETHER_BRICK_FENCE);
        smash(recipes, new ItemStack(Items.NETHER_BRICK), Items.NETHER_BRICK_SLAB);
        smash(recipes, new ItemStack(Items.QUARTZ, 4),
                Items.QUARTZ_BLOCK, Items.CHISELED_QUARTZ_BLOCK, Items.QUARTZ_PILLAR);
        smash(recipes, new ItemStack(Items.QUARTZ, 6), Items.QUARTZ_STAIRS);
        smash(recipes, new ItemStack(Items.QUARTZ, 2), Items.QUARTZ_SLAB);

        smash(recipes, material("dust", "Ice", 1), Items.ICE);
        smash(recipes, material("dust", "Ice", 2), Items.PACKED_ICE);
        smash(recipes, new ItemStack(Items.GLOWSTONE_DUST, 4), Items.GLOWSTONE);
        smash(recipes, new ItemStack(Items.BROWN_MUSHROOM), Items.BROWN_MUSHROOM_BLOCK);
        smash(recipes, new ItemStack(Items.RED_MUSHROOM), Items.RED_MUSHROOM_BLOCK);

        smashPlainAndDyed(recipes, material("dust", "Glass", 9), Items.GLASS, "stained_glass");
        smashPlainAndDyed(recipes, material("dust", "Glass", 1), Items.GLASS_PANE, "stained_glass_pane");
        smashPlainAndDyed(recipes, material("dust", "Clay", 2), Items.TERRACOTTA, "terracotta");
        return recipes.build();
    }

    private static void smash(FixedRecipes.Builder recipes, ItemStack result, ItemLike... blocks) {
        for (ItemLike block : blocks) recipes.add(block.asItem(), result, DURATION);
    }

    private static void smashPlainAndDyed(FixedRecipes.Builder recipes, ItemStack result, Item plain, String dyedName) {
        smash(recipes, result, plain);
        for (DyeColor color : DyeColor.values()) {
            ResourceLocation id = ResourceLocation.withDefaultNamespace(color.getName() + "_" + dyedName);
            smash(recipes, result, BuiltInRegistries.ITEM.getOptional(id).orElseThrow());
        }
    }

    private static ItemStack material(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
