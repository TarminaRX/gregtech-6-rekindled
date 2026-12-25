package gregtech.block.anvil;

import gregtech.recipe.AnvilRecipes;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.viewer.RecipeViewerLinks;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.DeferredSoundType;

import java.util.Optional;

/** An anvil to hammer things on. Clicking its top places and takes items, and a hard hammer works on them. */
public final class AnvilBlock extends Block implements EntityBlock, Hammerable, Turnable, ToolTarget {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape LONG_IN_X = box(0, 0, 4, 16, 12, 12);
    private static final VoxelShape LONG_IN_Z = box(4, 0, 0, 12, 12, 16);
    /** Clicks on the foot open the recipe viewer. */
    private static final double FOOT_HEIGHT = 4 / 16.0;
    private static final int LIGHT_BLOCKED = 3;

    /** Metal that lands with the sound of a vanilla anvil. */
    private static final SoundType HEAVY_METAL = new DeferredSoundType(1, 1,
            () -> SoundEvents.METAL_BREAK, () -> SoundEvents.METAL_STEP, () -> SoundEvents.ANVIL_PLACE,
            () -> SoundEvents.METAL_HIT, () -> SoundEvents.METAL_FALL);

    private final AnvilType type;

    public AnvilBlock(AnvilType type) {
        super(BlockBehaviour.Properties.of().strength(1, 6).noOcclusion().sound(soundOf(type)));
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    private static SoundType soundOf(AnvilType type) {
        if (type.isWood()) return SoundType.WOOD;
        return type.isStone() ? SoundType.STONE : HEAVY_METAL;
    }

    public AnvilType type() {
        return type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isLongInX(state) ? LONG_IN_X : LONG_IN_Z;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnvilBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) anvil.dropItems();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        Vec3 location = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        if (level.isClientSide && location.y < FOOT_HEIGHT) RecipeViewerLinks.open(AnvilRecipes.HAMMER.settings().name());
        if (!level.isClientSide && location.y >= FOOT_HEIGHT
                && level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) {
            int slot = positionAlongAnvil(state, location) < 0.5 ? 0 : 1;
            new AnvilClick(anvil, player, held).perform(hit.getDirection() == Direction.UP, slot);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long hammer(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) || context.getPlayer() == null) return 0;
        Vec3 location = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        return recipesFor(level.getBlockState(pos), context.getClickedFace(), location)
                .map(recipes -> new AnvilHammering(anvil, context.getPlayer()).perform(recipes))
                .orElse(0L);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof AnvilBlockEntity anvil)) return 0;
        ToolTarget.tell(context, "anvil.durability", String.format("%,d", Math.ceilDiv(anvil.durability(), Hammerable.NORMAL_EFFORT)));
        return LOOKING;
    }

    /**
     * The top is for hammering and the sides bend. One end of the anvil is thin and bends narrowly, the other one is
     * thick.
     */
    private static Optional<RecipeMap> recipesFor(BlockState state, Direction face, Vec3 location) {
        if (face == Direction.UP) return Optional.of(AnvilRecipes.HAMMER);
        if (face == Direction.DOWN) return Optional.empty();
        boolean firstHalf = positionAlongAnvil(state, location) < 0.5;
        boolean thinEndFirst = state.getValue(FACING).getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        return Optional.of(firstHalf == thinEndFirst ? AnvilRecipes.BEND_SMALL : AnvilRecipes.BEND_BIG);
    }

    /** From 0 to 1, measured along the long side. The first slot is on the lower half. */
    private static double positionAlongAnvil(BlockState state, Vec3 location) {
        return isLongInX(state) ? location.x : location.z;
    }

    public static boolean isLongInX(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z;
    }
}
