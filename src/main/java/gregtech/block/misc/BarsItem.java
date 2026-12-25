package gregtech.block.misc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Puts bars on the edge that was clicked, first on bars that are there already, unless somebody sneaks. */
public final class BarsItem extends BlockItem {
    private static final double MIDDLE = 0.5;

    public BarsItem(BarsBlock block) {
        super(block, new Properties());
    }

    /** Goes before the block's own reaction, as in the original. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || stack.isEmpty()) return InteractionResult.PASS;
        Direction face = context.getClickedFace();
        BlockPos clicked = context.getClickedPos();
        Vec3 hit = context.getClickLocation().subtract(Vec3.atLowerCornerOf(clicked));
        if (!context.isSecondaryUseActive()) {
            for (BlockPos pos : new BlockPos[] {clicked, clicked.relative(face)}) {
                if (!player.mayUseItemAt(pos, face, stack)) return InteractionResult.PASS;
                BlockState state = context.getLevel().getBlockState(pos);
                if (!state.is(getBlock())) continue;
                Direction side = nextSide(state, face, hit);
                if (side != null) return put(context, pos, state.setValue(BarsBlock.propertyOf(side), true));
                if (BarsBlock.sidesOf(state).size() < BarsBlock.SIDES.size()) return InteractionResult.PASS;
            }
        }
        BlockPlaceContext place = new BlockPlaceContext(context);
        BlockPos pos = place.getClickedPos();
        if (!place.canPlace() || !player.mayUseItemAt(pos, face, stack)) return InteractionResult.PASS;
        Direction side = face.getAxis().isHorizontal() ? besideWall(face, hit) : nearestSide(hit);
        return put(context, pos, getBlock().defaultBlockState().setValue(BarsBlock.propertyOf(side), true));
    }

    /** All of it happens in {@link #onItemUseFirst}. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        return InteractionResult.PASS;
    }

    /** The side that a click adds to bars, or null if it is there already. */
    static @Nullable Direction nextSide(BlockState bars, Direction face, Vec3 hit) {
        List<Direction> there = BarsBlock.sidesOf(bars);
        List<Direction> missing = BarsBlock.SIDES.stream().filter(side -> !there.contains(side)).toList();
        if (missing.isEmpty()) return null;
        boolean isWall = face.getAxis().isHorizontal();
        Direction side = missing.size() == 1 ? missing.getFirst() : nearestSide(hit);
        if (there.contains(side) || isWall) side = besideWall(face, hit);
        if (there.contains(side) && isWall) side = face;
        return there.contains(side) ? null : side;
    }

    /** One of the two edges next to the side that was clicked. */
    private static Direction besideWall(Direction face, Vec3 hit) {
        if (face.getAxis() == Direction.Axis.X) return hit.z < MIDDLE ? Direction.NORTH : Direction.SOUTH;
        return hit.x < MIDDLE ? Direction.WEST : Direction.EAST;
    }

    private static Direction nearestSide(Vec3 hit) {
        if (hit.x < hit.z) return hit.x + hit.z < 1 ? Direction.WEST : Direction.SOUTH;
        return hit.x + hit.z < 1 ? Direction.NORTH : Direction.EAST;
    }

    private InteractionResult put(UseOnContext context, BlockPos pos, BlockState state) {
        Level level = context.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return InteractionResult.PASS;
        if (EventHooks.onBlockPlace(context.getPlayer(), before, context.getClickedFace())) {
            before.restore();
            return InteractionResult.FAIL;
        }
        SoundType sound = state.getSoundType(level, pos, context.getPlayer());
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.SUCCESS;
    }
}
