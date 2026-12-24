package gregtech.block;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Translates the original's mining levels into tags.
 *
 * <p>Levels 1 to 3 are stone, iron and diamond, as in old Minecraft versions. Level 4 is netherite. Above that no
 * vanilla tool is good enough, so each level gets its own tag that is off limits for all of them.
 */
public final class ToolLevels {
    public static final int NETHERITE = 4;
    /** No material of the original has a higher tool quality. */
    private static final int HIGHEST = 15;

    private static final List<TagKey<Block>> TAGS =
            IntStream.rangeClosed(1, HIGHEST).mapToObj(ToolLevels::createTag).toList();

    /** What the tools of vanilla materials cannot mine. */
    public static final List<TagKey<Block>> INCORRECT_FOR_VANILLA_TOOLS = List.of(
            BlockTags.INCORRECT_FOR_WOODEN_TOOL, BlockTags.INCORRECT_FOR_GOLD_TOOL,
            BlockTags.INCORRECT_FOR_STONE_TOOL, BlockTags.INCORRECT_FOR_IRON_TOOL,
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL);

    private ToolLevels() {}

    /** The tag for blocks that need this level, or empty if any tool will do. */
    public static Optional<TagKey<Block>> tagOf(int level) {
        return level == 0 ? Optional.empty() : Optional.of(TAGS.get(level - 1));
    }

    /** The level that a tool needs for this block, or 0 if any tool will do. */
    public static int requiredBy(BlockState state) {
        for (int level = HIGHEST; level > 0; level--) {
            if (state.is(TAGS.get(level - 1))) return level;
        }
        return 0;
    }

    private static TagKey<Block> createTag(int level) {
        return switch (level) {
            case 1 -> BlockTags.NEEDS_STONE_TOOL;
            case 2 -> BlockTags.NEEDS_IRON_TOOL;
            case 3 -> BlockTags.NEEDS_DIAMOND_TOOL;
            case NETHERITE -> Tags.Blocks.NEEDS_NETHERITE_TOOL;
            default -> TagKey.create(Registries.BLOCK, GregTech.id("needs_level_" + level + "_tool"));
        };
    }
}
