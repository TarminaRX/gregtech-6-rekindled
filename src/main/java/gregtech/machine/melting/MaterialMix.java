package gregtech.machine.melting;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Several materials in one pot.
 *
 * <p>The order matters: whatever went in first is poured first.
 */
public final class MaterialMix {
    private static final class Part {
        final Material material;
        long amount;

        Part(Material material, long amount) {
            this.material = material;
            this.amount = amount;
        }
    }

    private final List<Part> parts = new ArrayList<>();

    /** Adds to what is there already, or puts it last. */
    public void add(Material material, long amount) {
        if (amount == 0) return;
        for (Part part : parts) {
            if (part.material == material) {
                part.amount += amount;
                return;
            }
        }
        parts.add(new Part(material, amount));
    }

    public void addAll(Collection<MaterialAmount> amounts) {
        amounts.forEach(part -> add(MaterialCatalog.get().material(part.material()), part.amount()));
    }

    /** Takes some away. A material of which nothing is left keeps its place until {@link #removeEmpty}. */
    public void remove(Material material, long amount) {
        add(material, -amount);
    }

    /** Takes all of a material away, and returns how much that was. */
    public long removeAll(Material material) {
        long amount = amountOf(material);
        parts.removeIf(part -> part.material == material);
        return amount;
    }

    public void removeEmpty() {
        parts.removeIf(part -> part.amount <= 0);
    }

    public void clear() {
        parts.clear();
    }

    public long amountOf(Material material) {
        for (Part part : parts) if (part.material == material) return part.amount;
        return 0;
    }

    /** What is inside at the moment. Later changes do not show in this list. */
    public List<Material> materials() {
        return parts.stream().map(part -> part.material).toList();
    }

    public List<MaterialAmount> amounts() {
        return parts.stream().map(part -> new MaterialAmount(part.material.name(), part.amount)).toList();
    }

    public boolean isEmpty() {
        return parts.isEmpty();
    }

    public long total() {
        long total = 0;
        for (Part part : parts) total += part.amount;
        return total;
    }

    /** In kilograms. */
    public double weight() {
        double weight = 0;
        for (Part part : parts) weight += part.material.weightOf(part.amount);
        return weight;
    }

    /** The material that swims on top, or null if there is nothing. */
    public Material lightest() {
        Material lightest = null;
        for (Part part : parts) if (lightest == null || part.material.density() < lightest.density()) lightest = part.material;
        return lightest;
    }
}
