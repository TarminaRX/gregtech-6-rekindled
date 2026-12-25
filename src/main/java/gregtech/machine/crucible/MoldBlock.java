package gregtech.machine.crucible;

import gregtech.machine.MachineDefinition;
import gregtech.machine.melting.MoldShapes;
import gregtech.material.Material;
import gregtech.registry.GTCrucibles;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A flat mold next to a crucible. A chisel carves its shape, a click on the top lets metal flow in, and another click
 * takes the finished piece out.
 */
public final class MoldBlock extends FoundryBlock implements EntityBlock, MetalReceiver {
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 3, 16);
    /** Lower than it looks, so that whoever steps on it touches the metal. */
    private static final VoxelShape COLLISION_SHAPE = box(2, 0, 2, 14, 2, 14);
    /** The rim around the squares. */
    private static final double RIM = 2 / 16.0;
    private static final int LIGHT_BLOCKED = 3;

    /** Unlike a crucible, it can be picked up without a tool. */
    public MoldBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties.of());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MoldBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return serverTicker(level, type, GTCrucibles.MOLD_ENTITY.get(),
                (tickLevel, pos, tickState, mold) -> mold.tick(tickLevel, pos));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof MoldBlockEntity mold) mold.takeTemperatureOfSurroundings();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MoldBlockEntity mold) mold.dropItem();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MoldBlockEntity mold) mold.touch(entity);
    }

    @Override
    public long catchMetal(Level level, BlockPos pos, Material material, long available, long temperature) {
        return level.getBlockEntity(pos) instanceof MoldBlockEntity mold ? mold.fill(material, available, temperature) : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof MoldBlockEntity mold) mold.onNeighbourChanged();
    }

    /** A chisel carves the square it hits. A wrench or screwdriver turns the whole pattern. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof MoldBlockEntity mold)) return 0;
        if (tool == ToolTypes.WRENCH || tool == ToolTypes.SCREWDRIVER) {
            mold.setShape(MoldShapes.rotate(mold.shape()));
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.PINCERS) return mold.giveCastingTo(context.getPlayer(), context.getHand()) ? 1000 : 0;
        if (tool == ToolTypes.THERMOMETER) return ToolTarget.tellTemperature(context, mold.temperature());
        if (tool == ToolTypes.MAGNIFYING_GLASS) return mold.inspect(context);
        if (tool == ToolTypes.SOFT_HAMMER) return mold.useSoftHammer(context);
        if (tool == ToolTypes.MONKEY_WRENCH) return mold.useMonkeyWrench(context);
        if (tool != ToolTypes.CHISEL || !mold.isEmpty()) return 0;
        Vec3 hit = context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos()));
        if (isOnRim(hit.x) || isOnRim(hit.z)) return 0;
        int square = MoldShapes.square(squareAt(hit.x), squareAt(hit.z));
        if ((mold.shape() & square) != 0) return 0;
        mold.setShape(mold.shape() | square);
        return Hammerable.NORMAL_EFFORT;
    }

    private static boolean isOnRim(double position) {
        return position <= RIM || position >= 1 - RIM;
    }

    private static int squareAt(double position) {
        return (int) (MoldShapes.SQUARES_PER_SIDE * (position - RIM) / (1 - 2 * RIM));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() == Direction.DOWN) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MoldBlockEntity mold
                && !mold.giveCastingTo(player, hand) && hit.getDirection() == Direction.UP) {
            fillFromClickedSide(level, pos, mold, hit);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Near an edge of the top, the metal comes from there. In the middle it comes from the first crucible around. */
    private static void fillFromClickedSide(Level level, BlockPos pos, MoldBlockEntity mold, BlockHitResult hit) {
        Direction side = WrenchItem.targetSide(Direction.UP, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (side.getAxis().isHorizontal()) {
            MetalSource.pourFrom(level, pos, side, mold);
            return;
        }
        for (Direction candidate : CrossingBlock.SIDES) {
            if (MetalSource.isSource(level, pos.relative(candidate))) {
                MetalSource.pourFrom(level, pos, candidate, mold);
                return;
            }
        }
    }
}
