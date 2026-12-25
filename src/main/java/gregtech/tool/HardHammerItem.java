package gregtech.tool;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.recipe.HammerRecipes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Crushes ores and smashes stone instead of harvesting them, does the work on an anvil, and prospects, see {@link Prospecting}. */
public final class HardHammerItem extends MaterialToolItem {
    private static final long PROSPECTING_WEAR = 10;

    public HardHammerItem() {
        super(ToolTypes.HARD_HAMMER);
    }

    @Override
    protected boolean isMineable(BlockState state) {
        return super.isMineable(state) || HammerRecipes.canSmash(state);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        return OreCrushing.crush(event, drops);
    }

    /** Goes before the block's own reaction, so hammering an anvil does not put the hammer onto it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (level.isClientSide || context.getPlayer() == null) return InteractionResult.PASS;
        long effort = state.getBlock() instanceof Hammerable block ? block.hammer(context) : 0;
        if (effort > 0) return paid(tool, context, effort, properties().wear().perUse(), SoundEvents.ANVIL_LAND);
        // Then it knocks on rock, as the original's second use of the hammer.
        effort = Prospecting.prospect(context, miningLevel(tool));
        return effort > 0 ? paid(tool, context, effort, PROSPECTING_WEAR, SoundEvents.ANVIL_USE) : InteractionResult.PASS;
    }

    private static InteractionResult paid(ItemStack tool, UseOnContext context, long effort, long wearPerUse, SoundEvent sound) {
        long wear = MaterialUnits.convert(effort, Hammerable.NORMAL_EFFORT, wearPerUse, Rounding.UP);
        ToolWear.addAndBreak(tool, wear, context.getPlayer());
        context.getLevel().playSound(null, context.getClickedPos(), sound, SoundSource.BLOCKS, 1, Melody.nextPitch());
        return InteractionResult.SUCCESS;
    }
}
