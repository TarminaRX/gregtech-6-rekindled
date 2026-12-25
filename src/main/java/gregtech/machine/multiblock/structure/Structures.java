package gregtech.machine.multiblock.structure;

import gregtech.machine.multiblock.PartRole;
import gregtech.machine.multiblock.PartRole.Port;
import gregtech.machine.multiblock.Structure;
import gregtech.machine.multiblock.Structure.Content;
import gregtech.machine.multiblock.Structure.Part;

import java.util.Map;

import static gregtech.machine.multiblock.PartRole.NOTHING;
import static gregtech.machine.multiblock.PartRole.only;
import static gregtech.machine.multiblock.structure.Layout.AIR;
import static gregtech.machine.multiblock.structure.Layout.anyOf;
import static gregtech.machine.multiblock.structure.Layout.part;

/** What each large machine is built of, by the number of its main block in the original. */
public final class Structures {
    private static final PartRole ENERGY_IN = only(Port.ENERGY_IN);
    private static final PartRole ENERGY_OUT = only(Port.ENERGY_OUT);
    private static final PartRole FLUID_IN = only(Port.FLUID_IN);
    private static final PartRole FLUID_OUT = only(Port.FLUID_OUT);
    private static final PartRole FLUIDS = only(Port.FLUID_IN, Port.FLUID_OUT);
    private static final PartRole GOODS_IN = only(Port.ITEM_IN, Port.FLUID_IN);
    private static final PartRole GOODS_OUT = only(Port.ITEM_OUT, Port.FLUID_OUT);
    /** Items and fluids, in and out. */
    private static final PartRole GOODS = only(Port.ITEM_IN, Port.ITEM_OUT, Port.FLUID_IN, Port.FLUID_OUT);
    private static final PartRole GOODS_AND_ENERGY =
            only(Port.ITEM_IN, Port.ITEM_OUT, Port.FLUID_IN, Port.FLUID_OUT, Port.ENERGY_IN, Port.ENERGY_OUT);

    private static final int FIRE_BRICKS = 18000;
    private static final int STAINLESS_STEEL = 18002;
    private static final int TUNGSTENSTEEL = 18003;
    private static final int TUNGSTEN = 18004;
    private static final int TITANIUM = 18006;
    private static final int INVAR = 18007;
    private static final int GALVANIZED_STEEL = 18008;
    private static final int STEEL = 18009;
    private static final int DENSE_STAINLESS_STEEL = 18022;
    private static final int DENSE_TUNGSTENSTEEL = 18023;
    private static final int DENSE_TUNGSTEN = 18024;
    private static final int DENSE_ADAMANTIUM = 18025;
    private static final int DENSE_TITANIUM = 18026;
    private static final int DENSE_INVAR = 18027;
    private static final int DENSE_GALVANIZED_STEEL = 18028;
    private static final int DENSE_STEEL = 18029;
    private static final int DENSE_LEAD = 18031;
    private static final int COPPER_COIL = 18040;
    private static final int NIOBIUM_TITANIUM_COIL = 18041;
    private static final int NICHROME_COIL = 18042;
    private static final int CARBORUNDUM_COIL = 18043;
    private static final int OSMIUM_COIL = 18044;
    private static final int IRIDIUM_COIL = 18045;
    private static final int CENTRIFUGE_PART = 18100;
    private static final int HEAT_TRANSMITTER = 18101;
    private static final int DISTILLATION_TOWER_PART = 18102;
    private static final int DRILL_HEAD = 18103;
    private static final int LIGHTNING_ROD = 18104;
    private static final int ELECTROLYZER_PART = 18105;
    private static final int SLUICE_PART = 18106;
    private static final int CRUSHER_WHEELS = 18107;
    private static final int SHREDDER_BLADES = 18108;
    private static final int VERSATILE = 18200;
    private static final int LOGIC = 18201;
    private static final int CONTROL = 18202;
    private static final int STORAGE = 18203;
    private static final int CONVERSION = 18204;
    private static final int VENTILATION = 18299;

    private Structures() {}

    /** The machine at rest, with its front to the north. */
    public static Structure of(int mainBlock) {
        return of(mainBlock, Front.NORTH, false);
    }

