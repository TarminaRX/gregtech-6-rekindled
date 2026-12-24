package gregtech.item;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import net.minecraft.world.item.Item;

/** An item that is one {@link Material} in one {@link MaterialForm}, such as a bronze plate. */
public class MaterialItem extends Item {
    private final MaterialForm form;
    private final Material material;

    public MaterialItem(MaterialForm form, Material material) {
        super(new Properties().stacksTo(form.stackSize()));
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
