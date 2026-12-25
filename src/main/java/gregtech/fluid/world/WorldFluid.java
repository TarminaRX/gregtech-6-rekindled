package gregtech.fluid.world;

import gregtech.fluid.FluidDefinition;
import gregtech.fluid.StoredFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Supplier;

/** A fluid that can lie in the world. How it flows is up to its {@link WorldFluidBlock}. */
public abstract class WorldFluid extends StoredFluid {
    private final WorldFluidKind kind;

    private WorldFluid(WorldFluidKind kind, FluidDefinition definition, Supplier<? extends FluidType> type) {
        super(definition, type);
        this.kind = kind;
    }

    public WorldFluidKind kind() {
        return kind;
    }

    @Override
    public Fluid getFlowing() {
        return kind.flowing();
    }

    @Override
    public Fluid getSource() {
        return kind.source();
    }

    @Override
    public boolean isSame(Fluid fluid) {
        return kind.joins(fluid);
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return ((WorldFluidBlock) kind.block()).withAmount(state.getAmount());
    }

    /** Lava falls into water and becomes stone. */
    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
        return kind.isWater() && direction == Direction.DOWN && !fluid.defaultFluidState().is(FluidTags.WATER);
    }

    @Override
    protected float getExplosionResistance() {
        return WorldFluidBlock.resistance(kind);
    }

    @Override
    public Optional<SoundEvent> getPickupSound() {
        return Optional.of(SoundEvents.BUCKET_FILL);
    }

    @Override
    protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
        if (!kind.isWater()) return;
        FluidState water = state.isSource() ? Fluids.WATER.getSource(false) : Fluids.WATER.getFlowing(state.getAmount(), false);
        water.animateTick(level, pos, random);
    }

    @Override
    protected @Nullable ParticleOptions getDripParticle() {
        return kind.isWater() ? ParticleTypes.DRIPPING_WATER : null;
    }

    public static final class Source extends WorldFluid {
        public Source(WorldFluidKind kind, FluidDefinition definition, Supplier<? extends FluidType> type) {
            super(kind, definition, type);
        }
    }

    public static final class Flowing extends WorldFluid {
        public Flowing(WorldFluidKind kind, FluidDefinition definition, Supplier<? extends FluidType> type) {
            super(kind, definition, type);
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, FluidState.AMOUNT_MAX - 1).setValue(FALLING, false));
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }
    }
}
