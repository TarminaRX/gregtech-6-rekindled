package gregtech.item;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** The item of an ore block. The form is the ground that the ore is in. */
public class OreBlockItem extends BlockItem {
    private final MaterialForm form;
    private final Material material;

    public OreBlockItem(Block block, MaterialForm form, Material material) {
        super(block, new Properties().stacksTo(form.stackSize()));
        this.form = form;
        this.material = material;
    }

    public MaterialForm form() {
        return form;
    }

    public Material material() {
        return material;
    }
}
