package gregtech.machine;

import com.google.gson.annotations.SerializedName;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;

import java.util.Locale;

/**
 * One block of the original mod's machine registry, read from {@code reference/machines.json}.
 *
 * @param id             number the original used as item damage
 * @param displayName    English name, such as {@code Oven (Steel)}
 * @param originalClass  the class that ran it in the original
 * @param creativeTab    id of the machine on the icon of its creative tab
 * @param originalBlock  the block it was a part of, whose name lists its sound and the tool that picks it up
 * @param harvestLevel   mining level of the tool that is needed to pick it up
 * @param parameterText  its settings as NBT text; use {@link #parameters} to read it
 */
public record MachineDefinition(
        int id, String displayName, @SerializedName("class") String originalClass,
        @SerializedName("block") String originalBlock, @SerializedName("blockMeta") int harvestLevel, int stackSize, int creativeTab,
        @SerializedName("parameters") String parameterText) {
    /** Names look like {@code gregtech:gt.block.multitileentity.machine.stone.wrench.0.0.15.false.false}. */
    private static final int HARVEST_TOOL_IN_BLOCK_NAME = 5;

    public CompoundTag parameters() {
        try {
            return TagParser.parseTag(parameterText);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Cannot read the parameters of machine " + id, e);
        }
    }

    /** The kind of tool that picks it up, such as {@code wrench} or {@code axe}. */
    public String harvestTool() {
        return originalBlock.split("\\.")[HARVEST_TOOL_IN_BLOCK_NAME];
    }

    /**
     * The material as an identifier, taken from the last word group in the brackets of the name.
     *
     * <p>The material parameter does not work for this: it can be a group such as "any iron or steel".
     */
    public String materialPath() {
        String inBrackets = displayName.substring(displayName.indexOf('(') + 1, displayName.lastIndexOf(')'));
        String material = inBrackets.substring(inBrackets.lastIndexOf(',') + 1).strip();
        return material.toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}
