package gregtech.machine.crucible;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.material.Material;
import gregtech.registry.GTCrucibles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A crucible that is a single block. Nearly everything is in its {@link CrucibleInterior}. */
public final class CrucibleBlockEntity extends BlockEntity implements EnergyReceiver, CrucibleInterior.Shell {
    private static final long TOO_HOT_TO_MOVE = 1300;

    private final CrucibleInterior interior;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(GTCrucibles.CRUCIBLE_ENTITY.get(), pos, state);
        CrucibleBlock block = (CrucibleBlock) state.getBlock();
        interior = new CrucibleInterior(this, CrucibleInterior.Shape.SMALL, block.material(), block.isAcidProof());
    }

    CrucibleInterior interior() {
        return interior;
    }

    public CrucibleProcess process() {
        return interior.process();
    }

    public ItemStackHandler inventory() {
        return interior.inventory();
    }

    /** How full it is, from 0 to {@link CrucibleInterior#LEVELS}. Known to clients. */
    public int displayedLevel() {
        return interior.displayedLevel();
    }

    /** What the surface looks like. Known to clients. */
    public @Nullable Material displayedMaterial() {
        return interior.displayedMaterial();
    }

    @Override
    public boolean isComplete() {
        return true;
    }

    @Override
    public Iterable<BlockPos> walls() {
        return List.of(worldPosition);
    }

    void tick(Level level, BlockPos pos) {
        interior.tick();
        if (isRemoved() || getBlockState().getValue(CrucibleBlock.OVERHEATING) == process().isOverheating()) return;
        level.setBlock(pos, getBlockState().setValue(CrucibleBlock.OVERHEATING, process().isOverheating()), Block.UPDATE_CLIENTS);
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        return interior.insert(type, packetSize, packets, simulate);
    }

    boolean pourInto(MetalTaker taker) {
        return interior.pourInto(taker);
    }

    void touch(Entity entity) {
        interior.touch(entity);
    }

    boolean isTooHotToMove() {
        return process().temperature() >= TOO_HOT_TO_MOVE;
    }

    /** Hoppers and pipes can throw items in from above. */
    public IItemHandler automationAccess(@Nullable Direction side) {
        return interior.automationAccess(from -> from == Direction.UP, side);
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
        return interior.saveForClients();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        interior.loadOnClient(tag);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
}
