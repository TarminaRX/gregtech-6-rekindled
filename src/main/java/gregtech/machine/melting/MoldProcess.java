package gregtech.machine.melting;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;

import java.util.Optional;
import java.util.function.BiPredicate;

/** Metal in a mold: how much goes in, how it cools and what comes out. Temperatures are in Kelvin. */
public final class MoldProcess {
    private static final long COOLING_PER_TICK = 5;

    /** What was cast, still without a check whether such an item exists. */
    public record Casting(MaterialForm form, Material material, int count) {}

    public enum State {
        EMPTY, MOLTEN, SOLID,
        /** The metal boils, or is too hot for the mold. Both are lost. */
        MOLD_MELTED
    }

    private final long maximumTemperature;
    private final boolean acidProof;
    /** The only form it casts, or null if that depends on the shape. */
    private final MaterialForm onlyForm;
    private int shape;
    private long temperature = CrucibleProcess.ROOM_TEMPERATURE;
    private Material content;
    private long amount;

    /** @param mold what the mold is made of */
    public MoldProcess(Material mold, boolean acidProof) {
        this(mold, acidProof, null);
    }

    /** @param onlyForm what it casts, no matter its shape */
    public MoldProcess(Material mold, boolean acidProof, MaterialForm onlyForm) {
        this.onlyForm = onlyForm;
        this.maximumTemperature = CrucibleProcess.maximumTemperatureOf(mold);
        this.acidProof = acidProof;
    }

    public long maximumTemperature() {
        return maximumTemperature;
    }

    public int shape() {
        return shape;
    }

    public void setShape(int shape) {
        this.shape = shape;
    }

    public long temperature() {
        return temperature;
    }

    public void setTemperature(long temperature) {
        this.temperature = temperature;
    }

    /** The material in the mold, or null. It stays until the finished piece is taken out. */
    public Material content() {
        return content;
    }

    /** What has not become an item yet. */
    public long amount() {
        return amount;
    }

    /** Restores a saved state, except for the shape. */
    public void load(long temperature, Material content, long amount) {
        this.temperature = temperature;
        this.content = content;
        this.amount = amount;
    }

    public boolean isMolten() {
        return content != null && temperature >= content.meltingPoint();
    }

    /**
     * Fills the whole mold, or does nothing.
     *
     * @param exists whether there is an item for a form of a material
     * @return how much it took
     */
    public long fill(Material material, long available, long pouredTemperature, BiPredicate<MaterialForm, Material> exists) {
        if (!acidProof && material.hasTag(MaterialTags.ACID)) return 0;
        long taken = amountTaken(material, available, exists);
        if (taken > 0) pour(material, pouredTemperature);
        return taken;
    }

    /** How much of a material would fill it, or 0 if it is not empty, if there is too little or if nothing comes of it. */
    public long amountTaken(Material material, long available, BiPredicate<MaterialForm, Material> exists) {
        if (content != null || available <= 0) return 0;
        MaterialAmount solid = material.resultOf(ProcessingStep.SOLIDIFYING);
        Material result = MaterialCatalog.get().material(solid.material());
        Optional<MaterialForm> form = formOf(result);
        if (form.isEmpty() || !exists.test(form.get(), result)) return 0;
        long taken = MaterialUnits.convert(requiredAmount(), MaterialUnits.UNIT, solid.amount(), Rounding.UP);
        return available < taken ? 0 : taken;
    }

    /** Fills it without asking. See {@link #amountTaken} for whether that makes sense. */
    public void pour(Material material, long pouredTemperature) {
        content = material;
        amount = requiredAmount();
        temperature = pouredTemperature;
    }

    private Optional<MaterialForm> formOf(Material material) {
        return onlyForm != null ? Optional.of(onlyForm) : MoldShapes.formOf(shape, material);
    }

    private long requiredAmount() {
        return onlyForm != null ? onlyForm.amount() : MoldShapes.amountFor(shape);
    }

    /** Call this once the finished piece is gone. */
    public void empty(long outside) {
        content = null;
        amount = 0;
        temperature = outside;
    }

    /** @param outside temperature of the surroundings */
    public State cool(long outside) {
        temperature += Math.clamp(outside - temperature, -COOLING_PER_TICK, COOLING_PER_TICK);
        if (content == null) return State.EMPTY;
        if (temperature > content.boilingPoint() || temperature > maximumTemperature) return State.MOLD_MELTED;
        if (isMolten()) return State.MOLTEN;
        content = MaterialCatalog.get().material(content.resultOf(ProcessingStep.SOLIDIFYING).material());
        return State.SOLID;
    }

    /** The finished piece, once the metal is solid. It can be taken only once. */
    public Optional<Casting> takeCasting() {
        if (content == null || amount <= 0) return Optional.empty();
        Optional<Casting> casting = formOf(content)
                .map(form -> new Casting(form, content, (int) (amount / form.amount())));
        amount = 0;
        return casting;
    }
}
