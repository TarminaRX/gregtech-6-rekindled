package gregtech.machine.reactor;

import gregtech.registry.GTReactors;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A reactor rod. Used ones carry a {@link RodState}, new ones nothing, so that they stack. */
public final class ReactorRodItem extends BlockItem {
    private final RodType type;

    public ReactorRodItem(ReactorRodBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        type = block.type();
    }

    public RodType type() {
        return type;
    }

    public RodState state(ItemStack stack) {
        RodState state = stack.get(GTReactors.ROD_STATE);
        return state == null ? RodState.of(type) : state;
    }

    public void setState(ItemStack stack, RodState state) {
        if (state.equals(RodState.of(type))) stack.remove(GTReactors.ROD_STATE);
        else stack.set(GTReactors.ROD_STATE, state);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        RodTooltips.add(type, state(stack), Util.getMillis(), lines);
    }
}
