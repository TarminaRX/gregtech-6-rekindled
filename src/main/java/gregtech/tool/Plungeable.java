package gregtech.tool;

/** A block entity that a plunger empties in a way of its own. {@link Plunging} knows some of the others. */
public interface Plungeable {
    /** @return how many thousandths of a bucket went away */
    long plunge();
}
