package gregtech.machine.burningbox;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.FireSpreader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Connects the fire in a burning box to the world. */
record BoxFire(Level level, BlockPos pos, BurningBoxBlock box, Direction facing) implements FireSurroundings {
    private static final int CATCH_FIRE_CHANCE = 200;

    private BlockPos front() {
        return pos.relative(facing);
    }

    @Override
    public void emitHeat() {
        EnergyReceiver above = level.getCapability(GTCapabilities.ENERGY_RECEIVER, pos.above(), Direction.DOWN);
        if (above != null) above.insert(EnergyType.HEAT, 1, box.rate(), false);
    }

    @Override
    public void spreadFire() {
        Flames.leakFrom(level, pos, box.efficiency());
    }

    @Override
    public void scorchFront() {
        FireSpreader.lightAround(level, front());
    }

    @Override
    public boolean hasAir() {
        BlockState state = level.getBlockState(front());
        return state.getCollisionShape(level, front()).isEmpty() && state.getFluidState().isEmpty();
    }

    @Override
    public boolean catchesFire() {
        return level.random.nextInt(CATCH_FIRE_CHANCE) == 0 && level.getBlockState(front()).getBlock() instanceof BaseFireBlock;
    }
}
