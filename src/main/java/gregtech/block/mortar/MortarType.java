package gregtech.block.mortar;

import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;

import java.util.List;
import java.util.Locale;

/**
 * The mortars of the original mod. They only differ in what the pestle is made of.
 *
 * <p>The order is that of the original's design numbers. The names end up in saved worlds.
 */
public enum MortarType {
    STEEL("Steel"),
    NETHERITE("Netherite"),
    /** The original accepts every kind of sapphire and colours the pestle like the blue one. */
    SAPPHIRE("BlueSapphire"),
    DIAMOND("Diamond"),
    AMETHYST("Amethyst");

    private static final List<MachineDefinition> DEFINITIONS =
            MachineDefinitions.ofClass("MultiTileEntityMortar", mortar -> true);

    private final String pestle;

    MortarType(String pestle) {
        this.pestle = pestle;
    }

    /** The identifier path of the block. */
    public String path() {
        return "mortar/" + name().toLowerCase(Locale.ROOT);
    }

    /** The material that gives the pestle its colour. */
    public Material pestle() {
        return MaterialCatalog.get().material(pestle);
    }

    /** Strength, stack size and the colour of the bowl. */
    public MachineDefinition definition() {
        return DEFINITIONS.stream()
                .filter(mortar -> mortar.parameters().getInt("gt.design") == ordinal())
                .findFirst().orElseThrow(() -> new IllegalStateException("The original has no mortar for " + this));
    }
}
