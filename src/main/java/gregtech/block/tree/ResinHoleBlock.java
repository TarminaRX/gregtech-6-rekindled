package gregtech.block.tree;

import com.mojang.serialization.MapCodec;
import gregtech.fluid.FluidContainers;
import gregtech.fluid.FluidContainers.Filled;
import gregtech.registry.GTTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Optional;

/** A log with a {@link TreeHole}. A click on the hole takes its resin, or fills a container with its sap. */
public final class ResinHoleBlock extends BaseEntityBlock {
    /** The side with the hole. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty HAS_RESIN = BooleanProperty.create("has_resin");

    private static final MapCodec<ResinHoleBlock> CODEC = simpleCodec(properties -> new ResinHoleBlock(TreeHole.RUBBER));
    private static final float HARDNESS = 1;
    private static final int FLAMMABILITY = 300;

    private final TreeHole kind;

    public ResinHoleBlock(TreeHole kind) {
        super(WoodProperties.of(HARDNESS, TreeLogBlock.RESISTANCE));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HAS_RESIN, false));
    }

    public TreeHole kind() {
        return kind;
    }

    static boolean hasResinAt(BlockState state, Direction side) {
        return state.getValue(HAS_RESIN) && state.getValue(FACING) == side;
    }

    @Override
    protected MapCodec<ResinHoleBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_RESIN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING) || held.getItem() instanceof BlockItem) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && hasResinAt(state, hit.getDirection())) {
            Optional<Filled> filled = FluidContainers.fill(held, kind.sap());
            ItemStack resin = kind.resin();
            // A container that takes less than all of it still empties the hole.
            if (!resin.isEmpty() || filled.isPresent()) {
                level.setBlock(pos, state.setValue(HAS_RESIN, false), Block.UPDATE_ALL);
                if (!resin.isEmpty()) player.getInventory().placeItemBackInInventory(resin);
                filled.ifPresent(full -> FluidContainers.replaceHeld(player, hand, full.container()));
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ResinHoleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, GTTrees.RESIN_HOLE_ENTITY.get(), (at, pos, current, hole) -> hole.tick(at, pos, current));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return GTTrees.get(kind.tree()).log().toStack();
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }
}
