package gregtech.cover;

/** How full something is. */
public record Gauge(long value, long maximum) {
    /** Only exactly nothing is 0 and only exactly full is the last step, so both can be told apart from nearly so. */
    public int steps(int last) {
        if (value <= 0 || maximum <= 0) return 0;
        if (value >= maximum) return last;
        // Double, because some machines hold so much that this would not fit into a long.
        return last - 1 - (int) Math.clamp((double) (maximum - value) * (last - 1) / maximum, 0, last - 2);
    }
}
