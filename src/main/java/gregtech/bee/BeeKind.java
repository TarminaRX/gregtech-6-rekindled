package gregtech.bee;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One of the 80 kinds of bumblebees. Four of each {@link BeeFamily}, one better than the other.
 *
 * @param number      the damage value of its drones in the original
 * @param description what the original says about it, or empty
 */
public record BeeKind(int number, String englishName, String description) {
    private static final int LEVELS = 4;
    private static final int STAGES = 10;
    /** By number, in the order of the original. */
    private static final Map<Integer, BeeKind> ALL = new LinkedHashMap<>();

    static {
        add(0, "Wild Bumblebee", "");
        add(10, "Captive Bumblebee", "Is used to enprisonment");
        add(20, "Common Bumblebee", "Works hard for its Family");
        add(30, "Cultivated Bumblebee", "Drinks Wine while watching Oprah");
        add(100, "Surfing Bumblebee", "Too chill to work regularily");
        add(110, "Swimming Bumblebee", "");
        add(120, "Diving Bumblebee", "Not gonna jump into Green Water");
        add(130, "Subnautic Bumblebee", "Its Wings became Air Tanks");
        add(200, "Apprentice Bumblebee", "");
        add(210, "Magician Bumblebee", "");
        add(220, "Wizard Bumblebee", "");
        add(230, "Dumblebee", "");
        add(300, "Nether Bumblebee", "");
        add(310, "Hellish Bumblebee", "");
        add(320, "Impish Bumblebee", "");
        add(330, "Demonic Bumblebee", "");
        add(400, "End Bumblebee", "The End is nigh!");
        add(410, "Void Bumblebee", "Voids parts of its work for no reason");
        add(420, "Alienated Bumblebee", "Doesn't feel comfortable with Society");
        add(430, "Nihilistic Bumblebee", "Who cares? Nothing matters.");
        add(500, "Stoned Bumblebee", "Duuuude");
        add(510, "Rocking Bumblebee", "");
        add(520, "Hard Rock Bumblebee", "");
        add(530, "Bumbelvis", "Has left the Building");
        add(600, "Jungle Bumblebee", "");
        add(610, "Jungle Bumblebee (T2)", "");
        add(620, "Jungle Bumblebee (T3)", "");
        add(630, "Bumblezan", "BuzzIAH!-IAH!");
        add(700, "Frosty Bumblebee", "");
        add(710, "North Pole Bumblebee", "");
        add(720, "Bumble Elf", "");
        add(730, "Bumble Claus", "Ho Ho Ho!");
        add(800, "Bumbleshroom", "");
        add(810, "Bumble Toad", "");
        add(820, "Bumble Bro", "It's a me! Bumblio!");
        add(830, "Bumble Peach", "Is in another Castle!");
        add(900, "Sandy Bumblebee", "");
        add(910, "Sandy Bumblebee (T2)", "");
        add(920, "Sandy Bumblebee (T3)", "");
        add(930, "Bumbobee", "Shop at Sahara!");
        add(10000, "Creative Bumblebee", "Interested in Pottery");
        add(10010, "Builder Bumblebee", "Also known as Bumblebob the Builder");
        add(10020, "Masonic Bumblebee", "Is free to build Brick Walls");
        add(10030, "Illuminumblebee", "Nothing suspicious around here");
        add(10100, "Industrial Bumblebee", "Revolutionises Comb Production");
        add(10110, "Overseer Bumblebee", "Effectively orders around the Workforce");
        add(10120, "Bumble Tycoon", "Taking over the Bumblebeesiness");
        add(10130, "Monopolistic Bumblebee", "Owns everything and everyone");
        add(10200, "Bumbleknight", "For the King of Bumble Castle!");
        add(10210, "Colonial Bumblebee", "For the Queen of Bumbleland!");
        add(10220, "Royal Bumblebee", "Member of the Royal Family");
        add(10230, "Bumblemonarch", "Ruling over the Bumblecountry");
        add(10300, "Bumblegoth", "Hangs around in dark places");
        add(10310, "Occult Bumblebee", "Practices occult Rituals");
        add(10320, "Antichristumblebee", "Screw Bumblebeesus!");
        add(10330, "Satanic Bumblebee", "Heil Bumblesatan!");
        add(10400, "Forgetful Bumblebee", "What was I supposed to do again? It slipped my mind.");
        add(10410, "Amnesic Bumblebee", "Who are you? And who am I even?");
        add(10420, "Bumbleheimers", "Could you get me some Honey? Thanks. Could you get me some Honey?");
        add(10430, "Bumble in Black", "You did not see anything unusual. I did not wiggle my Butt.");
        add(10500, "Private Bumble", "Reporting for Duty!");
        add(10510, "Lt. Bumbleson", "Yes Sir!");
        add(10520, "Colonel Bumble O'Beeill", "Leading the Team");
        add(10530, "General Bumblemond", "In charge of the Bumblyene Mountain Base");
        add(20000, "Blazing Bumblebee", "");
        add(20010, "Flaming Bumblebee", "");
        add(20020, "Bumbletrantor", "The Last Stormbumble");
        add(20030, "Pyro Bumble", "Likes Unicorns, Rainbows and Candy");
        add(20100, "Blizzful Bumblebee", "");
        add(20110, "Freezing Bumblebee", "");
        add(20120, "Mr. Bumblefreeze", "Ice to meet you!");
        add(20130, "Cryo Bumble", "Delivered Pizza to I.C.Wiener");
        add(20200, "Blitzing Bumblebee", "");
        add(20210, "Storming Bumblebee", "");
        add(20220, "Bumbleaang", "The Last Bumblebender");
        add(20230, "Aero Bumble", "According to the Laws of Fluid Dynamics, this Bumblebee CAN Fly!");
        add(20300, "Basalzed Bumblebee", "");
        add(20310, "Quakeing Bumblebee", "With a mighty White Beard!");
        add(20320, "Earth Bound Bumblebee", "PK Bumble!");
        add(20330, "Tera Bumble", "By your Powers combined, I am Captain Bumblebee!");
    }

    private static void add(int number, String englishName, String description) {
        ALL.put(number, new BeeKind(number, englishName, description));
    }

    public static List<BeeKind> all() {
        return List.copyOf(ALL.values());
    }

    public static BeeKind of(int number) {
        BeeKind kind = ALL.get(number);
        if (kind == null) throw new IllegalArgumentException("There is no bumblebee " + number);
        return kind;
    }

    /** The first kind of a family, which lives in the wild if it is not crossbred. */
    public static BeeKind first(BeeFamily family) {
        return of(family.number() * STAGES * STAGES);
    }

    public BeeFamily family() {
        return BeeFamily.of(number / (STAGES * STAGES));
    }

    /** From 0 to 3. */
    public int level() {
        return number / STAGES % STAGES;
    }

    boolean isHighest() {
        return level() == LEVELS - 1;
    }

    BeeKind next(int levels) {
        return of(number + levels * STAGES);
    }

    /** Its part of an identifier. "Wild Bumblebee" is just "wild". Saved in worlds. */
    public String path() {
        return englishName.toLowerCase(Locale.ROOT).replace(" bumblebee", "").replaceAll("[^a-z0-9]+", "_").replaceAll("_$", "");
    }

    /** The damage value of a stage in the original. */
    public int number(BeeStage stage) {
        return number + stage.number();
    }
}
