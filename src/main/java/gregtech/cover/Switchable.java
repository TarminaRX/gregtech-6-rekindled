package gregtech.cover;

/** A block entity that can be switched off, for covers that do so. */
public interface Switchable {
    boolean isSwitchedOn();

    void switchOn(boolean on);
}
