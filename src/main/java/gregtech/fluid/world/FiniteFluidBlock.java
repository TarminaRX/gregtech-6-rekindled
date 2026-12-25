package gregtech.fluid.world;

import com.google.common.collect.ImmutableList;
import gregtech.suit.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.function.Supplier;

/**
 * A fluid of which there is only so much, such as oil. It comes in eighths of a block and never becomes more by flowing.
 *
 * <p>Under pressure up to twice as much fits into a block. As soon as there is room above, it shoots up like a fountain.
 */
public final class FiniteFluidBlock extends WorldFluidBlock {
    public static final int FULL = 8;
    public static final int COMPRESSED = 16;
    /** An eighth of a bucket. */
    public static final int EIGHTH = 125;

    private static final int FLAMMABILITY = 1000;
    private static final int VISCOSITY_PER_TICK = 200;
    private static final float DAMAGE = 2;
    private static final int DAMAGE_INTERVAL = 20;
    private static final int WAKE_RANGE = 4;
    private static final int FIRES = 3;
    private static final int FIRE_RANGE = 4;
    private static final Vec3 STICKY = new Vec3(0.25, 0.05F, 0.25);
    private static final Direction[][] ORDERS = {
            {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST},
            {Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.NORTH},
            {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH},
            {Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.WEST}};

    private final boolean isSticky;
    private final List<Supplier<MobEffectInstance>> bathing;
    private final List<Supplier<MobEffectInstance>> breathing;
    private final int density;
    /** Where it falls. Gas falls up. */
    private final Direction down;
    private final int delay;
    private final ImmutableList<FluidState> states;

    /**
     * @param isSticky  whether one gets stuck in it like in a cobweb
     * @param bathing   what happens to those who touch it
     * @param breathing what happens to those who have their head in it
     */
    public FiniteFluidBlock(WorldFluidKind kind, boolean isSticky, List<Supplier<MobEffectInstance>> bathing, List<Supplier<MobEffectInstance>> breathing) {
        super(kind, properties(kind));
        this.isSticky = isSticky;
        this.bathing = bathing;
        this.breathing = breathing;
        density = kind.source().definition().density();
        down = density > 0 ? Direction.DOWN : Direction.UP;
        delay = kind.source().definition().viscosity() / VISCOSITY_PER_TICK;
        ImmutableList.Builder<FluidState> fluids = ImmutableList.builder();
        for (int eighths = 1; eighths <= COMPRESSED; eighths++) {
            fluids.add(eighths < FULL ? kind.flowing().getFlowing(eighths, false) : kind.source().getSource(false));
        }
        states = fluids.build();
    }

    /** How many eighths of a block there are, up to twice as many as fit without pressure. */
    public static int eighthsIn(BlockState state) {
        return state.getValue(LEVEL) + 1;
    }

    @Override
    public BlockState withAmount(int eighths) {
        return defaultBlockState().setValue(LEVEL, Math.clamp(eighths, 1, COMPRESSED) - 1);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        // The constructor of the block already asks, before there is a list.
        return states == null ? super.getFluidState(state) : states.get(state.getValue(LEVEL));
    }

    @Override
    public FluidStack contents(BlockState state) {
        return new FluidStack(kind().source(), EIGHTH * eighthsIn(state));
    }

    @Override
    public boolean isEndless() {
        return false;
    }

    @Override
    int delay() {
        return delay;
    }

