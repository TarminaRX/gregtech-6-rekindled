package gregtech.block;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Optional;

/**
 * Translates the original's mining levels into tags.
 *
 * <p>Levels 1 to 3 are stone, iron and diamond, as in old Minecraft versions. Level 4 is netherite. Above that no
 * vanilla tool is good enough, so each level gets its own tag that is off limits for all of them.
 */
public final class ToolLevels {
    public static final int NETHERITE = 4;

    /** What the tools of vanilla materials cannot mine. */
    public static final List<TagKey<Block>> INCORRECT_FOR_VANILLA_TOOLS = List.of(
            BlockTags.INCORRECT_FOR_WOODEN_TOOL, BlockTags.INCORRECT_FOR_GOLD_TOOL,
            BlockTags.INCORRECT_FOR_STONE_TOOL, BlockTags.INCORRECT_FOR_IRON_TOOL,
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL);

    private ToolLevels() {}

    /** The tag for blocks that need this level, or empty if any tool will do. */
    public static Optional<TagKey<Block>> tagOf(int level) {
        return switch (level) {
            case 0 -> Optional.empty();
            case 1 -> Optional.of(BlockTags.NEEDS_STONE_TOOL);
            case 2 -> Optional.of(BlockTags.NEEDS_IRON_TOOL);
            case 3 -> Optional.of(BlockTags.NEEDS_DIAMOND_TOOL);
            case NETHERITE -> Optional.of(Tags.Blocks.NEEDS_NETHERITE_TOOL);
            default -> Optional.of(TagKey.create(Registries.BLOCK, GregTech.id("needs_level_" + level + "_tool")));
        };
    }
}
