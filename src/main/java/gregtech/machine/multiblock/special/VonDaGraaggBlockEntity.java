package gregtech.machine.multiblock.special;

import gregtech.block.RockShape;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.process.VonDaGraaggProcess;
import gregtech.registry.GTRocks;
import gregtech.registry.SpecialMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Connects a {@link VonDaGraaggProcess} to the world, and stops creatures from spawning around it. */
public final class VonDaGraaggBlockEntity extends MultiblockMainBlockEntity {
    /**
     * Minecraft 1.7.10 only asked mods about creatures that come by themselves. Those from spawners and those that are part of
     * a new chunk or a building appeared all the same.
     */
    private static final Set<MobSpawnType> NOT_STOPPED =
            Set.of(MobSpawnType.SPAWNER, MobSpawnType.TRIAL_SPAWNER, MobSpawnType.CHUNK_GENERATION, MobSpawnType.STRUCTURE);
    private static final LoadedMachines<VonDaGraaggBlockEntity> LOADED = new LoadedMachines<>();
    private static @Nullable Set<Block> mossyCobblestones;

    private final VonDaGraaggProcess process = new VonDaGraaggProcess();
    private final EnergyInput electricity = new EnergyInput(EnergyType.ELECTRICITY, process::insert);

    public VonDaGraaggBlockEntity(BlockPos pos, BlockState state) {
        super(SpecialMultiblocks.VON_DA_GRAAGG_ENTITY.get(), pos, state);
    }

    public VonDaGraaggProcess process() {
        return process;
    }

    @Override
    protected void work(long ticksSinceLoading) {
        process.tick(formation().isFormed());
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    public EnergyReceiver energyReceiver(@Nullable Direction side) {
        return electricity;
    }

    @Override
    public EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return electricity;
    }

    // Creatures

    /** Asked for every creature that is about to spawn, whatever it is. */
    public static void onSpawn(MobSpawnEvent.PositionCheck event) {
        if (event.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL || NOT_STOPPED.contains(event.getSpawnType())) return;
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (stopsSpawning(event.getLevel().getLevel(), pos)) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    static boolean stopsSpawning(Level level, BlockPos pos) {
        return LOADED.in(level).anyMatch(generator -> generator.process.covers(
                pos.getX() - generator.worldPosition.getX(), pos.getZ() - generator.worldPosition.getZ())) && !isOnMossyCobblestone(level, pos);
    }

    private static boolean isOnMossyCobblestone(Level level, BlockPos pos) {
        int reach = VonDaGraaggProcess.MOSSY_COBBLESTONE_REACH;
        for (BlockPos near : BlockPos.betweenClosed(pos.below(reach), pos.above(reach))) {
            if (mossyCobblestones().contains(level.getBlockState(near).getBlock())) return true;
        }
        return false;
    }

    private static Set<Block> mossyCobblestones() {
        if (mossyCobblestones == null) {
            mossyCobblestones = Stream.concat(Stream.of(Blocks.MOSSY_COBBLESTONE), GTRocks.rocks().values().stream()
                    .map(shapes -> shapes.get(RockShape.MOSSY_COBBLESTONE).get())).collect(Collectors.toUnmodifiableSet());
        }
        return mossyCobblestones;
    }
}
