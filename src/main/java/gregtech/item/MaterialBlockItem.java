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
        this(block, form, material, form.stackSize());
    }

    /** For blocks that do not stack like their form usually does. */
    public MaterialBlockItem(Block block, MaterialForm form, Material material, int stackSize) {
        super(block, new Properties().stacksTo(stackSize));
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
