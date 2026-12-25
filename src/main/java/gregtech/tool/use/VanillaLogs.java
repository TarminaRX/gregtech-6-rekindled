package gregtech.tool.use;

import gregtech.GregTech;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.use.VanillaTools.Reaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Blades peel the logs of vanilla into the beams of this mod, as they peel its own trees. Logs of other trees become
 * beams of plain wood, and the stems of the nether, which have no bark, are stripped as in the original's support for
 * a mod that added them.
 */
final class VanillaLogs {
    static final long PEELING_WITH_AXE = 500;
    static final long PEELING = 1_000;

    private static final Map<Block, Block> STEMS = Map.of(
            Blocks.CRIMSON_STEM, Blocks.STRIPPED_CRIMSON_STEM, Blocks.CRIMSON_HYPHAE, Blocks.STRIPPED_CRIMSON_HYPHAE,
            Blocks.WARPED_STEM, Blocks.STRIPPED_WARPED_STEM, Blocks.WARPED_HYPHAE, Blocks.STRIPPED_WARPED_HYPHAE);
    private static final String[] OLD_TREES = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
    private static final String ANY_OTHER = "wood";

    private VanillaLogs() {}

    static @Nullable Reaction peel(OldTool tool, UseOnContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        long effort = tool == OldTool.AXE ? PEELING_WITH_AXE : PEELING;
        Block stripped = STEMS.get(state.getBlock());
        if (stripped != null) {
            BlockState result = stripped.withPropertiesOf(state);
            return new Reaction(effort, () -> level.setBlock(pos, result, Block.UPDATE_ALL));
        }
        BlockState beam = beamOf(state);
        if (beam == null) return null;
        return new Reaction(effort, () -> {
            level.setBlock(pos, beam, Block.UPDATE_ALL);
            give(context, MaterialItemLookup.stack("dust", MaterialCatalog.get().material("Bark"), 1));
        });
    }

    /** What is left of a log of vanilla or of another mod without its bark, or null if it is no such log. */
    static @Nullable BlockState beamOf(BlockState state) {
        if (!state.is(BlockTags.LOGS) || state.is(Tags.Blocks.STRIPPED_LOGS) || state.is(Tags.Blocks.STRIPPED_WOODS)
                || !state.hasProperty(BlockStateProperties.AXIS)) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id.getNamespace().equals(GregTech.MOD_ID)) return null;
        boolean barkAllAround = id.getPath().endsWith("_wood");
        String tree = ANY_OTHER;
        if (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
            for (String old : OLD_TREES) if (id.getPath().equals(old + "_log") || id.getPath().equals(old + "_wood")) tree = old;
        }
        String name = tree;
        return GTWoods.beams().stream().filter(beam -> !beam.isFireproof() && beam.name().equals(name)).findFirst()
                .map(beam -> beam.block().get().defaultBlockState()
                        .setValue(BlockStateProperties.AXIS, state.getValue(BlockStateProperties.AXIS))
                        .setValue(TreeBeamBlock.SEAMLESS, barkAllAround))
                .orElse(null);
    }

    private static void give(UseOnContext context, ItemStack bark) {
        Player player = context.getPlayer();
        if (bark.isEmpty()) return;
        if (player == null || !player.getInventory().add(bark)) {
            Direction side = context.getClickedFace();
            Block.popResource(context.getLevel(), context.getClickedPos().relative(side), bark);
        }
    }
}
