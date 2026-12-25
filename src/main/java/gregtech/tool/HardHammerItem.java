package gregtech.tool;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.recipe.HammerRecipes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Crushes ores and smashes stone instead of harvesting them, and does the work on an anvil. */
public final class HardHammerItem extends MaterialToolItem {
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
        if (level.isClientSide || context.getPlayer() == null || !(state.getBlock() instanceof Hammerable block)) {
            return InteractionResult.PASS;
        }
        long effort = block.hammer(context);
        if (effort <= 0) return InteractionResult.PASS;

        long wear = MaterialUnits.convert(effort, Hammerable.NORMAL_EFFORT, properties().wear().perUse(), Rounding.UP);
        ToolWear.addAndBreak(tool, wear, context.getPlayer());
        float randomPitch = 0.9F + level.random.nextFloat() * 0.2F;
        level.playSound(null, context.getClickedPos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1, randomPitch);
        return InteractionResult.SUCCESS;
    }
}
