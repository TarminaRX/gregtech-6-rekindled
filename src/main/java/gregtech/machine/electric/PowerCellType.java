package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.processing.PacketLimits;
import net.minecraft.nbt.CompoundTag;

import java.util.Locale;

/**
 * A power cell or a ZPM: something like a battery that nothing can charge.
 *
 * @param path  its identifier. It ends up in saved worlds, so it must not change
 * @param cell  how much it holds, which is nothing for an empty one
 * @param color of the whole cell, as long as anything is in it
 */
public record PowerCellType(MachineDefinition definition, String path, Shape shape, EnergyType energyType, BatteryCell cell, int color) {
    /** Those of a shape share their pictures. */
    public enum Shape {
        POWER_CELL("MultiTileEntityPowerCell", 6, 16),
        ANEUTRONIC_FUSION_CELL("MultiTileEntityAneutronicFusion", 4, 4),
        ZPM("MultiTileEntityZPM", 4, 12);

        private final String originalClass;
        private final int margin;
        private final int height;

        Shape(String originalClass, int margin, int height) {
            this.originalClass = originalClass;
            this.margin = margin;
            this.height = height;
        }

        public String originalClass() {
            return originalClass;
        }

        /** What is free on its four sides, in sixteenths of a block. */
        public int margin() {
            return margin;
        }

        public int height() {
            return height;
        }

        public String path() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How many steps its glow has. They are also the light it gives. */
    public static final int STEPS = 15;
    private static final int WHITE = 0xFFFFFF;

    public static PowerCellType of(Shape shape, MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        String path = shape == Shape.ZPM ? shape.path() : shape.path() + "/" + definition.materialPath().replace('-', '_');
        return new PowerCellType(definition, path, shape, EnergyType.ofOriginal(parameters.getString("gt.energy.accepted")),
                new BatteryCell(parameters.getLong("gt.capacity"), new PacketLimits(
                        parameters.getLong("gt.input.min"), parameters.getLong("gt.input"), parameters.getLong("gt.input.max"))),
                parameters.contains("gt.color") ? parameters.getInt("gt.color") : WHITE);
    }

    /** Whether it comes filled and becomes an empty one once it has been used up. */
    public boolean isFuel() {
        return shape != Shape.ZPM && cell.capacity() > 0;
    }

    /** Which step of its glow it shows. */
    public int charge(long stored) {
        if (stored <= 0) return 0;
        // Both ends are special: it only looks empty if it is, and only full if it is.
        return stored >= cell.capacity() ? STEPS : (int) (1 + stored * (STEPS - 1) / cell.capacity());
    }

    /** What is left after some of it was used. The rest of a power cell is lost once it is too little for a packet of the usual size. */
    public long rest(long stored) {
        return isFuel() && stored < cell.limits().maximum() ? 0 : stored;
    }

    /** Dark ones have half of their colour. */
    public int colorAt(int charge) {
        return charge > 0 ? color : color >> 1 & 0x7F7F7F;
    }
}
