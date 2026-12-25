package gregtech.item;

import gregtech.material.MaterialUnits;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Set;

/**
 * What some materials do to whoever carries them, as the original's player tick in {@code GT_API_Proxy}: the heaviest
 * ones slow a player down, and firestone sets the surroundings on fire. Heat and radiation are elsewhere, see
 * {@code HotItems} and {@code RadiationSickness}.
 */
@EventBusSubscriber(modid = "gregtech")
public final class InventoryHazards {
    static final int TICKS_BETWEEN_CHECKS = 120;
    private static final Set<String> HEAVY = Set.of("Bedrockium", "Neutronium");
    private static final int SLOWNESS_TICKS = 140;
    private static final int SLOWNESS_AMPLIFIER = 3;
    private static final int FIRE_RANGE = 5;
    /** One in this many fires does not need anything flammable next to it. */
    private static final int CARELESS_FIRE = 8;
    private static final int MAIN_INVENTORY = 36;

    private InventoryHazards() {}

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.isAlive() && player.tickCount % TICKS_BETWEEN_CHECKS == 0) check(player);
    }

    static void check(Player player) {
        for (int slot = 0; slot < MAIN_INVENTORY; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            MaterialItemLookup.contentOf(stack).ifPresent(content -> {
                String material = content.material().name();
                if (HEAVY.contains(material)) {
                    MobEffectInstance earlier = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            Math.max(SLOWNESS_TICKS, earlier == null ? 0 : earlier.getDuration()), SLOWNESS_AMPLIFIER, false, true));
                }
                if (material.equals("Firestone")) {
                    long fires = Math.ceilDiv(content.form().amount() * stack.getCount(), MaterialUnits.UNIT);
                    RandomSource random = player.getRandom();
                    for (long fire = fires; fire > 0; fire--) {
                        BlockPos pos = player.blockPosition().offset(random.nextInt(2 * FIRE_RANGE + 1) - FIRE_RANGE,
                                random.nextInt(2 * FIRE_RANGE + 1) - FIRE_RANGE, random.nextInt(2 * FIRE_RANGE + 1) - FIRE_RANGE);
                        setOnFire(player.level(), pos, random.nextInt(CARELESS_FIRE) != 0);
                    }
                }
            });
        }
    }

    /** {@code WD.fire}: only where nothing solid is, and only next to something that burns unless it is careless. */
    static boolean setOnFire(Level level, BlockPos pos, boolean needsFuel) {
        BlockState state = level.getBlockState(pos);
        if (state.getFluidState().is(FluidTags.LAVA) || state.getBlock() instanceof BaseFireBlock) return false;
        if (!state.getCollisionShape(level, pos).isEmpty() && !state.is(BlockTags.WOOL_CARPETS)) return false;
        if (state.isFlammable(level, pos, Direction.UP) || !needsFuel) return level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.relative(side);
            BlockState next = level.getBlockState(neighbour);
            if (next.is(Blocks.CHEST) || next.is(Blocks.TRAPPED_CHEST) || next.isFlammable(level, neighbour, side.getOpposite())) {
                return level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
            }
        }
        return false;
    }
}
