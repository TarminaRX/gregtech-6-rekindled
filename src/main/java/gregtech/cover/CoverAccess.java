package gregtech.cover;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.GTCapabilities;
import gregtech.machine.AutomationAccess;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * Lets covers have a say in what goes through their side.
 *
 * <p>Whoever asks a block for its tanks, slots or energy gets here first. If there is a cover that guards the side, it is
 * put in front of what the block offers. Blocks do not have to know about it.
 */
@EventBusSubscriber(modid = "gregtech")
public final class CoverAccess {
    private CoverAccess() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void register(RegisterCapabilitiesEvent event) {
        Block[] hosts = BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof EntityBlock && CoverHosts.isHost(block)).toArray(Block[]::new);
        register(event, Capabilities.FluidHandler.BLOCK, GuardedTank::new, hosts);
        register(event, Capabilities.ItemHandler.BLOCK, CoverAccess::guard, hosts);
        register(event, GTCapabilities.ENERGY_RECEIVER, CoverAccess::guard, hosts);
    }

    private static <T> void register(RegisterCapabilitiesEvent event, BlockCapability<T, @Nullable Direction> capability,
                                     BiFunction<T, CoverSide, T> guard, Block... hosts) {
        event.registerBlock(capability, (level, pos, state, block, side) -> {
            CoverSide cover = guardAt(block, side);
            if (cover == null || cover.stepsAside) return null;
            cover.stepsAside = true;
            try {
                T offered = level.getCapability(capability, pos, state, block, side);
                return offered == null ? null : guard.apply(offered, cover);
            } finally {
                cover.stepsAside = false;
            }
        }, hosts);
    }

    private static @Nullable CoverSide guardAt(@Nullable BlockEntity block, @Nullable Direction side) {
        CoverSide cover = Covers.at(block, side);
        return cover != null && cover.cover().guards() ? cover : null;
    }

    /** For machines that empty and fill their slots by themselves, which the covers on that side can prevent as well. */
    public static @Nullable IItemHandler items(BlockEntity block, @Nullable Direction side, @Nullable IItemHandler slots) {
        CoverSide cover = slots == null ? null : guardAt(block, side);
        return cover == null ? slots : guard(slots, cover);
    }

    private static IItemHandler guard(IItemHandler slots, CoverSide side) {
        return new AutomationAccess(slots, (slot, stack) -> !side.cover().blocksItemIn(side, stack),
                slot -> !side.cover().blocksItemOut(side, slots.getStackInSlot(slot)));
    }

    private static EnergyReceiver guard(EnergyReceiver receiver, CoverSide side) {
        return (type, packetSize, packets, simulate) ->
                side.cover().blocksEnergy(side) ? 0 : receiver.insert(type, packetSize, packets, simulate);
    }

    /** Whether a cover may keep something back on a side. Asking first saves pipes from making a stack for every question. */
    public static boolean isGuarded(BlockEntity block, @Nullable Direction side) {
        return guardAt(block, side) != null;
    }

    /** Whether a cover keeps a fluid out, for blocks that fetch it by themselves. */
    public static boolean blocksFluidIn(BlockEntity block, Direction side, FluidStack fluid) {
        CoverSide cover = guardAt(block, side);
        return cover != null && cover.cover().blocksFluidIn(cover, fluid);
    }

    /** Whether a cover keeps a fluid from leaving the block, for blocks that push it out by themselves. */
    public static boolean blocksFluidOut(BlockEntity block, Direction side, FluidStack fluid) {
        CoverSide cover = guardAt(block, side);
        return cover != null && cover.cover().blocksFluidOut(cover, fluid);
    }

    /** Whether a pipe or wire may open a side. */
    public static boolean allowsConnecting(@Nullable BlockEntity block, Direction side) {
        CoverSide cover = Covers.at(block, side);
        return cover == null || cover.cover().allowsConnecting(cover);
    }

    /** The redstone signal that leaves a side of a block, after its cover had a look at it. */
    public static int signal(@Nullable BlockEntity block, Direction side, int withoutCover, boolean isStrong) {
        CoverSide cover = Covers.at(block, side);
        return cover == null ? withoutCover : cover.cover().signal(cover, withoutCover, isStrong);
    }

    /** The tanks of a block behind a cover. All of them can still be seen. */
    public record GuardedTank(IFluidHandler tank, CoverSide side) implements IFluidHandler {
        public boolean blocksIn(FluidStack fluid) {
            return side.cover().blocksFluidIn(side, fluid);
        }

        @Override
        public int getTanks() {
            return tank.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int number) {
            return tank.getFluidInTank(number);
        }

        @Override
        public int getTankCapacity(int number) {
            return tank.getTankCapacity(number);
        }

        @Override
        public boolean isFluidValid(int number, FluidStack fluid) {
            return !blocksIn(fluid) && tank.isFluidValid(number, fluid);
        }

        @Override
        public int fill(FluidStack fluid, FluidAction action) {
            return blocksIn(fluid) ? 0 : tank.fill(fluid, action);
        }

        @Override
        public FluidStack drain(FluidStack fluid, FluidAction action) {
            return side.cover().blocksFluidOut(side, fluid) ? FluidStack.EMPTY : tank.drain(fluid, action);
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            FluidStack offered = tank.drain(amount, FluidAction.SIMULATE);
            return offered.isEmpty() || side.cover().blocksFluidOut(side, offered) ? FluidStack.EMPTY : tank.drain(offered, action);
        }
    }
}
