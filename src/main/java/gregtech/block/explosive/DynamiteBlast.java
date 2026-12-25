package gregtech.block.explosive;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * Takes three by three by three blocks apart and drops every single one, as if somebody had mined them with a lucky pick.
 * Those that withstand too much stay, and so do spawners and bedrock.
 */
final class DynamiteBlast {
    private record Blast(ServerLevel level, BlockPos center, int power, int fortune) {}

    /** One stick sets off the next. In a row, because thousands of them inside each other would be too much for the game. */
    private static final Queue<Blast> WAITING = new ArrayDeque<>();
    private static boolean isExploding;
    private static final int REACH = 2;

    private DynamiteBlast() {}

    static void explode(ServerLevel level, BlockPos center, int power, int fortune) {
        WAITING.add(new Blast(level, center, power, fortune));
        if (isExploding) return;
        isExploding = true;
        try {
            for (Blast next = WAITING.poll(); next != null; next = WAITING.poll()) explode(next);
        } finally {
            WAITING.clear();
            isExploding = false;
        }
    }

    private static void explode(Blast blast) {
        ServerLevel level = blast.level;
        Vec3 center = Vec3.atCenterOf(blast.center);
        Explosion explosion = new Explosion(level, null, center.x, center.y, center.z, 1, false, Explosion.BlockInteraction.DESTROY);
        List<BlockPos> blocks = explosion.getToBlow();
        for (BlockPos pos : BlockPos.betweenClosed(blast.center.offset(-1, -1, -1), blast.center.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.SPAWNER) || state.is(Blocks.BEDROCK)) continue;
            if (state.getExplosionResistance(level, pos, explosion) <= blast.power) blocks.add(pos.immutable());
        }
        List<Entity> targets = new ArrayList<>(level.getEntities((Entity) null, new AABB(center, center).inflate(REACH)));
        EventHooks.onExplosionDetonate(level, explosion, targets, 1);
        for (Entity target : targets) {
            if (!(target instanceof ItemEntity)) target.hurt(level.damageSources().explosion(explosion), 2 * blast.power);
        }
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4,
                (1 + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F) * 0.7F);
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        ItemStack pick = pickWith(level, blast.fortune);
        for (BlockPos pos : List.copyOf(blocks)) {
            level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.25, 0.25, 0.25, 0.05);
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.25, 0.25, 0.25, 0.05);
            takeApart(level, pos, explosion, pick);
        }
    }

    /** What a chest holds falls out when it is removed, and its loot is worked out before that. */
    private static void takeApart(ServerLevel level, BlockPos pos, Explosion explosion, ItemStack pick) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;
        List<ItemStack> drops = List.of();
        if (state.canDropFromExplosion(level, pos, explosion)) {
            BlockEntity contents = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
            // Without a radius nothing gets lost.
            drops = state.getDrops(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.TOOL, pick).withOptionalParameter(LootContextParams.BLOCK_ENTITY, contents));
        }
        state.onBlockExploded(level, pos, explosion);
        drops.forEach(drop -> Block.popResource(level, pos, drop));
    }

    private static ItemStack pickWith(ServerLevel level, int fortune) {
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        Holder<Enchantment> luck = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        if (fortune > 0) pick.enchant(luck, fortune);
        return pick;
    }
}
