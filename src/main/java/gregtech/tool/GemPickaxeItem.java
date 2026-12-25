package gregtech.tool;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Only its tips wear off. The rest of the head can take new ones. */
public final class GemPickaxeItem extends MaterialToolItem {
    public GemPickaxeItem() {
        super(ToolTypes.GEM_PICKAXE);
    }

    @Override
    protected ItemStack remains(ToolMaterials materials, RandomSource random) {
        return MaterialItemLookup.stack("toolHeadPickaxeGem", MaterialCatalog.get().material("Empty"), 1);
    }
}
