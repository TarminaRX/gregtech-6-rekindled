package gregtech.machine.handwork;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTHandwork;
import gregtech.tool.Hammerable;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Holds one tiny plate, which a hammer turns into a coin. */
public final class CoinageMoldBlock extends HandworkBlock implements Hammerable {
    private static final VoxelShape OUTLINE = box(0, 0, 0, 16, 12, 16);
    private static final long EFFORT = 2000;

    public CoinageMoldBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public List<Component> description() {
        return List.of(GTHandwork.line("usage.coinage_mold"), GTHandwork.line("usage.coinage_mold.shape"), GTHandwork.line("click_top"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoinageMoldBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return OUTLINE;
    }

    @Override
    protected boolean reactsTo(BlockState state, ItemStack held, Direction side) {
        return side != Direction.DOWN;
    }

    @Override
    protected void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof CoinageMoldBlockEntity mold) mold.use(hand);
    }

    /** A hammer that is nearly broken only makes noise. */
    @Override
    public long hammer(UseOnContext context) {
        if (context.getClickedFace() != Direction.UP
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CoinageMoldBlockEntity mold)) return 0;
        ItemStack hammer = context.getItemInHand();
        long left = hammer.getItem() instanceof MaterialToolItem ? ToolWear.maximum(hammer) - ToolWear.current(hammer) : EFFORT;
        if (left >= EFFORT) return mold.strike() ? EFFORT : 0;
        context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1, 1);
        return left;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }
}
