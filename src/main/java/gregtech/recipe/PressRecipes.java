package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;
import java.util.stream.Stream;

/**
 * What a press does: it puts tips on arrows, bullets into cases and gems on pickaxes, and assembles circuits.
 *
 * <p>The circuits, electrodes, bullet cases and explosives are a plain list in the original, so they come from the export.
 */
public final class PressRecipes {
    private static final String MAP = "gt.recipe.press";
    private static final String EMPTY = "Empty";
    /** The original's group "any iron". */
    private static final List<String> IRONS = List.of("Iron", "Enori", "PigIron", "WroughtIron", "IronCompressed",
            "MeteoricIron", "Meteorite", "CastIron", "Steel", "MeteoricSteel", "Knightmetal");

    /** The original asks the fixed recipes first. */
    public static final RecipeMap PRESS = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), new PressFilling(List.of(
            new PressFilling.Rule("gemFlawed", 2, "toolHeadPickaxeGem", 16, pickaxeHeads()),
            new PressFilling.Rule("toolHeadArrow", 1, "arrowGtWood", 16, List.of(new PressFilling.Holder("arrowGtWood", EMPTY))),
            new PressFilling.Rule("toolHeadArrow", 1, "arrowGtPlastic", 16, List.of(new PressFilling.Holder("arrowGtPlastic", EMPTY))),
            bullet("round", 1, "bulletGtSmall", 16),
            bullet("bolt", 1, "bulletGtSmall", 16),
            bullet("round", 2, "bulletGtMedium", 32),
            bullet("bolt", 2, "bulletGtMedium", 32),
            bullet("round", 3, "bulletGtLarge", 64),
            bullet("bolt", 3, "bulletGtLarge", 64)))));

    private PressRecipes() {}

    private static PressFilling.Rule bullet(String tip, int count, String bullet, long duration) {
        return new PressFilling.Rule(tip, count, bullet, duration, List.of(new PressFilling.Holder(bullet, EMPTY)));
    }

    /** An iron head becomes the base for gems, whether it is sharp or not. */
    private static List<PressFilling.Holder> pickaxeHeads() {
        return Stream.concat(Stream.of(new PressFilling.Holder("toolHeadPickaxeGem", EMPTY)),
                IRONS.stream().flatMap(iron -> Stream.of("toolHeadRawPickaxe", "toolHeadPickaxe")
                        .map(form -> new PressFilling.Holder(form, iron)))).toList();
    }
}
