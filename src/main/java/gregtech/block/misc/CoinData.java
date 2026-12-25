package gregtech.block.misc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/**
 * What a coin is made of and what is embossed on it.
 *
 * @param material its name
 * @param unique   whether nobody can make another one like it
 * @param shallow  16 rows of 16 bits. Where a bit is set, the coin is a bit thinner
 * @param deep     the same for what is twice as deep. Where both are set, there is nothing at all
 */
public record CoinData(String material, boolean unique, List<Integer> shallow, List<Integer> deep) {
    public static final int SIZE = 16;
    /** How many steps of thickness there are. */
    public static final int THICKNESS = 3;
    private static final int PARTS_OF_A_UNIT = 9;
    private static final List<Integer> SMOOTH = Collections.nCopies(SIZE, 0);

    private static final Codec<List<Integer>> ROWS = Codec.INT.listOf(SIZE, SIZE);
    private static final StreamCodec<ByteBuf, List<Integer>> ROWS_ON_WIRE = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SIZE));

    public static final Codec<CoinData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("material").forGetter(CoinData::material),
            Codec.BOOL.optionalFieldOf("unique", false).forGetter(CoinData::unique),
            ROWS.optionalFieldOf("shallow", SMOOTH).forGetter(CoinData::shallow),
            ROWS.optionalFieldOf("deep", SMOOTH).forGetter(CoinData::deep)).apply(instance, CoinData::new));
    public static final StreamCodec<ByteBuf, CoinData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, CoinData::material, ByteBufCodecs.BOOL, CoinData::unique,
            ROWS_ON_WIRE, CoinData::shallow, ROWS_ON_WIRE, CoinData::deep, CoinData::new);

    private static final List<Integer> CREEPER_SHALLOW = rows(
            "######....######",
            "####........####",
            "##............##",
            "##.....##.....##",
            "#....#.##.#....#",
            "#...########...#",
            ".....##..##.....",
            "...###....###...",
            "...###....###...",
            ".....##..##.....",
            "#...########...#",
            "#....#.##.#....#",
            "##.....##.....##",
            "##............##",
            "####........####",
            "######....######");
    private static final List<Integer> CREEPER_DEEP = rows(
            "######....######",
            "####........####",
            "##....####....##",
            "##..###..###..##",
            "#..##.#..#.##..#",
            "#..#........#..#",
            "..###..##..###..",
            "..#...####...#..",
            "..#...####...#..",
            "..###..##..###..",
            "#..#........#..#",
            "#..##.#..#.##..#",
            "##..###..###..##",
            "##....####....##",
            "####........####",
            "######....######");

    public CoinData {
        shallow = List.copyOf(shallow);
        deep = List.copyOf(deep);
    }

    private static List<Integer> rows(String... rows) {
        return List.of(rows).stream().map(row -> IntStream.range(0, SIZE).filter(z -> row.charAt(z) == '#').map(z -> 1 << z).sum()).toList();
    }

    /** What comes out of a mold that nothing is carved into, and all molds are like that. */
    public static CoinData smooth(Material material) {
        return new CoinData(material.name(), false, SMOOTH, SMOOTH);
    }

    /** The coins that are found in old chests. */
    public static CoinData ancient(Material material) {
        return new CoinData(material.name(), true, CREEPER_SHALLOW, CREEPER_DEEP);
    }

    public Material materialUsed() {
        return MaterialCatalog.get().material(material);
    }

    public boolean isSmooth() {
        return shallow.equals(SMOOTH) && deep.equals(SMOOTH);
    }

    /** How thick it is at a point, from 0 to {@link #THICKNESS}. */
    public int thickness(int x, int z) {
        return THICKNESS - (shallow.get(x) >> z & 1) - 2 * (deep.get(x) >> z & 1);
    }

    /** What is left when it melts. */
    public List<MaterialAmount> contents() {
        return List.of(new MaterialAmount(material, MaterialUnits.UNIT / PARTS_OF_A_UNIT));
    }
}
