package gregtech.worldgen.dungeon;

import java.util.List;

/**
 * Names and lists of the original that its dungeons draw from, as the export found them. Their lengths matter: the original
 * picks from them with its random numbers.
 */
final class Originals {
    private Originals() {}

    /** {@code BlocksGT.stones}. Each has slabs called name + ".slab." + side. */
    static final List<String> STONES = List.of(
            "gregtech:gt.stone.granite.black", "gregtech:gt.stone.granite.red", "gregtech:gt.stone.basalt",
            "gregtech:gt.stone.marble", "gregtech:gt.stone.limestone", "gregtech:gt.stone.granite",
            "gregtech:gt.stone.diorite", "gregtech:gt.stone.andesite", "gregtech:gt.stone.komatiite",
            "gregtech:gt.stone.greenschist", "gregtech:gt.stone.blueschist", "gregtech:gt.stone.kimberlite",
            "gregtech:gt.stone.quartzite", "gregtech:gt.stone.prismarine.light", "gregtech:gt.stone.prismarine.dark",
            "gregtech:gt.stone.slate", "gregtech:gt.stone.shale");

    /** {@code IL.KEYS}: brass, bronze, copper, gold, iron, lead, plastic, platinum, silver, tin. */
    static final List<String> KEYS = List.of(
            "gregtech:gt.multiitem.randomtools/30005", "gregtech:gt.multiitem.randomtools/30004", "gregtech:gt.multiitem.randomtools/30002",
            "gregtech:gt.multiitem.randomtools/30001", "gregtech:gt.multiitem.randomtools/30000", "gregtech:gt.multiitem.randomtools/30008",
            "gregtech:gt.multiitem.randomtools/30009", "gregtech:gt.multiitem.randomtools/30007", "gregtech:gt.multiitem.randomtools/30006",
            "gregtech:gt.multiitem.randomtools/30003");

    /** {@code CS.DYES_INT}: the colours of paint, as RGB. */
    static final int[] DYES = {
            2105376, 16711680, 65280, 6307840, 255, 8388736, 65535, 12632256,
            8421504, 16761024, 8454016, 16776960, 8421631, 16711935, 16744448, 16777215};

    static final int HEXORIUM_MONOLITHS = 18;

    /** {@code BlocksGT.FLOWER_TILES} with their damage values. */
    static final List<String> FLOWERS = List.of(
            "minecraft:yellow_flower:0", "minecraft:red_flower:0", "minecraft:red_flower:1",
            "minecraft:red_flower:2", "minecraft:red_flower:3", "minecraft:red_flower:4",
            "minecraft:red_flower:5", "minecraft:red_flower:6", "minecraft:red_flower:7",
            "minecraft:red_flower:8");

    /** {@code BlocksGT.POT_FLOWER_TILES} with their damage values. */
    static final List<String> POT_FLOWERS = List.of(
            "minecraft:cactus:0", "minecraft:brown_mushroom:0", "minecraft:red_mushroom:0",
            "minecraft:yellow_flower:0", "minecraft:red_flower:0", "minecraft:red_flower:1",
            "minecraft:red_flower:2", "minecraft:red_flower:3", "minecraft:red_flower:4",
            "minecraft:red_flower:5", "minecraft:red_flower:6", "minecraft:red_flower:7",
            "minecraft:red_flower:8");

    static final String FLOWERS_A = "gregtech:gt.block.flower.a";
    static final int FLOWERS_A_KINDS = 10;
    static final String FLOWERS_B = "gregtech:gt.block.flower.b";
    static final int FLOWERS_B_KINDS = 8;
    static final String SAPLINGS_AB = "gregtech:gt.block.sapling";
    static final int SAPLINGS_AB_KINDS = 8;
    static final String SAPLINGS_CD = "gregtech:gt.block.sapling.cd";
    static final int SAPLINGS_CD_KINDS = 1;
    static final String PLANKS2_SLAB = "gregtech:gt.block.planks2.slab.1";
    static final String CONCRETE = "gregtech:gt.block.concrete";
    static final String GLASS = "gregtech:gt.block.glass";
    static final String GLOW_GLASS = "gregtech:gt.block.glass.glow";
    static final String BARS_BRASS = "gregtech:gt.block.bars.brass";
    static final String BARS_STEEL = "gregtech:gt.block.bars.steel";
    static final String SPIKES_STEEL = "gregtech:gt.block.spikes.steel";
    static final String GLOWTUS = "gregtech:gt.block.lilypad.glowtus";
    static final String BLOCK_RAW = "gregtech:gt.meta.storage.raw";

