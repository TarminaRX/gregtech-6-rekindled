package gregtech.machine.multiblock;

import gregtech.machine.multiblock.PartRole.Port;

/** The structures of the first three large machines, by the numbers of the original. */
public final class FirstStructures {
    private static final int FIRE_BRICKS = 18000;
    private static final int HEAT_TRANSMITTER = 18101;
    private static final int TOWER_PART = 18102;
    private static final int TOWER_HEIGHT = 8;
    private static final int HOLE = 1;

    public static final Structure COKE_OVEN = cokeOven();
    /** The warm and the cold one are built alike. */
    public static final Structure DISTILLATION_TOWER = distillationTower();

    private FirstStructures() {}

    private static Structure cokeOven() {
        PartRole role = PartRole.only(Port.ITEM_IN, Port.ITEM_OUT, Port.FLUID_IN, Port.FLUID_OUT, Port.ENERGY_IN, Port.ENERGY_OUT);
        Structure.Builder oven = new Structure.Builder();
        for (int up = -1; up <= 1; up++) {
            for (int right = -1; right <= 1; right++) {
                for (int back = 0; back <= 2; back++) oven.part(right, up, back, FIRE_BRICKS, 0, role);
            }
        }
        return oven.air(0, 0, 1).build();
    }

    /** Items and fluids go in at the bottom. All that is above only gives fluids, and has a row of holes at the back. */
    private static Structure distillationTower() {
        PartRole bottom = PartRole.only(Port.ITEM_IN, Port.ITEM_OUT, Port.FLUID_IN, Port.FLUID_OUT);
        Structure.Builder tower = new Structure.Builder();
        for (int right = -1; right <= 1; right++) {
            for (int back = 0; back <= 2; back++) {
                tower.part(right, -1, back, HEAT_TRANSMITTER, 0, PartRole.only(Port.ENERGY_IN));
                for (int up = 0; up < TOWER_HEIGHT; up++) {
                    tower.part(right, up, back, TOWER_PART, right == 0 && back == 2 ? HOLE : 0, up == 0 ? bottom : PartRole.only(Port.FLUID_OUT));
                }
            }
        }
        return tower.build();
    }
}
