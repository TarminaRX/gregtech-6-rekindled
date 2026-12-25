package gregtech.logistics;

import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.logistics.LogisticsNodes.Neighbour;
import gregtech.logistics.LogisticsPlan.Matter;
import gregtech.logistics.LogisticsPlan.Use;
import gregtech.logistics.LogisticsStorage.Priority;
import gregtech.machine.multiblock.process.LogisticsCoreProcess;
import gregtech.machine.multiblock.process.LogisticsCoreProcess.Processors;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * One second of work of a logistics core: it looks at everything that is connected, and then moves things.
 *
 * <p>Nothing is remembered from one second to the next. The order of the search is always the same, starting at the core.
 */
public final class LogisticsNetwork implements LogisticsPlan.Mover<LogisticsNetwork.Place> {
    /** How far the outside of the core is from its centre. */
    private static final int CORE_RADIUS = 2;

    /** Somewhere that things come from or go to. Its slots and tanks are only looked up if somebody needs them. */
    final class Place {
        private final BlockPos pos;
        /** Null for storage that is part of the network, where the side does not matter. */
        private final @Nullable Direction side;
        private final @Nullable Item item;
        private final @Nullable Fluid fluid;
        private final int stackSize;
        private @Nullable IItemHandler items;
        private @Nullable IFluidHandler fluids;
        private boolean knowsItems;
        private boolean knowsFluids;

        Place(BlockPos pos, @Nullable Direction side, @Nullable Item item, @Nullable Fluid fluid, int stackSize) {
            this.pos = pos;
            this.side = side;
            this.item = item;
            this.fluid = fluid;
            this.stackSize = stackSize;
        }

        @Nullable IItemHandler items() {
            if (!knowsItems) items = find(Capabilities.ItemHandler.BLOCK);
            knowsItems = true;
            return items;
        }

        @Nullable IFluidHandler fluids() {
            if (!knowsFluids) fluids = find(Capabilities.FluidHandler.BLOCK);
            knowsFluids = true;
            return fluids;
        }

        private <T> @Nullable T find(BlockCapability<T, @Nullable Direction> capability) {
            if (!level.isLoaded(pos)) return null;
            T found = level.getCapability(capability, pos, side);
            if (found != null || side != null) return found;
            for (Direction any : Direction.values()) {
                found = level.getCapability(capability, pos, any);
                if (found != null) return found;
            }
            return null;
        }
    }

    private final ServerLevel level;
    private final LogisticsCoreBlockEntity core;
    private final BlockPos center;
    private final Processors processors;
    private final LogisticsCoreProcess process;

    private final LogisticsPlan<Place> plan = new LogisticsPlan<>();
    /** Everything that some part of the network asks for. The rest can be dumped. */
    private final List<Predicate<ItemStack>> wanted = new ArrayList<>();
    private int usedControl;
    private int usedConversion;

    private LogisticsNetwork(ServerLevel level, LogisticsCoreBlockEntity core, BlockPos center) {
        this.level = level;
        this.core = core;
        this.center = center;
        this.processors = core.processors();
        this.process = core.process();
    }

    /** @return how many processors were busy */
    public static Processors work(ServerLevel level, LogisticsCoreBlockEntity core, BlockPos center) {
        LogisticsNetwork network = new LogisticsNetwork(level, core, center);
        network.explore();
        int moves = network.plan.work(network.processors.logic(), network);
        return new Processors(moves, network.usedControl, 0, network.usedConversion);
    }

    // Looking around

    private void explore() {
        Set<BlockEntity> known = Collections.newSetFromMap(new IdentityHashMap<>());
        List<BlockEntity> nodes = new ArrayList<>();
        for (int x = -CORE_RADIUS; x <= CORE_RADIUS; x++) {
            for (int y = -CORE_RADIUS; y <= CORE_RADIUS; y++) {
                for (int z = -CORE_RADIUS; z <= CORE_RADIUS; z++) {
                    BlockEntity block = level.getBlockEntity(center.offset(x, y, z));
                    if (LogisticsNodes.isNode(block) && known.add(block)) nodes.add(block);
                }
            }
        }
        // The list grows meanwhile.
        for (int i = 0; i < nodes.size(); i++) {
            BlockEntity node = nodes.get(i);
            if (node instanceof LogisticsStorage storage) addStorage(node.getBlockPos(), storage);
            addCovers(node);
            for (Direction side : Direction.values()) {
                if (!LogisticsNodes.connects(node, side)) continue;
                int distance = distance(node.getBlockPos().relative(side));
                if (distance > processors.range()) continue;
                usedControl = Math.max(usedControl, distance - CORE_RADIUS);
                Neighbour next = LogisticsNodes.next(level, node.getBlockPos(), side);
                if (LogisticsNodes.isNode(next.block()) && LogisticsNodes.connects(next.block(), next.side()) && known.add(next.block())) nodes.add(next.block());
            }
        }
    }

    private int distance(BlockPos pos) {
        BlockPos offset = pos.subtract(center);
        return Math.max(Math.abs(offset.getX()), Math.max(Math.abs(offset.getY()), Math.abs(offset.getZ())));
    }

    private void addStorage(BlockPos pos, LogisticsStorage storage) {
        ItemStack stack = storage.itemFilter();
        Item item = stack.isEmpty() ? null : stack.getItem();
        if (item != null) wanted.add(other -> other.is(item));
        if (storage instanceof SemiFiltered filtered) want(filtered.logisticsFilter(null));
        Fluid fluid = storage.fluidFilter() == Fluids.EMPTY ? null : storage.fluidFilter();
        Place place = new Place(pos, null, item, fluid, LogisticsItemMover.ANY_SIZE);
        plan.add(Matter.FLUID, Use.STORAGE, storage.fluidPriority(), place);
        plan.add(Matter.ITEM, Use.STORAGE, storage.itemPriority(), place);
    }

