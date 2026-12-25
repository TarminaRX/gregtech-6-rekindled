package gregtech.machine.tank.small;

import gregtech.machine.Climate;
import gregtech.machine.tank.FittingAccess;
import gregtech.machine.tank.TapFillable;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTSmallTanks;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** The fluid in a cup, jug, thermos can or gas cylinder. Pipes cannot reach it, only hands, taps and rain. */
public final class SmallContainerBlockEntity extends BlockEntity implements Plungeable, TapFillable, FittingAccess {
    private static final String FLUID_TAG = "fluid";
    private static final String LIMIT_TAG = "limit";
    private static final int TICKS_BETWEEN_RAIN = 600;
    private static final int RAIN_TICK = 10;

    private final SmallContainerBlock block;
    private FluidStack fluid = FluidStack.EMPTY;
    private int limit;

    public SmallContainerBlockEntity(BlockPos pos, BlockState state) {
        super(GTSmallTanks.CONTAINER_ENTITY.get(), pos, state);
        block = (SmallContainerBlock) state.getBlock();
        limit = block.capacity();
    }

    /** Known to clients. */
    public FluidStack fluid() {
        return fluid;
    }

    public int limit() {
        return limit;
    }

    /** What is already in it stays, even if that is more. */
    void setLimit(int newLimit) {
        limit = Math.clamp(newLimit, 1, block.capacity());
        setChanged();
    }

    private int spaceFor(FluidStack added) {
        if (!block.allows(added) || !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, added)) return 0;
        return Math.max(0, limit - fluid.getAmount());
    }

    boolean canTakeAllOf(FluidStack added) {
        return spaceFor(added) >= added.getAmount();
    }

    /** What runs out of a tap above it. */
    @Override
    public int pourIn(FluidStack added) {
        return block.kind().worksWithTaps() ? fill(added) : 0;
    }

    int fill(FluidStack added) {
        int amount = Math.min(added.getAmount(), spaceFor(added));
        if (amount > 0) setFluid(added.copyWithAmount(fluid.getAmount() + amount));
        return amount;
    }

    void pourOut(int amount) {
        setFluid(fluid.copyWithAmount(fluid.getAmount() - amount));
    }

    /** A funnel stands on top of a thermos can. Nothing can be tapped from any of them. */
    @Override
    public @Nullable IFluidHandler fittingFluids(Direction side) {
        return side == Direction.UP && block.kind().worksWithFunnels() ? new FromFunnel() : null;
    }

    private final class FromFunnel implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return fluid;
        }

        @Override
        public int getTankCapacity(int tank) {
            return limit;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return block.allows(stack);
        }

        @Override
        public int fill(FluidStack added, FluidAction action) {
            return action.execute() ? SmallContainerBlockEntity.this.fill(added) : Math.min(added.getAmount(), spaceFor(added));
        }

        @Override
        public FluidStack drain(FluidStack wanted, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    @Override
    public long plunge() {
        int amount = Math.min(FluidType.BUCKET_VOLUME, fluid.getAmount());
        if (amount > 0) pourOut(amount);
        return amount;
    }

    private void setFluid(FluidStack newFluid) {
        boolean looksDifferent = !FluidStack.isSameFluidSameComponents(fluid, newFluid);
        fluid = newFluid;
        setChanged();
        if (looksDifferent && level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void collectRain(Level level, BlockPos pos) {
        if (level.getGameTime() % TICKS_BETWEEN_RAIN != RAIN_TICK) return;
        BlockPos above = pos.above();
        BlockState cover = level.getBlockState(above);
        if (!cover.getFluidState().isEmpty() || cover.isFaceSturdy(level, above, Direction.DOWN) || cover.isFaceSturdy(level, above, Direction.UP)) return;
        int rain = Climate.rainOnto(level, pos);
        if (rain > 0) fill(new FluidStack(Fluids.WATER, rain));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(FLUID_TAG, fluid.saveOptional(registries));
        tag.putInt(LIMIT_TAG, limit);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluid = FluidStack.parseOptional(registries, tag.getCompound(FLUID_TAG));
        if (tag.contains(LIMIT_TAG)) limit = Math.clamp(tag.getInt(LIMIT_TAG), 1, block.capacity());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put(FLUID_TAG, fluid.saveOptional(registries));
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!fluid.isEmpty()) components.set(GTDataComponents.STORED_FLUID, SimpleFluidContent.copyOf(fluid));
        if (limit != block.capacity()) components.set(GTDataComponents.FILL_LIMIT, limit);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        fluid = components.getOrDefault(GTDataComponents.STORED_FLUID, SimpleFluidContent.EMPTY).copy();
        limit = components.getOrDefault(GTDataComponents.FILL_LIMIT, block.capacity());
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(FLUID_TAG);
        tag.remove(LIMIT_TAG);
    }
}
