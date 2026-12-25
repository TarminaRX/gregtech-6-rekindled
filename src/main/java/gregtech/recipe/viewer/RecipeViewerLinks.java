package gregtech.recipe.viewer;

import java.util.function.Predicate;

/**
 * Lets blocks open a page of whatever recipe viewer there is, as the original's anvil and mortar did with NEI. Without a
 * viewer nothing happens. Only for the client.
 */
public final class RecipeViewerLinks {
    private static volatile Predicate<String> opener = map -> false;

    private RecipeViewerLinks() {}

    /** For the integration of a viewer, once it is ready. */
    public static void useOpener(Predicate<String> pageOpener) {
        opener = pageOpener;
    }

    /**
     * @param map full name of the original's recipe map, such as {@code gt.recipe.anvil}
     * @return whether a viewer showed it
     */
    public static boolean open(String map) {
        return opener.test(map);
    }
}
