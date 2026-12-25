package gregtech.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What has built up in a player, each from 0 to {@link #MOST}. All of it goes away by itself. Radiation does not, so it is kept
 * elsewhere, see {@link gregtech.machine.reactor.Radiation}.
 */
public record Body(int alcohol, int caffeine, int dehydration, int sugar, int fat) {
    public static final int MOST = 127;
    public static final Body CLEAN = new Body(0, 0, 0, 0, 0);

    private static final Codec<Integer> LEVEL = Codec.intRange(0, MOST);
    public static final Codec<Body> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            LEVEL.optionalFieldOf("alcohol", 0).forGetter(Body::alcohol),
            LEVEL.optionalFieldOf("caffeine", 0).forGetter(Body::caffeine),
            LEVEL.optionalFieldOf("dehydration", 0).forGetter(Body::dehydration),
            LEVEL.optionalFieldOf("sugar", 0).forGetter(Body::sugar),
            LEVEL.optionalFieldOf("fat", 0).forGetter(Body::fat)).apply(fields, Body::new));

    /** Leaves out the radiation. */
    public Body plus(FoodStat.Doses doses) {
        return new Body(add(alcohol, doses.alcohol()), add(caffeine, doses.caffeine()), add(dehydration, doses.dehydration()),
                add(sugar, doses.sugar()), add(fat, doses.fat()));
    }

    /** One less of everything. */
    public Body recovered() {
        return plus(new FoodStat.Doses(-1, -1, -1, -1, -1, 0));
    }

    private static int add(int level, int dose) {
        return Math.clamp((long) level + dose, 0, MOST);
    }
}
