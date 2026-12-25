package gregtech.tool.gun;

import gregtech.block.misc.BarsBlock;
import gregtech.block.misc.GregOLanternBlock;
import gregtech.block.misc.SpikeBlock;
import gregtech.block.misc.WallSpikeBlock;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.projectile.Enchanted;
import gregtech.projectile.Ignition;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;

/**
 * A bullet flies straight through up to 200 blocks at once, losing power on everything on its way. The original's {@code Behavior_Gun.shoot}.
 *
 * <p>Creatures cost it 10,000, which is all a pistol has. Pumpkins, melons and cacti burst, glass and ice shatter into scrap, wool and
 * carpets only slow it down unless it burns. Plants, fences and the like hardly matter, and anything solid stops it.
 */
final class GunShot {
    static final double RANGE = 200;
    static final long POWER_PER_ENCHANTMENT_LEVEL = 2000;
    static final long PER_CREATURE = 10000;
    static final long PER_FRUIT = 3000;
    static final long PER_COCOA = 2000;
    static final long PER_WOOL = 4000;
    static final long PER_GLASS = 2000;
    static final long PER_THIN_BLOCK = 200;
    /** Water stops a bullet that is fast, and halves one that is not. */
    static final long FAST_IN_WATER = 10000;
    private static final double TARGET_MARGIN = 2;
    /** Fire Aspect and Flame together above these light what they pass and where they stop. */
    private static final int FIRE_TO_LIGHT_BLOCKS = 1;
    private static final int FIRE_TO_LIGHT_END = 2;

    private final ServerLevel level;
    private final ItemStack gun;
    private final GunType type;
    private final ItemStack bullet;
    private final Player player;
    private final RandomSource random;
    private final int fire;

    private GunShot(ServerLevel level, ItemStack gun, GunType type, ItemStack bullet, Player player) {
        this.level = level;
        this.gun = gun;
        this.type = type;
        this.bullet = bullet;
        this.player = player;
        this.random = level.random;
        this.fire = Enchanted.level(gun, Enchantments.FLAME, level.registryAccess()) + Enchanted.level(bullet, Enchantments.FIRE_ASPECT, level.registryAccess());
    }

    /** @return whether it stopped before it reached the end */
    static boolean fire(ServerLevel level, ItemStack gun, GunType type, ItemStack bullet, Player player) {
        return new GunShot(level, gun, type, bullet, player).fly();
    }

    private boolean fly() {
        Vec3 direction = player.getLookAngle();
        Vec3 start = player.getEyePosition();
        Vec3 aim = start.add(direction.scale(RANGE));
        List<BlockPos> line = BlockLine.between(start, aim);
        BlockPos previous = line.getFirst();
        boolean inWater = isLiquid(previous);
        List<Entity> targets = targetsOn(start, aim);

        long power = type.power() + POWER_PER_ENCHANTMENT_LEVEL * Enchanted.level(gun, Enchantments.POWER, level.registryAccess());
        for (int i = 1, last = line.size() - 1; i < last; i++) {
            if (power <= 0) {
                if (fire > FIRE_TO_LIGHT_END) Ignition.burn(level, previous, true, true);
                return true;
            }
            previous = line.get(i - 1);
            BlockPos pos = line.get(i);
            BlockPos next = line.get(i + 1);
            BlockState state = level.getBlockState(pos);

            for (int j = 0; j < targets.size(); j++) {
                Entity target = targets.get(j);
                if (target.distanceToSqr(pos.getCenter()) < target.distanceToSqr(next.getCenter())) {
                    targets.remove(j--);
                    if (BulletHit.hit(level, gun, type, bullet, player, target, power, direction)) {
                        power -= PER_CREATURE;
                        // A bullet that stops in a creature does not lie around anywhere.
                        if (power <= 0) return true;
                    }
                }
            }

            if (isLiquid(pos)) {
                if (!inWater) {
                    inWater = true;
                    sound(SoundEvents.GENERIC_SPLASH, pos);
                    power = power > FAST_IN_WATER ? 0 : power / 2;
                }
                continue;
            }
            inWater = false;
            power -= through(pos, state, start, aim, power);
        }
        return false;
    }

