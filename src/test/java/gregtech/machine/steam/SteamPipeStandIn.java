package gregtech.machine.steam;

import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;

/**
 * TEST ONLY, AND TEMPORARY: takes the place of GregTech's fluid pipes until those exist. Replace every use of
 * {@link #place} with a real pipe and delete this class.
 *
 * <p>It is a vanilla block that passes on steam from below to the first neighbour that takes it. It stores nothing.
 */
public final class SteamPipeStandIn {
    private static final Block BLOCK = Blocks.CHISELED_COPPER;
    private static boolean isRegistered;

    private SteamPipeStandIn() {}

    public static void place(Level level, BlockPos pos) {
        register();
        level.setBlockAndUpdate(pos, BLOCK.defaultBlockState());
    }

    /** Blocks can normally only get capabilities from a mod, and the tests are none. */
    private static synchronized void register() {
        if (isRegistered) return;
        try {
            Constructor<RegisterCapabilitiesEvent> constructor = RegisterCapabilitiesEvent.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            constructor.newInstance().registerBlock(Capabilities.FluidHandler.BLOCK,
                    (level, pos, state, blockEntity, side) -> side == Direction.DOWN ? new Passage(level, pos) : null, BLOCK);
            isRegistered = true;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot make a block carry steam", e);
        }
    }

    private static final class Passage extends InputOnlyTanks {
        private final Level level;
        private final BlockPos pos;

        Passage(Level level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) return 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                @Nullable IFluidHandler neighbour =
                        level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(side), side.getOpposite());
                int filled = neighbour == null ? 0 : neighbour.fill(resource, action);
                if (filled > 0) return filled;
            }
            return 0;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(GTFluids.get("steam"));
        }
    }
}
