package gregtech.tool;

import gregtech.machine.crucible.ItemContents;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * What a hard hammer finds out by knocking on rock: what an ore is, or what lies behind and around a stone. As
 * {@code ToolCompat.prospectStone} of the original, whose messages were never translated.
 */
public final class Prospecting {
    /** The work of knocking on rock, and of looking at an ore. */
    static final long ON_ROCK = Hammerable.NORMAL_EFFORT;
    static final long ON_ORE = 100;
    private static final int MOST = 20;
    private static final int LEVELS_ON_TOP = 4;
    /** Within so many blocks, a change of rock is worth telling. */
    private static final int SAME_ROCK = 4;
    private static final String ORE = "PREFIX.ORE";
    private static final List<String> TRACES = List.of("PREFIX.STANDARD_ORE", "PREFIX.DENSE_ORE");

    private Prospecting() {}

    /**
     * Called on the server, with a player.
     *
     * @param level the mining level of the hammer
     * @return the effort, compared to {@link Hammerable#NORMAL_EFFORT}, or 0 if there was nothing to prospect
     */
    static long prospect(UseOnContext context, int level) {
        ServerLevel world = (ServerLevel) context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = world.getBlockState(pos);
        Optional<Content> ore = contentOf(state).filter(content -> content.form().hasTag(ORE));
        if (ore.isPresent()) {
            tell(context, ore.get().material().displayName() + " Ore!");
            return ON_ORE;
        }
        if (!isRock(state)) return 0;
        List<String> messages = new ArrayList<>();
        int reach = Mth.clamp(level + LEVELS_ON_TOP, 1, MOST);
        lookBehind(world, pos, state, context.getClickedFace(), reach, messages);
        searchAround(world, pos, context.getClickedFace(), reach, messages);
        if (messages.isEmpty()) messages.add("No traces of Ore found");
        messages.forEach(message -> tell(context, message));
        return ON_ROCK;
    }

    private static boolean isRock(BlockState state) {
        return !state.is(Blocks.OBSIDIAN) && (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(Blocks.END_STONE));
    }

    /** Walks into the rock, away from the side that was hit. */
    private static void lookBehind(ServerLevel world, BlockPos start, BlockState rock, Direction side, int reach, List<String> messages) {
        BlockPos.MutableBlockPos pos = start.mutable();
        for (int i = 0; i < reach; i++) {
            pos.move(side.getOpposite());
            BlockState state = world.getBlockState(pos);
            if (state.is(Blocks.LAVA)) {
                messages.add("There is Lava behind this Rock");
                return;
            }
            if (state.getBlock() instanceof LiquidBlock) {
                messages.add("There is a Fluid behind this Rock");
                return;
            }
            if (state.is(ToolTypes.INFESTED) || state.getCollisionShape(world, pos).isEmpty()) {
                messages.add("There is an Air Pocket behind this Rock");
                return;
            }
            if (i < SAME_ROCK && !state.is(rock.getBlock())) {
                messages.add("Material is changing behind this Rock");
                return;
            }
        }
    }

    /** Looks at random places in a cube around the rock, always the same ones for the same rock and side. */
    private static void searchAround(ServerLevel world, BlockPos center, Direction side, int reach, List<String> messages) {
        Random random = new Random(center.getX() ^ center.getY() ^ center.getZ() ^ side.get3DDataValue());
        int width = 1 + 2 * reach;
        for (int i = 0; i < reach * reach; i++) {
            BlockPos pos = center.offset(-reach + random.nextInt(width), -reach + random.nextInt(width), -reach + random.nextInt(width));
            BlockState state = world.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.OBSIDIAN)) continue;
            Optional<Content> ore = contentOf(state).filter(content -> TRACES.stream().anyMatch(content.form()::hasTag));
            if (ore.isPresent()) {
                messages.add("Found traces of " + ore.get().material().displayName());
                return;
            }
        }
    }

    private static Optional<Content> contentOf(BlockState state) {
        ItemStack stack = new ItemStack(state.getBlock());
        return stack.isEmpty() ? Optional.empty() : ItemContents.formOf(stack);
    }

    private static void tell(UseOnContext context, String message) {
        ToolTarget.tell(context, Component.literal(message));
    }
}
