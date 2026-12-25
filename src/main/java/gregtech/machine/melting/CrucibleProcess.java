package gregtech.machine.melting;

import gregtech.machine.multiblock.process.CrucibleSize;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;

import java.util.List;

/**
 * What goes on inside a smelting crucible of any {@link CrucibleSize}: heating up, melting, alloying and boiling.
 *
 * <p>Temperatures are in Kelvin. Call {@link #beginTick}, then add what falls in, then {@link #finishTick}.
 */
public final class CrucibleProcess {
    /** Of a crucible that is a single block. */
    public static final long CAPACITY = CrucibleSize.SMALL.capacity();
    /** One unit of heat warms this much by one Kelvin. */
    private static final long KILOGRAMS_PER_ENERGY = 100;
    private static final double DENSITY_OF_AIR = 0.0012;
    /** Things that burn, but do not melt, go up in flames at 40 °C. */
    private static final long BURNING_POINT = 313;
    private static final int TICKS_UNTIL_COOLING = 100;
    private static final int TICKS_PER_KELVIN_LOST = 10;
    /** Cold surroundings never matter below this. */
    private static final long LOWEST_TEMPERATURE = 200;
    /** What everything starts out with until it knows better. */
    static final long ROOM_TEMPERATURE = 293;
    /** This close to its limit, a crucible starts to glow. */
    private static final long WARNING_MARGIN = 100;
    private static final Material AIR = MaterialCatalog.get().material("Air");

    /** What happens to the world around a crucible. */
    public interface Surroundings {
        /** Something disappears harmlessly. */
        void fizz();

        /** A material boils or burns away. */
        void boilAway(Material material, long amount);

        /** The crucible explodes. Nothing of it is left. */
        void explode(long strength);

        /** Acid has eaten the crucible. */
        void dissolve();

        /** The crucible has become too hot and melts itself. */
        void meltDown(long temperature);
    }

    private final CrucibleSize size;
    private final long maximumTemperature;
    private final double ownWeight;
    private final boolean acidProof;
    private final MaterialMix contents = new MaterialMix();
    private long energy;
    private long temperature = ROOM_TEMPERATURE;
    private long previousTemperature;
    private int ticksUntilCooling = TICKS_UNTIL_COOLING;
    private List<Material> materialsAtStart = List.of();

    /** A crucible that is a single block. */
    public CrucibleProcess(Material crucible, boolean acidProof) {
        this(CrucibleSize.SMALL, crucible, acidProof);
    }

    /** @param crucible what the crucible is made of */
    public CrucibleProcess(CrucibleSize size, Material crucible, boolean acidProof) {
        this.size = size;
        this.maximumTemperature = size.maximumTemperature(crucible.meltingPoint());
        this.ownWeight = crucible.weightOf(size.ownAmount());
        this.acidProof = acidProof;
    }

    /** How hot a small crucible of a material can get before it melts itself. Molds have the same limit. */
    public static long maximumTemperatureOf(Material material) {
        return CrucibleSize.SMALL.maximumTemperature(material.meltingPoint());
    }

    public long maximumTemperature() {
        return maximumTemperature;
    }

    /** What the empty crucible weighs, in kilograms. All of that has to be heated. */
    public double ownWeight() {
        return ownWeight;
    }

    public MaterialMix contents() {
        return contents;
    }

    public long temperature() {
        return temperature;
    }

    public long previousTemperature() {
        return previousTemperature;
    }

    public long energy() {
        return energy;
    }

    /** For a crucible that was just placed. */
    public void setTemperature(long temperature) {
        this.temperature = temperature;
    }

    /** Restores a saved state, except for the contents. */
    public void load(long energy, long temperature, long previousTemperature) {
        this.energy = energy;
        this.temperature = temperature;
        this.previousTemperature = previousTemperature;
    }

    public boolean isOverheating() {
        return temperature + WARNING_MARGIN > maximumTemperature;
    }

    public boolean isMolten(Material material) {
        return temperature >= material.meltingPoint();
    }

    /** @param amount below 0 for cold */
    public void addHeat(long amount) {
        energy += amount;
    }

    /** Blows in air, which is what turns iron into steel. It only stays for a tick, and only if there is space for it. */
    public void blowAir(long strength) {
        long amount = Math.min(size.capacity() - contents.total(), strength * (MaterialUnits.UNIT / 1000));
        if (amount > 0) add(List.of(new MaterialAmount(AIR.name(), amount)), temperature);
    }

