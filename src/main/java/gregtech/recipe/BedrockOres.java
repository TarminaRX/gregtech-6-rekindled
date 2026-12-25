package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a bedrock drill brings up. The original's list of recipes only tells players about it: the drill never looks at that
 * list and follows the rules in {@link #mine}.
 */
public final class BedrockOres {
    /** Out of how many. A block that is not ore is stone, or in one of a thousand cases dust of bedrock. */
    private static final int BLOCKS = 128;
    private static final int BYPRODUCT = 32;
    private static final int CERTAIN = 10_000;
    private static final int LITTLE_LESS_THAN_CERTAIN = 9687;
    /** Crystals of all colours come together, whichever was found. */
    private static final String HEXORIUM = "Hexorium";
    private static final List<HexoriumShare> HEXORIUM_SHARES = List.of(new HexoriumShare("HexoriumWhite", 10),
            new HexoriumShare("HexoriumBlack", 7), new HexoriumShare("HexoriumRed", 1), new HexoriumShare("HexoriumGreen", 1), new HexoriumShare("HexoriumBlue", 1));
    private static final int HEXORIUM_PARTS = 20;

    private record HexoriumShare(String material, int parts) {}

    /** @param chance out of 10000, as shown to players */
    public record Yield(Material material, int chance) {}

    private BedrockOres() {}

    /** What the original tells players about one kind of ore in bedrock, without the stone and the dust of bedrock. */
    public static List<Yield> yields(Material ore) {
        if (isHexorium(ore)) {
            return HEXORIUM_SHARES.stream().map(share -> new Yield(material(share.material), CERTAIN * share.parts / HEXORIUM_PARTS)).toList();
        }
        List<Yield> yields = new ArrayList<>();
        yields.add(new Yield(ore, LITTLE_LESS_THAN_CERTAIN));
        int chance = Math.ceilDiv(CERTAIN, BYPRODUCT * (ore.byproducts().size() + 1));
        for (String name : ore.byproducts()) {
            Material byproduct = material(name);
            yields.add(new Yield(byproduct.id() > 0 ? byproduct : ore, chance));
        }
        return yields;
    }

    /**
     * What the drill mines next.
     *
     * @param found the ores in the nine blocks of bedrock below it: twice for a normal ore, once for a small one
     * @return the material of the ore, or empty if it is only stone
     */
    public static Optional<Material> mine(List<Material> found, RandomSource random) {
        int selected = random.nextInt(BLOCKS);
        if (selected >= found.size()) return Optional.empty();
        Material ore = found.get(selected);
        List<String> byproducts = ore.byproducts();
        if (random.nextInt(BYPRODUCT) == 0 && !byproducts.isEmpty()) ore = material(byproducts.get(random.nextInt(byproducts.size())));
        return Optional.of(isHexorium(ore) ? anyHexorium(random) : ore);
    }

    private static Material anyHexorium(RandomSource random) {
        int part = random.nextInt(HEXORIUM_PARTS);
        for (HexoriumShare share : HEXORIUM_SHARES) {
            part -= share.parts;
            if (part < 0) return material(share.material);
        }
        throw new IllegalStateException("The shares do not add up");
    }

    private static boolean isHexorium(Material material) {
        return material.name().startsWith(HEXORIUM);
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }
}
