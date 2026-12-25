package gregtech.food.sandwich;

import com.mojang.serialization.MapCodec;
import gregtech.registry.GTFood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/** Toast that players put one ingredient after another on. */
public final class SandwichBlock extends BaseEntityBlock {
    private static final MapCodec<SandwichBlock> CODEC = simpleCodec(properties -> new SandwichBlock());
    /** By their height, starting with one sixteenth. */
    private static final List<VoxelShape> SHAPES = IntStream.rangeClosed(1, Sandwich.MOST).mapToObj(height -> Block.box(1, 0, 1, 15, height, 15)).toList();

    public SandwichBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).sound(SoundType.WOOL).strength(0.25F, 0).noOcclusion().dynamicShape()
                .pushReaction(PushReaction.BLOCK).isRedstoneConductor((state, level, pos) -> false).noLootTable());
    }

    @Override
    protected MapCodec<SandwichBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SandwichBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    private static @Nullable Sandwich at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SandwichBlockEntity entity ? entity.sandwich() : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Sandwich sandwich = at(level, pos);
        return SHAPES.get(sandwich == null ? 0 : sandwich.height() - 1);
    }

    /** Whether it can be put down. Afterwards nobody takes care of the ground. */
    static boolean hasGround(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return hasGround(context.getLevel(), context.getClickedPos()) ? defaultBlockState() : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SandwichBlockEntity entity) {
            ItemStack container = held.getCraftingRemainingItem();
            int used = entity.add(held);
            if (used > 0) {
                held.consume(used, player);
                if (!container.isEmpty() && !player.hasInfiniteMaterials()) give(player, container.copyWithCount(container.getCount() * used));
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof SandwichBlockEntity entity)) return List.of();
        Sandwich sandwich = entity.sandwich();
        if (sandwich.isPlain()) return sandwich.ingredients();
        return List.of(asItem(sandwich, sandwich.count()));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        Sandwich sandwich = at(level, pos);
        return asItem(sandwich == null ? Sandwich.ordinary() : sandwich, 1);
    }

    private static ItemStack asItem(Sandwich sandwich, int count) {
        ItemStack stack = GTFood.SANDWICH_BLOCK.toStack(count);
        stack.set(GTFood.SANDWICH, sandwich.single());
        return stack;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        Sandwich sandwich = at(level, pos);
        return sandwich == null ? 0 : sandwich.signal();
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        Sandwich sandwich = at(level, pos);
        return sandwich != null && sandwich.isPowered() ? sandwich.signal() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        boolean isGone = !state.is(newState.getBlock());
        Sandwich sandwich = at(level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (isGone && sandwich != null && sandwich.isPowered()) {
            for (Direction side : Direction.values()) level.updateNeighborsAt(pos.relative(side), this);
        }
    }
}
