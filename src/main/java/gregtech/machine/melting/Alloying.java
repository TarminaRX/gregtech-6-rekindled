package gregtech.machine.melting;

import gregtech.machine.melting.AlloyBook.Mixture;
import gregtech.machine.melting.AlloyBook.Share;
import gregtech.material.Material;

import java.util.HashSet;
import java.util.Set;

/** Turns molten ingredients into alloys. */
final class Alloying {
    private Alloying() {}

    /** Makes as much as possible of one alloy: of the one that gives the most. */
    static void alloy(MaterialMix contents, long temperature) {
        Mixture best = null;
        long bestTimes = 0;
        Set<String> checked = new HashSet<>();
        for (Material ingredient : contents.materials()) {
            if (temperature < ingredient.meltingPoint()) continue;
            for (Material alloy : AlloyBook.alloysWith(ingredient)) {
                if (!checked.add(alloy.name()) || temperature < alloy.meltingPoint()) continue;
                for (Mixture mixture : AlloyBook.mixturesFor(alloy)) {
                    long times = timesPossible(mixture, contents, temperature);
                    if (times > 0 && (best == null || times * mixture.yield() > bestTimes * best.yield())) {
                        best = mixture;
                        bestTimes = times;
                    }
                }
            }
        }
        if (best == null) return;
        for (Share share : best.shares()) contents.remove(share.material(), bestTimes * share.amount());
        contents.add(best.alloy(), bestTimes * best.yield());
    }

    /** How often a mixture fits into the contents. One ingredient may still be solid: the others dissolve it. */
    private static long timesPossible(Mixture mixture, MaterialMix contents, long temperature) {
        long times = Long.MAX_VALUE;
        int solid = 0;
        for (Share share : mixture.shares()) {
            if (temperature < share.material().meltingPoint()) solid++;
            times = Math.min(times, contents.amountOf(share.material()) / share.amount());
        }
        return solid <= 1 ? times : 0;
    }
}
