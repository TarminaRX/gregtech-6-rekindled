package gregtech.fluid.world;

import gregtech.registry.GTGround;
import gregtech.suit.Protection;
import gregtech.worldgen.OldWaters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Dirty water. It turns the ground around it into mud, no light gets through it, and it is not healthy. */
public final class SwampBlock extends WaterlikeBlock {
    /** Whether there is more of it above. The surface lets light in, but everything below is dark. */
    public static final BooleanProperty DEEP = BooleanProperty.create("deep");

    private static final int DARK = 15;
    private static final int CORNERS_TO_ENTER_RIVERS = 3;
    private static final List<Supplier<MobEffectInstance>> EFFECTS = List.of(
            () -> new MobEffectInstance(MobEffects.HUNGER, 300, 0),
            () -> new MobEffectInstance(MobEffects.CONFUSION, 120, 0));

    public SwampBlock(WorldFluidKind kind) {
        super(kind, properties(kind));
        registerDefaultState(defaultBlockState().setValue(DEEP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DEEP);
    }

    @Override
    int delay() {
        return 10;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(DEEP) ? DARK : super.getLightBlock(state, level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        BlockState right = withDepth(state, level.getBlockState(pos.above()));
        if (right != state) level.setBlock(pos, right, UPDATE_CLIENTS);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return side == Direction.UP ? withDepth(state, neighbour) : state;
    }

    private BlockState withDepth(BlockState state, BlockState above) {
        return state.setValue(DEEP, above.is(this) && isSource(state));
    }

    @Override
    boolean settle(ServerLevel level, BlockPos pos) {
        int supply = 0;
        boolean touchesGround = false;
        List<BlockPos> others = new ArrayList<>(5);
        for (Direction side : Direction.values()) {
            if (side == Direction.UP) continue;
            BlockPos beside = pos.relative(side);
            BlockState state = level.getBlockState(beside);
            if (state.getBlock() instanceof WaterlikeBlock water) {
                if (isSource(state) || water.kind() == WorldFluidKind.SEA) supply++;
            } else if (state.is(Blocks.WATER)) {
                others.add(beside);
                if (isSource(state)) supply++;
            } else if (GTGround.isSoftGround(state)) {
                touchesGround = true;
            }
        }
        if (touchesGround) {
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                BlockState mud = GTGround.asMud(level.getBlockState(near));
                if (mud != null) level.setBlock(near, mud, UPDATE_CLIENTS);
            }
        }

        if (isSource(level.getBlockState(pos))) {
            if (supply <= 0 && !level.getBlockState(pos.above()).is(this)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
                return false;
            }
        } else if (supply >= 2) {
            put(level, pos);
        }

        if (OldWaters.isInfiniteWater(level.getBiome(pos)) && fullCorners(level, pos) < CORNERS_TO_ENTER_RIVERS) return true;
        for (BlockPos other : others) {
            put(level, other);
            wakeAround(level, other);
        }
        return true;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity creature) || entity instanceof Slime) return;
        if (isHeadIn(creature, pos) && !Protection.GAS.isWornBy(creature)) affect(creature, EFFECTS);
    }
}
