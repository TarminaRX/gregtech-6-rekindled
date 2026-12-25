package gregtech.config;

import gregtech.GregTech;
import gregtech.config.GTConfig.Server;
import gregtech.worldgen.OreGrounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerDestroyItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Set;

/** The general settings of the original that change how the world behaves, each where its original took effect. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class GeneralRules {
    /** The original's vanilla despawn time, which it only replaced when nobody else had. */
    static final int VANILLA_DESPAWN_TIME = 6000;
    static final float SPAWNER_HARDNESS_FACTOR = 100;
    static final int CRAMMING_INTERVAL = 50;
    static final int HUNGER_INTERVAL = 2400;
    static final int HUNGER_OFFSET = 1200;
    static final int ADVENTURE_INTERVAL = 200;
    static final int SPAWN_PROTECTION = 144;
    private static final Set<EntityType<?>> DARK_SPAWNERS = Set.of(EntityType.CREEPER, EntityType.ENDERMAN, EntityType.SKELETON, EntityType.ZOMBIE,
            EntityType.SPIDER, EntityType.WITCH, EntityType.BAT, EntityType.ZOMBIE_VILLAGER, EntityType.STRAY, EntityType.HUSK, EntityType.DROWNED);

    private GeneralRules() {}

    // Mining

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void breakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getNewSpeed() <= 0) return;
        event.setNewSpeed(event.getNewSpeed() / slowdown(event.getState()));
    }

    /** By how much the settings slow down mining a block. */
    static float slowdown(BlockState state) {
        if (state.is(Blocks.SPAWNER) && Server.HARDER_SPAWNERS.get()) return SPAWNER_HARDNESS_FACTOR;
        if (state.is(Tags.Blocks.ORES) || OreGrounds.isOre(state.getBlock())) return Server.HARDNESS_ORES.get();
        if (OreGrounds.isGround(state.getBlock())) {
            return state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? Server.HARDNESS_SAND.get() : Server.HARDNESS_ROCK.get();
        }
        return 1;
    }

    @SubscribeEvent
    static void explosion(ExplosionEvent.Detonate event) {
        if (!Server.BLAST_RESISTANT_SPAWNERS.get()) return;
        event.getAffectedBlocks().removeIf(pos -> event.getLevel().getBlockState(pos).is(Blocks.SPAWNER));
    }

    @SubscribeEvent
    static void drops(BlockDropsEvent event) {
        replaceFlint(event.getState(), event.getDrops());
    }

    static void replaceFlint(BlockState state, List<ItemEntity> drops) {
        if (!Server.GRAVEL_WITHOUT_FLINT.get() || !state.is(Blocks.GRAVEL)) return;
        for (ItemEntity drop : drops) {
            if (drop.getItem().is(Items.FLINT)) drop.setItem(new ItemStack(Blocks.GRAVEL, drop.getItem().getCount()));
        }
    }

    // Items and tools

    @SubscribeEvent
    static void joins(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ItemEntity item)) return;
        if (item.lifespan == VANILLA_DESPAWN_TIME) item.lifespan = Server.ITEM_DESPAWN_TIME.get();
    }

    @SubscribeEvent
    static void toolBreaks(PlayerDestroyItemEvent event) {
        Player player = event.getEntity();
        // Dispensers and other placing without a player post it as well.
        if (player == null || !Server.TOOL_BREAK_FATIGUE.get() || player.level().isClientSide || player.hasInfiniteMaterials()) return;
        if (event.getOriginal().getItem() instanceof SwordItem || event.getOriginal().getItem() instanceof DiggerItem) tire(player);
    }

    /** If you work so hard that your tool breaks, you should probably take a break yourself, says the original. */
    static void tire(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 300, 2));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 1200, 2));
    }

    // Players

    @SubscribeEvent
    static void playerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        if (Server.FORCE_ADVENTURE_MODE.get() && player.tickCount % ADVENTURE_INTERVAL == 0) AdventureMode.enforce(player);
        if (Server.AFK_HUNGER.get() && player.tickCount % HUNGER_INTERVAL == HUNGER_OFFSET) player.causeFoodExhaustion(inventoryWeight(player));
    }

    /** How hungry carrying things makes a player every two minutes. */
    static float inventoryWeight(Player player) {
        int count = 64;
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            ItemStack stack = player.getInventory().items.get(slot);
            if (!stack.isEmpty()) count += stack.getCount() * 64 / Math.max(1, stack.getMaxStackSize());
        }
        for (ItemStack armor : player.getInventory().armor) if (!armor.isEmpty()) count += 256;
        return Math.max(1, count / 666F);
    }

    // Creatures

    @SubscribeEvent
    static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % CRAMMING_INTERVAL != 0) return;
        int most = Server.ENTITY_CRAMMING.get();
        if (most <= 0) return;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof LivingEntity living && !(living instanceof Player)) cram(living, most);
        }
    }

    /** Hurts a creature that stands together with too many of its own kind. */
    static void cram(LivingEntity living, int most) {
        if (!living.isPushable() || living.getHealth() <= 0 || living.isRemoved()) return;
        List<Entity> near = living.level().getEntities(living, living.getBoundingBox().inflate(0.2, 0, 0.2),
                other -> other.getClass() == living.getClass());
        int count = 1 + near.size();
        if (count > most) living.hurt(living.damageSources().inWall(), count - most);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void spawns(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL) return;
        if (denies(event.getLevel().getLevel(), event.getEntity().getType(), BlockPos.containing(event.getX(), event.getY(), event.getZ()))) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    /** Whether the settings keep a creature from spawning there by itself. */
    static boolean denies(ServerLevel level, EntityType<?> type, BlockPos pos) {
        return denies(level, type, pos, level.getBrightness(LightLayer.BLOCK, pos));
    }

    static boolean denies(ServerLevel level, EntityType<?> type, BlockPos pos, int blockLight) {
        if (Server.SPAWN_NO_BATS.get() && type == EntityType.BAT && !isPlainStone(level, pos.below(2)) && !isPlainStone(level, pos.above(2))) return true;
        if (Server.SPAWN_HOSTILES_ONLY_IN_DARKNESS.get() && level.dimension() == Level.OVERWORLD && DARK_SPAWNERS.contains(type)
                && blockLight > 0) return true;
        // The original also asks for a solid bottom below, which leaves out worlds of nothing but air.
        if (Server.SPAWN_ZONE_PROTECTION.get() && level.dimension() == Level.OVERWORLD && pos.getY() >= level.getSeaLevel() - 16
                && level.getBlockState(pos.atY(level.getMinBuildHeight())).isSolidRender(level, pos.atY(level.getMinBuildHeight()))) {
            BlockPos spawn = level.getSharedSpawnPos();
            return Math.abs(pos.getX() - spawn.getX()) <= SPAWN_PROTECTION && Math.abs(pos.getZ() - spawn.getZ()) <= SPAWN_PROTECTION;
        }
        return false;
    }

    /** Vanilla stone, which today also lies deep down as deepslate. */
    private static boolean isPlainStone(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE);
    }
}