    private void want(@Nullable Predicate<ItemStack> filter) {
        if (filter != null) wanted.add(filter);
    }

    private void addCovers(BlockEntity node) {
        Covers covers = Covers.of(node);
        if (covers == null || covers.isStopped()) return;
        for (Direction direction : Direction.values()) {
            CoverSide side = covers.at(direction);
            if (side == null) continue;
            if (side.cover() instanceof LogisticsDisplayCover display) display.show(side, core);
            if (!(side.cover() instanceof LogisticsBusCover bus)) continue;
            Neighbour next = LogisticsNodes.next(level, node.getBlockPos(), direction);
            // Those are in the network anyway, and would only get their own things again.
            if (!LogisticsNodes.connects(next.block())) addBus(side, bus, next);
        }
    }

    private void addBus(CoverSide side, LogisticsBusCover bus, Neighbour next) {
        int stackSize = LogisticsBusCover.stackSize(side);
        int chosen = LogisticsBusCover.chosenPriority(side);
        switch (bus.kind()) {
            case FLUID -> {
                Fluid fluid = LogisticsBusCover.fluidFilter(side);
                if (fluid == null) return;
                plan.add(Matter.FLUID, bus.use(), priority(chosen, Priority.FILTERED), new Place(next.pos(), next.side(), null, fluid, LogisticsItemMover.ANY_SIZE));
            }
            case ITEM -> {
                Item item = LogisticsBusCover.itemFilter(side);
                if (item == null) return;
                wanted.add(other -> other.is(item));
                plan.add(Matter.ITEM, bus.use(), priority(chosen, Priority.FILTERED), new Place(next.pos(), next.side(), item, null, stackSize));
            }
            case DUMP -> plan.addDump(new Place(next.pos(), next.side(), null, null, stackSize));
            case GENERIC -> {
                Place place = new Place(next.pos(), next.side(), null, null, stackSize);
                Priority usual = Priority.GENERIC;
                if (next.block() instanceof SemiFiltered filtered) {
                    Predicate<ItemStack> filter = filtered.logisticsFilter(next.side());
                    want(filter);
                    if (filter != null) usual = Priority.SEMI_FILTERED;
                } else {
                    plan.add(Matter.FLUID, bus.use(), priority(chosen, usual), place);
                }
                plan.add(Matter.ITEM, bus.use(), priority(chosen, usual), place);
            }
        }
    }

    /** @param chosen 0 if nobody has changed it, otherwise the number of the priority */
    private static Priority priority(int chosen, Priority usual) {
        return chosen == 0 ? usual : Priority.values()[chosen];
    }

    // Moving

    @Override
    public boolean move(Matter matter, Place from, Place to) {
        return matter == Matter.FLUID ? moveFluid(from, to) : moveItems(from, to);
    }

    private boolean moveFluid(Place from, Place to) {
        if (from.fluid != null && to.fluid != null && from.fluid != to.fluid) return false;
        IFluidHandler source = from.fluids();
        IFluidHandler target = source == null ? null : to.fluids();
        if (target == null) return false;
        Fluid wantedFluid = from.fluid != null ? from.fluid : to.fluid;
        int most = (int) Math.min(Integer.MAX_VALUE, processors.litresPerMove());
        FluidStack moved = wantedFluid == null ? FluidUtil.tryFluidTransfer(target, source, most, true)
                : FluidUtil.tryFluidTransfer(target, source, new FluidStack(wantedFluid, most), true);
        if (moved.isEmpty()) return false;
        usedConversion = Math.max(usedConversion, LogisticsCoreProcess.conversionsUsed(moved.getAmount()));
        process.payForFluid(moved.getAmount());
        return true;
    }

    private boolean moveItems(Place from, Place to) {
        if (from.item != null && to.item != null && from.item != to.item) return false;
        Item wantedItem = from.item != null ? from.item : to.item;
        // Whoever asks for a certain size gets one stack at a time.
        int stacks = from.stackSize == LogisticsItemMover.ANY_SIZE && to.stackSize == LogisticsItemMover.ANY_SIZE ? processors.conversion() : 1;
        return moveStacks(from, to, wantedItem == null ? null : stack -> stack.is(wantedItem), stacks, from.stackSize, to.stackSize);
    }

    @Override
    public boolean dump(Place from, Place to) {
        return moveStacks(from, to, stack -> wanted.stream().noneMatch(filter -> filter.test(stack)), processors.conversion(),
                LogisticsItemMover.ANY_SIZE, LogisticsItemMover.ANY_SIZE);
    }

    private boolean moveStacks(Place from, Place to, @Nullable Predicate<ItemStack> filter, int most, int takeSize, int fillSize) {
        IItemHandler source = from.items();
        IItemHandler target = source == null ? null : to.items();
        if (target == null) return false;
        int stacks = 0;
        while (stacks < most) {
            int moved = LogisticsItemMover.move(source, target, filter, takeSize, fillSize, lost -> Block.popResource(level, to.pos, lost));
            if (moved <= 0) break;
            process.payForItems(moved);
            stacks++;
        }
        usedConversion = Math.max(usedConversion, stacks);
        return stacks > 0;
    }
}
