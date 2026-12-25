package gregtech.tool;

import gregtech.recipe.MachineInputs;
import gregtech.recipe.UnboxinatorRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.List;

import static gregtech.GregTech.id;

/** Opens crates and takes storage blocks apart when it breaks them, as an unboxinator would. It also turns rails. */
public class CrowbarItem extends MaterialToolItem {
    private static final TagKey<Block> OPENED = TagKey.create(Registries.BLOCK, id("opened_with_crowbar"));
    private static final long RAIL_EFFORT = 2000;

    public CrowbarItem() {
        this(ToolTypes.CROWBAR);
    }

    protected CrowbarItem(ToolProperties properties) {
        super(properties);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        if (!event.getState().is(OPENED)) return 0;
        List<ItemStack> contents = new ArrayList<>();
        drops.removeIf(drop -> UnboxinatorRecipes.UNBOXINATOR
                .find(event.getLevel(), new MachineInputs(List.of(drop.copyWithCount(1)), List.of()))
                .map(recipe -> {
                    for (int i = 0; i < drop.getCount(); i++) contents.addAll(recipe.roll(event.getLevel().random, 1));
                    return true;
                }).orElse(false));
        contents.stream().filter(stack -> !stack.isEmpty()).forEach(drops::add);
        return 0;
    }

    /** Rails take on every shape in turn, also those that have nothing to hold on to. The blocks around hear nothing of it. */
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BaseRailBlock rail) || level.isClientSide || context.getPlayer() == null) {
            return super.onItemUseFirst(tool, context);
        }
        List<RailShape> shapes = List.of(RailShape.values()).stream().filter(rail.getShapeProperty().getPossibleValues()::contains).toList();
        RailShape next = shapes.get((shapes.indexOf(state.getValue(rail.getShapeProperty())) + 1) % shapes.size());
        // Rails that are not pushed by a piston look for a hold after every change, and would fall off.
        level.setBlock(pos, state.setValue(rail.getShapeProperty(), next), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON);
        ToolUse.wear(tool, RAIL_EFFORT, context.getPlayer());
        playUseSound(level, pos);
        return InteractionResult.SUCCESS;
    }
}