    /**
     * Most machines are the same in all directions. The looks of parts of a centrifuge, sluice, crusher and shredder are not,
     * and neither are tanks, turbines, dynamos and logistics cores that face up or down.
     *
     * <p>Where parts can be chosen, {@link #fits} says which mixtures are enough. A lightning rod is without rods here, see
     * {@link #lightningRod}. A bedrock drill also needs bedrock, or one of its ores, in the 3x3 places at {@code up = -5}.
     *
     * @param front   where it points. Must be a direction that the machine can have
     * @param working makes some parts look different. This is the original's {@code mActive}, but {@code mRunning} for
     *                crushers and shredders. The upper parts of an electrolyzer get any of the designs 2 to 7 then, each at
     *                random whenever the original looks at them. Here it is 2
     */
    public static Structure of(int mainBlock, Front front, boolean working) {
        return switch (mainBlock) {
            case 17000 -> shell(Box.behind(front, 1, 3), part(FIRE_BRICKS, GOODS_AND_ENERGY));
            case 17100 -> centrifuge(front);
            case 17101, 17111 -> distillationTower();
            case 17102 -> new Layout()
                    .layer(1, 1, 0, part(STAINLESS_STEEL, GOODS_OUT))
                    .layer(1, 1, 1, part(STAINLESS_STEEL, GOODS_IN))
                    .column(0, 1, 0, 1, part(STAINLESS_STEEL, 3, ENERGY_IN)).build();
            case 17103 -> new Layout()
                    .layer(1, 1, 0, part(ELECTROLYZER_PART, 1, only(Port.ITEM_IN, Port.FLUID_IN, Port.ENERGY_IN)))
                    .layer(1, 1, 1, part(ELECTROLYZER_PART, working ? 2 : 0, GOODS_OUT)).build();
            case 17104, 17105 -> new Layout().block(2, 2, 0, 1, part(STAINLESS_STEEL, GOODS)).build();
            case 17106 -> new Layout()
                    .block(1, 1, 0, 2, part(INVAR, GOODS_AND_ENERGY))
                    .layer(1, 1, 1, anyOf(NOTHING, NICHROME_COIL, CARBORUNDUM_COIL))
                    .set(0, 1, 1, AIR).build();
            case 17107 -> sluice(front, working);
            case 17108 -> crusher(CRUSHER_WHEELS, front, working);
            case 17109 -> crusher(SHREDDER_BLADES, front, working);
            case 17110 -> shell(Box.upright(1, 1, 0, 2), part(DENSE_TUNGSTENSTEEL, GOODS_AND_ENERGY));
            case 17112 -> shell(Box.upright(1, 1, 0, 2), part(DENSE_STAINLESS_STEEL, GOODS_AND_ENERGY));
            case 17113 -> new Layout()
                    .layer(2, 2, -1, part(HEAT_TRANSMITTER, ENERGY_IN))
                    .block(2, 2, 0, 1, part(STAINLESS_STEEL, GOODS))
                    .column(0, 4, 0, 1, part(STAINLESS_STEEL, 7, GOODS)).build();
            case 17114 -> squeezer();
            case 17197 -> new Layout()
                    .layer(1, 0, 0, part(DENSE_TUNGSTEN, only(Port.ITEM_IN, Port.FLUID_IN, Port.ENERGY_IN)))
                    .layer(1, 0, 1, part(HEAT_TRANSMITTER, NOTHING))
                    .set(0, 1, 0, part(DENSE_TUNGSTEN, NOTHING)).build();
            case 17198 -> fusionReactor(working);
            case 17199 -> matterFabricator();
            case 17201, 17202, 17203, 17204, 17205 -> boiler(denseWall(mainBlock));
            case 17211, 17212, 17213, 17214 -> turbine(front, denseWall(mainBlock), FLUID_IN, FLUID_OUT, FLUIDS);
            case 17231, 17232, 17233, 17234 -> turbine(front, denseWall(mainBlock), GOODS_IN, GOODS_OUT, GOODS);
            case 17221, 17222, 17223, 17224 -> dynamo(front, denseWall(mainBlock));
            case 17302, 17303, 17304, 17305, 17306, 17307, 17309, 17312 -> crucible(mainBlock + 700);
            case 17996 -> vanDeGraaff();
            case 17997 -> logisticsCore(front);
            case 17998 -> lightningRod(0);
            case 17999 -> new Layout()
                    .layer(1, 0, -4, part(DRILL_HEAD, NOTHING))
                    .block(1, 0, -3, 0, part(DENSE_TITANIUM, FLUID_IN))
                    .fill(Box.upright(1, 0, -1, -1), (right, up, back) -> (right == 0) != (back == 0) ? part(DENSE_TITANIUM, 3, ENERGY_IN) : null).build();
            default -> {
                if (isSmallTank(mainBlock)) yield shell(Box.behind(front, 1, 3), part(mainBlock + 1000, FLUIDS));
                if (isLargeTank(mainBlock)) yield shell(Box.behind(front, 2, 5), part(mainBlock + 960, FLUIDS));
                throw unknown(mainBlock);
            }
        };
    }