    /** {@code MultiTileEntityMold.MOLD_RECIPES.keySet()} in the order of its hash map: the shapes carved into molds. */
    static final int[] MOLD_SHAPES = {
            24576, 33792, 12288, 6144, 3072, 30720, 31744, 15360, 105472, 101376, 67584, 98304,
            135168, 2130978, 235520, 202752, 196608, 210944, 203776, 232448, 3, 270336, 4261956, 6,
            393216, 405504, 421888, 407552, 476160, 471040, 491520, 523264, 464896, 571392, 540672, 8523912,
            12, 811008, 815104, 786432, 942080, 929792, 1046528, 15, 1047552, 983040, 1015808, 1014784,
            1031168, 1081344, 1149952, 1285120, 1278976, 17047824, 7441511, 24, 30, 31, 2065408, 1056,
            64544, 39968, 2169856, 33, 33825, 2198528, 101408, 2162688, 2299904, 236576, 2557952, 2570240,
            10976384, 14883022, 3145728, 1082400, 7576642, 1082401, 7445568, 3244032, 3245056, 3246080, 3251200, 7576640,
            7407682, 3375104, 7543872, 2112, 79936, 101440, 7234, 66, 2198627, 4339712, 4325376, 202816,
            4427776, 231488, 67650, 4397056, 4430848, 4599808, 2119, 473152, 5115904, 5140480, 1116225, 3247201,
            3247203, 3247202, 5741568, 29766044, 6291456, 3168, 7264, 96, 35936, 2164800, 3169, 68704,
            3170, 2164802, 6490112, 6495232, 6502400, 6520832, 6492160, 6488064, 99, 1123, 14891136, 15153284,
            2147, 7267, 232544, 2164807, 14815364, 72807, 15087744, 15153280, 6750208, 103, 3175, 7407616,
            7441408, 7438336, 7511040, 1150051, 7536640, 7576576, 7573504, 7542784, 7570432, 7838720, 7836672, 8363008,
            4224, 22506965, 159872, 138368, 236672, 202880, 8679424, 8650752, 14468, 132, 4397254, 8794112,
            405632, 135300, 8855552, 462976, 8861696, 9199616, 4238, 946304, 7576802, 7576807, 7574759, 2232450,
            6494402, 244896, 6494406, 6798528, 7335, 4438244, 6494404, 10991616, 11483136, 5479648, 7542983, 12582912,
            192, 6336, 7360, 14528, 71872, 6338, 137408, 4329600, 2333920, 2332896, 2329824, 235712,
            2333927, 6340, 2170087, 12980224, 4294, 198, 2246, 12976128, 12990464, 13004800, 12984320, 14534,
            7366, 72903, 30306568, 29782272, 4329604, 6343, 465088, 13041664, 199, 29630728, 4329614, 30175488,
            145614, 30306560, 13500416, 206, 6350, 7576736, 3296, 40160, 6368, 67808, 1249, 236770,
            232674, 7393, 101600, 235746, 179424, 14815232, 138464, 202976, 234720, 244960, 261344, 236768,
            14882816, 227, 14876672, 4324, 7396, 15022080, 171239, 2300102, 72935, 236773, 230, 15073280,
            15085568, 7399, 15153152, 15147008, 15185920, 15181824, 1255, 4327, 15140864, 15237120, 15677440, 15599,
            15673344, 15728640, 15973376, 16202752, 16744448, 16759808, 8448, 1118480, 276736, 405760, 473344, 28936,
            17301504, 264, 8794508, 270600, 17588224, 811264, 925952, 17711104, 17723392, 5224768, 17809408, 18284544,
            16252399, 8476, 18873344, 15153604, 15153614, 15149518, 4464900, 12988804, 17043521, 474432, 489792, 12988812,
            14670, 12988808, 8876488, 13597056, 21983232, 10959296, 15085966, 24894479, 12672, 384, 14720, 29056,
            25165824, 143744, 274816, 8659200, 12676, 4667840, 4665792, 471424, 4659648, 12680, 4667854, 8659208,
            29068, 145806, 8588, 14732, 396, 4492, 25952256, 4340174, 25960448, 25980928, 25968640, 930176,
            12686, 26083328, 398, 8659228, 291228, 412, 12700, 15153472, 17856, 6592, 12736, 31388702,
            80320, 2498, 135616, 14786, 473540, 465348, 203200, 471492, 29630464, 276928, 358848, 343488,
            29765632, 405952, 454, 29753344, 489920, 474560, 469440, 473536, 8648, 14792, 163274, 30044160,
            4600204, 342478, 145870, 460, 30146560, 30171136, 473546, 30306304, 14798, 2510, 30294016, 30281728,
            8654, 30404608, 30363648, 30371840, 15823, 465, 31198, 31457280, 480, 32224, 31388732, 2563522,
            212454, 7653, 523744, 5607, 7655, 506336, 31946752, 499168, 14826, 14830, 32405504, 10734,
            32503808, 32473088, 32505856, 32997376, 33422336, 33488896, 511, 33539072, 33521664, 33553408, 16896, 33554431,
            15752951, 556544, 553472, 811520, 946688, 528, 17589016, 541200, 33554404, 14880, 558, 1048096,
            32473054, 30307208, 30307228, 30299036, 31487933, 29423549, 8929800, 25977608, 948864, 7888631, 25977624, 29340,
            25977616, 21918592, 30171932, 25344, 29440, 768, 287488, 17318400, 25352, 549632, 9335680, 9331584,
            942848, 9319296, 25360, 9335708, 8680348, 17318416, 291612, 792, 17176, 8984, 29464, 25372,
            796, 11512810, 30306944, 24894983, 32639, 13184, 25472, 160640, 4996, 271232, 29572, 947080,
            930696, 942984, 406400, 553856, 686976, 811904, 908, 938880, 949120, 950144, 947072, 29584,
            17296, 9200408, 684956, 291740, 920, 947092, 29596, 5020, 17308, 31646, 5242879, 960,
            32704, 424908, 5127044, 15306, 15310, 11214, 1015744, 998336, 1012672, 29652, 29660, 21468,
            991, 16352, 32736, 992, 31712, 343012, 2017, 8167, 589792, 1048544, 1044448, 16367,
            1007, 17392, 32753, 29692, 1022, 31742, 18431, 32767, 1023};
}
