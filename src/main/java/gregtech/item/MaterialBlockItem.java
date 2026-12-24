package gregtech.item;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** The item of a block that is a form of a material, such as an iron machine casing. */
public class MaterialBlockItem extends BlockItem {
    private final MaterialForm form;
    private final Material material;

    public MaterialBlockItem(Block block, MaterialForm form, Material material) {
        super(block, new Properties().stacksTo(form.stackSize()));
        this.form = form;
        this.material = material;
    }

    public final MaterialForm form() {
        return form;
    }

    public final Material material() {
        return material;
    }
}
