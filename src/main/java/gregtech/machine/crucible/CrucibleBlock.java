package gregtech.machine.crucible;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.registry.GTCrucibles;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * A pot that melts and mixes whatever falls into it, as long as something heats it. It has no screen: solid content is
 * taken out by clicking the top, and molten content by placing a mold or faucet next to it, or with a bucket.
 */
public final class CrucibleBlock extends FoundryBlock implements EntityBlock, MetalSource, MetalReceiver {
    /** Whether it is about to melt itself. It glows as a warning. */
    public static final BooleanProperty OVERHEATING = BooleanProperty.create("overheating");

    /** Slightly smaller than the block, so that whoever leans against a hot crucible gets burnt. */
    static final VoxelShape WALLS = Shapes.or(
            box(1, 1, 1, 15, 2, 15), box(1, 1, 1, 2, 15, 15), box(14, 1, 1, 15, 15, 15),
            box(1, 1, 1, 15, 15, 2), box(1, 1, 14, 15, 15, 15));
    private static final int FULL_HARDNESS_FACTOR = 100;

    public CrucibleBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties.of().requiresCorrectToolForDrops());
        registerDefaultState(defaultBlockState().setValue(OVERHEATING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OVERHEATING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrucibleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return serverTicker(level, type, GTCrucibles.CRUCIBLE_ENTITY.get(),
                (tickLevel, pos, tickState, crucible) -> crucible.tick(tickLevel, pos));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible) crucible.takeTemperatureOfSurroundings();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return WALLS;
    }

    /** A crucible with something in it is hard to take away by accident. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float progress = super.getDestroyProgress(state, player, level, pos);
        boolean full = level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible && crucible.displayedLevel() > 0;
        return full ? progress / FULL_HARDNESS_FACTOR : progress;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide && !player.hasInfiniteMaterials()
                && level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible && crucible.isTooHotToMove()) {
            return crucible.spill(level, pos);
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible) crucible.dropItem();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible) crucible.touch(entity);
    }

    @Override
    public boolean pour(Level level, BlockPos pos, Direction side, MetalTaker taker, Set<BlockPos> visited) {
        return level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible && crucible.pourInto(taker);
    }

    @Override
    public long catchMetal(Level level, BlockPos pos, Material material, long available, long temperature) {
        return level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible ? crucible.fill(material, available, temperature) : 0;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CrucibleBlockEntity crucible)) return 0;
        if (tool == ToolTypes.THERMOMETER) {
            ToolTarget.tell(context, crucible.isTooHotToMove() ? "temperature.too_hot_to_move" : "temperature", crucible.process().temperature());
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.SHOVEL || context.getClickedFace() != Direction.UP || context.getPlayer() == null) return 0;
        return new CrucibleScooping(crucible, context.getPlayer()).withShovel();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible) {
            if (!new CrucibleScooping(crucible, player).byHand(hand)) new CrucibleFluids(crucible, player).useContainer(hand);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return hit.getDirection() == Direction.UP ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }
}
