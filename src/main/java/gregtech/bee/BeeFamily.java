package gregtech.bee;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/** Four kinds of bumblebees that like the same things and make the same combs, the first of them the least. */
public enum BeeFamily {
    NORMAL(0, Comb.HONEY, Likes.FLOWERS),
    WATER(1, Comb.WATER, Likes.WATER),
    MAGIC(2, Comb.MAGIC, Likes.MAGIC),
    NETHER(3, Comb.NETHER, Likes.NETHER_WART),
    END(4, Comb.END, Likes.CHORUS),
    ROCK(5, Comb.ROCK, Likes.STONE),
    JUNGLE(6, Comb.JUNGLE, Likes.COCOA),
    FROZEN(7, Comb.FROZEN, Likes.SNOW),
    SHROOM(8, Comb.SHROOM, Likes.MUSHROOMS),
    SANDY(9, Comb.SANDY, Likes.CACTI),
    CLAY(100, Comb.CLAY, Likes.CLAY),
    INDUSTRIAL(101, Comb.STICKY, Likes.RESIN),
    ROYAL(102, Comb.ROYAL, Likes.FLOWERS),
    SATANIC(103, Comb.SOUL, Likes.SOUL_SAND),
    AMNESIC(104, Comb.AMNESIC, Likes.FLOWERS),
    MILITARY(105, Comb.MILITARY, Likes.CACTI),
    PYRO(200, Comb.PYRO, Likes.NETHER_WART),
    CRYO(201, Comb.CRYO, Likes.SNOW),
    AERO(202, Comb.AERO, Likes.CHORUS),
    TERA(203, Comb.TERA, Likes.STONE);

    /** What has to be near the hive. The text is what the original says about it. */
    public enum Likes {
        FLOWERS("Flowers (even potted ones work)"),
        WATER("Water"),
        MAGIC("Magical Biome, Thaumic Flowers or Rainbow Leaves"),
        /** Withered roses are new, but the original takes those of mods that brought them back. */
        NETHER_WART("Netherwart"),
        CHORUS("Chorus Flower or Dragon Egg"),
        STONE("Stone, Cobble or Mossy"),
        COCOA("Cocoa"),
        SNOW("Snow or Ice"),
        MUSHROOMS("Mycelium or Mushrooms"),
        CACTI("Desert Flowers and Cacti (even potted ones work)"),
        CLAY("Raw Clay Blocks"),
        RESIN("Rubber Tree Resin Holes"),
        SOUL_SAND("Soul Sand Blocks");

        private final String englishName;

        Likes(String englishName) {
            this.englishName = englishName;
        }

        public String englishName() {
            return englishName;
        }
    }

    private static final Map<Integer, BeeFamily> BY_NUMBER = Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(BeeFamily::number, family -> family));

    private final int number;
    private final Comb comb;
    private final Likes likes;

    BeeFamily(int number, Comb comb, Likes likes) {
        this.number = number;
        this.comb = comb;
        this.likes = likes;
    }

    /** The damage value in the original without the last two digits. */
    public int number() {
        return number;
    }

    public Comb comb() {
        return comb;
    }

    public Likes likes() {
        return likes;
    }

    static BeeFamily of(int number) {
        BeeFamily family = BY_NUMBER.get(number);
        if (family == null) throw new IllegalArgumentException("There is no family " + number);
        return family;
    }
}
