package gregtech.tool;

import gregtech.block.RockBlock;
import gregtech.block.RockSlabBlock;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.HammerRecipes;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Breaks rock into pieces that fit into a hand. Everything else it crushes like a hammer. */
public final class ClubItem extends MaterialToolItem {
    private static final int MOST_ROCKS = 4;
    /** What vanilla blocks break into. Obsidian is found by its tag. */
    private static final Map<Block, String> ROCKS = Stream.of(
            of("Stone", Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
                    Blocks.CRACKED_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.COBBLESTONE_WALL,
                    Blocks.MOSSY_COBBLESTONE_WALL, Blocks.STONE_BUTTON, Blocks.STONE_PRESSURE_PLATE),
            of("NetherBrick", Blocks.NETHER_BRICKS, Blocks.NETHER_BRICK_STAIRS, Blocks.NETHER_BRICK_FENCE),
            of("Netherrack", Blocks.NETHERRACK),
            of("Endstone", Blocks.END_STONE),
            of("Basalt", Blocks.BASALT, Blocks.POLISHED_BASALT),
            of("Blackstone", Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS,
                    Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)
    ).flatMap(List::stream).collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    public ClubItem() {
        super(ToolTypes.CLUB);
    }

    @Override
    protected boolean isMineable(BlockState state) {
        return super.isMineable(state) || HammerRecipes.canSmash(state);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        BlockState state = event.getState();
        Optional<Material> rock = rockOf(drops.size() == 1 ? Block.byItem(drops.getFirst().getItem()) : Blocks.AIR, state);
        ItemStack pieces;
        if (rock.isPresent()) {
            int most = state.getBlock() instanceof RockSlabBlock ? MOST_ROCKS / 2 : MOST_ROCKS;
            pieces = MaterialItemLookup.stack("rockGt", rock.get(), 1 + event.getLevel().random.nextInt(most));
        } else if (state.is(Tags.Blocks.ORES_REDSTONE)) {
            pieces = MaterialItemLookup.stack("gemChipped", MaterialCatalog.get().material("Cinnabar"), 1 + event.getLevel().random.nextInt(MOST_ROCKS));
        } else {
            return OreCrushing.crush(event, drops);
        }
        drops.clear();
        drops.add(pieces);
        return 0;
    }

    /** What drops decides, and the block itself only if that is no block. */
    private static Optional<Material> rockOf(Block drop, BlockState state) {
        Block block = drop == Blocks.AIR ? state.getBlock() : drop;
        if (block.defaultBlockState().is(Tags.Blocks.OBSIDIANS)) return Optional.of(MaterialCatalog.get().material("Obsidian"));
        if (ROCKS.containsKey(block)) return Optional.of(MaterialCatalog.get().material(ROCKS.get(block)));
        return state.getBlock() instanceof RockBlock rock && rock.shape().isPure()
                ? Optional.of(MaterialCatalog.get().material(rock.rock().material())) : Optional.empty();
    }

    private static List<Map.Entry<Block, String>> of(String rock, Block... blocks) {
        return Stream.of(blocks).map(block -> Map.entry(block, rock)).toList();
    }
}
