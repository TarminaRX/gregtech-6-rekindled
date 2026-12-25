package gregtech.cover;

import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * One layer of what a cover looks like.
 *
 * @param texture below {@code textures} and without the file ending, on the atlas of blocks
 * @param color   what it is multiplied with, as ARGB
 * @param glowing whether it can be seen in the dark
 * @param copied  a block whose side it shows instead of a texture, or null
 */
public record CoverPicture(ResourceLocation texture, int color, boolean glowing, @Nullable BlockState copied) {
    private static final int WHITE = 0xFFFFFFFF;

    public CoverPicture(ResourceLocation texture, int color, boolean glowing) {
        this(texture, color, glowing, null);
    }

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

    CoverPicture colored(int color) {
        return new CoverPicture(texture, color, glowing, copied);
    }

    static CoverPicture copyOf(BlockState block) {
        return new CoverPicture(GregTech.id("block/cover/canvas"), WHITE, false, block);
    }
}
