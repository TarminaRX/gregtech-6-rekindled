package gregtech.machine.button;

import java.util.ArrayList;
import java.util.List;

/**
 * A picture on an advanced button. They come in groups: a blank one, digits, letters, colours and symbols.
 *
 * @param group  from 0
 * @param number from 0 within its group
 */
public record ButtonDesign(int group, int number) {
    private static final int[] GROUP_SIZES = {1, 10, 26, 11, 8, 16, 22};
    private static final List<ButtonDesign> ALL = all();

    private static List<ButtonDesign> all() {
        List<ButtonDesign> all = new ArrayList<>();
        for (int group = 0; group < GROUP_SIZES.length; group++) for (int number = 0; number < GROUP_SIZES[group]; number++) all.add(new ButtonDesign(group, number));
        return List.copyOf(all);
    }

    public static int count() {
        return ALL.size();
    }

    /** @param index in the order of the groups, from 0 to {@link #count()} */
    public static ButtonDesign of(int index) {
        return ALL.get(index);
    }

    public int index() {
        return ALL.indexOf(this);
    }

    public ButtonDesign next() {
        return new ButtonDesign(group, (number + 1) % GROUP_SIZES[group]);
    }

    public ButtonDesign nextGroup() {
        return new ButtonDesign((group + 1) % GROUP_SIZES.length, 0);
    }
}
