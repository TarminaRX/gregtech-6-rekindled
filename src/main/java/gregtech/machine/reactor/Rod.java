package gregtech.machine.reactor;

/**
 * One rod and what has become of it so far. {@link RodState} is the same for stacks.
 *
 * <p>All of this is called by the {@link ReactorProcess} that the rod is in, and changes the neutrons on it there.
 */
final class Rod {
    private static final int NORMAL_WEAR = 100;
    private static final int MODERATED_WEAR = 4;

    private RodType type;
    private long durability;
    /**
     * For fuel, 1 if it is moderated. For a moderator, how many times neutrons came in. This collects what happens until
     * the end of a second, and the other is what counts meanwhile.
     */
    private int moderation;
    private int lastModeration;

    Rod(RodType type, RodState state) {
        this.type = type;
        durability = state.durability();
        moderation = state.moderation();
        lastModeration = state.lastModeration();
    }

    RodType type() {
        return type;
    }

    RodState state() {
        return new RodState(durability, moderation, lastModeration);
    }

    /** How many neutrons it bears without wearing faster. */
    int maximum(Coolant coolant) {
        return type.kind() == RodType.Kind.FUEL ? type.numbers().in(coolant).maximum() : 0;
    }

    /** Once a second. @return neutrons for each neighbour */
    int emit(ReactorProcess core, int slot) {
        if (type.kind() != RodType.Kind.FUEL) return 0;
        RodType.FuelNumbers numbers = type.numbers().in(core.coolant());
        core.neutrons[slot] += numbers.self();
        int others = Math.max(core.lastNeutrons[slot] - numbers.self(), 0);
        return ReactorProcess.clamp((long) numbers.emission() + Math.ceilDiv(others, numbers.divider()));
    }

    /** Whether the neutrons it sends out are slow ones. */
    boolean isModerated() {
        return type.kind() == RodType.Kind.MODERATOR || type.kind() == RodType.Kind.FUEL && lastModeration != 0;
    }

    /** Once a second for each time neutrons come in. @return how many it sends back */
    int reflect(ReactorProcess core, int slot, int incoming, boolean areModerated) {
        switch (type.kind()) {
            case FUEL -> {
                if (areModerated) moderation = 1;
                core.neutrons[slot] += incoming;
            }
            case BREEDER -> {
                if (!areModerated && incoming > type.loss()) core.neutrons[slot] += incoming - type.loss();
            }
            case PRODUCT, ABSORBER -> core.neutrons[slot] += incoming;
            case REFLECTOR -> {
                return incoming;
            }
            case MODERATOR -> {
                if (incoming > 0) moderation = (short) (moderation + 1);
                return lastModeration * incoming;
            }
            case EMPTY, DEPLETED -> {}
        }
        return 0;
    }

    /** At the end of a second, also in a reactor that is off. */
    void updateModeration() {
        if (type.kind() != RodType.Kind.FUEL) return;
        lastModeration = moderation;
        moderation = 0;
    }

    /** Every tick. @return whether it keeps the reactor going */
    boolean react(ReactorProcess core, int slot, boolean isEndOfSecond) {
        int neutrons = core.lastNeutrons[slot];
        switch (type.kind()) {
            case FUEL -> {
                core.energy += neutrons;
                burn(core, neutrons);
            }
            case BREEDER -> {
                core.energy += neutrons / 2;
                durability -= neutrons;
                if (durability <= 0) become(core, type.successor());
            }
            case PRODUCT -> core.energy += neutrons / 2;
            case ABSORBER -> core.energy += neutrons * 2;
            case MODERATOR -> {
                if (isEndOfSecond) {
                    lastModeration = moderation;
                    moderation = 0;
                }
                return false;
            }
            case EMPTY, DEPLETED, REFLECTOR -> {
                return false;
            }
        }
        return true;
    }

    private void burn(ReactorProcess core, int neutrons) {
        if (core.coolant() != null && core.coolant().moderates()) moderation = lastModeration = 1;
        int maximum = maximum(core.coolant());
        long wear = neutrons <= maximum ? NORMAL_WEAR : Math.ceilDiv(4L * NORMAL_WEAR * neutrons, maximum);
        if (lastModeration != 0) wear *= MODERATED_WEAR;
        durability = wear > durability ? -1 : durability - wear;
        if (durability <= 0) become(core, type.successor());
    }

    private void become(ReactorProcess core, int number) {
        type = core.typeOf(number);
        durability = type.durability();
        moderation = lastModeration = 0;
    }
}
