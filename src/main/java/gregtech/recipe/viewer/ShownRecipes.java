package gregtech.recipe.viewer;

import gregtech.GregTech;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * The index of the world a player is in. It is built on a thread of its own as soon as the world is there, so that it is
 * ready when somebody first looks something up; whoever asks earlier waits for it.
 */
public final class ShownRecipes {
    private static final Executor BUILDER = task -> {
        Thread thread = new Thread(task, "GregTech recipe viewer");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    };

    private static volatile CompletableFuture<RecipeIndex> index;

    private ShownRecipes() {}

    /** Throws away what was built for another world and starts again. */
    public static synchronized void start(Level level) {
        index = CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            RecipeIndex built = RecipeIndex.build(level, ViewedMaps.all());
            GregTech.LOGGER.info("The recipe viewer knows {} recipes after {} ms, in {} MB", built.count(),
                    (System.nanoTime() - start) / 1_000_000, built.bytes() >> 20);
            return built;
        }, BUILDER);
    }

    public static boolean isStarted() {
        return index != null;
    }

    public static synchronized void stop() {
        index = null;
    }

    /** Waits until the index is there. Empty if no world was given yet. */
    public static Optional<RecipeIndex> get() {
        CompletableFuture<RecipeIndex> current = index;
        return current == null ? java.util.Optional.empty() : java.util.Optional.of(current.join());
    }
}
