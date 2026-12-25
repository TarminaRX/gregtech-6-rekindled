package gregtech.block.misc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/**
 * What is embossed on a coin.
 *
 * @param unique  whether nobody can make another one like it
 * @param shallow 16 rows of 16 bits. Where a bit is set, the coin is a bit thinner
 * @param deep    the same for what is twice as deep. Where both are set, there is nothing at all
 */
public record CoinPicture(boolean unique, List<Integer> shallow, List<Integer> deep) {
    public static final int SIZE = 16;
    /** How many steps of thickness there are. */
    public static final int THICKNESS = 3;
    private static final List<Integer> FLAT = Collections.nCopies(SIZE, 0);

    private static final Codec<List<Integer>> ROWS = Codec.INT.listOf(SIZE, SIZE);
    private static final StreamCodec<ByteBuf, List<Integer>> ROWS_ON_WIRE = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SIZE));

    public static final Codec<CoinPicture> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("unique", false).forGetter(CoinPicture::unique),
            ROWS.optionalFieldOf("shallow", FLAT).forGetter(CoinPicture::shallow),
            ROWS.optionalFieldOf("deep", FLAT).forGetter(CoinPicture::deep)).apply(instance, CoinPicture::new));
    public static final StreamCodec<ByteBuf, CoinPicture> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CoinPicture::unique,
            ROWS_ON_WIRE, CoinPicture::shallow, ROWS_ON_WIRE, CoinPicture::deep, CoinPicture::new);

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

    public CoinPicture {
        shallow = List.copyOf(shallow);
        deep = List.copyOf(deep);
    }

    private static List<Integer> rows(String... rows) {
        return List.of(rows).stream().map(row -> IntStream.range(0, SIZE).filter(z -> row.charAt(z) == '#').map(z -> 1 << z).sum()).toList();
    }

    /** What comes out of a mold that nothing is carved into, and all molds are like that. */
    public static final CoinPicture SMOOTH = new CoinPicture(false, FLAT, FLAT);
    /** That of the coins which are found in old chests. */
    public static final CoinPicture ANCIENT = new CoinPicture(true, CREEPER_SHALLOW, CREEPER_DEEP);

    /** How thick a coin is at a point, from 0 to {@link #THICKNESS}. */
    public int thickness(int x, int z) {
        return THICKNESS - (shallow.get(x) >> z & 1) - 2 * (deep.get(x) >> z & 1);
    }

    public boolean isFlat() {
        return shallow.equals(FLAT) && deep.equals(FLAT);
    }
}
