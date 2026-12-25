package gregtech.block.misc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;

import java.util.List;

/**
 * One kind of coin.
 *
 * @param material the name of what it is made of
 */
public record CoinData(String material, CoinPicture picture) {
    private static final int PARTS_OF_A_UNIT = 9;

    public static final Codec<CoinData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("material").forGetter(CoinData::material),
            CoinPicture.CODEC.optionalFieldOf("picture", CoinPicture.SMOOTH).forGetter(CoinData::picture)).apply(instance, CoinData::new));

    public static CoinData smooth(Material material) {
        return new CoinData(material.name(), CoinPicture.SMOOTH);
    }

    public static CoinData ancient(Material material) {
        return new CoinData(material.name(), CoinPicture.ANCIENT);
    }

    public Material materialUsed() {
        return MaterialCatalog.get().material(material);
    }

    /** What is left when it melts. */
    public List<MaterialAmount> contents() {
        return List.of(new MaterialAmount(material, MaterialUnits.UNIT / PARTS_OF_A_UNIT));
    }
}