    /** How much power a block takes, which may be all of it. */
    private long through(BlockPos pos, BlockState state, Vec3 start, Vec3 aim, long power) {
        if (state.is(Blocks.PUMPKIN) || state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN) || state.getBlock() instanceof GregOLanternBlock) {
            burst(pos, state, random.nextInt(3) == 0 ? new ItemStack(Items.PUMPKIN) : new ItemStack(Items.PUMPKIN_SEEDS, 1 + random.nextInt(3)));
            return PER_FRUIT;
        }
        if (state.is(Blocks.MELON)) {
            burst(pos, state, new ItemStack(Items.MELON_SLICE, 1 + random.nextInt(6)), new ItemStack(Items.MELON_SEEDS, 1 + random.nextInt(3)));
            return PER_FRUIT;
        }
        if (state.is(Blocks.CACTUS)) {
            burst(pos, state, new ItemStack(Items.CACTUS));
            return PER_FRUIT;
        }
        if (state.is(Blocks.COCOA)) {
            burst(pos, state, new ItemStack(Items.COCOA_BEANS));
            return PER_COCOA;
        }
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS)) {
            if (fire > FIRE_TO_LIGHT_BLOCKS) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                Ignition.fire(level, pos, false);
            }
            breakSound(pos, state);
            return PER_WOOL;
        }
        if (isGlassy(state)) {
            for (MaterialAmount content : ItemContents.of(new ItemStack(state.getBlock())).orElse(List.of())) {
                long scraps = content.amount() / MaterialCatalog.get().form("scrapGt").amount();
                ItemStack scrap = MaterialItemLookup.stack("scrapGt", MaterialCatalog.get().material(content.material()), 1);
                for (long k = 0; k < scraps && !scrap.isEmpty(); k++) drop(pos, scrap.copy());
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            breakSound(pos, state);
            return PER_GLASS;
        }
        if (isThin(state)) return PER_THIN_BLOCK;
        if (state.getBlock() instanceof StairBlock || state.isSolidRender(level, pos)) {
            breakSound(pos, state);
            return power;
        }
        if (state.getCollisionShape(level, pos).clip(start, aim, pos) != null) {
            breakSound(pos, state);
            return power;
        }
        // Well, just keep flying.
        return PER_THIN_BLOCK;
    }

    private List<Entity> targetsOn(Vec3 start, Vec3 aim) {
        AABB area = new AABB(start, aim).inflate(TARGET_MARGIN);
        List<Entity> targets = new ArrayList<>();
        for (Entity entity : level.getEntities(player, area)) {
            if (entity.getBoundingBox().clip(start, aim).isPresent()) targets.add(entity);
        }
        return targets;
    }

    private boolean isLiquid(BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof LiquidBlock;
    }

    /** What was of the material glass in 1.7.10, and the like. */
    private static boolean isGlassy(BlockState state) {
        return state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES) || state.is(Blocks.GLOWSTONE) || state.is(Blocks.BEACON)
                || state.is(Blocks.SEA_LANTERN) || state.is(Blocks.ICE) || state.is(Blocks.REDSTONE_LAMP);
    }

    /** What a bullet goes through, or past. */
    private static boolean isThin(BlockState state) {
        Block block = state.getBlock();
        return block instanceof FenceBlock || block instanceof FenceGateBlock || block == Blocks.COBWEB || block == Blocks.SPAWNER
                || block instanceof IronBarsBlock || block instanceof BaseRailBlock || block instanceof BaseTorchBlock
                || block instanceof BarsBlock || block instanceof SpikeBlock || block instanceof WallSpikeBlock
                || block instanceof BaseFireBlock || state.isAir() || block instanceof LeavesBlock
                || block instanceof BushBlock || block instanceof GrowingPlantBlock || block instanceof SugarCaneBlock || block instanceof VineBlock;
    }

    private void burst(BlockPos pos, BlockState state, ItemStack... drops) {
        for (ItemStack drop : drops) drop(pos, drop);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (fire > FIRE_TO_LIGHT_BLOCKS) Ignition.fire(level, pos, false);
        breakSound(pos, state);
    }

    private void drop(BlockPos pos, ItemStack stack) {
        double x = pos.getX() + 0.2 + random.nextFloat() * 0.6;
        double y = pos.getY() + 0.1 + random.nextFloat() * 0.5;
        double z = pos.getZ() + 0.2 + random.nextFloat() * 0.6;
        level.addFreshEntity(new ItemEntity(level, x, y, z, stack, 0, 0, 0));
    }

    private void breakSound(BlockPos pos, BlockState state) {
        sound(state.getSoundType(level, pos, player).getBreakSound(), pos);
    }

    private void sound(SoundEvent sound, BlockPos pos) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, GunSounds.nextPitch());
    }
}
