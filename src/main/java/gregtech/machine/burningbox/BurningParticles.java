package gregtech.machine.burningbox;

import gregtech.machine.MachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Smoke and flames in front of a burning box. */
final class BurningParticles {
    private BurningParticles() {}

    /**
     * Called every tick on the client.
     *
     * @param chance one in how many ticks has some
     */
    static void spawn(Level level, BlockPos pos, BlockState state, int chance) {
        RandomSource random = level.random;
        if (!state.getValue(BurningBoxBlock.LIT) || random.nextInt(chance) != 0) return;

        Direction front = state.getValue(MachineBlock.FACING);
        double sideways = random.nextFloat() * 0.6 - 0.3;
        double x = pos.getX() + 0.5 + (front.getAxis() == Direction.Axis.X ? front.getStepX() * 0.55 : sideways);
        double y = pos.getY() + random.nextFloat() * 0.375;
        double z = pos.getZ() + 0.5 + (front.getAxis() == Direction.Axis.Z ? front.getStepZ() * 0.55 : sideways);
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }
}
