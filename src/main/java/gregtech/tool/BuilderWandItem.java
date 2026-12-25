package gregtech.tool;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Puts a second layer onto a wall or floor, with blocks of the same kind from the inventory. */
public final class BuilderWandItem extends MaterialToolItem {
    private static final long WEAR_PER_BLOCK = 1;

    public BuilderWandItem() {
        super(ToolTypes.BUILDER_WAND);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack wand = context.getItemInHand();
        BlockPos center = context.getClickedPos();
        BlockState wall = level.getBlockState(center);
        if (level.isClientSide || player == null || wall.getBlock() instanceof EntityBlock) return InteractionResult.PASS;

        int reach = headQuality(wand) + 1;
        Axis axis = context.getClickedFace().getAxis();
        int x = axis == Axis.X ? 0 : reach;
        int y = axis == Axis.Y ? 0 : reach;
        int z = axis == Axis.Z ? 0 : reach;
        boolean hasPlaced = false;
        for (BlockPos next : BlockPos.betweenClosed(center.offset(-x, -y, -z), center.offset(x, y, z))) {
            if (wand.isEmpty()) break;
            if (level.isLoaded(next) && level.getBlockState(next) == wall && placeAt(context, player, wall, next.immutable())) {
                ToolWear.addAndBreak(wand, WEAR_PER_BLOCK, player);
                hasPlaced = true;
            }
        }
        return hasPlaced ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static boolean placeAt(UseOnContext context, Player player, BlockState wall, BlockPos pos) {
        Direction face = context.getClickedFace();
        BlockPos target = pos.relative(face);
        if (!player.mayUseItemAt(pos, face, context.getItemInHand()) || !player.mayUseItemAt(target, face, context.getItemInHand())) return false;
        var slots = player.getInventory().items;
        for (int slot = slots.size() - 1; slot >= 0; slot--) {
            ItemStack stack = slots.get(slot);
            if (!(stack.getItem() instanceof BlockItem item) || item.getBlock() != wall.getBlock()) continue;
            Vec3 hit = context.getClickLocation().add(Vec3.atLowerCornerOf(pos.subtract(context.getClickedPos())));
            return stack.useOn(new UseOnContext(context.getLevel(), player, context.getHand(), stack, new BlockHitResult(hit, face, pos, context.isInside())))
                    .consumesAction();
        }
        return false;
    }
}
