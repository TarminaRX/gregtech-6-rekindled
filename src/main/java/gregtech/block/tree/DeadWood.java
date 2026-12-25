package gregtech.block.tree;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;

/**
 * Logs that lie or stand around long after their tree is gone.
 *
 * <p>The biomes are those of {@code tree-biomes.json}.
 */
public enum DeadWood implements StringRepresentable {
    DEAD("Dead", 0, 8, "plains", "sunflower_plains", "meadow", "desert", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest",
            "dark_forest", "savanna", "savanna_plateau", "windswept_savanna", "badlands", "eroded_badlands", "wooded_badlands"),
    ROTTEN("Rotten", 1, 3, "swamp", "mangrove_swamp", "jungle", "sparse_jungle", "bamboo_jungle"),
    MOSSY("Mossy", 2, 8, "plains", "sunflower_plains", "meadow", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest",
            "dark_forest", "swamp", "mangrove_swamp"),
    FROZEN("Frozen", 3, 8, "frozen_river", "snowy_plains", "ice_spikes", "snowy_taiga", "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks");

    public static final Codec<DeadWood> CODEC = StringRepresentable.fromEnum(DeadWood::values);
    /** Their old name, and the one of the fireproof ones. */
    public static final String ORIGINAL_LOG = "gregtech:gt.block.log.1";

    private final String englishName;
    private final int originalKind;
    private final int rarity;
    private final List<String> biomes;

    DeadWood(String englishName, int originalKind, int rarity, String... biomes) {
        this.englishName = englishName;
        this.originalKind = originalKind;
        this.rarity = rarity;
        this.biomes = List.of(biomes).stream().map(name -> "minecraft:" + name).toList();
    }

    public String englishName() {
        return englishName;
    }

    /** Damage value of an upright log. */
    public int originalKind() {
        return originalKind;
    }

    /** One in so many chunks gets one, if there is any of its biomes in it. */
    public int rarity() {
        return rarity;
    }

    public List<String> biomes() {
        return biomes;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
