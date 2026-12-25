package gregtech.recipe;

import gregtech.GregTech;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolUse;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

import java.util.List;
import java.util.Optional;

/**
 * What a chisel turns blocks of vanilla into when it is used on them. The shapes of our own rocks are in
 * {@link gregtech.block.RockShape#chiseled}.
 *
 * <p>The original also goes through all blocks of a material that are registered under the same name. Here every one of
 * those names has a single block.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class ChiselRecipes {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;

    public static final RecipeMap CHISEL = RecipeMap.of("gt.recipe.chisel", List.of(new FixedRecipes.Builder(ENERGY_PER_TICK)
            .add(Items.STONE, new ItemStack(Items.CHISELED_STONE_BRICKS), DURATION)
            .add(Items.STONE_BRICKS, new ItemStack(Items.CRACKED_STONE_BRICKS), DURATION).build()));

    private ChiselRecipes() {}

    @SubscribeEvent
    static void onUse(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK) return;
        UseOnContext context = event.getUseOnContext();
        if (chisel(context)) event.cancelWithResult(ItemInteractionResult.sidedSuccess(context.getLevel().isClientSide));
    }

    private static boolean chisel(UseOnContext context) {
        if (!(context.getItemInHand().getItem() instanceof MaterialToolItem tool) || tool.usedAs() != ToolTypes.CHISEL || !tool.isUsable(context.getItemInHand())) return false;
        if (context.getPlayer() == null || context.getPlayer().isShiftKeyDown()) return false;
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (state.getBlock() instanceof ToolTarget) return false;
        Optional<Block> result = CHISEL.find(level, List.of(new ItemStack(state.getBlock())))
                .map(recipe -> Block.byItem(recipe.outputs().getFirst().item().getItem()));
        if (result.isEmpty()) return false;
        if (!level.isClientSide) {
            level.setBlock(context.getClickedPos(), result.get().defaultBlockState(), Block.UPDATE_ALL);
            ToolUse.wear(context.getItemInHand(), Hammerable.NORMAL_EFFORT, context.getPlayer());
            float randomPitch = 0.9F + level.random.nextFloat() * 0.2F;
            level.playSound(null, context.getClickedPos(), tool.properties().useSound().get(), SoundSource.BLOCKS, 1, randomPitch);
        }
        return true;
    }
}
