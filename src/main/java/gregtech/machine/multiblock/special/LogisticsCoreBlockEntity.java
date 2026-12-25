package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.logistics.LogisticsNetwork;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.machine.multiblock.Structure;
import gregtech.machine.multiblock.process.LogisticsCoreProcess;
import gregtech.machine.multiblock.process.LogisticsCoreProcess.Processors;
import gregtech.machine.multiblock.structure.Front;
import gregtech.registry.SpecialMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Counts the processors of a logistics core and connects a {@link LogisticsCoreProcess} to the world.
 *
 * <p>Once in a second a {@link LogisticsNetwork} finds everything that is connected and moves things. Displays ask {@link #display}.
 */
public final class LogisticsCoreBlockEntity extends MultiblockMainBlockEntity {
    /** The kinds of processors that a display can show. */
    public enum Kind { LOGIC, CONTROL, STORAGE, CONVERSION }

    private static final int VERSATILE = 18200;
    /** The one for each {@link Kind}, in the same order. */
    private static final int FIRST_SPECIAL = 18201;
    /** One of these does the work of four, but only of one kind. */
    private static final int SPECIAL_POWER = 4;
    private static final Processors NONE = new Processors(0, 0, 0, 0);
    /** How far the main block is from the centre. */
    private static final int DISTANCE_TO_CENTER = 2;

    private final LogisticsCoreProcess process = new LogisticsCoreProcess();
    private final EnergyInput electricity = EnergyInput.exploding(this, EnergyType.ELECTRICITY,
            LogisticsCoreProcess.INPUT.maximum(), LogisticsCoreProcess.EXPLOSION_STRENGTH, this::insert);
    private Processors processors = NONE;
    /** How many of them were busy in the last second. */
    private Processors used = NONE;

    public LogisticsCoreBlockEntity(BlockPos pos, BlockState state) {
        super(SpecialMultiblocks.LOGISTICS_CORE_ENTITY.get(), pos, state);
    }

    public LogisticsCoreProcess process() {
        return process;
    }

    public Processors processors() {
        return processors;
    }

    @Override
    protected void work(long ticksSinceLoading) {
        if (level.getGameTime() % LogisticsCoreProcess.TICKS_BETWEEN_MOVES == 0) {
            boolean works = formation().isFormed() && process.canWork(processors);
            // Displays still show the last second meanwhile.
            used = works ? LogisticsNetwork.work((ServerLevel) level, this, center()) : NONE;
        }
        process.payUpkeep(processors);
        setChanged();
    }

    private BlockPos center() {
        return worldPosition.relative(getBlockState().getValue(BlockStateProperties.FACING).getOpposite(), DISTANCE_TO_CENTER);
    }

    private long insert(long voltage, long packets, boolean simulate) {
        return process.insert(processors, voltage, packets, simulate);
    }

    // Processors

    /** Looks at every check which processors there are. They cost energy even while the core is not complete. */
    @Override
    public Structure structure(Front front) {
        Structure structure = super.structure(front);
        Map<Integer, Integer> counts = new HashMap<>();
        for (Structure.Cell cell : structure.cells()) {
            BlockPos pos = formation().at(cell.right(), cell.up(), cell.back());
            // Like everything else about the structure, this stays as it is until all of it is loaded.
            if (!level.isLoaded(pos)) return structure;
            if (cell.content() instanceof Structure.Part wanted && wanted.numbers().contains(VERSATILE)
                    && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity part) counts.merge(part.number(), 1, Integer::sum);
        }
        processors = new Processors(power(counts, Kind.LOGIC), power(counts, Kind.CONTROL), power(counts, Kind.STORAGE), power(counts, Kind.CONVERSION));
        return structure;
    }

    private static int power(Map<Integer, Integer> counts, Kind kind) {
        return counts.getOrDefault(VERSATILE, 0) + SPECIAL_POWER * counts.getOrDefault(FIRST_SPECIAL + kind.ordinal(), 0);
    }

    /**
     * What a display for one kind of processor shows.
     *
     * @param steps 15 for its redstone signal and 10 for its picture
     */
    public int display(Kind kind, int steps) {
        return LogisticsCoreProcess.display(countOf(used, kind), countOf(processors, kind), steps);
    }

    private static int countOf(Processors processors, Kind kind) {
        return switch (kind) {
            case LOGIC -> processors.logic();
            case CONTROL -> processors.control();
            case STORAGE -> processors.storage();
            case CONVERSION -> processors.conversion();
        };
    }

    /** What a click tells, with the original's words. */
    List<Component> describe() {
        return List.of(line("power", "Power: %s EU", process.energy()),
                line("consumption", "Consumption: %s EU/t, plus more per moved Item/Fluid", processors.upkeep()),
                line("logic", "%s Logic Processors", processors.logic()),
                line("control", "%s Control Processors (Range: %sm, Cubic AoE)", processors.control(), processors.range()),
                line("storage", "%s Storage Processors (Note: For now useless)", processors.storage()),
                line("conversion", "%s Conversion Processors", processors.conversion()));
    }

    private static Component line(String key, String english, Object... values) {
        return Component.translatableWithFallback("message.gregtech.logistics_core." + key, english, values);
    }

    // Energy

    public EnergyReceiver energyReceiver(@Nullable Direction side) {
        return electricity;
    }

    @Override
    public EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return electricity;
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putIntArray("processors", toArray(processors));
        tag.putIntArray("used_processors", toArray(used));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"));
        processors = fromArray(tag.getIntArray("processors"));
        used = fromArray(tag.getIntArray("used_processors"));
    }

    private static int[] toArray(Processors processors) {
        return new int[] {processors.logic(), processors.control(), processors.storage(), processors.conversion()};
    }

    private static Processors fromArray(int[] counts) {
        return counts.length < Kind.values().length ? NONE : new Processors(counts[0], counts[1], counts[2], counts[3]);
    }
}
