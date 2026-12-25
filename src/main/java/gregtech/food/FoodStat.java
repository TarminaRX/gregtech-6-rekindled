package gregtech.food;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;

import java.util.List;

/**
 * What it does to somebody who eats or drinks something, with the original's numbers.
 *
 * @param hunger      in halves of a leg
 * @param saturation  the original's factor, from 0 to 1
 * @param hydration   how much water it gives. Negative if it is salty
 * @param temperature in Kelvin
 * @param doses       what builds up in the body
 * @param effects     what may happen, each by its own chance
 * @param isDrink     how it is swallowed
 * @param isAlwaysEdible whether that works without hunger
 * @param air         ticks of breath that it gives
 */
public record FoodStat(int hunger, float saturation, float hydration, float temperature, Doses doses, List<Chance> effects,
                       boolean isDrink, boolean isAlwaysEdible, boolean isRotten, boolean explodes, boolean cures, boolean extinguishes, int air) {

    /** From 0 to 127 in the body. Everything but radiation goes away by itself. */
    public record Doses(int alcohol, int caffeine, int dehydration, int sugar, int fat, int radiation) {
        public static final Doses NONE = new Doses(0, 0, 0, 0, 0, 0);
    }

    /**
     * @param amplifier 0 is the first level
     * @param percent   how likely it is
     */
    public record Chance(Holder<MobEffect> effect, int ticks, int amplifier, int percent) {}
}