    /** The original counts the rods on top as far as they go without a gap. More of them make it better. */
    public static Structure lightningRod(int rods) {
        return new Layout()
                .fill(Box.upright(1, 0, 0, 4), (right, up, back) -> part(up % 2 == 0 ? TUNGSTEN : NIOBIUM_TITANIUM_COIL, NOTHING))
                .column(0, 0, 5, 4 + rods, part(LIGHTNING_ROD, NOTHING)).build();
    }

    /**
     * Whether the parts that were chosen go together. Only matters once each place has one of the parts it allows.
     *
     * @param counts how often each part is in the machine, by its number in the original
     */
    public static boolean fits(int mainBlock, Map<Integer, Integer> counts) {
        return switch (mainBlock) {
            case 17106 -> !has(counts, NICHROME_COIL, 1) || !has(counts, CARBORUNDUM_COIL, 1);
            case 17198 -> has(counts, VERSATILE, 3) && has(counts, LOGIC, 12) && has(counts, CONTROL, 12);
            case 17199 -> has(counts, CONTROL, 4) && has(counts, CONVERSION, 4);
            // A versatile processor does a bit of everything.
            case 17997 -> has(counts, VERSATILE, 1)
                    || has(counts, LOGIC, 1) && has(counts, CONTROL, 1) && has(counts, STORAGE, 1) && has(counts, CONVERSION, 1);
            default -> true;
        };
    }

    private static boolean has(Map<Integer, Integer> counts, int number, int atLeast) {
        return counts.getOrDefault(number, 0) >= atLeast;
    }

    /** Walls around air. */
    private static Structure shell(Box box, Part wall) {
        Box inside = new Box(box.minRight() + 1, box.minUp() + 1, box.minBack() + 1, box.maxRight() - 1, box.maxUp() - 1, box.maxBack() - 1);
        return new Layout().fill(box, wall).fill(inside, AIR).build();
    }

    /** The eight outer columns are numbered from north to south, in each row from west to east. */
    private static Structure centrifuge(Front front) {
        return new Layout().fill(Box.upright(1, 1, 0, 1), (right, up, back) -> {
            int number = 5 + front.x(right, back - 1) + 3 * front.z(right, back - 1);
            return number == 5 ? part(CENTRIFUGE_PART, ENERGY_IN) : part(CENTRIFUGE_PART, number < 5 ? number : number - 1, GOODS);
        }).build();
    }

    /** The column in the middle of the back shows the outputs. */
    private static Structure distillationTower() {
        return new Layout()
                .layer(1, 1, -1, part(HEAT_TRANSMITTER, ENERGY_IN))
                .layer(1, 1, 0, part(DISTILLATION_TOWER_PART, GOODS))
                .block(1, 1, 1, 7, part(DISTILLATION_TOWER_PART, FLUID_OUT))
                .set(0, 0, 2, part(DISTILLATION_TOWER_PART, 1, GOODS))
                .column(0, 2, 1, 7, part(DISTILLATION_TOWER_PART, 1, FLUID_OUT)).build();
    }

    private static Structure sluice(Front front, boolean working) {
        int flow = front.ordinal() - Front.NORTH.ordinal() + (working ? 4 : 0);
        Part energy = part(TITANIUM, 3, ENERGY_IN);
        return new Layout()
                .fill(new Box(-1, 0, 0, 1, 1, 6), part(TITANIUM, NOTHING))
                .fill(new Box(-1, 0, 0, 1, 0, 0), part(TITANIUM, 1, GOODS_OUT))
                .set(-1, 1, 5, energy).set(1, 1, 5, energy)
                .fill(new Box(-1, 2, 0, 1, 2, 5), part(SLUICE_PART, flow, NOTHING))
                .fill(new Box(-1, 2, 6, 1, 2, 6), part(SLUICE_PART, flow, GOODS_IN)).build();
    }

