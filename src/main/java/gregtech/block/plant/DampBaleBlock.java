package gregtech.block.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.Optional;
import java.util.function.Function;

/** A bale of grass that the weather still changes: fresh grass dries or gets moldy, and moldy grass rots. */
public final class DampBaleBlock extends BaleBlock {
    private static final int FIRST_WAIT = 2400;
    private static final int WAIT = 1100;
    private static final int LONGER_WAIT = 200;
    private static final int RARITY = 3;
    private static final int ROTTING_IN_DRY_WEATHER = 42;

    private final Function<BaleWeather.Change, Block> results;
    private final boolean isMoldy;

    /** @param results what it becomes. Only asked for changes that this kind of bale goes through */
    public DampBaleBlock(MapColor color, boolean isMoldy, Function<BaleWeather.Change, Block> results) {
        super(color);
        this.isMoldy = isMoldy;
        this.results = results;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || oldState.is(this)) return;
        // One that has just become moldy goes on in the rhythm that it had.
        level.scheduleTick(pos, this, oldState.getBlock() instanceof DampBaleBlock ? nextWait(level.random)
                : FIRST_WAIT + level.random.nextInt(FIRST_WAIT));
    }

    private static int nextWait(RandomSource random) {
        return WAIT + random.nextInt(LONGER_WAIT);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, nextWait(random));
        nextChange(level, pos, random).ifPresent(change ->
                level.setBlockAndUpdate(pos, results.apply(change).defaultBlockState().setValue(AXIS, state.getValue(AXIS))));
    }

    private Optional<BaleWeather.Change> nextChange(ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(RARITY) > 0) return Optional.empty();
        if (!isMoldy && level.dimensionType().ultraWarm()) return Optional.of(BaleWeather.Change.DRY);
        if (random.nextInt(RARITY) > 0 && BaleWeather.isCold(level, pos)) return Optional.empty();
        if (random.nextInt(RARITY) > 0 && !BaleWeather.isInTheSun(level, pos)) return Optional.empty();
        boolean isWet = BaleWeather.isWet(level, pos);
        if (!isMoldy) return Optional.of(isWet ? BaleWeather.Change.MOLD : BaleWeather.Change.DRY);
        return isWet || random.nextInt(ROTTING_IN_DRY_WEATHER) == 0 ? Optional.of(BaleWeather.Change.ROT) : Optional.empty();
    }
}
