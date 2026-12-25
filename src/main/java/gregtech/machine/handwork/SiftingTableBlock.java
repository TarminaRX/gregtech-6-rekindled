package gregtech.machine.handwork;

import gregtech.machine.MachineDefinition;
import gregtech.recipe.SifterRecipes;
import gregtech.registry.GTHandwork;
import gregtech.tool.ToolProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One item goes on top, and another click starts to shake it. It goes on until the player clicks something else or walks
 * away. What falls through lies below and is taken from the side.
 */
public final class SiftingTableBlock extends HandworkBlock {
    private static final VoxelShape OUTLINE = box(0, 0, 0, 16, 12, 16);
    private static final int SYMBOL_SIZE = 2;

    public SiftingTableBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public List<Component> description() {
        return List.of(GTHandwork.recipesOf(SifterRecipes.SIFTER), GTHandwork.line("usage.sifting_table"), GTHandwork.line("click_top"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SiftingTableBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return serverTicker(level, type, GTHandwork.SIFTING_TABLE_ENTITY.get(), (tickLevel, pos, tickState, table) -> table.tick());
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return OUTLINE;
    }

    @Override
    protected void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SiftingTableBlockEntity table) || hitsSymbol(pos, hit, SYMBOL_SIZE, SYMBOL_SIZE)) return;
        if (hit.getDirection() == Direction.UP) table.useTop(hand);
        else table.giveResults(hand);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }
}
