package gregtech.material;

/** Names of the original mod's material and form flags that the port uses so far. */
public final class MaterialTags {
    /** Forms that creative tabs leave out. */
    public static final String HIDDEN_FORM = "NEI.HIDDEN";
    /** Materials that offer no resistance to explosions. */
    public static final String EXPLOSIVE = "PROPERTIES.EXPLOSIVE";
    /** Materials that are as bright in the dark as in daylight. */
    public static final String GLOWING = "PROPERTIES.GLOWING";
    /** Materials that the ender dragon cannot destroy. */
    public static final String DRAGON_PROOF = "PROPERTIES.ENDER_DRAGON_PROOF";
    /** Materials that the wither cannot destroy. */
    public static final String WITHER_PROOF = "PROPERTIES.WITHER_PROOF";

    /** Forms that count as ore, including raw ore and storage blocks of it. */
    public static final String ORE_FORM = "PREFIX.ORE";
    /** Ores in sand or gravel, which have nothing solid to crush. */
    public static final String DUST_ORE_FORM = "PREFIX.DUST_ORE";
    /** Ores that give the usual amount, including raw ore. */
    public static final String STANDARD_ORE_FORM = "PREFIX.STANDARD_ORE";
    /** Ores that give twice as much. */
    public static final String DENSE_ORE_FORM = "PREFIX.DENSE_ORE";
    public static final String CONTAINER_FORM = "PREFIX.IS_CONTAINER";

    public static final String INVALID = "PROPERTIES.INVALID_MATERIAL";
    public static final String ANTIMATTER = "ATOMIC.ANTIMATTER";
    public static final String COATED = "COMPOUNDS.COATED";
    public static final String FLAMMABLE = "PROPERTIES.FLAMMABLE";
    public static final String STONE = "PROPERTIES.STONE";
    public static final String WOOD = "PROPERTIES.WOOD";
    public static final String BRITTLE = "PROPERTIES.BRITTLE";
    public static final String FOOD = "PROPERTIES.FOOD";
    public static final String MEAT = "PROPERTIES.MEAT";
    public static final String ROTTEN = "PROPERTIES.ROTTEN";
    public static final String QUARTZ = "PROPERTIES.QUARTZ";
    public static final String BOUNCY = "PROPERTIES.BOUNCY";
    public static final String STRETCHY = "PROPERTIES.STRETCHY";
    /** Tools of it put what they mine straight into the inventory. */
    public static final String AUTO_COLLECTING = "PROPERTIES.AUTO_COLLECTING";
    /** Can be ground by hand, at least in small pieces. */
    public static final String GRINDABLE = "PROCESSING.MORTAR_GRINDABLE";
    /** Can be shaped with a hammer. */
    public static final String SMITHABLE = "PROCESSING.SMITHABLE";

    /** Simple enough for a furnace, and not much work for other machines either. */
    public static final String FURNACE = "PROCESSING.FURNACE";
    public static final String SOFT = "PROPERTIES.SOFT";
    public static final String LAYERED = "COMPOUNDS.LAYERED";
    /** Its ores have some cinnabar between them. */
    public static final String GIVES_CINNABAR = "PROCESSING.PULVERIZING_CINNABAR";

    /** Eats crucibles and molds that are not made for it. */
    public static final String ACID = "PROPERTIES.ACID";
    public static final String UNBURNABLE = "PROPERTIES.UNBURNABLE";
    /** Melts when it gets hot, rather than just burning. */
    public static final String MELTING = "PROCESSING.MELTING";
    /** Plates of it are cut like gems when they cool down in a mold. */
    public static final String COOLS_TO_CRYSTAL = "PROCESSING.COOL2CRYSTAL";

    /** Too precious or useless to melt down in a smelter. */
    public static final String NOT_FOR_SMELTERS = "PROCESSING.BLACKLISTED_SMELTER";
    public static final String EXTRUDABLE = "PROCESSING.EXTRUDABLE";
    /** Gets soft enough for the shapes of steel. */
    public static final String EXTRUDABLE_EASILY = "PROCESSING.EXTRUDABLE_SIMPLE";

    /** Forms that can be put into an extruder. */
    public static final String EXTRUDABLE_FORM = "PREFIX.EXTRUDER_FODDER";
    public static final String INGOT_BASED_FORM = "PREFIX.INGOT_BASED";
    public static final String GEM_BASED_FORM = "PREFIX.GEM_BASED";
    public static final String DUST_BASED_FORM = "PREFIX.DUST_BASED";
    /** Forms that melt down to what they are made of. */
    public static final String RECYCLABLE_FORM = "PREFIX.RECYCLABLE";
    /** Ores on their way through the machines, clean or not. */
    public static final String ORE_PROCESSING_FORM = "PREFIX.ORE_PROCESSING_BASED";
    /** Ores on their way through the machines that are not clean yet. */
    public static final String DIRTY_ORE_FORM = "PREFIX.ORE_PROCESSING_DIRTY";

    private MaterialTags() {}
}
