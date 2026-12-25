package gregtech.machine.electric;

import gregtech.cover.Switchable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import gregtech.energy.EnergyType;
import gregtech.energy.MachineHazards;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Looks at the sky and the weather, and gives away what that is worth. Nothing is kept. */
public final class SolarPanelBlockEntity extends RotatingBlockEntity implements Switchable {
    /** Clouds and nights leave an eighth. */
    private static final int DIM = 8;
    /** How often it looks up without a reason. */
    private static final int TICKS_BETWEEN_LOOKS = 600;

    /** Light needs a moment to follow a change, so it looks up several times then. */
    private static final int LOOKS_AFTER_A_CHANGE = 20;

    private int looksLeft = LOOKS_AFTER_A_CHANGE;
    private boolean seesTheSky;
    /** Covers switch it off. It then gives nothing, and keeps looking as it did. */
    private boolean switchedOff;
    private long ticks;
    private final MachineHazards hazards = new MachineHazards();

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(GTElectric.SOLAR_PANEL_ENTITY.get(), pos, state);
    }

    /** Something next to it has changed. */
    void lookUp() {
        looksLeft = LOOKS_AFTER_A_CHANGE;
    }

    void tick() {
        if (switchedOff) return;
        if (looksLeft > 0 || ++ticks % TICKS_BETWEEN_LOOKS == 0) {
            looksLeft = Math.max(0, looksLeft - 1);
            seesTheSky = level.canSeeSky(worldPosition.above());
        }
        long energy = seesTheSky ? energyFromTheSky() : 0;
        show(getBlockState().setValue(SolarPanelBlock.ACTIVE, energy > 0));
        if (energy > 0) neighbours().insert(getBlockState().getValue(SolarPanelBlock.FACING), EnergyType.ELECTRICITY, energy, 1);
        // Made for the open sky, so rain and thunder do it no harm.
        hazards.check(this, level.getGameTime(), List.of(EnergyType.ELECTRICITY), (hazard, side) -> hazard == MachineHazards.Hazard.RAIN
                || hazard == MachineHazards.Hazard.THUNDER);
    }

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** When it is switched on, it looks at the sky again at once. */
    @Override
    public void switchOn(boolean on) {
        if (on == isSwitchedOn()) return;
        if (on) lookUp();
        switchedOff = !on;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (switchedOff) tag.putBoolean("switched_off", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        switchedOff = tag.getBoolean("switched_off");
    }

    private long energyFromTheSky() {
        if (level.isThundering()) return 0;
        long output = ((SolarPanelBlock) getBlockState().getBlock()).output();
        boolean isCloudy = level.isRaining()
                && level.getBiome(worldPosition).value().getModifiedClimateSettings().downfall() > 0;
        if (level.isDay()) return isCloudy ? output / DIM : output;
        return isCloudy ? 0 : output / DIM;
    }
}