    /**
     * Puts something in, which also changes the temperature.
     *
     * @return false if there is no space for all of it. Then nothing happens
     */
    public boolean add(List<MaterialAmount> added, long addedTemperature) {
        MaterialMix mix = new MaterialMix();
        mix.addAll(added);
        if (contents.total() + mix.total() > size.capacity()) return false;

        double weightBefore = ownWeight + contents.weight();
        double weightAfter = weightBefore + mix.weight();
        if (weightAfter > 0) {
            long difference = MaterialUnits.convert(
                    Math.abs(temperature - addedTemperature), (long) weightAfter, (long) weightBefore, Rounding.DOWN);
            temperature = addedTemperature + (temperature > addedTemperature ? difference : -difference);
        }
        for (Material material : mix.materials()) {
            boolean wasMolten = addedTemperature >= material.meltingPoint();
            long amount = mix.amountOf(material);
            if (isMolten(material) == wasMolten) contents.add(material, amount);
            else convert(material, amount, isMolten(material), contents);
        }
        return true;
    }

    public void beginTick() {
        materialsAtStart = contents.materials();
    }

    /** @param outside temperature of the surroundings */
    public void finishTick(long outside, Surroundings surroundings) {
        boolean hasNewContents = !materialsAtStart.equals(contents.materials());
        Alloying.alloy(contents, temperature);
        contents.removeAll(AIR);
        contents.removeEmpty();
        if (!changeStates(hasNewContents, surroundings)) return;

        previousTemperature = temperature;
        heatUp();
        boolean isTime = ticksUntilCooling <= 0;
        if (isTime) ticksUntilCooling = TICKS_PER_KELVIN_LOST;
        adapt(outside, isTime);
        if (temperature > maximumTemperature) {
            contents.clear();
            surroundings.meltDown(temperature);
        }
    }

    /** @return false if the crucible is gone */
    private boolean changeStates(boolean hasNewContents, Surroundings surroundings) {
        MaterialMix changed = new MaterialMix();
        for (Material material : contents.materials()) {
            if (material.density() <= DENSITY_OF_AIR) {
                contents.removeAll(material);
                surroundings.fizz();
            } else if (temperature >= material.boilingPoint() || burnsAway(material)) {
                long amount = contents.removeAll(material);
                surroundings.boilAway(material, amount);
                if (material.hasTag(MaterialTags.EXPLOSIVE)) {
                    contents.clear();
                    surroundings.explode(scale(amount, size.capacity(), size.strongestExplosion()));
                    return false;
                }
            } else if (!acidProof && material.hasTag(MaterialTags.ACID)) {
                contents.clear();
                surroundings.dissolve();
                return false;
            } else {
                boolean wasMolten = previousTemperature >= material.meltingPoint();
                if (hasNewContents || isMolten(material) != wasMolten) {
                    convert(material, contents.removeAll(material), isMolten(material), changed);
                }
            }
        }
        for (Material material : changed.materials()) contents.add(material, changed.amountOf(material));
        contents.removeAll(AIR);
        return true;
    }

    private boolean burnsAway(Material material) {
        return temperature > BURNING_POINT && material.hasTag(MaterialTags.FLAMMABLE)
                && !material.hasTag(MaterialTags.UNBURNABLE) && !material.hasTag(MaterialTags.MELTING);
    }

    /** Melts or solidifies an amount, which can make something else of it. Ore becomes metal that way. */
    private static void convert(Material material, long amount, boolean melt, MaterialMix target) {
        MaterialAmount result = material.resultOf(melt ? ProcessingStep.SMELTING : ProcessingStep.SOLIDIFYING);
        // Whole units apart from the rest, because the product of both numbers would be too large for a full large crucible.
        long rest = MaterialUnits.convert(amount % MaterialUnits.UNIT, MaterialUnits.UNIT, result.amount(), Rounding.DOWN);
        target.add(MaterialCatalog.get().material(result.material()), amount / MaterialUnits.UNIT * result.amount() + rest);
    }

    /** Takes on the temperature around it, one Kelvin at a time. An incomplete large crucible does nothing else. */
    public void adapt(long outside, boolean isTime) {
        if (isTime) temperature += Long.signum(outside - temperature);
        temperature = Math.max(temperature, Math.min(LOWEST_TEMPERATURE, outside));
    }

    private void heatUp() {
        long energyPerKelvin = 1 + (long) ((ownWeight + contents.weight()) / KILOGRAMS_PER_ENERGY);
        long gained = energy / energyPerKelvin;
        if (ticksUntilCooling > 0) ticksUntilCooling--;
        if (gained == 0) return;
        energy -= gained * energyPerKelvin;
        temperature += gained;
        ticksUntilCooling = TICKS_UNTIL_COOLING;
    }

    /** How full it is on a scale up to {@code steps}. Only an empty crucible gives 0. */
    public int fillLevel(int steps) {
        return (int) scale(contents.total(), size.capacity(), steps);
    }

    private static long scale(long value, long maximum, int steps) {
        if (value <= 0) return 0;
        if (value >= maximum) return steps;
        return 1 + value * (steps - 1) / maximum;
    }
}
