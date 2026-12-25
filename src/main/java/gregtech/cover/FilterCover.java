package gregtech.cover;

import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Lets only one thing pass, or inverted, everything but that. What it is stays on the item, so a filter can be taken along.
 *
 * @param <T> what is filtered
 */
abstract class FilterCover<T> extends ToggledCover {
    private final Supplier<DataComponentType<T>> setting;

    FilterCover(String folder, Supplier<DataComponentType<T>> setting) {
        super(folder, "filter");
        this.setting = setting;
    }

    /** What a held item stands for, or null if nothing. */
    abstract @Nullable T in(ItemStack held);

    abstract Component nameOf(T thing);

    /** An empty one lets nothing pass, or inverted, everything. Neither does one that is stopped. */
    boolean blocks(CoverSide side, T thing) {
        if (side.isStopped()) return true;
        T wanted = side.stack().get(setting);
        return isInverted(side) == thing.equals(wanted);
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        T held = player.level().isClientSide || side.stack().has(setting) ? null : in(player.getMainHandItem());
        if (held != null) {
            side.stack().set(setting, held);
            side.covers().save();
            side.covers().sync();
            side.play(SoundEvents.UI_BUTTON_CLICK.value());
            player.displayClientMessage(describeFilter(held), false);
        }
        return true;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SOFT_HAMMER) {
            side.stack().remove(setting);
            side.covers().save();
            side.covers().sync();
            return Hammerable.NORMAL_EFFORT;
        }
        long effort = super.useTool(side, tool, context);
        if (tool == ToolTypes.MAGNIFYING_GLASS) {
            T wanted = side.stack().get(setting);
            ToolTarget.tell(context, wanted == null ? Component.translatable("message.gregtech.cover.filter.empty") : describeFilter(wanted));
        }
        return effort;
    }

    private Component describeFilter(T wanted) {
        return Component.translatable("message.gregtech.cover.filter.wants", nameOf(wanted));
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        T wanted = stack.get(setting);
        if (wanted != null) lines.accept(nameOf(wanted));
        lines.accept(line("ignores_data"));
        super.describe(stack, lines);
        lines.accept(line("cover_controller"));
        lines.accept(line("screwdriver"));
        lines.accept(line("soft_hammer"));
    }
}
