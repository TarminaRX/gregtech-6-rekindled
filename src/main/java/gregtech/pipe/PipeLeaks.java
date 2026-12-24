package gregtech.pipe;

import gregtech.machine.ChemicalDamage;
import gregtech.machine.HeatDamage;
import gregtech.pipe.flow.PipeTank;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.function.Consumer;

/** What happens every tick to a pipe that is not made for its contents, and to everyone near it. */
final class PipeLeaks {
    private static final int POISON_TICKS = 1200;
    private static final float CHEMICAL_DAMAGE = 2;
    /** Escaping gas burns twice as badly as touching a pipe. */
    private static final float BURN_FACTOR = 2;
    private static final float WORST_BURN = 10;

    /**
     * Something that a pipe can fail to hold back.
     *
     * @param loss  how much escapes per tick
     * @param range how far away it still hurts, in blocks
     */
    private record Leak(int loss, int range, Consumer<LivingEntity> effect) {}

    private PipeLeaks() {}

    /** Lets everything escape that the pipe cannot hold back, and returns how much that was. */
    static long leak(ServerLevel level, BlockPos pos, FluidPipeType type, PipeTank<FluidKind> tank, FluidKind kind, long temperature) {
        long lost = 0;
        if (kind.isMagic() && !type.magicProof()) {
            lost += leak(level, pos, tank, new Leak(kind.isGas() ? 16 : 4, 3,
                    creature -> creature.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 1))));
        }
        if (kind.isGas() && !type.gasProof()) {
            lost += leak(level, pos, tank, new Leak(8, 2, creature -> HeatDamage.touch(creature, temperature, BURN_FACTOR, WORST_BURN)));
        }
        if (kind.isPlasma() && !type.plasmaProof()) {
            lost += leak(level, pos, tank, new Leak(64, 2, creature -> HeatDamage.touch(creature, temperature, BURN_FACTOR, WORST_BURN)));
        }
        if (kind.isAcid() && !type.acidProof()) {
            lost += leak(level, pos, tank, new Leak(16, 1, creature -> ChemicalDamage.apply(creature, CHEMICAL_DAMAGE)));
        }
        return lost;
    }

    /** Magic and acid eat their way through. Each of them has its own chance to destroy the pipe. */
    static int chancesToBreak(FluidPipeType type, FluidKind kind) {
        return (kind.isMagic() && !type.magicProof() ? 1 : 0) + (kind.isAcid() && !type.acidProof() ? 1 : 0);
    }

    private static long leak(ServerLevel level, BlockPos pos, PipeTank<FluidKind> tank, Leak leak) {
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
        level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(leak.range)).forEach(leak.effect);
        return tank.remove(leak.loss);
    }
}
