package gregtech.machine.multiblock.process;

import gregtech.machine.processing.PacketLimits;
import gregtech.material.Material;

import java.util.List;

/**
 * Digs ore out of bedrock for ever.
 *
 * <p>Each piece costs {@value #ENERGY_PER_PIECE} RU and {@value #LUBRICANT_PER_PIECE} L of lubricant, and only one at a
 * time fits in. It takes up to 128 tries on average to hit all it can find: every entry of the list of ores has a chance
 * of 1 in 128, and the rest is plain rock.
 *
 * <p><b>Rotation</b> goes in through the four parts next to the middle of the layer below the main block, and through
 * the main block. <b>Lubricant</b> goes in through all other titanium walls and the main block, whose tank holds
 * {@value #LUBRICANT_CAPACITY} L. Drill heads do nothing. The <b>piece</b> is pushed out of the top of the main block.
 *
 * <p>The list of ores comes from the nine blocks below the drill heads: a bedrock ore is in it twice and a small one
 * once. All nine have to be bedrock or an ore of it.
 */
public final class BedrockDrillProcess {
    public interface Surroundings {
        /** Pushes the last piece out. @return whether there is room for a new one now */
        boolean makeRoom();

        /** Whether the structure is complete. */
        boolean isComplete();

        /** @return whether there was enough lubricant. If not, none is used */
        boolean useLubricant(long amount);

        /** @return a random number from 0 to {@code bound - 1} */
        int random(int bound);

        /** @param material the name of what the ore is of, which can be a byproduct of an ore of the list */
        void digOre(String material, int rock);

        void digRock(int rock);

        /** One dust of bedrock. */
        void digBedrockDust();
    }

    public static final PacketLimits INPUT = new PacketLimits(1_024, 2_048, 4_096);
    /** What happens if it turns too fast. */
    public static final int EXPLOSION_STRENGTH = 6;
    public static final long ENERGY_PER_PIECE = 32_768;
    public static final long LUBRICANT_PER_PIECE = 100;
    public static final long LUBRICANT_CAPACITY = 16_000;

    private static final long CAPACITY = 40_000;
    private static final int ORE_ODDS = 128;
    private static final int BYPRODUCT_ODDS = 32;
    private static final int RARE_ODDS = 1_000;

    private final int rocks;
    private long energy;
    private int rock;

    /**
     * @param rocks how many kinds of rock there are. The original has its own stones in their order, then vanilla's, and
     *              another one if there is deepslate, which comes instead of vanilla's rock for every even number that has
     *              no rock. What a number means depends on the dimension: in the nether it is always netherrack
     * @param rock  the kind it starts with, which should be random for a new one
     */
    public BedrockDrillProcess(int rocks, int rock) {
        this.rocks = rocks;
        this.rock = rock;
    }

    public void load(long energy, int rock) {
        this.energy = energy;
        this.rock = rock;
    }

    public long energy() {
        return energy;
    }

    public int rock() {
        return rock;
    }

    /** @return how many packets were used. If one is stronger than {@link #INPUT} allows, the caller lets it explode */
    public long insert(long speed, long packets, boolean simulate) {
        long strength = Math.abs(speed);
        if (strength == 0) return 0;
        if (strength < INPUT.minimum()) return packets;
        if (energy > CAPACITY) return 0;
        if (!simulate && strength <= INPUT.maximum()) energy += strength * packets;
        return packets;
    }

    /** @param ores one entry for each chance of an ore */
    public void tick(List<Material> ores, Surroundings surroundings) {
        boolean hasRoom = surroundings.makeRoom();
        if (energy < ENERGY_PER_PIECE || !hasRoom || !surroundings.isComplete() || !surroundings.useLubricant(LUBRICANT_PER_PIECE)) return;
        energy -= ENERGY_PER_PIECE;
        if (surroundings.random(RARE_ODDS) == 0) rock = surroundings.random(rocks);
        int selected = surroundings.random(ORE_ODDS);
        if (selected < ores.size()) surroundings.digOre(material(ores.get(selected), surroundings), rock);
        else if (surroundings.random(RARE_ODDS) == 0) surroundings.digBedrockDust();
        else surroundings.digRock(rock);
    }

    private static String material(Material ore, Surroundings surroundings) {
        String material = ore.name();
        if (surroundings.random(BYPRODUCT_ODDS) == 0 && !ore.byproducts().isEmpty()) {
            material = ore.byproducts().get(surroundings.random(ore.byproducts().size()));
        }
        return material.startsWith("Hexorium") || material.equals("AnyHexorium") ? hexorium(surroundings.random(20)) : material;
    }

    /** Hexorium comes in random colours, whatever the ore was. */
    private static String hexorium(int random) {
        if (random < 10) return "HexoriumWhite";
        if (random < 17) return "HexoriumBlack";
        return switch (random) {
            case 17 -> "HexoriumRed";
            case 18 -> "HexoriumGreen";
            default -> "HexoriumBlue";
        };
    }
}
