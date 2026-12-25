package gregtech.block.tree;

import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/**
 * Half a block of planks, against any of the six sides. Where a side is clicked decides which one it is, like with a
 * wrench. A second one on the inner side makes a whole block.
 */
public final class TreeSlabBlock extends Block {
    /** The side of the block that it fills. */
    public static final DirectionProperty SIDE = BlockStateProperties.FACING;

    private static final VoxelShape[] SHAPES = {
            Block.box(0, 0, 0, 16, 8, 16), Block.box(0, 8, 0, 16, 16, 16),
            Block.box(0, 0, 0, 16, 16, 8), Block.box(0, 0, 8, 16, 16, 16),
            Block.box(0, 0, 0, 8, 16, 16), Block.box(8, 0, 0, 16, 16, 16)};

    private final Supplier<? extends Block> planks;
    private final boolean isFireproof;

    /** @param planks what two of them make */
    public TreeSlabBlock(Supplier<? extends Block> planks, boolean isSoft, boolean isFireproof) {
        super(WoodProperties.of(TreePlanksBlock.HARDNESS / (isSoft ? 4 : 2), TreePlanksBlock.RESISTANCE / 2, isFireproof));
        this.planks = planks;
        this.isFireproof = isFireproof;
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

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos() : context.getClickedPos().relative(face.getOpposite());
        return defaultBlockState().setValue(SIDE, sideFor(face, context.getClickLocation().subtract(Vec3.atLowerCornerOf(clicked))));
    }

    /** The middle of a face puts the slab flat onto it, an edge against that edge, and a corner to the far side. */
    static Direction sideFor(Direction face, Vec3 hit) {
        Direction target = WrenchItem.targetSide(face, hit);
        return target.getAxis() == face.getAxis() ? target.getOpposite() : target;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        BlockState whole = planks.get().defaultBlockState();
        if (!held.is(asItem()) || hit.getDirection() != state.getValue(SIDE).getOpposite()
                || !level.isUnobstructed(null, whole.getCollisionShape(level, pos).move(pos.getX(), pos.getY(), pos.getZ()))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        level.setBlock(pos, whole, Block.UPDATE_ALL);
        SoundType sound = whole.getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        held.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : TreePlanksBlock.FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : TreePlanksBlock.FIRE_SPREAD_SPEED;
    }
}
