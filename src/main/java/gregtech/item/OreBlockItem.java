package gregtech.item;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import net.minecraft.world.level.block.Block;

/** The item of an ore block. The form is the ground that the ore is in. */
public class OreBlockItem extends MaterialBlockItem {
    public OreBlockItem(Block block, MaterialForm form, Material material) {
        super(block, form, material);
    }
}