    /** Also the shredder. Axles go in from the left and the right. */
    private static Structure crusher(int wheels, Front front, boolean working) {
        int turning = (front == Front.WEST || front == Front.EAST ? 2 : 0) + (working ? 1 : 0);
        Part energy = part(TUNGSTENSTEEL, 3, ENERGY_IN);
        return new Layout()
                .layer(2, 2, 0, part(TUNGSTENSTEEL, GOODS_OUT))
                .block(2, 2, 1, 2, part(TUNGSTENSTEEL, NOTHING))
                .layer(1, 2, 1, part(wheels, turning, NOTHING))
                .layer(1, 2, 2, part(wheels, turning, GOODS_IN))
                .set(-2, 1, 2, energy).set(2, 1, 2, energy).build();
    }

    private static Structure squeezer() {
        Part energy = part(STEEL, 3, ENERGY_IN);
        return new Layout()
                .layer(2, 2, 0, part(STEEL, GOODS_OUT))
                .layer(2, 2, 1, part(STEEL, NOTHING))
                .layer(1, 2, 1, AIR)
                .set(-2, 1, 2, energy).set(2, 1, 2, energy)
                .layer(2, 2, 2, part(STEEL, GOODS_IN)).build();
    }

    /** Pipes come out in the middle of the top and of the sides. */
    private static Structure boiler(int wall) {
        Part pipe = part(wall, 1, FLUID_OUT);
        return new Layout()
                .layer(1, 1, -1, part(HEAT_TRANSMITTER, ENERGY_IN))
                .layer(1, 1, 0, part(wall, FLUID_IN))
                .block(1, 1, 1, 2, part(wall, FLUID_OUT))
                .set(-1, 1, 1, pipe).set(1, 1, 1, pipe).set(0, 1, 0, pipe).set(0, 1, 2, pipe).set(0, 2, 1, pipe)
                .set(0, 1, 1, AIR).build();
    }

    /** Takes in through the slice with the main block, lets out through the lowest layer, and turns an axle at the back. */
    private static Structure turbine(Front front, int wall, PartRole in, PartRole out, PartRole both) {
        Box box = Box.behind(front, 1, 4);
        return new Layout().fill(box, (right, up, back) -> {
            boolean lowest = up == box.minUp();
            return switch (depth(front, up, back)) {
                case 0 -> part(wall, lowest ? both : in);
                case 3 -> isAxis(front, right, up, back) ? part(wall, 3, ENERGY_OUT) : part(wall, lowest ? out : NOTHING);
                default -> part(wall, lowest ? out : NOTHING);
            };
        }).build();
    }

    private static Structure dynamo(Front front, int wall) {
        return new Layout().fill(Box.behind(front, 1, 4), (right, up, back) -> switch (depth(front, up, back)) {
            case 0 -> part(wall, NOTHING);
            case 3 -> isAxis(front, right, up, back) ? part(wall, 2, ENERGY_OUT) : part(wall, NOTHING);
            default -> part(COPPER_COIL, NOTHING);
        }).build();
    }

    /** How many places it is from the front into the machine. */
    private static int depth(Front front, int up, int back) {
        return front.isVertical() ? Math.abs(up) : back;
    }

    /** Whether the place is straight behind the main block. */
    private static boolean isAxis(Front front, int right, int up, int back) {
        return right == 0 && (front.isVertical() ? back : up) == 0;
    }

    private static Structure crucible(int wall) {
        return new Layout()
                .layer(1, 0, 0, part(wall, 4, ENERGY_IN))
                .layer(1, 0, 1, part(wall, 4, only(Port.CRUCIBLE)))
                .layer(1, 0, 2, part(wall, 4, GOODS))
                .column(0, 0, 1, 2, AIR).build();
    }

    private static Structure matterFabricator() {
        return new Layout()
                .block(2, 2, 0, 4, part(DENSE_LEAD, GOODS_AND_ENERGY))
                .block(1, 2, 1, 3, part(OSMIUM_COIL, GOODS_AND_ENERGY))
                .set(0, 2, 2, AIR)
                .layer(2, 2, 5, part(VENTILATION, NOTHING))
                .layer(1, 2, 5, anyOf(NOTHING, CONTROL, CONVERSION))
                .set(0, 5, 2, part(VERSATILE, NOTHING)).build();
    }

