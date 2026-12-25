package gregtech.logistics;

import gregtech.logistics.LogisticsStorage.Priority;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything a logistics network reaches, and the order in which it is served. It knows nothing about the world.
 *
 * <p>Each logic processor makes one move in a second. After every move the search begins at the top again, so nothing
 * further down happens as long as there is work above it.
 *
 * @param <T> a place that things are taken from or put into
 */
public final class LogisticsPlan<T> {
    public enum Matter {FLUID, ITEM}

    /** What a place is for, as the network sees it: it imports from one place and exports to another. */
    public enum Use {IMPORT, EXPORT, STORAGE}

    /** Does the actual work. */
    public interface Mover<T> {
        /** @return whether anything was moved */
        boolean move(Matter matter, T from, T to);

        /** Gets rid of items that nothing in the network asks for. */
        boolean dump(T from, T to);
    }

    private static final List<Priority> SPECIAL_FIRST = List.of(Priority.FILTERED, Priority.SEMI_FILTERED, Priority.GENERIC);
    private static final List<Priority> SPECIAL_LAST = SPECIAL_FIRST.reversed();

    private record Kind(Use use, Priority priority) {}

    private final Map<Matter, Map<Kind, List<T>>> places = new EnumMap<>(Matter.class);
    private final List<T> dumps = new ArrayList<>();

    public LogisticsPlan() {
        for (Matter matter : Matter.values()) places.put(matter, new HashMap<>());
    }

    /** Places of the same kind are served in the order in which they were added. */
    public void add(Matter matter, Use use, Priority priority, T place) {
        if (priority != Priority.DISABLED) places.get(matter).computeIfAbsent(new Kind(use, priority), kind -> new ArrayList<>()).add(place);
    }

    public void addDump(T place) {
        dumps.add(place);
    }

    private List<T> places(Matter matter, Use use, Priority priority) {
        return places.get(matter).getOrDefault(new Kind(use, priority), List.of());
    }

    /**
     * Moves things until there is nothing left to do.
     *
     * @param most how many moves there may be
     * @return how many there were
     */
    public int work(int most, Mover<T> mover) {
        int moves = 0;
        while (moves < most && moveOnce(mover)) moves++;
        return moves;
    }

    private boolean moveOnce(Mover<T> mover) {
        return serve(Use.IMPORT, Use.EXPORT, mover) || serve(Use.IMPORT, Use.STORAGE, mover) || serve(Use.STORAGE, Use.EXPORT, mover)
                || tidy(Priority.FILTERED, mover) || tidy(Priority.SEMI_FILTERED, mover) || dump(mover);
    }

    /** The most special destination gets the least special things first. */
    private boolean serve(Use source, Use destination, Mover<T> mover) {
        for (Priority to : SPECIAL_FIRST) for (Priority from : SPECIAL_LAST) if (moveBoth(source, from, destination, to, mover)) return true;
        return false;
    }

    /** Brings things from storage for anything to where they belong. */
    private boolean tidy(Priority to, Mover<T> mover) {
        return moveBoth(Use.STORAGE, Priority.GENERIC, Use.STORAGE, to, mover);
    }

    private boolean moveBoth(Use source, Priority from, Use destination, Priority to, Mover<T> mover) {
        for (Matter matter : Matter.values()) {
            List<T> targets = places(matter, destination, to);
            if (targets.isEmpty()) continue;
            for (T origin : places(matter, source, from)) for (T target : targets) if (mover.move(matter, origin, target)) return true;
        }
        return false;
    }

    private boolean dump(Mover<T> mover) {
        for (T origin : places(Matter.ITEM, Use.STORAGE, Priority.GENERIC)) for (T dump : dumps) if (mover.dump(origin, dump)) return true;
        return false;
    }
}
