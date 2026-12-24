package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Turns a crank as long as somebody is there to do it: players who clicked it, or a villager who stands in it. */
public final class CrankBlockEntity extends RotatingBlockEntity {
    /** The speed that someone without any effects reaches is twice that. */
    private static final int HALF_SPEED = 8;
    private static final float EXHAUSTION_PER_TICK = 0.025F;

    public CrankBlockEntity(BlockPos pos, BlockState state) {
        super(GTRotation.CRANK_ENTITY.get(), pos, state);
    }

    void tick() {
        BlockState state = getBlockState();
        boolean active = state.getValue(CrankBlock.ACTIVE) && turnedByPlayers() || turnedByVillager();
        CrankBlock.setActive(level, worldPosition, state, active);
    }

    private boolean turnedByPlayers() {
        List<Player> players = LastClicks.playersAt(level, worldPosition);
        for (Player player : players) {
            if (turn(player) > 0) player.causeFoodExhaustion(EXHAUSTION_PER_TICK * (levelOf(player, MobEffects.DIG_SLOWDOWN) + 1));
            player.swing(InteractionHand.MAIN_HAND);
        }
        return !players.isEmpty();
    }

    /** Several players can turn it together, but only one villager. */
    private boolean turnedByVillager() {
        for (Villager villager : level.getEntitiesOfClass(Villager.class, new AABB(worldPosition))) {
            if (!BlockPos.containing(villager.getEyePosition()).equals(worldPosition)) continue;
            turn(villager);
            return true;
        }
        return false;
    }

    private long turn(LivingEntity worker) {
        long speed = Math.ceilDiv(HALF_SPEED * (levelOf(worker, MobEffects.DAMAGE_BOOST) + 2), levelOf(worker, MobEffects.WEAKNESS) + 1);
        return neighbours().insert(getBlockState().getValue(CrankBlock.FACING), EnergyType.ROTATION, -speed,
                levelOf(worker, MobEffects.DIG_SPEED) + 1);
    }

    /** 0 without the effect, and 1 for its first level. */
    private static int levelOf(LivingEntity worker, Holder<MobEffect> effect) {
        MobEffectInstance active = worker.getEffect(effect);
        return active == null ? 0 : active.getAmplifier() + 1;
    }
}
