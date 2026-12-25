package gregtech.fluid.world;

import gregtech.fluid.FluidContainers;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry.InteractionInformation;

/** Makes the rest of the game get along with the fluids of the world. */
public final class WorldFluidEvents {
    private WorldFluidEvents() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(WorldFluidEvents::letLavaHarden));
        NeoForge.EVENT_BUS.addListener(WorldFluidEvents::fillBottle);
        NeoForge.EVENT_BUS.addListener(WorldFluidEvents::waterlog);
    }

    private static void letLavaHarden() {
        for (WorldFluidKind kind : WorldFluidKind.values()) {
            if (!kind.isWater()) continue;
            FluidInteractionRegistry.addInteraction(NeoForgeMod.LAVA_TYPE.value(), new InteractionInformation(kind.source().getFluidType(),
                    lava -> lava.isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState()));
        }
    }

    /**
     * Vanilla fills a bottle with clean water from anything that counts as water. Only a river may do that. Other kinds
     * need a bottle for them, and without one nothing happens.
     */
    private static void fillBottle(PlayerInteractEvent.RightClickItem event) {
        ItemStack bottle = event.getItemStack();
        if (!bottle.is(Items.GLASS_BOTTLE)) return;
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof WorldFluidBlock fluid)
                || fluid.kind() == WorldFluidKind.RIVER) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (!fluid.isEndless() || !level.mayInteract(player, hit.getBlockPos())) return;
        FluidContainers.fill(bottle, fluid.contents(level.getBlockState(hit.getBlockPos()))).ifPresent(filled -> {
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            if (level.isClientSide) return;
            level.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1, 1);
            player.awardStat(Stats.ITEM_USED.get(Items.GLASS_BOTTLE));
            FluidContainers.replaceHeld(player, event.getHand(), filled.container());
        });
    }

    /** Blocks that can stand in water only look for that of vanilla. The sea takes it over again once they are gone. */
    private static void waterlog(BlockEvent.EntityPlaceEvent event) {
        BlockState before = event.getBlockSnapshot().getState();
        BlockState placed = event.getPlacedBlock();
        if (!(before.getBlock() instanceof WaterlikeBlock) || !before.getFluidState().isSource()) return;
        if (!(placed.getBlock() instanceof SimpleWaterloggedBlock block) || !placed.getFluidState().isEmpty()) return;
        Player player = event.getEntity() instanceof Player found ? found : null;
        if (block.canPlaceLiquid(player, event.getLevel(), event.getPos(), placed, Fluids.WATER)) {
            block.placeLiquid(event.getLevel(), event.getPos(), placed, Fluids.WATER.getSource(false));
        }
    }
}
