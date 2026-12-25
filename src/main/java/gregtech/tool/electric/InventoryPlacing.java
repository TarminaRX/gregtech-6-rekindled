package gregtech.tool.electric;

import gregtech.block.ToolLevels;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

import java.util.function.Predicate;

/** Lets tools put down something from the inventory, so that nobody has to change what they hold. */
final class InventoryPlacing {
    /** Nobody would waste obsidian on a leak. */
    private static final int TOO_HARD = 3;

    private InventoryPlacing() {}

    /** Next to a liquid or in it. */
    static boolean plugLeak(UseOnContext context) {
        BlockPos hole = context.getClickedPos().relative(context.getClickedFace());
        for (Direction side : Direction.values()) {
            if (isLiquid(context.getLevel(), hole.relative(side))) return placeFirst(context, InventoryPlacing::isRubble);
        }
        return false;
    }

    static boolean placeTorch(UseOnContext context) {
        if (isLiquid(context.getLevel(), context.getClickedPos().relative(context.getClickedFace()))) return false;
        return placeFirst(context, stack -> Block.byItem(stack.getItem()) instanceof BaseTorchBlock torch && !(torch instanceof RedstoneTorchBlock));
    }

    static boolean plantSapling(UseOnContext context) {
        return context.getClickedFace() == Direction.UP && placeFirst(context, stack -> stack.is(ItemTags.SAPLINGS));
    }

    /** Not on wood and plants, which these tools are meant for. */
    static boolean placeWorkbench(UseOnContext context) {
        BlockState ground = context.getLevel().getBlockState(context.getClickedPos());
        if (ground.is(BlockTags.MINEABLE_WITH_AXE) || ground.is(BlockTags.LEAVES) || ground.is(ToolTypes.SOFT_PLANTS) || ground.is(Blocks.CACTUS)) return false;
        return placeFirst(context, stack -> stack.is(Tags.Items.PLAYER_WORKSTATIONS_CRAFTING_TABLES));
    }

    /** Looks from the last slot to the first, and only ever tries one stack. */
    private static boolean placeFirst(UseOnContext context, Predicate<ItemStack> isWanted) {
        Player player = context.getPlayer();
        NonNullList<ItemStack> slots = player.getInventory().items;
        for (int slot = slots.size() - 1; slot >= 0; slot--) {
            ItemStack stack = slots.get(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem) || !isWanted.test(stack)) continue;
            BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
            return stack.useOn(new UseOnContext(context.getLevel(), player, context.getHand(), stack, hit)).consumesAction();
        }
        return false;
    }

    /** What is usually dug up: whole blocks of plain rock, dirt, sand and clay, but nothing of any value. */
    private static boolean isRubble(ItemStack stack) {
        BlockState state = Block.byItem(stack.getItem()).defaultBlockState();
        if (!state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) || state.getBlock() instanceof EntityBlock) return false;
        if (state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0 || ToolLevels.requiredBy(state) >= TOO_HARD) return false;
        if (state.is(ElectricToolItem.INFESTED) || state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.STORAGE_BLOCKS)) return false;
        if (stack.is(Tags.Items.ORES) || stack.is(Tags.Items.STORAGE_BLOCKS) || MaterialItemLookup.contentOf(stack).filter(
                content -> content.form().name().startsWith("ore") || content.form().name().startsWith("block")).isPresent()) return false;
        // Grass is no dirt to the original.
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM)) return false;
        return state.instrument() == NoteBlockInstrument.BASEDRUM || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(Tags.Blocks.GRAVELS) || state.is(Blocks.CLAY);
    }

    private static boolean isLiquid(Level level, BlockPos pos) {
        return level.getBlockState(pos).liquid();
    }
}
