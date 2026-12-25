package gregtech.machine.tank.cell;

import gregtech.machine.tank.TapFillable;
import gregtech.registry.GTCells;
import gregtech.registry.GTDataComponents;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** The fluid in a cell. Pipes cannot reach it, only hands and taps. */
public final class CellBlockEntity extends BlockEntity implements Plungeable, TapFillable {
    /** Tells the model what is behind the windows. */
    public static final ModelProperty<FluidStack> SHOWN = new ModelProperty<>();
    private static final String FLUID_TAG = "fluid";

    private final CellBlock block;
    private FluidStack fluid = FluidStack.EMPTY;

    public CellBlockEntity(BlockPos pos, BlockState state) {
        super(GTCells.CELL_ENTITY.get(), pos, state);
        block = (CellBlock) state.getBlock();
    }

    /** Known to clients. */
    public FluidStack fluid() {
        return fluid;
    }

    private int spaceFor(FluidStack added) {
        if (!block.allows(added) || !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, added)) return 0;
        return Math.max(0, block.capacity() - fluid.getAmount());
    }

    boolean canTakeAllOf(FluidStack added) {
        return spaceFor(added) >= added.getAmount();
    }

    @Override
    public int pourIn(FluidStack added) {
        int amount = Math.min(added.getAmount(), spaceFor(added));
        if (amount > 0) setFluid(added.copyWithAmount(fluid.getAmount() + amount));
        return amount;
    }

    void pourOut(int amount) {
        setFluid(fluid.copyWithAmount(fluid.getAmount() - amount));
    }

    /** A cell holds no more than what a plunger takes at once. */
    @Override
    public long plunge() {
        int amount = fluid.getAmount();
        if (amount > 0) pourOut(amount);
        return amount;
    }

    private void setFluid(FluidStack newFluid) {
        boolean looksDifferent = !FluidStack.isSameFluidSameComponents(fluid, newFluid);
        fluid = newFluid;
        setChanged();
        if (looksDifferent) showChange();
    }

    private void showChange() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(SHOWN, fluid);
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

    /** The fluid is part of the block's model, which has to be built again. */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        requestModelDataUpdate();
        showChange();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(FLUID_TAG, fluid.saveOptional(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluid = FluidStack.parseOptional(registries, tag.getCompound(FLUID_TAG));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!fluid.isEmpty()) components.set(GTDataComponents.STORED_FLUID, SimpleFluidContent.copyOf(fluid));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        fluid = components.getOrDefault(GTDataComponents.STORED_FLUID, SimpleFluidContent.EMPTY).copy();
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(FLUID_TAG);
    }
}
