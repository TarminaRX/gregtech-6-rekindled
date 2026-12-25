package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.machine.basic.ItemNeighbour;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/** Remembers which machine a part belongs to, and leads whatever its {@link PartRole} allows there. It does nothing by itself. */
public final class MultiblockPartBlockEntity extends BlockEntity implements ItemNeighbour, FittingAccess {
    private @Nullable BlockPos target;
    private PartRole role = PartRole.EVERYTHING;
    /** What is at the target, once somebody has asked. */
    private @Nullable MultiblockMain main;

    public MultiblockPartBlockEntity(BlockPos pos, BlockState state) {
        super(GTMultiblocks.PART_ENTITY.get(), pos, state);
    }

    public int number() {
        return ((MultiblockPartBlock) getBlockState().getBlock()).number();
    }

    public PartRole role() {
        return role;
    }

    /** Where the main block is, also if that is not loaded. Null if the part is free. */
    public @Nullable BlockPos target() {
        return target;
    }

    /** The machine it belongs to, complete or not. Null if there is none, or if it is not loaded. */
    public @Nullable MultiblockMain main() {
        if (target == null || level == null || level.isClientSide || isRemoved()) return null;
        if (main instanceof BlockEntity known && !known.isRemoved()) return main;
        main = null;
        if (!level.isLoaded(target)) return null;
        if (level.getBlockEntity(target) instanceof MultiblockMain found && found.formation().contains(worldPosition)) main = found;
        else forget();
        return main;
    }

    /** The machine it belongs to, if that is complete. Only then anything gets through. */
    @Nullable MultiblockMain formedMain() {
        MultiblockMain found = main();
        return found != null && found.formation().isFormed() ? found : null;
    }

    /**
     * Makes it a part of a machine.
     *
     * @return false if it belongs to another one. As in the original, one that is not loaded loses it
     */
    boolean claim(MultiblockMain claimer, BlockPos pos, int design, PartRole newRole) {
        if (target != null && !target.equals(pos) && main() != null) return false;
        boolean isNew = !pos.equals(target) || !newRole.equals(role);
        target = pos.immutable();
        main = claimer;
        role = newRole;
        if (isNew) {
            setChanged();
            level.invalidateCapabilities(worldPosition);
        }
        show(design);
        return true;
    }

    /** Sets it free, if it belongs to the machine at this place. */
    void release(BlockPos pos) {
        if (pos.equals(target)) forget();
    }

    private void forget() {
        target = null;
        main = null;
        role = PartRole.EVERYTHING;
        setChanged();
        level.invalidateCapabilities(worldPosition);
        show(0);
    }

    private void show(int design) {
        BlockState state = getBlockState();
        if (isRemoved() || state.getValue(MultiblockPartBlock.DESIGN) == design || level.getBlockState(worldPosition) != state) return;
        level.setBlock(worldPosition, state.setValue(MultiblockPartBlock.DESIGN, design), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    // What leads through it

    public @Nullable IItemHandler items(@Nullable Direction side) {
        return PartAccess.items(this, side);
    }

    public @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return PartAccess.fluids(this, side);
    }

    /** The role does not matter for taps and funnels, as long as the machine is complete. */
    @Override
    public @Nullable IFluidHandler fittingFluids(Direction side) {
        return formedMain() instanceof FittingAccess machine ? machine.fittingFluids(side) : fluids(side);
    }

    public @Nullable EnergyReceiver energy(@Nullable Direction side) {
        return PartAccess.energy(this, side);
    }

    @Override
    public void onNeighbourItemsChanged(Direction side) {
        if (formedMain() instanceof ItemNeighbour machine) machine.onNeighbourItemsChanged(side);
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (target == null) return;
        tag.put("target", NbtUtils.writeBlockPos(target));
        int mask = 0;
        for (PartRole.Port port : role.ports()) mask |= 1 << port.ordinal();
        tag.putInt("ports", mask);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        main = null;
        target = NbtUtils.readBlockPos(tag, "target").orElse(null);
        role = target == null ? PartRole.EVERYTHING : readRole(tag.getInt("ports"));
    }

    private static PartRole readRole(int mask) {
        Set<PartRole.Port> ports = EnumSet.noneOf(PartRole.Port.class);
        for (PartRole.Port port : PartRole.Port.values()) if ((mask & 1 << port.ordinal()) != 0) ports.add(port);
        return new PartRole(ports);
    }
}
