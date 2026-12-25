package gregtech.machine.burningbox;

/** What the fire in a burning box does to the world around it, and what it needs from there. */
interface FireSurroundings {
    /** One tick of heat for the block above. */
    void emitHeat();

    /** Now and then it sets something nearby on fire. */
    void spreadFire();

    /** Lights whatever can burn in front of it. */
    void scorchFront();

    boolean hasAir();

    /** Whether a fire in front of it lights it. That is a matter of luck. */
    boolean catchesFire();
}
