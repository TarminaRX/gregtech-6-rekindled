package gregtech.item;

import gregtech.material.FurnaceFuel;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** An item that is one {@link Material} in one {@link MaterialForm}, such as a bronze plate. */
public class MaterialItem extends Item {
    /** What a filled item leaves in the crafting grid: the empty one of the same form. By form. */
    private static final Map<String, String> EMPTY_CONTAINERS = Map.of("chemtube", "Empty");

    private final MaterialForm form;
    private final Material material;
    private final int burnTime;

    public MaterialItem(MaterialForm form, Material material) {
        super(MaterialItemProperties.of(form, material, new Properties().stacksTo(form.stackSize())));
        this.form = form;
        this.material = material;
        this.burnTime = FurnaceFuel.burnTime(form, material);
    }

    public MaterialForm form() {
        return form;
    }

    public Material material() {
        return material;
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) {
        return burnTime;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        String empty = EMPTY_CONTAINERS.get(form.name());
        if (empty == null || empty.equals(material.name())) return ItemStack.EMPTY;
        return MaterialItemLookup.stack(form.name(), MaterialCatalog.get().material(empty), 1);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return !getCraftingRemainingItem(stack).isEmpty();
    }
}
