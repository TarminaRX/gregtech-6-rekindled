package gregtech.tool;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * One of the pictures that make up a tool, drawn in the colour of a part.
 *
 * @param part    whose colour it takes
 * @param form    the form whose texture it borrows from the material of the part, if it does
 * @param picture otherwise a picture that is the same for every material
 */
public record ToolLayer(Part part, Optional<MaterialForm> form, Optional<ResourceLocation> picture) {
    public enum Part {
        HEAD, HANDLE;

        public Material of(ToolMaterials materials) {
            return this == HEAD ? materials.head() : materials.handle();
        }
    }

    /** Looks like a material item, such as the stick below a pickaxe head. */
    public static ToolLayer ofForm(Part part, String form) {
        return new ToolLayer(part, Optional.of(MaterialCatalog.get().form(form)), Optional.empty());
    }

    /** @param name file below {@code textures/item/tool} */
    public static ToolLayer ofPicture(Part part, String name) {
        return new ToolLayer(part, Optional.empty(), Optional.of(GregTech.id("item/tool/" + name)));
    }
}
