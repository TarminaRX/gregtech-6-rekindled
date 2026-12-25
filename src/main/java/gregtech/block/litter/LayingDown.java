package gregtech.block.litter;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;
import java.util.Set;

/**
 * Puts rocks, raw ores, flint and sticks on the ground: when a sneaking player clicks with one, and when a rock would
 * vanish after lying around for too long. Also says in the tooltip of a rock which ore it stands for.
 */
public final class LayingDown {
    /** All kinds of plain wood. */
    public static final TagKey<Item> STICKS = TagKey.create(Registries.ITEM, GregTech.id("sticks_to_lay_down"));
    private static final Set<String> ROCK_FORMS = Set.of("rockGt", "oreRaw");
    /** These come from the sky or are found in other ways. */
    private static final Set<String> TELL_NOTHING = Set.of("MeteoricIron", "Meteorite", "AncientDebris", "Obsidian", "Ambrosium", "Glowstone",
            "GlowstoneCeres", "GlowstoneIo", "GlowstoneEnceladus", "GlowstoneProteus", "GlowstonePluto", "Gloomstone");

    private LayingDown() {}

    private static boolean isRock(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).map(Content::form).map(MaterialForm::name).filter(ROCK_FORMS::contains).isPresent();
    }

    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!player.isSecondaryUseActive() || stack.isEmpty() || event.getHand() != InteractionHand.MAIN_HAND) return;
        boolean isStick = stack.is(STICKS);
        if (!isStick && !stack.is(Items.FLINT) && !isRock(stack)) return;

        Level level = event.getLevel();
        BlockPos clicked = event.getPos();
        BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(event.getHitVec().getDirection());
        Block block = isStick ? GTPlacedRocks.PLACED_STICK.get() : GTPlacedRocks.PLACED_ROCK.get();
        if (!lay(level, pos, block, player, stack, event)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static boolean lay(Level level, BlockPos pos, Block block, Player player, ItemStack stack, PlayerInteractEvent.RightClickBlock event) {
        BlockState state = block.defaultBlockState();
        BlockState before = level.getBlockState(pos);
        if (!level.isInWorldBounds(pos) || !before.canBeReplaced() || !before.getFluidState().isEmpty() || !state.canSurvive(level, pos)
                || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, event.getHitVec().getDirection(), stack)) return false;
        if (level.isClientSide) return true;
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlockAndUpdate(pos, state);
        if (level.getBlockEntity(pos) instanceof RockBlockEntity rock) rock.setRock(stack.copyWithCount(1));
        if (EventHooks.onBlockPlace(player, snapshot, event.getHitVec().getDirection())) {
            snapshot.restore();
            return false;
        }
        SoundType sound = state.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        stack.consume(1, player);
        return true;
    }

    /** The whole stack ends up in one place. */
    public static void onExpire(ItemExpireEvent event) {
        ItemEntity entity = event.getEntity();
        Level level = entity.level();
        ItemStack stack = entity.getItem();
        if (level.isClientSide || entity.isRemoved() || !isRock(stack)) return;
        Optional<BlockPos> place = BlockPos.withinManhattanStream(entity.blockPosition(), 1, 1, 1).map(BlockPos::immutable)
                .filter(pos -> level.isInWorldBounds(pos) && isInsignificant(level.getBlockState(pos)) && LitterBlock.hasGround(level, pos)).findFirst();
        if (place.isEmpty()) return;
        level.setBlockAndUpdate(place.get(), GTPlacedRocks.PLACED_ROCK.get().defaultBlockState());
        if (level.getBlockEntity(place.get()) instanceof RockBlockEntity rock) {
            rock.setRock(stack);
            entity.discard();
        }
    }

    /** Plants, snow and the like, which nobody misses. */
    public static boolean isInsignificant(BlockState state) {
        return state.isAir() || state.is(Blocks.VINE) || state.is(Blocks.SNOW) || state.getBlock() instanceof BaseFireBlock
                || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.WATER) && state.getFluidState().is(FluidTags.WATER);
    }

    public static void onTooltip(ItemTooltipEvent event) {
        MaterialItemLookup.contentOf(event.getItemStack()).filter(content -> content.form().name().equals("rockGt")).map(Content::material)
                .filter(material -> !TELL_NOTHING.contains(material.name())).ifPresent(material -> event.getToolTip().add(1, hint(material)));
    }

    private static Component hint(Material material) {
        return Component.translatable("tooltip.gregtech.indicates_occurrence", Component.literal(material.displayName())
                .withStyle(material.hasTag(MaterialTags.STONE) ? ChatFormatting.WHITE : ChatFormatting.YELLOW)).withStyle(ChatFormatting.GRAY);
    }
}
