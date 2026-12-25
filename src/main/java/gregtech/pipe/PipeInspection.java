package gregtech.pipe;

import gregtech.cover.Covers;
import gregtech.registry.GTFluids;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/** What a thermometer and a magnifying glass find in a fluid pipe, and in the whole network it belongs to. */
final class PipeInspection {
    private PipeInspection() {}

    /** @return the effort, or 0 if the tool is no instrument */
    static long inspect(ToolProperties tool, UseOnContext context, FluidPipeBlockEntity pipe) {
        if (tool == ToolTypes.THERMOMETER) return ToolTarget.tellTemperature(context, pipe.temperature());
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        Direction side = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos())));
        if (Covers.at(pipe, side) != null) return 0;

        int tanks = pipe.type().size().tanks();
        boolean segmentEmpty = true;
        for (int tank = 0; tank < tanks; tank++) {
            if (pipe.amountIn(tank) <= 0) continue;
            ToolTarget.tell(context, describe(pipe.contentOf(tank), pipe.amountIn(tank)));
            segmentEmpty = false;
        }
        List<FluidStack> fluids = new ArrayList<>();
        List<Long> amounts = new ArrayList<>();
        for (FluidPipeBlockEntity member : network(pipe)) {
            for (int tank = 0; tank < member.type().size().tanks(); tank++) {
                if (member.amountIn(tank) <= 0) continue;
                FluidStack content = member.contentOf(tank);
                int known = indexOf(fluids, content);
                if (known < 0) {
                    fluids.add(content);
                    amounts.add(member.amountIn(tank));
                } else {
                    amounts.set(known, amounts.get(known) + member.amountIn(tank));
                }
            }
        }
        if (fluids.isEmpty()) {
            ToolTarget.tell(context, "pipe.network_empty");
        } else {
            if (segmentEmpty) ToolTarget.tell(context, "pipe.segment_empty");
            ToolTarget.tell(context, "pipe.network_contains");
            for (int i = 0; i < fluids.size(); i++) ToolTarget.tell(context, describe(fluids.get(i), amounts.get(i)));
        }
        // One for each of its tanks, as in the original.
        return tanks;
    }

    /** The pipe and every pipe connected to it, nearest first. */
    static List<FluidPipeBlockEntity> network(FluidPipeBlockEntity start) {
        Level level = start.getLevel();
        List<FluidPipeBlockEntity> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Queue<FluidPipeBlockEntity> next = new ArrayDeque<>();
        next.add(start);
        seen.add(start.getBlockPos());
        while (!next.isEmpty()) {
            FluidPipeBlockEntity pipe = next.poll();
            found.add(pipe);
            for (Direction side : Direction.values()) {
                if (!ConnectorBlock.isConnected(pipe.getBlockState(), side)) continue;
                BlockPos neighbour = pipe.getBlockPos().relative(side);
                if (seen.contains(neighbour) || !level.isLoaded(neighbour)) continue;
                if (level.getBlockEntity(neighbour) instanceof FluidPipeBlockEntity other) {
                    seen.add(neighbour);
                    next.add(other);
                }
            }
        }
        return found;
    }

    private static int indexOf(List<FluidStack> fluids, FluidStack fluid) {
        for (int i = 0; i < fluids.size(); i++) if (FluidStack.isSameFluidSameComponents(fluids.get(i), fluid)) return i;
        return -1;
    }

    private static Component describe(FluidStack fluid, long amount) {
        return Component.translatable("message.gregtech.pipe.contents", String.format("%,d", amount), fluid.getHoverName(),
                Component.translatable(GTFluids.isGas(fluid) ? "tooltip.gregtech.tank.gaseous" : "tooltip.gregtech.tank.liquid"));
    }
}
