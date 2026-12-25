package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Gives a redstone signal that says something about the machine it hangs on. A screwdriver turns the signal around, and a
 * wire cutter makes it strong enough to go through solid blocks.
 *
 * <p>The lower four bits of its value are what it measured last.
 */
public final class SensorCover extends FittingCover {
    private static final int HIGHEST = 15;
    private static final int STRONG = 16;
    private static final int INVERTED = 32;

    private final List<CoverPicture> picture;
    private final String name;
    /** From 0 to 15, or null where there is nothing to measure. */
    private final Function<CoverSide, @Nullable Integer> reading;

    private SensorCover(String folder, String name, Function<CoverSide, @Nullable Integer> reading) {
        this.picture = List.of(CoverPicture.of(folder + "/circuit"));
        this.name = name;
        this.reading = reading;
    }

    public static SensorCover energy() {
        return new SensorCover("energyredstone", "scale", side -> stepsOf(Machines.energyOf(side.host(), side.side())));
    }

    public static SensorCover progress() {
        return new SensorCover("progressredstone", "scale", side -> stepsOf(Machines.progressOf(side.host())));
    }

    private static @Nullable Integer stepsOf(@Nullable Gauge gauge) {
        return gauge == null ? null : gauge.steps(HIGHEST);
    }

    /** @param question the number of the question among those of {@link MachineStatus#answers} */
    public static SensorCover detector(String folder, int question, Predicate<MachineStatus> condition) {
        return new SensorCover(folder, "detector", side -> {
            BlockEntity host = side.host();
            MachineStatus status = Machines.statusOf(host);
            return status == null || status.answers() < question ? null : condition.test(status) ? HIGHEST : 0;
        });
    }

    @Override
    protected boolean fits(CoverSide side) {
        return CoverHosts.canWork(side) && reading.apply(side) != null;
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void afterBlock(CoverSide side, long time) {
        Integer measured = reading.apply(side);
        if (measured == null || (side.value() & HIGHEST) == measured) return;
        side.setValue(side.value() & ~HIGHEST | measured);
        side.updateNeighbours();
    }

    @Override
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        if (isStrong && (side.value() & STRONG) == 0) return 0;
        int measured = side.value() & HIGHEST;
        return (side.value() & INVERTED) == 0 ? measured : HIGHEST - measured;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.WIRE_CUTTER) {
            toggle(side, STRONG);
            tellStrength(side, context);
            return SMALL_EFFORT;
        }
        if (tool == ToolTypes.SCREWDRIVER) {
            toggle(side, INVERTED);
            tellDirection(side, context);
            return SMALL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return LEAVE_TO_BLOCK;
        tellStrength(side, context);
        tellDirection(side, context);
        return ToolTarget.LOOKING;
    }

    private static void toggle(CoverSide side, int setting) {
        side.setValue(side.value() ^ setting);
        side.updateNeighbours();
    }

    private static void tellStrength(CoverSide side, UseOnContext context) {
        ToolTarget.tell(context, (side.value() & STRONG) == 0 ? "cover.emitter.weak" : "cover.emitter.strong");
    }

    private void tellDirection(CoverSide side, UseOnContext context) {
        ToolTarget.tell(context, "cover." + name + ((side.value() & INVERTED) == 0 ? ".normal" : ".inverted"));
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return picture;
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("screwdriver"));
        lines.accept(line("wire_cutter"));
        lines.accept(line("magnifying_glass"));
    }
}