    /** Removes some of it, and lets the rest flow together. */
    public void take(Level level, BlockPos pos, int eighths) {
        int left = eighthsIn(level.getBlockState(pos)) - eighths;
        level.setBlock(pos, left <= 0 ? Blocks.AIR.defaultBlockState() : withAmount(left), UPDATE_ALL);
        wakeAround(level, pos, true);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!kind().isWater()) return;
        // Flowing water of vanilla would keep this from spreading.
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!level.isLoaded(beside)) continue;
            BlockState neighbour = level.getBlockState(beside);
            if (neighbour.is(Blocks.WATER) && neighbour.getValue(LiquidBlock.LEVEL) != 0) {
                level.setBlock(beside, Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS);
                wakeAround(level, pos, true);
            }
        }
    }

    /** @param all otherwise only those that have enough in them to flow here */
    private void wakeAround(Level level, BlockPos center, boolean all) {
        int first = down == Direction.UP ? -1 : 0;
        for (int y = first; y <= first + 1; y++) {
            for (int x = -WAKE_RANGE; x <= WAKE_RANGE; x++) {
                for (int z = -WAKE_RANGE; z <= WAKE_RANGE; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    BlockPos pos = center.offset(x, y, z);
                    if (!level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (state.is(this) && (all || state.getValue(LEVEL) > (y == 0 ? Math.abs(x) : 0))) level.scheduleTick(pos, this, delay);
                }
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (kind().burns() && touchesFire(level, pos)) {
            explode(level, pos, random);
            return;
        }
        if (pos.getY() <= level.getMinBuildHeight() || pos.getY() + 1 >= level.getMaxBuildHeight()) {
            remove(level, pos);
            return;
        }
        int before = eighthsIn(state);
        int amount = flowVertically(level, pos, before);
        if (amount < 1) {
            wakeAround(level, pos, false);
            return;
        }
        if (amount == 1) {
            if (before != 1) {
                put(level, pos, 1, false);
                wakeAround(level, pos, false);
            } else {
                creep(level, pos, random);
            }
            return;
        }
        spread(level, pos, amount, amount != before, random);
    }

    /** The last eighth wanders around in search of a hole. */
    private void creep(ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos.relative(down)).getBlock() instanceof LiquidBlock) return;
        for (Direction side : ORDERS[random.nextInt(ORDERS.length)]) {
            BlockPos beside = pos.relative(side);
            if (!level.isLoaded(beside)) continue;
            BlockPos under = beside.relative(down);
            if (!level.getBlockState(under).getCollisionShape(level, under).isEmpty()) continue;
            if (displace(level, beside) && put(level, beside, 1, false)) {
                level.scheduleTick(beside, this, delay);
                remove(level, pos);
                wakeAround(level, pos, true);
                return;
            }
        }
    }

    /** Shares with the neighbours that have less. */
    private void spread(ServerLevel level, BlockPos pos, int amount, boolean hasChanged, RandomSource random) {
        for (Direction side : ORDERS[0]) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && displace(level, beside) && !level.getBlockState(beside).isAir()) remove(level, beside);
        }
        int[] neighbours = new int[ORDERS[0].length];
        int total = amount;
        int count = 1;
        for (int i = 0; i < neighbours.length; i++) {
            BlockPos beside = pos.relative(ORDERS[0][i]);
            neighbours[i] = level.isLoaded(beside) ? amountBelow(level.getBlockState(beside), amount - 1) : -1;
            if (neighbours[i] < 0) continue;
            count++;
            total += neighbours[i];
        }
        if (count == 1) {
            if (hasChanged) {
                put(level, pos, amount, false);
                wakeAround(level, pos, false);
            }
            return;
        }
        int share = total / count;
        int rest = total % count;
        for (int i = 0; i < neighbours.length; i++) {
            if (neighbours[i] < 0) continue;
            int next = share;
            if (rest == count || rest > 1 && random.nextInt(count - rest) != 0) {
                next++;
                rest--;
            }
            count--;
            if (next == neighbours[i]) continue;
            BlockPos beside = pos.relative(ORDERS[0][i]);
            if (next <= 0) remove(level, beside);
            else if (put(level, beside, next, false)) level.scheduleTick(beside, this, delay);
        }
        put(level, pos, rest > 0 ? share + 1 : share, false);
    }

    /** How much is in a block, or -1 if it is no place to flow to, because of what it is or because it has enough. */
    private int amountBelow(BlockState state, int limit) {
        int amount = state.isAir() ? 0 : state.is(this) ? eighthsIn(state) : -1;
        return amount >= limit ? -1 : amount;
    }

    /** Returns how much stays where it is. */
    private int flowVertically(ServerLevel level, BlockPos pos, int amount) {
        // All of these rise through water, whatever their density is.
        int surface = pos.getY() + 1;
        while (surface < level.getMaxBuildHeight() && WaterlikeBlock.isAnyWater(level.getBlockState(pos.atY(surface)))) surface++;
        if (surface - 1 > pos.getY()) {
            BlockPos top = pos.atY(surface);
            BlockState state = level.getBlockState(top);
            if (state.is(this)) return pourInto(level, pos, top, amount, COMPRESSED);
            if (displace(level, top)) {
                put(level, top, amount, true);
                level.scheduleTick(top, this, delay);
                // The original leaves the block below as it is, so that oil under water never runs out.
                return 0;
            }
        }
        if (amount > FULL) {
            BlockPos up = pos.relative(down.getOpposite());
            BlockState above = level.getBlockState(up);
            if (above.getBlock() instanceof FiniteFluidBlock) {
                if (eighthsIn(above) > FULL) return amount;
                return swap(level, pos, up, above, amount);
            }
            if (displace(level, up)) {
                // What is left behind stays for a moment, so that it looks like a fountain.
                level.scheduleTick(pos, this, 4 * (2 * COMPRESSED - amount));
                put(level, up, amount - 1, true);
                level.scheduleTick(up, this, 1);
                wakeAround(level, pos, true);
                return 1;
            }
        }
        BlockPos under = pos.relative(down);
        BlockState below = level.getBlockState(under);
        if (below.is(this)) return pourInto(level, pos, under, amount, FULL);
        if (below.getBlock() instanceof WorldFluidBlock other) {
            int otherDensity = other.kind().source().definition().density();
            boolean trades = down == Direction.UP ? otherDensity > density : otherDensity < density;
            return trades ? swap(level, pos, under, below, amount) : amount;
        }
        if (!displace(level, under)) return amount;
        put(level, under, amount, true);
        remove(level, pos);
        return 0;
    }

    private int pourInto(ServerLevel level, BlockPos pos, BlockPos target, int amount, int most) {
        int together = eighthsIn(level.getBlockState(target)) + amount;
        put(level, target, Math.min(together, most), true);
        if (together > most) {
            level.scheduleTick(target, this, delay);
            return together - most;
        }
        remove(level, pos);
        return 0;
    }

    private int swap(ServerLevel level, BlockPos pos, BlockPos target, BlockState other, int amount) {
        level.setBlock(pos, other, UPDATE_ALL);
        put(level, target, amount, true);
        level.scheduleTick(target, this, delay);
        return 0;
    }

    private static void remove(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
    }

    /** Clients cannot see how much pressure there is, so they are not told. */
    private boolean put(ServerLevel level, BlockPos pos, int eighths, boolean tellNeighbours) {
        BlockState before = level.getBlockState(pos);
        BlockState after = withAmount(eighths);
        if (before == after) return true;
        boolean looksTheSame = before.is(this) && eighthsIn(before) >= FULL && eighths >= FULL;
        return level.setBlock(pos, after, (looksTheSame ? UPDATE_INVISIBLE : UPDATE_CLIENTS) | (tellNeighbours ? UPDATE_NEIGHBORS : 0));
    }

    private static boolean touchesFire(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && isFire(level.getBlockState(beside))) return true;
        }
        return false;
    }

    private static boolean isFire(BlockState state) {
        return state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA);
    }

    private static void explode(ServerLevel level, BlockPos pos, RandomSource random) {
        light(level, pos);
        lightAllSides(level, pos);
        for (int i = 0; i < FIRES; i++) {
            lightAllSides(level, pos.offset(random.nextInt(2 * FIRE_RANGE + 1) - FIRE_RANGE,
                    random.nextInt(2 * FIRE_RANGE + 1) - FIRE_RANGE, random.nextInt(2 * FIRE_RANGE + 1) - FIRE_RANGE));
        }
    }

    private static void lightAllSides(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) light(level, pos.relative(side));
    }

    private static void light(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (isFire(state) || !state.is(BlockTags.WOOL_CARPETS) && !state.getCollisionShape(level, pos).isEmpty()) return;
        boolean isFireproof = state.getBlock() instanceof WorldFluidBlock fluid && !fluid.kind().burns();
        if (!isFireproof) level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return kind().burns() ? FLAMMABILITY : 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getFlammability(state, level, pos, side);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (isSticky) entity.makeStuckInBlock(state, STICKY);
        if (level.isClientSide || !(entity instanceof LivingEntity creature)) return;
        if (!Protection.GAS.isWornBy(creature)) affect(creature, bathing);
        if (breathing.isEmpty() || !isHeadIn(creature, pos) || Protection.GAS.covers(creature)) return;
        affect(creature, breathing);
        if (level.getGameTime() % DAMAGE_INTERVAL == 0) creature.hurt(level.damageSources().drown(), DAMAGE);
    }
}
