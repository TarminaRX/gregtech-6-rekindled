package gregtech.block.explosive;

import com.mojang.serialization.MapCodec;
import gregtech.GregTech;
import gregtech.machine.GTItemAbilities;
import gregtech.machine.Lighters;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A stick of explosives. It points away from the block it was placed on, or sits in a hole that a drill made in there.
 * Then only its end looks out, and it blows up what is around the hole.
 */
public final class DynamiteBlock extends BaseEntityBlock implements RemoteActivated, CoverLimits {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty SUNK = BooleanProperty.create("sunk");
    /** Rocks, ores and soil that a drill can make a hole into. */
    public static final TagKey<Block> HOLDS_DYNAMITE = TagKey.create(Registries.BLOCK, GregTech.id("holds_dynamite"));
    /** In ticks, for whoever stands next to it. */
    static final int LONG_FUSE = 100;
    /** For fire, redstone and remotes. */
    static final int SHORT_FUSE = 20;
    private static final int FLAMMABILITY = 300;
    private static final int FULL_SIGNAL = 15;
    private static final Map<Direction, VoxelShape> SHAPES = shapes(0);
    private static final Map<Direction, VoxelShape> SUNK_SHAPES = shapes(14);

    private final MachineDefinition definition;
    private final int power;
    private final int fortune;
    private final int color;

    public DynamiteBlock(MachineDefinition definition) {
        super(Properties.of().sound(SoundType.GRASS).instabreak().noOcclusion());
        this.definition = definition;
        this.power = definition.parameters().getInt("gt.quality");
        this.fortune = definition.parameters().getInt("gt.fortune");
        this.color = definition.parameters().getInt("gt.color");
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(LIT, false).setValue(SUNK, false));
    }

    private static Map<Direction, VoxelShape> shapes(int hidden) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.UP, box(5, 0, 5, 11, 16 - hidden, 11));
        shapes.put(Direction.DOWN, box(5, hidden, 5, 11, 16, 11));
        shapes.put(Direction.NORTH, box(5, 5, hidden, 11, 11, 16));
        shapes.put(Direction.SOUTH, box(5, 5, 0, 11, 11, 16 - hidden));
        shapes.put(Direction.WEST, box(hidden, 5, 5, 16, 11, 11));
        shapes.put(Direction.EAST, box(0, 5, 5, 16 - hidden, 11, 11));
        return shapes;
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** Blocks that withstand more than this stay. */
    public int power() {
        return power;
    }

    public int fortune() {
        return fortune;
    }

    /** As RGB. */
    public int color() {
        return color;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Dynamite is only created from the exported data");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, SUNK);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(SUNK) ? SUNK_SHAPES : SHAPES).get(state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DynamiteBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(LIT) ? null : (tickLevel, pos, tickState, stick) -> ((DynamiteBlockEntity) stick).burn();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, movedByPiston);
        level.scheduleTick(pos, this, 1);
    }

    /** Looks around. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SUNK) && !canHold(level, pos.relative(state.getValue(FACING).getOpposite()))) {
            level.setBlockAndUpdate(pos, state.setValue(SUNK, false));
        }
        if (!state.getValue(LIT) && level.hasNeighborSignal(pos) || isNextToFire(level, pos)) activateRemotely(level, pos);
    }

    static boolean canHold(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).is(HOLDS_DYNAMITE);
    }

    private static boolean isNextToFire(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) if (level.getBlockState(pos.relative(side)).getBlock() instanceof BaseFireBlock) return true;
        return false;
    }

    /** Makes a long fuse shorter, or lights one. */
    @Override
    public boolean activateRemotely(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof DynamiteBlockEntity stick)) return false;
        if (stick.fuse() != 0 && stick.fuse() <= SHORT_FUSE) return false;
        stick.setFuse(SHORT_FUSE);
        level.setBlockAndUpdate(pos, state.setValue(LIT, true));
        return false;
    }

    /** Lighters and extinguishers, including those of other mods, work through this. */
    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (context.getItemInHand().canPerformAction(ability)) {
            if (ability == ItemAbilities.FIRESTARTER_LIGHT && !state.getValue(LIT)) {
                if (!simulate) setFuse(context, LONG_FUSE, true);
                return state.setValue(LIT, true);
            }
            if (ability == GTItemAbilities.EXTINGUISH && state.getValue(LIT)) {
                if (!simulate) setFuse(context, 0, false);
                return state.setValue(LIT, false);
            }
        }
        return super.getToolModifiedState(state, context, ability, simulate);
    }

    private static void setFuse(UseOnContext context, int ticks, boolean isLit) {
        Level level = context.getLevel();
        if (level.isClientSide || !(level.getBlockEntity(context.getClickedPos()) instanceof DynamiteBlockEntity stick)) return;
        stick.setFuse(ticks);
        level.playSound(null, context.getClickedPos(), isLit ? SoundEvents.TNT_PRIMED : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.5F);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(LIT) && Lighters.isLighter(held)) {
            return Lighters.failsToSpark(held, level, player, hand) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** One that burns gives a signal, which lights those next to it. */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(LIT) ? FULL_SIGNAL : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getSignal(state, level, pos, side);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return FLAMMABILITY;
    }

    @Override
    public boolean canDropFromExplosion(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return false;
    }

    /** Any other explosion sets it off at once. Wind does not. */
    @Override
    protected void onExplosionHit(BlockState state, Level level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops) {
        if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) onBlockExploded(state, level, pos, explosion);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        explode(level, pos, state);
    }

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }

    static void explode(Level level, BlockPos pos, BlockState state) {
        level.removeBlock(pos, false);
        if (!(level instanceof ServerLevel server) || !(state.getBlock() instanceof DynamiteBlock stick)) return;
        BlockPos center = state.getValue(SUNK) ? pos.relative(state.getValue(FACING).getOpposite()) : pos;
        DynamiteBlast.explode(server, center, stick.power, stick.fortune);
    }
}
