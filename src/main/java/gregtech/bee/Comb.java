package gregtech.bee;

import java.util.Locale;

/** What bumblebees make. The numbers are those of the original's {@code gt.multiitem.food}. */
public enum Comb {
    HONEY(30000, "Honey Comb", true),
    WATER(30001, "Water Comb", true),
    MAGIC(30002, "Magic Comb", false),
    NETHER(30003, "Nether Comb", false),
    END(30004, "End Comb", false),
    ROCK(30005, "Rock Comb", false),
    JUNGLE(30006, "Jungle Comb", true),
    FROZEN(30007, "Frozen Comb", false),
    SHROOM(30008, "Shroomy Comb", true),
    SANDY(30009, "Sandy Comb", false),
    CLAY(30100, "Clay Comb", false),
    STICKY(30101, "Sticky Comb", false),
    ROYAL(30102, "Royal Comb", true),
    SOUL(30103, "Soul Comb", false),
    AMNESIC(30104, "Amnesic Comb", false),
    MILITARY(30105, "Military Comb", false),
    PYRO(30200, "Pyro Comb", false),
    CRYO(30201, "Cryo Comb", false),
    AERO(30202, "Aero Comb", false),
    TERA(30203, "Tera Comb", false);

    private static final int FIRST_CROSSBRED = 30100;

    private final int number;
    private final String englishName;
    private final boolean isEdible;

    Comb(int number, String englishName, boolean isEdible) {
        this.number = number;
        this.englishName = englishName;
        this.isEdible = isEdible;
    }

    public int number() {
        return number;
    }

    public String path() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String englishName() {
        return englishName;
    }

    public boolean isEdible() {
        return isEdible;
    }

    /** Whether two families have to come together for it. */
    public boolean isCrossbred() {
        return number >= FIRST_CROSSBRED;
    }
}
