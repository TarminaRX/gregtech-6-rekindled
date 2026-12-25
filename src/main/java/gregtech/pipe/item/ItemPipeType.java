package gregtech.pipe.item;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import net.minecraft.nbt.CompoundTag;

import java.util.Locale;

/**
 * One size of item pipe in one material, with the numbers of the exported data.
 *
 * @param restrictive whether it has rings of steel around it, which make it a hundred times as long for items
 * @param stepSize    how long it is for items looking for the shortest way
 * @param slots       how many stacks fit into it, and how many can pass in a second
 * @param color       of the material, as RGB
 */
public record ItemPipeType(
        MachineDefinition definition, Size size, boolean restrictive, Material material, long stepSize, int slots,
        float hardness, float resistance, int color) {
    /** Those that the original has. */
    public enum Size {
        MEDIUM(8),
        LARGE(12),
        HUGE(16);

        private final int diameter;

        Size(int diameter) {
            this.diameter = diameter;
        }

        /** In sixteenths of a block. */
        public int diameter() {
            return diameter;
        }

        /** The name of the texture on its open end. */
        public String texture() {
            return "pipe" + capitalized();
        }

        private String capitalized() {
            return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        }

        private static Size of(int diameter) {
            for (Size size : values()) if (size.diameter == diameter) return size;
            throw new IllegalArgumentException("No item pipe is %d/16 wide".formatted(diameter));
        }
    }

    private static final int SIXTEENTHS = 16;

    public static ItemPipeType of(MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        return new ItemPipeType(
                definition,
                Size.of(Math.round(parameters.getFloat("gt.diameter") * SIXTEENTHS)),
                parameters.getInt("gt.piperender") == 1,
                MaterialCatalog.get().material(parameters.getString("gt.material")),
                parameters.getLong("gt.pipesize"),
                parameters.getInt("gt.invsize"),
                parameters.getFloat("gt.hardness"),
                parameters.getFloat("gt.resistance"),
                parameters.getInt("gt.color"));
    }

    /** Medium and large fluid pipes are of the same forms, but of other materials. */
    public MaterialForm form() {
        return MaterialCatalog.get().form("pipe" + (restrictive ? "Restrictive" : "") + size.capitalized());
    }

    /** Its identifier, such as {@code item_pipe/brass/restrictive_large}. It ends up in saved worlds, so it must not change. */
    public String path() {
        return "item_pipe/" + ResourceNames.toSnakeCase(material.name()) + "/"
                + (restrictive ? "restrictive_" : "") + size.name().toLowerCase(Locale.ROOT);
    }
}