    private static Structure logisticsCore(Front front) {
        int middleUp = front == Front.DOWN ? 2 : front == Front.UP ? -2 : 0;
        int middleBack = front.isVertical() ? 0 : 2;
        Content frame = part(GALVANIZED_STEEL, only(Port.LOGISTICS, Port.ENERGY_IN));
        // Galvanized steel does nothing inside, but fills the place.
        Content processor = anyOf(NOTHING, VERSATILE, LOGIC, CONTROL, STORAGE, CONVERSION, GALVANIZED_STEEL);
        return new Layout().fill(Box.behind(front, 2, 5), (right, up, back) -> {
            int edges = edges(right, up - middleUp, back - middleBack);
            return edges == 0 ? processor : edges == 1 ? part(VENTILATION, only(Port.LOGISTICS)) : frame;
        }).build();
    }

    /** For a cube of 5x5x5: 0 inside, 1 on a face, 2 on an edge and 3 in a corner. */
    private static int edges(int right, int up, int back) {
        return Math.abs(right) / 2 + Math.abs(up) / 2 + Math.abs(back) / 2;
    }

    /** A cube of processors in the middle of a ring, held by three arms. The fourth would be in front of the main block. */
    private static Structure fusionReactor(boolean working) {
        Content frame = part(GALVANIZED_STEEL, NOTHING);
        Content processor = anyOf(NOTHING, VERSATILE, LOGIC, CONTROL);
        return new Layout()
                .fill(Box.upright(2, 2, -2, 2), (right, up, back) -> {
                    int edges = edges(right, up, back - 2);
                    boolean arm = up == 0 && (right == 0 || back == 2);
                    return edges == 0 ? processor : edges == 1 && !arm ? part(VENTILATION, NOTHING) : frame;
                })
                .fill(new Box(-4, 0, 2, -3, 0, 2), frame)
                .fill(new Box(3, 0, 2, 4, 0, 2), frame)
                .fill(new Box(0, 0, 5, 0, 0, 6), frame)
                .fill(Box.upright(9, 2, -2, 2), (right, up, back) -> fusionRing(right, up, back - 2, working)).build();
    }

    /** The ring is an octagon, and a cut through it is one as well: coils around a core, with walls around them. */
    private static Content fusionRing(int right, int up, int back, boolean working) {
        int across = Math.max(Math.max(Math.abs(right), Math.abs(back)), Math.abs(right) + Math.abs(back) - 2);
        int fromCore = Math.abs(across - 7);
        int height = Math.abs(up);
        if (across < 5 || across > 9 || fromCore + height > 3) return null;
        if (height == 2 || height == 1 && fromCore == 2) return part(TUNGSTENSTEEL, GOODS);
        if (height == 1) return fromCore == 0 ? part(IRIDIUM_COIL, NOTHING) : part(TUNGSTENSTEEL, NOTHING);
        if (fromCore == 0) return part(STAINLESS_STEEL, NOTHING);
        if (fromCore == 1) return part(IRIDIUM_COIL, NOTHING);
        boolean output = across == 9 && (right == 0 || back == 0);
        return output ? part(TUNGSTENSTEEL, 2, ENERGY_OUT) : part(TUNGSTENSTEEL, working ? 6 : 5, ENERGY_IN);
    }

    /** A ball on a pillar of coils. */
    private static Structure vanDeGraaff() {
        return new Layout()
                .fill(Box.upright(2, 0, 0, 1), (right, up, back) -> Math.abs(right * back) < 4 ? part(DENSE_GALVANIZED_STEEL, ENERGY_IN) : null)
                .fill(Box.upright(1, 0, 5, 7), (right, up, back) ->
                        Math.abs(right) + Math.abs(up - 6) + Math.abs(back) < 3 ? part(DENSE_STEEL, NOTHING) : null)
                .column(0, 0, 2, 6, part(COPPER_COIL, NOTHING)).build();
    }

    /** The original numbers boilers, turbines and dynamos in the same order of materials. */
    private static int denseWall(int mainBlock) {
        return switch (mainBlock % 10) {
            case 1 -> DENSE_STAINLESS_STEEL;
            case 2 -> DENSE_TITANIUM;
            case 3 -> DENSE_TUNGSTENSTEEL;
            case 4 -> DENSE_ADAMANTIUM;
            default -> DENSE_INVAR;
        };
    }

    static boolean isSmallTank(int mainBlock) {
        return mainBlock >= 17001 && mainBlock <= 17007 || mainBlock >= 17022 && mainBlock <= 17027;
    }

    static boolean isLargeTank(int mainBlock) {
        return mainBlock >= 17042 && mainBlock <= 17047 || mainBlock >= 17062 && mainBlock <= 17067;
    }

    static IllegalArgumentException unknown(int mainBlock) {
        return new IllegalArgumentException("Not the main block of a large machine: " + mainBlock);
    }
}
