package gregtech.machine.autotool;

import java.util.function.LongConsumer;

/**
 * Collects the pushes of an engine and strikes when it pulls back. Free of Minecraft classes, so that unit tests can
 * check the numbers.
 */
final class AutoHammerProcess {
    private static final int WEAKEST = 8;

    private final long input;
    private long energy;
    private boolean pullingBack;

    /** @param input recommended strength of the strokes it gets */
    AutoHammerProcess(long input) {
        this.input = input;
    }

    void load(long energy, boolean pullingBack) {
        this.energy = energy;
        this.pullingBack = pullingBack;
    }

    long energy() {
        return energy;
    }

    boolean isPullingBack() {
        return pullingBack;
    }

    long minimum() {
        return input / WEAKEST;
    }

    long maximum() {
        return input * 2;
    }

    /** @param explode called with the size of a stroke that was too much */
    long insert(long size, long packets, boolean simulate, LongConsumer explode) {
        if (size == 0) return 0;
        // What is too weak is gone all the same.
        if (simulate || Math.abs(size) < minimum()) return packets;
        pullingBack = size < 0;
        if (size < 0) return packets;
        energy += size * packets;
        if (size > maximum()) explode.accept(size);
        return packets;
    }

    /** @param strike called with the energy of a blow */
    void tick(LongConsumer strike) {
        if (!pullingBack || energy <= 0) return;
        long blow = energy;
        energy = 0;
        strike.accept(blow);
    }
}
