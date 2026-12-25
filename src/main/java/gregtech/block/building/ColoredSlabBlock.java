package gregtech.block.building;

import gregtech.registry.GTBuildingBlocks;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Half of a {@link ColoredBlock}, against any of the six sides. A second one on the inner side makes it whole. */
public final class ColoredSlabBlock extends ColoredBlock {
    /** The side of the block that it fills. */
    public static final DirectionProperty SIDE = BlockStateProperties.FACING;

    private static final VoxelShape[] SHAPES = {
            Block.box(0, 0, 0, 16, 8, 16), Block.box(0, 8, 0, 16, 16, 16),
            Block.box(0, 0, 0, 16, 16, 8), Block.box(0, 0, 8, 16, 16, 16),
            Block.box(0, 0, 0, 8, 16, 16), Block.box(8, 0, 0, 16, 16, 16)};

    public ColoredSlabBlock(BuildingKind kind, DyeColor color) {
        super(kind, color, true);
        registerDefaultState(defaultBlockState().setValue(SIDE, Direction.DOWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SIDE).get3DDataValue()];
    }

    /** Asked before the block knows its kind. Glass does not block light anyway. */
    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected BlockState turnInto(BlockState state, BuildingKind other) {
        return GTBuildingBlocks.slab(other, color()).get().defaultBlockState().setValue(SIDE, state.getValue(SIDE));
    }

    @Override
    protected boolean isWhole() {
        return false;
    }

    @Override
    protected boolean liesFlat(BlockState state) {
        return state.getValue(SIDE) == Direction.DOWN;
    }

    @Override
    protected Direction filledSide(BlockState state) {
        return state.getValue(SIDE);
    }

    /** The middle of a face puts the slab flat onto it, an edge against that edge, and a corner to the far side. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos() : context.getClickedPos().relative(face.getOpposite());
        Direction target = WrenchItem.targetSide(face, context.getClickLocation().subtract(Vec3.atLowerCornerOf(clicked)));
        return defaultBlockState().setValue(SIDE, target.getAxis() == face.getAxis() ? target.getOpposite() : target);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        BlockState whole = GTBuildingBlocks.block(kind(), color()).get().defaultBlockState();
        if (!held.is(asItem()) || hit.getDirection() != state.getValue(SIDE).getOpposite()
                || !level.isUnobstructed(null, whole.getCollisionShape(level, pos).move(pos.getX(), pos.getY(), pos.getZ()))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        level.setBlock(pos, whole, UPDATE_ALL);
        SoundType sound = whole.getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        held.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(SIDE, rotation.rotate(state.getValue(SIDE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(SIDE)));
    }
}
