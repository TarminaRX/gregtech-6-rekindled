package gregtech.food.sandwich;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.food.FoodStat;
import gregtech.food.FoodStats;
import gregtech.food.FoodType;
import gregtech.registry.OldItems;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Up to 16 sandwiches of the same kind on top of each other's place: every ingredient is there as many times as there are slices of
 * toast at the bottom.
 *
 * @param layers     each at the height at which it starts, in sixteenths of a block. The places above thick ones stay empty
 * @param isPowered whether there is redstone on it, which makes it give a signal
 */
public record Sandwich(ItemContainerContents layers, boolean isPowered) {
    /** The highest it can get, and the most of them in one place. */
    public static final int MOST = 16;
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    /** A bottle is enough for that many. */
    private static final int PORTIONS_PER_BOTTLE = 4;
    private static final int ENOUGH_FOR_ONE = 1;
    /** It is better than all of its parts. */
    private static final float EXTRA_SATURATION = 0.5F;

    public static final Codec<Sandwich> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            ItemContainerContents.CODEC.fieldOf("layers").forGetter(Sandwich::layers),
            Codec.BOOL.optionalFieldOf("powered", false).forGetter(Sandwich::isPowered)).apply(fields, Sandwich::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Sandwich> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, Sandwich::layers, ByteBufCodecs.BOOL, Sandwich::isPowered, Sandwich::new);

    /** @param used how many pieces of the ingredient are gone */
    public record Extended(Sandwich sandwich, int used) {}

    /** Nothing but slices of toast, one for each sandwich. */
    public static Sandwich of(ItemStack toast) {
        return new Sandwich(ItemContainerContents.fromItems(List.of(toast)), false);
    }

    /** What one gets without making it. Bottles are left out if there are none. */
    public static Sandwich ordinary() {
        NonNullList<ItemStack> layers = NonNullList.withSize(MOST, ItemStack.EMPTY);
        put(layers, 0, FoodType.FOOD, 14_002);
        put(layers, 2, FoodType.FOOD, 32_107);
        put(layers, 4, FoodType.FOOD, 41);
        put(layers, 5, FoodType.FOOD, 1001);
        put(layers, 6, FoodType.FOOD, 31);
        put(layers, 7, BOTTLES, 3101);
        put(layers, 8, FoodType.FOOD, 11);
        put(layers, 9, BOTTLES, 1020);
        put(layers, 10, FoodType.FOOD, 43);
        put(layers, 11, FoodType.FOOD, 14_002);
        return new Sandwich(ItemContainerContents.fromItems(layers), false);
    }

    private static void put(NonNullList<ItemStack> layers, int height, String oldName, int meta) {
        OldItems.find(oldName, meta).stream().findFirst().ifPresent(item -> layers.set(height, new ItemStack(item)));
    }

    /** Every place, also the empty ones. */
    private NonNullList<ItemStack> places() {
        NonNullList<ItemStack> places = NonNullList.withSize(MOST, ItemStack.EMPTY);
        layers.copyInto(places);
        return places;
    }

    /** All ingredients from the bottom to the top. */
    public List<ItemStack> ingredients() {
        return layers.nonEmptyStream().toList();
    }

    /** How many sandwiches lie here. */
    public int count() {
        return Math.max(1, places().getFirst().getCount());
    }

    /** What each place looks like. Empty ones are null. */
    public List<@Nullable SandwichLayer> look() {
        List<SandwichLayer> look = new ArrayList<>();
        for (ItemStack ingredient : places()) look.add(ingredient.isEmpty() ? null : SandwichLayer.of(ingredient));
        return look;
    }

    /** In sixteenths of a block. */
    public int height() {
        List<SandwichLayer> look = look();
        for (int place = MOST - 1; place >= 0; place--) {
            if (look.get(place) != null) return Math.clamp(place + Math.max(1, look.get(place).thickness()), 1, MOST);
        }
        return 1;
    }

    /** What a comparator says, and the signal of one with redstone on it. */
    public int signal() {
        return height() - 1;
    }

    /** Puts something on top, one piece for every sandwich. Empty if it does not belong there, does not fit or is not enough. */
    public Optional<Extended> with(ItemStack ingredient) {
        List<ItemStack> present = ingredients();
        if (ingredient.isEmpty() || !present.isEmpty() && ItemStack.isSameItemSameComponents(present.getLast(), ingredient)) return Optional.empty();
        boolean isBottle = ingredient.getCraftingRemainingItem().is(Items.GLASS_BOTTLE);
        int needed = isBottle ? Math.ceilDiv(count(), PORTIONS_PER_BOTTLE) : count();
        if (ingredient.getCount() < needed) return Optional.empty();
        if (!isPowered && ingredient.is(Tags.Items.DUSTS_REDSTONE)) return Optional.of(new Extended(new Sandwich(layers, true), needed));

        int height = height();
        SandwichLayer layer = SandwichLayer.of(ingredient);
        if (layer == null || height + Math.max(1, layer.thickness()) > MOST) return Optional.empty();
        NonNullList<ItemStack> places = places();
        places.set(height, ingredient.copyWithCount(needed));
        return Optional.of(new Extended(new Sandwich(ItemContainerContents.fromItems(places), isPowered), needed));
    }

    /** One of the sandwiches. */
    public Sandwich single() {
        return new Sandwich(ItemContainerContents.fromItems(places().stream().map(ingredient -> ingredient.copyWithCount(1)).toList()), isPowered);
    }

    /** Whether it is only a slice of toast so far. */
    public boolean isPlain() {
        return ingredients().size() <= ENOUGH_FOR_ONE && !isPowered;
    }

    public int hunger() {
        int hunger = 0;
        for (ItemStack ingredient : ingredients()) hunger += Math.max(1, hungerOf(ingredient));
        return hunger;
    }

    public float saturation() {
        float best = 0;
        for (ItemStack ingredient : ingredients()) best = Math.max(best, saturationOf(ingredient));
        return best + EXTRA_SATURATION;
    }

    private static int hungerOf(ItemStack ingredient) {
        return FoodStats.of(ingredient).map(FoodStat::hunger).orElseGet(() -> {
            FoodProperties food = ingredient.getFoodProperties(null);
            return food == null ? 0 : food.nutrition();
        });
    }

    /** The factor of the original. The game multiplies it with the hunger today. */
    private static float saturationOf(ItemStack ingredient) {
        return FoodStats.of(ingredient).map(FoodStat::saturation).orElseGet(() -> {
            FoodProperties food = ingredient.getFoodProperties(null);
            return food == null || food.nutrition() == 0 ? 0F : food.saturation() / food.nutrition() / 2;
        });
    }
}
