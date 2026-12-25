package gregtech.machine.multiblock.tank;

import gregtech.energy.EnergyReceiver;
import gregtech.machine.crucible.CrucibleInterior;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.registry.LargeTanks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A large crucible. It works like a small one, see {@link CrucibleInterior}, and
 * {@link gregtech.machine.multiblock.process.CrucibleSize} lists the differences.
 *
 * <p>Heat, strokes and items get in through the parts that the structure gives a role for it. Faucets, crossings and molds
 * find the way from a part to the main block by themselves.
 */
public final class LargeCrucibleBlockEntity extends MultiblockMainBlockEntity implements CrucibleInterior.Shell {
    private static final int TICKS_PER_KELVIN = 10;

    private final CrucibleInterior interior;
    /** Both are known to clients, which draw the whole crucible if it is complete. */
    private boolean displayedComplete;
    private boolean displayedOverheating;

    public LargeCrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(LargeTanks.CRUCIBLE_ENTITY.get(), pos, state);
        LargeCrucibleBlock block = (LargeCrucibleBlock) state.getBlock();
        interior = new CrucibleInterior(this, CrucibleInterior.Shape.LARGE, block.material(), block.isAcidProof());
    }

    public CrucibleInterior interior() {
        return interior;
    }

    public boolean isDisplayedComplete() {
        return displayedComplete;
    }

    /** Whether it is about to melt itself. */
    public boolean isDisplayedOverheating() {
        return displayedOverheating;
    }

    @Override
    public boolean isComplete() {
        return formation().isFormed();
    }

    @Override
    public Iterable<BlockPos> walls() {
        List<BlockPos> walls = new ArrayList<>();
        BlockPos.betweenClosed(worldPosition.offset(-1, 0, -1), worldPosition.offset(1, 2, 1)).forEach(pos -> walls.add(pos.immutable()));
        return walls;
    }

    @Override
    protected void work(long ticksSinceLoading) {
        if (isComplete()) interior.tick();
        else interior.tickIncomplete(level.getGameTime() % TICKS_PER_KELVIN == 0);
        if (isRemoved()) return;
        boolean overheating = isComplete() ? interior.process().isOverheating() : displayedOverheating;
        if (isComplete() == displayedComplete && overheating == displayedOverheating) return;
        displayedComplete = isComplete();
        displayedOverheating = overheating;
        interior.sendToClients();
    }

    @Override
    public EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return interior;
    }

    @Override
    public IItemHandler partItems(BlockPos part, @Nullable Direction side) {
        return itemAccess(side);
    }

    public IItemHandler itemAccess(@Nullable Direction side) {
        return interior.automationAccess(from -> true, side);
    }

    @Override
    public void onStep(BlockPos part, Entity entity) {
        interior.touch(entity);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        interior.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        interior.load(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = interior.saveForClients();
        tag.putBoolean("complete", displayedComplete);
        tag.putBoolean("overheating", displayedOverheating);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        interior.loadOnClient(tag);
        displayedComplete = tag.getBoolean("complete");
        displayedOverheating = tag.getBoolean("overheating");
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
}
