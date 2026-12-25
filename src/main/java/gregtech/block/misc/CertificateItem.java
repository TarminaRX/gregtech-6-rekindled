package gregtech.block.misc;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Never vanishes when it lies around. */
public final class CertificateItem extends BlockItem {
    static final int LIFESPAN = 1_728_000;

    public CertificateItem(CertificateBlock block) {
        super(block, new Properties());
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return LIFESPAN;
    }
}
