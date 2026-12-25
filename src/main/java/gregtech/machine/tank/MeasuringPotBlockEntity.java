package gregtech.machine.tank;

import gregtech.machine.Climate;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTanks;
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

/** The fluid in a measuring pot. Pipes cannot reach it, only hands, taps and rain. */
public final class MeasuringPotBlockEntity extends BlockEntity implements Plungeable {
    private static final String FLUID_TAG = "fluid";
    private static final String LIMIT_TAG = "limit";
    private static final int TICKS_BETWEEN_RAIN = 600;
    private static final int RAIN_TICK = 10;

    private final MeasuringPotBlock block;
    private FluidStack fluid = FluidStack.EMPTY;
    private int limit;

    public MeasuringPotBlockEntity(BlockPos pos, BlockState state) {
        super(GTTanks.MEASURING_POT_ENTITY.get(), pos, state);
        block = (MeasuringPotBlock) state.getBlock();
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

    /** @return how much of it went in */
    int pourIn(FluidStack added) {
        int amount = Math.min(added.getAmount(), spaceFor(added));
        if (amount > 0) setFluid(added.copyWithAmount(fluid.getAmount() + amount));
        return amount;
    }

    void pourOut(int amount) {
        setFluid(fluid.copyWithAmount(fluid.getAmount() - amount));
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
        if (rain > 0) pourIn(new FluidStack(Fluids.WATER, rain));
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
