package gregtech.cover;

/** A block entity that shows covers how far it has got. {@link Machines} knows most of the others. */
public interface ProgressSource {
    Gauge progress();
}
