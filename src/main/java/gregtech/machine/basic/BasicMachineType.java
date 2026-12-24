package gregtech.machine.basic;

import gregtech.recipe.RecipeMap;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * What all tiers of a machine share, such as every oven.
 *
 * @param recipes         what it can do; also decides the number of slots
 * @param texture         folder of its textures below {@code textures/block/machine}
 * @param screenTexture   background of its screen; the moving part of the progress arrow is at the top right
 * @param titleKey        translation key of the title of its screen
 * @param inputPositions  where the input slots are on the screen
 * @param outputPositions where the output slots are on the screen
 */
public record BasicMachineType(
        RecipeMap recipes, String texture, ResourceLocation screenTexture, String titleKey,
        List<SlotPosition> inputPositions, List<SlotPosition> outputPositions) {

    public record SlotPosition(int x, int y) {}

    public BasicMachineType {
        inputPositions = List.copyOf(inputPositions);
        outputPositions = List.copyOf(outputPositions);
        if (inputPositions.size() != recipes.inputSlots() || outputPositions.size() != recipes.outputSlots()) {
            throw new IllegalArgumentException("Every slot of " + recipes.name() + " needs a position");
        }
    }
}
