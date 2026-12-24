package gregtech.machine.basic;

import gregtech.GregTech;
import gregtech.material.ResourceNames;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeMapSettings;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.stream.Stream;

/**
 * What all tiers of a machine share, such as every oven.
 *
 * @param path    folder of the identifiers, such as {@code oven}. It ends up in saved worlds
 * @param recipes what it can do; also decides the number of slots and tanks
 */
public record BasicMachineType(String path, RecipeMap recipes) {
    private static final String SCREENS = "gregtech:textures/gui/machines/";

    private RecipeMapSettings settings() {
        return recipes.settings();
    }

    /** The background of its screen. The moving part of the progress bar is at the top right of the same picture. */
    public ResourceLocation screenTexture() {
        return screenTexture(settings().gui());
    }

    /** @param originalPath such as {@code gregtech:textures/gui/machines/Oven.png} */
    static ResourceLocation screenTexture(String originalPath) {
        if (!originalPath.startsWith(SCREENS)) throw new IllegalArgumentException("Not a screen: " + originalPath);
        return GregTech.id("textures/gui/machine/" + ResourceNames.toSnakeCase(originalPath.substring(SCREENS.length())));
    }

    /** The translation key of the title of its screen. */
    public String titleKey() {
        return "container.gregtech." + recipes.name();
    }

    public List<SlotLayout.Position> inputPositions() {
        return SlotLayout.inputs(settings().inputSlots(), settings().fluidInputSlots());
    }

    public List<SlotLayout.Position> outputPositions() {
        return SlotLayout.outputs(settings().outputSlots(), settings().fluidOutputSlots());
    }

    /** First the input tanks, then the output tanks. */
    public List<SlotLayout.Position> tankPositions() {
        return Stream.concat(SlotLayout.inputTanks(settings().fluidInputSlots()).stream(),
                SlotLayout.outputTanks(settings().fluidOutputSlots()).stream()).toList();
    }
}
