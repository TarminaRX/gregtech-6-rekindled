package gregtech.block.plant;

import com.mojang.serialization.MapCodec;
import gregtech.block.litter.LitterBlock;
import gregtech.registry.GTBushes;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * A bush with berries. It needs soil, but around its middle it can have twigs that hang in the air and bear as well.
 *
 * <p>{@link BerryBushBlockEntity} knows what grows on it.
 */
public final class BerryBushBlock extends BaseEntityBlock implements ToolTarget {
    public static final EnumProperty<BushPart> PART = EnumProperty.create("part", BushPart.class);
    /** 3 is ripe. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, Berry.RIPE);

    private static final int FLAMMABILITY = 300;
    private static final Map<BushPart, VoxelShape> SHAPES = shapes(4);
    private static final Map<BushPart, VoxelShape> COLLISIONS = shapes(2);

    public BerryBushBlock(float hardness) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(hardness, 0.2F).sound(SoundType.GRASS)
                .noOcclusion().isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
                .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false).pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(PART, BushPart.MIDDLE).setValue(STAGE, 0));
    }

    private static Map<BushPart, VoxelShape> shapes(int depth) {
        Map<BushPart, VoxelShape> shapes = new EnumMap<>(BushPart.class);
        int far = 16 - depth;
        shapes.put(BushPart.MIDDLE, Shapes.block());
        shapes.put(BushPart.DOWN, box(2, 0, 2, 14, depth, 14));
        shapes.put(BushPart.UP, box(2, far, 2, 14, 16, 14));
        shapes.put(BushPart.NORTH, box(2, 2, 0, 14, 14, depth));
        shapes.put(BushPart.SOUTH, box(2, 2, far, 14, 14, 16));
        shapes.put(BushPart.WEST, box(0, 2, 2, depth, 14, 14));
        shapes.put(BushPart.EAST, box(far, 2, 2, 16, 14, 14));
        return shapes;
    }

    @Override
    protected MapCodec<BerryBushBlock> codec() {
        return MapCodec.unit(this);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, STAGE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BerryBushBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTBushes.BUSH_ENTITY.get(), (world, pos, current, bush) -> bush.tick(world));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISIONS.get(state.getValue(PART));
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(PART) == BushPart.MIDDLE ? 1 : 0;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(PART) != BushPart.MIDDLE;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    /** Wherever a dandelion grows, even if a pot is needed for that. */
    public static boolean canGrowOn(LevelReader level, BlockPos ground) {
        return level.getBlockState(ground).is(GTBushes.PLANTABLE_GREENS) || Blocks.DANDELION.defaultBlockState().canSurvive(level, ground.above());
    }

    /** Next to the middle of a bush of the same kind it becomes a part of that. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = context.getClickedFace().getOpposite();
        Item berry = context.getItemInHand().get(GTBushes.BERRY);
        if (level.getBlockEntity(pos.relative(side)) instanceof BerryBushBlockEntity bush
                && bush.getBlockState().getValue(PART) == BushPart.MIDDLE && (berry == null || berry == bush.berry())) {
            return defaultBlockState().setValue(PART, BushPart.withMiddleOn(side));
        }
        return canGrowOn(level, pos.below()) ? defaultBlockState() : null;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        if (level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush) bush.checkSoon();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (bush.berry() == null) {
            if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) bush.setBerry(stack.getItem());
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getValue(STAGE) < Berry.RIPE) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            ItemStack berries = new ItemStack(bush.berry(), 1 + level.random.nextInt(2));
            level.setBlockAndUpdate(pos, state.setValue(STAGE, 0));
            if (!player.getInventory().add(berries)) popResource(level, pos.relative(hit.getDirection()), berries);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BerryBushBlockEntity bush && bush.berry() != null) {
            ToolTarget.tell(context, "bush.grows", bush.berry().getDescription());
        }
        return LOOKING;
    }

    /** Where there is snow all around, it closes over the place. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        boolean isGone = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (isGone && !level.isClientSide) closeSnow(level, pos);
        return isGone;
    }

    static void closeSnow(Level level, BlockPos pos) {
        if (level.getBlockState(pos).isAir() && LitterBlock.isInSnow(level, pos) && level.getBlockState(pos.below()).isSolidRender(level, pos.below())) {
            level.setBlockAndUpdate(pos, Blocks.SNOW.defaultBlockState());
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush && bush.berry() != null) stack.set(GTBushes.BERRY, bush.berry());
        return stack;
    }
}
