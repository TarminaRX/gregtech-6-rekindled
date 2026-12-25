package gregtech.block.building;

import gregtech.GregTech;
import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTGround;
import gregtech.tool.CrowbarItem;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolUse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Ways that are not blocks by themselves, or that come about by using something else. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
final class Walking {
    private Walking() {}

    /** Asphalt panels on machines. Players move on their own side, so this has to happen there as well. */
    @SubscribeEvent
    static void onTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity) || !entity.onGround()) return;
        BlockPos below = entity.getOnPos();
        Level level = entity.level();
        if (!level.isLoaded(below) || !level.getBlockState(below).hasBlockEntity()) return;
        Covers covers = Covers.of(level.getBlockEntity(below));
        CoverSide top = covers == null ? null : covers.at(Direction.UP);
        if (top != null && top.cover() instanceof PanelOfColor panel && panel.isAsphalt()) ColoredBlock.speedUp(entity, ColoredBlock.FASTER);
    }

    /** Our shovels make our own paths, on which one is faster. */
    @SubscribeEvent
    static void onShovelled(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() != ItemAbilities.SHOVEL_FLATTEN || !(event.getHeldItemStack().getItem() instanceof MaterialToolItem)) return;
        if (canBePath(event.getState())) event.setFinalState(GTBuildingBlocks.PATH.get().stateAt(event.getLevel(), event.getPos()));
    }

    private static boolean canBePath(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.GRASS_BLOCK || block == Blocks.MYCELIUM || block == Blocks.DIRT || block == Blocks.COARSE_DIRT
                || block == Blocks.PODZOL || block == Blocks.ROOTED_DIRT
                || GTGround.GRASSES.values().stream().anyMatch(grass -> block == grass.block().get());
    }

    /** The original turns the paths of newer versions, which it knows from another mod, into its own around every player. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Level level = event.getEntity().level();
        if (level.isClientSide || event.getEntity().isSpectator()) return;
        BlockPos below = BlockPos.containing(event.getEntity().getX(), event.getEntity().getBoundingBox().minY - 0.001, event.getEntity().getZ());
        if (!level.isLoaded(below)) return;
        for (BlockPos pos : BlockPos.betweenClosed(below.offset(-1, -1, -1), below.offset(1, 1, 1))) {
            if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.DIRT_PATH)) {
                level.setBlock(pos.immutable(), GTBuildingBlocks.PATH.get().stateAt(level, pos), Block.UPDATE_ALL);
            }
        }
    }

    /** Crowbars turn rails, but a stripe on the road gets or loses its reflector. */
    @SubscribeEvent
    static void onClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!(event.getItemStack().getItem() instanceof CrowbarItem)
                || !(level.getBlockState(event.getPos()).getBlock() instanceof RoadStripeBlock)) return;
        if (!level.isClientSide) {
            RoadStripeBlock.switchReflector(level, event.getPos());
            ToolUse.wear(event.getItemStack(), RoadStripeBlock.EFFORT, event.getEntity());
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }
}
