package gregtech.tool;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** For everything that is no block, but reacts to tools as well. */
public final class ToolUse {
    private ToolUse() {}

    /** Wears a tool after it did something. Tools of other mods stay as they are. */
    public static void wear(ItemStack tool, long effort, LivingEntity user) {
        if (!(tool.getItem() instanceof MaterialToolItem item)) return;
        ToolWear.addAndBreak(tool, MaterialUnits.convert(effort, Hammerable.NORMAL_EFFORT, item.properties().wear().perUse(), Rounding.UP), user);
    }
}
