package gregtech.logistics;

import gregtech.cover.CoverPicture;
import gregtech.cover.CoverSettings;
import gregtech.cover.CoverSide;
import gregtech.fluid.FluidContainers;
import gregtech.logistics.LogisticsPlan.Use;
import gregtech.logistics.LogisticsStorage.Priority;
import gregtech.registry.GTCovers;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Tells the network what the block in front of it is for: import takes things out of it, export puts things in, and
 * storage does both.
 */
public final class LogisticsBusCover extends LogisticsCover {
    enum Kind {ITEM, FLUID, GENERIC, DUMP}

    /** The two lowest bits of the value are the priority, and the rest is the size of stacks. */
    private static final int PRIORITY_BITS = 2;
    private static final int PRIORITIES = 1 << PRIORITY_BITS;
    private static final int STACK_SIZES = 65;

    private final Kind kind;
    private final Use use;
    private final List<CoverPicture> picture;

    /** @param use what a dump is for does not matter */
    LogisticsBusCover(Kind kind, Use use) {
        this.kind = kind;
        this.use = use;
        picture = List.of(picture(kind == Kind.DUMP ? "generic/dump" : (kind + "/" + use).toLowerCase(Locale.ROOT), false));
    }

    Kind kind() {
        return kind;
    }

    Use use() {
        return use;
    }

    private boolean hasFilter() {
        return kind == Kind.ITEM || kind == Kind.FLUID;
    }

    private boolean hasPriority() {
        return kind != Kind.DUMP;
    }

    private boolean hasStackSize() {
        return kind == Kind.ITEM || kind == Kind.GENERIC && use != Use.STORAGE;
    }

    // Settings

    /** 0 if nobody has changed it, otherwise the number of a {@link Priority}. */
    static int chosenPriority(CoverSide side) {
        return side.value() % PRIORITIES;
    }

    /** Up to 64, or 0 if any size will do. */
    static int stackSize(CoverSide side) {
        return side.value() >> PRIORITY_BITS;
    }

    static @Nullable Item itemFilter(CoverSide side) {
        return side.stack().get(GTCovers.FILTERED_ITEM);
    }

    static @Nullable Fluid fluidFilter(CoverSide side) {
        return side.stack().get(GTCovers.FILTERED_FLUID);
    }

    /** A click with something sets the filter. To change it, it has to be cleared first. */
    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        if (!hasFilter()) return false;
        if (player.level().isClientSide || filterName(side.stack()) != null) return true;
        ItemStack held = player.getMainHandItem();
        if (kind == Kind.ITEM) {
            if (held.isEmpty()) return true;
            CoverSettings.setOnItem(side, GTCovers.FILTERED_ITEM.get(), held.getItem());
        } else {
            FluidStack fluid = FluidContainers.contentsOf(held);
            if (fluid.isEmpty()) return true;
            CoverSettings.setOnItem(side, GTCovers.FILTERED_FLUID.get(), fluid.getFluid());
        }
        CoverSettings.play(side, SoundEvents.UI_BUTTON_CLICK.value());
        player.displayClientMessage(message(useName(), filterName(side.stack())), false);
        return true;
    }

    private String useName() {
        return use.name().toLowerCase(Locale.ROOT);
    }

    /** The name in the registry, as the original tells it. */
    private static @Nullable String filterName(ItemStack stack) {
        Item item = stack.get(GTCovers.FILTERED_ITEM);
        if (item != null) return BuiltInRegistries.ITEM.getKey(item).toString();
        Fluid fluid = stack.get(GTCovers.FILTERED_FLUID);
        return fluid == null ? null : BuiltInRegistries.FLUID.getKey(fluid).toString();
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        int priority = chosenPriority(side);
        int size = stackSize(side);
        if (tool == ToolTypes.SCREWDRIVER && hasPriority()) {
            set(side, (priority + 1) % PRIORITIES, size);
            tellPriority(side, context);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.WIRE_CUTTER && hasStackSize()) {
            set(side, priority, (size + 1) % STACK_SIZES);
            tellStackSize(side, context);
            return SMALL_EFFORT;
        }
        if (tool == ToolTypes.SOFT_HAMMER && hasFilter()) {
            if (kind == Kind.ITEM) CoverSettings.setOnItem(side, GTCovers.FILTERED_ITEM.get(), null);
            else CoverSettings.setOnItem(side, GTCovers.FILTERED_FLUID.get(), null);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return super.useTool(side, tool, context);
        if (hasFilter()) {
            String wanted = filterName(side.stack());
            ToolTarget.tell(context, wanted == null ? message("no_filter", priority) : message(useName() + "_with_priority", wanted, priority));
        } else if (hasPriority()) {
            tellPriority(side, context);
        }
        if (hasStackSize()) tellStackSize(side, context);
        return ToolTarget.LOOKING;
    }

    private static void set(CoverSide side, int priority, int size) {
        CoverSettings.setValue(side, priority | size << PRIORITY_BITS);
    }

    private static void tellPriority(CoverSide side, UseOnContext context) {
        ToolTarget.tell(context, message("priority." + chosenPriority(side)));
    }

    private static void tellStackSize(CoverSide side, UseOnContext context) {
        int size = stackSize(side);
        ToolTarget.tell(context, size == 0 ? message("any_stack_size") : message("stack_size", size));
    }

    // Look

    @Override
    public List<CoverPicture> surface(int design) {
        return picture;
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        Item item = stack.get(GTCovers.FILTERED_ITEM);
        Fluid fluid = stack.get(GTCovers.FILTERED_FLUID);
        if (item != null) lines.accept(item.getDescription());
        if (fluid != null) lines.accept(fluid.getFluidType().getDescription());
        if (hasFilter()) lines.accept(line("ignores_data"));
        super.describe(stack, lines);
        lines.accept(line("cover_controller"));
        if (hasPriority()) lines.accept(line("screwdriver"));
        if (hasStackSize()) lines.accept(line("wire_cutter"));
        if (hasFilter()) lines.accept(line("soft_hammer"));
    }
}
