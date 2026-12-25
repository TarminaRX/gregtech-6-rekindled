package gregtech.tool.use;

import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * The name under which the original asks blocks about a tool, which is not always the kind of tool: scissors count as a
 * knife, and a double axe as an axe.
 */
public enum OldTool {
    WRENCH, MONKEY_WRENCH, SOFT_HAMMER, SCREWDRIVER, CROWBAR,
    /** Peels in half the effort of the other blades. */
    AXE, SAW, KNIFE;

    public static Optional<OldTool> of(ToolProperties tool) {
        if (tool == ToolTypes.WRENCH) return Optional.of(WRENCH);
        if (tool == ToolTypes.MONKEY_WRENCH) return Optional.of(MONKEY_WRENCH);
        if (tool == ToolTypes.SOFT_HAMMER) return Optional.of(SOFT_HAMMER);
        if (tool == ToolTypes.SCREWDRIVER) return Optional.of(SCREWDRIVER);
        if (tool == ToolTypes.CROWBAR) return Optional.of(CROWBAR);
        if (tool == ToolTypes.AXE || tool == ToolTypes.DOUBLE_AXE) return Optional.of(AXE);
        if (tool == ToolTypes.SAW) return Optional.of(SAW);
        if (tool == ToolTypes.KNIFE || tool == ToolTypes.SCISSORS) return Optional.of(KNIFE);
        return Optional.empty();
    }

    public static Optional<OldTool> of(ItemStack held) {
        return held.getItem() instanceof MaterialToolItem item && item.isUsable(held) ? of(item.usedAs()) : Optional.empty();
    }

    /** Blades wear by what a use in the crafting grid costs, everything else by what a use on a block costs. */
    public long wearAtNormalEffort(ToolProperties.Wear wear) {
        return this == AXE || this == SAW || this == KNIFE ? wear.perCraft() : wear.perUse();
    }
}
