package gregtech.block;

import java.util.List;
import java.util.stream.Stream;

/** The rocks that generate in the world, with the numbers from the original mod's {@code Loader_Rocks}. */
public final class RockTypes {
    private static final List<RockType> ALL = List.of(
            new RockType("GraniteBlack", "gregtech:gt.stone.granite.black", 6.0F, 3.0F, 3, true),
            new RockType("GraniteRed", "gregtech:gt.stone.granite.red", 6.0F, 3.0F, 3, true),
            new RockType("Basalt", "gregtech:gt.stone.basalt", 3.0F, 2.0F, 2, false),
            new RockType("Marble", "gregtech:gt.stone.marble", 0.75F, 0.5F, 0, false),
            new RockType("Limestone", "gregtech:gt.stone.limestone", 0.75F, 0.5F, 0, false),
            new RockType("Granite", "gregtech:gt.stone.granite", 2.0F, 1.0F, 1, false),
            new RockType("Diorite", "gregtech:gt.stone.diorite", 0.75F, 0.5F, 0, false),
            new RockType("Andesite", "gregtech:gt.stone.andesite", 0.75F, 0.5F, 0, false),
            new RockType("Komatiite", "gregtech:gt.stone.komatiite", 3.0F, 2.0F, 2, false),
            new RockType("Greenschist", "gregtech:gt.stone.greenschist", 0.75F, 0.5F, 0, false),
            new RockType("Blueschist", "gregtech:gt.stone.blueschist", 0.75F, 0.5F, 0, false),
            new RockType("Kimberlite", "gregtech:gt.stone.kimberlite", 3.0F, 2.0F, 2, false),
            new RockType("Quartzite", "gregtech:gt.stone.quartzite", 0.75F, 0.5F, 0, false),
            new RockType("Slate", "gregtech:gt.stone.slate", 0.75F, 0.5F, 1, false),
            new RockType("Shale", "gregtech:gt.stone.shale", 0.75F, 0.5F, 0, false));

    /** Only machines and players make these. No ore exists in them, and nothing here may generate them. */
    private static final List<RockType> PRISMARINE = List.of(
            new RockType("Prismarine", "gregtech:gt.stone.prismarine.light", 0.75F, 0.5F, 0, false),
            new RockType("PrismarineDark", "gregtech:gt.stone.prismarine.dark", 0.75F, 0.5F, 1, false));

    private RockTypes() {}

    /** The rocks of the ground. {@link #withPrismarine} has those that never generate as well. */
    public static List<RockType> all() {
        return ALL;
    }

    public static List<RockType> withPrismarine() {
        return Stream.concat(ALL.stream(), PRISMARINE.stream()).toList();
    }

    public static RockType get(String material) {
        return withPrismarine().stream()
                .filter(rock -> rock.material().equals(material))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown rock: " + material));
    }
}
