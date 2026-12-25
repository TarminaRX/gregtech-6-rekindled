package gregtech.machine.multiblock.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Where large machines with recipes push out what they made. Other large machines, such as boilers, are not covered: the
 * original has code of its own for each, and here they have no places.
 */
public final class Outputs {
    /** A side of a block as somebody sees it who looks at the front of the machine. The front side is the one they see. */
    public enum Side { FRONT, BACK, TOP }

    /**
     * A block outside of the machine that gets something, in the coordinates of a {@link gregtech.machine.multiblock.Structure}.
     *
     * @param side the side of that block through which it goes in
     */
    public record Place(int right, int up, int back, Side side) {}

    private static final List<Place> BELOW = List.of(new Place(0, -1, 0, Side.TOP));

    /** Up to which layer of the tower a fluid rises, by its name in the original. All others come out of layer 1. */
    private static final Map<String, Integer> DISTILLATION = Map.ofEntries(
            Map.entry("propane", 7), Map.entry("methane", 7),
            Map.entry("butane", 6),
            Map.entry("petrol", 5), Map.entry("gasoline", 5), Map.entry("bioethanol", 5),
            Map.entry("kerosene", 4), Map.entry("kerosine", 4), Map.entry("glycerol", 4),
            Map.entry("diesel", 3), Map.entry("biodiesel", 3),
            Map.entry("fuel", 2), Map.entry("fueloil", 2), Map.entry("biofuel", 2));
    private static final Map<String, Integer> CRYO_DISTILLATION = Map.of(
            "helium", 7, "neon", 6, "nitrogen", 5, "oxygen", 4, "argon", 3, "carbondioxide", 2, "sulfurdioxide", 2);

    private Outputs() {}

    /** Empty if the machine does not push out items. */
    public static List<Place> items(int mainBlock) {
        return switch (mainBlock) {
            case 17100, 17102, 17103, 17104, 17105, 17106, 17107, 17108, 17109, 17110, 17112, 17114, 17199 -> BELOW;
            case 17101, 17111 -> tower(0);
            case 17113 -> behindFermenter(1);
            default -> List.of();
        };
    }

    /**
     * Empty if the machine does not push out fluids. If there are several places, the first one that takes the fluid gets it.
     *
     * @param front only changes the order, which goes from west to east, and there from north to south
     * @param fluid its name in the original
     */
    public static List<Place> fluids(int mainBlock, Front front, String fluid) {
        return switch (mainBlock) {
            case 17000 -> belowCokeOven(front);
            case 17101 -> tower(DISTILLATION.getOrDefault(fluid, 1));
            case 17111 -> tower(CRYO_DISTILLATION.getOrDefault(fluid, 1));
            case 17113 -> behindFermenter(0);
            default -> items(mainBlock);
        };
    }

    private static List<Place> tower(int up) {
        return List.of(new Place(0, up, 3, Side.FRONT));
    }

    /** The original goes in through the far side of the block here, not the one that touches the machine. */
    private static List<Place> behindFermenter(int up) {
        return List.of(new Place(0, up, 5, Side.BACK));
    }

    private static List<Place> belowCokeOven(Front front) {
        List<Place> places = new ArrayList<>();
        Box.upright(1, 1, -2, -2).forEach((right, up, back) -> places.add(new Place(right, up, back, Side.TOP)));
        places.sort(Comparator.<Place>comparingInt(place -> front.x(place.right, place.back))
                .thenComparingInt(place -> front.z(place.right, place.back)));
        return List.copyOf(places);
    }
}
