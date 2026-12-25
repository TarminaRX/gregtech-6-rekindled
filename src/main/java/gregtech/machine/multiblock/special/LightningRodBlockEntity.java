package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.machine.multiblock.Structure;
import gregtech.machine.multiblock.process.LightningRodProcess;
import gregtech.machine.multiblock.structure.Box;
import gregtech.machine.multiblock.structure.Front;
import gregtech.machine.multiblock.structure.Structures;
import gregtech.machine.rotation.EnergyNeighbours;
import gregtech.registry.SpecialMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Measures its rod, and connects a {@link LightningRodProcess} to the world.
 *
 * <p>The tip has to be 100 blocks above the bottom of the original's world. That is also height 100 today: the sea and the
 * land are where they were, and only the depths below 0 are new.
 */
public final class LightningRodBlockEntity extends MultiblockMainBlockEntity implements LightningRodProcess.Surroundings {
    private static final int ROD_PART = 18104;
    private static final LoadedMachines<LightningRodBlockEntity> LOADED = new LoadedMachines<>();

    private final LightningRodProcess process;
    private final EnergyNeighbours neighbours = new EnergyNeighbours(this);
    private int rods;
    private RandomSource random;

    public LightningRodBlockEntity(BlockPos pos, BlockState state) {
        super(SpecialMultiblocks.LIGHTNING_ROD_ENTITY.get(), pos, state);
        process = new LightningRodProcess(((LightningRodBlock) state.getBlock()).capacity());
    }

    public LightningRodProcess process() {
        return process;
    }

    /** Lets tests decide about luck. */
    void useRandom(RandomSource other) {
        random = other;
    }

    /** How many parts the rod has. */
    int rods() {
        return rods;
    }

    @Override
    protected void work(long ticksSinceLoading) {
        LOADED.add(this);
        if (LightningRodProcess.needsNewCheck(rods, ticksSinceLoading, isRaining())) formation().check();
        long before = process.energy();
        process.tick(formation().isFormed(), worldPosition.getY(), rods, this);
        if (process.energy() != before) setChanged();
    }

    // Structure

    @Override
    public Structure structure(Front front) {
        rods = countRods();
        return Structures.lightningRod(rods);
    }

    @Override
    public boolean owns(Front front, int right, int up, int back) {
        return Box.lightningRod(rods).stream().anyMatch(box -> box.contains(right, up, back));
    }

    private int countRods() {
        int count = 0;
        while (isFreeRod(worldPosition.above(LightningRodProcess.ROD_START + count))) count++;
        return count;
    }

    private boolean isFreeRod(BlockPos pos) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity part) || part.number() != ROD_PART) return false;
        return part.target() == null || part.target().equals(worldPosition) || level.isLoaded(part.target()) && part.main() == null;
    }

    // Weather

    @Override
    public long emit(long size, long packets) {
        return neighbours.insert(Direction.DOWN, EnergyType.ELECTRICITY, size, packets);
    }

    @Override
    public boolean isThundering() {
        return level.isThundering();
    }

    @Override
    public boolean isRaining() {
        return level.isRaining() || level.isThundering();
    }

    @Override
    public int random(int bound) {
        return (random == null ? level.random : random).nextInt(bound);
    }

    @Override
    public int rivals() {
        return (int) LOADED.in(level).filter(other -> other != this && other.rods > 0
                && Math.abs(other.worldPosition.getX() - worldPosition.getX()) < LightningRodProcess.RIVAL_DISTANCE
                && Math.abs(other.worldPosition.getZ() - worldPosition.getZ()) < LightningRodProcess.RIVAL_DISTANCE).count();
    }

    @Override
    public boolean isOpenAbove(int blocksAboveMain) {
        BlockPos.MutableBlockPos pos = worldPosition.above(blocksAboveMain).mutable();
        for (; pos.getY() < level.getMaxBuildHeight(); pos.move(Direction.UP)) if (!level.getBlockState(pos).isAir()) return false;
        return true;
    }

    @Override
    public void strike(int blocksAboveMain) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(Vec3.atBottomCenterOf(worldPosition.above(blocksAboveMain)));
        level.addFreshEntity(bolt);
    }

    // The block entity itself

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
        neighbours.forget();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        // The parts ask whether they belong to it before it has looked for them.
        tag.putInt("rods", rods);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"));
        rods = tag.getInt("rods");
    }
}
