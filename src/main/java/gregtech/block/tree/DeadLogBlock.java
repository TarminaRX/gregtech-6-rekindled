package gregtech.block.tree;

import gregtech.registry.GTWoods;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** A log that is too far gone to make a beam. Blades take off its bark, and nothing else is left. */
public final class DeadLogBlock extends TreeBeamBlock implements ToolTarget {
    private static final long PEELING = 1000;

    private final DeadWood wood;

    public DeadLogBlock(DeadWood wood, boolean isFireproof) {
        super(isFireproof);
        this.wood = wood;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!Peeling.isBlade(tool)) return 0;
        Peeling.give(context, bark());
        context.getLevel().removeBlock(context.getClickedPos(), false);
        return PEELING;
    }

    private ItemStack bark() {
        return switch (wood) {
            case DEAD -> GTWoods.DRY_BARK.toStack();
            case ROTTEN -> Peeling.dust("WoodRotten");
            case MOSSY -> Peeling.dust("WoodMossy");
            case FROZEN -> Peeling.dust("Ice");
        };
    }
}
