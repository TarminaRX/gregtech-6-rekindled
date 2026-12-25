package gregtech.cover;

import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;

/**
 * One layer of what a cover looks like.
 *
 * @param texture below {@code textures} and without the file ending, on the atlas of blocks
 * @param color   what it is multiplied with, as ARGB
 * @param glowing whether it can be seen in the dark
 */
public record CoverPicture(ResourceLocation texture, int color, boolean glowing) {
    private static final int WHITE = 0xFFFFFFFF;

    public static CoverPicture plain(ResourceLocation texture) {
        return new CoverPicture(texture, WHITE, false);
    }

    /** @param name file below {@code textures/block/cover} */
    public static CoverPicture of(String name) {
        return plain(GregTech.id("block/cover/" + name));
    }

    static CoverPicture glowing(String name) {
        return new CoverPicture(GregTech.id("block/cover/" + name), WHITE, true);
    }
}
