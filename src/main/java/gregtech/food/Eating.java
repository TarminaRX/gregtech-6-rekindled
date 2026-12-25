package gregtech.food;

import net.minecraft.server.level.ServerPlayer;

/** Lets players feel what they swallow. */
public final class Eating {
    private Eating() {}

    /** Does everything that one portion does to a player. Taking away the item, or the fluid, is up to the caller. */
    public static void swallow(ServerPlayer player, FoodStat food) {
        player.getFoodData().eat(food.hunger(), food.saturation());
    }
}
